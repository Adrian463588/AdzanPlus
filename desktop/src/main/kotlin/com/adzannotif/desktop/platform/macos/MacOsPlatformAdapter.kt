package com.adzannotif.desktop.platform.macos

import com.adzannotif.desktop.data.DesktopPreferencesStore
import com.adzannotif.desktop.platform.DesktopAutostart
import com.adzannotif.desktop.platform.DesktopAudioPlayer
import com.adzannotif.desktop.platform.DesktopGeolocationResult
import com.adzannotif.desktop.platform.DesktopLocationProvider
import com.adzannotif.desktop.platform.DesktopNotifier
import com.adzannotif.desktop.platform.DesktopOs
import com.adzannotif.desktop.platform.DesktopSystemEventMonitor
import com.adzannotif.desktop.platform.JvmAudioPlayer
import com.adzannotif.desktop.platform.NotificationDispatchResult
import com.adzannotif.desktop.platform.NotificationPermissionStatus
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.awt.Window
import java.io.BufferedWriter
import java.io.File
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.time.ZoneId
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.swing.JFrame
import javax.swing.JWindow
import javax.swing.SwingUtilities
import kotlin.math.abs

/**
 * Coordinates the optional native Swift helper (`AdzanMacHelper`) when running on macOS.
 * Provides UNUserNotificationCenter, NSStatusItem live countdown menu, NSWorkspace wake hooks,
 * NSOpenPanel audio picking, and CoreLocation queries with clean Kotlin fallbacks.
 */
object MacOsHelperBridge {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val started = AtomicBoolean(false)
    private val processRef = AtomicReference<Process?>(null)
    private val writerRef = AtomicReference<BufferedWriter?>(null)
    private val notificationActionHandler = AtomicReference<((String) -> Unit)?>(null)
    private val menuActionHandler = AtomicReference<((String) -> Unit)?>(null)
    private val systemEventHandler = AtomicReference<((String) -> Unit)?>(null)
    private val pendingAuth = AtomicReference<CompletableFuture<NotificationPermissionStatus>?>(null)
    private val pendingLocation = AtomicReference<CompletableFuture<DesktopGeolocationResult>?>(null)
    private val pendingAudioPick = AtomicReference<CompletableFuture<String?>?>(null)

    fun setNotificationActionHandler(handler: ((String) -> Unit)?) {
        notificationActionHandler.set(handler)
    }

    fun setMenuActionHandler(handler: ((String) -> Unit)?) {
        menuActionHandler.set(handler)
    }

    fun setSystemEventHandler(handler: ((String) -> Unit)?) {
        systemEventHandler.set(handler)
    }

    fun isConnected(): Boolean = processRef.get()?.isAlive == true && writerRef.get() != null

    @Synchronized
    fun ensureStarted(): Boolean {
        if (DesktopOs.detect() != DesktopOs.MACOS) return false
        if (isConnected()) return true
        val binary = resolveHelperBinary() ?: return false
        return runCatching {
            val proc = ProcessBuilder(binary.toAbsolutePath().toString())
                .redirectErrorStream(false)
                .start()
            val writer = BufferedWriter(OutputStreamWriter(proc.outputStream, StandardCharsets.UTF_8))
            processRef.set(proc)
            writerRef.set(writer)
            started.set(true)
            Thread({
                proc.inputStream.bufferedReader(StandardCharsets.UTF_8).useLines { lines ->
                    lines.forEach { raw ->
                        val trimmed = raw.trim()
                        if (trimmed.isNotEmpty()) handleIncomingLine(trimmed)
                    }
                }
                processRef.compareAndSet(proc, null)
                writerRef.compareAndSet(writer, null)
            }, "adzan-macos-helper-reader").apply {
                isDaemon = true
                start()
            }
            true
        }.getOrDefault(false)
    }

