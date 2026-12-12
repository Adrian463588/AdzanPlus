package com.adzannotif.desktop.platform

import com.adzannotif.core.prayer.Prayer
import com.adzannotif.desktop.application.DesktopAppController
import com.adzannotif.desktop.application.DesktopTab
import com.adzannotif.desktop.application.DesktopUiState
import com.adzannotif.desktop.application.ObservatorySubTab
import com.adzannotif.desktop.platform.linux.LinuxAppIndicatorBridge
import com.adzannotif.desktop.platform.linux.TrayMenuSnapshot
import com.adzannotif.desktop.platform.macos.MacOsHelperBridge
import com.adzannotif.desktop.platform.macos.MacOsHelperCommand
import com.adzannotif.desktop.platform.macos.MacOsHelperMenuSnapshot
import com.adzannotif.desktop.ui.DesktopStrings
import com.adzannotif.desktop.ui.UiFormatters
import com.adzannotif.shared.domain.AppLanguage
import java.awt.Color
import java.awt.EventQueue
import java.awt.Graphics2D
import java.awt.Image
import java.awt.Menu
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.image.BufferedImage
import javax.imageio.ImageIO

/**
 * Native OS System Tray host (Ubuntu Ayatana AppIndicator / Windows Notification Area /
 * macOS Menu Bar) doubling as a fallback notifier when native OS notification bridges fail.
 */
class DesktopTrayHost {
    private var trayIcon: TrayIcon? = null
    private var linuxBridge: LinuxAppIndicatorBridge? = null
    private var macOsHelperActive = false
    private var controller: DesktopAppController? = null

    private var summaryItem = MenuItem("AdzanNotif")
    private var scheduleMenu = Menu("Today's Schedule")
    private var openItem = MenuItem("Open AdzanNotif")
    private var openObservatoryItem = MenuItem("Open Astronomy Observatory")
    private var stopAdhanItem = MenuItem("Stop Active Adhan")
    private var muteItem = MenuItem("Mute Adhan Audio")
    private var prayerWidgetItem = MenuItem("Toggle Prayer Widget")
    private var compactWidgetItem = MenuItem("Toggle Compact Prayer Mode")
    private var moonWidgetItem = MenuItem("Toggle Moon Widget")
    private var sunWidgetItem = MenuItem("Toggle Sun Widget")
    private var resetWidgetsItem = MenuItem("Reset Widget Positions")
    private var pauseItem = MenuItem("Pause Alerts")
    private var testAlertItem = MenuItem("Test Notification & Audio")
    private var settingsItem = MenuItem("Settings...")
    private var quitItem = MenuItem("Quit AdzanNotif")

    val isActive: Boolean
        get() = macOsHelperActive || (linuxBridge?.isActive == true) || (trayIcon != null)

