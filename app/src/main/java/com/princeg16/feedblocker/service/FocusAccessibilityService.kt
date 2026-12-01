package com.princeg16.feedblocker.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.princeg16.feedblocker.data.FocusPreferences
import com.princeg16.feedblocker.BlockRule
import com.princeg16.feedblocker.RuleEngine

class FocusAccessibilityService : AccessibilityService() {
    private val engine = RuleEngine()
    private val probe = ScreenProbe(engine)
    private val handler = Handler(Looper.getMainLooper())
    private var scanPending = false
    private val scan = Runnable {
        scanPending = false
        inspectActiveWindow()
    }
    private lateinit var preferences: FocusPreferences
    private lateinit var overlay: BlockOverlay
    private var preferenceListener: AutoCloseable? = null
    private var connected = false
    private var activeBlock: ActiveBlock? = null
    private var lastAutomaticExitAt: Long? = null
    private var exitedRule: BlockRule? = null
    private var clearSince: Long? = null
    private var lastActivityWindow: ActivityWindow? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        preferences = FocusPreferences(this)
        removeBlock()
        overlay = BlockOverlay(
            context = this,
            back = { performForActiveApp(GLOBAL_ACTION_BACK) },
            leave = { performForActiveApp(GLOBAL_ACTION_HOME) },
            messages = ::openInstagramMessages,
        )
        preferenceListener?.close()
        preferenceListener = preferences.addListener {
            if (Looper.myLooper() == Looper.getMainLooper()) applyPreferences()
            else handler.post { applyPreferences() }
        }
        connected = true
        ServiceStatus.setConnected(true)
        applyPreferences()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (!connected || !preferences.masterEnabled) return
        val sourcePackage = event.packageName?.toString()
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, AccessibilityEvent.TYPE_WINDOWS_CHANGED -> {
                if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                    val activity = event.className?.toString()
                    if (sourcePackage != null && probe.accepts(sourcePackage) && activity?.endsWith("Activity") == true) {
                        lastActivityWindow = ActivityWindow(sourcePackage, event.windowId, activity)
                    } else if (sourcePackage != null && sourcePackage != lastActivityWindow?.sourcePackage) {
                        lastActivityWindow = null
                    }
                }
                cancelScan()
                inspectActiveWindow()
                requestScan(WINDOW_SETTLE_MILLIS)
            }
            else -> if (sourcePackage != null && sourcePackage != packageName && probe.accepts(sourcePackage)) {
                requestScan(CONTENT_SETTLE_MILLIS)
            }
        }
    }

    override fun onInterrupt() {
        cancelScan()
        clearExitGuard()
        removeBlock()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }

    private fun applyPreferences() {
        if (!connected) return
        if (!preferences.masterEnabled) {
            cancelScan()
            lastActivityWindow = null
            clearExitGuard()
            removeBlock()
            return
        }

        // Remove an existing block immediately when its rule is switched off.
        activeBlock?.let { if (!preferences.isRuleEnabled(it.rule)) removeBlock() }
        inspectActiveWindow()
    }

    private fun requestScan(delayMillis: Long) {
        if (scanPending) return
        scanPending = true
        handler.postDelayed(scan, delayMillis)
    }

    private fun cancelScan() {
        handler.removeCallbacks(scan)
        scanPending = false
    }

    private fun inspectActiveWindow() {
        if (!connected || !preferences.masterEnabled) return
        val root = appWindowRoot()
        val sourcePackage = root?.packageName?.toString()
        val windowId = root?.windowId
        val activity = lastActivityWindow?.takeIf { it.sourcePackage == sourcePackage && it.windowId == windowId }
        val observed = try {
            if (root == null || sourcePackage == null) null else probe.read(root, sourcePackage, activity?.className)
        } finally {
            root?.recycle()
        }

        val rule = observed?.let { engine.detect(it.snapshot) }?.takeIf(preferences::isRuleEnabled)
        if (rule == null || sourcePackage == null || windowId == null) {
            if (sourcePackage != null) rememberAllowedScreen()
            removeBlock()
            return
        }

        val homeFeed = rule == BlockRule.INSTAGRAM_HOME
        val discoverFeed = rule == BlockRule.SNAPCHAT_DISCOVER && !engine.isSnapchatDiscoverPlayback(observed.snapshot)
        val regions = when {
            homeFeed -> listOf(observed.feedBounds ?: observed.bounds)
            discoverFeed -> observed.snapchatDiscoverFeedBounds
            else -> listOf(observed.bounds)
        }
        if (regions.isEmpty()) {
            rememberAllowedScreen()
            removeBlock()
            return
        }

        val automaticExit = !homeFeed && !discoverFeed
        if (automaticExit) {
            clearSince?.let { if (SystemClock.elapsedRealtime() - it >= EXIT_REARM_MILLIS) exitedRule = null }
            clearSince = null
        } else {
            // A masked feed is a stable return destination for the playback exit guard.
            rememberAllowedScreen()
        }

        val next = ActiveBlock(rule, sourcePackage, windowId, observed.messagesControlId)
        activeBlock = next
        val messagesAvailable = homeFeed && next.messagesControlId != null
        overlay.show(rule, regions.first(), messagesAvailable, regions.drop(1))
        if (automaticExit) maybeExit(rule)
    }

    private fun maybeExit(rule: BlockRule) {
        val now = SystemClock.elapsedRealtime()
        if (exitedRule == rule) return
        if (lastAutomaticExitAt?.let { now - it < EXIT_REARM_MILLIS } == true) return

        // An unsuccessful or returning Back must never lead to another automatic Back loop.
        exitedRule = rule
        lastAutomaticExitAt = now
        val action = when (rule) {
            BlockRule.TIKTOK_APP -> GLOBAL_ACTION_HOME
            else -> GLOBAL_ACTION_BACK
        }
        performForActiveApp(action)
        requestScan(WINDOW_SETTLE_MILLIS)
    }

    private fun rememberAllowedScreen() {
        if (clearSince == null) clearSince = SystemClock.elapsedRealtime()
    }

    private fun clearExitGuard() {
        clearSince = null
        exitedRule = null
        lastAutomaticExitAt = null
    }

    private fun performForActiveApp(action: Int) {
        val block = activeBlock ?: return
        withCurrentBlockedRoot(block) { performGlobalAction(action) }
    }

    private fun openInstagramMessages() {
        val block = activeBlock ?: return
        val messagesControlId = block.messagesControlId ?: return
        withCurrentBlockedRoot(block) { root ->
            val controls = root.findAccessibilityNodeInfosByViewId(messagesControlId)
            val clicked = try {
                controls.any { it.isVisibleToUser && it.isEnabled && clickControl(it, block.sourcePackage) }
            } finally {
                controls.forEach(AccessibilityNodeInfo::recycle)
            }
            if (!clicked) requestScan(WINDOW_SETTLE_MILLIS)
        }
    }

    private fun clickControl(node: AccessibilityNodeInfo, sourcePackage: String): Boolean {
        if (node.isClickable) return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        val parent = node.parent ?: return false
        return try {
            parent.packageName?.toString() == sourcePackage &&
                parent.isVisibleToUser && parent.isEnabled && parent.isClickable &&
                parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        } finally {
            parent.recycle()
        }
    }

    private inline fun withCurrentBlockedRoot(
        block: ActiveBlock,
        action: (AccessibilityNodeInfo) -> Unit,
    ) {
        if (!connected || !preferences.masterEnabled || !preferences.isRuleEnabled(block.rule)) return
        val root = appWindowRoot() ?: return
        try {
            if (root.packageName?.toString() == block.sourcePackage && root.windowId == block.windowId) action(root)
        } finally {
            root.recycle()
        }
    }

    private fun appWindowRoot(): AccessibilityNodeInfo? {
        val root = rootInActiveWindow ?: return null
        if (root.packageName?.toString() != packageName) return root
        root.recycle()
        val activeWindows = windows
        return try {
            activeWindows.firstOrNull {
                it.type == AccessibilityWindowInfo.TYPE_APPLICATION && (it.isActive || it.isFocused)
            }?.root
        } finally {
            activeWindows.forEach(AccessibilityWindowInfo::recycle)
        }
    }

    private fun removeBlock() {
        activeBlock = null
        if (::overlay.isInitialized) overlay.hide()
    }

    private fun disconnect() {
        connected = false
        handler.removeCallbacksAndMessages(null)
        scanPending = false
        lastActivityWindow = null
        preferenceListener?.close()
        preferenceListener = null
        clearExitGuard()
        removeBlock()
        ServiceStatus.setConnected(false)
    }

    private data class ActiveBlock(
        val rule: BlockRule,
        val sourcePackage: String,
        val windowId: Int,
        val messagesControlId: String?,
    )

    private data class ActivityWindow(val sourcePackage: String, val windowId: Int, val className: String)

    private companion object {
        const val WINDOW_SETTLE_MILLIS = 65L
        const val CONTENT_SETTLE_MILLIS = 24L
        const val EXIT_REARM_MILLIS = 850L
    }
}