    @Synchronized
    fun send(command: MacOsHelperCommand): Boolean {
        if (!ensureStarted()) return false
        val writer = writerRef.get() ?: return false
        return runCatching {
            writer.write(json.encodeToString<MacOsHelperCommand>(command))
            writer.newLine()
            writer.flush()
            true
        }.getOrDefault(false)
    }

    fun queryNotificationPermission(timeoutSeconds: Long = 3L): NotificationPermissionStatus {
        if (!ensureStarted()) return NotificationPermissionStatus.UNAVAILABLE
        val future = CompletableFuture<NotificationPermissionStatus>()
        pendingAuth.set(future)
        if (!send(MacOsHelperCommand.QueryNotificationAuth)) {
            pendingAuth.compareAndSet(future, null)
            return NotificationPermissionStatus.UNAVAILABLE
        }
        return runCatching { future.get(timeoutSeconds, TimeUnit.SECONDS) }
            .getOrDefault(NotificationPermissionStatus.NOT_DETERMINED)
    }

    fun requestNotificationPermission(timeoutSeconds: Long = 8L): NotificationPermissionStatus {
        if (!ensureStarted()) return NotificationPermissionStatus.UNAVAILABLE
        val future = CompletableFuture<NotificationPermissionStatus>()
        pendingAuth.set(future)
        if (!send(MacOsHelperCommand.RequestNotificationAuth)) {
            pendingAuth.compareAndSet(future, null)
            return NotificationPermissionStatus.UNAVAILABLE
        }
        return runCatching { future.get(timeoutSeconds, TimeUnit.SECONDS) }
            .getOrDefault(NotificationPermissionStatus.NOT_DETERMINED)
    }

    fun detectLocation(timeoutSeconds: Long = 12L): DesktopGeolocationResult {
        if (!ensureStarted()) {
            return DesktopGeolocationResult.Unavailable(
                "CoreLocation helper is active when bundled inside the macOS .app. Pick a point on the map or choose an offline city.",
            )
        }
        val future = CompletableFuture<DesktopGeolocationResult>()
        pendingLocation.set(future)
        if (!send(MacOsHelperCommand.DetectLocation(timeoutSeconds))) {
            pendingLocation.compareAndSet(future, null)
            return DesktopGeolocationResult.Unavailable("Could not reach macOS location helper.")
        }
        return runCatching { future.get(timeoutSeconds + 2L, TimeUnit.SECONDS) }
            .getOrDefault(DesktopGeolocationResult.TimedOut)
    }

    fun pickAudioFile(title: String = "Choose Custom Adhan Audio"): String? {
        if (!ensureStarted()) return null
        val future = CompletableFuture<String?>()
        pendingAudioPick.set(future)
        if (!send(MacOsHelperCommand.PickAudioFile(title))) {
            pendingAudioPick.compareAndSet(future, null)
            return null
        }
        return runCatching { future.get(120L, TimeUnit.SECONDS) }.getOrNull()
    }

    @Synchronized
    fun shutdown() {
        if (started.getAndSet(false)) {
            runCatching {
                writerRef.get()?.apply {
                    write(json.encodeToString<MacOsHelperCommand>(MacOsHelperCommand.Shutdown))
                    newLine()
                    flush()
                }
            }
        }
        runCatching { writerRef.getAndSet(null)?.close() }
        runCatching { processRef.getAndSet(null)?.destroy() }
    }