    fun install(appController: DesktopAppController, onOpenWindow: () -> Unit) {
        this.controller = appController

        if (DesktopOs.detect() == DesktopOs.MACOS) {
            MacOsHelperBridge.setMenuActionHandler { action ->
                when (action) {
                    "open_dashboard" -> {
                        appController.selectTab(DesktopTab.TODAY)
                        onOpenWindow()
                    }
                    "open_observatory" -> {
                        appController.selectTab(DesktopTab.OBSERVATORY)
                        appController.selectObservatorySubTab(ObservatorySubTab.OVERVIEW)
                        onOpenWindow()
                    }
                    "open_schedule" -> {
                        appController.selectTab(DesktopTab.SCHEDULE)
                        onOpenWindow()
                    }
                    "toggle_prayer_widget" -> appController.togglePrayerWidget()
                    "toggle_prayer_compact" -> appController.togglePrayerWidgetCompact()
                    "toggle_moon_widget" -> appController.toggleMoonWidget()
                    "toggle_sun_widget" -> appController.toggleSunWidget()
                    "reset_widget_positions" -> appController.resetWidgetPositions()
                    "toggle_mute" -> appController.toggleAudioMuted()
                    "stop_audio" -> appController.stopActiveAdhan()
                    "toggle_pause_alerts" -> appController.togglePauseAlerts()
                    "test_notification" -> appController.sendTestNotification()
                    "open_settings" -> {
                        appController.selectTab(DesktopTab.SETTINGS)
                        onOpenWindow()
                    }
                    "quit" -> appController.quitApplication()
                }
            }
            if (MacOsHelperBridge.ensureStarted()) {
                macOsHelperActive = true
                return
            }
        }

        if (DesktopOs.detect() == DesktopOs.LINUX) {
            val bridge = LinuxAppIndicatorBridge()
            if (bridge.start(appController, onOpenWindow)) {
                linuxBridge = bridge
                return
            }
        }

        if (!SystemTray.isSupported()) return

        EventQueue.invokeLater {
            if (trayIcon != null) return@invokeLater
            val tray = SystemTray.getSystemTray()
            val image = loadTrayImage()

            summaryItem.isEnabled = false
            openItem.addActionListener { onOpenWindow() }
            openObservatoryItem.addActionListener {
                appController.selectObservatorySubTab(ObservatorySubTab.OVERVIEW)
                onOpenWindow()
            }
            stopAdhanItem.addActionListener { appController.stopActiveAdhan() }
            muteItem.addActionListener { appController.toggleAudioMuted() }
            prayerWidgetItem.addActionListener { appController.togglePrayerWidget() }
            compactWidgetItem.addActionListener { appController.togglePrayerWidgetCompact() }
            moonWidgetItem.addActionListener { appController.toggleMoonWidget() }
            sunWidgetItem.addActionListener { appController.toggleSunWidget() }
            resetWidgetsItem.addActionListener { appController.resetWidgetPositions() }
            pauseItem.addActionListener { appController.togglePauseAlerts() }
            testAlertItem.addActionListener { appController.sendTestNotification() }
            settingsItem.addActionListener {
                appController.selectTab(DesktopTab.SETTINGS)
                onOpenWindow()
            }
            quitItem.addActionListener { appController.quitApplication() }

            val widgetsMenu = Menu("Desktop Widgets").apply {
                add(prayerWidgetItem)
                add(compactWidgetItem)
                add(moonWidgetItem)
                add(sunWidgetItem)
                addSeparator()
                add(resetWidgetsItem)
            }

            val menu = PopupMenu().apply {
                add(summaryItem)
                add(scheduleMenu)
                addSeparator()
                add(openItem)
                add(openObservatoryItem)
                add(widgetsMenu)
                addSeparator()
                add(muteItem)
                add(stopAdhanItem)
                add(pauseItem)
                add(testAlertItem)
                addSeparator()
                add(settingsItem)
                add(quitItem)
            }

            val icon = TrayIcon(image, "AdzanNotif Desktop", menu).apply {
                isImageAutoSize = true
                addActionListener { onOpenWindow() }
            }
            runCatching {
                tray.add(icon)
                trayIcon = icon
            }
        }
    }

