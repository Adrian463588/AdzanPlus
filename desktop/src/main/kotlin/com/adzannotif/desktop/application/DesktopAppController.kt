package com.adzannotif.desktop.application

import com.adzannotif.core.astronomy.AstronomyEngine
import com.adzannotif.core.astronomy.AstronomyResourceLoader
import com.adzannotif.core.astronomy.HijriDate
import com.adzannotif.core.prayer.CalculationMethod
import com.adzannotif.core.prayer.HighLatitudeRule
import com.adzannotif.core.prayer.Madhab
import com.adzannotif.core.prayer.Prayer
import com.adzannotif.core.prayer.Qibla
import com.adzannotif.desktop.data.BoundsSanitizer
import com.adzannotif.desktop.data.DesktopAppPreferences
import com.adzannotif.desktop.data.DesktopPreferencesStore
import com.adzannotif.desktop.data.NominatimGeocoder
import com.adzannotif.desktop.data.OsmTileRepository
import com.adzannotif.desktop.data.WidgetGeometry
import com.adzannotif.desktop.platform.DesktopGeolocationResult
import com.adzannotif.desktop.platform.DesktopPlatformBundle
import com.adzannotif.desktop.platform.NotificationDispatchResult
import com.adzannotif.desktop.platform.NotificationPermissionStatus
import com.adzannotif.shared.domain.AppLanguage
import com.adzannotif.shared.domain.AstronomyCalculator
import com.adzannotif.shared.domain.MoonCycleDay
import com.adzannotif.shared.domain.OfflineCityCatalog
import com.adzannotif.shared.domain.PrayerScheduleCalculator
import com.adzannotif.shared.domain.SharedAdhanSoundType
import com.adzannotif.shared.domain.SharedAdhanVoice
import com.adzannotif.shared.domain.SharedCalendarDay
import com.adzannotif.shared.domain.SharedCelestialAlertType
import com.adzannotif.shared.domain.SharedLocationInfo
import com.adzannotif.shared.domain.SharedMoonInfo
import com.adzannotif.shared.domain.SharedPrayerTimeRecord
import com.adzannotif.shared.domain.SharedSkyEvent
import com.adzannotif.shared.domain.SharedStarMapData
import com.adzannotif.shared.domain.SharedSunInfo
import com.adzannotif.shared.domain.SharedThemeMode
import com.adzannotif.shared.domain.SunArcSample
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

enum class DesktopTab {
    TODAY,
    SCHEDULE,
    QIBLA,
    OBSERVATORY,
    HIJRI_CALENDAR,
    SETTINGS,
}

enum class ObservatorySubTab {
    OVERVIEW,
    SUN_DETAIL,
    MOON_DETAIL,
    STAR_MAP,
    HIJRI_CALENDAR,
}

enum class SettingsSectionTab {
    LOCATION_METHOD,
    PRAYERS_REMINDERS,
    ADHAN_AUDIO,
    CELESTIAL_ALERTS,
    WIDGETS_SYSTEM,
}

data class DesktopUiState(
    val preferences: DesktopAppPreferences = DesktopAppPreferences(),
    val activeTab: DesktopTab = DesktopTab.TODAY,
    val observatorySubTab: ObservatorySubTab = ObservatorySubTab.OVERVIEW,
    val settingsTab: SettingsSectionTab = SettingsSectionTab.LOCATION_METHOD,
    val isMainWindowVisible: Boolean = true,
    val windowFocusRequestNonce: Long = 0L,
    val isLocationDialogOpen: Boolean = false,
    val todaySchedule: SharedPrayerTimeRecord? = null,
    val tomorrowSchedule: SharedPrayerTimeRecord? = null,
    val nextPrayer: Prayer? = null,
    val nextPrayerInstant: Instant? = null,
    val currentPrayer: Prayer? = null,
    val hijriToday: HijriDate? = null,
    val qibla: Qibla? = null,
    val sunInfo: SharedSunInfo? = null,
    val moonInfo: SharedMoonInfo? = null,
    val sunCurve: List<SunArcSample> = emptyList(),
    val moonCycle: List<MoonCycleDay> = emptyList(),
    val upcomingSkyEvents: List<SharedSkyEvent> = emptyList(),
    val starMapData: SharedStarMapData? = null,
    val calendarDays: List<SharedCalendarDay> = emptyList(),
    val selectedCalendarDay: SharedCalendarDay? = null,
    val monthlySchedule: List<SharedPrayerTimeRecord> = emptyList(),
    val scheduleYear: Int = 2026,
    val scheduleMonth: Int = 12,
    val calendarYear: Int = 2026,
    val calendarMonth: Int = 12,
    val starMapOffsetHours: Float = 0f,
    val sunScrubberMillis: Long? = null,
    val schedulerSnapshot: SchedulerSnapshot = SchedulerSnapshot(),
    val previewingVoice: SharedAdhanVoice? = null,
    val statusNotice: String? = null,
)

