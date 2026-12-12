package com.adzannotif.desktop.platform

import com.adzannotif.desktop.data.DesktopPreferencesStore
import com.sun.jna.Native
import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinDef.LPARAM
import com.sun.jna.platform.win32.WinDef.LRESULT
import com.sun.jna.platform.win32.WinDef.WPARAM
import com.sun.jna.platform.win32.WinReg
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.platform.win32.WinUser.MSG
import com.sun.jna.platform.win32.WinUser.WNDCLASSEX
import com.sun.jna.platform.win32.WinUser.WindowProc
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.Base64
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

object WindowsToastXml {
    fun build(title: String, body: String, isAlarm: Boolean): String {
        val scenario = if (isAlarm) "alarm" else "reminder"
        val audioTag = if (isAlarm) "<audio silent=\"true\"/>" else ""
        return """
            <toast scenario="$scenario">
              <visual>
                <binding template="ToastGeneric">
                  <text>${escapeXml(title)}</text>
                  <text>${escapeXml(body)}</text>
                </binding>
              </visual>
              $audioTag
            </toast>
        """.trimIndent()
    }

    private fun escapeXml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}

internal data class WindowsShortcutPlan(
    val shortcutToUpdate: Path?,
    val targetExecutable: Path?,
    val iconPath: Path,
    val legacyDuplicateToDelete: Path?,
)

internal object WindowsShortcutPolicy {
    fun isGradleOrJavaLauncher(executable: Path): Boolean {
        val fileName = executable.fileName?.toString()?.lowercase().orEmpty()
        if (fileName == "java.exe" || fileName == "javaw.exe" || fileName == "java" || fileName == "javaw") {
            return true
        }
        val normalized = executable.toAbsolutePath().normalize().toString().replace('\\', '/').lowercase()
        return normalized.contains("/build/compose/binaries/") || normalized.contains("/build/libs/")
    }

    fun hasValidJpackageCfg(executable: Path, appName: String = "AdzanNotif Desktop"): Boolean {
        val parent = executable.parent ?: return false
        return Files.exists(parent.resolve("app").resolve("$appName.cfg"))
    }

    fun resolvePlan(
        startMenuProgramsDir: Path,
        launchExecutable: Path,
        fallbackIconPath: Path,
        appName: String = "AdzanNotif Desktop",
    ): WindowsShortcutPlan {
        val nsisShortcut = startMenuProgramsDir.resolve("AdzanNotif").resolve("$appName.lnk")
        val legacyShortcut = startMenuProgramsDir.resolve("$appName.lnk")
        val hasNsis = Files.exists(nsisShortcut)
        val isBuildOrJava = isGradleOrJavaLauncher(launchExecutable)
        val hasCfg = hasValidJpackageCfg(launchExecutable, appName)
        val bundledIco = launchExecutable.parent?.resolve("$appName.ico")
        val hasBundledIco = bundledIco != null && Files.exists(bundledIco)
        val isInstalledCopy = hasBundledIco ||
            (launchExecutable.parent?.resolve("Uninstall.exe")?.let { Files.exists(it) } == true)
        val preferredIcon = if (!isBuildOrJava && hasBundledIco) bundledIco!! else fallbackIconPath
        val legacyToDelete = if ((hasNsis || isBuildOrJava || !hasCfg) && Files.exists(legacyShortcut)) {
            legacyShortcut
        } else {
            null
        }

        if (isBuildOrJava) {
            return WindowsShortcutPlan(
                shortcutToUpdate = if (hasNsis) nsisShortcut else null,
                targetExecutable = null,
                iconPath = fallbackIconPath,
                legacyDuplicateToDelete = legacyToDelete,
            )
        }

        if (hasNsis) {
            return WindowsShortcutPlan(
                shortcutToUpdate = nsisShortcut,
                targetExecutable = if (hasCfg && isInstalledCopy) launchExecutable else null,
                iconPath = if (isInstalledCopy) preferredIcon else fallbackIconPath,
                legacyDuplicateToDelete = legacyToDelete,
            )
        }

        if (hasCfg) {
            return WindowsShortcutPlan(
                shortcutToUpdate = legacyShortcut,
                targetExecutable = launchExecutable,
                iconPath = preferredIcon,
                legacyDuplicateToDelete = null,
            )
        }

        return WindowsShortcutPlan(
            shortcutToUpdate = null,
            targetExecutable = null,
            iconPath = fallbackIconPath,
            legacyDuplicateToDelete = legacyToDelete,
        )
    }
}

