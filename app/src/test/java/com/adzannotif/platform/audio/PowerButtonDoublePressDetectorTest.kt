package com.adzannotif.platform.audio

import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PowerButtonDoublePressDetectorTest {

    @Test
    fun testValidDoublePressSequence() {
        val detector = PowerButtonDoublePressDetector(minIntervalMs = 150L, maxIntervalMs = 1500L)

        // First click (e.g. Screen OFF)
        val firstResult = detector.registerScreenToggle(1000L)
        assertFalse(firstResult, "First press should not trigger dismissal")

        // Second click within 500ms (e.g. Screen ON)
        val secondResult = detector.registerScreenToggle(1500L)
        assertTrue(secondResult, "Second press within 500ms should trigger dismissal")

        // Third click after sequence is completed should act as a new first click
        val thirdResult = detector.registerScreenToggle(2200L)
        assertFalse(thirdResult, "Third press should start a new sequence")
    }

    @Test
    fun testJitterDebounceIgnored() {
        val detector = PowerButtonDoublePressDetector(minIntervalMs = 150L, maxIntervalMs = 1500L)

        // First click
        detector.registerScreenToggle(1000L)

        // Rapid jitter event at 50ms diff (< 150ms)
        val jitterResult = detector.registerScreenToggle(1050L)
        assertFalse(jitterResult, "Jitter event (<150ms) should be ignored")

        // Valid second click at 600ms diff from original first click
        val validSecondResult = detector.registerScreenToggle(1600L)
        assertTrue(validSecondResult, "Valid second click should still trigger")
    }

    @Test
    fun testTimeoutExpiresSequence() {
        val detector = PowerButtonDoublePressDetector(minIntervalMs = 150L, maxIntervalMs = 1500L)

        // First click
        detector.registerScreenToggle(1000L)

        // Second click after 2000ms (> 1500ms timeout)
        val expiredResult = detector.registerScreenToggle(3000L)
        assertFalse(expiredResult, "Press after timeout should not trigger, should start new sequence")

        // Follow-up click 400ms later from new initial click
        val followUpResult = detector.registerScreenToggle(3400L)
        assertTrue(followUpResult, "Subsequent press within timeout should trigger dismissal")
    }

    @Test
    fun testExplicitReset() {
        val detector = PowerButtonDoublePressDetector()

        detector.registerScreenToggle(1000L)
        detector.reset()

        // After reset, click at 1400L should be considered a first click
        val afterResetResult = detector.registerScreenToggle(1400L)
        assertFalse(afterResetResult, "First press after reset should not trigger dismissal")
    }

    @Test
    fun testStopAndDismissBroadcastActionsAreDistinct() {
        val stopAction = com.adzannotif.platform.receiver.StopAdhanReceiver.ACTION_STOP_ADHAN
        val dismissedAction = com.adzannotif.platform.receiver.StopAdhanReceiver.ACTION_ADHAN_DISMISSED
        assertTrue(stopAction != dismissedAction)
    }
}
