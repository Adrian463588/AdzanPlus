package com.adzannotif.desktop.platform

import com.adzannotif.desktop.platform.linux.GVariantCodec
import com.adzannotif.desktop.platform.linux.LinuxIconExtractor
import com.adzannotif.desktop.platform.linux.LinuxNotificationActionParser
import com.adzannotif.desktop.platform.linux.LinuxSleepSignalParser
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.time.ZoneId
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.math.abs

object LinuxAutostartEntry {
    fun buildDesktopFile(
        execPath: String,
        minimized: Boolean = false,
    ): String {
        val safeExec = execPath.replace("\"", "\\\"").replace("\n", "")
        val execLine = if (minimized) "\"$safeExec\" --minimized" else "\"$safeExec\""
        return """
            [Desktop Entry]
            Type=Application
            Name=AdzanNotif Desktop
            Comment=Offline Islamic prayer times, Adhan alerts, and observatory
            Exec=$execLine
            Icon=adzanotif-desktop
            Terminal=false
            Categories=Utility;
            X-GNOME-Autostart-enabled=true
        """.trimIndent()
    }
}

/**
 * Ubuntu / FreeDesktop D-Bus notification adapter (`org.freedesktop.Notifications`)
 * supporting urgency levels, interactive action buttons (`Stop Adhan`, `Snooze 10 min`,
 * `Dismiss`), `notify-send` fallback, and Tray fallback.
 */
class LinuxNotifier(
    private val trayFallback: ((String, String) -> Boolean)? = null,
    private val commandRunner: (List<String>) -> Result<Pair<Int, String>> = ::defaultLinuxCommand,
    private var actionHandler: ((String) -> Unit)? = null,
) : DesktopNotifier {
    private val listenerStarted = AtomicBoolean(false)
    private val monitorProcess = AtomicReference<Process?>(null)
    private val iconPath: String by lazy { LinuxIconExtractor.ensureIconFile() }

    override fun setActionHandler(handler: (String) -> Unit) {
        this.actionHandler = handler
    }

    override fun ensureRegistered(): Result<Unit> {
        startActionMonitorIfNeeded()
        return Result.success(Unit)
    }

    override fun sendNotification(
        id: String,
        title: String,
        body: String,
        isAlarm: Boolean,
    ): NotificationDispatchResult {
        startActionMonitorIfNeeded()
        val actions = if (isAlarm) {
            listOf("stop" to "Stop Adhan", "snooze" to "Snooze 10 min", "dismiss" to "Dismiss")
        } else {
            listOf("open" to "Open AdzanNotif")
        }
        val dbusCmd = GVariantCodec.buildGdbusNotifyCommand(
            appName = "AdzanNotif Desktop",
            iconPath = iconPath,
            summary = title,
            body = body,
            isAlarm = isAlarm,
            actionPairs = actions,
        )
        val dbusRes = commandRunner(dbusCmd)
        if (dbusRes.isSuccess) {
            val (code, output) = dbusRes.getOrThrow()
            if (code == 0) {
                return NotificationDispatchResult.Delivered("Ubuntu D-Bus (org.freedesktop.Notifications)")
            }
        }

        val urgency = if (isAlarm) "critical" else "normal"
        val notifySendCmd = buildList {
            add("notify-send")
            add("--app-name=AdzanNotif Desktop")
            add("--urgency=$urgency")
            if (iconPath.startsWith("/")) {
                add("--icon=$iconPath")
            }
            add(title)
            add(body)
        }
        val fallbackRes = commandRunner(notifySendCmd)
        if (fallbackRes.isSuccess) {
            val (code, output) = fallbackRes.getOrThrow()
            if (code == 0) {
                return NotificationDispatchResult.Delivered("Linux libnotify (notify-send)")
            }
            if (trayFallback?.invoke(title, body) == true) {
                return NotificationDispatchResult.Delivered("Linux Tray Fallback (notify-send exit=$code: $output)")
            }
            return NotificationDispatchResult.Failed("notify-send exit=$code: $output")
        }

        if (trayFallback?.invoke(title, body) == true) {
            return NotificationDispatchResult.Delivered("Linux Tray Fallback")
        }
        return NotificationDispatchResult.Failed(
            dbusRes.exceptionOrNull()?.message
                ?: fallbackRes.exceptionOrNull()?.message
                ?: "Linux notification failed",
        )
    }

    override fun backendName(): String = "Ubuntu D-Bus / Freedesktop Notify"

    private fun startActionMonitorIfNeeded() {
        if (actionHandler == null || !listenerStarted.compareAndSet(false, true)) return
        // Only start live D-Bus monitor when using the default system runner and a session bus exists.
        if (System.getenv("DBUS_SESSION_BUS_ADDRESS").isNullOrBlank()) return
        thread(isDaemon = true, name = "linux-dbus-notify-actions") {
            runCatching {
                val proc = ProcessBuilder(
                    "gdbus",
                    "monitor",
                    "--session",
                    "--dest",
                    "org.freedesktop.Notifications",
                    "--object-path",
                    "/org/freedesktop/Notifications",
                ).redirectErrorStream(true).start()
                monitorProcess.set(proc)
                proc.inputStream.bufferedReader().useLines { lines ->
                    for (line in lines) {
                        val action = LinuxNotificationActionParser.parseActionInvoked(line)
                        if (action != null) {
                            actionHandler?.invoke(action)
                        }
                    }
                }
            }
        }
    }

    fun close() {
        monitorProcess.getAndSet(null)?.destroyForcibly()
    }
}