class WindowsToastNotifier(
    private val appId: String = APP_ID,
    private val trayFallback: ((String, String) -> Boolean)? = null,
) : DesktopNotifier {
    @Volatile
    private var registered = false

    @Synchronized
    override fun ensureRegistered(): Result<Unit> {
        if (registered) return Result.success(Unit)
        return runCatching {
            val toastPngIcon = extractResourceIconIfNeeded("icons/app_icon_32.png", "app_icon_32.png")
            val shortcutIco = extractResourceIconIfNeeded("icons/app_icon.ico", "app_icon.ico")
            val exeTarget = Paths.get(resolveLaunchExecutable())

            // Register HKCU AppUserModelId metadata so Windows displays AdzanNotif title & icon.
            val regKey = "Software\\Classes\\AppUserModelId\\$appId"
            Advapi32Util.registryCreateKey(WinReg.HKEY_CURRENT_USER, regKey)
            Advapi32Util.registrySetStringValue(WinReg.HKEY_CURRENT_USER, regKey, "DisplayName", "AdzanNotif Desktop")
            if (toastPngIcon != null) {
                Advapi32Util.registrySetStringValue(
                    WinReg.HKEY_CURRENT_USER,
                    regKey,
                    "IconUri",
                    toastPngIcon.toAbsolutePath().toString(),
                )
            }

            // Reconcile Start Menu shortcut icon & AUMID without clobbering installed shortcuts during dev/build runs.
            val startMenuDir = Paths.get(
                System.getenv("APPDATA") ?: Paths.get(System.getProperty("user.home"), "AppData", "Roaming").toString(),
                "Microsoft",
                "Windows",
                "Start Menu",
                "Programs",
            )
            val fallbackIcon = shortcutIco ?: toastPngIcon ?: exeTarget
            val plan = WindowsShortcutPolicy.resolvePlan(
                startMenuProgramsDir = startMenuDir,
                launchExecutable = exeTarget,
                fallbackIconPath = fallbackIcon,
            )
            plan.legacyDuplicateToDelete?.let { runCatching { Files.deleteIfExists(it) } }
            val shortcutToUpdate = plan.shortcutToUpdate
            if (shortcutToUpdate != null) {
                Files.createDirectories(shortcutToUpdate.parent)
                configureShortcutWithAumid(
                    shortcutPath = shortcutToUpdate.toAbsolutePath().toString(),
                    targetPath = plan.targetExecutable?.toAbsolutePath()?.toString(),
                    appUserModelId = appId,
                    iconPath = plan.iconPath.toAbsolutePath().toString(),
                )
            }
            registered = true
        }
    }

    override fun sendNotification(
        id: String,
        title: String,
        body: String,
        isAlarm: Boolean,
    ): NotificationDispatchResult {
        ensureRegistered()
        val xml = WindowsToastXml.build(title, body, isAlarm)
        val xmlBase64 = Base64.getEncoder().encodeToString(xml.toByteArray(Charsets.UTF_8))
        val script = """
            ${'$'}ErrorActionPreference = 'Stop'
            ${'$'}xmlStr = [System.Text.Encoding]::UTF8.GetString([System.Convert]::FromBase64String('$xmlBase64'))
            [Windows.UI.Notifications.ToastNotificationManager, Windows.UI.Notifications, ContentType = WindowsRuntime] | Out-Null
            [Windows.Data.Xml.Dom.XmlDocument, Windows.Data.Xml.Dom.XmlDocument, ContentType = WindowsRuntime] | Out-Null
            ${'$'}doc = New-Object Windows.Data.Xml.Dom.XmlDocument
            ${'$'}doc.LoadXml(${'$'}xmlStr)
            ${'$'}toast = [Windows.UI.Notifications.ToastNotification]::new(${'$'}doc)
            [Windows.UI.Notifications.ToastNotificationManager]::CreateToastNotifier('$appId').Show(${'$'}toast)
            Write-Output 'WINRT_TOAST_SHOWN'
        """.trimIndent()

        val result = WindowsPowerShellRunner.runEncoded(script)
        if (result.isSuccess) {
            return NotificationDispatchResult.Delivered("Windows WinRT Toast ($appId)")
        }

        val errMsg = result.exceptionOrNull()?.message ?: "WinRT toast failed"
        if (trayFallback != null && trayFallback.invoke(title, body)) {
            return NotificationDispatchResult.Delivered("Windows Tray Balloon Fallback (WinRT failed: $errMsg)")
        }
        return NotificationDispatchResult.Failed(errMsg)
    }

    override fun backendName(): String = "Windows WinRT Toast ($appId)"

    private fun extractResourceIconIfNeeded(resourcePath: String, fileName: String): Path? = runCatching {
        val target = DesktopPreferencesStore.defaultDataDir().resolve(fileName)
        Files.createDirectories(target.parent)
        val stream = Thread.currentThread().contextClassLoader.getResourceAsStream(resourcePath)
            ?: return@runCatching null
        stream.use { Files.copy(it, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING) }
        target
    }.getOrNull()

    private fun resolveLaunchExecutable(): String {
        val currentCmd = ProcessHandle.current().info().command().orElse(null)
        if (!currentCmd.isNullOrBlank() && Files.exists(Paths.get(currentCmd))) {
            return currentCmd
        }
        return Paths.get(System.getProperty("java.home"), "bin", "javaw.exe").toString()
    }

    private fun configureShortcutWithAumid(
        shortcutPath: String,
        targetPath: String?,
        appUserModelId: String,
        iconPath: String,
    ) {
        val psShortcut = shortcutPath.replace("'", "''")
        val psTarget = targetPath?.replace("'", "''").orEmpty()
        val psWorkDir = targetPath?.let { Paths.get(it).parent?.toAbsolutePath()?.toString() }?.replace("'", "''").orEmpty()
        val psIcon = iconPath.replace("'", "''")
        val psAumid = appUserModelId.replace("'", "''")
        val script = """
            ${'$'}ErrorActionPreference = 'Stop'
            ${'$'}shell = New-Object -ComObject WScript.Shell
            ${'$'}lnk = ${'$'}shell.CreateShortcut('$psShortcut')
            ${'$'}modified = ${'$'}false
            if (-not [string]::IsNullOrWhiteSpace('$psTarget')) {
                if (${'$'}lnk.TargetPath -ne '$psTarget') { ${'$'}lnk.TargetPath = '$psTarget'; ${'$'}modified = ${'$'}true }
                if (-not [string]::IsNullOrWhiteSpace('$psWorkDir') -and ${'$'}lnk.WorkingDirectory -ne '$psWorkDir') {
                    ${'$'}lnk.WorkingDirectory = '$psWorkDir'
                    ${'$'}modified = ${'$'}true
                }
            } elseif ([string]::IsNullOrWhiteSpace(${'$'}lnk.WorkingDirectory) -and -not [string]::IsNullOrWhiteSpace(${'$'}lnk.TargetPath)) {
                ${'$'}lnk.WorkingDirectory = Split-Path -Parent ${'$'}lnk.TargetPath
                ${'$'}modified = ${'$'}true
            }
            if ([string]::IsNullOrWhiteSpace(${'$'}lnk.Description)) {
                ${'$'}lnk.Description = 'AdzanNotif Desktop'
                ${'$'}modified = ${'$'}true
            }
            if ('$psIcon'.EndsWith('.ico') -or '$psIcon'.EndsWith('.exe')) {
                ${'$'}desiredIcon = '$psIcon,0'
                ${'$'}currentIconFile = (${'$'}lnk.IconLocation -split ',')[0]
                if ([string]::IsNullOrWhiteSpace(${'$'}currentIconFile) -or -not (Test-Path -LiteralPath ${'$'}currentIconFile) -or (-not [string]::IsNullOrWhiteSpace('$psTarget') -and ${'$'}lnk.IconLocation -ne ${'$'}desiredIcon)) {
                    ${'$'}lnk.IconLocation = ${'$'}desiredIcon
                    ${'$'}modified = ${'$'}true
                }
            }
            if (${'$'}modified -or -not (Test-Path -LiteralPath '$psShortcut')) { ${'$'}lnk.Save() }
            Add-Type -TypeDefinition @'
            using System;
            using System.Runtime.InteropServices;
            using System.Runtime.InteropServices.ComTypes;
            namespace AdzanNotifShortcut {
                [ComImport, Guid("00021401-0000-0000-C000-000000000046")]
                public class ShellLink {}
                [ComImport, InterfaceType(ComInterfaceType.InterfaceIsIUnknown), Guid("000214F9-0000-0000-C000-000000000046")]
                public interface IShellLinkW {
                    void GetPath([Out, MarshalAs(UnmanagedType.LPWStr)] System.Text.StringBuilder pszFile, int cchMaxPath, IntPtr pfd, uint fFlags);
                    void GetIDList(out IntPtr ppidl);
                    void SetIDList(IntPtr pidl);
                    void GetDescription([Out, MarshalAs(UnmanagedType.LPWStr)] System.Text.StringBuilder pszName, int cchMaxName);
                    void SetDescription([MarshalAs(UnmanagedType.LPWStr)] string pszName);
                    void GetWorkingDirectory([Out, MarshalAs(UnmanagedType.LPWStr)] System.Text.StringBuilder pszDir, int cchMaxPath);
                    void SetWorkingDirectory([MarshalAs(UnmanagedType.LPWStr)] string pszDir);
                    void GetArguments([Out, MarshalAs(UnmanagedType.LPWStr)] System.Text.StringBuilder pszArgs, int cchMaxPath);
                    void SetArguments([MarshalAs(UnmanagedType.LPWStr)] string pszArgs);
                    void GetHotkey(out short pwHotkey);
                    void SetHotkey(short wHotkey);
                    void GetShowCmd(out int piShowCmd);
                    void SetShowCmd(int iShowCmd);
                    void GetIconLocation([Out, MarshalAs(UnmanagedType.LPWStr)] System.Text.StringBuilder pszIconPath, int cchIconPath, out int piIcon);
                    void SetIconLocation([MarshalAs(UnmanagedType.LPWStr)] string pszIconPath, int iIcon);
                    void SetRelativePath([MarshalAs(UnmanagedType.LPWStr)] string pszPathRel, uint dwReserved);
                    void Resolve(IntPtr hwnd, uint fFlags);
                    void SetPath([MarshalAs(UnmanagedType.LPWStr)] string pszFile);
                }
                [ComImport, InterfaceType(ComInterfaceType.InterfaceIsIUnknown), Guid("886D8EEB-8CF2-4446-8D02-CDBA1DBDCF99")]
                public interface IPropertyStore {
                    void GetCount(out uint cProps);
                    void GetAt(uint iProp, out PROPERTYKEY pkey);
                    void GetValue(ref PROPERTYKEY key, out PROPVARIANT pv);
                    void SetValue(ref PROPERTYKEY key, ref PROPVARIANT pv);
                    void Commit();
                }
                [StructLayout(LayoutKind.Sequential, Pack = 4)]
                public struct PROPERTYKEY {
                    public Guid fmtid;
                    public uint pid;
                }
                [StructLayout(LayoutKind.Explicit)]
                public struct PROPVARIANT {
                    [FieldOffset(0)] public ushort vt;
                    [FieldOffset(8)] public IntPtr pwszVal;
                }
                public static class Helper {
                    [DllImport("ole32.dll")] static extern int PropVariantClear(ref PROPVARIANT pvar);
                    [DllImport("shell32.dll")] static extern void SHChangeNotify(uint wEventId, uint uFlags, IntPtr dwItem1, IntPtr dwItem2);
                    public static void SetAumid(string lnkPath, string aumid) {
                        var link = (IShellLinkW)new ShellLink();
                        ((IPersistFile)link).Load(lnkPath, 2);
                        var store = (IPropertyStore)link;
                        var key = new PROPERTYKEY { fmtid = new Guid("9F4C2855-9F79-4B39-A8D0-E1D42DE1D5F3"), pid = 5 };
                        var pv = new PROPVARIANT { vt = 31, pwszVal = Marshal.StringToCoTaskMemUni(aumid) };
                        store.SetValue(ref key, ref pv);
                        store.Commit();
                        PropVariantClear(ref pv);
                        ((IPersistFile)link).Save(lnkPath, true);
                        SHChangeNotify(0x08000000, 0x0000, IntPtr.Zero, IntPtr.Zero);
                    }
                }
            }
'@
            [AdzanNotifShortcut.Helper]::SetAumid('$psShortcut', '$psAumid')
        """.trimIndent()
        WindowsPowerShellRunner.runEncoded(script).getOrThrow()
    }

    companion object {
        const val APP_ID = "AdzanNotif.Desktop"
    }
}

