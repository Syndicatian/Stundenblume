package com.syndicatian.stundenblume.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HiddenTriggerDetectorTest {

    @Test
    fun triggersOnSeventhTapWithinWindow() {
        var now = 1_000L
        val detector = HiddenTriggerDetector(requiredTaps = 7, windowMs = 3_000L) { now }

        repeat(6) {
            assertFalse(detector.recordTap())
            now += 200L
        }
        assertTrue(detector.recordTap())
        // Resets after triggering
        assertFalse(detector.recordTap())
    }

    @Test
    fun expiresOldTapsOutsideWindow() {
        var now = 1_000L
        val detector = HiddenTriggerDetector(requiredTaps = 3, windowMs = 1_000L) { now }

        assertFalse(detector.recordTap())
        now += 600L
        assertFalse(detector.recordTap())
        now += 600L // First tap is now 1200ms old -> dropped
        assertFalse(detector.recordTap())
        now += 100L
        assertTrue(detector.recordTap())
    }
}
