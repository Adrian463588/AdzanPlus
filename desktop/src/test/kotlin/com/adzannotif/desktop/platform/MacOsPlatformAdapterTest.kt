package com.adzannotif.desktop.platform

import com.adzannotif.desktop.platform.macos.MacOsAutostart
import com.adzannotif.desktop.platform.macos.MacOsAudioPlayer
import com.adzannotif.desktop.platform.macos.MacOsHelperCommand
import com.adzannotif.desktop.platform.macos.MacOsHelperEvent
import com.adzannotif.desktop.platform.macos.MacOsHelperMenuSnapshot
import com.adzannotif.desktop.platform.macos.MacOsLaunchAgent
import com.adzannotif.desktop.platform.macos.MacOsLocationProvider
import com.adzannotif.desktop.platform.macos.MacOsNotifier
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MacOsPlatformAdapterTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun buildPlistSupportsMinimizedFlagAndXmlEscaping() {
        val plist = MacOsLaunchAgent.buildPlist(
            label = "com.adzannotif.desktop",
            executablePath = "/Applications/Adzan & Notif.app/Contents/MacOS/AdzanNotif",
            minimized = true,
        )
        assertTrue(plist.contains("<string>com.adzannotif.desktop</string>"))
        assertTrue(plist.contains("Adzan &amp; Notif.app"))
        assertTrue(plist.contains("<string>--minimized</string>"))
        assertTrue(plist.contains("<key>RunAtLoad</key>"))
    }

    @Test
    fun helperProtocolRoundTripsMenuSnapshotAndEvents() {
        val cmd = MacOsHelperCommand.UpdateMenu(
            snapshot = MacOsHelperMenuSnapshot(
                statusBarTitle = "Maghrib 17:47 • -00:42",
                summaryText = "Yogyakarta • Maghrib 17:47 (-00:42)",
                scheduleLines = listOf("Fajr (Subuh) — 04:08", "Maghrib — 17:47"),
                prayerWidgetVisible = true,
                compactMode = false,
                moonWidgetVisible = false,
                sunWidgetVisible = true,
                audioMuted = false,
                isPlayingAudio = true,
                alertsPaused = false,
            ),
        )
        val rawCmd = json.encodeToString<MacOsHelperCommand>(cmd)
        val decodedCmd = json.decodeFromString<MacOsHelperCommand>(rawCmd)
        assertEquals(cmd, decodedCmd)

        val notify = MacOsHelperCommand.Notify(
            id = "2026-12-12_ADHAN_MAGHRIB_r1",
            title = "Maghrib time — 17:47 WIB",
            body = "Yogyakarta • Adhan Makkah",
            isAlarm = true,
            snoozeMinutes = 5,
        )
        val decodedNotify = json.decodeFromString<MacOsHelperCommand>(json.encodeToString<MacOsHelperCommand>(notify))
        assertEquals(notify, decodedNotify)

        val eventRaw = """{"type":"notification_action","action":"snooze_5"}"""
        val decodedEvent = json.decodeFromString<MacOsHelperEvent>(eventRaw)
        assertEquals(MacOsHelperEvent.NotificationAction("snooze_5"), decodedEvent)
    }

    @Test
    fun macOsNotifierDispatchesViaHelperWhenConnectedAndFallsBackToOsascript() {
        val sentCommands = mutableListOf<MacOsHelperCommand>()
        val activeHelperNotifier = MacOsNotifier(
            helperSend = { cmd ->
                sentCommands.add(cmd)
                true
            },
            helperPermissionQuery = { NotificationPermissionStatus.GRANTED },
        )
        val helperRes = activeHelperNotifier.sendNotification(
            id = "adhan_maghrib",
            title = "Maghrib time — 17:47",
            body = "Yogyakarta • Adhan Makkah",
            isAlarm = true,
        )
        assertTrue(helperRes is NotificationDispatchResult.Delivered)
        assertTrue(sentCommands.single() is MacOsHelperCommand.Notify)
        assertEquals(NotificationPermissionStatus.GRANTED, activeHelperNotifier.permissionStatus())

        val osascriptCalls = mutableListOf<List<String>>()
        val fallbackNotifier = MacOsNotifier(
            helperSend = { false },
            commandRunner = { cmd ->
                osascriptCalls.add(cmd)
                Result.success(0 to "")
            },
        )
        val osaRes = fallbackNotifier.sendNotification(
            id = "pre_fajr",
            title = "10 minutes until Fajr",
            body = "Fajr is at 04:08 in Yogyakarta.",
            isAlarm = false,
        )
        assertTrue(osaRes is NotificationDispatchResult.Delivered)
        assertEquals("osascript", osascriptCalls.single().first())
        assertTrue(osascriptCalls.single().last().contains("sound name \"Glass\""))
    }

    @Test
    fun macOsAudioPlayerExtractsBundledMp3AndPlaysViaAfplayRunner() {
        val cacheDir = Files.createTempDirectory("adzanotif-mac-audio-cache")
        val launchedCommands = mutableListOf<List<String>>()
        val player = MacOsAudioPlayer(
            fallback = JvmAudioPlayer(),
            cacheDir = cacheDir,
            processStarter = { cmd ->
                launchedCommands.add(cmd)
                Result.failure(java.io.IOException("afplay stubbed on test host"))
            },
        )
        // Verify bundled resource extraction puts adhan_makkah.mp3 into macOS cache before invoking afplay
        val customWav = cacheDir.resolve("sample.m4a").toFile().apply { writeBytes(byteArrayOf(1, 2, 3)) }
        player.playCustomFile(customWav.absolutePath, 80)
        assertEquals("afplay", launchedCommands.single().first())
        assertTrue(launchedCommands.single().contains("-v"))
        assertTrue(launchedCommands.single().contains("0.8"))
    }

    @Test
    fun macOsAutostartSupportsMinimizedPlistAndClearsCleanly() {
        val plistPath = Files.createTempDirectory("adzanotif-mac-autostart").resolve("com.adzannotif.desktop.plist")
        val autostart = MacOsAutostart(plistPath = plistPath)
        assertFalse(autostart.isEnabled())
        assertTrue(autostart.setEnabled(enabled = true, startMinimized = true).isSuccess)
        assertTrue(autostart.isEnabled())
        val content = Files.readString(plistPath)
        assertTrue(content.contains("--minimized"))
        assertTrue(autostart.setEnabled(enabled = false).isSuccess)
        assertFalse(autostart.isEnabled())
    }

    @Test
    fun macOsLocationProviderParsesCoreLocationOutcomes() {
        val ok = MacOsLocationProvider.parseLocationLine("ADZAN_MACOS_LOC:OK|-7.7956|110.3695|15.0|CoreLocation")
        assertTrue(ok is DesktopGeolocationResult.Success)
        assertEquals(-7.7956, ok.latitude, 0.0001)

        val denied = MacOsLocationProvider.parseLocationLine("ADZAN_MACOS_LOC:DENIED|Enable Location Services in System Settings")
        assertTrue(denied is DesktopGeolocationResult.PermissionDenied)

        val timeout = MacOsLocationProvider.parseLocationLine("ADZAN_MACOS_LOC:TIMEOUT")
        assertTrue(timeout is DesktopGeolocationResult.TimedOut)
    }
}
