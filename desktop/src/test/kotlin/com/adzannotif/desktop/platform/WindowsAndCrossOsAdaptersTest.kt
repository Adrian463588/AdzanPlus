package com.adzannotif.desktop.platform

import com.adzannotif.core.astronomy.AstronomyEngine
import com.adzannotif.core.prayer.Prayer
import com.adzannotif.desktop.application.DiscreteAlertScheduler
import com.adzannotif.desktop.data.DesktopAppPreferences
import com.adzannotif.desktop.data.DesktopPreferencesStore
import com.adzannotif.shared.domain.AstronomyCalculator
import com.adzannotif.shared.domain.OfflineCityCatalog
import com.adzannotif.shared.domain.PlannedEventKind
import com.adzannotif.shared.domain.SharedAlarmConfig
import com.adzannotif.shared.domain.SharedAllAlarmSettings
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WindowsAndCrossOsAdaptersTest {
    @Test
    fun windowsToastXmlEscapesSpecialCharactersCleanly() {
        val xml = WindowsToastXml.build(
            title = "10 minutes until Fajr & Sunrise",
            body = "Yogyakarta <WIB> • \"Adhan\" 'Makkah'",
            isAlarm = true,
        )
        assertTrue(xml.contains("Fajr &amp; Sunrise"))
        assertTrue(xml.contains("&lt;WIB&gt;"))
        assertTrue(xml.contains("scenario=\"alarm\""))
    }

    @Test
    fun macOsAndLinuxGeneratorsProduceValidDescriptors() {
        val plist = MacOsLaunchAgent.buildPlist(
            label = "com.adzannotif.desktop",
            executablePath = "/Applications/AdzanNotif Desktop.app/Contents/MacOS/AdzanNotif Desktop",
        )
        assertTrue(plist.contains("<string>com.adzannotif.desktop</string>"))
        assertTrue(plist.contains("<key>RunAtLoad</key>"))

        val desktopEntry = LinuxAutostartEntry.buildDesktopFile(
            execPath = "/opt/adzanotif-desktop/bin/AdzanNotif Desktop",
        )
        assertTrue(desktopEntry.contains("Type=Application"))
        assertTrue(desktopEntry.contains("X-GNOME-Autostart-enabled=true"))
    }

    @Test
    fun discreteSchedulerTriggersDueAlertAndRecordsDeliveryWithoutDuplicates() {
        val tempDir = Files.createTempDirectory("adzanotif-sched-test")
        val store = DesktopPreferencesStore(tempDir.resolve("state.json"))
        val yogya = OfflineCityCatalog.defaultCity()
        val initial = DesktopAppPreferences(
            userSettings = DesktopAppPreferences().userSettings.copy(selectedLocation = yogya),
            alarmSettings = SharedAllAlarmSettings(
                fajr = SharedAlarmConfig(Prayer.FAJR, isEnabled = true, preReminderMinutes = 10),
            ),
        )
        store.save(initial)

        val dispatched = mutableListOf<Pair<String, String>>()
        val played = mutableListOf<String>()
        val fakeNotifier = object : DesktopNotifier {
            override fun ensureRegistered(): Result<Unit> = Result.success(Unit)
            override fun sendNotification(id: String, title: String, body: String, isAlarm: Boolean): NotificationDispatchResult {
                dispatched.add(title to body)
                return NotificationDispatchResult.Delivered("test-backend")
            }
            override fun backendName(): String = "TestNotifier"
        }
        val fakeAudio = object : DesktopAudioPlayer {
            private var playing = false
            override fun playBundledResource(resourcePath: String, volumePercent: Int, onCompleted: () -> Unit): Result<Unit> {
                playing = true
                played.add(resourcePath)
                return Result.success(Unit)
            }
            override fun playCustomFile(filePath: String, volumePercent: Int, onCompleted: () -> Unit): Result<Unit> {
                playing = true
                played.add(filePath)
                return Result.success(Unit)
            }
            override fun playChime(volumePercent: Int): Result<Unit> {
                played.add("chime")
                return Result.success(Unit)
            }
            override fun stop() { playing = false }
            override fun isPlaying(): Boolean = playing
        }

        val fixedClock = object : Clock {
            var current: Instant = Instant.parse("2026-12-12T04:00:00Z")
            override fun now(): Instant = current
        }

        val scheduler = DiscreteAlertScheduler(
            store = store,
            notifier = fakeNotifier,
            audioPlayer = fakeAudio,
            astronomyCalculator = AstronomyCalculator(AstronomyEngine()),
            clock = fixedClock,
        )

        val testResult = scheduler.triggerTestNotification()
        assertTrue(testResult is NotificationDispatchResult.Delivered)
        assertEquals(1, dispatched.size)

        // Dispatch an explicit due event and ensure second reconcile does not duplicate it
        val event = com.adzannotif.shared.domain.PlannedAlertEvent(
            idempotencyKey = "2026-12-12_ADHAN_DHUHR_r1",
            fireAtEpochMillis = fixedClock.now().toEpochMilliseconds(),
            eventEpochMillis = fixedClock.now().toEpochMilliseconds(),
            kind = PlannedEventKind.ADHAN,
            prayer = Prayer.DHUHR,
            title = "Dhuhr time — 11:37",
            body = "Yogyakarta • Adhan Makkah",
            soundType = com.adzannotif.shared.domain.SharedAdhanSoundType.FULL_ADHAN,
            adhanVoice = com.adzannotif.shared.domain.SharedAdhanVoice.MAKKAH,
        )
        scheduler.deliverPlannedEvent(event)
        assertEquals(2, dispatched.size)
        assertTrue(played.any { it.contains("adhan_makkah") })
        assertTrue("2026-12-12_ADHAN_DHUHR_r1" in store.load().deliveredKeys)

        // Re-delivering same idempotency key is suppressed
        scheduler.deliverPlannedEvent(event)
        assertEquals(2, dispatched.size)
        scheduler.shutdown()
        assertFalse(fakeAudio.isPlaying() && dispatched.isEmpty())
    }

    @Test
    fun macOsNotifierAndAutostartBehaveCorrectlyWithCommandAndFallbackPaths() {
        val captured = mutableListOf<List<String>>()
        val macOk = MacOsNotifier(
            commandRunner = { cmd ->
                captured.add(cmd)
                Result.success(0 to "")
            },
        )
        val okRes = macOk.sendNotification("id1", "10 minutes until \"Fajr\"", "Yogyakarta\nKemenag", isAlarm = false)
        assertTrue(okRes is NotificationDispatchResult.Delivered)
        assertEquals("osascript", captured.single().first())
        assertTrue(captured.single().last().contains("sound name \"Glass\""))
        assertTrue(captured.single().last().contains("\\\"Fajr\\\""))

        val alarmRes = macOk.sendNotification("id2", "Fajr Adhan", "03:51", isAlarm = true)
        assertTrue(alarmRes is NotificationDispatchResult.Delivered)
        assertFalse(captured.last().last().contains("sound name \"Glass\""))

        val macFailWithTray = MacOsNotifier(
            trayFallback = { _, _ -> true },
            commandRunner = { Result.success(1 to "denied") },
        )
        val fbRes = macFailWithTray.sendNotification("id3", "Dhuhr", "11:34", isAlarm = true)
        assertTrue(fbRes is NotificationDispatchResult.Delivered)

        val plistPath = Files.createTempDirectory("adzanotif-macos").resolve("com.adzannotif.desktop.plist")
        val autostart = MacOsAutostart(plistPath)
        assertFalse(autostart.isEnabled())
        assertTrue(autostart.setEnabled(true).isSuccess)
        assertTrue(autostart.isEnabled())
        assertTrue(Files.readString(plistPath).contains("com.adzannotif.desktop"))
        assertTrue(autostart.setEnabled(false).isSuccess)
        assertFalse(autostart.isEnabled())
    }

    @Test
    fun linuxNotifierAndAutostartBehaveCorrectlyWithUrgencyAndFallback() {
        val captured = mutableListOf<List<String>>()
        val linuxOk = LinuxNotifier(
            commandRunner = { cmd ->
                captured.add(cmd)
                if (cmd.first() == "gdbus") Result.failure(java.io.IOException("gdbus skipped"))
                else Result.success(0 to "")
            },
        )
        val preRes = linuxOk.sendNotification("p1", "10 minutes until Asr", "Yogyakarta", isAlarm = false)
        assertTrue(preRes is NotificationDispatchResult.Delivered)
        assertTrue("--urgency=normal" in captured.last())

        val alarmRes = linuxOk.sendNotification("p2", "Maghrib", "17:51", isAlarm = true)
        assertTrue(alarmRes is NotificationDispatchResult.Delivered)
        assertTrue("--urgency=critical" in captured.last())

        val linuxFail = LinuxNotifier(
            trayFallback = { _, _ -> false },
            commandRunner = { Result.failure(java.io.IOException("notify-send missing")) },
        )
        val failRes = linuxFail.sendNotification("p3", "Isha", "19:08", isAlarm = false)
        assertTrue(failRes is NotificationDispatchResult.Failed)

        val desktopFile = Files.createTempDirectory("adzanotif-linux").resolve("adzanotif-desktop.desktop")
        val autostart = LinuxAutostart(desktopFile)
        assertFalse(autostart.isEnabled())
        assertTrue(autostart.setEnabled(true).isSuccess)
        assertTrue(autostart.isEnabled())
        assertTrue(Files.readString(desktopFile).contains("X-GNOME-Autostart-enabled=true"))
        assertTrue(autostart.setEnabled(false).isSuccess)
        assertFalse(autostart.isEnabled())
    }

    @Test
    fun windowsLocationParserHandlesSuccessDeniedTimeoutAndUnavailableStates() {
        val ok = WindowsLocationProvider.parseGeolocationOutput(
            "ADZAN_GEO:OK|-7.778993|110.373938|111.0|WiFi",
        )
        assertTrue(ok is DesktopGeolocationResult.Success)
        assertEquals(-7.778993, ok.latitude, 0.0001)
        assertEquals(110.373938, ok.longitude, 0.0001)
        assertEquals(111.0, ok.accuracyMeters)
        assertEquals("WiFi", ok.source)

        val denied = WindowsLocationProvider.parseGeolocationOutput("ADZAN_GEO:DENIED")
        assertTrue(denied is DesktopGeolocationResult.PermissionDenied)
        assertTrue(denied.guidance.contains("Location"))

        val timeout = WindowsLocationProvider.parseGeolocationOutput("ADZAN_GEO:TIMEOUT")
        assertTrue(timeout is DesktopGeolocationResult.TimedOut)

        val unavailable = WindowsLocationProvider.parseGeolocationOutput("ADZAN_GEO:UNAVAILABLE|Disabled")
        assertTrue(unavailable is DesktopGeolocationResult.Unavailable)
        assertTrue(unavailable.reason.contains("Disabled"))
    }

    @Test
    fun windowsShortcutPolicyProtectsInstalledShortcutAndRejectsBuildTreeShortcuts() {
        val tempRoot = Files.createTempDirectory("adzanotif-shortcut-policy")
        val smPrograms = tempRoot.resolve("Programs")
        val installedDir = tempRoot.resolve("LocalPrograms").resolve("AdzanNotif Desktop")
        Files.createDirectories(installedDir.resolve("app"))
        val installedExe = installedDir.resolve("AdzanNotif Desktop.exe").also { Files.writeString(it, "exe") }
        Files.writeString(installedDir.resolve("app").resolve("AdzanNotif Desktop.cfg"), "cfg")
        val installedIco = installedDir.resolve("AdzanNotif Desktop.ico").also { Files.writeString(it, "ico") }
        val fallbackIco = tempRoot.resolve("app_icon.ico").also { Files.writeString(it, "ico") }

        val nsisLnk = smPrograms.resolve("AdzanNotif").resolve("AdzanNotif Desktop.lnk")
        val legacyLnk = smPrograms.resolve("AdzanNotif Desktop.lnk")
        Files.createDirectories(nsisLnk.parent)
        Files.writeString(nsisLnk, "lnk")
        Files.writeString(legacyLnk, "dup")

        val buildExe = tempRoot.resolve("repo").resolve("desktop").resolve("build")
            .resolve("compose").resolve("binaries").resolve("main").resolve("app")
            .resolve("AdzanNotif Desktop").resolve("AdzanNotif Desktop.exe")
        Files.createDirectories(buildExe.parent.resolve("app"))
        Files.writeString(buildExe, "exe")
        Files.writeString(buildExe.parent.resolve("app").resolve("AdzanNotif Desktop.cfg"), "cfg")

        // 1. Running from build tree while NSIS shortcut exists preserves NSIS TargetPath and removes legacy duplicate
        val planBuildWithInstall = WindowsShortcutPolicy.resolvePlan(
            startMenuProgramsDir = smPrograms,
            launchExecutable = buildExe,
            fallbackIconPath = fallbackIco,
        )
        assertEquals(nsisLnk, planBuildWithInstall.shortcutToUpdate)
        assertEquals(null, planBuildWithInstall.targetExecutable)
        assertEquals(legacyLnk, planBuildWithInstall.legacyDuplicateToDelete)
        assertEquals(fallbackIco, planBuildWithInstall.iconPath)

        // 2. Running installed EXE preserves/updates NSIS shortcut with bundled .ico and removes duplicate
        val planInstalled = WindowsShortcutPolicy.resolvePlan(
            startMenuProgramsDir = smPrograms,
            launchExecutable = installedExe,
            fallbackIconPath = fallbackIco,
        )
        assertEquals(nsisLnk, planInstalled.shortcutToUpdate)
        assertEquals(installedExe, planInstalled.targetExecutable)
        assertEquals(installedIco, planInstalled.iconPath)
        assertEquals(legacyLnk, planInstalled.legacyDuplicateToDelete)

        // 3. Running from build tree WITHOUT NSIS install never registers a permanent build-tree shortcut
        Files.deleteIfExists(nsisLnk)
        val planBuildNoInstall = WindowsShortcutPolicy.resolvePlan(
            startMenuProgramsDir = smPrograms,
            launchExecutable = buildExe,
            fallbackIconPath = fallbackIco,
        )
        assertEquals(null, planBuildNoInstall.shortcutToUpdate)
        assertEquals(legacyLnk, planBuildNoInstall.legacyDuplicateToDelete)

        // 4. Running standalone portable EXE with valid .cfg (outside build/) registers Start Menu shortcut with .ico
        val portableDir = tempRoot.resolve("Portable").resolve("AdzanNotif Desktop")
        Files.createDirectories(portableDir.resolve("app"))
        val portableExe = portableDir.resolve("AdzanNotif Desktop.exe").also { Files.writeString(it, "exe") }
        Files.writeString(portableDir.resolve("app").resolve("AdzanNotif Desktop.cfg"), "cfg")
        val planPortable = WindowsShortcutPolicy.resolvePlan(
            startMenuProgramsDir = smPrograms,
            launchExecutable = portableExe,
            fallbackIconPath = fallbackIco,
        )
        assertEquals(legacyLnk, planPortable.shortcutToUpdate)
        assertEquals(portableExe, planPortable.targetExecutable)
        assertEquals(fallbackIco, planPortable.iconPath)
        assertEquals(null, planPortable.legacyDuplicateToDelete)
    }
}
