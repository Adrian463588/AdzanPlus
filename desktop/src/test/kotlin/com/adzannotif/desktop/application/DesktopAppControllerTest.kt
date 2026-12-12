package com.adzannotif.desktop.application

import com.adzannotif.core.prayer.CalculationMethod
import com.adzannotif.core.prayer.Prayer
import com.adzannotif.desktop.data.DesktopPreferencesStore
import com.adzannotif.desktop.platform.DesktopAudioPlayer
import com.adzannotif.desktop.platform.DesktopAutostart
import com.adzannotif.desktop.platform.DesktopNotifier
import com.adzannotif.desktop.platform.DesktopOs
import com.adzannotif.desktop.platform.DesktopPlatformBundle
import com.adzannotif.desktop.platform.DesktopSystemEventMonitor
import com.adzannotif.desktop.platform.NotificationDispatchResult
import com.adzannotif.shared.domain.AppLanguage
import com.adzannotif.shared.domain.OfflineCityCatalog
import com.adzannotif.shared.domain.SharedCelestialAlertType
import com.adzannotif.shared.domain.SharedThemeMode
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopAppControllerTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeNotifier : DesktopNotifier {
        val sent = mutableListOf<Triple<String, String, Boolean>>()
        override fun ensureRegistered(): Result<Unit> = Result.success(Unit)
        override fun sendNotification(id: String, title: String, body: String, isAlarm: Boolean): NotificationDispatchResult {
            sent.add(Triple(title, body, isAlarm))
            return NotificationDispatchResult.Delivered("FakeNotifier")
        }
        override fun backendName(): String = "FakeNotifier"
    }

    private class FakeAudioPlayer : DesktopAudioPlayer {
        var active = false
        var lastResource: String? = null
        override fun playBundledResource(resourcePath: String, volumePercent: Int, onCompleted: () -> Unit): Result<Unit> {
            active = true
            lastResource = resourcePath
            return Result.success(Unit)
        }
        override fun playCustomFile(filePath: String, volumePercent: Int, onCompleted: () -> Unit): Result<Unit> {
            active = true
            lastResource = filePath
            return Result.success(Unit)
        }
        override fun playChime(volumePercent: Int): Result<Unit> = Result.success(Unit)
        override fun stop() { active = false }
        override fun isPlaying(): Boolean = active
    }

    private class FakeAutostart : DesktopAutostart {
        var enabled = false
        override fun isEnabled(): Boolean = enabled
        override fun setEnabled(enabled: Boolean): Result<Unit> {
            this.enabled = enabled
            return Result.success(Unit)
        }
    }

    private class FakeMonitor : DesktopSystemEventMonitor {
        var callback: ((String) -> Unit)? = null
        override fun start(onSystemEvent: (String) -> Unit) { callback = onSystemEvent }
        override fun stop() { callback = null }
    }

    @Test
    fun controllerComputesPrayersObservatoryStarMapAndPersistsSettingsOffline() {
        val notifier = FakeNotifier()
        val audio = FakeAudioPlayer()
        val autostart = FakeAutostart()
        val monitor = FakeMonitor()
        val store = DesktopPreferencesStore(tempFolder.newFile("desktop-state.json").toPath())
        val fixedClock = object : Clock {
            override fun now(): Instant = Instant.parse("2026-12-12T10:30:00Z")
        }

        val controller = DesktopAppController(
            store = store,
            platform = DesktopPlatformBundle(
                os = DesktopOs.WINDOWS,
                notifier = notifier,
                audioPlayer = audio,
                autostart = autostart,
                systemMonitor = monitor,
            ),
            clock = fixedClock,
        )

        controller.start()
        val initial = controller.uiState.value
        assertNotNull(initial.todaySchedule)
        assertNotNull(initial.nextPrayer)
        assertNotNull(initial.qibla)
        assertNotNull(initial.sunInfo)
        assertNotNull(initial.moonInfo)
        assertTrue(initial.sunCurve.size >= 40)
        assertEquals(30, initial.moonCycle.size)
        assertNotNull(initial.starMapData)
        assertTrue(initial.starMapData!!.visibleStars.size > 100)
        assertEquals(40, initial.starMapData!!.constellations.size)

        // Switching to MWL changes Fajr computation accurately
        val kemenagFajr = initial.todaySchedule!!.fajr
        controller.setCalculationMethod(CalculationMethod.MUSLIM_WORLD_LEAGUE)
        assertNotEquals(kemenagFajr, controller.uiState.value.todaySchedule!!.fajr)

        // Star map time offset updates star positions
        val alt0 = controller.uiState.value.starMapData!!.visibleStars.first().altitude
        controller.setStarMapOffsetHours(6f)
        val alt6 = controller.uiState.value.starMapData!!.visibleStars.first().altitude
        assertNotEquals(alt0, alt6)

        // Widget toggles & launch-at-login & celestial alerts persist
        controller.togglePrayerWidget(true)
        controller.toggleMoonWidget(true)
        controller.toggleSunWidget(true)
        controller.setLaunchAtLogin(true)
        controller.setCelestialAlert(SharedCelestialAlertType.GOLDEN_HOUR_START, true)
        controller.setThemeMode(SharedThemeMode.DARK)
        controller.setLanguage(AppLanguage.INDONESIAN)

        val reloaded = store.load()
        assertTrue(reloaded.prayerWidget.visible)
        assertTrue(reloaded.moonWidget.visible)
        assertTrue(reloaded.sunWidget.visible)
        assertTrue(reloaded.launchAtLogin)
        assertTrue(reloaded.alarmSettings.celestialAlerts.goldenHourStart)
        assertEquals(SharedThemeMode.DARK, reloaded.userSettings.themeMode)
        assertEquals(AppLanguage.INDONESIAN, reloaded.userSettings.language)

        // Test notification fires synchronously through DesktopNotifier
        controller.sendTestNotification()
        assertEquals(1, notifier.sent.size)

        // Clearing location triggers safe empty state
        controller.clearLocation()
        assertNull(controller.uiState.value.todaySchedule)
        assertTrue(controller.uiState.value.sunCurve.isEmpty())

        // Selecting another city restores full calculation
        val london = OfflineCityCatalog.allCities.first { it.id == "intl_london" }
        controller.selectLocation(london)
        assertEquals("intl_london", controller.uiState.value.preferences.userSettings.selectedLocation?.id)
        assertNotNull(controller.uiState.value.todaySchedule)

        // Test preview start & stop
        controller.previewAdhanVoice(com.adzannotif.shared.domain.SharedAdhanVoice.MAKKAH)
        assertTrue(audio.isPlaying())
        controller.stopActiveAdhan()
        assertFalse(audio.isPlaying())

        // Test custom coordinate validation
        controller.saveCustomCoordinates("", 0.0, 0.0, 0.0, "UTC")
        assertNotNull(controller.uiState.value.statusNotice)
        controller.clearStatusNotice()
        controller.saveCustomCoordinates("Bandung Observatory", -6.9175, 107.6191, 768.0, "Asia/Jakarta")
        assertEquals("Bandung Observatory", controller.uiState.value.preferences.userSettings.selectedLocation?.name)

        // Test mute, custom calculation params, and widget lock/opacity controls
        controller.toggleAudioMuted(true)
        assertTrue(controller.uiState.value.preferences.audioMuted)
        controller.toggleAudioMuted(false)
        assertFalse(controller.uiState.value.preferences.audioMuted)

        controller.setWidgetOpacity("prayer", 0.85f)
        controller.toggleWidgetLocked("prayer")
        assertEquals(0.85f, controller.uiState.value.preferences.prayerWidget.opacity)
        assertTrue(controller.uiState.value.preferences.prayerWidget.locked)

        controller.setCustomCalculationParams(16.0, 16.0, 0, 0.0)
        assertEquals(CalculationMethod.CUSTOM, controller.uiState.value.preferences.userSettings.calculationMethod)
        assertEquals(16.0, controller.uiState.value.preferences.userSettings.customFajrAngle)

        // Calling setMainWindowVisible(true) repeatedly increments focus nonce so existing instances come to front
        val nonce0 = controller.uiState.value.windowFocusRequestNonce
        controller.setMainWindowVisible(true)
        assertEquals(nonce0 + 1L, controller.uiState.value.windowFocusRequestNonce)
        controller.setMainWindowVisible(false)
        assertFalse(controller.uiState.value.isMainWindowVisible)
        controller.setMainWindowVisible(true)
        assertTrue(controller.uiState.value.isMainWindowVisible)
        assertEquals(nonce0 + 2L, controller.uiState.value.windowFocusRequestNonce)

        // Saving a precise map/GPS location recalculates schedules, Qibla, observatory, reconciles scheduler, syncs tray, and persists for offline startup
        val jakarta = OfflineCityCatalog.allCities.first { it.id == "id_jakarta" }
        controller.selectLocation(jakarta)
        val jakartaDhuhr = controller.uiState.value.todaySchedule!!.dhuhr
        val jakartaQibla = controller.uiState.value.qibla!!.direction

        val trayUpdates = mutableListOf<String>()
        val syncedController = DesktopAppController(
            store = store,
            platform = DesktopPlatformBundle(
                os = DesktopOs.WINDOWS,
                notifier = notifier,
                audioPlayer = audio,
                autostart = autostart,
                systemMonitor = monitor,
                locationProvider = object : com.adzannotif.desktop.platform.DesktopLocationProvider {
                    override fun detectCurrentLocation(timeoutSeconds: Long): com.adzannotif.desktop.platform.DesktopGeolocationResult =
                        com.adzannotif.desktop.platform.DesktopGeolocationResult.Success(-7.7785, 110.3765, 25.0, "WiFi")
                },
            ),
            clock = fixedClock,
            onStateSyncedToTray = { s ->
                s.preferences.userSettings.selectedLocation?.let { trayUpdates.add(it.name) }
            },
        )
        syncedController.start()
        val gpsResult = syncedController.detectCurrentLocation()
        assertTrue(gpsResult is com.adzannotif.desktop.platform.DesktopGeolocationResult.Success)
        syncedController.saveMapLocation(
            name = "Terban, Gondokusuman, Yogyakarta",
            country = "Indonesia",
            latitude = -7.7785,
            longitude = 110.3765,
            elevation = 113.0,
            timeZoneId = "Asia/Jakarta",
            isAutoDetected = true,
        )

        val terbanState = syncedController.uiState.value
        assertEquals("Terban, Gondokusuman, Yogyakarta", terbanState.preferences.userSettings.selectedLocation?.name)
        assertTrue(terbanState.preferences.userSettings.selectedLocation?.isAutoDetected == true)
        assertNotEquals(jakartaDhuhr, terbanState.todaySchedule!!.dhuhr)
        assertNotEquals(jakartaQibla, terbanState.qibla!!.direction)
        assertTrue(terbanState.schedulerSnapshot.upcomingEvents.isNotEmpty())
        assertTrue("Terban, Gondokusuman, Yogyakarta" in trayUpdates)

        // Reloading controller offline preserves exact coordinates and schedules without network access
        val offlineReloaded = DesktopAppController(
            store = store,
            platform = DesktopPlatformBundle(
                os = DesktopOs.WINDOWS,
                notifier = notifier,
                audioPlayer = audio,
                autostart = autostart,
                systemMonitor = monitor,
            ),
            clock = fixedClock,
        )
        offlineReloaded.start()
        assertEquals(-7.7785, offlineReloaded.uiState.value.preferences.userSettings.selectedLocation!!.latitude, 0.0001)
        assertEquals("Terban, Gondokusuman, Yogyakarta", offlineReloaded.uiState.value.preferences.userSettings.selectedLocation!!.name)
        assertNotNull(offlineReloaded.uiState.value.todaySchedule)

        syncedController.shutdown()
        offlineReloaded.shutdown()
        controller.shutdown()
    }

    @Test
    fun ubuntuLinuxLocationFlowsUpdatePinLabelTrayWidgetsAndSurviveOfflineRestart() {
        val statePath = tempFolder.newFile("ubuntu-e2e-state.json").toPath()
        val store = DesktopPreferencesStore(statePath)
        val trayHistory = mutableListOf<String>()
        val fixedClock = object : Clock {
            override fun now(): Instant = Instant.parse("2026-12-12T10:30:00Z")
        }
        val linuxBundle = DesktopPlatformBundle(
            os = DesktopOs.LINUX,
            notifier = FakeNotifier(),
            audioPlayer = FakeAudioPlayer(),
            autostart = FakeAutostart(),
            systemMonitor = FakeMonitor(),
            locationProvider = com.adzannotif.desktop.platform.LinuxLocationProvider(
                commandRunner = { _, _ -> Result.success(0 to "ADZAN_LINUX_GEO:OK|-7.7785|110.3765|22.0|GeoClue2") },
                settingsLauncher = { true },
            ),
        )
        val controller = DesktopAppController(
            store = store,
            platform = linuxBundle,
            clock = fixedClock,
            onStateSyncedToTray = { s ->
                s.preferences.userSettings.selectedLocation?.name?.let { trayHistory.add(it) }
            },
        )
        controller.start()

        // Flow 1 + 3: Search/GPS resolves Terban, Yogyakarta -> updates schedule, observatory & tray
        val detected = controller.detectCurrentLocation()
        assertTrue(detected is com.adzannotif.desktop.platform.DesktopGeolocationResult.Success)
        controller.saveMapLocation("Terban, Yogyakarta", "Indonesia", -7.7785, 110.3765, 113.0, "Asia/Jakarta", isAutoDetected = true)
        val terbanFajr = controller.uiState.value.todaySchedule!!.fajr

        // Flow 2: Drag pin to Caturtunggal/Jakarta neighborhood -> reverse geocode label updates schedule & tray
        controller.saveMapLocation("Menteng, Jakarta Pusat", "Indonesia", -6.1950, 106.8350, 12.0, "Asia/Jakarta", isAutoDetected = false)
        assertNotEquals(terbanFajr, controller.uiState.value.todaySchedule!!.fajr)
        assertTrue("Menteng, Jakarta Pusat" in trayHistory)
        controller.shutdown()

        // Flow 4: Offline restart without network/GeoClue2 preserves saved neighborhood & manual override works
        val offlineLinux = DesktopAppController(
            store = DesktopPreferencesStore(statePath),
            platform = linuxBundle.copy(
                locationProvider = com.adzannotif.desktop.platform.LinuxLocationProvider(
                    commandRunner = { _, _ -> Result.success(1 to "ADZAN_LINUX_GEO:UNAVAILABLE|Offline") },
                ),
            ),
            clock = fixedClock,
        )
        offlineLinux.start()
        assertEquals("Menteng, Jakarta Pusat", offlineLinux.uiState.value.preferences.userSettings.selectedLocation?.name)
        offlineLinux.selectLocation(OfflineCityCatalog.allCities.first { it.id == "id_yogyakarta" })
        assertEquals("id_yogyakarta", offlineLinux.uiState.value.preferences.userSettings.selectedLocation?.id)
        offlineLinux.saveCustomCoordinates("Merapi Offline Station", -7.5407, 110.4457, 900.0, "Asia/Jakarta")
        assertEquals("Merapi Offline Station", offlineLinux.uiState.value.preferences.userSettings.selectedLocation?.name)
        offlineLinux.shutdown()
    }

    @Test
    fun macOsControllerResetsWidgetPositionsPersistsStartMinimizedAndQueriesPermission() {
        val statePath = tempFolder.newFile("macos-ctrl-config.json").toPath()
        val store = DesktopPreferencesStore(statePath)
        val fixedClock = object : Clock {
            override fun now(): Instant = Instant.parse("2026-12-12T10:30:00Z")
        }
        var capturedMinimized: Boolean? = null
        val autostart = object : DesktopAutostart {
            var enabled = false
            override fun isEnabled(): Boolean = enabled
            override fun setEnabled(enabled: Boolean): Result<Unit> {
                this.enabled = enabled
                return Result.success(Unit)
            }
            override fun setEnabled(enabled: Boolean, startMinimized: Boolean): Result<Unit> {
                this.enabled = enabled
                capturedMinimized = startMinimized
                return Result.success(Unit)
            }
        }
        val controller = DesktopAppController(
            store = store,
            platform = DesktopPlatformBundle(
                os = DesktopOs.MACOS,
                notifier = FakeNotifier(),
                audioPlayer = FakeAudioPlayer(),
                autostart = autostart,
                systemMonitor = FakeMonitor(),
            ),
            clock = fixedClock,
        )
        controller.start()
        controller.updateWidgetGeometry("prayer", controller.uiState.value.preferences.prayerWidget.copy(x = 920, y = 480))
        controller.resetWidgetPositions()
        assertEquals(40, controller.uiState.value.preferences.prayerWidget.x)
        assertEquals(64, controller.uiState.value.preferences.prayerWidget.y)

        controller.setStartMinimizedAtLogin(true)
        controller.setLaunchAtLogin(true)
        assertTrue(store.load().startMinimizedAtLogin)
        assertEquals(true, capturedMinimized)

        assertEquals(
            com.adzannotif.desktop.platform.NotificationPermissionStatus.GRANTED,
            controller.notificationPermissionStatus(),
        )
        controller.shutdown()
    }
}
