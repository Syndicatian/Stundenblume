package com.syndicatian.stundenblume.engine

/**
 * Guards global actions (BACK / HOME) with a timestamp cooldown so bursts of rapid
 * TYPE_WINDOW_CONTENT_CHANGED events never trigger double-back presses.
 */
class ActionController(
    private val clockMs: () -> Long
) {
    private var lastActionTimeMs: Long = -1L

    @Synchronized
    fun tryTriggerAction(
        cooldownMs: Long,
        performAction: () -> Boolean
    ): Boolean {
        val now = clockMs()
        if (lastActionTimeMs >= 0L && (now - lastActionTimeMs) < cooldownMs) {
            return false
        }
        val succeeded = performAction()
        if (succeeded) {
            lastActionTimeMs = now
        }
        return succeeded
    }

    @Synchronized
    fun reset() {
        lastActionTimeMs = -1L
    }
}
