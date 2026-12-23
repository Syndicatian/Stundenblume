package com.syndicatian.stundenblume.engine

/**
 * Centralized, easily updatable local detection config.
 *
 * When YouTube, Instagram, or a browser renames an internal view ID—or when you add
 * new experimental targets during development—update this file and keep
 * res/xml/accessibility_service_config.xml's packageNames list in sync.
 */
object DetectionRules {

    const val YOUTUBE_PACKAGE = "com.google.android.youtube"
    const val INSTAGRAM_PACKAGE = "com.instagram.android"
    const val TINDER_PACKAGE = "com.tinder"

    data class NativeAppRule(
        val packageName: String,
        /** Primary view IDs that uniquely identify the Shorts / Reels full-screen player. */
        val playerViewIds: List<String>,
        /**
         * Fallback content-description or text signatures used only if primary view IDs
         * disappear after an app UI update. Every marker in a signature group must appear
         * in the active window to avoid false positives.
         */
        val fallbackSignatures: List<Set<String>>,
        /** View IDs indicating the user is currently inside a DM / inbox thread. */
        val dmContextViewIds: List<String> = emptyList()
    )

    data class BrowserRule(
        val packageName: String,
        val displayName: String,
        val urlBarViewIds: List<String>
    )

    val youtubeRule = NativeAppRule(
        packageName = YOUTUBE_PACKAGE,
        playerViewIds = listOf(
            "com.google.android.youtube:id/reel_watch_fragment_root",
            "com.google.android.youtube:id/reel_recycler",
            "com.google.android.youtube:id/reel_player_page_container",
            "com.google.android.youtube:id/reel_player_overlay_container",
            "com.google.android.youtube:id/reel_dyn_remix",
            "com.google.android.youtube:id/shorts_player_view"
        ),
        fallbackSignatures = listOf(
            setOf("remix", "dislike"),
            setOf("remix this short"),
            setOf("shorts player")
        )
    )

    val instagramRule = NativeAppRule(
        packageName = INSTAGRAM_PACKAGE,
        playerViewIds = listOf(
            "com.instagram.android:id/clips_viewer_view_pager",
            "com.instagram.android:id/clips_video_container",
            "com.instagram.android:id/clips_viewer_root",
            "com.instagram.android:id/reels_clips_view_pager"
        ),
        fallbackSignatures = listOf(
            setOf("reels", "original audio"),
            setOf("reels", "use audio")
        ),
        dmContextViewIds = listOf(
            "com.instagram.android:id/row_thread_composer_edittext",
            "com.instagram.android:id/direct_thread_header",
            "com.instagram.android:id/message_list"
        )
    )

    val browserRules: Map<String, BrowserRule> = listOf(
        BrowserRule(
            packageName = "com.android.chrome",
            displayName = "Chrome",
            urlBarViewIds = listOf("com.android.chrome:id/url_bar")
        ),
        BrowserRule(
            packageName = "com.sec.android.app.sbrowser",
            displayName = "Samsung Internet",
            urlBarViewIds = listOf("com.sec.android.app.sbrowser:id/location_bar_edit_text")
        ),
        BrowserRule(
            packageName = "org.mozilla.firefox",
            displayName = "Firefox",
            urlBarViewIds = listOf(
                "org.mozilla.firefox:id/mozac_browser_toolbar_url_view",
                "org.mozilla.firefox:id/url_bar_title"
            )
        ),
        BrowserRule(
            packageName = "com.brave.browser",
            displayName = "Brave",
            urlBarViewIds = listOf("com.brave.browser:id/url_bar")
        ),
        BrowserRule(
            packageName = "com.microsoft.emmx",
            displayName = "Edge",
            urlBarViewIds = listOf("com.microsoft.emmx:id/url_bar")
        ),
        BrowserRule(
            packageName = "com.opera.browser",
            displayName = "Opera",
            urlBarViewIds = listOf("com.opera.browser:id/url_field")
        ),
        BrowserRule(
            packageName = "com.vivaldi.browser",
            displayName = "Vivaldi",
            urlBarViewIds = listOf("com.vivaldi.browser:id/url_bar")
        )
    ).associateBy { it.packageName }

    val supportedPackages: Set<String> =
        setOf(YOUTUBE_PACKAGE, INSTAGRAM_PACKAGE, TINDER_PACKAGE) + browserRules.keys
}