internal object WindowsPowerShellRunner {
    fun runEncoded(script: String, timeoutSeconds: Long = 20L): Result<String> = runCatching {
        val encoded = Base64.getEncoder().encodeToString(script.toByteArray(Charsets.UTF_16LE))
        val process = ProcessBuilder(
            "powershell.exe",
            "-NoProfile",
            "-NonInteractive",
            "-WindowStyle",
            "Hidden",
            "-ExecutionPolicy",
            "Bypass",
            "-EncodedCommand",
            encoded,
        ).redirectErrorStream(true).start()
        val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
        if (!finished) {
            process.destroyForcibly()
            throw IllegalStateException("PowerShell command timed out after ${timeoutSeconds}s")
        }
        val output = process.inputStream.bufferedReader().readText().trim()
        val exitCode = process.exitValue()
        if (exitCode != 0) {
            throw IllegalStateException("PowerShell exit=$exitCode: $output")
        }
        output
    }
}

class WindowsLocationProvider : DesktopLocationProvider {
    override fun detectCurrentLocation(timeoutSeconds: Long): DesktopGeolocationResult {
        val waitMs = (timeoutSeconds.coerceIn(3L, 25L) * 1000L).toInt()
        val script = """
            ${'$'}ErrorActionPreference = 'Stop'
            try {
                Add-Type -AssemblyName System.Runtime.WindowsRuntime
                ${'$'}asTaskGeneric = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { ${'$'}_.Name -eq 'AsTask' -and ${'$'}_.GetParameters().Count -eq 1 -and ${'$'}_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
                ${'$'}null = [Windows.Devices.Geolocation.Geolocator, Windows.Devices.Geolocation, ContentType = WindowsRuntime]
                ${'$'}accType = [Windows.Devices.Geolocation.GeolocationAccessStatus, Windows.Devices.Geolocation, ContentType = WindowsRuntime]
                ${'$'}reqOp = [Windows.Devices.Geolocation.Geolocator]::RequestAccessAsync()
                ${'$'}accTask = ${'$'}asTaskGeneric.MakeGenericMethod(${'$'}accType).Invoke(${'$'}null, @(${'$'}reqOp))
                [void]${'$'}accTask.Wait(4000)
                ${'$'}acc = ${'$'}accTask.Result.ToString()
                if (${'$'}acc -eq 'Denied') {
                    Write-Output 'ADZAN_GEO:DENIED'
                    exit 0
                }
                ${'$'}geo = New-Object Windows.Devices.Geolocation.Geolocator
                if (${'$'}acc -ne 'Allowed') {
                    Write-Output ('ADZAN_GEO:UNAVAILABLE|' + ${'$'}acc)
                    exit 0
                }
                ${'$'}posOp = ${'$'}geo.GetGeopositionAsync()
                ${'$'}posType = [Windows.Devices.Geolocation.Geoposition, Windows.Devices.Geolocation, ContentType = WindowsRuntime]
                ${'$'}posTask = ${'$'}asTaskGeneric.MakeGenericMethod(${'$'}posType).Invoke(${'$'}null, @(${'$'}posOp))
                if (${'$'}posTask.Wait($waitMs)) {
                    ${'$'}c = ${'$'}posTask.Result.Coordinate
                    ${'$'}lat = [System.Convert]::ToString(${'$'}c.Point.Position.Latitude, [System.Globalization.CultureInfo]::InvariantCulture)
                    ${'$'}lon = [System.Convert]::ToString(${'$'}c.Point.Position.Longitude, [System.Globalization.CultureInfo]::InvariantCulture)
                    ${'$'}accM = [System.Convert]::ToString(${'$'}c.Accuracy, [System.Globalization.CultureInfo]::InvariantCulture)
                    Write-Output ("ADZAN_GEO:OK|{0}|{1}|{2}|{3}" -f ${'$'}lat, ${'$'}lon, ${'$'}accM, ${'$'}c.PositionSource)
                } else {
                    if (${'$'}geo.LocationStatus.ToString() -eq 'Disabled') {
                        Write-Output 'ADZAN_GEO:DENIED'
                    } else {
                        Write-Output 'ADZAN_GEO:TIMEOUT'
                    }
                }
            } catch {
                Write-Output ('ADZAN_GEO:UNAVAILABLE|' + (${'$'}_.Exception.Message -replace '[\r\n]+', ' '))
            }
        """.trimIndent()

        val result = WindowsPowerShellRunner.runEncoded(script, timeoutSeconds = timeoutSeconds + 6L)
        return result.fold(
            onSuccess = { parseGeolocationOutput(it) },
            onFailure = { err ->
                if (err.message?.contains("timed out") == true) {
                    DesktopGeolocationResult.TimedOut
                } else {
                    DesktopGeolocationResult.Unavailable(err.message ?: "Unable to query Windows Location Services.")
                }
            },
        )
    }

