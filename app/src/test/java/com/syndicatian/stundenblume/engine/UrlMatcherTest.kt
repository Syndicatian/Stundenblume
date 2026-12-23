package com.syndicatian.stundenblume.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlMatcherTest {

    @Test
    fun blocksYoutubeShortsAcrossVariants() {
        assertTrue(UrlMatcher.isBlockedUrl("https://www.youtube.com/shorts/dQw4w9WgXcQ"))
        assertTrue(UrlMatcher.isBlockedUrl("m.youtube.com/shorts/abc123"))
        assertTrue(UrlMatcher.isBlockedUrl("youtube.com/shorts"))
    }

    @Test
    fun allowsRegularYoutubeVideos() {
        assertFalse(UrlMatcher.isBlockedUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertFalse(UrlMatcher.isBlockedUrl("youtube.com/shortstory"))
    }

    @Test
    fun blocksInstagramReelsAndRespectsSingleClipSetting() {
        assertTrue(UrlMatcher.isBlockedUrl("https://www.instagram.com/reels/"))
        assertTrue(UrlMatcher.isBlockedUrl("instagram.com/reel/C8xyz123/", allowSingleSharedClips = false))
        assertFalse(UrlMatcher.isBlockedUrl("instagram.com/reel/C8xyz123/", allowSingleSharedClips = true))
        assertTrue(UrlMatcher.isBlockedUrl("instagram.com/reels/", allowSingleSharedClips = true))
    }
}
