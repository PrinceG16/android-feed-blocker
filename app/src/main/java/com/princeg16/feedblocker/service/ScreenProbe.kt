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
    val snapchatDiscoverFeedBounds: List<Rect> = emptyList(),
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
        val snapchatDiscoverFeed = mutableListOf<Rect>()
        var snapchatStoryViewerId: String? = null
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
            if (targetPackage == SNAPCHAT && selector != null) {
                when (selector) {
                    "$SNAPCHAT:id/${RuleEngine.SNAPCHAT_STORY_VIEWER}" -> snapchatStoryViewerId = originalId
                    in RuleEngine.snapchatDiscoverCardIds -> {
                        val box = node.screenBounds()
                        if (snapchatDiscoverFeed.size < MAX_DISCOVER_CARDS && box.intersect(bounds) &&
                            hasDiscoverSectionHeading(node, box, bounds.height())
                        ) {
                            snapchatDiscoverFeed.add(box)
                        }
                    }
                }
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

        val publicStoryControls = snapchatStoryViewerId?.let {
            snapchatPublicStoryControlsVisible(root, sourcePackage, it)
        } ?: false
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
                snapchatPublicStoryControlsVisible = publicStoryControls,
                snapchatDiscoverFeedRegionVisible = snapchatDiscoverFeed.isNotEmpty(),
            ),
            bounds = bounds,
            feedBounds = trimmedFeed,
            messagesControlId = messages?.first,
            snapchatDiscoverFeedBounds = snapchatDiscoverFeed.distinct()
                .sortedWith(compareBy(Rect::top, Rect::left)),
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

    private fun hasDiscoverSectionHeading(
        card: AccessibilityNodeInfo,
        cardBounds: Rect,
        viewportHeight: Int,
    ): Boolean {
        val packageName = card.packageName?.toString() ?: return false
        var branch = card
        try {
            repeat(3) {
                val parent = branch.parent ?: return false
                try {
                    var nearest: StorySectionHeading? = null
                    for (index in 0 until minOf(parent.childCount, MAX_SECTION_CHILDREN)) {
                        val sibling = parent.getChild(index) ?: continue
                        try {
                            if (sibling != branch) {
                                val heading = storySectionHeading(sibling, cardBounds, viewportHeight, packageName)
                                nearest = nearestSectionHeading(nearest, heading)
                            }
                        } finally {
                            sibling.recycle()
                        }
                    }
                    if (nearest != null) return nearest.discover
                } finally {
                    if (branch !== card) branch.recycle()
                    branch = parent
                }
            }
            return false
        } finally {
            if (branch !== card) branch.recycle()
        }
    }

    private fun storySectionHeading(
        node: AccessibilityNodeInfo,
        card: Rect,
        viewportHeight: Int,
        packageName: String,
        depth: Int = 0,
    ): StorySectionHeading? {
        if (!node.isVisibleToUser || node.packageName?.toString() != packageName) return null
        val selector = node.viewIdResourceName?.let { TargetMapping.selector(it, SNAPCHAT) }
        if (selector in RuleEngine.snapchatDiscoverCardIds) return null
        val bounds = node.screenBounds()
        val gap = card.top - bounds.bottom
        if (bounds.isEmpty || bounds.top >= card.top || gap > viewportHeight / 2) return null
        val titleNode = (node.className?.toString() == "android.widget.TextView" && !node.isClickable) ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && node.isHeading)
        // A heading row can extend a little below the start of its first card.
        // Use its center so it still separates sections while the cards scroll.
        if (titleNode && bounds.centerY() < card.top && bounds.height() <= viewportHeight / 6) {
            val text = node.text?.toString()?.trim()
            val description = node.contentDescription?.toString()?.trim()
            if (text in RuleEngine.snapchatOtherStoriesHeadings || description in RuleEngine.snapchatOtherStoriesHeadings) {
                return StorySectionHeading(bounds.bottom, discover = false)
            }
            if (text in RuleEngine.snapchatDiscoverFeedHeadings || description in RuleEngine.snapchatDiscoverFeedHeadings) {
                return StorySectionHeading(bounds.bottom, discover = true)
            }
        }

        if (depth == 2) return null
        var nearest: StorySectionHeading? = null
        for (index in 0 until minOf(node.childCount, 8)) {
            val child = node.getChild(index) ?: continue
            try {
                val heading = storySectionHeading(child, card, viewportHeight, packageName, depth + 1)
                nearest = nearestSectionHeading(nearest, heading)
            } finally {
                child.recycle()
            }
        }
        return nearest
    }

    private fun nearestSectionHeading(first: StorySectionHeading?, second: StorySectionHeading?): StorySectionHeading? {
        if (first == null) return second
        if (second == null || first.bottom > second.bottom) return first
        if (first.bottom == second.bottom && !first.discover) return first
        return second
    }

    private data class StorySectionHeading(val bottom: Int, val discover: Boolean)

    private fun snapchatPublicStoryControlsVisible(
        root: AccessibilityNodeInfo,
        sourcePackage: String,
        storyViewerId: String,
    ): Boolean {
        val viewers = root.findAccessibilityNodeInfosByViewId(storyViewerId)
        return try {
            viewers.any { viewer ->
                val viewerBounds = viewer.screenBounds()
                if (!viewer.isVisibleToUser || viewerBounds.isEmpty) return@any false

                val addArea = Rect(viewerBounds).apply {
                    left = centerX()
                    bottom = top + height() / 4
                }
                val profileArea = Rect(viewerBounds).apply { top = bottom - height() / 4 }
                val legacyFooterArea = Rect(viewerBounds).apply { top = centerY() }
                var publisherFooter = false
                var add = false
                var viewProfile = false
                walkWindow(viewer, sourcePackage) { node ->
                    if (!add && hasStoryAction(node, addArea, requireButton = true)) {
                        add = node.text?.toString()?.trim() in RuleEngine.snapchatPublicAddLabels ||
                            node.contentDescription?.toString()?.trim() in RuleEngine.snapchatPublicAddLabels
                    }
                    if ((!publisherFooter || !viewProfile) && hasStoryAction(node, legacyFooterArea)) {
                        val text = node.text?.toString()?.trim()
                        val description = node.contentDescription?.toString()?.trim()
                        publisherFooter = publisherFooter || text == RuleEngine.SNAPCHAT_PUBLISHER_FOOTER ||
                            description == RuleEngine.SNAPCHAT_PUBLISHER_FOOTER
                        val profileLabel = text == RuleEngine.SNAPCHAT_PUBLIC_PROFILE ||
                            description == RuleEngine.SNAPCHAT_PUBLIC_PROFILE
                        if (!viewProfile && profileLabel) {
                            viewProfile = hasStoryAction(node, profileArea, requireButton = true)
                        }
                    }
                }
                publisherFooter || (add && viewProfile)
            }
        } finally {
            viewers.forEach(AccessibilityNodeInfo::recycle)
        }
    }

    private fun hasStoryAction(node: AccessibilityNodeInfo, area: Rect, requireButton: Boolean = false): Boolean {
        if (!node.isEnabled || !area.contains(node.screenBounds())) return false
        val button = node.className?.toString() == "android.widget.Button"
        if (node.isClickable || ((!requireButton || button) && node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_CLICK })) {
            return true
        }
        if (node.className?.toString() != "android.widget.TextView") return false

        val parent = node.parent ?: return false
        return try {
            parent.isEnabled && parent.isClickable && area.contains(parent.screenBounds())
        } finally {
            parent.recycle()
        }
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
        const val SNAPCHAT = "com.snapchat.android"
        const val MAX_DISCOVER_CARDS = 12
        const val MAX_SECTION_CHILDREN = 24

        val bottomBarSelectors = setOf("tab_bar", "bottom_nav_container", "feed_tab")
        val storyTraySelectors = setOf("stories_tray", "reel_tray", "reel_tray_container")
        val videoViewClasses = setOf("android.view.SurfaceView", "android.view.TextureView")
    }
}
