package com.princeg16.feedblocker.fixture

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.TextureView
import android.view.View
import android.view.WindowInsets
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** Synthetic test routes. The fixture has no network permission or target-app accounts. */
class FixtureActivity : Activity() {
    private var route = ""
    private var backCount = 0
    private var repliesSent = 0
    private var returnedByBack = false
    private var repeatedEvents = false
    private val handler = Handler(Looper.getMainLooper())
    private val repeatChange = object : Runnable {
        override fun run() {
            val revision = findViewById<TextView>(REPEATED_EVENT_ID) ?: return
            revision.text = if (revision.text == "Changing fixture A") "Changing fixture B" else "Changing fixture A"
            handler.postDelayed(this, 120)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openIntent(intent)
    }

    @Deprecated("The fixture deliberately exercises Android Back dispatch.")
    override fun onBackPressed() {
        when (route) {
            "instagram_reels" -> returnTo("instagram_dm")
            "facebook_reels", "facebook_controls", "facebook_reels_tab", "facebook_reels_tab_surface" ->
                returnTo("facebook_feed")
            "youtube_shorts", "youtube_shorts_alt" -> returnTo("youtube_portrait")
            "snapchat_spotlight", "snapchat_spotlight_alt" -> returnTo("snapchat_story")
            "snapchat_discover_public", "snapchat_discover_modern_public" -> returnTo("snapchat_discover_link")
            "browser_tiktok" -> returnTo("browser_safe")
            "youtube_stuck" -> {
                backCount++
                findViewById<TextView>(REPEATED_EVENT_ID)?.contentDescription = "Back attempts $backCount"
            }
            else -> super.onBackPressed()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(repeatChange)
        super.onDestroy()
    }

    private fun openIntent(intent: Intent) {
        backCount = 0
        repliesSent = 0
        returnedByBack = false
        repeatedEvents = intent.getBooleanExtra("repeated_events", false)
        display(intent.getStringExtra("route") ?: "instagram_home")
    }

    private fun returnTo(destination: String) {
        returnedByBack = true
        display(destination)
    }

    private fun display(next: String) {
        route = next
        handler.removeCallbacks(repeatChange)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFF4F7FC.toInt())
            id = when {
                next.startsWith("instagram") -> R.id.fixture_instagram
                next.startsWith("facebook") -> R.id.fixture_facebook
                next.startsWith("youtube") -> R.id.fixture_youtube
                next.startsWith("snapchat") -> R.id.fixture_snapchat
                next == "tiktok_app" -> R.id.fixture_tiktok
                next == "tiktok_lite" -> R.id.fixture_tiktok_lite
                next.startsWith("browser") -> R.id.fixture_chrome
                else -> View.NO_ID
            }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }
        if (Build.VERSION.SDK_INT >= 35) {
            page.setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars())
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
        }
        setContentView(page)