    private fun handleIncomingLine(line: String) {
        val event = runCatching { json.decodeFromString<MacOsHelperEvent>(line) }.getOrNull() ?: return
        when (event) {
            is MacOsHelperEvent.NotificationAction -> notificationActionHandler.get()?.invoke(event.action)
            is MacOsHelperEvent.MenuAction -> menuActionHandler.get()?.invoke(event.action)
            is MacOsHelperEvent.SystemEvent -> systemEventHandler.get()?.invoke(event.reason)
            is MacOsHelperEvent.NotificationAuth -> {
                val parsed = when (event.status.uppercase()) {
                    "GRANTED", "AUTHORIZED", "PROVISIONAL" -> NotificationPermissionStatus.GRANTED
                    "DENIED" -> NotificationPermissionStatus.DENIED
                    "NOT_DETERMINED" -> NotificationPermissionStatus.NOT_DETERMINED
                    else -> NotificationPermissionStatus.UNAVAILABLE
                }
                pendingAuth.getAndSet(null)?.complete(parsed)
            }
            is MacOsHelperEvent.LocationResult -> {
                pendingLocation.getAndSet(null)?.complete(MacOsLocationProvider.parseLocationLine(event.line))
            }
            is MacOsHelperEvent.AudioPicked -> {
                pendingAudioPick.getAndSet(null)?.complete(event.path?.takeIf { it.isNotBlank() })
            }
        }
    }

    private fun resolveHelperBinary(): Path? {
        val candidates = mutableListOf<Path>()
        System.getProperty("compose.application.resources.dir")?.takeIf { it.isNotBlank() }?.let { resDir ->
            val p = Paths.get(resDir)
            candidates.add(p.resolve("AdzanMacHelper"))
            candidates.add(p.resolve("macos").resolve("AdzanMacHelper"))
            p.parent?.resolve("Helpers")?.resolve("AdzanMacHelper")?.let(candidates::add)
        }
        ProcessHandle.current().info().command().orElse(null)?.let { cmd ->
            val exe = Paths.get(cmd)
            candidates.add(exe.parent.resolve("AdzanMacHelper"))
            exe.parent.parent?.let { contents ->
                candidates.add(contents.resolve("Helpers").resolve("AdzanMacHelper"))
                candidates.add(contents.resolve("Resources").resolve("AdzanMacHelper"))
            }
        }
        val cacheDir = DesktopPreferencesStore.defaultCacheDir()
        candidates.add(cacheDir.resolve("bin").resolve("AdzanMacHelper"))
        candidates.add(Paths.get("desktop", "build", "macos-helper", "AdzanMacHelper"))
        val existing = candidates.firstOrNull { Files.isExecutable(it) }
        if (existing != null) return existing

        // Dev-mode self-compile when running from source on a macOS workstation with swiftc
        val swiftc = listOf("/usr/bin/swiftc", "/Library/Developer/CommandLineTools/usr/bin/swiftc")
            .firstOrNull { Files.isExecutable(Paths.get(it)) } ?: return null
        val swiftSource = listOf(
            Paths.get("desktop", "src", "main", "macos", "AdzanMacHelper.swift"),
            Paths.get("src", "main", "macos", "AdzanMacHelper.swift"),
        ).firstOrNull { Files.isRegularFile(it) }
            ?: MacOsResourceCache.materializeResource("macos/AdzanMacHelper.swift", cacheDir)
            ?: return null
        val outBin = cacheDir.resolve("bin").resolve("AdzanMacHelper")
        Files.createDirectories(outBin.parent)
        val compileExit = runCatching {
            ProcessBuilder(
                swiftc,
                "-O",
                "-framework",
                "AppKit",
                "-framework",
                "UserNotifications",
                "-framework",
                "CoreLocation",
                "-framework",
                "ServiceManagement",
                swiftSource.toAbsolutePath().toString(),
                "-o",
                outBin.toAbsolutePath().toString(),
            ).redirectErrorStream(true).start().waitFor()
        }.getOrDefault(-1)
        return outBin.takeIf { compileExit == 0 && Files.isExecutable(it) }
    }
}

