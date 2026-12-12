package com.adzannotif.desktop

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.adzannotif.desktop.application.DesktopAppController
import com.adzannotif.desktop.application.DesktopTab
import com.adzannotif.desktop.application.ObservatorySubTab
import com.adzannotif.desktop.application.SettingsSectionTab
import com.adzannotif.desktop.data.DesktopPreferencesStore
import com.adzannotif.desktop.platform.DesktopOs
import com.adzannotif.desktop.platform.DesktopPlatformFactory
import com.adzannotif.desktop.platform.DesktopTrayHost
import com.adzannotif.desktop.ui.DesktopMainShell
import com.adzannotif.desktop.ui.FloatingDesktopWidgetsHost
import com.adzannotif.shared.domain.SharedThemeMode
import org.jetbrains.skia.Image
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardOpenOption
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    if (args.any { it == "--verify-live" || it == "--verify-notifications" }) {
        val stateDir = DesktopVerificationRunner.parseArgValue(args, "--state-dir=")?.let { Paths.get(it) }
        exitProcess(DesktopVerificationRunner.runLiveNotificationVerification(stateDir))
    }
    if (args.any { it == "--verify-location-online" }) {
        exitProcess(DesktopVerificationRunner.runOnlineLocationVerification())
    }
    DesktopVerificationRunner.parseArgValue(args, "--render-screenshots=")?.let { raw ->
        val outDir = if (raw.isBlank()) DesktopVerificationRunner.defaultShotPath() else Paths.get(raw)
        exitProcess(DesktopVerificationRunner.renderAllScreenshots(outDir))
    }

    val startMinimized = args.any { it == "--minimized" }
    val dataDir = DesktopPreferencesStore.defaultDataDir()
    installStartupCrashLogger(dataDir)
    if (DesktopOs.detect() == DesktopOs.WINDOWS && System.getProperty("skiko.renderApi") == null) {
        // Avoids Direct3D device creation stalls on hybrid-GPU Windows laptops and keeps transparent widget alpha intact.
        System.setProperty("skiko.renderApi", "SOFTWARE")
    }
    val guard = acquireSingleInstanceOrFocusExisting(dataDir)
        ?: exitProcess(0)

    val trayHost = DesktopTrayHost()
    var controllerRef: DesktopAppController? = null
    val platform = DesktopPlatformFactory.create(
        trayFallback = { title, body -> trayHost.showBalloon(title, body) },
        onNotificationAction = { actionKey ->
            val ctrl = controllerRef ?: return@create
            when (actionKey) {
                "stop" -> ctrl.stopActiveAdhan()
                "snooze" -> ctrl.snoozeActiveAdhan(10)
                "open" -> ctrl.setMainWindowVisible(true)
            }
        },
    )
    val store = DesktopPreferencesStore()

    application {
        val controller = remember {
            DesktopAppController(
                store = store,
                platform = platform,
                onQuitRequested = {
                    trayHost.uninstall()
                    guard.close()
                    exitApplication()
                },
                onStateSyncedToTray = { updated -> trayHost.updateState(updated) },
            ).also { controllerRef = it }
        }

        DisposableEffect(Unit) {
            guard.onWakeSignal = { controller.setMainWindowVisible(true) }
            controller.start()
            if (startMinimized) {
                controller.setMainWindowVisible(false)
            }
            trayHost.install(controller) { controller.setMainWindowVisible(true) }
            trayHost.updateState(controller.uiState.value)
            onDispose {
                trayHost.uninstall()
                controller.shutdown()
                guard.close()
            }
        }

        val state by controller.uiState.collectAsState()
        val windowState = rememberWindowState(size = DpSize(1240.dp, 800.dp))
        val appIcon = remember { loadWindowIconPainter() }

        LaunchedEffect(state.isMainWindowVisible) {
            if (state.isMainWindowVisible && windowState.isMinimized) {
                windowState.isMinimized = false
            }
        }

        Window(
            visible = state.isMainWindowVisible,
            onCloseRequest = {
                if (state.preferences.minimizeToTrayOnClose && trayHost.isActive) {
                    controller.setMainWindowVisible(false)
                } else {
                    controller.quitApplication()
                }
            },
            state = windowState,
            title = "AdzanNotif Desktop",
            icon = appIcon,
            onPreviewKeyEvent = { ev ->
                if (ev.type != KeyEventType.KeyDown) return@Window false
                when {
                    ev.key == Key.Escape -> {
                        when {
                            state.isLocationDialogOpen -> controller.openLocationDialog(false)
                            state.schedulerSnapshot.activeAlert?.isPlayingAudio == true || state.previewingVoice != null ->
                                controller.stopActiveAdhan()
                            else -> return@Window false
                        }
                        true
                    }
                    ev.isCtrlPressed && ev.key == Key.One -> { controller.selectTab(DesktopTab.TODAY); true }
                    ev.isCtrlPressed && ev.key == Key.Two -> { controller.selectTab(DesktopTab.SCHEDULE); true }
                    ev.isCtrlPressed && ev.key == Key.Three -> { controller.selectTab(DesktopTab.QIBLA); true }
                    ev.isCtrlPressed && ev.key == Key.Four -> { controller.selectTab(DesktopTab.OBSERVATORY); true }
                    ev.isCtrlPressed && ev.key == Key.Five -> { controller.selectTab(DesktopTab.HIJRI_CALENDAR); true }
                    ev.isCtrlPressed && ev.key == Key.Six -> { controller.selectTab(DesktopTab.SETTINGS); true }
                    ev.isCtrlPressed && ev.key == Key.Comma -> { controller.selectTab(DesktopTab.SETTINGS); true }
                    ev.isCtrlPressed && ev.key == Key.W && trayHost.isActive -> { controller.setMainWindowVisible(false); true }
                    ev.isCtrlPressed && ev.key == Key.Q -> { controller.quitApplication(); true }
                    else -> false
                }
            },
        ) {
            MenuBar {
                Menu("File") {
                    Item("Choose Location / Map...", onClick = { controller.openLocationDialog(true) })
                    Item("Settings", onClick = { controller.selectTab(DesktopTab.SETTINGS) })
                    Separator()
                    if (trayHost.isActive) {
                        Item("Hide to Tray", onClick = { controller.setMainWindowVisible(false) })
                    }
                    Item("Quit AdzanNotif", onClick = { controller.quitApplication() })
                }
                Menu("Navigate") {
                    Item("Today", onClick = { controller.selectTab(DesktopTab.TODAY) })
                    Item("Monthly Schedule", onClick = { controller.selectTab(DesktopTab.SCHEDULE) })
                    Item("Qibla Compass", onClick = { controller.selectTab(DesktopTab.QIBLA) })
                    Item("Sky Observatory", onClick = { controller.selectObservatorySubTab(ObservatorySubTab.OVERVIEW) })
                    Item("Star Map", onClick = { controller.selectObservatorySubTab(ObservatorySubTab.STAR_MAP) })
                    Item("Hijri Calendar", onClick = { controller.selectTab(DesktopTab.HIJRI_CALENDAR) })
                    Item("Settings", onClick = { controller.selectTab(DesktopTab.SETTINGS) })
                }
                Menu("Widgets") {
                    CheckboxItem(
                        text = "Prayer Schedule Widget",
                        checked = state.preferences.prayerWidget.visible,
                        onCheckedChange = { controller.togglePrayerWidget(it) },
                    )
                    CheckboxItem(
                        text = "Compact Prayer Widget Mode",
                        checked = state.preferences.prayerWidget.compactMode,
                        onCheckedChange = { controller.togglePrayerWidgetCompact() },
                    )
                    CheckboxItem(
                        text = "Moon Phase Widget",
                        checked = state.preferences.moonWidget.visible,
                        onCheckedChange = { controller.toggleMoonWidget(it) },
                    )
                    CheckboxItem(
                        text = "Solar Tracker Widget",
                        checked = state.preferences.sunWidget.visible,
                        onCheckedChange = { controller.toggleSunWidget(it) },
                    )
                }
                Menu("Alerts") {
                    CheckboxItem(
                        text = "Pause All Alerts",
                        checked = state.preferences.alarmSettings.alertsPaused,
                        onCheckedChange = { controller.togglePauseAlerts() },
                    )
                    Item("Stop Active Adhan", onClick = { controller.stopActiveAdhan() })
                    Item("Send Test Notification", onClick = { controller.sendTestNotification() })
                    Separator()
                    Item("Light Theme", onClick = { controller.setThemeMode(SharedThemeMode.LIGHT) })
                    Item("Dark Theme", onClick = { controller.setThemeMode(SharedThemeMode.DARK) })
                    Item("Follow System Theme", onClick = { controller.setThemeMode(SharedThemeMode.SYSTEM) })
                    Item("Alerts & System Settings...", onClick = {
                        controller.selectTab(DesktopTab.SETTINGS)
                        controller.selectSettingsTab(SettingsSectionTab.WIDGETS_SYSTEM)
                    })
                }
            }
            LaunchedEffect(window) {
                val icons = loadMultiResWindowIcons()
                if (icons.isNotEmpty()) {
                    window.iconImages = icons
                }
            }
            LaunchedEffect(state.isMainWindowVisible, state.windowFocusRequestNonce) {
                if (state.isMainWindowVisible) {
                    windowState.isMinimized = false
                    java.awt.EventQueue.invokeLater {
                        window.isVisible = true
                        if ((window.extendedState and java.awt.Frame.ICONIFIED) != 0) {
                            window.extendedState = window.extendedState and java.awt.Frame.ICONIFIED.inv()
                        }
                        window.isAlwaysOnTop = true
                        window.toFront()
                        window.requestFocus()
                        window.isAlwaysOnTop = false
                    }
                }
            }
            DesktopMainShell(
                state = state,
                os = platform.os,
                controller = controller,
            )
        }

        FloatingDesktopWidgetsHost(
            state = state,
            controller = controller,
            onOpenMainWindow = { controller.setMainWindowVisible(true) },
        )
    }
}

