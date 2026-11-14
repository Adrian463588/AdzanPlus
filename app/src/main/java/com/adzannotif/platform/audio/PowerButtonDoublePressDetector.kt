package com.adzannotif.platform.audio

/**
 * Pure Kotlin detector for power button double-press events.
 * Listens to screen state toggles (SCREEN_OFF / SCREEN_ON) triggered by the hardware power button.
 * Zero Android framework dependencies for high testability and determinism.
 */
class PowerButtonDoublePressDetector(
    private val minIntervalMs: Long = 150L,
    private val maxIntervalMs: Long = 1500L,
) {
    private var lastToggleTimestampMs: Long = 0L

    /**
     * Registers a screen state toggle event at [timestampMs].
     * Returns true if this toggle completes a valid double-click sequence within [minIntervalMs]..[maxIntervalMs].
     */
    @Synchronized
    fun registerScreenToggle(timestampMs: Long): Boolean {
        if (lastToggleTimestampMs == 0L) {
            lastToggleTimestampMs = timestampMs
            return false
        }

        val diff = timestampMs - lastToggleTimestampMs

        return when {
            diff < minIntervalMs -> {
                // Ignore jitter / debounce
                false
            }
            diff in minIntervalMs..maxIntervalMs -> {
                // Valid double-press sequence detected
                lastToggleTimestampMs = 0L
                true
            }
            else -> {
                // Timeout exceeded, treat this event as the new initial click
                lastToggleTimestampMs = timestampMs
                false
            }
        }
    }

    /**
     * Resets the detector state.
     */
    @Synchronized
    fun reset() {
        lastToggleTimestampMs = 0L
    }
}
