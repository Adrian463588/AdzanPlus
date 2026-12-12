package com.adzannotif.shared.domain

import com.adzannotif.core.prayer.Prayer
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

enum class PlannedEventKind {
    PRE_ADHAN,
    ADHAN,
    CELESTIAL,
}

data class PlannedAlertEvent(
    val idempotencyKey: String,
    val fireAtEpochMillis: Long,
    val eventEpochMillis: Long,
    val kind: PlannedEventKind,
    val prayer: Prayer? = null,
    val celestialType: SharedSkyEventType? = null,
    val title: String,
    val body: String,
    val soundType: SharedAdhanSoundType = SharedAdhanSoundType.BEEP_NOTIFICATION,
    val adhanVoice: SharedAdhanVoice = SharedAdhanVoice.MAKKAH,
    val customAudioPath: String? = null,
    val leadMinutes: Int = 0,
    val suppressAudioBecauseStale: Boolean = false,
)

data class ReconciliationResult(
    val upcomingEvents: List<PlannedAlertEvent>,
    val dueNowEvents: List<PlannedAlertEvent>,
    val missedEvents: List<PlannedAlertEvent>,
    val nextWakeAtEpochMillis: Long?,
)

/**
 * Pure KMP discrete alert planner. Produces idempotent events for prayers, pre-Adhan
 * reminders, and enabled celestial events over a rolling 2-day prayer + 3-day sky window,
 * suppressing duplicates and silencing stale Adhan audio after long system sleep.
 */
object DiscreteEventPlanner {
    const val DEFAULT_MISSED_GRACE_MILLIS = 15 * 60_000L
    const val DUE_WINDOW_MILLIS = 30_000L

    private val alertPrayers = listOf(
        Prayer.FAJR,
        Prayer.SUNRISE,
        Prayer.DHUHA,
        Prayer.DHUHR,
        Prayer.ASR,
        Prayer.MAGHRIB,
        Prayer.ISHA,
    )

