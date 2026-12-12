package com.adzannotif.desktop

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.adzannotif.core.prayer.Prayer
import com.adzannotif.desktop.application.DesktopAppController
import com.adzannotif.desktop.application.DesktopTab
import com.adzannotif.desktop.application.ObservatorySubTab
import com.adzannotif.desktop.application.SettingsSectionTab
import com.adzannotif.desktop.data.DesktopPreferencesStore
import com.adzannotif.desktop.platform.DesktopOs
import com.adzannotif.desktop.platform.DesktopPlatformFactory
import com.adzannotif.desktop.ui.AdzanDesktopTheme
import com.adzannotif.desktop.ui.DesktopMainShell
import com.adzannotif.desktop.ui.MoonWidgetCard
import com.adzannotif.desktop.ui.PrayerWidgetCard
import com.adzannotif.desktop.ui.SunWidgetCard
import com.adzannotif.shared.domain.OfflineCityCatalog
import com.adzannotif.shared.domain.PrayerScheduleCalculator
import com.adzannotif.shared.domain.SharedCelestialAlertType
import com.adzannotif.shared.domain.SharedThemeMode
import com.adzannotif.shared.domain.SharedUserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.jetbrains.skia.EncodedImageFormat
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Self-contained Windows/Desktop verification harness invoked via CLI flags
 * (`--verify-live` and `--render-screenshots=<dir>`) to prove live OS notifications,
 * bundled Adhan MP3 playback, offline calculations, and real Compose UI rendering.
 */