/**
 * Ubuntu audio playback adapter supporting PipeWire (`pw-play`), PulseAudio (`paplay`),
 * ALSA (`aplay`), and JavaSound (`JvmAudioPlayer`) for bundled Adhan MP3s, custom files,
 * and pre-Adhan chimes.
 */
class LinuxAudioPlayer(
    private val fallback: JvmAudioPlayer,
) : DesktopAudioPlayer by fallback {
    private val activeProc = AtomicReference<Process?>(null)

    override fun playBundledResource(resourcePath: String, volumePercent: Int, onCompleted: () -> Unit): Result<Unit> {
        val jvmRes = fallback.playBundledResource(resourcePath, volumePercent, onCompleted)
        if (jvmRes.isSuccess) return jvmRes
        val wavFile = LinuxIconExtractor.ensureWavTempForMp3(resourcePath)
            ?: return jvmRes
        return playWithLinuxCli(wavFile, volumePercent, onCompleted)
    }

    override fun playCustomFile(filePath: String, volumePercent: Int, onCompleted: () -> Unit): Result<Unit> {
        val file = File(filePath)
        if (!file.exists()) return Result.failure(IllegalArgumentException("Audio file unavailable"))
        if (file.extension.equals("mp3", ignoreCase = true) || file.extension.equals("wav", ignoreCase = true)) {
            val jvmRes = fallback.playCustomFile(filePath, volumePercent, onCompleted)
            if (jvmRes.isSuccess) return jvmRes
            if (file.extension.equals("wav", ignoreCase = true)) {
                return playWithLinuxCli(file, volumePercent, onCompleted)
            }
        }
        return playWithLinuxCli(file, volumePercent, onCompleted)
    }

    private fun playWithLinuxCli(file: File, volumePercent: Int, onCompleted: () -> Unit): Result<Unit> {
        stop()
        val paVol = ((volumePercent.coerceIn(0, 100) / 100.0) * 65536.0).toInt().coerceIn(0, 65536)
        val candidates = listOf(
            listOf("pw-play", "--volume", "%.2f".format(volumePercent.coerceIn(0, 100) / 100.0), file.absolutePath),
            listOf("paplay", "--volume=$paVol", file.absolutePath),
            listOf("aplay", file.absolutePath),
        )
        for (cmd in candidates) {
            val started = runCatching { ProcessBuilder(cmd).start() }.getOrNull() ?: continue
            activeProc.set(started)
            thread(isDaemon = true, name = "linux-cli-audio") {
                runCatching { started.waitFor() }
                activeProc.compareAndSet(started, null)
                onCompleted()
            }
            return Result.success(Unit)
        }
        return Result.failure(IllegalStateException("No Ubuntu audio playback backend available (JavaSound/pw-play/paplay/aplay)"))
    }

    override fun stop() {
        activeProc.getAndSet(null)?.destroyForcibly()
        fallback.stop()
    }

    override fun isPlaying(): Boolean = activeProc.get()?.isAlive == true || fallback.isPlaying()
}