    fun reconcile(
        now: Instant,
        location: SharedLocationInfo,
        settings: SharedUserSettings,
        alarms: SharedAllAlarmSettings,
        language: AppLanguage,
        profileRevision: Long,
        deliveredKeys: Set<String>,
        astronomyCalculator: AstronomyCalculator,
        lastCheckedEpochMillis: Long? = null,
        missedGraceMillis: Long = DEFAULT_MISSED_GRACE_MILLIS,
    ): ReconciliationResult {
        if (alarms.alertsPaused) {
            return ReconciliationResult(emptyList(), emptyList(), emptyList(), null)
        }

        val tz = TimeZone.of(location.timeZoneId)
        val nowMillis = now.toEpochMilliseconds()
        val today = now.toLocalDateTime(tz).date
        val lookbackStart = lastCheckedEpochMillis ?: (nowMillis - 60_000L)

        val candidates = mutableListOf<PlannedAlertEvent>()

        for (dayOffset in 0..1) {
            val date = today.plus(DatePeriod(days = dayOffset))
            val record = PrayerScheduleCalculator.calculateDay(date, location, settings) ?: continue
            for (prayer in alertPrayers) {
                val config = alarms.getConfigForPrayer(prayer)
                if (!config.isEnabled) continue
                val targetInstant = record.getInstantForPrayer(prayer) ?: continue
                val targetMillis = targetInstant.toEpochMilliseconds()
                val formattedTime = formatTime(targetInstant, tz)
                val prayerName = localizedPrayerName(prayer, language)

                if (config.preReminderMinutes > 0) {
                    val fireAt = targetMillis - config.preReminderMinutes * 60_000L
                    val key = "${date}_${PlannedEventKind.PRE_ADHAN}_${prayer.name}_m${config.preReminderMinutes}_r$profileRevision"
                    val (title, body) = formatPreAdhanCopy(
                        prayerName = prayerName,
                        minutesBefore = config.preReminderMinutes,
                        formattedTime = formattedTime,
                        locationName = location.name,
                        language = language,
                    )
                    candidates.add(
                        PlannedAlertEvent(
                            idempotencyKey = key,
                            fireAtEpochMillis = fireAt,
                            eventEpochMillis = targetMillis,
                            kind = PlannedEventKind.PRE_ADHAN,
                            prayer = prayer,
                            title = title,
                            body = body,
                            soundType = SharedAdhanSoundType.BEEP_NOTIFICATION,
                            leadMinutes = config.preReminderMinutes,
                        ),
                    )
                }

                val adhanKey = "${date}_${PlannedEventKind.ADHAN}_${prayer.name}_r$profileRevision"
                val (adhanTitle, adhanBody) = formatAdhanCopy(
                    prayerName = prayerName,
                    formattedTime = formattedTime,
                    locationName = location.name,
                    voice = config.adhanVoice,
                    soundType = config.soundType,
                    language = language,
                )
                candidates.add(
                    PlannedAlertEvent(
                        idempotencyKey = adhanKey,
                        fireAtEpochMillis = targetMillis,
                        eventEpochMillis = targetMillis,
                        kind = PlannedEventKind.ADHAN,
                        prayer = prayer,
                        title = adhanTitle,
                        body = adhanBody,
                        soundType = config.soundType,
                        adhanVoice = config.adhanVoice,
                        customAudioPath = config.customAudioPath,
                    ),
                )
            }
        }

        val skyEvents = astronomyCalculator.getUpcomingEvents(location, nowMillis - 86_400_000L, days = 4)
        for (sky in skyEvents) {
            if (!alarms.celestialAlerts.isEnabled(sky.type)) continue
            val lead = alarms.celestialAlerts.minutesBefore.coerceIn(0, 60)
            val fireAt = sky.epochMillis - lead * 60_000L
            val fireDate = Instant.fromEpochMilliseconds(sky.epochMillis).toLocalDateTime(tz).date
            val key = "${fireDate}_${PlannedEventKind.CELESTIAL}_${sky.type.name}_m${lead}_r$profileRevision"
            val formattedTime = formatTime(Instant.fromEpochMilliseconds(sky.epochMillis), tz)
            val (title, body) = formatCelestialCopy(sky.type, lead, formattedTime, location.name, language)
            candidates.add(
                PlannedAlertEvent(
                    idempotencyKey = key,
                    fireAtEpochMillis = fireAt,
                    eventEpochMillis = sky.epochMillis,
                    kind = PlannedEventKind.CELESTIAL,
                    celestialType = sky.type,
                    title = title,
                    body = body,
                    soundType = SharedAdhanSoundType.BEEP_NOTIFICATION,
                    leadMinutes = lead,
                ),
            )
        }

        val upcoming = mutableListOf<PlannedAlertEvent>()
        val dueNow = mutableListOf<PlannedAlertEvent>()
        val missed = mutableListOf<PlannedAlertEvent>()

        for (event in candidates.distinctBy { it.idempotencyKey }.sortedBy { it.fireAtEpochMillis }) {
            if (event.idempotencyKey in deliveredKeys) continue

            when {
                event.fireAtEpochMillis > nowMillis -> upcoming.add(event)
                nowMillis - event.fireAtEpochMillis <= DUE_WINDOW_MILLIS -> dueNow.add(event)
                event.fireAtEpochMillis >= lookbackStart -> {
                    val stale = nowMillis - event.fireAtEpochMillis > missedGraceMillis
                    missed.add(event.copy(suppressAudioBecauseStale = stale))
                }
            }
        }

        return ReconciliationResult(
            upcomingEvents = upcoming,
            dueNowEvents = dueNow,
            missedEvents = missed,
            nextWakeAtEpochMillis = upcoming.firstOrNull()?.fireAtEpochMillis,
        )
    }

    fun formatTime(instant: Instant, timeZone: TimeZone): String {
        val local = instant.toLocalDateTime(timeZone)
        val hh = local.hour.toString().padStart(2, '0')
        val mm = local.minute.toString().padStart(2, '0')
        return "$hh:$mm"
    }

    fun localizedPrayerName(prayer: Prayer, language: AppLanguage): String = when (language) {
        AppLanguage.ENGLISH -> when (prayer) {
            Prayer.IMSAK -> "Imsak"
            Prayer.FAJR -> "Fajr"
            Prayer.SUNRISE -> "Sunrise"
            Prayer.DHUHA -> "Dhuha"
            Prayer.DHUHR -> "Dhuhr"
            Prayer.ASR -> "Asr"
            Prayer.MAGHRIB -> "Maghrib"
            Prayer.ISHA -> "Isha"
            Prayer.MIDNIGHT -> "Midnight"
            Prayer.TAHAJJUD -> "Tahajjud"
        }
        AppLanguage.INDONESIAN -> when (prayer) {
            Prayer.IMSAK -> "Imsak"
            Prayer.FAJR -> "Subuh"
            Prayer.SUNRISE -> "Terbit"
            Prayer.DHUHA -> "Dhuha"
            Prayer.DHUHR -> "Dzuhur"
            Prayer.ASR -> "Ashar"
            Prayer.MAGHRIB -> "Maghrib"
            Prayer.ISHA -> "Isya"
            Prayer.MIDNIGHT -> "Tengah Malam"
            Prayer.TAHAJJUD -> "Tahajjud"
        }
    }

