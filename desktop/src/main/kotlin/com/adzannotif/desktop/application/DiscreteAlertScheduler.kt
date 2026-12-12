package com.adzannotif.desktop.application

import com.adzannotif.desktop.data.DesktopAppPreferences
import com.adzannotif.desktop.data.DesktopPreferencesStore
import com.adzannotif.desktop.data.DiagnosticEntry
import com.adzannotif.desktop.data.MissedAlertRecord
import com.adzannotif.desktop.platform.DesktopAudioPlayer
import com.adzannotif.desktop.platform.DesktopNotifier
import com.adzannotif.desktop.platform.NotificationDispatchResult
import com.adzannotif.shared.domain.AppLanguage
import com.adzannotif.shared.domain.AstronomyCalculator
import com.adzannotif.shared.domain.DiscreteEventPlanner
import com.adzannotif.shared.domain.PlannedAlertEvent
import com.adzannotif.shared.domain.PlannedEventKind
import com.adzannotif.shared.domain.SharedAdhanSoundType
import com.adzannotif.shared.domain.SharedAdhanVoice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

data class ActiveAlertSession(
    val title: String,
    val body: String,
    val isPlayingAudio: Boolean,
    val triggeredAtMillis: Long,
)

data class SchedulerSnapshot(
    val upcomingEvents: List<PlannedAlertEvent> = emptyList(),
    val nextWakeAtEpochMillis: Long? = null,
    val activeAlert: ActiveAlertSession? = null,
    val lastNotificationBackend: String = "",
)

/**
 * Discrete single-timer alert orchestrator. Sleeps until the next exact UTC alert instant
 * rather than polling every second in the background.
 */