    fun updateState(state: DesktopUiState) {
        val loc = state.preferences.userSettings.selectedLocation
        val lang = state.preferences.userSettings.language
        val tz = loc?.timeZoneId ?: "UTC"
        val nextName = state.nextPrayer?.let { DesktopStrings.prayerName(it, lang) } ?: "AdzanNotif"
        val nextTime = UiFormatters.formatInstantHm(state.nextPrayerInstant, tz)
        val paused = state.preferences.alarmSettings.alertsPaused
        val playing = state.schedulerSnapshot.activeAlert?.isPlayingAudio == true
        val muted = state.preferences.audioMuted

        val nowMs = System.currentTimeMillis()
        val remainingMin = state.nextPrayerInstant?.let {
            ((it.toEpochMilliseconds() - nowMs) / 60_000L).coerceAtLeast(0L)
        }
        val countdownHint = remainingMin?.let { mins ->
            val h = mins / 60L
            val m = mins % 60L
            " (-%02d:%02d)".format(h, m)
        } ?: ""

        val summaryText = if (loc == null) {
            if (lang == AppLanguage.INDONESIAN) "Pilih kota untuk memulai jadwal" else "Select a city to start schedule"
        } else {
            "$nextName $nextTime$countdownHint • ${loc.name}"
        }

        val scheduleRows = state.todaySchedule?.let { sched ->
            listOf(Prayer.FAJR, Prayer.SUNRISE, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA).map { p ->
                "${DesktopStrings.prayerName(p, lang)} — ${UiFormatters.formatInstantHm(sched.getInstantForPrayer(p), tz)}"
            }
        } ?: emptyList()

        val macCountdown = remainingMin?.let { mins ->
            val h = mins / 60L
            val m = mins % 60L
            " • -%02d:%02d".format(h, m)
        } ?: ""

        if (macOsHelperActive && MacOsHelperBridge.isConnected()) {
            MacOsHelperBridge.send(
                MacOsHelperCommand.UpdateMenu(
                    MacOsHelperMenuSnapshot(
                        statusBarTitle = if (loc == null) "AdzanNotif" else "$nextName $nextTime$macCountdown",
                        summaryText = summaryText,
                        scheduleLines = scheduleRows,
                        prayerWidgetVisible = state.preferences.prayerWidget.visible,
                        compactMode = state.preferences.prayerWidget.compactMode,
                        moonWidgetVisible = state.preferences.moonWidget.visible,
                        sunWidgetVisible = state.preferences.sunWidget.visible,
                        audioMuted = muted,
                        isPlayingAudio = playing,
                        alertsPaused = paused,
                    ),
                ),
            )
        }

        linuxBridge?.let { bridge ->
            if (bridge.isActive) {
                bridge.update(
                    TrayMenuSnapshot(
                        topBarLabel = if (loc == null) "AdzanNotif" else "$nextName $nextTime$countdownHint",
                        summaryText = summaryText,
                        scheduleLines = scheduleRows,
                        prayerWidgetVisible = state.preferences.prayerWidget.visible,
                        compactMode = state.preferences.prayerWidget.compactMode,
                        moonWidgetVisible = state.preferences.moonWidget.visible,
                        sunWidgetVisible = state.preferences.sunWidget.visible,
                        audioMuted = muted,
                        isPlayingAudio = playing,
                        alertsPaused = paused,
                    ),
                )
            }
        }

        val icon = trayIcon ?: return
        EventQueue.invokeLater {
            summaryItem.label = summaryText
            icon.toolTip = "AdzanNotif: $summaryText"
            stopAdhanItem.isEnabled = playing
            muteItem.label = if (muted) "Unmute Adhan Audio" else "Mute Adhan Audio"
            prayerWidgetItem.label = if (state.preferences.prayerWidget.visible) "✓ Prayer Widget" else "Show Prayer Widget"
            moonWidgetItem.label = if (state.preferences.moonWidget.visible) "✓ Moon Widget" else "Show Moon Widget"
            sunWidgetItem.label = if (state.preferences.sunWidget.visible) "✓ Sun Widget" else "Show Sun Widget"
            pauseItem.label = if (paused) "Resume Alerts" else "Pause Alerts"
            scheduleMenu.removeAll()
            scheduleRows.forEach { line ->
                scheduleMenu.add(MenuItem(line).apply { isEnabled = false })
            }
        }
    }

    fun showBalloon(title: String, body: String): Boolean {
        val icon = trayIcon ?: return false
        EventQueue.invokeLater {
            icon.displayMessage(title, body, TrayIcon.MessageType.INFO)
        }
        return true
    }

    fun uninstall() {
        if (macOsHelperActive) {
            MacOsHelperBridge.shutdown()
            macOsHelperActive = false
        }
        linuxBridge?.stop()
        linuxBridge = null
        val icon = trayIcon ?: return
        EventQueue.invokeLater {
            runCatching { SystemTray.getSystemTray().remove(icon) }
            trayIcon = null
        }
    }

    private fun loadTrayImage(): Image {
        val resourcePath = if (DesktopOs.detect() == DesktopOs.MACOS) {
            "icons/menubar_template@2x.png"
        } else {
            "icons/app_icon_32.png"
        }
        val stream = Thread.currentThread().contextClassLoader.getResourceAsStream(resourcePath)
        if (stream != null) {
            runCatching { ImageIO.read(stream) }.getOrNull()?.let { return it }
        }
        val img = BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB)
        val g: Graphics2D = img.createGraphics()
        g.color = Color(0x00, 0x6C, 0x4C)
        g.fillRoundRect(2, 2, 28, 28, 8, 8)
        g.color = Color(0xFA, 0xC2, 0x48)
        g.fillOval(8, 8, 16, 16)
        g.dispose()
        return img
    }
}
