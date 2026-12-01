package com.princeg16.feedblocker

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.princeg16.feedblocker.data.FocusPreferences
import com.princeg16.feedblocker.service.ServiceStatus
import kotlin.math.roundToInt

class MainActivity : Activity() {
    private lateinit var preferences: FocusPreferences
    private lateinit var masterSwitch: Switch
    private lateinit var statusLabel: TextView
    private lateinit var statusDetail: TextView
    private lateinit var setupButton: Button
    private lateinit var enabledCount: TextView

    private val ruleSwitches = mutableMapOf<BlockRule, Switch>()
    private var preferenceListener: AutoCloseable? = null
    private var serviceListener: AutoCloseable? = null
    private var updatingFromSettings = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = FocusPreferences(this)
        setContentView(createDashboard())
        configureSystemBars()
        preferenceListener = preferences.addListener { runOnUiThread(::refreshStatus) }
        serviceListener = ServiceStatus.addListener { runOnUiThread(::refreshStatus) }
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    override fun onDestroy() {
        preferenceListener?.close()
        serviceListener?.close()
        super.onDestroy()
    }

    private fun createDashboard(): View {
        val root = FrameLayout(this).apply {
            setBackgroundColor(DashboardColors.canvas)
        }
        applySystemInsets(root)

        val scroll = ScrollView(this).apply {
            id = R.id.dashboard_scroll
            isFillViewport = true
            isVerticalScrollBarEnabled = false
        }
        root.addView(scroll, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        val gutter = resources.configuration.screenWidthDp
            .minus(560)
            .div(2)
            .coerceAtLeast(20)
        val page = column().apply {
            setPadding(dp(gutter), dp(14), dp(gutter), dp(20))
        }
        scroll.addView(page, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        page.addView(createMasthead(), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        page.addView(
            heading(R.string.focus_controls, 42f, serif = true),
            verticalParams(top = 21, bottom = 15),
        )
        page.addView(createProtectionCard(), verticalParams())
        page.addView(createRulesHeading(), verticalParams(top = 21, bottom = 8))
        page.addView(createRuleList(), verticalParams())
        page.addView(createPrivacyFootnote(), verticalParams(top = 17))
        return root
    }

    private fun createMasthead(): View = row().apply {
        val mark = ImageView(this@MainActivity).apply {
            setImageResource(R.drawable.ic_stillpoint)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        addView(mark, LinearLayout.LayoutParams(dp(38), dp(38)))
        addView(
            label(R.string.app_name, 20f, DashboardColors.ink, medium = true),
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(8) },
        )
        val help = ImageButton(this@MainActivity).apply {
            setImageDrawable(DashboardGlyph(DashboardSymbol.HELP))
            scaleType = ImageView.ScaleType.FIT_CENTER
            val inset = dp(12)
            setPadding(inset, inset, inset, inset)
            background = touchSurface(DashboardColors.greenWash, dp(24).toFloat(), 0x1828563A)
            contentDescription = getString(R.string.help_title)
            setOnClickListener { showHelp() }
        }
        addView(help, LinearLayout.LayoutParams(dp(48), dp(48)))
    }

    private fun createProtectionCard(): View {
        val card = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(DashboardColors.hero, DashboardColors.heroEdge),
            ).apply { cornerRadius = dp(24).toFloat() }
            clipToOutline = true
        }
        val art = ImageView(this).apply {
            setImageDrawable(FocusOrbit())
            scaleType = ImageView.ScaleType.FIT_XY
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        card.addView(art, FrameLayout.LayoutParams(dp(144), dp(138), Gravity.TOP or Gravity.END))

        val body = column().apply { setPadding(dp(19), dp(16), dp(19), dp(16)) }
        card.addView(body, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        statusLabel = label(0, 14f, DashboardColors.lime, medium = true).apply {
            compoundDrawablePadding = dp(7)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        body.addView(statusLabel, verticalParams(bottom = 1))

        masterSwitch = toggle(getString(R.string.block_distractions), onHero = true).apply {
            setOnCheckedChangeListener { _, enabled ->
                if (!updatingFromSettings) preferences.masterEnabled = enabled
            }
        }
        val masterRow = row().apply {
            minimumHeight = dp(49)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            setOnClickListener { masterSwitch.toggle() }
            val title = label(R.string.block_distractions, 23f, DashboardColors.onHero, medium = true)
            title.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            addView(title, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(masterSwitch, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        }
        body.addView(masterRow, verticalParams())

        statusDetail = label(0, 14f, DashboardColors.onHeroMuted).apply {
            setLineSpacing(dp(3).toFloat(), 1f)
        }
        body.addView(statusDetail, verticalParams(top = 3, bottom = 1))

        setupButton = Button(this).apply {
            isAllCaps = false
            textSize = 14f
            typeface = mediumTypeface
            setTextColor(DashboardColors.ink)
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            minimumHeight = dp(48)
            minHeight = dp(48)
            stateListAnimator = null
            background = touchSurface(DashboardColors.lime, dp(13).toFloat(), 0x2428563A)
            val arrow = DashboardGlyph(DashboardSymbol.ARROW).apply {
                setBounds(0, 0, dp(18), dp(18))
            }
            setCompoundDrawablesRelative(null, null, arrow, null)
            compoundDrawablePadding = dp(8)
            setPaddingRelative(dp(14), dp(7), dp(14), dp(7))
            setOnClickListener { showAccessibilityDisclosure() }
        }
        body.addView(
            setupButton,
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(13) },
        )
        return card
    }

    private fun createRulesHeading(): View = row().apply {
        val title = heading(R.string.app_rules, 26f, serif = true)
        addView(title, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        enabledCount = label(0, 12f, DashboardColors.green, medium = true).apply {
            background = roundedSurface(DashboardColors.greenWash, dp(100).toFloat())
            setPaddingRelative(dp(10), dp(5), dp(10), dp(5))
            gravity = Gravity.CENTER
        }
        addView(
            enabledCount,
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginStart = dp(9) },
        )
    }

    private fun createRuleList(): View = column().apply {
        background = roundedSurface(DashboardColors.surface, dp(21).toFloat(), DashboardColors.line)
        clipToOutline = true
        RuleEntry.entries.forEachIndexed { index, entry ->
            if (index != 0) {
                addView(
                    View(this@MainActivity).apply { setBackgroundColor(DashboardColors.line) },
                    LinearLayout.LayoutParams(MATCH_PARENT, 1).apply {
                        marginStart = dp(67)
                        marginEnd = dp(14)
                    },
                )
            }
            addView(createRuleRow(entry), verticalParams())
        }
    }

    private fun createRuleRow(entry: RuleEntry): View = row().apply {
        minimumHeight = dp(if (entry.icon == null) 53 else 69)
        setPaddingRelative(dp(12), dp(8), dp(7), dp(8))
        foreground = touchSurface(Color.TRANSPARENT, 0f, 0x1528563A)
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO

        val icon = entry.icon
        val badge = ImageView(this@MainActivity).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            if (icon != null) {
                background = roundedSurface(icon.background, dp(12).toFloat())
                setImageDrawable(DashboardGlyph(icon))
                val inset = dp(10)
                setPadding(inset, inset, inset, inset)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
        }
        addView(badge, LinearLayout.LayoutParams(dp(40), dp(40)))

        val words = column().apply {
            if (icon != null) {
                addView(
                    label(entry.appName, 16f, DashboardColors.ink, medium = true).apply {
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    },
                    verticalParams(),
                )
            }
            addView(
                label(entry.ruleName, 14f, DashboardColors.muted).apply {
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                },
                verticalParams(top = if (icon == null) 0 else 2),
            )
        }
        addView(
            words,
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(14) },
        )
        val control = toggle(
            getString(
                R.string.rule_accessibility_label,
                getString(entry.appName),
                getString(entry.ruleName),
            ),
            onHero = false,
        ).apply {
            setOnCheckedChangeListener { _, enabled ->
                if (!updatingFromSettings) preferences.setRuleEnabled(entry.rule, enabled)
            }
        }
        ruleSwitches[entry.rule] = control
        addView(control, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        setOnClickListener { control.toggle() }
    }

    private fun createPrivacyFootnote(): View = row().apply {
        gravity = Gravity.CENTER
        val shield = ImageView(this@MainActivity).apply {
            setImageDrawable(DashboardGlyph(DashboardSymbol.PRIVACY))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        addView(shield, LinearLayout.LayoutParams(dp(18), dp(18)))
        addView(
            label(R.string.privacy_footer, 13f, DashboardColors.muted),
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginStart = dp(6) },
        )
    }

    private fun refreshStatus() {
        if (isDestroyed) return
        updatingFromSettings = true
        try {
            val masterEnabled = preferences.masterEnabled
            val accessEnabled = ServiceStatus.isEnabled(this)
            val connected = ServiceStatus.isConnected
            masterSwitch.isChecked = masterEnabled
            var activeRules = 0
            ruleSwitches.forEach { (rule, control) ->
                val enabled = preferences.isRuleEnabled(rule)
                control.isChecked = enabled
                if (enabled) activeRules++
            }
            enabledCount.text = resources.getQuantityString(
                R.plurals.rules_enabled,
                activeRules,
                activeRules,
            )
            val status = when {
                !accessEnabled -> ProtectionState.ACCESS_OFF
                !connected -> ProtectionState.DISCONNECTED
                !masterEnabled -> ProtectionState.PAUSED
                activeRules == 0 -> ProtectionState.NO_RULES
                else -> ProtectionState.ACTIVE
            }
            renderProtectionState(status)
        } finally {
            updatingFromSettings = false
        }
    }

    private fun renderProtectionState(status: ProtectionState) {
        val color = when (status) {
            ProtectionState.ACTIVE -> DashboardColors.lime
            ProtectionState.ACCESS_OFF, ProtectionState.DISCONNECTED -> DashboardColors.amber
            ProtectionState.PAUSED, ProtectionState.NO_RULES -> DashboardColors.onHeroMuted
        }
        val message = getString(status.title)
        if (statusLabel.text != message) {
            val dot = roundedSurface(color, dp(4).toFloat()).apply { setBounds(0, 0, dp(7), dp(7)) }
            statusLabel.setTextColor(color)
            statusLabel.setCompoundDrawablesRelative(dot, null, null, null)
            statusLabel.text = message
        }
        val detail = status.detail
        statusDetail.visibility = if (detail != null) View.VISIBLE else View.GONE
        if (detail != null) statusDetail.setText(detail)

        setupButton.visibility = if (
            status == ProtectionState.ACCESS_OFF || status == ProtectionState.DISCONNECTED
        ) View.VISIBLE else View.GONE
        setupButton.setText(
            if (preferences.onboardingComplete) R.string.manage_accessibility
            else R.string.set_up_accessibility,
        )
    }

    private fun showHelp() {
        AlertDialog.Builder(this)
            .setTitle(R.string.help_title)
            .setMessage(getString(R.string.help_body) + "\n\n" + getString(R.string.restricted_settings_help))
            .setNegativeButton(R.string.close, null)
            .setPositiveButton(R.string.manage_accessibility) { _, _ -> showAccessibilityDisclosure() }
            .show()
            .normalCaseButtons()
    }

    private fun showAccessibilityDisclosure() {
        AlertDialog.Builder(this)
            .setTitle(R.string.accessibility_disclosure_title)
            .setMessage(
                getString(R.string.accessibility_disclosure) +
                    "\n\n" + getString(R.string.restricted_settings_help),
            )
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.open_android_settings) { _, _ -> openAccessibilitySettings() }
            .show()
            .normalCaseButtons()
    }

    private fun openAccessibilitySettings() {
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            preferences.onboardingComplete = true
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.settings_unavailable, Toast.LENGTH_LONG).show()
        }
    }

    private fun AlertDialog.normalCaseButtons() {
        getButton(AlertDialog.BUTTON_POSITIVE).isAllCaps = false
        getButton(AlertDialog.BUTTON_NEGATIVE).isAllCaps = false
    }

    private fun toggle(description: String, onHero: Boolean): Switch = Switch(this).apply {
        contentDescription = description
        isSaveEnabled = false
        showText = false
        splitTrack = false
        minimumWidth = dp(48)
        minimumHeight = dp(48)
        setPaddingRelative(dp(7), 0, dp(7), 0)
        gravity = Gravity.CENTER_VERTICAL or Gravity.END
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        val checkedThumb = if (onHero) DashboardColors.lime else DashboardColors.green
        val uncheckedThumb = if (onHero) 0xFFD0DFD6.toInt() else 0xFF737F74.toInt()
        val checkedTrack = if (onHero) 0xFF7DAB75.toInt() else 0xFF91B595.toInt()
        val uncheckedTrack = if (onHero) 0xFF7F9787.toInt() else 0xFFBEC8BC.toInt()
        thumbTintList = ColorStateList(states, intArrayOf(checkedThumb, uncheckedThumb))
        trackTintList = ColorStateList(states, intArrayOf(checkedTrack, uncheckedTrack))
    }

    private fun label(
        textRes: Int,
        size: Float,
        color: Int,
        medium: Boolean = false,
    ): TextView = TextView(this).apply {
        if (textRes != 0) setText(textRes)
        textSize = size
        setTextColor(color)
        typeface = if (medium) mediumTypeface else Typeface.DEFAULT
    }

    private fun heading(textRes: Int, size: Float, serif: Boolean): TextView =
        label(textRes, size, DashboardColors.ink).apply {
            if (serif) typeface = Typeface.create("serif", Typeface.NORMAL)
            if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        }

    private fun row(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setBaselineAligned(false)
    }

    private fun column(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
    }

    private fun verticalParams(top: Int = 0, bottom: Int = 0) =
        LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            topMargin = dp(top)
            bottomMargin = dp(bottom)
        }

    @Suppress("DEPRECATION")
    private fun configureSystemBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            val lightBars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(lightBars, lightBars)
        } else {
            window.decorView.systemUiVisibility =
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
                View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
        if (Build.VERSION.SDK_INT >= 29) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
    }