class MacOsNotifier(
    private val trayFallback: ((String, String) -> Boolean)? = null,
    private val actionHandler: ((String) -> Unit)? = null,
    private val helperSend: (MacOsHelperCommand) -> Boolean = MacOsHelperBridge::send,
    private val helperPermissionQuery: () -> NotificationPermissionStatus = MacOsHelperBridge::queryNotificationPermission,
    private val helperPermissionRequest: () -> NotificationPermissionStatus = MacOsHelperBridge::requestNotificationPermission,
    private val commandRunner: (List<String>) -> Result<Pair<Int, String>> = ::defaultRunMacCommand,
) : DesktopNotifier {
    init {
        actionHandler?.let { MacOsHelperBridge.setNotificationActionHandler(it) }
    }

    override fun ensureRegistered(): Result<Unit> {
        helperPermissionRequest()
        return Result.success(Unit)
    }

    override fun sendNotification(
        id: String,
        title: String,
        body: String,
        isAlarm: Boolean,
    ): NotificationDispatchResult {
        if (helperSend(MacOsHelperCommand.Notify(id = id, title = title, body = body, isAlarm = isAlarm, snoozeMinutes = 5))) {
            return NotificationDispatchResult.Delivered("macOS UNUserNotificationCenter")
        }
        val script = MacOsAppleScript.buildNotificationScript(title, body, isAlarm)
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

    override fun backendName(): String =
        if (MacOsHelperBridge.isConnected()) "macOS UNUserNotificationCenter" else "macOS Notification Center"

    override fun setActionHandler(handler: (String) -> Unit) {
        MacOsHelperBridge.setNotificationActionHandler(handler)
    }

    override fun permissionStatus(): NotificationPermissionStatus = helperPermissionQuery()

    override fun requestPermission(): NotificationPermissionStatus = helperPermissionRequest()

    override fun openSystemNotificationSettings(): Boolean {
        if (helperSend(MacOsHelperCommand.OpenNotificationSettings)) return true
        return commandRunner(
            listOf("open", "x-apple.systempreferences:com.apple.Notifications-Settings.extension"),
        ).map { it.first == 0 }.getOrDefault(false)
    }
}

class MacOsAudioPlayer(
    private val fallback: JvmAudioPlayer,
    private val cacheDir: Path = DesktopPreferencesStore.defaultCacheDir(),
    private val processStarter: (List<String>) -> Result<Process> = { cmd ->
        runCatching { ProcessBuilder(cmd).start() }
    },
) : DesktopAudioPlayer by fallback {
    private val activeProc = AtomicReference<Process?>(null)

    override fun playBundledResource(resourcePath: String, volumePercent: Int, onCompleted: () -> Unit): Result<Unit> {
        val extracted = MacOsResourceCache.materializeResource(resourcePath, cacheDir)
        if (extracted != null) {
            val viaAfplay = startAfplay(extracted.toFile(), volumePercent, onCompleted)
            if (viaAfplay.isSuccess) return viaAfplay
        }
        return fallback.playBundledResource(resourcePath, volumePercent, onCompleted)
    }

    override fun playCustomFile(filePath: String, volumePercent: Int, onCompleted: () -> Unit): Result<Unit> {
        val file = File(filePath)
        if (!file.exists()) return Result.failure(IllegalArgumentException("Audio file unavailable"))
        return startAfplay(file, volumePercent, onCompleted).recoverCatching {
            fallback.playCustomFile(filePath, volumePercent, onCompleted).getOrThrow()
        }
    }

    private fun startAfplay(file: File, volumePercent: Int, onCompleted: () -> Unit): Result<Unit> {
        stop()
        val vol = (volumePercent.coerceIn(0, 100) / 100.0).toString()
        val started = processStarter(listOf("afplay", "-v", vol, file.absolutePath))
        return started.map { proc ->
            activeProc.set(proc)
            Thread({
                runCatching { proc.waitFor() }
                activeProc.compareAndSet(proc, null)
                onCompleted()
            }, "macos-afplay-waiter").apply {
                isDaemon = true
                start()
            }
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

    override fun setEnabled(enabled: Boolean): Result<Unit> = setEnabled(enabled, startMinimized = false)

    override fun setEnabled(enabled: Boolean, startMinimized: Boolean): Result<Unit> = runCatching {
        if (enabled) {
            val exe = ProcessHandle.current().info().command()
                .orElse("/Applications/AdzanNotif.app/Contents/MacOS/AdzanNotif")
            Files.createDirectories(plistPath.parent)
            Files.writeString(plistPath, MacOsLaunchAgent.buildPlist(label, exe, minimized = startMinimized))
        } else {
            Files.deleteIfExists(plistPath)
        }
    }
}

class MacOsSystemEventMonitor : DesktopSystemEventMonitor {
    private val running = AtomicBoolean(false)
    private var executor: ScheduledExecutorService? = null

    override fun start(onSystemEvent: (String) -> Unit) {
        if (!running.compareAndSet(false, true)) return
        MacOsHelperBridge.setSystemEventHandler { reason ->
            if (running.get()) onSystemEvent(reason)
        }
        MacOsHelperBridge.ensureStarted()

        val exec = Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "macos-clock-tz-monitor").apply { isDaemon = true }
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
                onSystemEvent("System timezone changed ($currentZone)")
            } else if (abs(wallDelta - monoDelta) > 45_000L) {
                onSystemEvent("Mac sleep/wake or clock adjustment detected")
            }
        }, 60, 60, TimeUnit.SECONDS)
    }

    override fun stop() {
        running.set(false)
        MacOsHelperBridge.setSystemEventHandler(null)
        executor?.shutdownNow()
        executor = null
    }
}

