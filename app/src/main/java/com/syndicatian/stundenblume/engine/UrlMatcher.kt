package com.syndicatian.stundenblume.engine

/**
 * Pure Kotlin URL matcher for browser address-bar text.
 */
object UrlMatcher {

    fun isBlockedUrl(
        rawUrlText: String?,
        allowSingleSharedClips: Boolean = false
    ): Boolean {
        if (rawUrlText.isNullOrBlank()) return false

        val normalized = rawUrlText
            .trim()
            .lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .removePrefix("m.")

        if (matchesPathPrefix(normalized, "youtube.com/shorts")) {
            return true
        }
        if (matchesPathPrefix(normalized, "instagram.com/reels")) {
            return true
        }
        if (!allowSingleSharedClips && matchesPathPrefix(normalized, "instagram.com/reel")) {
            return true
        }
        return false
    }

    private fun matchesPathPrefix(normalizedUrl: String, targetPrefix: String): Boolean {
        if (!normalizedUrl.startsWith(targetPrefix)) return false
        if (normalizedUrl.length == targetPrefix.length) return true
        val nextChar = normalizedUrl[targetPrefix.length]
        return nextChar == '/' || nextChar == '?' || nextChar == '#'
    }
}