    override fun openOsLocationSettings(): Boolean = runCatching {
        ProcessBuilder("explorer.exe", "ms-settings:privacy-location").start()
        true
    }.getOrDefault(false)

    companion object {
        private const val DEFAULT_DENIED_GUIDANCE =
            "Location access is turned off in Windows. Open Settings -> Privacy & security -> Location and enable Location services, or search on the map instead."

        fun parseGeolocationOutput(raw: String): DesktopGeolocationResult {
            val marker = raw.lineSequence()
                .map { it.trim() }
                .firstOrNull { it.startsWith("ADZAN_GEO:") }
                ?: return DesktopGeolocationResult.Unavailable(
                    raw.ifBlank { "No response from Windows Location Services." },
                )

            val payload = marker.removePrefix("ADZAN_GEO:")
            val parts = payload.split("|")
            return when (parts.firstOrNull()) {
                "OK" -> {
                    val lat = parts.getOrNull(1)?.toDoubleOrNull()
                    val lon = parts.getOrNull(2)?.toDoubleOrNull()
                    val acc = parts.getOrNull(3)?.toDoubleOrNull()
                    val src = parts.getOrNull(4)?.takeIf { it.isNotBlank() } ?: "Windows Location"
                    if (lat != null && lon != null && lat in -90.0..90.0 && lon in -180.0..180.0) {
                        DesktopGeolocationResult.Success(lat, lon, acc, src)
                    } else {
                        DesktopGeolocationResult.Unavailable("Received invalid coordinates from Windows Location.")
                    }
                }
                "DENIED" -> DesktopGeolocationResult.PermissionDenied(DEFAULT_DENIED_GUIDANCE)
                "TIMEOUT" -> DesktopGeolocationResult.TimedOut
                "UNAVAILABLE" -> DesktopGeolocationResult.Unavailable(
                    parts.drop(1).joinToString("|").ifBlank { "Windows location sensor unavailable." },
                )
                else -> DesktopGeolocationResult.Unavailable("Unexpected location response: $payload")
            }
        }
    }
}

