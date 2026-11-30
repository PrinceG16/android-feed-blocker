package com.princeg16.feedblocker.service

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import com.princeg16.feedblocker.RuleEngine
import com.princeg16.feedblocker.ScreenSnapshot

internal data class ObservedScreen(
    val snapshot: ScreenSnapshot,
    val bounds: Rect,
    val feedBounds: Rect?,
    val messagesControlId: String?,
)

internal class ScreenProbe(private val engine: RuleEngine) {
    fun accepts(packageName: String): Boolean =
        engine.isKnownTarget(packageName) || TargetMapping.isAdditionalTarget(packageName)

    fun read(
        root: AccessibilityNodeInfo,
        sourcePackage: String,
        activityClassName: String?,
    ): ObservedScreen? {
        if (!accepts(sourcePackage)) return null

        val targetPackage = TargetMapping.resolve(sourcePackage, root)
        if (!engine.isKnownTarget(targetPackage)) return null

        val bounds = root.screenBounds()
        if (!engine.requiresTree(targetPackage)) {
            return ObservedScreen(ScreenSnapshot(targetPackage), bounds, null, null)
        }

        val selectors = engine.selectorResourceIds(targetPackage)
        val addressIds = engine.browserAddressBarIds(targetPackage)
        val visible = mutableSetOf<String>()
        val selected = mutableSetOf<String>()
        val feed = mutableMapOf<String, Rect>()
        var navigationBar: Rect? = null
        var stories: Rect? = null
        var messages: Pair<String, Rect>? = null
        var hostname: String? = null
        var browserAddressCount = 0
        var facebookVideoSurfaceVisible = false

        walkWindow(root, sourcePackage) { node ->
            val originalId = node.viewIdResourceName
            val selector = originalId?.let { TargetMapping.selector(it, targetPackage) }
            if (selector in selectors && selector != null) {
                visible.add(selector)
                if (node.isSelected || (node.isCheckable && node.isChecked)) selected.add(selector)
            }
            if (selector in addressIds) {
                browserAddressCount++
                if (browserAddressCount == 1 && !node.isFocused && !node.isPassword) {
                    hostname = node.text?.toString()?.let { engine.browserHost(targetPackage, it) }
                }
            }
            if (targetPackage == FACEBOOK && !facebookVideoSurfaceVisible &&
                node.className?.toString() in videoViewClasses
            ) {
                val video = node.screenBounds()
                facebookVideoSurfaceVisible =
                    video.width() >= bounds.width() * 0.9 && video.height() >= bounds.height() * 0.75
            }
            if (targetPackage == INSTAGRAM && selector != null) {
                val name = selector.removePrefix("$INSTAGRAM:id/")
                when (name) {
                    in RuleEngine.instagramFeedSurfaces -> feed.putIfAbsent(name, node.screenBounds())
                    in bottomBarSelectors -> navigationBar = node.screenBounds()
                    in storyTraySelectors -> stories = node.screenBounds()
                    in RuleEngine.instagramInboxButtons -> if (node.isEnabled && originalId != null) {
                        messages = originalId to node.screenBounds()
                    }
                    "tab_icon" -> if (node.isSelected) {
                        val parent = node.parent
                        try {
                            val parentId = parent?.viewIdResourceName
                                ?.let { TargetMapping.selector(it, targetPackage) }
                            if (parentId == "$INSTAGRAM:id/feed_tab") selected.add(parentId)
                        } finally {
                            parent?.recycle()
                        }
                    }
                }
            }
        }

        // Only inspect exact controls after finding a near-fullscreen Facebook video surface.
        var facebookReelsComposerControlVisible = false
        var facebookPlaybackControls = 0
        if (facebookVideoSurfaceVisible) {
            walkWindow(root, sourcePackage) { node ->
                if (node.isClickable || node.isFocusable) {
                    val control = node.contentDescription?.toString()
                    facebookReelsComposerControlVisible = facebookReelsComposerControlVisible ||
                        control in RuleEngine.facebookReelsComposerControls
                    facebookPlaybackControls = facebookPlaybackControls or
                        (RuleEngine.facebookReelsPlaybackControls[control] ?: 0)
                }
            }
        }

        val feedBounds = RuleEngine.instagramFeedSurfaces.firstNotNullOfOrNull { name ->
            feed[name]?.takeUnless { it.isEmpty }
        }?.let { Rect(it) } ?: Rect(bounds)
        val trimmedFeed = feedBounds.apply {
            if (!intersect(bounds)) setEmpty()
            navigationBar?.takeIf { it.top > centerY() }?.let { bottom = minOf(bottom, it.top) }
            stories?.takeIf { it.bottom < centerY() }?.let { top = maxOf(top, it.bottom) }
            messages?.second?.takeIf { it.bottom < centerY() }?.let { top = maxOf(top, it.bottom) }
        }.takeUnless { it.isEmpty }

        return ObservedScreen(
            snapshot = ScreenSnapshot(
                packageName = targetPackage,
                visibleResourceIds = visible,
                selectedResourceIds = selected,
                browserHostname = hostname.takeIf { browserAddressCount == 1 },
                activityClassName = activityClassName,
                facebookReelsComposerControlVisible = facebookReelsComposerControlVisible,
                facebookVideoSurfaceVisible = facebookVideoSurfaceVisible,
                facebookReelsPlaybackControlsVisible =
                    facebookPlaybackControls == RuleEngine.FACEBOOK_REELS_ALL_PLAYBACK_CONTROLS,
            ),
            bounds = bounds,
            feedBounds = trimmedFeed,
            messagesControlId = messages?.first,
        )
    }

    private inline fun walkWindow(
        root: AccessibilityNodeInfo,
        sourcePackage: String,
        visit: (AccessibilityNodeInfo) -> Unit,
    ) {
        val pending = ArrayDeque<AccessibilityNodeInfo>()
        pending.add(root)
        var discovered = 1
        try {
            while (pending.isNotEmpty()) {
                val node = pending.removeFirst()
                try {
                    if (node.packageName?.toString() != sourcePackage) continue
                    if (node.isVisibleToUser && !node.screenBounds().isEmpty) visit(node)
                    for (index in 0 until node.childCount) {
                        if (discovered >= MAX_NODES) break
                        node.getChild(index)?.let {
                            pending.add(it)
                            discovered++
                        }
                    }
                } finally {
                    if (node !== root) node.recycle()
                }
            }
        } finally {
            pending.forEach { if (it !== root) it.recycle() }
        }
    }

    private fun AccessibilityNodeInfo.screenBounds(): Rect = Rect().also(::getBoundsInScreen)

    private companion object {
        const val MAX_NODES = 700
        const val INSTAGRAM = "com.instagram.android"
        const val FACEBOOK = "com.facebook.katana"

        val bottomBarSelectors = setOf("tab_bar", "bottom_nav_container", "feed_tab")
        val storyTraySelectors = setOf("stories_tray", "reel_tray", "reel_tray_container")
        val videoViewClasses = setOf("android.view.SurfaceView", "android.view.TextureView")
    }
}
