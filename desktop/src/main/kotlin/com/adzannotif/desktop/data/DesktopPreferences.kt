package com.adzannotif.desktop.data

import com.adzannotif.shared.domain.OfflineCityCatalog
import com.adzannotif.shared.domain.SharedAllAlarmSettings
import com.adzannotif.shared.domain.SharedLocationInfo
import com.adzannotif.shared.domain.SharedUserSettings
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.awt.GraphicsEnvironment
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.util.Locale

@Serializable
data class ScreenRect(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
)

@Serializable
data class WidgetGeometry(
    val x: Int = 40,
    val y: Int = 64,
    val width: Int = 360,
    val height: Int = 430,
    val visible: Boolean = false,
    val alwaysOnTop: Boolean = true,
    val compactMode: Boolean = false,
    val opacity: Float = 1.0f,
    val locked: Boolean = false,
)

@Serializable
data class MissedAlertRecord(
    val idempotencyKey: String,
    val title: String,
    val scheduledAtMillis: Long,
    val detectedAtMillis: Long,
    val audioSuppressed: Boolean,
)

@Serializable
data class DiagnosticEntry(
    val epochMillis: Long,
    val category: String,
    val message: String,
)

@Serializable
data class DesktopAppPreferences(
    val userSettings: SharedUserSettings = SharedUserSettings(
        selectedLocation = OfflineCityCatalog.defaultCity(),
    ),
    val alarmSettings: SharedAllAlarmSettings = SharedAllAlarmSettings(),
    val savedLocations: List<SharedLocationInfo> = listOf(OfflineCityCatalog.defaultCity()),
    val profileRevision: Long = 1L,
    val audioVolumePercent: Int = 85,
    val audioMuted: Boolean = false,
    val missedGraceMinutes: Int = 15,
    val minimizeToTrayOnClose: Boolean = true,
    val launchAtLogin: Boolean = false,
    val startMinimizedAtLogin: Boolean = false,
    val prayerWidget: WidgetGeometry = WidgetGeometry(x = 40, y = 64, width = 360, height = 430, visible = false),
    val moonWidget: WidgetGeometry = WidgetGeometry(x = 420, y = 64, width = 264, height = 176, visible = false),
    val sunWidget: WidgetGeometry = WidgetGeometry(x = 420, y = 260, width = 264, height = 176, visible = false),
    val deliveredKeys: Set<String> = emptySet(),
    val missedHistory: List<MissedAlertRecord> = emptyList(),
    val diagnostics: List<DiagnosticEntry> = emptyList(),
    val lastCheckedEpochMillis: Long? = null,
)

object BoundsSanitizer {
    fun currentMonitorBounds(): List<ScreenRect> {
        if (GraphicsEnvironment.isHeadless()) {
            return listOf(ScreenRect(0, 0, 1920, 1080))
        }
        return runCatching {
            GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.map { device ->
                val b = device.defaultConfiguration.bounds
                ScreenRect(b.x, b.y, b.width, b.height)
            }
        }.getOrDefault(listOf(ScreenRect(0, 0, 1920, 1080)))
            .ifEmpty { listOf(ScreenRect(0, 0, 1920, 1080)) }
    }

    fun clampToScreens(geometry: WidgetGeometry, screens: List<ScreenRect>): WidgetGeometry {
        val activeScreens = screens.ifEmpty { return geometry }
        val matching = activeScreens.firstOrNull { screen ->
            geometry.x + geometry.width / 2 in screen.x until (screen.x + screen.width) &&
                geometry.y + geometry.height / 2 in screen.y until (screen.y + screen.height)
        } ?: activeScreens.first()

        val maxW = matching.width.coerceAtLeast(220)
        val maxH = matching.height.coerceAtLeast(130)
        val clampedW = geometry.width.coerceIn(220, maxW)
        val clampedH = geometry.height.coerceIn(130, maxH)
        val clampedX = geometry.x.coerceIn(matching.x, matching.x + matching.width - clampedW)
        val clampedY = geometry.y.coerceIn(matching.y, matching.y + matching.height - clampedH)

        return geometry.copy(x = clampedX, y = clampedY, width = clampedW, height = clampedH)
    }
}