class WindowsAutostart : DesktopAutostart {
    private val runKey = "Software\\Microsoft\\Windows\\CurrentVersion\\Run"
    private val valueName = "AdzanNotifDesktop"

    override fun isEnabled(): Boolean = runCatching {
        Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, runKey, valueName)
    }.getOrDefault(false)

    override fun setEnabled(enabled: Boolean): Result<Unit> = runCatching {
        if (enabled) {
            val exe = ProcessHandle.current().info().command().orElse(null)
                ?: throw IllegalStateException("Unable to resolve executable path for startup registration")
            Advapi32Util.registrySetStringValue(
                WinReg.HKEY_CURRENT_USER,
                runKey,
                valueName,
                "\"$exe\"",
            )
        } else if (Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, runKey, valueName)) {
            Advapi32Util.registryDeleteValue(WinReg.HKEY_CURRENT_USER, runKey, valueName)
        }
    }
}

/**
 * Listens for Win32 WM_POWERBROADCAST (resume from sleep/hibernate) and WM_TIMECHANGE
 * via a hidden message-only window, backed by a lightweight 60-second monotonic clock
 * jump check so clock/timezone shifts always trigger schedule reconciliation.
 */
class WindowsSystemEventMonitor : DesktopSystemEventMonitor {
    private val running = AtomicBoolean(false)
    @Volatile
    private var hwnd: HWND? = null
    private var jumpChecker: ScheduledExecutorService? = null

