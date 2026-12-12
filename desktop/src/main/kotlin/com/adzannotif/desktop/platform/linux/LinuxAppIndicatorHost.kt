package com.adzannotif.desktop.platform.linux

import com.adzannotif.desktop.application.DesktopAppController
import com.adzannotif.desktop.application.DesktopTab
import com.adzannotif.desktop.application.ObservatorySubTab
import com.sun.jna.Callback
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.system.exitProcess

@Serializable
data class TrayMenuSnapshot(
    val topBarLabel: String,
    val summaryText: String,
    val scheduleLines: List<String>,
    val prayerWidgetVisible: Boolean,
    val compactMode: Boolean,
    val moonWidgetVisible: Boolean,
    val sunWidgetVisible: Boolean,
    val audioMuted: Boolean,
    val isPlayingAudio: Boolean,
    val alertsPaused: Boolean,
)

/**
 * Isolated child-process bridge hosting Ubuntu's native `libayatana-appindicator3`
 * top-bar status indicator and GTK3 menu without colliding with Swing/AWT's X11 lock.
 */
class LinuxAppIndicatorBridge {
    private val running = AtomicBoolean(false)
    private val procRef = AtomicReference<Process?>(null)
    private val writerRef = AtomicReference<BufferedWriter?>(null)
    private val json = Json { ignoreUnknownKeys = true }

    val isActive: Boolean
        get() = running.get() && procRef.get()?.isAlive == true

    fun start(
        controller: DesktopAppController,
        onOpenMain: () -> Unit,
    ): Boolean {
        val display = System.getenv("DISPLAY")
        val wayland = System.getenv("WAYLAND_DISPLAY")
        if (display.isNullOrBlank() && wayland.isNullOrBlank()) return false
        if (!isAyatanaAvailable()) return false
        if (!running.compareAndSet(false, true)) return isActive

        val javaBin = System.getProperty("java.home") + "/bin/java"
        val classpath = System.getProperty("java.class.path")
        if (classpath.isNullOrBlank()) {
            running.set(false)
            return false
        }

        return runCatching {
            val iconPath = LinuxIconExtractor.ensureIconFile()
            val proc = ProcessBuilder(
                javaBin,
                "-cp",
                classpath,
                "com.adzannotif.desktop.platform.linux.LinuxAppIndicatorProcess",
                iconPath,
            ).redirectError(ProcessBuilder.Redirect.INHERIT).start()
            procRef.set(proc)
            writerRef.set(BufferedWriter(OutputStreamWriter(proc.outputStream, Charsets.UTF_8)))

            thread(isDaemon = true, name = "linux-tray-events") {
                BufferedReader(InputStreamReader(proc.inputStream, Charsets.UTF_8)).useLines { lines ->
                    for (line in lines) {
                        if (!running.get()) break
                        handleAction(line.trim(), controller, onOpenMain)
                    }
                }
                running.set(false)
            }
            true
        }.getOrElse {
            running.set(false)
            false
        }
    }

    fun update(snapshot: TrayMenuSnapshot) {
        val writer = writerRef.get() ?: return
        runCatching {
            synchronized(writer) {
                writer.write(json.encodeToString(snapshot))
                writer.newLine()
                writer.flush()
            }
        }
    }

    fun stop() {
        running.set(false)
        runCatching { writerRef.getAndSet(null)?.close() }
        procRef.getAndSet(null)?.destroy()
    }

    private fun handleAction(
        action: String,
        controller: DesktopAppController,
        onOpenMain: () -> Unit,
    ) {
        when (action) {
            "open_main" -> onOpenMain()
            "open_observatory" -> {
                controller.selectObservatorySubTab(ObservatorySubTab.OVERVIEW)
                onOpenMain()
            }
            "open_settings" -> {
                controller.selectTab(DesktopTab.SETTINGS)
                onOpenMain()
            }
            "toggle_prayer_widget" -> controller.togglePrayerWidget()
            "toggle_compact_widget" -> controller.togglePrayerWidgetCompact()
            "toggle_moon_widget" -> controller.toggleMoonWidget()
            "toggle_sun_widget" -> controller.toggleSunWidget()
            "toggle_mute" -> controller.toggleAudioMuted()
            "stop_adhan" -> controller.stopActiveAdhan()
            "toggle_pause" -> controller.togglePauseAlerts()
            "test_notification" -> controller.sendTestNotification()
            "quit" -> controller.quitApplication()
        }
    }

    companion object {
        fun isAyatanaAvailable(): Boolean = runCatching {
            Native.load("ayatana-appindicator3", AyatanaIndicatorLib::class.java)
            Native.load("gtk-3", Gtk3Lib::class.java)
            true
        }.getOrDefault(false)
    }
}

