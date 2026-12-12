package com.adzannotif.desktop.data

import com.adzannotif.shared.domain.AppLanguage
import com.adzannotif.shared.domain.OfflineCityCatalog
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopPreferencesStoreTest {
    @Test
    fun savesAndReloadsPreferencesAtomically() {
        val tempDir = Files.createTempDirectory("adzanotif-prefs-test")
        val stateFile = tempDir.resolve("state.json")
        val store = DesktopPreferencesStore(stateFile)

        val initial = store.load()
        assertEquals(AppLanguage.ENGLISH, initial.userSettings.language)

        val updated = initial.copy(
            userSettings = initial.userSettings.copy(
                language = AppLanguage.INDONESIAN,
                selectedLocation = OfflineCityCatalog.allCities.first { it.id == "id_jakarta" },
            ),
            audioVolumePercent = 75,
            audioMuted = true,
            launchAtLogin = true,
            prayerWidget = initial.prayerWidget.copy(opacity = 0.85f, locked = true),
            deliveredKeys = setOf("2026-12-12_ADHAN_FAJR_r1"),
        )
        store.save(updated)

        val reloaded = store.load()
        assertEquals(AppLanguage.INDONESIAN, reloaded.userSettings.language)
        assertEquals("id_jakarta", reloaded.userSettings.selectedLocation?.id)
        assertEquals(75, reloaded.audioVolumePercent)
        assertTrue(reloaded.audioMuted)
        assertEquals(0.85f, reloaded.prayerWidget.opacity)
        assertTrue(reloaded.prayerWidget.locked)
        assertTrue(reloaded.launchAtLogin)
        assertTrue("2026-12-12_ADHAN_FAJR_r1" in reloaded.deliveredKeys)
    }

    @Test
    fun resolvesMacOsApplicationSupportAndCachesDirectoriesAndMigratesLegacyState() {
        val tempHome = Files.createTempDirectory("adzanotif-macos-dirs")
        val configDir = DesktopPreferencesStore.macOsConfigDir(tempHome.toString())
        val cacheDir = DesktopPreferencesStore.macOsCacheDir(tempHome.toString())
        assertEquals(tempHome.resolve("Library").resolve("Application Support").resolve("AdzanNotif"), configDir)
        assertEquals(tempHome.resolve("Library").resolve("Caches").resolve("AdzanNotif"), cacheDir)

        Files.createDirectories(configDir)
        val legacyFile = configDir.resolve("state.json")
        DesktopPreferencesStore(legacyFile).save(DesktopAppPreferences(audioVolumePercent = 68, startMinimizedAtLogin = true))

        val migratedStore = DesktopPreferencesStore(
            filePath = configDir.resolve("config.json"),
            legacyFallbackPath = legacyFile,
        )
        val loaded = migratedStore.load()
        assertEquals(68, loaded.audioVolumePercent)
        assertTrue(loaded.startMinimizedAtLogin)
    }

    @Test
    fun resolvesLinuxXdgConfigAndDataDirectoriesAndMigratesLegacyState() {
        val tempHome = Files.createTempDirectory("adzanotif-xdg-test")
        val legacyDir = tempHome.resolve(".config").resolve("adzanotif")
        Files.createDirectories(legacyDir)
        val legacyStore = DesktopPreferencesStore(legacyDir.resolve("state.json"))
        val saved = legacyStore.load().copy(audioVolumePercent = 62)
        legacyStore.save(saved)

        val cfgDir = DesktopPreferencesStore.linuxConfigDir(
            xdgConfigHome = tempHome.resolve(".custom-config").toString(),
            userHome = tempHome.toString(),
        )
        val dataDir = DesktopPreferencesStore.linuxDataDir(
            xdgDataHome = tempHome.resolve(".custom-data").toString(),
            userHome = tempHome.toString(),
        )
        assertTrue(cfgDir.endsWith("adzannotif"))
        assertTrue(dataDir.endsWith("adzannotif"))

        val xdgDefaultCfg = DesktopPreferencesStore.linuxConfigDir(xdgConfigHome = null, userHome = tempHome.toString())
        assertEquals(tempHome.resolve(".config").resolve("adzannotif"), xdgDefaultCfg)
        val targetConfigFile = xdgDefaultCfg.resolve("config.json")
        val migratedStore = DesktopPreferencesStore(
            filePath = targetConfigFile,
            legacyFallbackPath = legacyDir.resolve("state.json"),
        )
        assertEquals(62, migratedStore.load().audioVolumePercent)
    }

    @Test
    fun diagnosticLogRedactsCoordinatesAndAudioFilePaths() {
        val tempDir = Files.createTempDirectory("adzanotif-diag-test")
        val store = DesktopPreferencesStore(tempDir.resolve("state.json"))
        val redacted = store.redactForDiagnostics(
            "Location -7.7956, 110.3695 audio C:\\Users\\Example\\Music\\custom.mp3",
        )
        assertFalse(redacted.contains("-7.7956"))
        assertFalse(redacted.contains("110.3695"))
        assertFalse(redacted.contains("custom.mp3"))
    }
}
