package com.syndicatian.stundenblume.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class BlockScheduleMode {
    /** Blocking stays active indefinitely while toggles and Accessibility Service are on. */
    ALWAYS,

    /** Blocking runs only until [StundenblumeSettings.blockUntilEpochMs] is reached. */
    TIMED
}

data class StundenblumeSettings(
    val blockYoutubeShorts: Boolean = true,
    val blockInstagramReels: Boolean = true,
    val blockBrowsers: Boolean = true,
    val allowDmSingleClips: Boolean = false,
    val debounceCooldownMs: Long = DEFAULT_COOLDOWN_MS,
    val scheduleMode: BlockScheduleMode = BlockScheduleMode.ALWAYS,
    val blockUntilEpochMs: Long? = null,
    val customTimerMinutes: Int = DEFAULT_CUSTOM_TIMER_MINUTES,
    val isSoftPaused: Boolean = false,
    val languageTag: String = "",
    val hiddenFeaturesUnlocked: Boolean = false,
    val blockTinder: Boolean = false,
    val totalBlockedCount: Int = 0
) {
    companion object {
        const val MIN_COOLDOWN_MS = 500L
        const val MAX_COOLDOWN_MS = 1000L
        const val DEFAULT_COOLDOWN_MS = 650L

        const val MIN_TIMER_MINUTES = 5
        const val MAX_TIMER_MINUTES = 240
        const val DEFAULT_CUSTOM_TIMER_MINUTES = 30
    }
}

/**
 * Local-only SharedPreferences repository.
 * Shared across MainActivity, TimesaverAccessibilityService, and QuickPauseTileService
 * with zero network or IPC overhead.
 */
