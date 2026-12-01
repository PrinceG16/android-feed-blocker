package com.princeg16.feedblocker.service

import android.app.UiAutomation
import android.content.ComponentName
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.princeg16.feedblocker.BlockRule
import com.princeg16.feedblocker.data.FocusPreferences
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccessibilityFixtureTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val preferences = FocusPreferences(context)
    private val serviceComponent = ComponentName(context, FocusAccessibilityService::class.java)
    private lateinit var automation: UiAutomation
    private lateinit var device: UiDevice
    private var originalServices: String? = null
    private var originalAccessibilityEnabled: String? = null
    private var originalMaster = true
    private var originalIdleTimeout = 0L
    private var originalAutomationFlags = 0
    private var originalRules = emptyMap<BlockRule, Boolean>()

    @Before
    fun prepare() {
        // UiDevice acquires its own UiAutomation using Configurator, so both
        // calls must agree to keep Stillpoint enabled during interaction.
        val flags = UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES
        Configurator.getInstance().apply {
            originalAutomationFlags = uiAutomationFlags
            originalIdleTimeout = waitForIdleTimeout
            setUiAutomationFlags(flags)
            setWaitForIdleTimeout(160)
        }
        automation = instrumentation.getUiAutomation(flags)
        device = UiDevice.getInstance(instrumentation)
        originalServices = getSecureSetting("enabled_accessibility_services")
        originalAccessibilityEnabled = getSecureSetting("accessibility_enabled")
        originalMaster = preferences.masterEnabled
        originalRules = BlockRule.entries.associateWith(preferences::isRuleEnabled)
        check(shell("pm path $FIXTURE_PACKAGE").contains("package:")) {
            "Install the separately built fixture-debug.apk before running the accessibility suite."
        }
        shell("wm dismiss-keyguard")
        instrumentation.runOnMainSync {
            preferences.masterEnabled = false
            BlockRule.entries.forEach { preferences.setRuleEnabled(it, true) }
        }
        enableService()
        instrumentation.runOnMainSync { preferences.masterEnabled = true }
    }

    @After
    fun cleanUp() {
        if (!::automation.isInitialized) return
        shell("am force-stop $FIXTURE_PACKAGE")
        restoreSecureSetting("enabled_accessibility_services", originalServices)
        restoreSecureSetting("accessibility_enabled", originalAccessibilityEnabled)
        instrumentation.runOnMainSync {
            preferences.masterEnabled = originalMaster
            originalRules.forEach(preferences::setRuleEnabled)
        }
        Configurator.getInstance().apply {
            setWaitForIdleTimeout(originalIdleTimeout)
            setUiAutomationFlags(originalAutomationFlags)
        }
    }

    @Test
    fun instagramColdHomeCoversFeedAndMessagesReturnAfterSharedReel() {
        openFixture("instagram_home")
        expect("Instagram feed blocked")
        expect("Fixture Stories")
        expect("Search")
        expect("Post")
        expect("Profile")
        device.findObject(By.text("Fixture busy feed"))?.let { feed ->
            val bounds = feed.visibleBounds
            device.click(bounds.centerX(), bounds.centerY())
            assertNoBlock("Fixture feed content opened")
        }

        tap("Open messages")
        expect("Fixture conversation")
        expectGone("Instagram feed blocked")
        sendReply("A synthetic reply")
        expect("Fixture replies sent 1")

        tap("Open shared fixture Reel")
        expect("Returned by Android Back")
        expect("Fixture conversation")
        expectGone("Fixture Reel")
        expect("Fixture replies sent 1")
        sendReply("A second synthetic reply")
        expect("Fixture replies sent 2")
    }

    @Test
    fun instagramAlternateFeedLeavesStorySearchPostingAndProfileReachable() {
        for ((action, destination) in listOf(
            "Fixture Stories" to "Fixture Instagram Story",
            "Search" to "Fixture Instagram search",
            "Post" to "Fixture Instagram posting",
            "Profile" to "Fixture Instagram profile",
        )) {
            openFixture("instagram_home_alt")
            expect("Instagram feed blocked")
            tap(action)
            expect(destination)
            expectGone("Instagram feed blocked")
        }
    }

    @Test
    fun facebookReelReturnsToFeedAndAnAmbiguousPlayerStaysOpen() {
        openFixture("facebook_feed")
        expect("Fixture Facebook feed")
        expect("Reels mentioned in this post")
        tap("Open fixture Facebook Reel")
        expect("Returned by Android Back")
        expect("Fixture Facebook feed")
        expectGone("Fixture Facebook Reel")
        openFixture("facebook_missing_signal")
        expect("Fixture Facebook Reel mention")
        assertNoBlock("Facebook Reels blocked")
    }

    @Test
    fun facebookAlternatePlaybackControlsNeedFullscreenVideo() {
        openFixture("facebook_controls_no_surface")
        expect("Fixture Facebook alternative controls")
        assertNoBlock("Facebook Reels blocked")
        openFixture("facebook_controls")
        expect("Returned by Android Back")
        expect("Fixture Facebook feed")
    }

    @Test
    fun facebookReelsTabBlocksWithToolbarAndActionsWithoutAReportedVideoSurface() {
        openFixture("facebook_feed")
        tap("Open fixture Facebook Reels tab")
        expect("Returned by Android Back")
        expect("Fixture Facebook feed")
        expectGone("Fixture Facebook tab video")
    }

    @Test
    fun facebookReelsTabBlocksWithAReportedVideoSurfaceAndNoActionLabels() {
        openFixture("facebook_reels_tab_surface")
        expect("Returned by Android Back")
        expect("Fixture Facebook feed")
        expectGone("Fixture Facebook tab video")
    }

    @Test
    fun facebookUnselectedReelsLayoutAndRegularVideoRemainUsable() {
        for (route in listOf("facebook_reels_tab_unselected", "facebook_regular_video")) {
            openFixture(route)
            expect("Fixture Facebook tab video")
            assertNoBlock("Facebook Reels blocked")
            tap("Like")
            expect("Fixture Facebook action worked")
            assertNoBlock("Facebook Reels blocked")
        }
    }

    @Test
    fun youtubeShortReturnsToRegularPortraitVideoAndAlternateShortIsDetected() {
        openFixture("youtube_portrait")
        expect("Fixture regular portrait video")
        assertNoBlock("YouTube Shorts blocked")
        tap("Open fixture Short")
        expect("Returned by Android Back")
        expect("Fixture regular portrait video")
        expectGone("Fixture Short")
        SystemClock.sleep(900)
        openFixture("youtube_shorts_alt")
        expect("Returned by Android Back")
        expect("Fixture regular portrait video")
        expectGone("Fixture alternate Short")
    }

    @Test
    fun snapchatSpotlightReturnsToFriendsStoryAndAlternateLayoutIsDetected() {
        openFixture("snapchat_story")
        expect("Fixture friend Story")
        assertNoBlock("Snapchat Spotlight blocked")
        tap("Open fixture Spotlight")
        expect("Returned by Android Back")
        expect("Fixture friend Story")
        expectGone("Fixture Spotlight")
        SystemClock.sleep(900)
        openFixture("snapchat_spotlight_alt")
        expect("Returned by Android Back")
        expect("Fixture friend Story")
        expectGone("Fixture alternate Spotlight")
    }

    @Test
    fun snapchatDiscoverMasksPublicCardsAndLeavesFriendsAndChatAccessible() {
        openFixture("snapchat_discover_feed")
        expect("Snapchat Discover blocked")
        setRule(BlockRule.SNAPCHAT_DISCOVER, false)
        expectGone("Snapchat Discover blocked")
        val cards = listOf("Fixture Discover card one", "Fixture Discover card two").map { title ->
            expect(title)
            device.findObject(By.text(title)).visibleBounds
        }
        setRule(BlockRule.SNAPCHAT_DISCOVER, true)
        expect("Snapchat Discover blocked")
        cards.forEach { card ->
            device.click(card.centerX(), card.centerY())
            assertNoBlock("Fixture Discover card opened")
            expect("Snapchat Discover blocked")
        }

        tap("Open fixture friend Story")
        expect("Fixture friend Story")
        expectGone("Snapchat Discover blocked")
        openFixture("snapchat_discover_feed")
        expect("Snapchat Discover blocked")
        tap("Open fixture Snapchat chat")
        expect("Fixture Snapchat conversation")
        expectGone("Snapchat Discover blocked")
    }

    @Test
    fun snapchatDiscoverPublicPlaybackReturnsToItsSource() {
        openFixture("snapchat_discover_link")
        expect("Fixture Snapchat public link")
        tap("Open public Discover Story")
        expect("Returned by Android Back")
        expect("Fixture Snapchat public link")
        expectGone("Fixture public Discover Story")
    }

    @Test
    fun snapchatDiscoverLeavesUnpairedCardsHeadingsAndStoryCaptionsUsable() {
        for (route in listOf("snapchat_discover_missing_heading", "snapchat_discover_missing_card")) {
            openFixture(route)
            expect("Fixture Discover card one")
            assertNoBlock("Snapchat Discover blocked")
            tap("Fixture Discover card one")
            expect("Fixture Discover card opened")
        }
        openFixture("snapchat_discover_caption")
        expect("Fixture friend caption Story")
        expect("Tap to view the full Story")
        assertNoBlock("Snapchat Discover blocked")
    }

    @Test
    fun snapchatDiscoverMasksRawVirtualCardsBelowNestedWideHeading() {
        setRule(BlockRule.SNAPCHAT_DISCOVER, false)
        openFixture("snapchat_discover_virtual")
        val cards = listOf("large", "small").map { size ->
            val selector = By.res("content_discover/${size}_story_card")
            assertTrue("Expected the raw $size fixture ID", device.wait(Until.hasObject(selector), TIMEOUT))
            device.findObject(selector).visibleBounds
        }

        setRule(BlockRule.SNAPCHAT_DISCOVER, true)
        expect("Snapchat Discover blocked")
        cards.forEach { card ->
            device.click(card.centerX(), card.centerY())
            assertNoBlock("Fixture Discover card opened")
            expect("Snapchat Discover blocked")
        }
        tap("Open fixture Snapchat chat")
        expect("Fixture Snapchat conversation")
        expectGone("Snapchat Discover blocked")
    }

    @Test
    fun snapchatDiscoverPreservesVirtualCardsUnderCloserFriendsHeading() {
        openFixture("snapchat_discover_virtual_friend")
        expect("Friends")
        expect("Fixture virtual small Story")
        assertNoBlock("Snapchat Discover blocked")
        tap("Fixture virtual small Story")
        expect("Fixture friend Story")
    }

    @Test
    fun snapchatDiscoverNewerPublisherPlayerReturnsToItsSource() {
        openFixture("snapchat_discover_link")
        tap("Open newer public Discover Story")
        expect("Returned by Android Back")
        expect("Fixture Snapchat public link")
        expectGone("Fixture newer public Story")
    }

    @Test
    fun snapchatDiscoverRequiresBothNewerPublisherActionsInSharedPlayer() {
        for ((route, title) in listOf(
            "snapchat_discover_modern_caption" to "Fixture newer friend caption Story",
            "snapchat_discover_modern_one_action" to "Fixture friend profile Story",
        )) {
            openFixture(route)
            expect(title)
            expect("Add")
            expect("View Profile")
            assertNoBlock("Snapchat Discover blocked")
        }
    }

    @Test
    fun snapchatDiscoverToggleDoesNotDisableSpotlight() {
        setRule(BlockRule.SNAPCHAT_DISCOVER, false)
        openFixture("snapchat_discover_link")
        tap("Open public Discover Story")
        expect("Fixture public Discover Story")
        assertNoBlock("Snapchat Discover blocked")

        openFixture("snapchat_story")
        tap("Open fixture Spotlight")
        expect("Returned by Android Back")
        expect("Fixture friend Story")
        expectGone("Fixture Spotlight")
    }

    @Test
    fun wholeAppRulesLeaveTikTokVariantsAndAllowSwitchingAway() {
        for ((route, label) in listOf("tiktok_app" to "Fixture TikTok app", "tiktok_lite" to "Fixture TikTok Lite")) {
            setMaster(false)
            openFixture(route)
            expect(label)
            setMaster(true)
            expectGone(label)
            val launcher = defaultLauncherPackage()
            checkEventually("Automatic Home should resume the system launcher") {
                shell("dumpsys activity activities").lineSequence().any { line ->
                    ("topResumedActivity" in line || "mResumedActivity" in line) &&
                        " $launcher/" in line
                }
            }
            shell("am start -W -a android.settings.SETTINGS")
            checkEventually("Android Settings should stay usable") {
                device.currentPackageName == "com.android.settings"
            }
            assertNoBlock("TikTok blocked")
            openFixture("unrelated")
            expect("Unrelated fixture screen")
        }
    }

    @Test
    fun browserOnlyLeavesConfirmedTikTokHost() {
        for (route in listOf("browser_safe", "browser_search", "browser_lookalike", "browser_typing")) {
            openFixture(route)
            expect("Fixture article mentioning TikTok")
            assertNoBlock("TikTok website blocked")
        }
        openFixture("browser_tiktok")
        expect("Returned by Android Back")
        expect("https://example.org/tiktok.com")
        expectGone("https://www.tiktok.com/@fixture/video/123")
    }

    @Test
    fun masterRuleAndAccessibilityChangesClearAnActiveBlock() {
        openFixture("instagram_home")
        expect("Instagram feed blocked")
        setMaster(false)
        expectGone("Instagram feed blocked")
        expect("Fixture busy feed")
        setMaster(true)
        expect("Instagram feed blocked")

        setRule(BlockRule.INSTAGRAM_HOME, false)
        expectGone("Instagram feed blocked")
        expect("Fixture busy feed")
        setRule(BlockRule.INSTAGRAM_HOME, true)
        expect("Instagram feed blocked")

        restoreSecureSetting("enabled_accessibility_services", originalServices
            ?.split(':')
            ?.filterNot { ComponentName.unflattenFromString(it) == serviceComponent }
            ?.joinToString(":"))
        checkEventually("Accessibility service should disconnect") { !ServiceStatus.isConnected }
        expectGone("Instagram feed blocked")
        expect("Fixture busy feed")
        enableService()
        expect("Instagram feed blocked")
    }

    @Test
    fun repeatedContentEventsDoNotRepeatBackOnTheSamePlayer() {
        openFixture("youtube_stuck", repeatedEvents = true)
        expect("YouTube Shorts blocked")
        SystemClock.sleep(1_350)
        setRule(BlockRule.YOUTUBE_SHORTS, false)
        expectGone("YouTube Shorts blocked")
        assertTrue("Expected exactly one automatic Back", device.wait(Until.hasObject(By.desc("Back attempts 1")), TIMEOUT))
        assertFalse(device.hasObject(By.desc("Back attempts 2")))
    }

    private fun enableService() {
        val enabled = originalServices.orEmpty().split(':').filter {
            it.isNotBlank() && ComponentName.unflattenFromString(it) != serviceComponent
        } + serviceComponent.flattenToShortString()
        shell("settings put secure enabled_accessibility_services ${enabled.joinToString(":")}")
        shell("settings put secure accessibility_enabled 1")
        checkEventually("Accessibility service should connect") { ServiceStatus.isConnected }
    }

    private fun setMaster(enabled: Boolean) {
        instrumentation.runOnMainSync { preferences.masterEnabled = enabled }
    }

    private fun setRule(rule: BlockRule, enabled: Boolean) {
        instrumentation.runOnMainSync { preferences.setRuleEnabled(rule, enabled) }
    }

    private fun openFixture(route: String, repeatedEvents: Boolean = false) {
        val result = shell(
            "am start -W -f 0x10008000 -n $FIXTURE_PACKAGE/.FixtureActivity" +
                " --es route $route --ez repeated_events $repeatedEvents",
        )
        assertTrue(result, result.contains("Status: ok"))
        assertTrue("UI automation must leave Stillpoint connected", ServiceStatus.isConnected)
    }

    private fun defaultLauncherPackage(): String {
        val home = shell(
            "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME",
        )
        val component = home.lineSequence().map(String::trim)
            .lastOrNull { it.matches(Regex("[A-Za-z0-9_.]+/[A-Za-z0-9_.$]+")) }
        checkNotNull(component) { "Android did not resolve a default Home activity" }
        return component.substringBefore('/')
    }

    private fun sendReply(reply: String) {
        val input = device.findObject(By.clazz("android.widget.EditText"))
        input.text = reply
        tap("Send fixture reply")
    }

    private fun tap(text: String) {
        expect(text)
        device.findObject(By.text(text)).click()
    }

    private fun expect(text: String) {
        val found = device.wait(Until.hasObject(By.text(text)), TIMEOUT)
        assertTrue(
            "Missing visible fixture text '$text' (service connected=${ServiceStatus.isConnected})",
            found,
        )
    }

    private fun expectGone(text: String) {
        val gone = device.wait(Until.gone(By.text(text)), TIMEOUT)
        assertTrue(
            "Fixture text '$text' is still visible (service connected=${ServiceStatus.isConnected})",
            gone,
        )
    }

    private fun assertNoBlock(text: String) {
        assertFalse("Unexpected block '$text'", device.wait(Until.hasObject(By.text(text)), 250))
    }

    private fun getSecureSetting(name: String): String? =
        shell("settings get secure $name").trim().takeUnless { it == "null" || it.isBlank() }

    private fun restoreSecureSetting(name: String, value: String?) {
        if (value.isNullOrBlank()) shell("settings delete secure $name")
        else shell("settings put secure $name $value")
    }

    private fun checkEventually(message: String, predicate: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + TIMEOUT
        while (!predicate() && SystemClock.elapsedRealtime() < end) SystemClock.sleep(35)
        assertTrue(message, predicate())
    }

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command))
            .bufferedReader().use { it.readText() }

    private companion object {
        const val TIMEOUT = 10_000L
        const val FIXTURE_PACKAGE = "com.princeg16.feedblocker.fixture"
    }
}
