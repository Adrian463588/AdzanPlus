package com.adzannotif.desktop.platform

import com.adzannotif.core.astronomy.AstronomyEngine
import com.adzannotif.core.prayer.Prayer
import com.adzannotif.desktop.application.DiscreteAlertScheduler
import com.adzannotif.desktop.data.DesktopAppPreferences
import com.adzannotif.desktop.data.DesktopPreferencesStore
import com.adzannotif.desktop.platform.linux.GVariantCodec
import com.adzannotif.desktop.platform.linux.LinuxNotificationActionParser
import com.adzannotif.desktop.platform.linux.LinuxSleepSignalParser
import com.adzannotif.desktop.platform.linux.TrayMenuSnapshot
import com.adzannotif.shared.domain.AstronomyCalculator
import com.adzannotif.shared.domain.OfflineCityCatalog
import com.adzannotif.shared.domain.PlannedEventKind
import com.adzannotif.shared.domain.SharedAdhanSoundType
import com.adzannotif.shared.domain.SharedAdhanVoice
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LinuxPlatformAdapterTest {
    @Test
    fun gvariantCodecEscapesQuotesNewlinesAndBuildsNotifyArgs() {
        val escaped = GVariantCodec.escapeString("Maghrib 'time'\nYogyakarta \\ WIB")
        assertFalse(escaped.contains('\n'))
        assertTrue(escaped.contains("\\'time\\'"))
        assertTrue(escaped.contains("\\\\"))

        val args = GVariantCodec.buildGdbusNotifyCommand(
            appName = "AdzanNotif Desktop",
            iconPath = "/tmp/app_icon.png",
            summary = "Maghrib time • 17:47 WIB",
            body = "Yogyakarta • Adhan Makkah",
            isAlarm = true,
            actionPairs = listOf("stop" to "Stop Adhan", "snooze" to "Snooze 10 min", "dismiss" to "Dismiss"),
        )
        assertEquals("gdbus", args.first())
        assertTrue(args.any { it.contains("org.freedesktop.Notifications.Notify") })
        assertTrue(args.any { it.contains("<byte 2>") })
        assertTrue(args.any { it.contains("'stop', 'Stop Adhan'") })
    }

    @Test
    fun linuxNotifierUsesDbusFirstWithUrgencyAndFallsBackToNotifySend() {
        val commands = mutableListOf<List<String>>()
        val dbusNotifier = LinuxNotifier(
            commandRunner = { cmd ->
                commands.add(cmd)
                Result.success(0 to "(uint32 42,)")
            },
        )
        val alarmRes = dbusNotifier.sendNotification("id_adhan", "Fajr Adhan", "04:08 WIB", isAlarm = true)
        assertTrue(alarmRes is NotificationDispatchResult.Delivered)
        assertEquals("gdbus", commands.single().first())
        assertTrue(commands.single().any { it.contains("<byte 2>") })

        val preRes = dbusNotifier.sendNotification("id_pre", "10 minutes until Fajr", "03:58 WIB", isAlarm = false)
        assertTrue(preRes is NotificationDispatchResult.Delivered)
        assertTrue(commands.last().any { it.contains("<byte 1>") })

        // When gdbus fails, LinuxNotifier falls back cleanly to notify-send
        val fallbackCommands = mutableListOf<List<String>>()
        val fallbackNotifier = LinuxNotifier(
            commandRunner = { cmd ->
                fallbackCommands.add(cmd)
                if (cmd.first() == "gdbus") Result.success(1 to "bus unavailable")
                else Result.success(0 to "")
            },
        )
        val fbRes = fallbackNotifier.sendNotification("id_fb", "Dhuhr", "11:37 WIB", isAlarm = true)
        assertTrue(fbRes is NotificationDispatchResult.Delivered)
        assertEquals(2, fallbackCommands.size)
        assertEquals("notify-send", fallbackCommands[1].first())
        assertTrue("--urgency=critical" in fallbackCommands[1])
    }

    @Test
    fun parsesDbusNotificationActionsAndLogindSleepSignals() {
        val stopAction = LinuxNotificationActionParser.parseActionInvoked(
            "/org/freedesktop/Notifications: org.freedesktop.Notifications.ActionInvoked (uint32 42, 'stop')",
        )
        assertEquals("stop", stopAction)

        val snoozeAction = LinuxNotificationActionParser.parseActionInvoked(
            "signal ... ActionInvoked (uint32 43, 'snooze')",
        )
        assertEquals("snooze", snoozeAction)

        assertTrue(
            LinuxSleepSignalParser.isWakeFromSleepSignal(
                "/org/freedesktop/login1: org.freedesktop.login1.Manager.PrepareForSleep (false,)",
            ),
        )
        assertFalse(
            LinuxSleepSignalParser.isWakeFromSleepSignal(
                "/org/freedesktop/login1: org.freedesktop.login1.Manager.PrepareForSleep (true,)",
            ),
        )
    }

    @Test
    fun linuxAutostartIncludesMinimizedFlagWhenRequested() {
        val desktop = LinuxAutostartEntry.buildDesktopFile(
            execPath = "/opt/adzanotif-desktop/bin/AdzanNotif Desktop",
            minimized = true,
        )
        assertTrue(desktop.contains("--minimized"))
        assertTrue(desktop.contains("X-GNOME-Autostart-enabled=true"))
    }

    @Test
    fun discreteSchedulerSuppressesAudioWhenMutedAndKeepsNotification() {
        val tempDir = Files.createTempDirectory("adzanotif-mute-test")
        val store = DesktopPreferencesStore(tempDir.resolve("config.json"))
        val yogya = OfflineCityCatalog.defaultCity()
        store.save(
            DesktopAppPreferences(
                userSettings = DesktopAppPreferences().userSettings.copy(selectedLocation = yogya),
                audioMuted = true,
            ),
        )

        var notifyCount = 0
        var audioCount = 0
        val fakeNotifier = object : DesktopNotifier {
            override fun ensureRegistered(): Result<Unit> = Result.success(Unit)
            override fun sendNotification(id: String, title: String, body: String, isAlarm: Boolean): NotificationDispatchResult {
                notifyCount++
                return NotificationDispatchResult.Delivered("test")
            }
            override fun backendName(): String = "test"
        }
        val fakeAudio = object : DesktopAudioPlayer {
            override fun playBundledResource(resourcePath: String, volumePercent: Int, onCompleted: () -> Unit): Result<Unit> {
                audioCount++
                return Result.success(Unit)
            }
            override fun playCustomFile(filePath: String, volumePercent: Int, onCompleted: () -> Unit): Result<Unit> {
                audioCount++
                return Result.success(Unit)
            }
            override fun playChime(volumePercent: Int): Result<Unit> {
                audioCount++
                return Result.success(Unit)
            }
            override fun stop() {}
            override fun isPlaying(): Boolean = false
        }
        val clock = object : Clock {
            override fun now(): Instant = Instant.parse("2026-12-12T04:00:00Z")
        }

        val scheduler = DiscreteAlertScheduler(
            store = store,
            notifier = fakeNotifier,
            audioPlayer = fakeAudio,
            astronomyCalculator = AstronomyCalculator(AstronomyEngine()),
            clock = clock,
        )
        val event = com.adzannotif.shared.domain.PlannedAlertEvent(
            idempotencyKey = "2026-12-12_ADHAN_MAGHRIB_muted",
            fireAtEpochMillis = clock.now().toEpochMilliseconds(),
            eventEpochMillis = clock.now().toEpochMilliseconds(),
            kind = PlannedEventKind.ADHAN,
            prayer = Prayer.MAGHRIB,
            title = "Maghrib time • 17:47",
            body = "Yogyakarta • Adhan Makkah",
            soundType = SharedAdhanSoundType.FULL_ADHAN,
            adhanVoice = SharedAdhanVoice.MAKKAH,
        )
        scheduler.deliverPlannedEvent(event)
        assertEquals(1, notifyCount)
        assertEquals(0, audioCount)
        scheduler.shutdown()
    }

    @Test
    fun trayMenuSnapshotRoundTripsCleanlyOverJson() {
        val snap = TrayMenuSnapshot(
            topBarLabel = "Maghrib 17:47 (-02:49)",
            summaryText = "Yogyakarta • Maghrib 17:47",
            scheduleLines = listOf("Fajr (Subuh) — 04:08", "Maghrib — 17:47"),
            prayerWidgetVisible = true,
            compactMode = false,
            moonWidgetVisible = false,
            sunWidgetVisible = true,
            audioMuted = false,
            isPlayingAudio = true,
            alertsPaused = false,
        )
        val encoded = Json.encodeToString(snap)
        val decoded = Json.decodeFromString<TrayMenuSnapshot>(encoded)
        assertEquals(snap, decoded)
    }

    @Test
    fun linuxLocationProviderParsesGeoClue2PortalDeniedTimeoutAndSettings() {
        val geoclue = LinuxLocationProvider.parseGeolocationOutput(
            "ADZAN_LINUX_GEO:OK|-7.778512|110.376541|38.0|GeoClue2",
        )
        assertTrue(geoclue is DesktopGeolocationResult.Success)
        val okGeo = geoclue as DesktopGeolocationResult.Success
        assertEquals(-7.778512, okGeo.latitude, 0.000001)
        assertEquals(110.376541, okGeo.longitude, 0.000001)
        assertEquals(38.0, okGeo.accuracyMeters)
        assertEquals("GeoClue2", okGeo.source)

        val portal = LinuxLocationProvider.parseGeolocationOutput(
            "ADZAN_LINUX_GEO:OK|-6.208800|106.845600|na|XDG Portal",
        )
        assertTrue(portal is DesktopGeolocationResult.Success)
        assertEquals("XDG Portal", (portal as DesktopGeolocationResult.Success).source)
        assertEquals(null, portal.accuracyMeters)

        val denied = LinuxLocationProvider.parseGeolocationOutput(
            "ADZAN_LINUX_GEO:DENIED|Enable Ubuntu Settings -> Privacy -> Location Services.",
        )
        assertTrue(denied is DesktopGeolocationResult.PermissionDenied)
        assertTrue((denied as DesktopGeolocationResult.PermissionDenied).guidance.contains("Privacy"))

        val timeout = LinuxLocationProvider.parseGeolocationOutput("ADZAN_LINUX_GEO:TIMEOUT")
        assertTrue(timeout is DesktopGeolocationResult.TimedOut)

        val unavailable = LinuxLocationProvider.parseGeolocationOutput(
            "ADZAN_LINUX_GEO:UNAVAILABLE|GeoClue2 service not active",
        )
        assertTrue(unavailable is DesktopGeolocationResult.Unavailable)

        val launchedCmds = mutableListOf<List<String>>()
        val provider = LinuxLocationProvider(
            commandRunner = { cmd, _ ->
                launchedCmds.add(cmd)
                Result.success(0 to "ADZAN_LINUX_GEO:OK|-7.7785|110.3765|25.0|GeoClue2")
            },
            settingsLauncher = { cmd ->
                launchedCmds.add(cmd)
                cmd.last() == "privacy"
            },
        )
        val live = provider.detectCurrentLocation(timeoutSeconds = 8L)
        assertTrue(live is DesktopGeolocationResult.Success)
        assertEquals("python3", launchedCmds.first().first())

        val opened = provider.openOsLocationSettings()
        assertTrue(opened)
        assertTrue(launchedCmds.any { it == listOf("gnome-control-center", "location") })
        assertTrue(launchedCmds.any { it == listOf("gnome-control-center", "privacy") })
    }
}