interface Gtk3Lib : Library {
    fun gtk_init_check(argc: Pointer?, argv: Pointer?): Int
    fun gtk_main()
    fun gtk_main_quit()
    fun gtk_menu_new(): Pointer
    fun gtk_menu_item_new_with_label(label: String): Pointer
    fun gtk_check_menu_item_new_with_label(label: String): Pointer
    fun gtk_check_menu_item_set_active(check_menu_item: Pointer, is_active: Int)
    fun gtk_separator_menu_item_new(): Pointer
    fun gtk_menu_shell_append(menu_shell: Pointer, child: Pointer)
    fun gtk_menu_item_set_submenu(menu_item: Pointer, submenu: Pointer)
    fun gtk_menu_item_set_label(menu_item: Pointer, label: String)
    fun gtk_widget_set_sensitive(widget: Pointer, sensitive: Int)
    fun gtk_widget_show_all(widget: Pointer)
}

interface AyatanaIndicatorLib : Library {
    fun app_indicator_new(id: String, icon_name: String, category: Int): Pointer
    fun app_indicator_set_status(self: Pointer, status: Int)
    fun app_indicator_set_icon_full(self: Pointer, icon_name: String, icon_desc: String)
    fun app_indicator_set_label(self: Pointer, label: String, guide: String)
    fun app_indicator_set_menu(self: Pointer, menu: Pointer)
    fun app_indicator_set_title(self: Pointer, title: String)
}

interface GObjectLib : Library {
    fun g_signal_connect_data(
        instance: Pointer,
        detailed_signal: String,
        c_handler: Callback,
        data: Pointer?,
        destroy_data: Pointer?,
        connect_flags: Int,
    ): Long
}

interface GLib : Library {
    fun g_idle_add(function: IdleCallback, data: Pointer?): Int
}

fun interface ActivateCallback : Callback {
    fun invoke(menuItem: Pointer?, userData: Pointer?)
}

fun interface IdleCallback : Callback {
    fun invoke(userData: Pointer?): Int
}

object LinuxAppIndicatorProcess {
    private val json = Json { ignoreUnknownKeys = true }
    private val callbacks = mutableListOf<Any>() // Prevent GC of JNA callbacks