class MacOsLocationProvider : DesktopLocationProvider {
    override fun detectCurrentLocation(timeoutSeconds: Long): DesktopGeolocationResult =
        MacOsHelperBridge.detectLocation(timeoutSeconds)

    override fun openOsLocationSettings(): Boolean {
        if (MacOsHelperBridge.send(MacOsHelperCommand.OpenLocationSettings)) return true
        return defaultRunMacCommand(
            listOf("open", "x-apple.systempreferences:com.apple.preference.security?Privacy_LocationServices"),
        ).map { it.first == 0 }.getOrDefault(false)
    }

    companion object {
        fun parseLocationLine(line: String): DesktopGeolocationResult {
            val parts = line.trim().split('|')
            return when (parts.firstOrNull()) {
                "ADZAN_MACOS_LOC:OK" -> {
                    val lat = parts.getOrNull(1)?.toDoubleOrNull()
                    val lon = parts.getOrNull(2)?.toDoubleOrNull()
                    val acc = parts.getOrNull(3)?.toDoubleOrNull()
                    val source = parts.getOrNull(4)?.takeIf { it.isNotBlank() } ?: "CoreLocation"
                    if (lat != null && lon != null) {
                        DesktopGeolocationResult.Success(lat, lon, acc, source)
                    } else {
                        DesktopGeolocationResult.Unavailable("Malformed CoreLocation output")
                    }
                }
                "ADZAN_MACOS_LOC:DENIED" -> DesktopGeolocationResult.PermissionDenied(
                    parts.getOrNull(1)?.takeIf { it.isNotBlank() }
                        ?: "Enable Location Services for AdzanNotif in System Settings -> Privacy & Security -> Location Services.",
                )
                "ADZAN_MACOS_LOC:TIMEOUT" -> DesktopGeolocationResult.TimedOut
                else -> DesktopGeolocationResult.Unavailable(
                    parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "macOS CoreLocation unavailable.",
                )
            }
        }
    }
}

/**
 * Configures macOS window chrome cleanly:
 * - Main window: keeps native traffic-light controls integrated seamlessly over a clean titlebar.
 * - Floating widgets: hides from Cmd+Tab/Mission Control switching where possible, spans all Spaces
 *   (`NSWindowCollectionBehaviorCanJoinAllSpaces | Stationary | IgnoresCycle`), and toggles float/desktop pin level.
 */