        when (next) {
            "instagram_home", "instagram_home_alt" -> instagramHome(page, next.endsWith("_alt"))
            "instagram_dm" -> {
                page.addView(label("Fixture conversation"))
                val input = EditText(this).apply { hint = "Fixture reply" }
                val sentCount = label("Fixture replies sent $repliesSent")
                page.addView(input)
                page.addView(button("Send fixture reply") {
                    if (input.text.isNotBlank()) {
                        repliesSent++
                        input.text.clear()
                        getSystemService(InputMethodManager::class.java)
                            .hideSoftInputFromWindow(input.windowToken, 0)
                        input.clearFocus()
                        sentCount.text = "Fixture replies sent $repliesSent"
                    }
                })
                page.addView(sentCount)
                page.addView(button("Open shared fixture Reel") { display("instagram_reels") })
            }
            "instagram_reels" -> player(page, "Fixture Reel", R.id.clips_viewer_view_pager)
            "instagram_search" -> page.addView(label("Fixture Instagram search"))
            "instagram_story" -> page.addView(label("Fixture Instagram Story"))
            "instagram_profile" -> page.addView(label("Fixture Instagram profile"))
            "instagram_feed_clicked" -> page.addView(label("Fixture feed content opened"))
            "instagram_post" -> page.addView(label("Fixture Instagram posting"))
            "facebook_feed" -> {
                page.addView(label("Fixture Facebook feed"))
                page.addView(label("Reels mentioned in this post"))
                page.addView(button("Open fixture Facebook Reel") { display("facebook_reels") })
                page.addView(button("Open fixture Facebook Reels tab") { display("facebook_reels_tab") })
            }
            "facebook_reels" -> player(page, "Fixture Facebook Reel", R.id.reels_player_container, R.id.reels_like_button)
            "facebook_missing_signal" -> player(page, "Fixture Facebook Reel mention", R.id.reels_player_container)
            "facebook_controls" -> facebookControlLayout(page, surface = true)
            "facebook_controls_no_surface" -> facebookControlLayout(page, surface = false)
            "facebook_reels_tab" -> facebookTabPlayer(page, reelsSelected = true, surface = false, title = "Reels")
            "facebook_reels_tab_surface" -> facebookTabPlayer(page, reelsSelected = true, surface = true)
            "facebook_reels_tab_unselected" -> facebookTabPlayer(page, reelsSelected = false, surface = false, title = "Reels")
            "facebook_regular_video" -> facebookTabPlayer(page, reelsSelected = false, surface = true, title = "Watch")
            "youtube_portrait" -> {
                page.addView(label("Fixture regular portrait video"))
                page.addView(label("Shorts mentioned in this title"))
                page.addView(button("Open fixture Short") { display("youtube_shorts") })
            }
            "youtube_shorts" -> player(page, "Fixture Short", R.id.reel_player_page_container)
            "youtube_shorts_alt" -> player(page, "Fixture alternate Short", R.id.reel_watch_player, R.id.reel_like_button)
            "youtube_stuck" -> {
                val player = player(page, "Fixture persistent Short", R.id.reel_player_page_container)
                player.addView(label("Changing fixture A").apply {
                    id = REPEATED_EVENT_ID
                    contentDescription = "Back attempts 0"
                })
                if (repeatedEvents) handler.postDelayed(repeatChange, 120)
            }
            "snapchat_story" -> {
                page.addView(label("Fixture friend Story", R.id.opera_viewer))
                page.addView(button("Open fixture Spotlight") { display("snapchat_spotlight") })
            }
            "snapchat_spotlight" -> player(page, "Fixture Spotlight", R.id.spotlight_container)
            "snapchat_spotlight_alt" -> player(page, "Fixture alternate Spotlight", R.id.spotlight_player_view, R.id.spotlight_favorite_button)
            "snapchat_discover_feed" -> snapchatDiscoverFeed(page, "For You", hasCardId = true)
            "snapchat_discover_missing_heading" -> snapchatDiscoverFeed(page, "Friends", hasCardId = true)
            "snapchat_discover_missing_card" -> snapchatDiscoverFeed(page, "Discover", hasCardId = false)
            "snapchat_discover_virtual" -> snapchatVirtualDiscoverFeed(page, friendsHeading = false)
            "snapchat_discover_virtual_friend" -> snapchatVirtualDiscoverFeed(page, friendsHeading = true)
            "snapchat_discover_link" -> {
                page.addView(label("Fixture Snapchat public link"))
                page.addView(button("Open public Discover Story") { display("snapchat_discover_public") })
                page.addView(button("Open newer public Discover Story") { display("snapchat_discover_modern_public") })
            }
            "snapchat_discover_public" -> snapchatOperaStory(page, "Fixture public Discover Story", actionableFooter = true)
            "snapchat_discover_caption" -> snapchatOperaStory(page, "Fixture friend caption Story", actionableFooter = false)
            "snapchat_discover_modern_public" -> snapchatModernStory(page, "Fixture newer public Story", true, true)
            "snapchat_discover_modern_caption" -> snapchatModernStory(page, "Fixture newer friend caption Story", false, false)
            "snapchat_discover_modern_one_action" -> snapchatModernStory(page, "Fixture friend profile Story", false, true)
            "snapchat_chat" -> page.addView(label("Fixture Snapchat conversation"))
            "snapchat_discover_card_open" -> page.addView(label("Fixture Discover card opened"))
            "tiktok_app" -> page.addView(label("Fixture TikTok app"))
            "tiktok_lite" -> page.addView(label("Fixture TikTok Lite"))
            "browser_tiktok" -> browser(page, "https://www.tiktok.com/@fixture/video/123")
            "browser_search" -> browser(page, "https://www.google.com/search?q=tiktok.com")
            "browser_lookalike" -> browser(page, "https://tiktok.com.example.org/video")
            "browser_typing" -> browser(page, "tiktok.com", typing = true)
            "browser_safe" -> browser(page, "https://example.org/tiktok.com")
            else -> page.addView(label("Unrelated fixture screen"))
        }
        if (returnedByBack) {
            page.addView(label("Returned by Android Back"))
            returnedByBack = false
        }
    }

    private fun instagramHome(page: LinearLayout, alternate: Boolean) {
        val messageId = if (alternate) View.NO_ID else R.id.action_bar_inbox_button
        page.addView(button("Fixture messages", messageId) { display("instagram_dm") })
        page.addView(button("Fixture Stories", R.id.stories_tray) { display("instagram_story") })

        val feed = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            id = if (alternate) R.id.recycler_view else R.id.feed_timeline
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            setBackgroundColor(0xFFE5EDFC.toInt())
        }
        feed.addView(button("Fixture busy feed") { display("instagram_feed_clicked") })
        feed.addView(label("Fixture like", R.id.row_feed_button_like))
        page.addView(feed, LinearLayout.LayoutParams(-1, 0, 1f))

        val tabs = LinearLayout(this).apply {
            id = R.id.tab_bar
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }
        if (alternate) {
            tabs.addView(LinearLayout(this).apply {
                id = R.id.feed_tab
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
                addView(label("Home", R.id.tab_icon).apply { isSelected = true })
            }, weightedTab())
        } else {
            tabs.addView(label("Home", R.id.feed_tab).apply { isSelected = true }, weightedTab())
        }
        tabs.addView(button("Search") { display("instagram_search") }, weightedTab())
        tabs.addView(button("Post") { display("instagram_post") }, weightedTab())
        tabs.addView(button("Profile") { display("instagram_profile") }, weightedTab())
        page.addView(tabs)
    }

    private fun player(page: LinearLayout, label: String, surface: Int, control: Int = View.NO_ID): LinearLayout {
        val viewer = LinearLayout(this).apply {
            id = surface
            gravity = Gravity.CENTER
            orientation = LinearLayout.VERTICAL
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }
        viewer.addView(label(label))
        if (control != View.NO_ID) viewer.addView(label("Fixture player like", control))
        page.addView(viewer, LinearLayout.LayoutParams(-1, 0, 1f))
        return viewer
    }

    private fun snapchatDiscoverFeed(page: LinearLayout, heading: String, hasCardId: Boolean) {
        page.addView(button("Open fixture friend Story") { display("snapchat_story") })
        page.addView(label(heading).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isAccessibilityHeading = true
        })
        for (title in listOf("Fixture Discover card one", "Fixture Discover card two")) {
            val card = button(title, if (hasCardId) R.id.df_large_story else View.NO_ID) {
                display("snapchat_discover_card_open")
            }
            page.addView(card, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        page.addView(button("Open fixture Snapchat chat") { display("snapchat_chat") })
    }

    private fun snapchatVirtualDiscoverFeed(page: LinearLayout, friendsHeading: Boolean) {
        page.addView(button("Open fixture friend Story") { display("snapchat_story") })
        val panel = FrameLayout(this)
        val headings = FrameLayout(this).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }
        headings.addView(heading("For You"), FrameLayout.LayoutParams(-1, -2))
        if (friendsHeading) {
            headings.addView(heading("Friends"), FrameLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(56)
            })
        }
        panel.addView(headings, FrameLayout.LayoutParams(-1, -1))

        val cards = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        for (size in listOf("large", "small")) {
            val card = button("Fixture virtual $size Story") {
                display(if (friendsHeading) "snapchat_story" else "snapchat_discover_card_open")
            }
            card.accessibilityDelegate = object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.viewIdResourceName = "content_discover/${size}_story_card"
                }
            }
            cards.addView(card, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        panel.addView(cards, FrameLayout.LayoutParams(-1, -1).apply {
            topMargin = dp(if (friendsHeading) 112 else 56)
        })
        page.addView(panel, LinearLayout.LayoutParams(-1, 0, 1f))
        page.addView(button("Open fixture Snapchat chat") { display("snapchat_chat") })
    }

    private fun heading(title: String): TextView = label(title).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isAccessibilityHeading = true
    }

    private fun snapchatOperaStory(page: LinearLayout, title: String, actionableFooter: Boolean) {
        val viewer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            id = R.id.opera_viewer
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }
        viewer.addView(label(title), LinearLayout.LayoutParams(-1, 0, 1f))
        val footer = "Tap to view the full Story"
        viewer.addView(
            if (actionableFooter) button(footer) {}
            else label(footer).apply { isFocusable = true },
        )
        page.addView(viewer, LinearLayout.LayoutParams(-1, 0, 1f))
    }

    private fun snapchatModernStory(
        page: LinearLayout,
        title: String,
        addAction: Boolean,
        profileAction: Boolean,
    ) {
        val viewer = FrameLayout(this).apply {
            id = R.id.opera_viewer
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }
        viewer.addView(label(title), FrameLayout.LayoutParams(-1, -1))
        val add = if (addAction) button("Add") {} else label("Add").apply { isFocusable = true }
        viewer.addView(add, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END))
        if (addAction && profileAction) {
            viewer.addView(button("Share") {}, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_VERTICAL or Gravity.END))
        }
        val profile = if (profileAction) button("View Profile") {}
        else label("View Profile").apply { isFocusable = true }
        viewer.addView(profile, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        page.addView(viewer, LinearLayout.LayoutParams(-1, 0, 1f))
    }

    private fun facebookControlLayout(page: LinearLayout, surface: Boolean) {
        val layout = FrameLayout(this)
        if (surface) {
            layout.addView(facebookVideoSurface(), FrameLayout.LayoutParams(-1, -1))
        }
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(label("Fixture Facebook alternative controls"))
            for (description in listOf("Like reel", "Comment on reel", "Share reel")) {
                addView(button(description) {}.apply { contentDescription = description })
            }
        }
        layout.addView(controls, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        page.addView(layout, LinearLayout.LayoutParams(-1, 0, 1f))
    }

    private fun facebookTabPlayer(page: LinearLayout, reelsSelected: Boolean, surface: Boolean, title: String? = null) {
        val playback = FrameLayout(this)
        if (surface) playback.addView(facebookVideoSurface(), FrameLayout.LayoutParams(-1, -1))
        val status = label("Fixture Facebook tab video")
        playback.addView(status, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        if (title != null) {
            playback.addView(label(title), FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START))
            val controls = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                for ((action, count) in listOf("Like" to "2.6K", "Comment" to "37", "Share" to "85")) {
                    val control = button(action) { status.text = "Fixture Facebook action worked" }
                    control.contentDescription = "$action, $count"
                    addView(control, LinearLayout.LayoutParams(-1, -2))
                }
            }
            playback.addView(controls, FrameLayout.LayoutParams(dp(76), -2, Gravity.CENTER_VERTICAL or Gravity.END))
        }
        page.addView(playback, LinearLayout.LayoutParams(-1, 0, 1f))

        val tabs = LinearLayout(this)
        listOf("Home", "Reels", "Search", "Profile").forEachIndexed { index, tab ->
            tabs.addView(button(tab) {}.apply {
                contentDescription = "$tab, ${index + 1} of 4"
                isSelected = tab == if (reelsSelected) "Reels" else "Home"
            }, weightedTab())
        }
        page.addView(tabs)
    }

    private fun facebookVideoSurface(): TextureView = object : TextureView(this) {
        // Model a player that exposes its surface class in Accessibility on Android 14.
        override fun getAccessibilityClassName(): CharSequence = TextureView::class.java.name
    }.apply {
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    private fun browser(page: LinearLayout, address: String, typing: Boolean = false) {
        if (typing) {
            page.addView(EditText(this).apply {
                id = R.id.url_bar
                setText(address)
                requestFocus()
            })
        } else {
            page.addView(label(address, R.id.url_bar))
        }
        page.addView(label("Fixture article mentioning TikTok"))
    }

    private fun label(value: String, identifier: Int = View.NO_ID): TextView = TextView(this).apply {
        id = identifier
        text = value
        textSize = 19f
        gravity = Gravity.CENTER
        setTextColor(Color.BLACK)
        setPadding(12, 20, 12, 20)
    }

    private fun button(value: String, identifier: Int = View.NO_ID, click: () -> Unit): Button = Button(this).apply {
        id = identifier
        text = value
        isAllCaps = false
        setOnClickListener { click() }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun weightedTab() = LinearLayout.LayoutParams(0, -2, 1f)

    private companion object {
        const val REPEATED_EVENT_ID = 23003
    }
}
