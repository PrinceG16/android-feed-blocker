package com.princeg16.feedblocker.service

import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import com.princeg16.feedblocker.RuleEngine
import com.princeg16.feedblocker.ScreenSnapshot

internal data class ObservedScreen(
    val snapshot: ScreenSnapshot,
    val bounds: Rect,
    val feedBounds: Rect? = null,
    val messagesControlId: String? = null,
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
            return ObservedScreen(ScreenSnapshot(targetPackage), bounds)
        }

        val selectors = engine.selectorResourceIds(targetPackage)
        val addressIds = engine.browserAddressBarIds(targetPackage)
        val visible = mutableSetOf<String>()
        val selected = mutableSetOf<String>()
        val feed = mutableMapOf<String, Rect>()
        var snapchatStoriesTabSelected = false
        var navigationBar: Rect? = null
        var stories: Rect? = null
        var messages: Pair<String, Rect>? = null
        var hostname: String? = null
        var browserAddressCount = 0
        var facebookVideoSurfaceVisible = false
        var facebookReelPagerVisible = false
        var facebookReelsTabSelected = false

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
            if (targetPackage == FACEBOOK) {
                if (!facebookReelsTabSelected) {
                    facebookReelsTabSelected = isSelectedFacebookReelsTab(node, bounds)
                }
                if (!facebookReelPagerVisible && node.className?.toString() in videoViewClasses &&
                    fillsFacebookPlayer(node.screenBounds(), bounds)
                ) {
                    facebookVideoSurfaceVisible = true
                    facebookReelPagerVisible = hasFacebookPlayerPager(node, bounds, sourcePackage)
                }
            }
            if (targetPackage == SNAPCHAT && !snapchatStoriesTabSelected) {
                val labels = listOf(node.contentDescription, node.text)
                val box = node.screenBounds()
                snapchatStoriesTabSelected = node.isEnabled && !node.isEditable &&
                    (node.isSelected || (node.isCheckable && node.isChecked)) &&
                    labels.any { label ->
                        val value = label?.toString()?.trim()
                        value.equals("Stories", ignoreCase = true) ||
                            value?.startsWith("Stories,", ignoreCase = true) == true
                    } &&
                    box.centerY() >= bounds.top + bounds.height() * 0.8 &&
                    box.height() <= bounds.height() * 0.2 && box.width() <= bounds.width() * 0.5
            }
            if (targetPackage == INSTAGRAM && selector != null) {
                val name = selector.removePrefix("$INSTAGRAM:id/")
                when (name) {
                    in RuleEngine.instagramFeedSurfaces -> feed.putIfAbsent(name, node.screenBounds())
                    in bottomBarSelectors -> navigationBar = node.screenBounds()
                    in storyTraySelectors -> stories = node.screenBounds()
                    in RuleEngine.instagramInboxButtons -> if (node.isEnabled) {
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

        val facebookControls = if (facebookVideoSurfaceVisible || facebookReelsTabSelected) {
            facebookPlaybackControls(root, sourcePackage, bounds, facebookVideoSurfaceVisible)
        } else null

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
                facebookReelsComposerControlVisible = facebookControls?.composerControlVisible == true,
                facebookVideoSurfaceVisible = facebookVideoSurfaceVisible,
                facebookReelsPlaybackControlsVisible =
                    facebookControls?.labelledActions == RuleEngine.FACEBOOK_REELS_ALL_PLAYBACK_CONTROLS,
                facebookReelsTabSelected = facebookReelsTabSelected,
                facebookReelsToolbarAndActionsVisible = facebookControls?.toolbarAndStackVisible == true,
                facebookReelsPagerAndActionVisible =
                    facebookReelPagerVisible && facebookControls?.labelledActions?.let { it != 0 } == true,
                snapchatStoriesTabSelected = snapchatStoriesTabSelected,
            ),
            bounds = bounds,
            feedBounds = trimmedFeed,
            messagesControlId = messages?.first,
        )
    }

    private fun isSelectedFacebookReelsTab(node: AccessibilityNodeInfo, window: Rect): Boolean {
        if (!node.isEnabled || node.isEditable || !(node.isSelected || (node.isCheckable && node.isChecked))) {
            return false
        }
        if (!node.isClickable && !node.isFocusable && !node.isCheckable) return false
        val tab = node.screenBounds()
        if (tab.centerY() < window.top + window.height() * 0.85 ||
            tab.height() > window.height() * 0.18 || tab.width() > window.width() * 0.45
        ) return false
        return isFacebookReelsLabel(node.contentDescription) || isFacebookReelsLabel(node.text)
    }

    private fun isFacebookReelsLabel(value: CharSequence?): Boolean {
        val label = value?.toString()?.trim()
        return label.equals("Reels", ignoreCase = true) || label?.startsWith("Reels,", ignoreCase = true) == true
    }

    private fun fillsFacebookPlayer(view: Rect, window: Rect): Boolean =
        !window.isEmpty && view.width() >= window.width() * 0.9 && view.height() >= window.height() * 0.75

    // Native Facebook builds expose a tall, long-clickable player item in a scrolling pager.
    // Check one ancestry chain and still require an explicit Reel action before using this signal.
    private fun hasFacebookPlayerPager(
        surface: AccessibilityNodeInfo,
        window: Rect,
        sourcePackage: String,
    ): Boolean {
        var playerItemSeen = false
        var ancestor = surface.parent
        repeat(12) {
            val node = ancestor ?: return false
            ancestor = null
            try {
                if (node.packageName?.toString() != sourcePackage) return false
                if (node.isVisibleToUser && fillsFacebookPlayer(node.screenBounds(), window)) {
                    when (node.className?.toString()) {
                        "android.widget.Button" -> playerItemSeen = playerItemSeen || node.isLongClickable
                        "androidx.recyclerview.widget.RecyclerView" ->
                            if (node.isScrollable && playerItemSeen) return true
                    }
                }
                ancestor = node.parent
            } finally {
                node.recycle()
            }
        }
        ancestor?.recycle()
        return false
    }

    private fun facebookPlaybackControls(
        root: AccessibilityNodeInfo,
        sourcePackage: String,
        window: Rect,
        videoSurfaceVisible: Boolean,
    ): FacebookControls {
        var composerVisible = false
        var labelledActions = 0
        var toolbarVisible = false
        val stack = arrayOfNulls<Rect>(3)
        walkWindow(root, sourcePackage) { node ->
            if (node.isEditable || node.isPassword) return@walkWindow
            val box = node.screenBounds()
            if (!toolbarVisible && box.centerY() < window.top + window.height() * 0.18 && box.height() <= window.height() * 0.15) {
                val heading = node.className?.toString() == "android.widget.TextView" ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && node.isHeading)
                toolbarVisible = heading && (node.text?.toString()?.trim().equals("Reels", ignoreCase = true) ||
                    node.contentDescription?.toString()?.trim().equals("Reels", ignoreCase = true))
            }

            if (videoSurfaceVisible && (node.isClickable || node.isFocusable)) {
                val label = node.contentDescription?.toString()
                composerVisible = composerVisible || label in RuleEngine.facebookReelsComposerControls
                labelledActions = labelledActions or (RuleEngine.facebookReelsPlaybackControls[label] ?: 0)
            }
            if (node.isClickable && box.centerX() >= window.left + window.width() * 0.75 &&
                box.centerY() >= window.top + window.height() * 0.25 &&
                box.centerY() < window.top + window.height() * 0.93 &&
                box.width() <= window.width() * 0.25 && box.height() <= window.height() * 0.15
            ) {
                val index = facebookStackIndex(node.contentDescription) ?: facebookStackIndex(node.text)
                if (index != null) stack[index] = box
            }
        }
        val like = stack[0]
        val comment = stack[1]
        val share = stack[2]
        val verticalStack = like != null && comment != null && share != null &&
            like.bottom <= comment.top && comment.bottom <= share.top &&
            maxOf(like.left, comment.left, share.left) < minOf(like.right, comment.right, share.right)
        return FacebookControls(composerVisible, labelledActions, toolbarVisible && verticalStack)
    }

    private fun facebookStackIndex(value: CharSequence?): Int? = when (value?.toString()?.substringBefore(',')?.trim()) {
        "Like", "Unlike", "Like reel", "Unlike reel" -> 0
        "Comment", "Comment on reel" -> 1
        "Share", "Share reel" -> 2
        else -> null
    }

    private data class FacebookControls(
        val composerControlVisible: Boolean,
        val labelledActions: Int,
        val toolbarAndStackVisible: Boolean,
    )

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
        const val SNAPCHAT = "com.snapchat.android"

        val bottomBarSelectors = setOf("tab_bar", "bottom_nav_container", "feed_tab")
        val storyTraySelectors = setOf("stories_tray", "reel_tray", "reel_tray_container")
        val videoViewClasses = setOf("android.view.SurfaceView", "android.view.TextureView")
    }
}