class DesktopPreferencesStore(
    private val filePath: Path = defaultStatePath(),
    private val legacyFallbackPath: Path? = defaultLegacyStatePath(),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }
    private val lock = Any()

    fun dataDir(): Path = filePath.parent ?: defaultDataDir()

    fun load(): DesktopAppPreferences = synchronized(lock) {
        val targetPath = when {
            Files.exists(filePath) -> filePath
            legacyFallbackPath != null && Files.exists(legacyFallbackPath) -> legacyFallbackPath
            else -> return DesktopAppPreferences()
        }
        return runCatching {
            val raw = Files.readString(targetPath)
            json.decodeFromString<DesktopAppPreferences>(raw)
        }.getOrElse {
            DesktopAppPreferences()
        }
    }

    fun save(preferences: DesktopAppPreferences) = synchronized(lock) {
        val parent = filePath.parent
        if (parent != null) {
            Files.createDirectories(parent)
        }
        val prunedKeys = preferences.deliveredKeys.toList().takeLast(200).toSet()
        val prunedMissed = preferences.missedHistory.takeLast(50)
        val prunedDiag = preferences.diagnostics.takeLast(80)
        val normalized = preferences.copy(
            deliveredKeys = prunedKeys,
            missedHistory = prunedMissed,
            diagnostics = prunedDiag,
        )
        val tempFile = filePath.resolveSibling("${filePath.fileName}.tmp")
        Files.writeString(tempFile, json.encodeToString(normalized))
        runCatching {
            Files.move(tempFile, filePath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }.getOrElse {
            Files.move(tempFile, filePath, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    fun redactForDiagnostics(message: String): String {
        val withoutCoords = COORD_REGEX.replace(message, "[redacted-coord]")
        val withoutWinPaths = WIN_PATH_REGEX.replace(withoutCoords, "[redacted-path]")
        return UNIX_PATH_REGEX.replace(withoutWinPaths, "[redacted-path]")
    }

    companion object {
        private val COORD_REGEX = Regex("""-?\d{1,3}\.\d{3,}""")
        private val WIN_PATH_REGEX = Regex("""[A-Za-z]:\\[^\s]+""")
        private val UNIX_PATH_REGEX = Regex("""/(?:Users|home|var|tmp|opt)/[^\s]+""")

        fun linuxConfigDir(
            xdgConfigHome: String? = System.getenv("XDG_CONFIG_HOME"),
            userHome: String = System.getProperty("user.home"),
        ): Path {
            val base = xdgConfigHome?.takeIf { it.isNotBlank() }?.let { Paths.get(it) }
                ?: Paths.get(userHome, ".config")
            return base.resolve("adzannotif")
        }

        fun linuxDataDir(
            xdgDataHome: String? = System.getenv("XDG_DATA_HOME"),
            userHome: String = System.getProperty("user.home"),
        ): Path {
            val base = xdgDataHome?.takeIf { it.isNotBlank() }?.let { Paths.get(it) }
                ?: Paths.get(userHome, ".local", "share")
            return base.resolve("adzannotif")
        }

        fun macOsConfigDir(
            userHome: String = System.getProperty("user.home"),
        ): Path = Paths.get(userHome, "Library", "Application Support", "AdzanNotif")

        fun macOsCacheDir(
            userHome: String = System.getProperty("user.home"),
        ): Path = Paths.get(userHome, "Library", "Caches", "AdzanNotif")

        fun defaultConfigDir(): Path {
            val os = System.getProperty("os.name").lowercase(Locale.ROOT)
            val home = System.getProperty("user.home")
            return when {
                os.contains("win") -> {
                    val appData = System.getenv("APPDATA")?.takeIf { it.isNotBlank() }
                    if (appData != null) Paths.get(appData, "AdzanNotif") else Paths.get(home, "AppData", "Roaming", "AdzanNotif")
                }
                os.contains("mac") -> macOsConfigDir(home)
                else -> linuxConfigDir(userHome = home)
            }
        }

        fun defaultDataDir(): Path {
            val os = System.getProperty("os.name").lowercase(Locale.ROOT)
            val home = System.getProperty("user.home")
            return when {
                os.contains("win") -> defaultConfigDir()
                os.contains("mac") -> macOsConfigDir(home)
                else -> linuxDataDir(userHome = home)
            }
        }

        fun defaultCacheDir(): Path {
            val os = System.getProperty("os.name").lowercase(Locale.ROOT)
            val home = System.getProperty("user.home")
            return when {
                os.contains("win") -> defaultDataDir().resolve("cache")
                os.contains("mac") -> macOsCacheDir(home)
                else -> Paths.get(System.getenv("XDG_CACHE_HOME")?.takeIf { it.isNotBlank() } ?: Paths.get(home, ".cache").toString(), "adzannotif")
            }
        }

        fun defaultStatePath(): Path {
            val os = System.getProperty("os.name").lowercase(Locale.ROOT)
            return if (os.contains("win")) {
                defaultConfigDir().resolve("state.json")
            } else {
                defaultConfigDir().resolve("config.json")
            }
        }

        fun defaultLegacyStatePath(): Path? {
            val os = System.getProperty("os.name").lowercase(Locale.ROOT)
            if (os.contains("win")) return null
            val home = System.getProperty("user.home")
            if (os.contains("mac")) {
                return macOsConfigDir(home).resolve("state.json")
            }
            val xdg = System.getenv("XDG_CONFIG_HOME")?.takeIf { it.isNotBlank() }
            val base = if (xdg != null) Paths.get(xdg) else Paths.get(home, ".config")
            return base.resolve("adzanotif").resolve("state.json")
        }
    }
}
