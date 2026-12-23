package com.syndicatian.stundenblume.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import com.syndicatian.stundenblume.data.SettingsRepository
import com.syndicatian.stundenblume.engine.ActionController
import com.syndicatian.stundenblume.engine.AppIconController
import com.syndicatian.stundenblume.engine.BlockAction
import com.syndicatian.stundenblume.engine.DetectionRules
import com.syndicatian.stundenblume.engine.DualDetectionEngine
import com.syndicatian.stundenblume.engine.TimerPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

/**
 * Hardened, zero-network Accessibility Service for Stundenblume.
 *
 * Receives events ONLY from packages whitelisted in res/xml/accessibility_service_config.xml
 * and ONLY for TYPE_WINDOW_STATE_CHANGED and TYPE_WINDOW_CONTENT_CHANGED.
 */
class TimesaverAccessibilityService : AccessibilityService() {

    private lateinit var settingsRepo: SettingsRepository
    private val detectionEngine = DualDetectionEngine(
        monotonicClockMs = { SystemClock.elapsedRealtime() },
        wallClockMs = { System.currentTimeMillis() }
    )
    private val actionController = ActionController { SystemClock.elapsedRealtime() }

    override fun onServiceConnected() {
        super.onServiceConnected()
        settingsRepo = SettingsRepository.getInstance(applicationContext)
        activeInstance = WeakReference(this)
        _isRunning.value = true
        syncLauncherIcon(isActive = true)
        QuickPauseTileService.requestTileUpdate(applicationContext)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val type = event.eventType
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            return
        }

        val pkg = event.packageName?.toString() ?: return
        if (pkg !in DetectionRules.supportedPackages) return

        val settings = settingsRepo.settings.value
        val nowWall = System.currentTimeMillis()

        // Keep Flower ↔ Cigar icon synchronized if a timed block has expired in the background.
        if (TimerPolicy.isNothingBlocked(settings, isServiceActive = true, nowEpochMs = nowWall)) {
            AppIconController.syncIcon(applicationContext, nothingBlocked = true)
            return
        }

        val root = try {
            rootInActiveWindow
        } catch (_: Exception) {
            null
        }

        val result = detectionEngine.evaluate(pkg, root, settings)
        if (result.shouldBlock) {
            val globalAction = when (result.action) {
                BlockAction.BACK -> GLOBAL_ACTION_BACK
                BlockAction.HOME -> GLOBAL_ACTION_HOME
            }
            val triggered = actionController.tryTriggerAction(settings.debounceCooldownMs) {
                performGlobalAction(globalAction)
            }
            if (triggered) {
                settingsRepo.incrementBlockedCount()
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        markStopped()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        markStopped()
        super.onDestroy()
    }

    private fun markStopped() {
        activeInstance = null
        _isRunning.value = false
        actionController.reset()
        syncLauncherIcon(isActive = false)
        QuickPauseTileService.requestTileUpdate(applicationContext)
    }

    private fun syncLauncherIcon(isActive: Boolean) {
        val repo = if (::settingsRepo.isInitialized) {
            settingsRepo
        } else {
            SettingsRepository.getInstance(applicationContext)
        }
        val nothingBlocked = TimerPolicy.isNothingBlocked(
            settings = repo.settings.value,
            isServiceActive = isActive,
            nowEpochMs = System.currentTimeMillis()
        )
        AppIconController.syncIcon(applicationContext, nothingBlocked)
    }

    companion object {
        @Volatile
        private var activeInstance: WeakReference<TimesaverAccessibilityService>? = null

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun requestDisableSelf(): Boolean {
            val service = activeInstance?.get() ?: return false
            service.disableSelf()
            return true
        }
    }
}