class DesktopAppController(
    private val store: DesktopPreferencesStore,
    private val platform: DesktopPlatformBundle,
    private val clock: Clock = Clock.System,
    private val onQuitRequested: () -> Unit = {},
    private val onStateSyncedToTray: (DesktopUiState) -> Unit = {},
) {
    private val astronomyEngine = AstronomyEngine(
        AstronomyResourceLoader { name ->
            Thread.currentThread().contextClassLoader
                .getResourceAsStream(name)
                ?.bufferedReader()
                ?.readText()
                ?: error("Missing astronomy asset: $name")
        },
    )
    val astronomyCalculator = AstronomyCalculator(astronomyEngine)
    val geocoder = NominatimGeocoder()
    val tileRepository = OsmTileRepository(store.dataDir().resolve("tile-cache"))

    fun detectCurrentLocation(): DesktopGeolocationResult =
        platform.locationProvider.detectCurrentLocation()

    fun openOsLocationSettings(): Boolean =
        platform.locationProvider.openOsLocationSettings()

    val scheduler = DiscreteAlertScheduler(
        store = store,
        notifier = platform.notifier,
        audioPlayer = platform.audioPlayer,
        astronomyCalculator = astronomyCalculator,
        clock = clock,
        onStateChanged = { refreshComputedState() },
    )

    private val _uiState = MutableStateFlow(DesktopUiState())
    val uiState: StateFlow<DesktopUiState> = _uiState.asStateFlow()

    fun start() {
        val loaded = store.load()
        val screens = BoundsSanitizer.currentMonitorBounds()
        val sanitized = loaded.copy(
            prayerWidget = BoundsSanitizer.clampToScreens(loaded.prayerWidget, screens),
            moonWidget = BoundsSanitizer.clampToScreens(loaded.moonWidget, screens),
            sunWidget = BoundsSanitizer.clampToScreens(loaded.sunWidget, screens),
            launchAtLogin = platform.autostart.isEnabled(),
        )
        store.save(sanitized)

        val now = clock.now()
        val tz = sanitized.userSettings.selectedLocation
            ?.let { runCatching { TimeZone.of(it.timeZoneId) }.getOrNull() }
            ?: TimeZone.currentSystemDefault()
        val today = now.toLocalDateTime(tz).date

        _uiState.value = _uiState.value.copy(
            preferences = sanitized,
            scheduleYear = today.year,
            scheduleMonth = today.monthNumber,
            calendarYear = today.year,
            calendarMonth = today.monthNumber,
        )

        Thread({
            platform.notifier.ensureRegistered()
        }, "adzan-notifier-reg").apply {
            isDaemon = true
            start()
        }
        platform.systemMonitor.start { reason ->
            scheduler.reconcile(reason)
        }
        scheduler.reconcile("startup")
        refreshComputedState()
    }

    fun shutdown() {
        platform.systemMonitor.stop()
        scheduler.shutdown()
    }

    fun quitApplication() {
        shutdown()
        onQuitRequested()
    }

    fun setMainWindowVisible(visible: Boolean) {
        val current = _uiState.value
        _uiState.value = if (visible) {
            current.copy(
                isMainWindowVisible = true,
                windowFocusRequestNonce = current.windowFocusRequestNonce + 1L,
            )
        } else {
            current.copy(isMainWindowVisible = false)
        }
    }

    fun selectTab(tab: DesktopTab) {
        val sub = if (tab == DesktopTab.HIJRI_CALENDAR) ObservatorySubTab.HIJRI_CALENDAR else _uiState.value.observatorySubTab
        _uiState.value = _uiState.value.copy(activeTab = tab, observatorySubTab = sub)
    }

    fun selectObservatorySubTab(subTab: ObservatorySubTab) {
        _uiState.value = _uiState.value.copy(
            activeTab = if (subTab == ObservatorySubTab.HIJRI_CALENDAR) DesktopTab.HIJRI_CALENDAR else DesktopTab.OBSERVATORY,
            observatorySubTab = subTab,
        )
    }

    fun selectSettingsTab(tab: SettingsSectionTab) {
        _uiState.value = _uiState.value.copy(settingsTab = tab)
    }

    fun openLocationDialog(open: Boolean) {
        _uiState.value = _uiState.value.copy(isLocationDialogOpen = open)
    }

    fun clearStatusNotice() {
        _uiState.value = _uiState.value.copy(statusNotice = null)
    }

    fun selectLocation(location: SharedLocationInfo) {
        mutatePreferences(bumpRevision = true, reconcileReason = "location-selected") { prefs ->
            val updatedSaved = (listOf(location) + prefs.savedLocations.filterNot { it.id == location.id }).take(12)
            prefs.copy(
                userSettings = prefs.userSettings.copy(selectedLocation = location),
                savedLocations = updatedSaved,
            )
        }
        _uiState.value = _uiState.value.copy(isLocationDialogOpen = false)
    }

    fun clearLocation() {
        mutatePreferences(bumpRevision = true, reconcileReason = "location-cleared") { prefs ->
            prefs.copy(userSettings = prefs.userSettings.copy(selectedLocation = null))
        }
    }

    fun deleteSavedLocation(id: String) {
        mutatePreferences(bumpRevision = false) { prefs ->
            prefs.copy(savedLocations = prefs.savedLocations.filterNot { it.id == id })
        }
    }

    fun saveCustomCoordinates(
        name: String,
        latitude: Double,
        longitude: Double,
        elevation: Double,
        timeZoneId: String,
    ) {
        saveMapLocation(
            name = name,
            country = "Custom Coordinates",
            latitude = latitude,
            longitude = longitude,
            elevation = elevation,
            timeZoneId = timeZoneId,
            isAutoDetected = false,
        )
    }

    fun saveMapLocation(
        name: String,
        country: String,
        latitude: Double,
        longitude: Double,
        elevation: Double,
        timeZoneId: String,
        isAutoDetected: Boolean,
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            _uiState.value = _uiState.value.copy(statusNotice = "Location name is required.")
            return
        }
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) {
            _uiState.value = _uiState.value.copy(statusNotice = "Latitude (-90..90) or longitude (-180..180) is out of range.")
            return
        }
        val validTz = runCatching { TimeZone.of(timeZoneId.trim()).id }.getOrElse {
            _uiState.value = _uiState.value.copy(statusNotice = "Invalid timezone ID: $timeZoneId")
            return
        }
        val slug = trimmed.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(32).ifEmpty { "pin" }
        val latKey = (latitude * 1000.0).toInt()
        val lonKey = (longitude * 1000.0).toInt()
        val loc = SharedLocationInfo(
            id = "map_${slug}_${latKey}_$lonKey",
            name = trimmed,
            country = country.trim().ifEmpty { "Custom Coordinates" },
            latitude = latitude,
            longitude = longitude,
            elevation = elevation,
            timeZoneId = validTz,
            isAutoDetected = isAutoDetected,
        )
        mutatePreferences(bumpRevision = true, reconcileReason = "location-selected") { prefs ->
            val updatedSaved = (listOf(loc) + prefs.savedLocations.filterNot { it.id == loc.id }).take(12)
            prefs.copy(
                userSettings = prefs.userSettings.copy(
                    selectedLocation = loc,
                    useAutoLocation = isAutoDetected,
                ),
                savedLocations = updatedSaved,
            )
        }
        _uiState.value = _uiState.value.copy(isLocationDialogOpen = false)
    }

    fun setCalculationMethod(method: CalculationMethod) {
        mutatePreferences(bumpRevision = true, reconcileReason = "method-changed") { prefs ->
            prefs.copy(userSettings = prefs.userSettings.copy(calculationMethod = method))
        }
    }

    fun setCustomCalculationParams(
        fajrAngle: Double,
        ishaAngle: Double,
        ishaInterval: Int,
        maghribAngle: Double = 0.0,
    ) {
        mutatePreferences(bumpRevision = true, reconcileReason = "custom-method-changed") { prefs ->
            prefs.copy(
                userSettings = prefs.userSettings.copy(
                    calculationMethod = CalculationMethod.CUSTOM,
                    customFajrAngle = fajrAngle.coerceIn(10.0, 24.0),
                    customIshaAngle = ishaAngle.coerceIn(0.0, 24.0),
                    customIshaInterval = ishaInterval.coerceIn(0, 150),
                    customMaghribAngle = maghribAngle.coerceIn(0.0, 12.0),
                ),
            )
        }
    }

    fun setMadhab(madhab: Madhab) {
        mutatePreferences(bumpRevision = true, reconcileReason = "madhab-changed") { prefs ->
            prefs.copy(userSettings = prefs.userSettings.copy(madhab = madhab))
        }
    }

    fun setHighLatitudeRule(rule: HighLatitudeRule) {
        mutatePreferences(bumpRevision = true, reconcileReason = "high-lat-changed") { prefs ->
            prefs.copy(userSettings = prefs.userSettings.copy(highLatitudeRule = rule))
        }
    }

    fun setPrayerAdjustment(prayer: Prayer, minutes: Int) {
        val clamped = minutes.coerceIn(-60, 60)
        mutatePreferences(bumpRevision = true, reconcileReason = "adjustment-changed") { prefs ->
            val u = prefs.userSettings
            val updated = when (prayer) {
                Prayer.IMSAK -> u.copy(ihtiyatMinutes = clamped)
                Prayer.FAJR -> u.copy(fajrAdjustment = clamped)
                Prayer.DHUHR -> u.copy(dhuhrAdjustment = clamped)
                Prayer.ASR -> u.copy(asrAdjustment = clamped)
                Prayer.MAGHRIB -> u.copy(maghribAdjustment = clamped)
                Prayer.ISHA -> u.copy(ishaAdjustment = clamped)
                else -> u
            }
            prefs.copy(userSettings = updated)
        }
    }

    fun togglePrayerEnabled(prayer: Prayer, enabled: Boolean? = null) {
        mutatePreferences(bumpRevision = true, reconcileReason = "prayer-toggle") { prefs ->
            val current = prefs.alarmSettings.getConfigForPrayer(prayer)
            val target = enabled ?: !current.isEnabled
            prefs.copy(alarmSettings = prefs.alarmSettings.updateConfig(current.copy(isEnabled = target)))
        }
    }

    fun setPrayerSoundType(prayer: Prayer, soundType: SharedAdhanSoundType) {
        mutatePreferences(bumpRevision = true, reconcileReason = "sound-type-changed") { prefs ->
            val current = prefs.alarmSettings.getConfigForPrayer(prayer)
            prefs.copy(alarmSettings = prefs.alarmSettings.updateConfig(current.copy(soundType = soundType)))
        }
    }

    fun setPrayerAdhanVoice(prayer: Prayer, voice: SharedAdhanVoice) {
        mutatePreferences(bumpRevision = true, reconcileReason = "voice-changed") { prefs ->
            val current = prefs.alarmSettings.getConfigForPrayer(prayer)
            prefs.copy(alarmSettings = prefs.alarmSettings.updateConfig(current.copy(adhanVoice = voice)))
        }
    }

    fun setPrayerCustomAudio(prayer: Prayer, path: String?) {
        mutatePreferences(bumpRevision = true, reconcileReason = "custom-audio-changed") { prefs ->
            val current = prefs.alarmSettings.getConfigForPrayer(prayer)
            prefs.copy(alarmSettings = prefs.alarmSettings.updateConfig(current.copy(customAudioPath = path)))
        }
    }

    fun setPrayerPreReminder(prayer: Prayer, minutes: Int) {
        mutatePreferences(bumpRevision = true, reconcileReason = "pre-reminder-changed") { prefs ->
            val current = prefs.alarmSettings.getConfigForPrayer(prayer)
            prefs.copy(alarmSettings = prefs.alarmSettings.updateConfig(current.copy(preReminderMinutes = minutes.coerceIn(0, 60))))
        }
    }

    fun setCelestialAlert(type: SharedCelestialAlertType, enabled: Boolean) {
        mutatePreferences(bumpRevision = true, reconcileReason = "celestial-alert-changed") { prefs ->
            prefs.copy(
                alarmSettings = prefs.alarmSettings.copy(
                    celestialAlerts = prefs.alarmSettings.celestialAlerts.withEnabled(type, enabled),
                ),
            )
        }
    }

    fun setCelestialOffset(minutes: Int) {
        mutatePreferences(bumpRevision = true, reconcileReason = "celestial-offset-changed") { prefs ->
            prefs.copy(
                alarmSettings = prefs.alarmSettings.copy(
                    celestialAlerts = prefs.alarmSettings.celestialAlerts.copy(minutesBefore = minutes.coerceIn(0, 60)),
                ),
            )
        }
    }

    fun togglePauseAlerts() {
        mutatePreferences(bumpRevision = true, reconcileReason = "pause-toggled") { prefs ->
            prefs.copy(alarmSettings = prefs.alarmSettings.copy(alertsPaused = !prefs.alarmSettings.alertsPaused))
        }
    }

    fun setThemeMode(mode: SharedThemeMode) {
        mutatePreferences(bumpRevision = false) { prefs ->
            prefs.copy(userSettings = prefs.userSettings.copy(themeMode = mode))
        }
    }

    fun setLanguage(language: AppLanguage) {
        mutatePreferences(bumpRevision = true, reconcileReason = "language-changed") { prefs ->
            prefs.copy(userSettings = prefs.userSettings.copy(language = language))
        }
    }

    fun setAudioVolume(percent: Int) {
        mutatePreferences(bumpRevision = false) { prefs ->
            prefs.copy(audioVolumePercent = percent.coerceIn(0, 100))
        }
    }

    fun toggleAudioMuted(muted: Boolean? = null) {
        mutatePreferences(bumpRevision = false) { prefs ->
            val target = muted ?: !prefs.audioMuted
            if (target) {
                platform.audioPlayer.stop()
            }
            prefs.copy(audioMuted = target)
        }
    }

    fun setMissedGraceMinutes(minutes: Int) {
        mutatePreferences(bumpRevision = false) { prefs ->
            prefs.copy(missedGraceMinutes = minutes.coerceIn(1, 120))
        }
    }

    fun setMinimizeToTray(enabled: Boolean) {
        mutatePreferences(bumpRevision = false) { prefs ->
            prefs.copy(minimizeToTrayOnClose = enabled)
        }
    }

    fun setLaunchAtLogin(enabled: Boolean) {
        val startMin = _uiState.value.preferences.startMinimizedAtLogin
        val result = platform.autostart.setEnabled(enabled, startMin)
        if (result.isSuccess) {
            mutatePreferences(bumpRevision = false) { prefs ->
                prefs.copy(launchAtLogin = enabled)
            }
        } else {
            _uiState.value = _uiState.value.copy(
                statusNotice = "Startup setting failed: ${result.exceptionOrNull()?.message ?: "unknown error"}",
            )
        }
    }

    fun setStartMinimizedAtLogin(enabled: Boolean) {
        mutatePreferences(bumpRevision = false) { prefs ->
            prefs.copy(startMinimizedAtLogin = enabled)
        }
        if (_uiState.value.preferences.launchAtLogin) {
            platform.autostart.setEnabled(true, enabled)
        }
    }

    fun notificationPermissionStatus(): NotificationPermissionStatus = platform.notifier.permissionStatus()

    fun requestNotificationPermission(): NotificationPermissionStatus {
        val status = platform.notifier.requestPermission()
        val notice = when (status) {
            NotificationPermissionStatus.GRANTED -> "Notifications are enabled in macOS Notification Center."
            NotificationPermissionStatus.DENIED -> "Notifications are turned off in System Settings. Enable banners there to receive Adhan alerts."
            NotificationPermissionStatus.NOT_DETERMINED -> "Respond to the macOS notification prompt when it appears."
            NotificationPermissionStatus.UNAVAILABLE -> "Native Notification Center authorization is active in the bundled macOS app."
        }
        _uiState.value = _uiState.value.copy(statusNotice = notice)
        return status
    }

    fun openSystemNotificationSettings() {
        if (!platform.notifier.openSystemNotificationSettings()) {
            _uiState.value = _uiState.value.copy(
                statusNotice = "Open System Settings -> Notifications -> AdzanNotif to allow Time Sensitive alerts.",
            )
        }
    }

    fun togglePrayerWidget(visible: Boolean? = null) {
        mutatePreferences(bumpRevision = false) { prefs ->
            prefs.copy(prayerWidget = prefs.prayerWidget.copy(visible = visible ?: !prefs.prayerWidget.visible))
        }
    }

    fun togglePrayerWidgetCompact() {
        mutatePreferences(bumpRevision = false) { prefs ->
            val compact = !prefs.prayerWidget.compactMode
            prefs.copy(
                prayerWidget = prefs.prayerWidget.copy(
                    compactMode = compact,
                    width = if (compact) 320 else 360,
                    height = if (compact) 146 else 430,
                ),
            )
        }
    }

    fun togglePrayerWidgetAlwaysOnTop() {
        mutatePreferences(bumpRevision = false) { prefs ->
            prefs.copy(prayerWidget = prefs.prayerWidget.copy(alwaysOnTop = !prefs.prayerWidget.alwaysOnTop))
        }
    }

    fun toggleWidgetAlwaysOnTop(kind: String) {
        mutatePreferences(bumpRevision = false) { prefs ->
            when (kind) {
                "prayer" -> prefs.copy(prayerWidget = prefs.prayerWidget.copy(alwaysOnTop = !prefs.prayerWidget.alwaysOnTop))
                "moon" -> prefs.copy(moonWidget = prefs.moonWidget.copy(alwaysOnTop = !prefs.moonWidget.alwaysOnTop))
                "sun" -> prefs.copy(sunWidget = prefs.sunWidget.copy(alwaysOnTop = !prefs.sunWidget.alwaysOnTop))
                else -> prefs
            }
        }
    }

    fun toggleWidgetLocked(kind: String) {
        mutatePreferences(bumpRevision = false) { prefs ->
            when (kind) {
                "prayer" -> prefs.copy(prayerWidget = prefs.prayerWidget.copy(locked = !prefs.prayerWidget.locked))
                "moon" -> prefs.copy(moonWidget = prefs.moonWidget.copy(locked = !prefs.moonWidget.locked))
                "sun" -> prefs.copy(sunWidget = prefs.sunWidget.copy(locked = !prefs.sunWidget.locked))
                else -> prefs
            }
        }
    }

    fun setWidgetOpacity(kind: String, opacity: Float) {
        val clamped = opacity.coerceIn(0.45f, 1.0f)
        mutatePreferences(bumpRevision = false) { prefs ->
            when (kind) {
                "prayer" -> prefs.copy(prayerWidget = prefs.prayerWidget.copy(opacity = clamped))
                "moon" -> prefs.copy(moonWidget = prefs.moonWidget.copy(opacity = clamped))
                "sun" -> prefs.copy(sunWidget = prefs.sunWidget.copy(opacity = clamped))
                else -> prefs
            }
        }
    }

    fun resetWidgetPositions() {
        val screens = BoundsSanitizer.currentMonitorBounds()
        mutatePreferences(bumpRevision = false) { prefs ->
            val prayerW = if (prefs.prayerWidget.compactMode) 320 else 360
            val prayerH = if (prefs.prayerWidget.compactMode) 146 else 430
            prefs.copy(
                prayerWidget = BoundsSanitizer.clampToScreens(
                    prefs.prayerWidget.copy(x = 40, y = 64, width = prayerW, height = prayerH, locked = false),
                    screens,
                ),
                moonWidget = BoundsSanitizer.clampToScreens(
                    prefs.moonWidget.copy(x = 420, y = 64, width = 264, height = 176, locked = false),
                    screens,
                ),
                sunWidget = BoundsSanitizer.clampToScreens(
                    prefs.sunWidget.copy(x = 420, y = 260, width = 264, height = 176, locked = false),
                    screens,
                ),
            )
        }
        _uiState.value = _uiState.value.copy(statusNotice = "Widget positions reset to your primary display.")
    }

    fun showStatusNotice(message: String) {
        _uiState.value = _uiState.value.copy(statusNotice = message)
    }

    fun toggleMoonWidget(visible: Boolean? = null) {
        mutatePreferences(bumpRevision = false) { prefs ->
            prefs.copy(moonWidget = prefs.moonWidget.copy(visible = visible ?: !prefs.moonWidget.visible))
        }
    }

    fun toggleSunWidget(visible: Boolean? = null) {
        mutatePreferences(bumpRevision = false) { prefs ->
            prefs.copy(sunWidget = prefs.sunWidget.copy(visible = visible ?: !prefs.sunWidget.visible))
        }
    }

    fun updateWidgetGeometry(kind: String, updated: WidgetGeometry) {
        val clamped = BoundsSanitizer.clampToScreens(updated, BoundsSanitizer.currentMonitorBounds())
        mutatePreferences(bumpRevision = false) { prefs ->
            when (kind) {
                "prayer" -> prefs.copy(prayerWidget = clamped)
                "moon" -> prefs.copy(moonWidget = clamped)
                "sun" -> prefs.copy(sunWidget = clamped)
                else -> prefs
            }
        }
    }

    fun previewAdhanVoice(voice: SharedAdhanVoice) {
        if (_uiState.value.previewingVoice == voice) {
            platform.audioPlayer.stop()
            _uiState.value = _uiState.value.copy(previewingVoice = null)
            return
        }
        val volume = _uiState.value.preferences.audioVolumePercent
        val res = if (voice == SharedAdhanVoice.SYSTEM_DEFAULT) {
            platform.audioPlayer.playChime(volume)
        } else {
            platform.audioPlayer.playBundledResource("audio/${voice.rawResName}.mp3", volume) {
                _uiState.value = _uiState.value.copy(previewingVoice = null)
            }
        }
        if (res.isSuccess) {
            _uiState.value = _uiState.value.copy(
                previewingVoice = if (voice == SharedAdhanVoice.SYSTEM_DEFAULT) null else voice,
            )
        } else {
            _uiState.value = _uiState.value.copy(
                previewingVoice = null,
                statusNotice = res.exceptionOrNull()?.message ?: "Unable to play audio",
            )
        }
    }

    fun stopActiveAdhan() {
        scheduler.stopActiveAlert()
        _uiState.value = _uiState.value.copy(previewingVoice = null)
    }

    fun snoozeActiveAdhan(minutes: Int = 10) {
        scheduler.snoozeActiveAlert(minutes)
    }

    fun sendTestNotification() {
        val res = scheduler.triggerTestNotification()
        val msg = when (res) {
            is NotificationDispatchResult.Delivered -> "Sent via ${res.backend}"
            is NotificationDispatchResult.Failed -> "Notification failed: ${res.reason}"
        }
        _uiState.value = _uiState.value.copy(statusNotice = msg)
        refreshComputedState()
    }

    fun changeScheduleMonth(delta: Int) {
        val current = LocalDate(_uiState.value.scheduleYear, _uiState.value.scheduleMonth, 1)
        val shifted = current.plus(DatePeriod(months = delta))
        _uiState.value = _uiState.value.copy(scheduleYear = shifted.year, scheduleMonth = shifted.monthNumber)
        refreshComputedState()
    }

    fun changeCalendarMonth(delta: Int) {
        val current = LocalDate(_uiState.value.calendarYear, _uiState.value.calendarMonth, 1)
        val shifted = current.plus(DatePeriod(months = delta))
        _uiState.value = _uiState.value.copy(
            calendarYear = shifted.year,
            calendarMonth = shifted.monthNumber,
            selectedCalendarDay = null,
        )
        refreshComputedState()
    }

    fun selectCalendarDay(day: SharedCalendarDay?) {
        _uiState.value = _uiState.value.copy(selectedCalendarDay = day)
    }

    fun setStarMapOffsetHours(offsetHours: Float) {
        _uiState.value = _uiState.value.copy(starMapOffsetHours = offsetHours.coerceIn(-12f, 12f))
        refreshStarMapOnly()
    }

    fun setSunScrubberMillis(epochMillis: Long?) {
        _uiState.value = _uiState.value.copy(sunScrubberMillis = epochMillis)
    }

    fun refreshComputedState() {
        val prefs = store.load()
        val loc = prefs.userSettings.selectedLocation
        val current = _uiState.value

        if (loc == null) {
            val cleared = current.copy(
                preferences = prefs,
                todaySchedule = null,
                tomorrowSchedule = null,
                nextPrayer = null,
                nextPrayerInstant = null,
                currentPrayer = null,
                hijriToday = null,
                qibla = null,
                sunInfo = null,
                moonInfo = null,
                sunCurve = emptyList(),
                moonCycle = emptyList(),
                upcomingSkyEvents = emptyList(),
                starMapData = null,
                calendarDays = emptyList(),
                monthlySchedule = emptyList(),
                schedulerSnapshot = scheduler.snapshot.value,
            )
            _uiState.value = cleared
            onStateSyncedToTray(cleared)
            return
        }

        val tz = TimeZone.of(loc.timeZoneId)
        val now = clock.now()
        val nowMillis = now.toEpochMilliseconds()
        val today = now.toLocalDateTime(tz).date
        val tomorrow = today.plus(DatePeriod(days = 1))

        val todaySched = PrayerScheduleCalculator.calculateDay(today, loc, prefs.userSettings)
        val tomorrowSched = PrayerScheduleCalculator.calculateDay(tomorrow, loc, prefs.userSettings)

        val nextPair = todaySched?.findNextPrayer(now)
            ?: tomorrowSched?.let { Prayer.FAJR to it.fajr }
        val currPrayer = todaySched?.findCurrentPrayer(now)
        val hijri = runCatching { astronomyCalculator.getHijriDate(nowMillis, loc.timeZoneId) }.getOrNull()
        val qibla = PrayerScheduleCalculator.calculateQibla(loc)

        val sun = runCatching { astronomyCalculator.getSunInfo(loc, nowMillis) }.getOrNull()
        val moon = runCatching { astronomyCalculator.getMoonInfo(loc, nowMillis) }.getOrNull()
        val sunCurve = runCatching { astronomyCalculator.getSunDayCurve(loc, nowMillis, stepMinutes = 20) }.getOrDefault(emptyList())
        val moonCycle = runCatching { astronomyCalculator.getMoonCycle(loc, nowMillis, days = 30) }.getOrDefault(emptyList())
        val upcomingSky = runCatching {
            astronomyCalculator.getUpcomingEvents(loc, nowMillis, days = 3).filter { it.epochMillis >= nowMillis }.take(12)
        }.getOrDefault(emptyList())
        val starOffsetMs = (current.starMapOffsetHours * 3_600_000L).toLong()
        val starData = runCatching { astronomyCalculator.getStarMapData(loc, nowMillis + starOffsetMs) }.getOrNull()

        val monthly = PrayerScheduleCalculator.calculateMonth(current.scheduleYear, current.scheduleMonth, loc, prefs.userSettings)
        val calDays = runCatching {
            astronomyCalculator.getMonthCalendar(loc, current.calendarYear, current.calendarMonth, prefs.userSettings, today)
        }.getOrDefault(emptyList())

        val selectedCal = current.selectedCalendarDay?.let { prev ->
            calDays.firstOrNull {
                it.gregorianYear == prev.gregorianYear &&
                    it.gregorianMonth == prev.gregorianMonth &&
                    it.gregorianDay == prev.gregorianDay
            }
        } ?: calDays.firstOrNull { it.isToday } ?: calDays.firstOrNull()

        val nextState = current.copy(
            preferences = prefs,
            todaySchedule = todaySched,
            tomorrowSchedule = tomorrowSched,
            nextPrayer = nextPair?.first,
            nextPrayerInstant = nextPair?.second,
            currentPrayer = currPrayer,
            hijriToday = hijri,
            qibla = qibla,
            sunInfo = sun,
            moonInfo = moon,
            sunCurve = sunCurve,
            moonCycle = moonCycle,
            upcomingSkyEvents = upcomingSky,
            starMapData = starData,
            calendarDays = calDays,
            selectedCalendarDay = selectedCal,
            monthlySchedule = monthly,
            schedulerSnapshot = scheduler.snapshot.value,
        )
        _uiState.value = nextState
        onStateSyncedToTray(nextState)
    }

    private fun refreshStarMapOnly() {
        val current = _uiState.value
        val loc = current.preferences.userSettings.selectedLocation ?: return
        val targetMillis = clock.now().toEpochMilliseconds() + (current.starMapOffsetHours * 3_600_000L).toLong()
        val starData = runCatching { astronomyCalculator.getStarMapData(loc, targetMillis) }.getOrNull()
        _uiState.value = current.copy(starMapData = starData)
    }

    private fun mutatePreferences(
        bumpRevision: Boolean,
        reconcileReason: String? = null,
        transform: (DesktopAppPreferences) -> DesktopAppPreferences,
    ) {
        val current = store.load()
        val transformed = transform(current)
        val updated = if (bumpRevision) transformed.copy(profileRevision = current.profileRevision + 1) else transformed
        store.save(updated)
        if (reconcileReason != null) {
            scheduler.reconcile(reconcileReason)
        }
        refreshComputedState()
    }
}
