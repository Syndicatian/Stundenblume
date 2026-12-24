package com.syndicatian.stundenblume.engine

import com.syndicatian.stundenblume.data.BlockScheduleMode
import com.syndicatian.stundenblume.data.StundenblumeSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerPolicyTest {

    @Test
    fun nothingBlockedSwitchesToCigarWhenAllTogglesOffOrServicePaused() {
        val allOff = StundenblumeSettings(
            blockYoutubeShorts = false,
            blockInstagramReels = false,
            blockBrowsers = true,
            blockTinder = false
        )
        assertTrue(TimerPolicy.isNothingBlocked(allOff, isServiceActive = true, nowEpochMs = 1_000L))

        val normalOn = StundenblumeSettings()
        assertFalse(TimerPolicy.isNothingBlocked(normalOn, isServiceActive = true, nowEpochMs = 1_000L))
        assertTrue(TimerPolicy.isNothingBlocked(normalOn, isServiceActive = false, nowEpochMs = 1_000L))
    }

    @Test
    fun softPauseSwitchesToCigarEvenWhileServiceIsActive() {
        val softPaused = StundenblumeSettings(isSoftPaused = true)
        assertTrue(TimerPolicy.isNothingBlocked(softPaused, isServiceActive = true, nowEpochMs = 1_000L))
    }

    @Test
    fun timedBlockActiveUntilExpiryThenNothingBlocked() {
        val timed = StundenblumeSettings(
            scheduleMode = BlockScheduleMode.TIMED,
            blockUntilEpochMs = 10_000L
        )
        assertTrue(TimerPolicy.isScheduleActive(timed, nowEpochMs = 9_999L))
        assertFalse(TimerPolicy.isNothingBlocked(timed, isServiceActive = true, nowEpochMs = 9_999L))

        assertFalse(TimerPolicy.isScheduleActive(timed, nowEpochMs = 10_000L))
        assertTrue(TimerPolicy.isNothingBlocked(timed, isServiceActive = true, nowEpochMs = 10_000L))
    }

    @Test
    fun tinderCountsAsActiveTargetOnlyWhenHiddenModuleUnlocked() {
        val tinderLocked = StundenblumeSettings(
            blockYoutubeShorts = false,
            blockInstagramReels = false,
            blockBrowsers = false,
            hiddenFeaturesUnlocked = false,
            blockTinder = true
        )
        assertFalse(TimerPolicy.hasAnyTargetEnabled(tinderLocked))

        val tinderUnlocked = tinderLocked.copy(hiddenFeaturesUnlocked = true)
        assertTrue(TimerPolicy.hasAnyTargetEnabled(tinderUnlocked))
    }

    @Test
    fun formatsRemainingDurationClearly() {
        assertEquals("45s", TimerPolicy.formatRemaining(45_000L))
        assertEquals("14m 05s", TimerPolicy.formatRemaining(845_000L))
        assertEquals("1h 02m 03s", TimerPolicy.formatRemaining(3_723_000L))
    }
}
