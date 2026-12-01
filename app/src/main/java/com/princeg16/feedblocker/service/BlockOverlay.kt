package com.princeg16.feedblocker.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.princeg16.feedblocker.R
import com.princeg16.feedblocker.BlockRule
import kotlin.math.roundToInt

internal class BlockOverlay(
    private val context: Context,
    private val back: () -> Unit,
    private val leave: () -> Unit,
    private val messages: () -> Unit,
) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private var view: View? = null
    private val secondaryViews = mutableListOf<View>()
    private var visible: VisibleBlock? = null

    fun show(
        rule: BlockRule,
        bounds: Rect,
        messagesAvailable: Boolean,
        additionalBounds: List<Rect> = emptyList(),
    ) {
        if (bounds.isEmpty) {
            hide()
            return
        }

        val block = VisibleBlock(rule, Rect(bounds), messagesAvailable, additionalBounds.map(::Rect))
        if (visible == block) return
        val current = view
        if (current != null && visible?.copy(bounds = block.bounds) == block) {
            try {
                windowManager.updateViewLayout(current, layoutParams(bounds))
                visible = block
                return
            } catch (_: IllegalArgumentException) {
                // The previous overlay can already be detached during a system window transition.
            }
        }
        hide()

        val panel = createPanel(rule, messagesAvailable)
        try {
            windowManager.addView(panel, layoutParams(bounds))
            view = panel
            for (region in additionalBounds) {
                val mask = View(context).apply {
                    setBackgroundColor(canvas)
                    isClickable = true
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }
                windowManager.addView(mask, layoutParams(region))
                secondaryViews.add(mask)
            }
            visible = block
        } catch (_: WindowManager.BadTokenException) {
            // The accessibility window token can disappear during a permission change.
            hide()
        }
    }

    fun hide() {
        val current = view
        view = null
        visible = null
        current?.let(::removeView)
        secondaryViews.forEach(::removeView)
        secondaryViews.clear()
    }

    private fun removeView(mask: View) {
        try {
            windowManager.removeViewImmediate(mask)
        } catch (_: IllegalArgumentException) {
            // Already detached by Android.
        }
    }

    @SuppressLint("RtlHardcoded") // Coordinates come from physical screen bounds.
    private fun layoutParams(bounds: Rect): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            bounds.width(),
            bounds.height(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.OPAQUE,
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = bounds.left
            y = bounds.top
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                setFitInsetsTypes(0)
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

    private fun createPanel(rule: BlockRule, messagesAvailable: Boolean): View {
        val homeFeed = rule == BlockRule.INSTAGRAM_HOME
        return ScrollView(context).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            isClickable = true
            setBackgroundColor(canvas)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                accessibilityPaneTitle = context.getString(titleFor(rule))
            }

            val centered = FrameLayout(context)
            addView(centered, FrameLayout.LayoutParams(-1, -1))

            val content = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(24), dp(24), dp(24), dp(24))
            }
            centered.addView(content, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))

            val emblem = text("Ⅱ", 21f, utility, Typeface.BOLD).apply {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                background = rounded(lime, 17)
            }
            content.addView(emblem, LinearLayout.LayoutParams(dp(50), dp(50)))

            val title = text(context.getString(titleFor(rule)), 26f, ink, Typeface.BOLD)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) title.isAccessibilityHeading = true
            content.addView(title, margins(-1, -2, top = 17))

            val description = when (rule) {
                BlockRule.INSTAGRAM_HOME -> R.string.blocked_home_description
                BlockRule.SNAPCHAT_DISCOVER -> R.string.blocked_snapchat_discover_description
                BlockRule.TIKTOK_APP, BlockRule.TIKTOK_WEB -> R.string.blocked_tiktok_description
                else -> R.string.blocked_playback_description
            }
            content.addView(text(context.getString(description), 15f, muted), margins(-1, -2, top = 8))

            if (homeFeed && messagesAvailable) {
                content.addView(button(R.string.blocker_messages, true, messages), margins(-2, -2, top = 21))
            }
            if (!homeFeed) {
                content.addView(button(R.string.blocker_back, true, back), margins(-2, -2, top = 21))
            }
            content.addView(button(R.string.blocker_home, false, leave), margins(-2, -2, top = 8))
        }
    }

    private fun text(
        value: CharSequence,
        size: Float,
        color: Int,
        style: Int = Typeface.NORMAL,
    ): TextView = TextView(context).apply {
        text = value
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        setTextColor(color)
        gravity = Gravity.CENTER
        typeface = Typeface.create("sans-serif", style)
    }

    private fun button(label: Int, filled: Boolean, click: () -> Unit): TextView =
        text(context.getString(label), 15f, if (filled) Color.WHITE else utility, Typeface.BOLD).apply {
            minHeight = dp(48)
            minWidth = dp(140)
            setPadding(dp(20), dp(10), dp(20), dp(10))
            isFocusable = true
            background = RippleDrawable(
                ColorStateList.valueOf(if (filled) 0x33FFFFFF else 0x2028563A),
                rounded(if (filled) utility else Color.TRANSPARENT, 24),
                rounded(Color.WHITE, 24),
            )
            setOnClickListener { click() }
            setAccessibilityDelegate(object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(
                    host: View,
                    info: android.view.accessibility.AccessibilityNodeInfo,
                ) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.className = android.widget.Button::class.java.name
                }
            })
        }

    private fun rounded(color: Int, radius: Int): GradientDrawable = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun margins(width: Int, height: Int, top: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(width, height).apply { topMargin = dp(top) }

    private fun dp(value: Int): Int = (context.resources.displayMetrics.density * value).roundToInt()

    private fun titleFor(rule: BlockRule): Int = when (rule) {
        BlockRule.INSTAGRAM_HOME -> R.string.blocked_instagram_home
        BlockRule.INSTAGRAM_REELS -> R.string.blocked_instagram_reels
        BlockRule.FACEBOOK_REELS -> R.string.blocked_facebook_reels
        BlockRule.YOUTUBE_SHORTS -> R.string.blocked_youtube_shorts
        BlockRule.SNAPCHAT_SPOTLIGHT -> R.string.blocked_snapchat_spotlight
        BlockRule.SNAPCHAT_DISCOVER -> R.string.blocked_snapchat_discover
        BlockRule.TIKTOK_APP -> R.string.blocked_tiktok_app
        BlockRule.TIKTOK_WEB -> R.string.blocked_tiktok_web
    }

    private data class VisibleBlock(
        val rule: BlockRule,
        val bounds: Rect,
        val messagesAvailable: Boolean,
        val additionalBounds: List<Rect>,
    )

    private companion object {
        val canvas = 0xFFF6F5EE.toInt()
        val ink = 0xFF1B3125.toInt()
        val muted = 0xFF536156.toInt()
        val utility = 0xFF28563A.toInt()
        val lime = 0xFFD3EFAB.toInt()
    }
}