class LinuxAutostart(
    private val desktopFilePath: Path = defaultAutostartPath(),
) : DesktopAutostart {
    override fun isEnabled(): Boolean = Files.exists(desktopFilePath)

    override fun setEnabled(enabled: Boolean): Result<Unit> = runCatching {
        if (enabled) {
            val exe = ProcessHandle.current().info().command().orElse("adzanotif-desktop")
            Files.createDirectories(desktopFilePath.parent)
            Files.writeString(desktopFilePath, LinuxAutostartEntry.buildDesktopFile(exe, minimized = true))
        } else {
            Files.deleteIfExists(desktopFilePath)
            Files.deleteIfExists(legacyAutostartPath())
        }
    }

    companion object {
        fun defaultAutostartPath(): Path {
            val configHome = System.getenv("XDG_CONFIG_HOME")?.takeIf { it.isNotBlank() }
                ?: Paths.get(System.getProperty("user.home"), ".config").toString()
            return Paths.get(configHome, "autostart", "adzannotif.desktop")
        }

        private fun legacyAutostartPath(): Path {
            val configHome = System.getenv("XDG_CONFIG_HOME")?.takeIf { it.isNotBlank() }
                ?: Paths.get(System.getProperty("user.home"), ".config").toString()
            return Paths.get(configHome, "autostart", "adzanotif-desktop.desktop")
        }
    }
}

/**
 * Monitors Ubuntu systemd-logind (`PrepareForSleep`) over D-Bus, timezone shifts,
 * and monotonic clock jumps so prayer & celestial schedules stay accurate after suspend or clock changes.
 */
class LinuxSystemEventMonitor : DesktopSystemEventMonitor {
    private val running = AtomicBoolean(false)
    private val logindProc = AtomicReference<Process?>(null)
    private var executor: ScheduledExecutorService? = null

    override fun start(onSystemEvent: (String) -> Unit) {
        if (!running.compareAndSet(false, true)) return

        thread(isDaemon = true, name = "linux-logind-sleep-monitor") {
            runCatching {
                val proc = ProcessBuilder(
                    "gdbus",
                    "monitor",
                    "--system",
                    "--dest",
                    "org.freedesktop.login1",
                    "--object-path",
                    "/org/freedesktop/login1",
                ).redirectErrorStream(true).start()
                logindProc.set(proc)
                proc.inputStream.bufferedReader().useLines { lines ->
                    for (line in lines) {
                        if (!running.get()) break
                        if (LinuxSleepSignalParser.isWakeFromSleepSignal(line)) {
                            onSystemEvent("Ubuntu resume from suspend (logind)")
                        }
                    }
                }
            }
        }

        val exec = Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "linux-clock-tz-monitor").apply { isDaemon = true }
        }
        executor = exec
        var lastWall = System.currentTimeMillis()
        var lastMono = System.nanoTime()
        var lastZone = ZoneId.systemDefault().id
        exec.scheduleAtFixedRate({
            if (!running.get()) return@scheduleAtFixedRate
            val nowWall = System.currentTimeMillis()
            val nowMono = System.nanoTime()
            val wallDelta = nowWall - lastWall
            val monoDelta = (nowMono - lastMono) / 1_000_000L
            lastWall = nowWall
            lastMono = nowMono
            val currentZone = ZoneId.systemDefault().id
            if (currentZone != lastZone) {
                lastZone = currentZone
                onSystemEvent("System timezone change ($currentZone)")
            } else if (abs(wallDelta - monoDelta) > 90_000L) {
                onSystemEvent("System clock jump detected")
            }
        }, 60, 60, TimeUnit.SECONDS)
    }

    override fun stop() {
        running.set(false)
        logindProc.getAndSet(null)?.destroyForcibly()
        executor?.shutdownNow()
        executor = null
    }
}

internal fun defaultLinuxCommand(cmd: List<String>): Result<Pair<Int, String>> = runCatching {
    val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
    val output = proc.inputStream.bufferedReader().readText().trim()
    proc.waitFor() to output
}