private fun loadWindowIconPainter(): BitmapPainter? {
    val bytes = Thread.currentThread().contextClassLoader
        .getResourceAsStream("icons/app_icon.png")
        ?.use { it.readBytes() }
        ?: return null
    return runCatching {
        BitmapPainter(Image.makeFromEncoded(bytes).toComposeImageBitmap())
    }.getOrNull()
}

private fun loadMultiResWindowIcons(): List<java.awt.Image> {
    val cl = Thread.currentThread().contextClassLoader
    return listOf(16, 32, 48, 64, 128, 256).mapNotNull { size ->
        cl.getResourceAsStream("icons/app_icon_$size.png")?.use { stream ->
            runCatching { javax.imageio.ImageIO.read(stream) }.getOrNull()
        }
    }
}

private class SingleInstanceGuard(
    private val channel: FileChannel,
    private val lock: FileLock,
    private val ipcServer: ServerSocket,
    private val portFile: Path,
) {
    @Volatile
    var onWakeSignal: () -> Unit = {}

    init {
        Thread({
            while (!ipcServer.isClosed) {
                runCatching {
                    ipcServer.accept().use { client ->
                        val line = BufferedReader(InputStreamReader(client.getInputStream())).readLine()
                        if (line == "SHOW") {
                            onWakeSignal()
                            client.getOutputStream().write("OK\n".toByteArray())
                            client.getOutputStream().flush()
                        }
                    }
                }
            }
        }, "adzan-ipc-wake").apply {
            isDaemon = true
            start()
        }
    }

    fun close() {
        runCatching { ipcServer.close() }
        runCatching { Files.deleteIfExists(portFile) }
        runCatching { lock.release() }
        runCatching { channel.close() }
    }
}

