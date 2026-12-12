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
    private val cachedChimeWav: File? by lazy { LinuxIconExtractor.ensureChimeWav() }

    override fun playBundledResource(resourcePath: String, volumePercent: Int, onCompleted: () -> Unit): Result<Unit> {
        if (fallback.isOutputSupported()) {
            val jvmRes = fallback.playBundledResource(resourcePath, volumePercent, onCompleted)
            if (jvmRes.isSuccess) return jvmRes
        }
        val wavFile = LinuxIconExtractor.ensureWavTempForMp3(resourcePath)
            ?: return Result.failure(IllegalArgumentException("Bundled audio resource unavailable: $resourcePath"))
        return playWithLinuxCli(wavFile, volumePercent, onCompleted)
    }

    override fun playCustomFile(filePath: String, volumePercent: Int, onCompleted: () -> Unit): Result<Unit> {
        val file = File(filePath)
        if (!file.exists()) return Result.failure(IllegalArgumentException("Audio file unavailable"))
        if (fallback.isOutputSupported() &&
            (file.extension.equals("mp3", ignoreCase = true) || file.extension.equals("wav", ignoreCase = true))
        ) {
            val jvmRes = fallback.playCustomFile(filePath, volumePercent, onCompleted)
            if (jvmRes.isSuccess) return jvmRes
        }
        val playableFile = if (file.extension.equals("mp3", ignoreCase = true)) {
            LinuxIconExtractor.ensureWavTempForMp3File(file) ?: file
        } else {
            file
        }
        return playWithLinuxCli(playableFile, volumePercent, onCompleted)
    }

    override fun playChime(volumePercent: Int): Result<Unit> {
        if (fallback.isOutputSupported()) {
            val res = fallback.playChime(volumePercent)
            if (res.isSuccess) return res
        }
        val wav = cachedChimeWav ?: return Result.failure(IllegalStateException("Unable to synthesize chime WAV"))
        return playWithLinuxCli(wav, volumePercent) {}
    }

    private fun playWithLinuxCli(file: File, volumePercent: Int, onCompleted: () -> Unit): Result<Unit> {
        stop()
        val paVol = ((volumePercent.coerceIn(0, 100) / 100.0) * 65536.0).toInt().coerceIn(0, 65536)
        val pulseActive = !System.getenv("PULSE_SERVER").isNullOrBlank()
        val paplayCmd = listOf("paplay", "--volume=$paVol", file.absolutePath)
        val pwPlayCmd = listOf("pw-play", "--volume", "%.2f".format(volumePercent.coerceIn(0, 100) / 100.0), file.absolutePath)
        val aplayCmd = listOf("aplay", file.absolutePath)
        val candidates = if (pulseActive) {
            listOf(paplayCmd, pwPlayCmd, aplayCmd)
        } else {
            listOf(pwPlayCmd, paplayCmd, aplayCmd)
        }
        for (cmd in candidates) {
            val started = runCatching {
                ProcessBuilder(cmd)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start()
            }.getOrNull() ?: continue
            // Confirm backend didn't immediately abort (e.g., pw-play when PipeWire daemon is stopped)
            val exitedEarly = runCatching { started.waitFor(50L, TimeUnit.MILLISECONDS) }.getOrDefault(false)
            if (exitedEarly && runCatching { started.exitValue() }.getOrDefault(1) != 0) {
                continue
            }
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

/**
 * Ubuntu / Linux native location provider querying FreeDesktop GeoClue2 (`org.freedesktop.GeoClue2`)
 * and falling back to the XDG Desktop Portal (`org.freedesktop.portal.Location`) over D-Bus.
 */
class LinuxLocationProvider(
    private val commandRunner: (List<String>, Long) -> Result<Pair<Int, String>> = ::runLinuxGeoCommand,
    private val settingsLauncher: (List<String>) -> Boolean = ::launchDetachedLinuxTool,
) : DesktopLocationProvider {

    override fun detectCurrentLocation(timeoutSeconds: Long): DesktopGeolocationResult {
        val safeTimeout = timeoutSeconds.coerceIn(3L, 25L)
        val res = commandRunner(
            listOf("python3", "-c", LINUX_GEOLOCATION_SCRIPT, safeTimeout.toString()),
            safeTimeout + 2L,
        )
        if (res.isFailure) {
            return DesktopGeolocationResult.Unavailable(
                res.exceptionOrNull()?.message ?: "Unable to run Ubuntu D-Bus location helper.",
            )
        }
        val (exitCode, output) = res.getOrThrow()
        if (exitCode == -1) {
            return DesktopGeolocationResult.TimedOut
        }
        return parseGeolocationOutput(output)
    }

    override fun openOsLocationSettings(): Boolean {
        if (settingsLauncher(listOf("gnome-control-center", "location"))) return true
        if (settingsLauncher(listOf("gnome-control-center", "privacy"))) return true
        return settingsLauncher(listOf("xdg-open", "gnome-control-center://location"))
    }

    companion object {
        const val DEFAULT_DENIED_GUIDANCE =
            "Ubuntu Location Services disabled. Enable Settings -> Privacy -> Location Services and allow access."

        fun parseGeolocationOutput(raw: String): DesktopGeolocationResult {
            val marker = raw.lineSequence()
                .map { it.trim() }
                .lastOrNull { it.startsWith("ADZAN_LINUX_GEO:") }
                ?: return DesktopGeolocationResult.Unavailable(
                    raw.ifBlank { "No location output received from Ubuntu D-Bus services." },
                )

            val payload = marker.removePrefix("ADZAN_LINUX_GEO:")
            val parts = payload.split("|")
            return when (parts.firstOrNull()) {
                "OK" -> {
                    val lat = parts.getOrNull(1)?.toDoubleOrNull()
                    val lon = parts.getOrNull(2)?.toDoubleOrNull()
                    val acc = parts.getOrNull(3)?.toDoubleOrNull()
                    val src = parts.getOrNull(4)?.takeIf { it.isNotBlank() } ?: "GeoClue2"
                    if (lat != null && lon != null && lat in -90.0..90.0 && lon in -180.0..180.0) {
                        DesktopGeolocationResult.Success(lat, lon, acc, src)
                    } else {
                        DesktopGeolocationResult.Unavailable("Received invalid coordinates from Ubuntu Location Services.")
                    }
                }
                "DENIED" -> DesktopGeolocationResult.PermissionDenied(
                    parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: DEFAULT_DENIED_GUIDANCE,
                )
                "TIMEOUT" -> DesktopGeolocationResult.TimedOut
                "UNAVAILABLE" -> DesktopGeolocationResult.Unavailable(
                    parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "Ubuntu Location Services unavailable.",
                )
                else -> DesktopGeolocationResult.Unavailable("Unexpected location response: $payload")
            }
        }

        private val LINUX_GEOLOCATION_SCRIPT = """
            import sys
            timeout_sec = max(3, int(sys.argv[1])) if len(sys.argv) > 1 else 10
            try:
                import gi
                gi.require_version('Gio', '2.0')
                from gi.repository import Gio, GLib
            except Exception as exc:
                print(f"ADZAN_LINUX_GEO:UNAVAILABLE|Missing python3-gi ({exc})")
                sys.exit(0)

            gnome_denied = False
            try:
                src = Gio.SettingsSchemaSource.get_default()
                if src is not None and src.lookup('org.gnome.system.location', True) is not None:
                    if not Gio.Settings.new('org.gnome.system.location').get_boolean('enabled'):
                        gnome_denied = True
            except Exception:
                pass

            def try_geoclue2():
                try:
                    sys_bus = Gio.bus_get_sync(Gio.BusType.SYSTEM, None)
                    mgr = Gio.DBusProxy.new_sync(
                        sys_bus, Gio.DBusProxyFlags.NONE, None,
                        'org.freedesktop.GeoClue2', '/org/freedesktop/GeoClue2/Manager',
                        'org.freedesktop.GeoClue2.Manager', None
                    )
                    client_path = mgr.call_sync('GetClient', None, Gio.DBusCallFlags.NONE, 3000, None).unpack()[0]
                    props = Gio.DBusProxy.new_sync(
                        sys_bus, Gio.DBusProxyFlags.NONE, None,
                        'org.freedesktop.GeoClue2', client_path,
                        'org.freedesktop.DBus.Properties', None
                    )
                    props.call_sync('Set', GLib.Variant('(ssv)', ('org.freedesktop.GeoClue2.Client', 'DesktopId', GLib.Variant('s', 'adzanotif-desktop'))), Gio.DBusCallFlags.NONE, 2000, None)
                    props.call_sync('Set', GLib.Variant('(ssv)', ('org.freedesktop.GeoClue2.Client', 'RequestedAccuracyLevel', GLib.Variant('u', 8))), Gio.DBusCallFlags.NONE, 2000, None)
                    client = Gio.DBusProxy.new_sync(
                        sys_bus, Gio.DBusProxyFlags.NONE, None,
                        'org.freedesktop.GeoClue2', client_path,
                        'org.freedesktop.GeoClue2.Client', None
                    )
                    loop = GLib.MainLoop()
                    result = {'status': None}

                    def read_loc(loc_path):
                        if not loc_path or loc_path == '/':
                            return False
                        lprops = Gio.DBusProxy.new_sync(
                            sys_bus, Gio.DBusProxyFlags.NONE, None,
                            'org.freedesktop.GeoClue2', loc_path,
                            'org.freedesktop.DBus.Properties', None
                        )
                        all_v = lprops.call_sync('GetAll', GLib.Variant('(s)', ('org.freedesktop.GeoClue2.Location',)), Gio.DBusCallFlags.NONE, 2000, None).unpack()[0]
                        lat = float(all_v['Latitude'])
                        lon = float(all_v['Longitude'])
                        acc = all_v.get('Accuracy', 'na')
                        result['status'] = f"ADZAN_LINUX_GEO:OK|{lat}|{lon}|{acc}|GeoClue2"
                        return True

                    def on_updated(conn, sender, path, iface, sig, params):
                        _, new_path = params.unpack()
                        if read_loc(new_path):
                            loop.quit()

                    sub_id = sys_bus.signal_subscribe('org.freedesktop.GeoClue2', 'org.freedesktop.GeoClue2.Client', 'LocationUpdated', client_path, None, Gio.DBusSignalFlags.NONE, on_updated)
                    timer_id = GLib.timeout_add_seconds(max(2, timeout_sec // 2), lambda: (loop.quit(), False)[1])
                    client.call_sync('Start', None, Gio.DBusCallFlags.NONE, 3000, None)
                    existing = props.call_sync('Get', GLib.Variant('(ss)', ('org.freedesktop.GeoClue2.Client', 'Location')), Gio.DBusCallFlags.NONE, 2000, None).unpack()[0]
                    if not read_loc(existing):
                        loop.run()
                    GLib.source_remove(timer_id)
                    sys_bus.signal_unsubscribe(sub_id)
                    try:
                        client.call_sync('Stop', None, Gio.DBusCallFlags.NONE, 1500, None)
                    except Exception:
                        pass
                    return result['status'] or ('TIMEOUT', None)
                except Exception as exc:
                    msg = str(exc)
                    if 'AccessDenied' in msg:
                        return ('DENIED', msg)
                    return ('ERR', msg)

            def try_portal():
                try:
                    sess_bus = Gio.bus_get_sync(Gio.BusType.SESSION, None)
                    portal = Gio.DBusProxy.new_sync(
                        sess_bus, Gio.DBusProxyFlags.NONE, None,
                        'org.freedesktop.portal.Desktop', '/org/freedesktop/portal/desktop',
                        'org.freedesktop.portal.Location', None
                    )
                    sess_path = portal.call_sync(
                        'CreateSession',
                        GLib.Variant('(a{sv})', ({'session_handle_token': GLib.Variant('s', 'adzanotif_loc'), 'accuracy': GLib.Variant('u', 4)},)),
                        Gio.DBusCallFlags.NONE, 3000, None
                    ).unpack()[0]
                    loop = GLib.MainLoop()
                    result = {'status': None}

                    def on_loc(conn, sender, path, iface, sig, params):
                        handle, data = params.unpack()
                        if handle == sess_path and 'Latitude' in data and 'Longitude' in data:
                            acc = data.get('Accuracy', 'na')
                            result['status'] = f"ADZAN_LINUX_GEO:OK|{float(data['Latitude'])}|{float(data['Longitude'])}|{acc}|XDG Portal"
                            loop.quit()

                    def on_resp(conn, sender, path, iface, sig, params):
                        code, _ = params.unpack()
                        if code != 0 and result['status'] is None:
                            result['status'] = ('DENIED', 'Portal location access denied')
                            loop.quit()

                    s1 = sess_bus.signal_subscribe('org.freedesktop.portal.Desktop', 'org.freedesktop.portal.Location', 'LocationUpdated', '/org/freedesktop/portal/desktop', None, Gio.DBusSignalFlags.NONE, on_loc)
                    s2 = sess_bus.signal_subscribe('org.freedesktop.portal.Desktop', 'org.freedesktop.portal.Request', 'Response', None, None, Gio.DBusSignalFlags.NONE, on_resp)
                    timer_id = GLib.timeout_add_seconds(max(2, timeout_sec // 2), lambda: (loop.quit(), False)[1])
                    portal.call_sync('Start', GLib.Variant('(ssa{sv})', (sess_path, '', {'handle_token': GLib.Variant('s', 'adzanotif_loc_req')})), Gio.DBusCallFlags.NONE, 3000, None)
                    loop.run()
                    GLib.source_remove(timer_id)
                    sess_bus.signal_unsubscribe(s1)
                    sess_bus.signal_unsubscribe(s2)
                    return result['status'] or ('TIMEOUT', None)
                except Exception as exc:
                    msg = str(exc)
                    if 'AccessDenied' in msg:
                        return ('DENIED', msg)
                    return ('ERR', msg)

            res1 = try_geoclue2()
            if isinstance(res1, str) and res1.startswith('ADZAN_LINUX_GEO:OK'):
                print(res1)
                sys.exit(0)
            res2 = try_portal()
            if isinstance(res2, str) and res2.startswith('ADZAN_LINUX_GEO:OK'):
                print(res2)
                sys.exit(0)

            denied = (isinstance(res1, tuple) and res1[0] == 'DENIED') or (isinstance(res2, tuple) and res2[0] == 'DENIED') or gnome_denied
            timed_out = (isinstance(res1, tuple) and res1[0] == 'TIMEOUT') or (isinstance(res2, tuple) and res2[0] == 'TIMEOUT')
            if denied:
                print("ADZAN_LINUX_GEO:DENIED|Ubuntu Location Services are disabled. Enable Settings -> Privacy -> Location Services and grant access.")
            elif timed_out:
                print("ADZAN_LINUX_GEO:TIMEOUT")
            else:
                reason = res1[1] if isinstance(res1, tuple) and res1[1] else (res2[1] if isinstance(res2, tuple) and res2[1] else "GeoClue2 / Portal unavailable")
                print(f"ADZAN_LINUX_GEO:UNAVAILABLE|{reason}")
        """.trimIndent()
    }
}

private fun runLinuxGeoCommand(cmd: List<String>, timeoutSeconds: Long): Result<Pair<Int, String>> = runCatching {
    val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
    val finished = proc.waitFor(timeoutSeconds, TimeUnit.SECONDS)
    if (!finished) {
        proc.destroyForcibly()
        -1 to ""
    } else {
        val output = proc.inputStream.bufferedReader().readText().trim()
        proc.exitValue() to output
    }
}

private fun launchDetachedLinuxTool(cmd: List<String>): Boolean = runCatching {
    ProcessBuilder(cmd)
        .redirectError(ProcessBuilder.Redirect.DISCARD)
        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
        .start()
    true
}.getOrDefault(false)