object MacOsWindowIntegrator {
    private interface ObjCRuntime : Library {
        fun objc_getClass(name: String): Pointer?
        fun sel_registerName(name: String): Pointer?
        fun objc_msgSend(receiver: Pointer?, selector: Pointer?): Pointer?
        fun objc_msgSend(receiver: Pointer?, selector: Pointer?, arg: Long): Pointer?
    }

    private val objc: ObjCRuntime? by lazy {
        if (DesktopOs.detect() != DesktopOs.MACOS) null
        else runCatching { Native.load("objc", ObjCRuntime::class.java) }.getOrNull()
    }

    fun configureMainWindow(window: Window) {
        if (DesktopOs.detect() != DesktopOs.MACOS) return
        SwingUtilities.invokeLater {
            val rootPane = when (window) {
                is JFrame -> window.rootPane
                is JWindow -> window.rootPane
                else -> null
            } ?: return@invokeLater
            rootPane.putClientProperty("apple.awt.fullWindowContent", true)
            rootPane.putClientProperty("apple.awt.transparentTitleBar", true)
            rootPane.putClientProperty("apple.awt.windowTitleVisible", false)
        }
    }

    fun configureWidgetWindow(window: Window, alwaysOnTop: Boolean) {
        if (DesktopOs.detect() != DesktopOs.MACOS) return
        SwingUtilities.invokeLater {
            runCatching {
                if (window is JWindow) {
                    window.rootPane.putClientProperty("apple.awt.draggableWindowBackground", false)
                    window.rootPane.putClientProperty("apple.awt.windowCornerRadius", 16f)
                }
                applySpacesAndCollectionBehavior(window, alwaysOnTop)
            }
        }
    }

    private fun applySpacesAndCollectionBehavior(window: Window, alwaysOnTop: Boolean) {
        val lib = objc ?: return
        val nsAppClass = lib.objc_getClass("NSApplication") ?: return
        val sharedApp = lib.objc_msgSend(nsAppClass, lib.sel_registerName("sharedApplication")) ?: return
        val windows = lib.objc_msgSend(sharedApp, lib.sel_registerName("windows")) ?: return
        val count = lib.objc_msgSend(windows, lib.sel_registerName("count"))?.let { Pointer.nativeValue(it) } ?: return
        val objectAtIndex = lib.sel_registerName("objectAtIndex:") ?: return
        val setBehavior = lib.sel_registerName("setCollectionBehavior:") ?: return
        val setLevel = lib.sel_registerName("setLevel:") ?: return
        val isVisibleSel = lib.sel_registerName("isVisible") ?: return
        val titleSel = lib.sel_registerName("title") ?: return
        val targetBehavior = (1L shl 0) or (1L shl 4) or (1L shl 6) // CanJoinAllSpaces | Stationary | IgnoresCycle
        val targetLevel = if (alwaysOnTop) 3L else 0L // NSFloatingWindowLevel : NSNormalWindowLevel

        for (i in 0 until count.toInt().coerceAtMost(32)) {
            val nsWin = lib.objc_msgSend(windows, objectAtIndex, i.toLong()) ?: continue
            val visible = Pointer.nativeValue(lib.objc_msgSend(nsWin, isVisibleSel)) != 0L
            if (!visible) continue
            val titlePtr = lib.objc_msgSend(nsWin, titleSel)
            val utf8Ptr = if (titlePtr != null) lib.objc_msgSend(titlePtr, lib.sel_registerName("UTF8String")) else null
            val nsTitle = utf8Ptr?.getString(0, "UTF-8").orEmpty()
            if (nsTitle.contains("Widget", ignoreCase = true) || window is JWindow && nsTitle.isEmpty()) {
                lib.objc_msgSend(nsWin, setBehavior, targetBehavior)
                lib.objc_msgSend(nsWin, setLevel, targetLevel)
            }
        }
    }
}

private fun defaultRunMacCommand(cmd: List<String>): Result<Pair<Int, String>> = runCatching {
    val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
    val output = proc.inputStream.bufferedReader().readText().trim()
    proc.waitFor() to output
}