class DiscreteAlertScheduler(
    private val store: DesktopPreferencesStore,
    private val notifier: DesktopNotifier,
    private val audioPlayer: DesktopAudioPlayer,
    private val astronomyCalculator: AstronomyCalculator,
    private val clock: Clock = Clock.System,
    private val onStateChanged: () -> Unit = {},
) {
    private val executor: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "adzan-discrete-scheduler").apply { isDaemon = true }
    }
    private val lock = Any()
    private var scheduledFuture: ScheduledFuture<*>? = null
    private var snoozeFuture: ScheduledFuture<*>? = null

    private val _snapshot = MutableStateFlow(SchedulerSnapshot())
    val snapshot: StateFlow<SchedulerSnapshot> = _snapshot.asStateFlow()

    fun reconcile(reason: String = "reconcile"): SchedulerSnapshot = synchronized(lock) {
        val prefs = store.load()
        val location = prefs.userSettings.selectedLocation
        if (location == null) {
            scheduledFuture?.cancel(false)
            scheduledFuture = null
            _snapshot.value = SchedulerSnapshot()
            return _snapshot.value
        }

        val now = clock.now()
        val nowMillis = now.toEpochMilliseconds()
        val result = DiscreteEventPlanner.reconcile(
            now = now,
            location = location,
            settings = prefs.userSettings,
            alarms = prefs.alarmSettings,
            language = prefs.userSettings.language,
            profileRevision = prefs.profileRevision,
            deliveredKeys = prefs.deliveredKeys,
            astronomyCalculator = astronomyCalculator,
            lastCheckedEpochMillis = prefs.lastCheckedEpochMillis,
            missedGraceMillis = prefs.missedGraceMinutes * 60_000L,
        )

        var updatedPrefs = prefs.copy(lastCheckedEpochMillis = nowMillis)
        val diagEntries = updatedPrefs.diagnostics.toMutableList()
        val missedEntries = updatedPrefs.missedHistory.toMutableList()
        val delivered = updatedPrefs.deliveredKeys.toMutableSet()

        for (due in result.dueNowEvents) {
            if (due.idempotencyKey !in delivered) {
                dispatchEventLocked(due, prefs, delivered, diagEntries)
            }
        }

        for (missed in result.missedEvents) {
            if (missed.idempotencyKey !in delivered) {
                delivered.add(missed.idempotencyKey)
                missedEntries.add(
                    MissedAlertRecord(
                        idempotencyKey = missed.idempotencyKey,
                        title = missed.title,
                        scheduledAtMillis = missed.fireAtEpochMillis,
                        detectedAtMillis = nowMillis,
                        audioSuppressed = missed.suppressAudioBecauseStale,
                    ),
                )
                if (!missed.suppressAudioBecauseStale) {
                    dispatchEventLocked(missed, prefs, delivered, diagEntries)
                } else {
                    diagEntries.add(
                        DiagnosticEntry(
                            epochMillis = nowMillis,
                            category = "MISSED",
                            message = store.redactForDiagnostics("Skipped stale audio for '${missed.title}'"),
                        ),
                    )
                }
            }
        }

        diagEntries.add(
            DiagnosticEntry(
                epochMillis = nowMillis,
                category = "RECONCILE",
                message = store.redactForDiagnostics("$reason -> ${result.upcomingEvents.size} upcoming"),
            ),
        )
        updatedPrefs = updatedPrefs.copy(
            deliveredKeys = delivered,
            missedHistory = missedEntries,
            diagnostics = diagEntries,
        )
        store.save(updatedPrefs)

        scheduledFuture?.cancel(false)
        val midnightRolloverMillis = runCatching {
            val tz = TimeZone.of(location.timeZoneId)
            val tomorrow = now.toLocalDateTime(tz).date.plus(DatePeriod(days = 1))
            tomorrow.atTime(0, 1).toInstant(tz).toEpochMilliseconds()
        }.getOrNull()
        val nextWake = listOfNotNull(result.nextWakeAtEpochMillis, midnightRolloverMillis).minOrNull()
        if (nextWake != null) {
            val delayMs = (nextWake - nowMillis).coerceAtLeast(250L)
            scheduledFuture = executor.schedule(
                { reconcile("scheduled-wakeup") },
                delayMs,
                TimeUnit.MILLISECONDS,
            )
        }

        val updatedSnap = _snapshot.value.copy(
            upcomingEvents = result.upcomingEvents,
            nextWakeAtEpochMillis = nextWake,
            lastNotificationBackend = notifier.backendName(),
        )
        _snapshot.value = updatedSnap
        onStateChanged()
        updatedSnap
    }

    fun deliverPlannedEvent(event: PlannedAlertEvent): NotificationDispatchResult = synchronized(lock) {
        val prefs = store.load()
        if (event.idempotencyKey in prefs.deliveredKeys) {
            return NotificationDispatchResult.Delivered("Suppressed duplicate (${event.idempotencyKey})")
        }
        val delivered = prefs.deliveredKeys.toMutableSet()
        val diagEntries = prefs.diagnostics.toMutableList()
        val result = dispatchEventLocked(event, prefs, delivered, diagEntries)
        store.save(prefs.copy(deliveredKeys = delivered, diagnostics = diagEntries))
        onStateChanged()
        result
    }

    fun triggerTestNotification(): NotificationDispatchResult = synchronized(lock) {
        val prefs = store.load()
        val lang = prefs.userSettings.language
        val city = prefs.userSettings.selectedLocation?.name ?: "Desktop"
        val title = if (lang == AppLanguage.INDONESIAN) {
            "Uji notifikasi AdzanNotif"
        } else {
            "AdzanNotif test notification"
        }
        val body = if (lang == AppLanguage.INDONESIAN) {
            "Notifikasi desktop aktif untuk $city."
        } else {
            "Desktop alerts are active for $city."
        }
        val res = notifier.sendNotification("test_${clock.now().toEpochMilliseconds()}", title, body, isAlarm = false)
        val diag = prefs.diagnostics.toMutableList()
        val summary = when (res) {
            is NotificationDispatchResult.Delivered -> "Test notification shown via ${res.backend}"
            is NotificationDispatchResult.Failed -> "Test notification failed: ${res.reason}"
        }
        diag.add(DiagnosticEntry(clock.now().toEpochMilliseconds(), "TEST_NOTIFY", store.redactForDiagnostics(summary)))
        store.save(prefs.copy(diagnostics = diag))
        if (res is NotificationDispatchResult.Delivered && !prefs.audioMuted) {
            audioPlayer.playChime(prefs.audioVolumePercent)
        }
        onStateChanged()
        res
    }

    fun stopActiveAlert() {
        audioPlayer.stop()
        snoozeFuture?.cancel(false)
        snoozeFuture = null
        _snapshot.value = _snapshot.value.copy(activeAlert = null)
        onStateChanged()
    }

    fun snoozeActiveAlert(minutes: Int = 10) {
        val current = _snapshot.value.activeAlert ?: return
        audioPlayer.stop()
        _snapshot.value = _snapshot.value.copy(activeAlert = null)
        snoozeFuture?.cancel(false)
        val delayMs = minutes.coerceAtLeast(1) * 60_000L
        snoozeFuture = executor.schedule({
            val prefs = store.load()
            val snoozeEvent = PlannedAlertEvent(
                idempotencyKey = "snooze_${clock.now().toEpochMilliseconds()}",
                fireAtEpochMillis = clock.now().toEpochMilliseconds(),
                eventEpochMillis = clock.now().toEpochMilliseconds(),
                kind = PlannedEventKind.ADHAN,
                title = "Snoozed: ${current.title}",
                body = current.body,
                soundType = SharedAdhanSoundType.BEEP_NOTIFICATION,
            )
            deliverPlannedEvent(snoozeEvent)
        }, delayMs, TimeUnit.MILLISECONDS)
        onStateChanged()
    }

    fun shutdown() {
        scheduledFuture?.cancel(false)
        snoozeFuture?.cancel(false)
        audioPlayer.stop()
        executor.shutdownNow()
    }

    private fun dispatchEventLocked(
        event: PlannedAlertEvent,
        prefs: DesktopAppPreferences,
        delivered: MutableSet<String>,
        diagEntries: MutableList<DiagnosticEntry>,
    ): NotificationDispatchResult {
        delivered.add(event.idempotencyKey)
        val isAdhan = event.kind == PlannedEventKind.ADHAN
        val wantsAudio = !prefs.audioMuted &&
            !event.suppressAudioBecauseStale &&
            event.soundType != SharedAdhanSoundType.SILENT
        val dispatchResult = notifier.sendNotification(
            id = event.idempotencyKey,
            title = event.title,
            body = event.body,
            isAlarm = isAdhan,
        )

        var playingAudio = false
        if (wantsAudio) {
            val customPath = event.customAudioPath
            val audioResult = when {
                !isAdhan -> audioPlayer.playChime(prefs.audioVolumePercent)
                event.soundType == SharedAdhanSoundType.BEEP_NOTIFICATION -> audioPlayer.playChime(prefs.audioVolumePercent)
                !customPath.isNullOrBlank() -> audioPlayer.playCustomFile(
                    filePath = customPath,
                    volumePercent = prefs.audioVolumePercent,
                    onCompleted = { _snapshot.value = _snapshot.value.copy(activeAlert = null); onStateChanged() },
                )
                event.adhanVoice == SharedAdhanVoice.SYSTEM_DEFAULT -> audioPlayer.playChime(prefs.audioVolumePercent)
                else -> audioPlayer.playBundledResource(
                    resourcePath = "audio/${event.adhanVoice.rawResName}.mp3",
                    volumePercent = prefs.audioVolumePercent,
                    onCompleted = { _snapshot.value = _snapshot.value.copy(activeAlert = null); onStateChanged() },
                )
            }
            playingAudio = audioResult.isSuccess && (isAdhan && event.soundType != SharedAdhanSoundType.BEEP_NOTIFICATION)
            if (audioResult.isFailure) {
                diagEntries.add(
                    DiagnosticEntry(
                        epochMillis = clock.now().toEpochMilliseconds(),
                        category = "AUDIO_ERROR",
                        message = store.redactForDiagnostics(audioResult.exceptionOrNull()?.message ?: "Audio error"),
                    ),
                )
            }
        }

        if (isAdhan) {
            _snapshot.value = _snapshot.value.copy(
                activeAlert = ActiveAlertSession(
                    title = event.title,
                    body = event.body,
                    isPlayingAudio = playingAudio,
                    triggeredAtMillis = clock.now().toEpochMilliseconds(),
                ),
            )
        }

        val statusDesc = when (dispatchResult) {
            is NotificationDispatchResult.Delivered -> "Delivered '${event.title}' (${dispatchResult.backend})"
            is NotificationDispatchResult.Failed -> "Failed '${event.title}': ${dispatchResult.reason}"
        }
        diagEntries.add(
            DiagnosticEntry(
                epochMillis = clock.now().toEpochMilliseconds(),
                category = "NOTIFY",
                message = store.redactForDiagnostics(statusDesc),
            ),
        )
        return dispatchResult
    }
}