    @Suppress("DEPRECATION")
    private fun applySystemInsets(view: View) {
        view.setOnApplyWindowInsetsListener { target, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                val safe = insets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
                )
                target.setPadding(safe.left, safe.top, safe.right, safe.bottom)
            } else {
                val safe = Rect(
                    insets.systemWindowInsetLeft,
                    insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight,
                    insets.systemWindowInsetBottom,
                )
                if (Build.VERSION.SDK_INT >= 28) {
                    val cutout = insets.displayCutout
                    if (cutout != null) {
                        safe.set(
                            maxOf(safe.left, cutout.safeInsetLeft),
                            maxOf(safe.top, cutout.safeInsetTop),
                            maxOf(safe.right, cutout.safeInsetRight),
                            maxOf(safe.bottom, cutout.safeInsetBottom),
                        )
                    }
                }
                target.setPadding(safe.left, safe.top, safe.right, safe.bottom)
            }
            insets
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    private enum class ProtectionState(val title: Int, val detail: Int? = null) {
        ACCESS_OFF(R.string.status_accessibility_off, R.string.status_accessibility_off_detail),
        DISCONNECTED(R.string.status_waiting, R.string.status_waiting_detail),
        PAUSED(R.string.status_paused),
        NO_RULES(R.string.status_no_rules, R.string.status_no_rules_detail),
        ACTIVE(R.string.status_active),
    }

