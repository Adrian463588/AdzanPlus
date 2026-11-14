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
}
