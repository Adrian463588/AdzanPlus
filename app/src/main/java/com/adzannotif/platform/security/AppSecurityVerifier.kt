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
        private const val TCP_LISTEN_STATE_HEX = "0A"
        private val FRIDA_PORTS = setOf(27042, 27043)

        // Sensitive indicator patterns stored XOR-masked to prevent plaintext DEX extraction
        private val KNOWN_SU_PATHS_MASKED = listOf(
            byteArrayOf(0x75, 0x28, 0x21, 0x2A, 0x2A, 0x3A, 0x31, 0x72, 0x33, 0x23, 0x20, 0x7E, 0x05, 0x22, 0x24, 0x30, 0x38, 0x3E, 0x3B, 0x2C, 0x3C, 0x61, 0x2D, 0x3D, 0x29),
            byteArrayOf(0x75, 0x28, 0x3A, 0x30, 0x30, 0x70, 0x2F, 0x28),
            byteArrayOf(0x75, 0x28, 0x21, 0x2A, 0x2A, 0x3A, 0x31, 0x72, 0x30, 0x3A, 0x3E, 0x7E, 0x25, 0x22),
            byteArrayOf(0x75, 0x28, 0x21, 0x2A, 0x2A, 0x3A, 0x31, 0x72, 0x2A, 0x31, 0x39, 0x3F, 0x79, 0x24, 0x21),
            byteArrayOf(0x75, 0x3F, 0x39, 0x2D, 0x3F, 0x70, 0x30, 0x32, 0x31, 0x32, 0x3C, 0x7E, 0x2E, 0x35, 0x3D, 0x3B, 0x65, 0x38, 0x3D),
            byteArrayOf(0x75, 0x3F, 0x39, 0x2D, 0x3F, 0x70, 0x30, 0x32, 0x31, 0x32, 0x3C, 0x7E, 0x34, 0x3E, 0x3A, 0x7A, 0x39, 0x3E),
            byteArrayOf(0x75, 0x28, 0x21, 0x2A, 0x2A, 0x3A, 0x31, 0x72, 0x21, 0x37, 0x7F, 0x29, 0x34, 0x3E, 0x3A, 0x7A, 0x39, 0x3E),
            byteArrayOf(0x75, 0x28, 0x21, 0x2A, 0x2A, 0x3A, 0x31, 0x72, 0x30, 0x3A, 0x3E, 0x7E, 0x30, 0x36, 0x3D, 0x39, 0x39, 0x2A, 0x2E, 0x2C, 0x61, 0x3C, 0x39),
            byteArrayOf(0x75, 0x3F, 0x39, 0x2D, 0x3F, 0x70, 0x30, 0x32, 0x31, 0x32, 0x3C, 0x7E, 0x25, 0x22),
            byteArrayOf(0x75, 0x28, 0x2D, 0x76, 0x3C, 0x36, 0x32, 0x72, 0x21, 0x26),
        )

        private val HOOKING_LIBRARIES_MASKED = listOf(
            byteArrayOf(0x3C, 0x29, 0x31, 0x3D, 0x3F),
            byteArrayOf(0x22, 0x2B, 0x37, 0x2A, 0x3B, 0x3B),
            byteArrayOf(0x29, 0x2E, 0x3A, 0x2A, 0x2A, 0x2D, 0x3D, 0x29, 0x37),
            byteArrayOf(0x39, 0x22, 0x3C, 0x30, 0x3F),
            byteArrayOf(0x36, 0x32, 0x3A, 0x3E, 0x3F, 0x3B, 0x3B, 0x38, 0x26, 0x7D, 0x23, 0x3E),
        )

        private val TRACER_PID_MASKED = byteArrayOf(0x0E, 0x29, 0x39, 0x3A, 0x3B, 0x2D, 0x0C, 0x34, 0x36, 0x69)
        private val PROC_SELF_STATUS_MASKED = byteArrayOf(0x75, 0x2B, 0x2A, 0x36, 0x3D, 0x70, 0x2F, 0x38, 0x3E, 0x35, 0x7F, 0x22, 0x22, 0x36, 0x20, 0x20, 0x39)
        private val PROC_SELF_MAPS_MASKED = byteArrayOf(0x75, 0x2B, 0x2A, 0x36, 0x3D, 0x70, 0x2F, 0x38, 0x3E, 0x35, 0x7F, 0x3C, 0x37, 0x27, 0x27)
        private val PROC_NET_TCP_MASKED = byteArrayOf(0x75, 0x2B, 0x2A, 0x36, 0x3D, 0x70, 0x32, 0x38, 0x26, 0x7C, 0x24, 0x32, 0x26)
        private val PROC_NET_TCP6_MASKED = byteArrayOf(0x75, 0x2B, 0x2A, 0x36, 0x3D, 0x70, 0x32, 0x38, 0x26, 0x7C, 0x24, 0x32, 0x26, 0x61)

        private val LOOPBACK_OR_WILDCARD_HEX_ADDRS = setOf(
            "0100007F",
            "00000000",
            "00000000000000000000000001000000",
            "00000000000000000000000000000000",
            "0000000000000000FFFF00000100007F",
        )

        internal fun resolvedKnownSuPaths(): List<String> =
            KNOWN_SU_PATHS_MASKED.map { StringObfuscator.deobfuscate(it) }

        internal fun resolvedHookingLibraries(): List<String> =
            HOOKING_LIBRARIES_MASKED.map { StringObfuscator.deobfuscate(it) }

        internal fun resolvedTracerPidPrefix(): String =
            StringObfuscator.deobfuscate(TRACER_PID_MASKED)

        /**
         * Parses `/proc/net/tcp` or `/proc/net/tcp6` socket tables to detect listening
         * instrumentation ports without opening sockets or requiring INTERNET permission.
         */
        internal fun hasListeningPortInProcNet(
            procNetContent: String,
            targetPorts: Set<Int> = FRIDA_PORTS,
        ): Boolean {
            return procNetContent.lineSequence().any { rawLine ->
                val tokens = rawLine.trim().split(Regex("\\s+"))
                if (tokens.size < 4) return@any false
                val localAddress = tokens[1]
                val socketState = tokens[3]
                if (!socketState.equals(TCP_LISTEN_STATE_HEX, ignoreCase = true)) return@any false

                val separatorIndex = localAddress.indexOf(':')
                if (separatorIndex <= 0 || separatorIndex == localAddress.lastIndex) return@any false
                val hostHex = localAddress.substring(0, separatorIndex).uppercase()
                val portHex = localAddress.substring(separatorIndex + 1)
                val port = portHex.toIntOrNull(16) ?: return@any false
                port in targetPorts && hostHex in LOOPBACK_OR_WILDCARD_HEX_ADDRS
            }
        }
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
            val statusFile = File(StringObfuscator.deobfuscate(PROC_SELF_STATUS_MASKED))
            if (!statusFile.exists() || !statusFile.canRead()) return false

            val prefix = resolvedTracerPidPrefix()
            BufferedReader(FileReader(statusFile)).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    if (line?.startsWith(prefix) == true) {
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

        for (path in resolvedKnownSuPaths()) {
            if (File(path).exists()) {
                return true
            }
        }

        return false
    }

    /**
     * Inspects /proc/self/maps and checks local listening Frida socket tables to detect
     * dynamic instrumentation libraries (Frida, Xposed, Substrate) without requiring network access.
     */
    fun isHookingArtifactPresent(): Boolean {
        if (isFridaPortListening()) return true

        return try {
            val mapsFile = File(StringObfuscator.deobfuscate(PROC_SELF_MAPS_MASKED))
            if (!mapsFile.exists() || !mapsFile.canRead()) return false

            val indicators = resolvedHookingLibraries()
            BufferedReader(FileReader(mapsFile)).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val lower = line?.lowercase() ?: ""
                    if (indicators.any { lower.contains(it) }) {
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
     * Checks local `/proc/net/tcp` and `/proc/net/tcp6` socket tables for active Frida listeners (27042, 27043).
     * Operates completely offline without requiring the INTERNET permission or blocking main-thread sockets.
     */
    fun isFridaPortListening(): Boolean {
        val procFiles = listOf(
            StringObfuscator.deobfuscate(PROC_NET_TCP_MASKED),
            StringObfuscator.deobfuscate(PROC_NET_TCP6_MASKED),
        )
        return procFiles.any { path ->
            runCatching {
                val file = File(path)
                file.exists() && file.canRead() && hasListeningPortInProcNet(file.readText())
            }.getOrDefault(false)
        }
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
