package com.adzannotif.desktop.platform

import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs

object MacOsLaunchAgent {
    fun buildPlist(label: String, executablePath: String): String = """
        <?xml version="1.0" encoding="UTF-8"?>
        <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
        <plist version="1.0">
        <dict>
          <key>Label</key>
          <string>${escapeXml(label)}</string>
          <key>ProgramArguments</key>
          <array>
            <string>${escapeXml(executablePath)}</string>
          </array>
          <key>RunAtLoad</key>
          <true/>
        </dict>
        </plist>
    """.trimIndent()

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}

class MacOsNotifier(
    private val trayFallback: ((String, String) -> Boolean)? = null,
    private val commandRunner: (List<String>) -> Result<Pair<Int, String>> = ::defaultRunCommand,
) : DesktopNotifier {
    override fun ensureRegistered(): Result<Unit> = Result.success(Unit)

    override fun sendNotification(
        id: String,
        title: String,
        body: String,
        isAlarm: Boolean,
    ): NotificationDispatchResult {
        val escapedTitle = escapeAppleScript(title)
        val escapedBody = escapeAppleScript(body)
        val soundClause = if (isAlarm) "" else " sound name \"Glass\""
        val script = "display notification \"$escapedBody\" with title \"AdzanNotif Desktop\" subtitle \"$escapedTitle\"$soundClause"
        val res = commandRunner(listOf("osascript", "-e", script))
        if (res.isSuccess) {
            val (code, output) = res.getOrThrow()
            if (code == 0) {
                return NotificationDispatchResult.Delivered("macOS osascript UserNotification")
            }
            if (trayFallback?.invoke(title, body) == true) {
                return NotificationDispatchResult.Delivered("macOS Menu Bar Fallback (osascript exit=$code: $output)")
            }
            return NotificationDispatchResult.Failed("osascript exit=$code: $output")
        }
        if (trayFallback?.invoke(title, body) == true) {
            return NotificationDispatchResult.Delivered("macOS Menu Bar Fallback")
        }
        return NotificationDispatchResult.Failed(res.exceptionOrNull()?.message ?: "macOS notification failed")
    }

    override fun backendName(): String = "macOS Notification Center"

    private fun escapeAppleScript(raw: String): String = raw
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", " ")
        .replace("\r", "")
}

class MacOsAudioPlayer(
    private val fallback: JvmAudioPlayer,
) : DesktopAudioPlayer by fallback {
    private val activeProc = AtomicReference<Process?>(null)

    override fun playCustomFile(filePath: String, volumePercent: Int, onCompleted: () -> Unit): Result<Unit> {
        stop()
        val file = File(filePath)
        if (!file.exists()) return Result.failure(IllegalArgumentException("Audio file unavailable"))
        return runCatching {
            val vol = (volumePercent.coerceIn(0, 100) / 100.0).toString()
            val proc = ProcessBuilder("afplay", "-v", vol, file.absolutePath).start()
            activeProc.set(proc)
            Thread {
                runCatching { proc.waitFor() }
                activeProc.compareAndSet(proc, null)
                onCompleted()
            }.apply { isDaemon = true }.start()
        }.recoverCatching {
            fallback.playCustomFile(filePath, volumePercent, onCompleted).getOrThrow()
        }
    }

    override fun stop() {
        activeProc.getAndSet(null)?.destroyForcibly()
        fallback.stop()
    }

    override fun isPlaying(): Boolean = activeProc.get()?.isAlive == true || fallback.isPlaying()
}

class MacOsAutostart(
    private val plistPath: Path = Paths.get(System.getProperty("user.home"), "Library", "LaunchAgents", "com.adzannotif.desktop.plist"),
) : DesktopAutostart {
    private val label = "com.adzannotif.desktop"

    override fun isEnabled(): Boolean = Files.exists(plistPath)

    override fun setEnabled(enabled: Boolean): Result<Unit> = runCatching {
        if (enabled) {
            val exe = ProcessHandle.current().info().command().orElse("/Applications/AdzanNotif Desktop.app/Contents/MacOS/AdzanNotif Desktop")
            Files.createDirectories(plistPath.parent)
            Files.writeString(plistPath, MacOsLaunchAgent.buildPlist(label, exe))
        } else {
            Files.deleteIfExists(plistPath)
        }
    }
}

private fun defaultRunCommand(cmd: List<String>): Result<Pair<Int, String>> = runCatching {
    val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
    val output = proc.inputStream.bufferedReader().readText().trim()
    proc.waitFor() to output
}

class PollingClockJumpMonitor : DesktopSystemEventMonitor {
    private val running = AtomicBoolean(false)
    private var executor: ScheduledExecutorService? = null

    override fun start(onSystemEvent: (String) -> Unit) {
        if (!running.compareAndSet(false, true)) return
        val exec = Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "clock-jump-monitor").apply { isDaemon = true }
        }
        executor = exec
        var lastWall = System.currentTimeMillis()
        var lastMono = System.nanoTime()
        exec.scheduleAtFixedRate({
            if (!running.get()) return@scheduleAtFixedRate
            val nowWall = System.currentTimeMillis()
            val nowMono = System.nanoTime()
            val wallDelta = nowWall - lastWall
            val monoDelta = (nowMono - lastMono) / 1_000_000L
            lastWall = nowWall
            lastMono = nowMono
            if (abs(wallDelta - monoDelta) > 90_000L) {
                onSystemEvent("System clock jump detected")
            }
        }, 60, 60, TimeUnit.SECONDS)
    }

    override fun stop() {
        running.set(false)
        executor?.shutdownNow()
        executor = null
    }
}