    override fun start(onSystemEvent: (String) -> Unit) {
        if (!running.compareAndSet(false, true)) return

        thread(isDaemon = true, name = "win32-power-time-monitor") {
            runCatching {
                val hInst = Kernel32.INSTANCE.GetModuleHandle(null)
                val className = "AdzanNotifMessageWindowClass_${System.identityHashCode(this)}"
                val proc = WindowProc { hWnd, uMsg, wParam, lParam ->
                    when (uMsg) {
                        WM_POWERBROADCAST -> {
                            val eventCode = wParam.toInt()
                            if (eventCode == PBT_APMRESUMEAUTOMATIC || eventCode == PBT_APMRESUMESUSPEND) {
                                onSystemEvent("Windows power resume ($eventCode)")
                            }
                            LRESULT(1)
                        }
                        WM_TIMECHANGE -> {
                            onSystemEvent("Windows time/timezone change")
                            LRESULT(0)
                        }
                        WinUser.WM_DESTROY -> {
                            User32.INSTANCE.PostQuitMessage(0)
                            LRESULT(0)
                        }
                        else -> User32.INSTANCE.DefWindowProc(hWnd, uMsg, wParam, lParam)
                    }
                }
                val wc = WNDCLASSEX().apply {
                    cbSize = size()
                    lpfnWndProc = proc
                    hInstance = hInst
                    lpszClassName = className
                }
                User32.INSTANCE.RegisterClassEx(wc)
                val created = User32.INSTANCE.CreateWindowEx(
                    0,
                    className,
                    "AdzanNotifMonitor",
                    0,
                    0,
                    0,
                    0,
                    0,
                    HWND(com.sun.jna.Pointer.createConstant(-3L)), // HWND_MESSAGE
                    null,
                    hInst,
                    null,
                )
                hwnd = created
                val msg = MSG()
                while (running.get() && User32.INSTANCE.GetMessage(msg, null, 0, 0) > 0) {
                    User32.INSTANCE.TranslateMessage(msg)
                    User32.INSTANCE.DispatchMessage(msg)
                }
                User32.INSTANCE.UnregisterClass(className, hInst)
            }
        }

        val checker = Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "clock-jump-check").apply { isDaemon = true }
        }
        jumpChecker = checker
        var lastWall = System.currentTimeMillis()
        var lastMono = System.nanoTime()
        checker.scheduleAtFixedRate({
            if (!running.get()) return@scheduleAtFixedRate
            val nowWall = System.currentTimeMillis()
            val nowMono = System.nanoTime()
            val wallDelta = nowWall - lastWall
            val monoDelta = (nowMono - lastMono) / 1_000_000L
            lastWall = nowWall
            lastMono = nowMono
            if (kotlin.math.abs(wallDelta - monoDelta) > 90_000L) {
                onSystemEvent("System clock jump detected")
            }
        }, 60, 60, TimeUnit.SECONDS)
    }

    override fun stop() {
        running.set(false)
        jumpChecker?.shutdownNow()
        jumpChecker = null
        hwnd?.let { handle ->
            runCatching {
                User32.INSTANCE.PostMessage(handle, WinUser.WM_CLOSE, WPARAM(0), LPARAM(0))
            }
        }
        hwnd = null
    }

    private companion object {
        const val WM_TIMECHANGE = 0x001E
        const val WM_POWERBROADCAST = 0x0218
        const val PBT_APMRESUMESUSPEND = 0x0007
        const val PBT_APMRESUMEAUTOMATIC = 0x0012
    }
}
