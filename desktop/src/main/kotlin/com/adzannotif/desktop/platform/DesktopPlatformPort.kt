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

interface DesktopNotifier {
    fun ensureRegistered(): Result<Unit>
    fun sendNotification(id: String, title: String, body: String, isAlarm: Boolean): NotificationDispatchResult
    fun backendName(): String
    fun setActionHandler(handler: (String) -> Unit) {}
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
}

interface DesktopSystemEventMonitor {
    fun start(onSystemEvent: (String) -> Unit)
    fun stop()
}

data class DesktopPlatformBundle(
    val os: DesktopOs,
    val notifier: DesktopNotifier,
    val audioPlayer: DesktopAudioPlayer,
    val autostart: DesktopAutostart,
    val systemMonitor: DesktopSystemEventMonitor,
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
            )
            DesktopOs.MACOS -> DesktopPlatformBundle(
                os = os,
                notifier = MacOsNotifier(trayFallback = trayFallback),
                audioPlayer = MacOsAudioPlayer(jvmAudio),
                autostart = MacOsAutostart(),
                systemMonitor = PollingClockJumpMonitor(),
            )
            DesktopOs.LINUX -> DesktopPlatformBundle(
                os = os,
                notifier = LinuxNotifier(trayFallback = trayFallback, actionHandler = onNotificationAction),
                audioPlayer = LinuxAudioPlayer(jvmAudio),
                autostart = LinuxAutostart(),
                systemMonitor = LinuxSystemEventMonitor(),
            )
        }
    }
}
