package com.adzannotif.desktop.platform

import com.adzannotif.desktop.application.DesktopAppController
import com.adzannotif.desktop.application.DesktopUiState
import com.adzannotif.desktop.ui.DesktopStrings
import com.adzannotif.desktop.ui.UiFormatters
import java.awt.Color
import java.awt.EventQueue
import java.awt.Graphics2D
import java.awt.Image
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.image.BufferedImage
import javax.imageio.ImageIO

/**
 * Native OS System Tray host (Windows Notification Area / macOS Menu Bar / Linux SNI)
 * also doubling as a clean fallback notifier when native toast registration is unavailable.
 */
class DesktopTrayHost {
    private var trayIcon: TrayIcon? = null
    private var controller: DesktopAppController? = null

    private var summaryItem = MenuItem("AdzanNotif Desktop")
    private var openItem = MenuItem("Open AdzanNotif Window")
    private var stopAdhanItem = MenuItem("Stop Active Adhan")
    private var prayerWidgetItem = MenuItem("Toggle Prayer Widget")
    private var compactWidgetItem = MenuItem("Toggle Compact Widget Mode")
    private var moonWidgetItem = MenuItem("Toggle Moon Widget")
    private var sunWidgetItem = MenuItem("Toggle Sun Widget")
    private var pauseItem = MenuItem("Pause Alerts")
    private var testAlertItem = MenuItem("Send Test Alert")
    private var quitItem = MenuItem("Quit AdzanNotif")

    fun install(appController: DesktopAppController, onOpenWindow: () -> Unit) {
        this.controller = appController
        if (!SystemTray.isSupported()) return

        EventQueue.invokeLater {
            if (trayIcon != null) return@invokeLater
            val tray = SystemTray.getSystemTray()
            val image = loadTrayImage()

            summaryItem.isEnabled = false
            openItem.addActionListener { onOpenWindow() }
            stopAdhanItem.addActionListener { appController.stopActiveAdhan() }
            prayerWidgetItem.addActionListener { appController.togglePrayerWidget() }
            compactWidgetItem.addActionListener { appController.togglePrayerWidgetCompact() }
            moonWidgetItem.addActionListener { appController.toggleMoonWidget() }
            sunWidgetItem.addActionListener { appController.toggleSunWidget() }
            pauseItem.addActionListener { appController.togglePauseAlerts() }
            testAlertItem.addActionListener { appController.sendTestNotification() }
            quitItem.addActionListener { appController.quitApplication() }

            val menu = PopupMenu().apply {
                add(summaryItem)
                addSeparator()
                add(openItem)
                add(stopAdhanItem)
                addSeparator()
                add(prayerWidgetItem)
                add(compactWidgetItem)
                add(moonWidgetItem)
                add(sunWidgetItem)
                addSeparator()
                add(pauseItem)
                add(testAlertItem)
                addSeparator()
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
        val icon = trayIcon ?: return
        val loc = state.preferences.userSettings.selectedLocation
        val lang = state.preferences.userSettings.language
        val nextName = state.nextPrayer?.let { DesktopStrings.prayerName(it, lang) } ?: "AdzanNotif"
        val nextTime = UiFormatters.formatInstantHm(state.nextPrayerInstant, loc?.timeZoneId ?: "UTC")
        val paused = state.preferences.alarmSettings.alertsPaused
        val playing = state.schedulerSnapshot.activeAlert?.isPlayingAudio == true

        EventQueue.invokeLater {
            val summaryText = if (loc == null) "Select a city to start schedule"
            else "$nextName at $nextTime — ${loc.name}"
            summaryItem.label = summaryText
            icon.toolTip = "AdzanNotif: $summaryText"
            stopAdhanItem.isEnabled = playing
            prayerWidgetItem.label = if (state.preferences.prayerWidget.visible) "Hide Prayer Widget" else "Show Prayer Widget"
            moonWidgetItem.label = if (state.preferences.moonWidget.visible) "Hide Moon Widget" else "Show Moon Widget"
            sunWidgetItem.label = if (state.preferences.sunWidget.visible) "Hide Sun Widget" else "Show Sun Widget"
            pauseItem.label = if (paused) "Resume Alerts" else "Pause Alerts"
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
        val icon = trayIcon ?: return
        EventQueue.invokeLater {
            runCatching { SystemTray.getSystemTray().remove(icon) }
            trayIcon = null
        }
    }

    private fun loadTrayImage(): Image {
        val stream = Thread.currentThread().contextClassLoader.getResourceAsStream("icons/app_icon_32.png")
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