    @JvmStatic
    fun main(args: Array<String>) {
        val iconPath = args.firstOrNull() ?: "appointment-soon"
        val gtk = Native.load("gtk-3", Gtk3Lib::class.java)
        val ayatana = Native.load("ayatana-appindicator3", AyatanaIndicatorLib::class.java)
        val gobj = Native.load("gobject-2.0", GObjectLib::class.java)
        val glib = Native.load("glib-2.0", GLib::class.java)

        if (gtk.gtk_init_check(null, null) == 0) {
            exitProcess(2)
        }

        val indicator = ayatana.app_indicator_new("adzannotif-desktop", iconPath, 0)
        ayatana.app_indicator_set_title(indicator, "AdzanNotif Desktop")
        ayatana.app_indicator_set_icon_full(indicator, iconPath, "AdzanNotif")
        ayatana.app_indicator_set_status(indicator, 1) // ACTIVE

        val menu = gtk.gtk_menu_new()
        val summaryItem = gtk.gtk_menu_item_new_with_label("AdzanNotif Desktop").also {
            gtk.gtk_widget_set_sensitive(it, 0)
            gtk.gtk_menu_shell_append(menu, it)
        }

        val scheduleParent = gtk.gtk_menu_item_new_with_label("Today's Schedule")
        var scheduleSubmenu = gtk.gtk_menu_new()
        gtk.gtk_menu_item_set_submenu(scheduleParent, scheduleSubmenu)
        gtk.gtk_menu_shell_append(menu, scheduleParent)
        gtk.gtk_menu_shell_append(menu, gtk.gtk_separator_menu_item_new())

        fun emit(cmd: String) {
            println(cmd)
            System.out.flush()
        }

        fun addActionItem(targetMenu: Pointer, label: String, action: String): Pointer {
            val item = gtk.gtk_menu_item_new_with_label(label)
            val cb = ActivateCallback { _, _ -> emit(action) }
            callbacks.add(cb)
            gobj.g_signal_connect_data(item, "activate", cb, null, null, 0)
            gtk.gtk_menu_shell_append(targetMenu, item)
            return item
        }

        addActionItem(menu, "Open Main Dashboard", "open_main")
        addActionItem(menu, "Open Astronomy Observatory", "open_observatory")
        gtk.gtk_menu_shell_append(menu, gtk.gtk_separator_menu_item_new())

        val widgetsParent = gtk.gtk_menu_item_new_with_label("Desktop Widgets")
        val widgetsSubmenu = gtk.gtk_menu_new()
        val prayerWidgetItem = addActionItem(widgetsSubmenu, "Prayer Widget", "toggle_prayer_widget")
        val compactWidgetItem = addActionItem(widgetsSubmenu, "Compact Prayer Mode", "toggle_compact_widget")
        val moonWidgetItem = addActionItem(widgetsSubmenu, "Moon Widget", "toggle_moon_widget")
        val sunWidgetItem = addActionItem(widgetsSubmenu, "Sun Widget", "toggle_sun_widget")
        gtk.gtk_menu_item_set_submenu(widgetsParent, widgetsSubmenu)
        gtk.gtk_menu_shell_append(menu, widgetsParent)
        gtk.gtk_menu_shell_append(menu, gtk.gtk_separator_menu_item_new())

        val muteItem = addActionItem(menu, "Mute Adhan Audio", "toggle_mute")
        val stopAdhanItem = addActionItem(menu, "Stop Active Adhan", "stop_adhan").also {
            gtk.gtk_widget_set_sensitive(it, 0)
        }
        val pauseItem = addActionItem(menu, "Pause Alerts", "toggle_pause")
        addActionItem(menu, "Send Test Notification", "test_notification")
        gtk.gtk_menu_shell_append(menu, gtk.gtk_separator_menu_item_new())
        addActionItem(menu, "Settings", "open_settings")
        addActionItem(menu, "Quit AdzanNotif", "quit")

        gtk.gtk_widget_show_all(menu)
        ayatana.app_indicator_set_menu(indicator, menu)

        thread(isDaemon = true, name = "tray-stdin-reader") {
            BufferedReader(InputStreamReader(System.`in`, Charsets.UTF_8)).useLines { lines ->
                for (line in lines) {
                    val snap = runCatching { json.decodeFromString<TrayMenuSnapshot>(line) }.getOrNull() ?: continue
                    val idleCb = IdleCallback {
                        ayatana.app_indicator_set_label(indicator, snap.topBarLabel, "Maghrib 18:00 (-00:59)")
                        gtk.gtk_menu_item_set_label(summaryItem, snap.summaryText)
                        gtk.gtk_menu_item_set_label(
                            prayerWidgetItem,
                            if (snap.prayerWidgetVisible) "✓ Prayer Widget (Shown)" else "Show Prayer Widget",
                        )
                        gtk.gtk_menu_item_set_label(
                            compactWidgetItem,
                            if (snap.compactMode) "✓ Compact Prayer Mode" else "Detailed Prayer Mode",
                        )
                        gtk.gtk_menu_item_set_label(
                            moonWidgetItem,
                            if (snap.moonWidgetVisible) "✓ Moon Widget (Shown)" else "Show Moon Widget",
                        )
                        gtk.gtk_menu_item_set_label(
                            sunWidgetItem,
                            if (snap.sunWidgetVisible) "✓ Sun Widget (Shown)" else "Show Sun Widget",
                        )
                        gtk.gtk_menu_item_set_label(
                            muteItem,
                            if (snap.audioMuted) "Unmute Adhan Audio" else "Mute Adhan Audio",
                        )
                        gtk.gtk_widget_set_sensitive(stopAdhanItem, if (snap.isPlayingAudio) 1 else 0)
                        gtk.gtk_menu_item_set_label(
                            pauseItem,
                            if (snap.alertsPaused) "Resume Alerts" else "Pause Alerts",
                        )

                        scheduleSubmenu = gtk.gtk_menu_new()
                        val rows = snap.scheduleLines.ifEmpty { listOf("Select a city in AdzanNotif") }
                        rows.forEach { row ->
                            val rowItem = gtk.gtk_menu_item_new_with_label(row)
                            gtk.gtk_widget_set_sensitive(rowItem, 0)
                            gtk.gtk_menu_shell_append(scheduleSubmenu, rowItem)
                        }
                        gtk.gtk_menu_item_set_submenu(scheduleParent, scheduleSubmenu)
                        gtk.gtk_widget_show_all(scheduleSubmenu)
                        0 // G_SOURCE_REMOVE
                    }
                    callbacks.add(idleCb)
                    glib.g_idle_add(idleCb, null)
                }
            }
            val quitCb = IdleCallback {
                gtk.gtk_main_quit()
                0
            }
            callbacks.add(quitCb)
            glib.g_idle_add(quitCb, null)
        }

        gtk.gtk_main()
        exitProcess(0)
    }
}
