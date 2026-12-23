package com.syndicatian.stundenblume.engine

import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import com.syndicatian.stundenblume.data.StundenblumeSettings

/**
 * Modular Detection Engine:
 * 0. Schedule Gate: checks [TimerPolicy.isScheduleActive] before doing any node work.
 * 1. Full-App Hidden Rules: e.g. Tinder (`com.tinder`) → [BlockAction.HOME].
 * 2. Native App Detector: hybrid view-ID + fallback signature matching for YouTube & Instagram.
 * 3. Browser URL Detector: reads only the browser's address bar node via view ID.
 */
class DualDetectionEngine(
    private val monotonicClockMs: () -> Long,
    private val wallClockMs: () -> Long = { System.currentTimeMillis() }
) {
    private var lastInstagramDmTimestampMs: Long = 0L
    private var dmGraceUntilMs: Long = 0L

    fun evaluate(
        packageName: String,
        rootNode: AccessibilityNodeInfo?,
        settings: StundenblumeSettings
    ): DetectionResult {
        if (!TimerPolicy.isScheduleActive(settings, wallClockMs())) {
            return DetectionResult(false)
        }

        // Hidden full-app rule: Tinder (fires immediately without needing deep node traversal)
        if (packageName == DetectionRules.TINDER_PACKAGE) {
            return if (settings.hiddenFeaturesUnlocked && settings.blockTinder) {
                DetectionResult(
                    shouldBlock = true,
                    action = BlockAction.HOME,
                    source = DetectionSource.TINDER_APP,
                    reason = "hidden:tinder"
                )
            } else {
                DetectionResult(false)
            }
        }

        if (rootNode == null) return DetectionResult(false)

        return when {
            packageName == DetectionRules.YOUTUBE_PACKAGE -> {
                if (!settings.blockYoutubeShorts) return DetectionResult(false)
                detectNativeApp(rootNode, DetectionRules.youtubeRule, DetectionSource.YOUTUBE_NATIVE)
            }

            packageName == DetectionRules.INSTAGRAM_PACKAGE -> {
                if (!settings.blockInstagramReels) return DetectionResult(false)
                evaluateInstagram(rootNode, settings.allowDmSingleClips)
            }

            DetectionRules.browserRules.containsKey(packageName) -> {
                if (!settings.blockBrowsers) return DetectionResult(false)
                val rule = DetectionRules.browserRules.getValue(packageName)
                detectBrowser(rootNode, rule, settings.allowDmSingleClips)
            }

            else -> DetectionResult(false)
        }
    }

    private fun evaluateInstagram(
        rootNode: AccessibilityNodeInfo,
        allowDmSingleClips: Boolean
    ): DetectionResult {
        val now = monotonicClockMs()
        val rule = DetectionRules.instagramRule

        if (allowDmSingleClips && hasAnyViewId(rootNode, rule.dmContextViewIds)) {
            lastInstagramDmTimestampMs = now
            dmGraceUntilMs = 0L
            return DetectionResult(false)
        }

        val detected = detectNativeApp(rootNode, rule, DetectionSource.INSTAGRAM_NATIVE)
        if (!detected.shouldBlock) return detected

        if (allowDmSingleClips) {
            if (now - lastInstagramDmTimestampMs <= DM_TRANSITION_WINDOW_MS) {
                dmGraceUntilMs = now + DM_SINGLE_CLIP_GRACE_MS
                lastInstagramDmTimestampMs = 0L
                return DetectionResult(false)
            }
            if (now < dmGraceUntilMs) {
                return DetectionResult(false)
            }
        }
        return detected
    }

    private fun detectNativeApp(
        rootNode: AccessibilityNodeInfo,
        rule: DetectionRules.NativeAppRule,
        source: DetectionSource
    ): DetectionResult {
        for (viewId in rule.playerViewIds) {
            val matches = safeFindByViewId(rootNode, viewId)
            val hasVisibleMatch = matches.any { it.isVisibleToUser }
            recycleNodes(matches)
            if (hasVisibleMatch) {
                return DetectionResult(
                    shouldBlock = true,
                    action = BlockAction.BACK,
                    source = source,
                    reason = "viewId:$viewId"
                )
            }
        }

        if (rule.fallbackSignatures.isNotEmpty()) {
            val matchedSignature = findMatchingFallbackSignature(rootNode, rule.fallbackSignatures)
            if (matchedSignature != null) {
                return DetectionResult(
                    shouldBlock = true,
                    action = BlockAction.BACK,
                    source = source,
                    reason = "fallback:$matchedSignature"
                )
            }
        }
        return DetectionResult(false)
    }

    private fun detectBrowser(
        rootNode: AccessibilityNodeInfo,
        rule: DetectionRules.BrowserRule,
        allowSingleSharedClips: Boolean
    ): DetectionResult {
        for (urlBarId in rule.urlBarViewIds) {
            val nodes = safeFindByViewId(rootNode, urlBarId)
            try {
                for (node in nodes) {
                    if (node.isFocused) continue
                    val urlText = node.text?.toString()
                    if (UrlMatcher.isBlockedUrl(urlText, allowSingleSharedClips)) {
                        return DetectionResult(
                            shouldBlock = true,
                            action = BlockAction.BACK,
                            source = DetectionSource.BROWSER_URL,
                            reason = "url:${rule.displayName}"
                        )
                    }
                }
            } finally {
                recycleNodes(nodes)
            }
        }
        return DetectionResult(false)
    }

    private fun hasAnyViewId(rootNode: AccessibilityNodeInfo, viewIds: List<String>): Boolean {
        for (viewId in viewIds) {
            val nodes = safeFindByViewId(rootNode, viewId)
            val found = nodes.any { it.isVisibleToUser }
            recycleNodes(nodes)
            if (found) return true
        }
        return false
    }

    private fun findMatchingFallbackSignature(
        rootNode: AccessibilityNodeInfo,
        signatures: List<Set<String>>
    ): Set<String>? {
        val neededTokens = signatures.flatten().toSet()
        val foundTokens = mutableSetOf<String>()

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(rootNode)
        var visited = 0

        while (queue.isNotEmpty() && visited < MAX_FALLBACK_NODES) {
            val node = queue.removeFirst()
            visited++

            val desc = node.contentDescription?.toString()?.lowercase()
            val text = node.text?.toString()?.lowercase()

            for (token in neededTokens) {
                if (token !in foundTokens) {
                    if ((desc != null && desc.contains(token)) ||
                        (text != null && text.contains(token))
                    ) {
                        foundTokens.add(token)
                    }
                }
            }

            for (sig in signatures) {
                if (foundTokens.containsAll(sig)) {
                    while (queue.isNotEmpty()) {
                        val rem = queue.removeFirst()
                        if (rem !== rootNode) safeRecycle(rem)
                    }
                    if (node !== rootNode) safeRecycle(node)
                    return sig
                }
            }

            val childCount = node.childCount
            for (i in 0 until childCount) {
                val child = try {
                    node.getChild(i)
                } catch (_: Exception) {
                    null
                }
                if (child != null) queue.add(child)
            }

            if (node !== rootNode) safeRecycle(node)
        }

        while (queue.isNotEmpty()) {
            val rem = queue.removeFirst()
            if (rem !== rootNode) safeRecycle(rem)
        }
        return null
    }

    private fun safeFindByViewId(
        rootNode: AccessibilityNodeInfo,
        viewId: String
    ): List<AccessibilityNodeInfo> = try {
        rootNode.findAccessibilityNodeInfosByViewId(viewId) ?: emptyList()
    } catch (_: Exception) {
        emptyList()
    }

    private fun recycleNodes(nodes: List<AccessibilityNodeInfo>) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return
        for (node in nodes) safeRecycle(node)
    }

    @Suppress("DEPRECATION")
    private fun safeRecycle(node: AccessibilityNodeInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            try {
                node.recycle()
            } catch (_: Exception) {
                // Ignore already-recycled nodes
            }
        }
    }

    companion object {
        private const val MAX_FALLBACK_NODES = 80
        private const val DM_TRANSITION_WINDOW_MS = 4_000L
        private const val DM_SINGLE_CLIP_GRACE_MS = 30_000L
    }
}
