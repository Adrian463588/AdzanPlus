package com.adzannotif.desktop.platform

import java.util.Locale

enum class DesktopOs {
    WINDOWS,
    MACOS,
    LINUX,
    ;

    companion object {
        fun detect(): DesktopOs {
            val os = System.getProperty("os.name").lowercase(Locale.ROOT)
            return when {
                os.contains("win") -> WINDOWS
                os.contains("mac") -> MACOS
                else -> LINUX
            }
        }
    }
}

sealed interface NotificationDispatchResult {
    data class Delivered(val backend: String) : NotificationDispatchResult
    data class Failed(val reason: String) : NotificationDispatchResult
}

enum class NotificationPermissionStatus {
    GRANTED,
    NOT_DETERMINED,
    DENIED,
    UNAVAILABLE,
}

interface DesktopNotifier {
    fun ensureRegistered(): Result<Unit>
    fun sendNotification(id: String, title: String, body: String, isAlarm: Boolean): NotificationDispatchResult
    fun backendName(): String
    fun setActionHandler(handler: (String) -> Unit) {}
    fun permissionStatus(): NotificationPermissionStatus = NotificationPermissionStatus.GRANTED
    fun requestPermission(): NotificationPermissionStatus = permissionStatus()
    fun openSystemNotificationSettings(): Boolean = false
}

interface DesktopAudioPlayer {
    fun playBundledResource(resourcePath: String, volumePercent: Int, onCompleted: () -> Unit = {}): Result<Unit>
    fun playCustomFile(filePath: String, volumePercent: Int, onCompleted: () -> Unit = {}): Result<Unit>
    fun playChime(volumePercent: Int): Result<Unit>
    fun stop()
    fun isPlaying(): Boolean
}

interface DesktopAutostart {
    fun isEnabled(): Boolean
    fun setEnabled(enabled: Boolean): Result<Unit>
    fun setEnabled(enabled: Boolean, startMinimized: Boolean): Result<Unit> = setEnabled(enabled)
}

interface DesktopSystemEventMonitor {
    fun start(onSystemEvent: (String) -> Unit)
    fun stop()
}

sealed interface DesktopGeolocationResult {
    data class Success(
        val latitude: Double,
        val longitude: Double,
        val accuracyMeters: Double?,
        val source: String,
    ) : DesktopGeolocationResult

    data class PermissionDenied(val guidance: String) : DesktopGeolocationResult
    data object TimedOut : DesktopGeolocationResult
    data class Unavailable(val reason: String) : DesktopGeolocationResult
}

interface DesktopLocationProvider {
    fun detectCurrentLocation(timeoutSeconds: Long = 12L): DesktopGeolocationResult
    fun openOsLocationSettings(): Boolean = false
}

class UnsupportedLocationProvider(
    private val reason: String = "OS location services unavailable; pick on map or select an offline city.",
) : DesktopLocationProvider {
    override fun detectCurrentLocation(timeoutSeconds: Long): DesktopGeolocationResult =
        DesktopGeolocationResult.Unavailable(reason)
}

data class DesktopPlatformBundle(
    val os: DesktopOs,
    val notifier: DesktopNotifier,
    val audioPlayer: DesktopAudioPlayer,
    val autostart: DesktopAutostart,
    val systemMonitor: DesktopSystemEventMonitor,
    val locationProvider: DesktopLocationProvider = UnsupportedLocationProvider(),
)

object DesktopPlatformFactory {
    fun create(
        trayFallback: ((String, String) -> Boolean)? = null,
        onNotificationAction: ((String) -> Unit)? = null,
    ): DesktopPlatformBundle {
        val os = DesktopOs.detect()
        val jvmAudio = JvmAudioPlayer()
        return when (os) {
            DesktopOs.WINDOWS -> DesktopPlatformBundle(
                os = os,
                notifier = WindowsToastNotifier(trayFallback = trayFallback),
                audioPlayer = jvmAudio,
                autostart = WindowsAutostart(),
                systemMonitor = WindowsSystemEventMonitor(),
                locationProvider = WindowsLocationProvider(),
            )
            DesktopOs.MACOS -> DesktopPlatformBundle(
                os = os,
                notifier = com.adzannotif.desktop.platform.macos.MacOsNotifier(
                    trayFallback = trayFallback,
                    actionHandler = onNotificationAction,
                ),
                audioPlayer = com.adzannotif.desktop.platform.macos.MacOsAudioPlayer(jvmAudio),
                autostart = com.adzannotif.desktop.platform.macos.MacOsAutostart(),
                systemMonitor = com.adzannotif.desktop.platform.macos.MacOsSystemEventMonitor(),
                locationProvider = com.adzannotif.desktop.platform.macos.MacOsLocationProvider(),
            )
            DesktopOs.LINUX -> DesktopPlatformBundle(
                os = os,
                notifier = LinuxNotifier(trayFallback = trayFallback, actionHandler = onNotificationAction),
                audioPlayer = LinuxAudioPlayer(jvmAudio),
                autostart = LinuxAutostart(),
                systemMonitor = LinuxSystemEventMonitor(),
                locationProvider = LinuxLocationProvider(),
            )
        }
    }
}
