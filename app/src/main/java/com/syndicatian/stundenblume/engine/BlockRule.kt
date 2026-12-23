package com.syndicatian.stundenblume.engine

/**
 * Action to execute when a detection rule fires.
 * Extensible for future rules (e.g. BACK for in-app feeds, HOME for full-app blocks).
 */
enum class BlockAction {
    BACK,
    HOME
}

enum class DetectionSource {
    YOUTUBE_NATIVE,
    INSTAGRAM_NATIVE,
    BROWSER_URL,
    TINDER_APP
}

data class DetectionResult(
    val shouldBlock: Boolean,
    val action: BlockAction = BlockAction.BACK,
    val source: DetectionSource? = null,
    val reason: String? = null
)