    private enum class RuleEntry(
        val rule: BlockRule,
        val appName: Int,
        val ruleName: Int,
        val icon: DashboardSymbol?,
    ) {
        INSTAGRAM_HOME(
            BlockRule.INSTAGRAM_HOME,
            R.string.instagram,
            R.string.home_feed,
            DashboardSymbol.INSTAGRAM,
        ),
        INSTAGRAM_REELS(
            BlockRule.INSTAGRAM_REELS,
            R.string.instagram,
            R.string.reels_playback,
            null,
        ),
        FACEBOOK(BlockRule.FACEBOOK_REELS, R.string.facebook, R.string.reels_playback, DashboardSymbol.FACEBOOK),
        YOUTUBE(BlockRule.YOUTUBE_SHORTS, R.string.youtube, R.string.shorts_playback, DashboardSymbol.YOUTUBE),
        SNAPCHAT_SPOTLIGHT(
            BlockRule.SNAPCHAT_SPOTLIGHT,
            R.string.snapchat,
            R.string.spotlight_playback,
            DashboardSymbol.SNAPCHAT,
        ),
        SNAPCHAT_DISCOVER(
            BlockRule.SNAPCHAT_DISCOVER,
            R.string.snapchat,
            R.string.discover_stories,
            null,
        ),
        TIKTOK_APPS(BlockRule.TIKTOK_APP, R.string.tiktok_apps, R.string.entire_apps, DashboardSymbol.TIKTOK),
        TIKTOK_WEB(
            BlockRule.TIKTOK_WEB,
            R.string.tiktok_web,
            R.string.supported_browsers,
            DashboardSymbol.WEB,
        ),
    }

    companion object {
        private val mediumTypeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
}
