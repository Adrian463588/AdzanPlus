package com.adzannotif.platform.security

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppSecurityVerifierTest {

    private val securityVerifier = AppSecurityVerifier()

    @Test
    fun testSecurityReportEvaluation_cleanState() {
        val report = SecurityReport(
            isSignatureValid = true,
            isDebuggerAttached = false,
            isDebuggableBuild = false,
            isTracerPidAttached = false,
            isRootDetected = false,
            isHookingFrameworkDetected = false,
        )
        assertFalse(report.isCompromised)
    }

    @Test
    fun testSecurityReportEvaluation_compromisedStates() {
        val signatureCompromised = SecurityReport(
            isSignatureValid = false,
            isDebuggerAttached = false,
            isDebuggableBuild = false,
            isTracerPidAttached = false,
            isRootDetected = false,
            isHookingFrameworkDetected = false,
        )
        assertTrue(signatureCompromised.isCompromised)

        val debuggerCompromised = SecurityReport(
            isSignatureValid = true,
            isDebuggerAttached = true,
            isDebuggableBuild = false,
            isTracerPidAttached = false,
            isRootDetected = false,
            isHookingFrameworkDetected = false,
        )
        assertTrue(debuggerCompromised.isCompromised)

        val rootCompromised = SecurityReport(
            isSignatureValid = true,
            isDebuggerAttached = false,
            isDebuggableBuild = false,
            isTracerPidAttached = false,
            isRootDetected = true,
            isHookingFrameworkDetected = false,
        )
        assertTrue(rootCompromised.isCompromised)

        val tracerCompromised = SecurityReport(
            isSignatureValid = true,
            isDebuggerAttached = false,
            isDebuggableBuild = false,
            isTracerPidAttached = true,
            isRootDetected = false,
            isHookingFrameworkDetected = false,
        )
        assertTrue(tracerCompromised.isCompromised)

        val hookCompromised = SecurityReport(
            isSignatureValid = true,
            isDebuggerAttached = false,
            isDebuggableBuild = false,
            isTracerPidAttached = false,
            isRootDetected = false,
            isHookingFrameworkDetected = true,
        )
        assertTrue(hookCompromised.isCompromised)
    }

    @Test
    fun testTracerPidCheck_gracefulExecution() {
        // Must execute cleanly without unhandled exceptions on JVM test environment
        val isTraced = securityVerifier.isTracerPidAttached()
        // In JVM test environment, /proc/self/status might not exist (e.g. Windows) or have TracerPid: 0
        assertFalse(isTraced)
    }

    @Test
    fun testHookingArtifactCheck_gracefulExecution() {
        // Must execute cleanly without unhandled exceptions
        val isHooked = securityVerifier.isHookingArtifactPresent()
        assertFalse(isHooked)
    }

    @Test
    fun testProcNetFridaPortDetection_detectsListeningLoopbackAndWildcard() {
        val procNetWithFridaV4 = """
              sl  local_address rem_address   st tx_queue rx_queue tr tm->when retrnsmt   uid  timeout inode
               0: 0100007F:69A2 00000000:0000 0A 00000000:00000000 00:00000000 00000000  1000        0 12345
        """.trimIndent()
        assertTrue(AppSecurityVerifier.hasListeningPortInProcNet(procNetWithFridaV4))

        val procNetWithAltFridaWildcard = """
              sl  local_address rem_address   st tx_queue rx_queue tr tm->when retrnsmt   uid  timeout inode
               0: 00000000:69A3 00000000:0000 0A 00000000:00000000 00:00000000 00000000  1000        0 12346
        """.trimIndent()
        assertTrue(AppSecurityVerifier.hasListeningPortInProcNet(procNetWithAltFridaWildcard))

        val procNetWithFridaV6Loopback = """
              sl  local_address                         remote_address                        st
               0: 00000000000000000000000001000000:69A2 00000000000000000000000000000000:0000 0A
        """.trimIndent()
        assertTrue(AppSecurityVerifier.hasListeningPortInProcNet(procNetWithFridaV6Loopback))
    }

    @Test
    fun testProcNetFridaPortDetection_ignoresNonListeningAndOtherPorts() {
        val procNetNonListening = """
              sl  local_address rem_address   st tx_queue rx_queue tr tm->when retrnsmt   uid  timeout inode
               0: 0100007F:69A2 0100007F:9999 06 00000000:00000000 00:00000000 00000000  1000        0 12345
               1: 0100007F:1F90 00000000:0000 0A 00000000:00000000 00:00000000 00000000  1000        0 12346
        """.trimIndent()
        assertFalse(AppSecurityVerifier.hasListeningPortInProcNet(procNetNonListening))
    }

    @Test
    fun testObfuscatedSecurityIndicatorsDecodeAccurately() {
        val hooks = AppSecurityVerifier.resolvedHookingLibraries()
        assertTrue("frida" in hooks)
        assertTrue("libgadget.so" in hooks)
        val suPaths = AppSecurityVerifier.resolvedKnownSuPaths()
        assertTrue("/system/xbin/su" in suPaths)
        assertEquals("TracerPid:", AppSecurityVerifier.resolvedTracerPidPrefix())
    }
}