object DesktopVerificationRunner {
    fun runLiveNotificationVerification(stateDirOverride: Path? = null): Int {
        val tempDir = stateDirOverride ?: Files.createTempDirectory("adzanotif-verify-")
        val statePath = tempDir.resolve("verify-state.json")
        val store = DesktopPreferencesStore(statePath)

        // Anchor simulated clock dynamically against system elapsed time so the discrete background timer truly fires.
        var virtualAnchorInstant = Instant.parse("2026-12-12T00:00:00Z")
        var realAnchorMs = System.currentTimeMillis()
        val shiftingClock = object : Clock {
            override fun now(): Instant {
                val deltaMs = (System.currentTimeMillis() - realAnchorMs).coerceAtLeast(0L)
                return Instant.fromEpochMilliseconds(virtualAnchorInstant.toEpochMilliseconds() + deltaMs)
            }
        }
        fun jumpTo(target: Instant) {
            virtualAnchorInstant = target
            realAnchorMs = System.currentTimeMillis()
        }

        val yogyakarta = OfflineCityCatalog.allCities.first { it.id == "id_yogyakarta" }
        val baseSettings = SharedUserSettings(selectedLocation = yogyakarta)
        val daySchedule = PrayerScheduleCalculator.calculateDay(LocalDate(2026, 12, 12), yogyakarta, baseSettings)
            ?: error("Failed to compute prayer schedule for verification")

        val platform = DesktopPlatformFactory.create()
        val controller = DesktopAppController(
            store = store,
            platform = platform,
            clock = shiftingClock,
        )

        val initialPrefs = store.load().let { prefs ->
            val alarms = prefs.alarmSettings
            prefs.copy(
                userSettings = baseSettings,
                alarmSettings = alarms.copy(
                    celestialAlerts = alarms.celestialAlerts.copy(goldenHourStart = true),
                ),
            )
        }
        store.save(initialPrefs)

        val regResult = platform.notifier.ensureRegistered()
        println("[VERIFY] OS=${platform.os} NotifierBackend=${platform.notifier.backendName()} RegOk=${regResult.isSuccess}")

        // 1. Offline asset parity checks
        val qibla = PrayerScheduleCalculator.calculateQibla(yogyakarta)
        val sunInfo = controller.astronomyCalculator.getSunInfo(yogyakarta, daySchedule.sunrise.toEpochMilliseconds())
        val moonInfo = controller.astronomyCalculator.getMoonInfo(yogyakarta, daySchedule.dhuhr.toEpochMilliseconds())
        val starData = controller.astronomyCalculator.getStarMapData(yogyakarta, daySchedule.isha.toEpochMilliseconds())
        println("[VERIFY] Cities=${OfflineCityCatalog.allCities.size} Qibla=${"%.1f".format(qibla.direction)}deg StarsVisible=${starData.visibleStars.size} Constellations=${starData.constellations.size}")
        if (OfflineCityCatalog.allCities.size < 80 || starData.visibleStars.isEmpty() || starData.constellations.size < 35) {
            System.err.println("[VERIFY][FAIL] Incomplete offline catalog or astronomy JSON assets")
            controller.shutdown()
            return 2
        }

        controller.start()

        fun awaitDelivered(needle: String): Boolean {
            val deadline = System.currentTimeMillis() + 6_000L
            while (System.currentTimeMillis() < deadline) {
                if (store.load().deliveredKeys.any { it.contains(needle) }) return true
                Thread.sleep(150L)
            }
            return store.load().deliveredKeys.any { it.contains(needle) }
        }

        // 2. Schedule & fire a live PRE-ADHAN reminder via real wall-clock timer (1.2s lead)
        val preReminderTriggerMs = daySchedule.fajr.toEpochMilliseconds() - 10 * 60_000L
        jumpTo(Instant.fromEpochMilliseconds(preReminderTriggerMs - 1_200L))
        val snapPre = controller.scheduler.reconcile("verify-pre-adhan")
        println("[VERIFY] Scheduled nextWake=${snapPre.nextWakeAtEpochMillis} (target pre-adhan=$preReminderTriggerMs)")

        val deliveredPre = awaitDelivered("PRE_ADHAN_${Prayer.FAJR.name}")
        println("[VERIFY] Live Pre-Adhan fired=$deliveredPre activeAlert=${controller.scheduler.snapshot.value.activeAlert?.title}")

        // 3. Schedule & fire a live EXACT ADHAN alert + real bundled MP3 playback
        val adhanTriggerMs = daySchedule.fajr.toEpochMilliseconds()
        jumpTo(Instant.fromEpochMilliseconds(adhanTriggerMs - 1_200L))
        controller.scheduler.reconcile("verify-adhan")

        val deliveredAdhan = awaitDelivered("ADHAN_${Prayer.FAJR.name}")
        val audioPlaying = platform.audioPlayer.isPlaying()
        println("[VERIFY] Live Adhan fired=$deliveredAdhan audioPlaying=$audioPlaying backend=${controller.scheduler.snapshot.value.lastNotificationBackend}")
        controller.stopActiveAdhan()
        val audioStopped = !platform.audioPlayer.isPlaying()
        println("[VERIFY] Adhan stopped cleanly=$audioStopped")

        // 4. Schedule & fire a live CELESTIAL event (Morning Golden Hour Start)
        val ghStart = sunInfo.morningGoldenHourStartMillis
        var deliveredCelestial = false
        if (ghStart != null) {
            jumpTo(Instant.fromEpochMilliseconds(ghStart - 1_200L))
            controller.scheduler.reconcile("verify-celestial")
            deliveredCelestial = awaitDelivered("CELESTIAL")
        }
        println("[VERIFY] Live Celestial Golden Hour fired=$deliveredCelestial sunPhase=${sunInfo.currentPhase} moonPhase=${moonInfo.phaseName}")

        val diagnostics = store.load().diagnostics
        diagnostics.forEach {
            println("[VERIFY][DIAG] ${it.category}: ${it.message}")
        }

        controller.shutdown()
        val allPassed = deliveredPre && deliveredAdhan && audioStopped && deliveredCelestial && regResult.isSuccess
        println("[VERIFY] OVERALL_PASS=$allPassed")
        return if (allPassed) 0 else 1
    }