private fun acquireSingleInstanceOrFocusExisting(dataDir: Path): SingleInstanceGuard? {
    Files.createDirectories(dataDir)
    val lockPath = dataDir.resolve("adzanotif.lock")
    val portPath = dataDir.resolve("ipc.port")
    val channel = FileChannel.open(lockPath, StandardOpenOption.CREATE, StandardOpenOption.WRITE)
    val lock = runCatching { channel.tryLock() }.getOrNull()
    if (lock == null) {
        // Another instance owns the lock; notify it and wait for ACK before exiting cleanly.
        val acked = runCatching {
            val port = Files.readString(portPath).trim().toInt()
            Socket().use { sock ->
                sock.connect(InetSocketAddress(InetAddress.getLoopbackAddress(), port), 1_200)
                sock.soTimeout = 1_200
                sock.getOutputStream().write("SHOW\n".toByteArray())
                sock.getOutputStream().flush()
                BufferedReader(InputStreamReader(sock.getInputStream())).readLine() == "OK"
            }
        }.getOrDefault(false)
        if (!acked) {
            runCatching { Files.writeString(dataDir.resolve("startup_notice.log"), "Another AdzanNotif process holds $lockPath without responding to IPC wake.\n") }
        }
        runCatching { channel.close() }
        return null
    }
    val server = ServerSocket(0, 4, InetAddress.getLoopbackAddress())
    Files.writeString(portPath, server.localPort.toString())
    return SingleInstanceGuard(channel, lock, server, portPath)
}

private fun installStartupCrashLogger(dataDir: Path) {
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
        runCatching {
            Files.createDirectories(dataDir)
            val sw = java.io.StringWriter()
            throwable.printStackTrace(java.io.PrintWriter(sw))
            Files.writeString(
                dataDir.resolve("startup_error.log"),
                "Thread=${thread.name}\n$sw",
            )
            javax.swing.SwingUtilities.invokeLater {
                javax.swing.JOptionPane.showMessageDialog(
                    null,
                    "AdzanNotif Desktop encountered an unexpected error:\n${throwable.message}\n\nDetails saved to ${dataDir.resolve("startup_error.log")}",
                    "AdzanNotif Desktop Error",
                    javax.swing.JOptionPane.ERROR_MESSAGE,
                )
            }
        }
    }
}
