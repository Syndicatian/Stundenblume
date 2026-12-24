package com.syndicatian.stundenblume.engine

import com.syndicatian.stundenblume.data.BlockScheduleMode
import com.syndicatian.stundenblume.data.StundenblumeSettings

/**
 * Pure-Kotlin schedule and active-state evaluator.
 * Drives both enforcement inside [DualDetectionEngine] and the Flower ↔ Cigar app icon switch.
 */
object TimerPolicy {

    /**
     * Returns true if at least one blocking target (Shorts, Reels, or unlocked Tinder) is enabled.
     * Mobile Browsers mirrors the Shorts/Reels toggles rather than acting as an independent target.
     */
    fun hasAnyTargetEnabled(settings: StundenblumeSettings): Boolean =
        settings.blockYoutubeShorts ||
            settings.blockInstagramReels ||
            (settings.hiddenFeaturesUnlocked && settings.blockTinder)

    /**
     * Returns true if the current schedule permits blocking at [nowEpochMs].
     */
    fun isScheduleActive(
        settings: StundenblumeSettings,
        nowEpochMs: Long
    ): Boolean = when (settings.scheduleMode) {
        BlockScheduleMode.ALWAYS -> true
        BlockScheduleMode.TIMED -> {
            val until = settings.blockUntilEpochMs ?: return false
            nowEpochMs < until
        }
    }

    /**
     * Remaining milliseconds in a timed block, or 0 if not in an active timed block.
     */
    fun remainingMillis(
        settings: StundenblumeSettings,
        nowEpochMs: Long
    ): Long {
        if (settings.scheduleMode != BlockScheduleMode.TIMED) return 0L
        val until = settings.blockUntilEpochMs ?: return 0L
        return (until - nowEpochMs).coerceAtLeast(0L)
    }

    /**
     * True when nothing is actively being blocked — which switches the app icon & hero to the Cigar.
     */
    fun isNothingBlocked(
        settings: StundenblumeSettings,
        isServiceActive: Boolean,
        nowEpochMs: Long
    ): Boolean {
        if (!isServiceActive) return true
        if (settings.isSoftPaused) return true
        if (!hasAnyTargetEnabled(settings)) return true
        if (!isScheduleActive(settings, nowEpochMs)) return true
        return false
    }

    fun formatRemaining(remainingMs: Long): String {
        val totalSeconds = (remainingMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return when {
            hours > 0 -> "${hours}h ${minutes.toString().padStart(2, '0')}m ${seconds.toString().padStart(2, '0')}s"
            minutes > 0 -> "${minutes}m ${seconds.toString().padStart(2, '0')}s"
            else -> "${seconds}s"
        }
    }
}