class SettingsRepository private constructor(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<StundenblumeSettings> = _settings.asStateFlow()

    private fun readSettings(): StundenblumeSettings {
        val rawMode = prefs.getString(KEY_SCHEDULE_MODE, BlockScheduleMode.ALWAYS.name)
        val scheduleMode = runCatching { BlockScheduleMode.valueOf(rawMode ?: "") }
            .getOrDefault(BlockScheduleMode.ALWAYS)
        val rawUntil = prefs.getLong(KEY_BLOCK_UNTIL_MS, -1L)
        val blockUntil = if (rawUntil > 0L) rawUntil else null

        return StundenblumeSettings(
            blockYoutubeShorts = prefs.getBoolean(KEY_YOUTUBE, true),
            blockInstagramReels = prefs.getBoolean(KEY_INSTAGRAM, true),
            blockBrowsers = prefs.getBoolean(KEY_BROWSERS, true),
            allowDmSingleClips = prefs.getBoolean(KEY_ALLOW_DM_SINGLE, false),
            debounceCooldownMs = prefs.getLong(
                KEY_COOLDOWN_MS,
                StundenblumeSettings.DEFAULT_COOLDOWN_MS
            ).coerceIn(StundenblumeSettings.MIN_COOLDOWN_MS, StundenblumeSettings.MAX_COOLDOWN_MS),
            scheduleMode = scheduleMode,
            blockUntilEpochMs = blockUntil,
            customTimerMinutes = prefs.getInt(
                KEY_CUSTOM_TIMER_MIN,
                StundenblumeSettings.DEFAULT_CUSTOM_TIMER_MINUTES
            ).coerceIn(StundenblumeSettings.MIN_TIMER_MINUTES, StundenblumeSettings.MAX_TIMER_MINUTES),
            isSoftPaused = prefs.getBoolean(KEY_SOFT_PAUSED, false),
            languageTag = prefs.getString(KEY_LANGUAGE_TAG, "") ?: "",
            hiddenFeaturesUnlocked = prefs.getBoolean(KEY_HIDDEN_UNLOCKED, false),
            blockTinder = prefs.getBoolean(KEY_BLOCK_TINDER, false),
            totalBlockedCount = prefs.getInt(KEY_BLOCKED_COUNT, 0)
        )
    }

    fun setBlockYoutubeShorts(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_YOUTUBE, enabled).apply()
        _settings.value = _settings.value.copy(blockYoutubeShorts = enabled)
    }

    fun setBlockInstagramReels(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_INSTAGRAM, enabled).apply()
        _settings.value = _settings.value.copy(blockInstagramReels = enabled)
    }

    fun setBlockBrowsers(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BROWSERS, enabled).apply()
        _settings.value = _settings.value.copy(blockBrowsers = enabled)
    }

    fun setAllowDmSingleClips(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ALLOW_DM_SINGLE, enabled).apply()
        _settings.value = _settings.value.copy(allowDmSingleClips = enabled)
    }

    fun setDebounceCooldownMs(cooldownMs: Long) {
        val clamped = cooldownMs.coerceIn(
            StundenblumeSettings.MIN_COOLDOWN_MS,
            StundenblumeSettings.MAX_COOLDOWN_MS
        )
        prefs.edit().putLong(KEY_COOLDOWN_MS, clamped).apply()
        _settings.value = _settings.value.copy(debounceCooldownMs = clamped)
    }

    fun setSoftPaused(paused: Boolean) {
        prefs.edit().putBoolean(KEY_SOFT_PAUSED, paused).apply()
        _settings.value = _settings.value.copy(isSoftPaused = paused)
    }

    fun setLanguageTag(tag: String) {
        prefs.edit().putString(KEY_LANGUAGE_TAG, tag).apply()
        _settings.value = _settings.value.copy(languageTag = tag)
    }

    fun setAlwaysOnSchedule() {
        prefs.edit()
            .putString(KEY_SCHEDULE_MODE, BlockScheduleMode.ALWAYS.name)
            .remove(KEY_BLOCK_UNTIL_MS)
            .putBoolean(KEY_SOFT_PAUSED, false)
            .apply()
        _settings.value = _settings.value.copy(
            scheduleMode = BlockScheduleMode.ALWAYS,
            blockUntilEpochMs = null,
            isSoftPaused = false
        )
    }

    fun startTimedBlock(durationMinutes: Int, nowEpochMs: Long = System.currentTimeMillis()) {
        val clampedMin = durationMinutes.coerceIn(
            StundenblumeSettings.MIN_TIMER_MINUTES,
            StundenblumeSettings.MAX_TIMER_MINUTES
        )
        val until = nowEpochMs + clampedMin * 60_000L
        prefs.edit()
            .putString(KEY_SCHEDULE_MODE, BlockScheduleMode.TIMED.name)
            .putLong(KEY_BLOCK_UNTIL_MS, until)
            .putInt(KEY_CUSTOM_TIMER_MIN, clampedMin)
            .putBoolean(KEY_SOFT_PAUSED, false)
            .apply()
        _settings.value = _settings.value.copy(
            scheduleMode = BlockScheduleMode.TIMED,
            blockUntilEpochMs = until,
            customTimerMinutes = clampedMin,
            isSoftPaused = false
        )
    }

    fun stopTimedBlock() {
        prefs.edit()
            .putString(KEY_SCHEDULE_MODE, BlockScheduleMode.TIMED.name)
            .remove(KEY_BLOCK_UNTIL_MS)
            .apply()
        _settings.value = _settings.value.copy(
            scheduleMode = BlockScheduleMode.TIMED,
            blockUntilEpochMs = null
        )
    }

    fun setCustomTimerMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(
            StundenblumeSettings.MIN_TIMER_MINUTES,
            StundenblumeSettings.MAX_TIMER_MINUTES
        )
        prefs.edit().putInt(KEY_CUSTOM_TIMER_MIN, clamped).apply()
        _settings.value = _settings.value.copy(customTimerMinutes = clamped)
    }

    fun setHiddenFeaturesUnlocked(unlocked: Boolean) {
        prefs.edit().putBoolean(KEY_HIDDEN_UNLOCKED, unlocked).apply()
        _settings.value = _settings.value.copy(hiddenFeaturesUnlocked = unlocked)
    }

    fun setBlockTinder(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_TINDER, enabled).apply()
        _settings.value = _settings.value.copy(blockTinder = enabled)
    }

    fun incrementBlockedCount() {
        val next = _settings.value.totalBlockedCount + 1
        prefs.edit().putInt(KEY_BLOCKED_COUNT, next).apply()
        _settings.value = _settings.value.copy(totalBlockedCount = next)
    }

    fun resetBlockedCount() {
        prefs.edit().putInt(KEY_BLOCKED_COUNT, 0).apply()
        _settings.value = _settings.value.copy(totalBlockedCount = 0)
    }

    companion object {
        private const val PREFS_NAME = "stundenblume_prefs"
        private const val KEY_YOUTUBE = "block_youtube_shorts"
        private const val KEY_INSTAGRAM = "block_instagram_reels"
        private const val KEY_BROWSERS = "block_browsers"
        private const val KEY_ALLOW_DM_SINGLE = "allow_dm_single_clips"
        private const val KEY_COOLDOWN_MS = "debounce_cooldown_ms"
        private const val KEY_SCHEDULE_MODE = "schedule_mode"
        private const val KEY_BLOCK_UNTIL_MS = "block_until_epoch_ms"
        private const val KEY_CUSTOM_TIMER_MIN = "custom_timer_minutes"
        private const val KEY_SOFT_PAUSED = "is_soft_paused"
        private const val KEY_LANGUAGE_TAG = "language_tag"
        private const val KEY_HIDDEN_UNLOCKED = "hidden_features_unlocked"
        private const val KEY_BLOCK_TINDER = "block_tinder"
        private const val KEY_BLOCKED_COUNT = "total_blocked_count"

        @Volatile
        private var instance: SettingsRepository? = null

        fun getInstance(context: Context): SettingsRepository =
            instance ?: synchronized(this) {
                instance ?: SettingsRepository(context).also { instance = it }
            }
    }
}
