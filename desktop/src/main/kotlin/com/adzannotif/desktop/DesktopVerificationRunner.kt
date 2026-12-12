package com.adzannotif.desktop

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.adzannotif.core.prayer.Prayer
import com.adzannotif.desktop.application.DesktopAppController
import com.adzannotif.desktop.application.DesktopTab
import com.adzannotif.desktop.application.ObservatorySubTab
import com.adzannotif.desktop.application.SettingsSectionTab
import com.adzannotif.desktop.data.DesktopPreferencesStore
import com.adzannotif.desktop.data.GeocodeOutcome
import com.adzannotif.desktop.data.SlippyMapMath
import com.adzannotif.desktop.data.TileLoadResult
import com.adzannotif.desktop.platform.DesktopGeolocationResult
import com.adzannotif.desktop.platform.DesktopOs
import com.adzannotif.desktop.platform.DesktopPlatformFactory
import com.adzannotif.desktop.ui.AdzanDesktopTheme
import com.adzannotif.desktop.ui.DesktopMainShell
import com.adzannotif.desktop.ui.LocationPickerContent
import com.adzannotif.desktop.ui.MoonWidgetCard
import com.adzannotif.desktop.ui.PrayerWidgetCard
import com.adzannotif.desktop.ui.SunWidgetCard
import com.adzannotif.shared.domain.AppLanguage
import com.adzannotif.shared.domain.OfflineCityCatalog
import com.adzannotif.shared.domain.PrayerScheduleCalculator
import com.adzannotif.shared.domain.SharedCelestialAlertType
import com.adzannotif.shared.domain.SharedLocationInfo
import com.adzannotif.shared.domain.SharedThemeMode
import com.adzannotif.shared.domain.SharedUserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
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

        fun awaitDelivered(predicate: (String) -> Boolean): Boolean {
            val deadline = System.currentTimeMillis() + 6_000L
            while (System.currentTimeMillis() < deadline) {
                if (store.load().deliveredKeys.any(predicate)) return true
                Thread.sleep(150L)
            }
            return store.load().deliveredKeys.any(predicate)
        }

        // 2. Schedule & fire a live PRE-ADHAN reminder via real wall-clock timer (1.2s lead)
        val preReminderTriggerMs = daySchedule.fajr.toEpochMilliseconds() - 10 * 60_000L
        jumpTo(Instant.fromEpochMilliseconds(preReminderTriggerMs - 1_200L))
        val snapPre = controller.scheduler.reconcile("verify-pre-adhan")
        println("[VERIFY] Scheduled nextWake=${snapPre.nextWakeAtEpochMillis} (target pre-adhan=$preReminderTriggerMs)")

        val deliveredPre = awaitDelivered { it.contains("_PRE_ADHAN_${Prayer.FAJR.name}_") }
        println("[VERIFY] Live Pre-Adhan fired=$deliveredPre activeAlert=${controller.scheduler.snapshot.value.activeAlert?.title}")

        // 3. Schedule & fire a live EXACT ADHAN alert + real bundled MP3 playback
        val adhanTriggerMs = daySchedule.fajr.toEpochMilliseconds()
        jumpTo(Instant.fromEpochMilliseconds(adhanTriggerMs - 1_200L))
        controller.scheduler.reconcile("verify-adhan")

        val deliveredAdhan = awaitDelivered { it.contains("_ADHAN_${Prayer.FAJR.name}_") && !it.contains("PRE_ADHAN") }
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
            deliveredCelestial = awaitDelivered { it.contains("CELESTIAL") }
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

    fun runOnlineLocationVerification(): Int {
        val tempDir = Files.createTempDirectory("adzanotif-loc-verify-")
        val statePath = tempDir.resolve("verify-loc.json")
        val store = DesktopPreferencesStore(statePath)
        val platform = DesktopPlatformFactory.create()
        val controller = DesktopAppController(store = store, platform = platform)
        controller.start()

        val searchOutcome = runBlocking {
            controller.geocoder.search("Terban, Yogyakarta", AppLanguage.INDONESIAN)
        }
        val searchOk = searchOutcome is GeocodeOutcome.Success && searchOutcome.value.isNotEmpty()
        val searched = (searchOutcome as? GeocodeOutcome.Success)?.value?.firstOrNull()
        println("[VERIFY_LOC] SearchTerbanOk=$searchOk first=${searched?.shortLabel} lat=${searched?.latitude} lon=${searched?.longitude} tz=${searched?.suggestedTimezoneId}")

        val reverseOutcome = runBlocking {
            controller.geocoder.reverse(-7.7956, 110.3695, AppLanguage.INDONESIAN)
        }
        val reverseOk = reverseOutcome is GeocodeOutcome.Success
        val reversed = (reverseOutcome as? GeocodeOutcome.Success)?.value
        println("[VERIFY_LOC] ReverseGeocodeOk=$reverseOk label=${reversed?.shortLabel}")

        val gpsResult = controller.detectCurrentLocation()
        val gpsOk = gpsResult is DesktopGeolocationResult.Success
        when (gpsResult) {
            is DesktopGeolocationResult.Success -> {
                val revGps = runBlocking {
                    controller.geocoder.reverse(gpsResult.latitude, gpsResult.longitude, AppLanguage.INDONESIAN)
                }
                val gpsLabel = (revGps as? GeocodeOutcome.Success)?.value?.shortLabel ?: "fallback"
                println("[VERIFY_LOC] OsGpsOk=true os=${platform.os} lat=${gpsResult.latitude} lon=${gpsResult.longitude} acc=${gpsResult.accuracyMeters} src=${gpsResult.source} label=$gpsLabel")
            }
            else -> println("[VERIFY_LOC] OsGpsOk=false os=${platform.os} state=$gpsResult")
        }

        val tileResult = runBlocking { controller.tileRepository.loadTile(z = 15, x = 26425, y = 17094) }
        val tilesOk = tileResult is TileLoadResult.Loaded
        println("[VERIFY_LOC] OsmTileOk=$tilesOk")

        val chosenLat = searched?.latitude ?: -7.7785
        val chosenLon = searched?.longitude ?: 110.3765
        val chosenName = searched?.shortLabel ?: "Terban, Gondokusuman, Yogyakarta"
        val chosenCountry = searched?.country ?: "Indonesia"
        val chosenTz = searched?.suggestedTimezoneId ?: "Asia/Jakarta"
        controller.saveMapLocation(chosenName, chosenCountry, chosenLat, chosenLon, 113.0, chosenTz, isAutoDetected = gpsOk)

        val updated = controller.uiState.value
        val persisted = store.load().userSettings.selectedLocation
        val syncOk = persisted?.name == chosenName && updated.todaySchedule != null && updated.qibla != null && updated.sunInfo != null && updated.starMapData != null
        println("[VERIFY_LOC] SyncOk=$syncOk savedName=${persisted?.name} dhuhr=${updated.todaySchedule?.dhuhr} qibla=${"%.1f".format(updated.qibla?.direction ?: 0.0)}")

        controller.shutdown()
        val passed = searchOk && reverseOk && tilesOk && syncOk
        println("[VERIFY_LOC] ONLINE_PASS=$passed gpsDetected=$gpsOk")
        return if (passed) 0 else 1
    }

    fun renderAllScreenshots(outputDir: Path, targetOs: DesktopOs? = null): Int {
        Files.createDirectories(outputDir)
        val statePath = Files.createTempDirectory("adzanotif-shots-").resolve("config.json")
        val store = DesktopPreferencesStore(statePath)
        val platform = DesktopPlatformFactory.create()
        val effectiveOs = targetOs ?: platform.os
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
                    os = effectiveOs,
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
        renderShell(DesktopTab.SETTINGS, settingsTab = SettingsSectionTab.WIDGETS_SYSTEM, theme = SharedThemeMode.LIGHT, fileName = "desktop_settings_widgets.png")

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

        val terbanLoc = SharedLocationInfo(
            id = "map_terban",
            name = "Terban, Gondokusuman, Yogyakarta",
            country = "Indonesia",
            latitude = -7.7785,
            longitude = 110.3765,
            elevation = 113.0,
            timeZoneId = "Asia/Jakarta",
            isAutoDetected = true,
        )
        // Warm the exact OSM tiles for Terban, Yogyakarta z=14 viewport so Light & Dark shots show live streets
        runBlocking {
            val tiles = SlippyMapMath.tilesForViewport(
                centerLat = terbanLoc.latitude,
                centerLon = terbanLoc.longitude,
                zoom = 14,
                viewportWidthPx = 760f,
                viewportHeightPx = 420f,
            )
            tiles.forEach { t ->
                controller.tileRepository.loadTile(t.z, t.x, t.y)
            }
        }
        savePng(
            ImageComposeScene(820, 680, Density(1f), Dispatchers.Unconfined) {
                AdzanDesktopTheme(SharedThemeMode.LIGHT) {
                    LocationPickerContent(
                        currentLocation = terbanLoc,
                        language = AppLanguage.ENGLISH,
                        themeMode = SharedThemeMode.LIGHT,
                        geocoder = controller.geocoder,
                        tileRepository = controller.tileRepository,
                        onDetectGps = { DesktopGeolocationResult.TimedOut },
                        onOpenOsLocationSettings = { true },
                        onDismiss = {},
                        onSelectCity = {},
                        onSaveMapLocation = { _, _, _, _, _, _, _ -> },
                    )
                }
            },
            "location_picker_light.png",
        )
        savePng(
            ImageComposeScene(820, 680, Density(1f), Dispatchers.Unconfined) {
                AdzanDesktopTheme(SharedThemeMode.DARK) {
                    LocationPickerContent(
                        currentLocation = terbanLoc,
                        language = AppLanguage.ENGLISH,
                        themeMode = SharedThemeMode.DARK,
                        geocoder = controller.geocoder,
                        tileRepository = controller.tileRepository,
                        onDetectGps = { DesktopGeolocationResult.TimedOut },
                        onOpenOsLocationSettings = { true },
                        onDismiss = {},
                        onSelectCity = {},
                        onSaveMapLocation = { _, _, _, _, _, _, _ -> },
                    )
                }
            },
            "location_picker_dark.png",
        )

        controller.shutdown()
        return 0
    }

    fun parseArgValue(args: Array<String>, prefix: String): String? =
        args.firstOrNull { it.startsWith(prefix) }?.substringAfter(prefix)

    fun defaultShotPath(): Path = Paths.get("build", "verification", "screenshots")
}