    private fun formatPreAdhanCopy(
        prayerName: String,
        minutesBefore: Int,
        formattedTime: String,
        locationName: String,
        language: AppLanguage,
    ): Pair<String, String> = when (language) {
        AppLanguage.ENGLISH -> {
            val unit = if (minutesBefore == 1) "minute" else "minutes"
            "$minutesBefore $unit until $prayerName" to "$prayerName is at $formattedTime in $locationName."
        }
        AppLanguage.INDONESIAN -> {
            "$minutesBefore menit menuju $prayerName" to "Waktu $prayerName pukul $formattedTime di $locationName."
        }
    }

    private fun formatAdhanCopy(
        prayerName: String,
        formattedTime: String,
        locationName: String,
        voice: SharedAdhanVoice,
        soundType: SharedAdhanSoundType,
        language: AppLanguage,
    ): Pair<String, String> = when (language) {
        AppLanguage.ENGLISH -> {
            val detail = when (soundType) {
                SharedAdhanSoundType.FULL_ADHAN, SharedAdhanSoundType.SHORT_TAKBEER -> "$locationName • ${voice.titleEn}"
                SharedAdhanSoundType.BEEP_NOTIFICATION -> "$locationName • Notification chime"
                SharedAdhanSoundType.SILENT -> "$locationName • Silent reminder"
            }
            "$prayerName time — $formattedTime" to detail
        }
        AppLanguage.INDONESIAN -> {
            val detail = when (soundType) {
                SharedAdhanSoundType.FULL_ADHAN, SharedAdhanSoundType.SHORT_TAKBEER -> "$locationName • ${voice.titleId}"
                SharedAdhanSoundType.BEEP_NOTIFICATION -> "$locationName • Nada singkat"
                SharedAdhanSoundType.SILENT -> "$locationName • Tanpa suara"
            }
            "Waktu $prayerName — $formattedTime" to detail
        }
    }

    private fun formatCelestialCopy(
        type: SharedSkyEventType,
        leadMinutes: Int,
        formattedTime: String,
        locationName: String,
        language: AppLanguage,
    ): Pair<String, String> {
        val label = when (language) {
            AppLanguage.ENGLISH -> when (type) {
                SharedSkyEventType.GOLDEN_HOUR_MORNING_START -> "Morning Golden Hour"
                SharedSkyEventType.GOLDEN_HOUR_EVENING_START -> "Evening Golden Hour"
                SharedSkyEventType.BLUE_HOUR_MORNING_START -> "Morning Blue Hour"
                SharedSkyEventType.BLUE_HOUR_EVENING_START -> "Evening Blue Hour"
                SharedSkyEventType.MOONRISE -> "Moonrise"
                SharedSkyEventType.MOONSET -> "Moonset"
                SharedSkyEventType.FULL_MOON -> "Full Moon"
                SharedSkyEventType.NEW_MOON -> "New Moon"
                else -> type.name
            }
            AppLanguage.INDONESIAN -> when (type) {
                SharedSkyEventType.GOLDEN_HOUR_MORNING_START -> "Golden Hour Pagi"
                SharedSkyEventType.GOLDEN_HOUR_EVENING_START -> "Golden Hour Sore"
                SharedSkyEventType.BLUE_HOUR_MORNING_START -> "Blue Hour Pagi"
                SharedSkyEventType.BLUE_HOUR_EVENING_START -> "Blue Hour Sore"
                SharedSkyEventType.MOONRISE -> "Bulan Terbit"
                SharedSkyEventType.MOONSET -> "Bulan Terbenam"
                SharedSkyEventType.FULL_MOON -> "Bulan Purnama"
                SharedSkyEventType.NEW_MOON -> "Bulan Baru"
                else -> type.name
            }
        }
        return when (language) {
            AppLanguage.ENGLISH -> {
                val title = if (leadMinutes > 0) "$label in $leadMinutes min" else "$label at $formattedTime"
                title to "$locationName • Sky event at $formattedTime"
            }
            AppLanguage.INDONESIAN -> {
                val title = if (leadMinutes > 0) "$label dalam $leadMinutes menit" else "$label pukul $formattedTime"
                title to "$locationName • Peristiwa langit pukul $formattedTime"
            }
        }
    }
}
