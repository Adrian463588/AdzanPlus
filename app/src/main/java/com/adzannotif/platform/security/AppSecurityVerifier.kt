package com.adzannotif.platform.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import android.os.Process
import java.io.BufferedReader
import java.io.File
import java.io.FileReader
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Security status report containing results of on-device integrity and anti-tampering checks.
 * Aligned with OWASP MASVS-RESILIENCE for pure offline mobile applications.
 */
data class SecurityReport(
    val isSignatureValid: Boolean,
    val isDebuggerAttached: Boolean,
    val isDebuggableBuild: Boolean,
    val isTracerPidAttached: Boolean,
    val isRootDetected: Boolean,
    val isHookingFrameworkDetected: Boolean,
) {
    val isCompromised: Boolean
        get() = !isSignatureValid || isDebuggerAttached || isTracerPidAttached || isRootDetected || isHookingFrameworkDetected
}

/**
 * On-device runtime security verifier for offline anti-tampering and anti-reverse engineering.
 */
@Singleton
class AppSecurityVerifier @Inject constructor() {

    companion object {
        private const val TAG = "AppSecurityVerifier"

        private val KNOWN_SU_PATHS = listOf(
            "/system/app/Superuser.apk",
            "/sbin/su",
            "/system/bin/su",
            "/system/xbin/su",
            "/data/local/xbin/su",
            "/data/local/bin/su",
            "/system/sd/xbin/su",
            "/system/bin/failsafe/su",
            "/data/local/su",
            "/su/bin/su"
        )

        private val HOOKING_LIBRARIES = listOf(
            "frida",
            "xposed",
            "substrate",
            "cydia",
            "libgadget.so"
        )
    }

    /**
     * Executes all local security checks and returns a comprehensive report.
     */
    fun verifyIntegrity(
        context: Context,
        trustedSignaturesSha256: Set<String> = emptySet()
    ): SecurityReport {
        val signatureValid = if (trustedSignaturesSha256.isEmpty()) {
            true // If no explicit pinning supplied, pass signature verification
        } else {
            checkSignature(context, trustedSignaturesSha256)
        }

        return SecurityReport(
            isSignatureValid = signatureValid,
            isDebuggerAttached = isDebuggerConnected(),
            isDebuggableBuild = isDebuggable(context),
            isTracerPidAttached = isTracerPidAttached(),
            isRootDetected = isRootPresent(),
            isHookingFrameworkDetected = isHookingArtifactPresent()
        )
    }

    /**
     * Verifies the APK's signing certificate SHA-256 against a set of trusted certificate fingerprints.
     * Prevents APK repackaging and unauthorized re-signing.
     */
    fun checkSignature(context: Context, trustedSignaturesSha256: Set<String>): Boolean {
        return try {
            val packageManager = context.packageManager
            val packageName = context.packageName
            val currentCertificates = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val packageInfo = packageManager.getPackageInfo(
                    packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
                packageInfo.signingInfo?.apkContentsSigners
            } else {
                @Suppress("DEPRECATION")
                val packageInfo = packageManager.getPackageInfo(
                    packageName,
                    PackageManager.GET_SIGNATURES
                )
                @Suppress("DEPRECATION")
                packageInfo.signatures
            }

            if (currentCertificates.isNullOrEmpty()) return false

            val md = MessageDigest.getInstance("SHA-256")
            currentCertificates.any { cert ->
                val digest = md.digest(cert.toByteArray())
                val hexString = digest.joinToString("") { "%02x".format(it) }
                trustedSignaturesSha256.any { it.equals(hexString, ignoreCase = true) }
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Checks if an active debugger is attached via Android Debug bridge.
     */
    fun isDebuggerConnected(): Boolean {
        return Debug.isDebuggerConnected() || Debug.waitingForDebugger()
    }

    /**
     * Checks if the debuggable flag is enabled in ApplicationInfo.
     */
    fun isDebuggable(context: Context): Boolean {
        return (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    }

    /**
     * Checks /proc/self/status for TracerPid.
     * If TracerPid > 0, an external process (like gdb, lldb, or Frida ptrace) is attached to this process.
     */
    fun isTracerPidAttached(): Boolean {
        return try {
            val statusFile = File("/proc/self/status")
            if (!statusFile.exists() || !statusFile.canRead()) return false

            BufferedReader(FileReader(statusFile)).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    if (line?.startsWith("TracerPid:") == true) {
                        val pidStr = line?.substringAfter(":")?.trim()
                        val pid = pidStr?.toIntOrNull() ?: 0
                        return pid > 0
                    }
                }
            }
            false
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Detects root indicators: test-keys in build tags or presence of common su binaries.
     */
    fun isRootPresent(): Boolean {
        val buildTags = Build.TAGS
        if (buildTags != null && buildTags.contains("test-keys")) {
            return true
        }

        for (path in KNOWN_SU_PATHS) {
            if (File(path).exists()) {
                return true
            }
        }

        return false
    }

    /**
     * Inspects /proc/self/maps and checks default Frida listening ports to detect
     * loaded dynamic instrumentation libraries (Frida, Xposed, Substrate).
     */
    fun isHookingArtifactPresent(): Boolean {
        if (isFridaPortListening()) return true

        return try {
            val mapsFile = File("/proc/self/maps")
            if (!mapsFile.exists() || !mapsFile.canRead()) return false

            BufferedReader(FileReader(mapsFile)).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val lower = line?.lowercase() ?: ""
                    if (HOOKING_LIBRARIES.any { lower.contains(it) }) {
                        return true
                    }
                }
            }
            false
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Checks if a local Frida server is actively listening on standard ports (27042, 27043).
     */
    fun isFridaPortListening(): Boolean {
        for (port in listOf(27042, 27043)) {
            try {
                java.net.Socket().use { socket ->
                    socket.connect(java.net.InetSocketAddress("127.0.0.1", port), 50)
                    return true
                }
            } catch (_: Exception) {
                // Port closed or unreachable, expected on clean environments
            }
        }
        return false
    }

    /**
     * Enforces security policy in release mode.
     * If running in release mode and a critical integrity violation occurs, gracefully terminates the process.
     */
    fun enforcePolicy(context: Context, isReleaseMode: Boolean) {
        if (!isReleaseMode) return

        val report = verifyIntegrity(context)
        if (report.isDebuggerAttached || report.isTracerPidAttached || report.isHookingFrameworkDetected) {
            // Tamper detected under release mode: terminate process immediately
            Process.killProcess(Process.myPid())
            System.exit(1)
        }
    }
}