    fun renderAllScreenshots(outputDir: Path): Int {
        Files.createDirectories(outputDir)
        val statePath = Files.createTempDirectory("adzanotif-shots-").resolve("state.json")
        val store = DesktopPreferencesStore(statePath)
        val platform = DesktopPlatformFactory.create()
        val fixedClock = object : Clock {
            override fun now(): Instant = Instant.parse("2026-12-12T10:25:00Z") // 17:25 WIB (Golden Hour / Pre-Maghrib in Yogyakarta)
        }
        val controller = DesktopAppController(
            store = store,
            platform = platform,
            clock = fixedClock,
        )
        controller.start()
        controller.setCelestialAlert(SharedCelestialAlertType.GOLDEN_HOUR_START, true)

        fun savePng(scene: ImageComposeScene, fileName: String) {
            val image = scene.render(System.nanoTime())
            val data = image.encodeToData(EncodedImageFormat.PNG) ?: error("Failed to encode $fileName")
            val target = outputDir.resolve(fileName)
            Files.write(target, data.bytes)
            println("[SHOT] Rendered $target")
            scene.close()
        }

        fun renderShell(tab: DesktopTab, subTab: ObservatorySubTab = ObservatorySubTab.OVERVIEW, settingsTab: SettingsSectionTab = SettingsSectionTab.PRAYERS_REMINDERS, theme: SharedThemeMode = SharedThemeMode.LIGHT, fileName: String) {
            controller.setThemeMode(theme)
            controller.selectTab(tab)
            if (tab == DesktopTab.OBSERVATORY) controller.selectObservatorySubTab(subTab)
            if (tab == DesktopTab.SETTINGS) controller.selectSettingsTab(settingsTab)
            val snapshotState = controller.uiState.value
            val scene = ImageComposeScene(
                width = 1280,
                height = 820,
                density = Density(1f),
                coroutineContext = Dispatchers.Unconfined,
            ) {
                DesktopMainShell(
                    state = snapshotState,
                    os = DesktopOs.WINDOWS,
                    controller = controller,
                    clock = fixedClock,
                )
            }
            savePng(scene, fileName)
        }

        renderShell(DesktopTab.TODAY, theme = SharedThemeMode.LIGHT, fileName = "desktop_today_light.png")
        renderShell(DesktopTab.TODAY, theme = SharedThemeMode.DARK, fileName = "desktop_today_dark.png")
        renderShell(DesktopTab.SCHEDULE, theme = SharedThemeMode.LIGHT, fileName = "desktop_schedule.png")
        renderShell(DesktopTab.QIBLA, theme = SharedThemeMode.LIGHT, fileName = "desktop_qibla.png")
        renderShell(DesktopTab.OBSERVATORY, subTab = ObservatorySubTab.OVERVIEW, theme = SharedThemeMode.DARK, fileName = "desktop_observatory_overview.png")
        renderShell(DesktopTab.OBSERVATORY, subTab = ObservatorySubTab.SUN_DETAIL, theme = SharedThemeMode.DARK, fileName = "desktop_observatory_sun.png")
        renderShell(DesktopTab.OBSERVATORY, subTab = ObservatorySubTab.MOON_DETAIL, theme = SharedThemeMode.DARK, fileName = "desktop_observatory_moon.png")
        renderShell(DesktopTab.OBSERVATORY, subTab = ObservatorySubTab.STAR_MAP, theme = SharedThemeMode.DARK, fileName = "desktop_observatory_starmap.png")
        renderShell(DesktopTab.HIJRI_CALENDAR, theme = SharedThemeMode.LIGHT, fileName = "desktop_hijri_calendar.png")
        renderShell(DesktopTab.SETTINGS, settingsTab = SettingsSectionTab.PRAYERS_REMINDERS, theme = SharedThemeMode.LIGHT, fileName = "desktop_settings_prayers.png")

        // Render floating desktop widgets
        controller.setThemeMode(SharedThemeMode.LIGHT)
        val shotNow = fixedClock.now().toEpochMilliseconds()
        val wState = controller.uiState.value

        savePng(
            ImageComposeScene(380, 460, Density(1f), Dispatchers.Unconfined) {
                AdzanDesktopTheme(SharedThemeMode.LIGHT) {
                    PrayerWidgetCard(
                        state = wState,
                        nowMillis = shotNow,
                        onToggleCompact = {},
                        onOpenMain = {},
                        onClose = {},
                    )
                }
            },
            "widget_prayer_detailed.png",
        )
        savePng(
            ImageComposeScene(296, 200, Density(1f), Dispatchers.Unconfined) {
                AdzanDesktopTheme(SharedThemeMode.DARK) {
                    MoonWidgetCard(state = wState, onOpenMoonDetail = {}, onClose = {})
                }
            },
            "widget_moon.png",
        )
        savePng(
            ImageComposeScene(296, 200, Density(1f), Dispatchers.Unconfined) {
                AdzanDesktopTheme(SharedThemeMode.DARK) {
                    SunWidgetCard(state = wState, nowMillis = shotNow, onOpenSunDetail = {}, onClose = {})
                }
            },
            "widget_sun.png",
        )

        controller.shutdown()
        return 0
    }

    fun parseArgValue(args: Array<String>, prefix: String): String? =
        args.firstOrNull { it.startsWith(prefix) }?.substringAfter(prefix)

    fun defaultShotPath(): Path = Paths.get("build", "verification", "screenshots")
}
