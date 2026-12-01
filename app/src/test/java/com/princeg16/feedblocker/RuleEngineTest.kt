package com.princeg16.feedblocker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleEngineTest {
    private val engine = RuleEngine()

    @Test
    fun instagramColdHomeMatchesBeforeAnyRowsLoad() {
        assertEquals(
            BlockRule.INSTAGRAM_HOME,
            engine.detect(snapshot(INSTAGRAM, "feed_tab", "feed_timeline", selected = "feed_tab")),
        )
    }

    @Test
    fun instagramPopulatedHomeMatchesWhenTabCellHasNoSelectionFlag() {
        assertEquals(
            BlockRule.INSTAGRAM_HOME,
            engine.detect(snapshot(INSTAGRAM, "feed_tab", "action_bar_inbox_button", "row_feed_profile_header")),
        )
        assertEquals(
            BlockRule.INSTAGRAM_HOME,
            engine.detect(snapshot(INSTAGRAM, "feed_tab", "list", "row_feed_photo_profile_header", selected = "feed_tab")),
        )
    }

    @Test
    fun instagramFeedRowsOutsideHomeStayUsable() {
        assertNull(engine.detect(snapshot(INSTAGRAM, "feed_tab", "row_feed_view_group_buttons")))
        assertNull(
            engine.detect(
                snapshot(INSTAGRAM, "feed_tab", "recycler_view", "row_feed_button_like"),
            ),
        )
        val allowed = listOf(
            "direct_inbox_list",
            "direct_thread_container",
            "search_edit_text",
            "profile_header_container",
            "reel_viewer_root",
            "media_capture_button",
        )
        allowed.forEach { screen ->
            assertNull(
                screen,
                engine.detect(snapshot(INSTAGRAM, "feed_tab", "feed_timeline", screen, selected = "feed_tab")),
            )
        }
    }

    @Test
    fun instagramSharedReelMatchesEvenWithReplyBar() {
        assertEquals(
            BlockRule.INSTAGRAM_REELS,
            engine.detect(snapshot(INSTAGRAM, "clips_viewer_view_pager", "reply_bar_edittext")),
        )
        assertNull(engine.detect(snapshot(INSTAGRAM, "clips_tab", "direct_thread_container")))
        assertNull(engine.detect(snapshot(INSTAGRAM, "clips_viewer_like_button")))
        assertNull(engine.detect(snapshot(INSTAGRAM, "clips_viewer_view_pager", "reel_viewer_root")))
    }

    @Test
    fun facebookFeedCardAloneDoesNotBlockButDedicatedViewerDoes() {
        assertNull(engine.detect(snapshot(FACEBOOK, "reels_like_button", "feed_list")))
        assertEquals(
            BlockRule.FACEBOOK_REELS,
            engine.detect(snapshot(FACEBOOK, "reels_player_container", "reels_like_button")),
        )
        assertEquals(
            BlockRule.FACEBOOK_REELS,
            engine.detect(
                ScreenSnapshot(FACEBOOK, activityClassName = "com.facebook.fbshorts.viewer.activity.FbShortsViewerActivity"),
            ),
        )
    }

    @Test
    fun facebookComposerMarkerAndVideoSurfaceMustBothBePresent() {
        val composerOnly = ScreenSnapshot(FACEBOOK, facebookReelsComposerControlVisible = true)
        val videoOnly = ScreenSnapshot(FACEBOOK, facebookVideoSurfaceVisible = true)
        val playbackControlsOnly = ScreenSnapshot(FACEBOOK, facebookReelsPlaybackControlsVisible = true)
        assertNull(engine.detect(composerOnly))
        assertNull(engine.detect(videoOnly))
        assertNull(engine.detect(playbackControlsOnly))
        assertEquals(BlockRule.FACEBOOK_REELS, engine.detect(composerOnly.copy(facebookVideoSurfaceVisible = true)))
        assertEquals(
            BlockRule.FACEBOOK_REELS,
            engine.detect(playbackControlsOnly.copy(facebookVideoSurfaceVisible = true)),
        )
    }

    @Test
    fun youtubeRegularPortraitVideoAndShortsShelfStayUsable() {
        assertNull(engine.detect(snapshot(YOUTUBE, "watch_player", "player_overlay", "reel_like_button")))
        assertNull(engine.detect(snapshot(YOUTUBE, "reel_shelf", "reel_recycler")))
        assertEquals(
            BlockRule.YOUTUBE_SHORTS,
            engine.detect(snapshot(YOUTUBE, "reel_player_page_container")),
        )
        assertEquals(
            BlockRule.YOUTUBE_SHORTS,
            engine.detect(snapshot(YOUTUBE, "reel_watch_player", "reel_like_button")),
        )
    }

    @Test
    fun facebookReelsTabAndLayoutRequireIndependentPlaybackEvidence() {
        val tab = ScreenSnapshot(FACEBOOK, facebookReelsTabSelected = true)
        val toolbar = ScreenSnapshot(FACEBOOK, facebookReelsToolbarAndActionsVisible = true)
        val pager = ScreenSnapshot(FACEBOOK, facebookReelsPagerAndActionVisible = true)

        assertNull(engine.detect(tab))
        assertNull(engine.detect(toolbar))
        assertNull(engine.detect(pager))
        assertNull(engine.detect(ScreenSnapshot(FACEBOOK, facebookVideoSurfaceVisible = true)))
        assertEquals(BlockRule.FACEBOOK_REELS, engine.detect(tab.copy(facebookVideoSurfaceVisible = true)))
        assertEquals(BlockRule.FACEBOOK_REELS, engine.detect(tab.copy(facebookReelsToolbarAndActionsVisible = true)))
        assertEquals(BlockRule.FACEBOOK_REELS, engine.detect(toolbar.copy(facebookVideoSurfaceVisible = true)))
        assertEquals(BlockRule.FACEBOOK_REELS, engine.detect(pager.copy(facebookVideoSurfaceVisible = true)))
    }

    @Test
    fun snapchatStoryAndSpotlightTabAloneStayUsable() {
        assertNull(engine.detect(snapshot(SNAPCHAT, "opera_viewer", "spotlight_tab")))
        assertEquals(BlockRule.SNAPCHAT_SPOTLIGHT, engine.detect(snapshot(SNAPCHAT, "spotlight_container")))
        assertEquals(
            BlockRule.SNAPCHAT_SPOTLIGHT,
            engine.detect(snapshot(SNAPCHAT, "spotlight_player_view", "spotlight_favorite_button")),
        )
    }

    @Test
    fun snapchatDiscoverPlaybackRequiresPublisherControlInsideTheStoryViewer() {
        val viewer = snapshot(SNAPCHAT, "opera_viewer")
        assertNull(engine.detect(viewer))
        assertNull(engine.detect(ScreenSnapshot(SNAPCHAT, snapchatPublicStoryControlsVisible = true)))

        val publisher = viewer.copy(snapchatPublicStoryControlsVisible = true)
        assertEquals(BlockRule.SNAPCHAT_DISCOVER, engine.detect(publisher))
        assertTrue(engine.isSnapchatDiscoverPlayback(publisher))
        assertFalse(engine.isSnapchatDiscoverPlayback(publisher.copy(packageName = UNKNOWN_APP)))

        val spotlight = publisher.copy(visibleResourceIds = publisher.visibleResourceIds + "$SNAPCHAT:id/spotlight_container")
        assertEquals(BlockRule.SNAPCHAT_SPOTLIGHT, engine.detect(spotlight))
    }

    @Test
    fun snapchatDiscoverFeedRequiresAnIdentifiedCardRegionAndYieldsToTheStoryViewer() {
        val card = snapshot(SNAPCHAT, "df_large_story")
        assertNull(engine.detect(card))
        assertNull(engine.detect(ScreenSnapshot(SNAPCHAT, snapchatDiscoverFeedRegionVisible = true)))

        val discover = card.copy(snapchatDiscoverFeedRegionVisible = true)
        assertEquals(BlockRule.SNAPCHAT_DISCOVER, engine.detect(discover))
        assertFalse(engine.isSnapchatDiscoverPlayback(discover))
        val friend = discover.copy(visibleResourceIds = discover.visibleResourceIds + "$SNAPCHAT:id/opera_viewer")
        assertNull(engine.detect(friend))

        val valdiIds = setOf("content_discover/small_story_card", "content_discover/large_story_card")
        val virtualCards = discover.copy(visibleResourceIds = valdiIds)
        assertTrue(engine.selectorResourceIds(SNAPCHAT).containsAll(valdiIds))
        assertEquals(BlockRule.SNAPCHAT_DISCOVER, engine.detect(virtualCards))
        assertNull(engine.detect(virtualCards.copy(packageName = UNKNOWN_APP)))
        assertNull(engine.detect(virtualCards.copy(visibleResourceIds = setOf("content_discover/unrelated"))))
    }

    @Test
    fun selectorCannotCrossPackageBoundary() {
        val instagramViewer = snapshot(INSTAGRAM, "clips_viewer_view_pager")
        assertNull(engine.detect(instagramViewer.copy(packageName = UNKNOWN_APP)))
        assertNull(engine.detect(instagramViewer.copy(packageName = YOUTUBE)))
        assertNull(engine.detect(ScreenSnapshot(UNKNOWN_APP, activityClassName = "FbShortsViewerActivity")))
        assertTrue(engine.selectorResourceIds(YOUTUBE).contains("$YOUTUBE:id/reel_player_page_container"))
        assertFalse(engine.selectorResourceIds(YOUTUBE).contains("$INSTAGRAM:id/clips_viewer_view_pager"))
    }

    @Test
    fun tiktokAndLitePackagesBlockWithoutReadingTheTree() {
        listOf(
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.zhiliaoapp.musically.go",
            "com.ss.android.ugc.trill.go",
            "com.tiktok.lite.go",
        ).forEach { packageName ->
            assertEquals(packageName, BlockRule.TIKTOK_APP, engine.detect(ScreenSnapshot(packageName)))
            assertTrue(engine.isKnownTarget(packageName))
            assertFalse(engine.requiresTree(packageName))
        }
        assertFalse(engine.isKnownTarget("com.zhiliaoapp.musically.unrelated"))
        assertNull(engine.detect(ScreenSnapshot("com.ss.android.ugc.aweme")))
    }

    @Test
    fun tiktokCanonicalAndShortLinkHostsBlockInKnownBrowsers() {
        val addresses = listOf(
            "https://www.tiktok.com/@creator/video/123",
            "https://VM.TIKTOK.COM:443/abc/",
            "www.tiktok.com/",
            "vt.tiktok.com/example",
            "tiktok.com.",
            "http://tiktok.com",
        )
        addresses.forEach { address ->
            assertEquals(address, BlockRule.TIKTOK_WEB, engine.detect(browserSnapshot(address)))
        }
        assertTrue(engine.browserAddressBarIds(CHROME).contains("$CHROME:id/url_bar"))
        assertTrue(engine.requiresTree(CHROME))
    }

    @Test
    fun referencesSearchesAndLookalikesDoNotBlock() {
        val addresses = listOf(
            "https://example.org/about-tiktok.com",
            "https://www.google.com/search?q=tiktok.com",
            "what is tiktok.com",
            "https://tiktok.com.evil.example/",
            "https://evil-tiktok.com/",
            "https://www.tiktоk.com/", // Cyrillic o
            "https://tiktok.com@evil.example/",
            "https://evil.example@tiktok.com/",
            "https://evil.example\\@tiktok.com/",
            "https://tiktok.com:65536/",
            "https://tiktok.com:0/",
            "https://tiktok.com…",
            "javascript://tiktok.com",
            "intent://tiktok.com",
        )
        addresses.forEach { address -> assertNull(address, engine.detect(browserSnapshot(address))) }
    }

    @Test
    fun hostnameFromAnUnrecognizedBrowserOrAppIsIgnored() {
        assertNull(engine.browserHost(UNKNOWN_APP, "https://tiktok.com"))
        assertNull(engine.detect(ScreenSnapshot(UNKNOWN_APP, browserHostname = "tiktok.com")))
    }

    @Test
    fun firefoxComposeDisplayMayContainSearchTermsAndIsNeverReadAsAUrl() {
        val trustedIds = engine.browserAddressBarIds(FIREFOX)
        assertTrue("$FIREFOX:id/mozac_browser_toolbar_url_view" in trustedIds)

        // Firefox 161 shares the display origin semantics between URLs and committed searches.
        val ambiguousTags = listOf("ADDRESSBAR_URL", "ADDRESSBAR_URL_BOX", "ADDRESSBAR_SEARCH_BOX", "ADDRESSBAR_EDIT_MODE")
        ambiguousTags.forEach { tag ->
            assertFalse(tag, tag in trustedIds)
            assertFalse(tag, "$FIREFOX:id/$tag" in trustedIds)
        }
    }

    private fun browserSnapshot(address: String): ScreenSnapshot =
        ScreenSnapshot(CHROME, browserHostname = engine.browserHost(CHROME, address))

    private fun snapshot(
        packageName: String,
        vararg visible: String,
        selected: String? = null,
    ): ScreenSnapshot = ScreenSnapshot(
        packageName = packageName,
        visibleResourceIds = visible.mapTo(mutableSetOf()) { "$packageName:id/$it" },
        selectedResourceIds = selected?.let { setOf("$packageName:id/$it") }.orEmpty(),
    )

    companion object {
        private const val INSTAGRAM = "com.instagram.android"
        private const val FACEBOOK = "com.facebook.katana"
        private const val YOUTUBE = "com.google.android.youtube"
        private const val SNAPCHAT = "com.snapchat.android"
        private const val CHROME = "com.android.chrome"
        private const val FIREFOX = "org.mozilla.firefox"
        private const val UNKNOWN_APP = "com.example.unknown"
    }
}
