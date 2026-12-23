package com.syndicatian.stundenblume.ui

/**
 * Reusable secret-trigger detector (default: 7 taps within 3 seconds on the Stundenblume title).
 * Designed as a standalone class so you can easily swap the trigger gesture/threshold later.
 */
class HiddenTriggerDetector(
    private val requiredTaps: Int = 7,
    private val windowMs: Long = 3_000L,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private val tapTimestamps = ArrayDeque<Long>()

    /**
     * Records a tap and returns true on the tap that completes the secret trigger sequence.
     */
    fun recordTap(): Boolean {
        val now = clockMs()
        while (tapTimestamps.isNotEmpty() && (now - tapTimestamps.first()) > windowMs) {
            tapTimestamps.removeFirst()
        }
        tapTimestamps.addLast(now)
        if (tapTimestamps.size >= requiredTaps) {
            tapTimestamps.clear()
            return true
        }
        return false
    }

    fun reset() {
        tapTimestamps.clear()
    }
}
