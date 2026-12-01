package com.princeg16.feedblocker

import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

internal enum class BlockRule {
    INSTAGRAM_HOME,
    INSTAGRAM_REELS,
    FACEBOOK_REELS,
    YOUTUBE_SHORTS,
    SNAPCHAT_SPOTLIGHT,
    SNAPCHAT_DISCOVER,
    TIKTOK_APP,
    TIKTOK_WEB,
}

/**
 * A momentary observation of the active app window. The service filters out invisible nodes and
 * retains only known resource IDs, narrow player signals and a parsed browser hostname.
 */
internal data class ScreenSnapshot(
    val packageName: String,
    val visibleResourceIds: Set<String> = emptySet(),
    val selectedResourceIds: Set<String> = emptySet(),
    val browserHostname: String? = null,
    val activityClassName: String? = null,
    val facebookReelsComposerControlVisible: Boolean = false,
    val facebookVideoSurfaceVisible: Boolean = false,
    val facebookReelsPlaybackControlsVisible: Boolean = false,
    val facebookReelsTabSelected: Boolean = false,
    val facebookReelsToolbarAndActionsVisible: Boolean = false,
    val facebookReelsPagerAndActionVisible: Boolean = false,
    val snapchatPublicStoryControlsVisible: Boolean = false,
    val snapchatDiscoverFeedRegionVisible: Boolean = false,
)

internal class RuleEngine {
    fun detect(screen: ScreenSnapshot): BlockRule? = when (screen.packageName) {
        INSTAGRAM -> when {
            screen.matches(instagramReels) && !screen.has("reel_viewer_root") ->
                BlockRule.INSTAGRAM_REELS
            isInstagramHome(screen) -> BlockRule.INSTAGRAM_HOME
            else -> null
        }
        FACEBOOK -> BlockRule.FACEBOOK_REELS.takeIf {
            screen.matches(facebookReels) ||
                screen.activityClassName == FACEBOOK_REELS_VIEWER ||
                (screen.facebookReelsTabSelected && screen.facebookReelsToolbarAndActionsVisible) ||
                (screen.facebookVideoSurfaceVisible &&
                    (screen.facebookReelsComposerControlVisible || screen.facebookReelsPlaybackControlsVisible ||
                        screen.facebookReelsTabSelected || screen.facebookReelsToolbarAndActionsVisible ||
                        screen.facebookReelsPagerAndActionVisible))
        }
        YOUTUBE -> BlockRule.YOUTUBE_SHORTS.takeIf { screen.matches(youtubeShorts) }
        SNAPCHAT -> when {
            screen.matches(snapchatSpotlight) -> BlockRule.SNAPCHAT_SPOTLIGHT
            isSnapchatDiscoverPlayback(screen) || isSnapchatDiscoverFeed(screen) ->
                BlockRule.SNAPCHAT_DISCOVER
            else -> null
        }
        in tiktokPackages -> BlockRule.TIKTOK_APP
        in addressBars -> BlockRule.TIKTOK_WEB.takeIf { isTikTokHost(screen.browserHostname) }
        else -> null
    }

    fun isKnownTarget(packageName: String): Boolean =
        requiresTree(packageName) || packageName in tiktokPackages

    fun requiresTree(packageName: String): Boolean =
        packageName in selectorIds || packageName in addressBars

    fun selectorResourceIds(packageName: String): Set<String> =
        selectorIds[packageName] ?: browserAddressBarIds(packageName)

    fun browserAddressBarIds(packageName: String): Set<String> = addressBars[packageName].orEmpty()

    fun isSnapchatDiscoverPlayback(screen: ScreenSnapshot): Boolean =
        screen.packageName == SNAPCHAT && screen.has(SNAPCHAT_STORY_VIEWER) &&
            screen.snapchatPublicStoryControlsVisible

    fun browserHost(packageName: String, addressText: String): String? {
        if (packageName !in addressBars) return null

        val address = addressText.trim()
        if (address.isEmpty() || address.any { it.isWhitespace() || it == '\\' }) return null

        // Browser chrome may omit the scheme. URI validates the authority and separates it from
        // the path, query and fragment. This consumes no page text or editable address content.
        val url = if (schemePrefix.containsMatchIn(address)) address else "https://$address"
        val uri = try {
            URI(url)
        } catch (_: URISyntaxException) {
            return null
        }

        if (!uri.scheme.equals("http", ignoreCase = true) &&
            !uri.scheme.equals("https", ignoreCase = true)
        ) return null
        if (uri.rawUserInfo != null || !(uri.port == -1 || uri.port in 1..65535)) return null
        return uri.host?.let(::normalizeHost)
    }

    private fun isInstagramHome(screen: ScreenSnapshot): Boolean {
        if (!screen.has("feed_tab") || instagramOtherSurfaces.any { screen.has(it) }) return false

        val homeTabSelected = screen.hasSelected("feed_tab")
        val feedSurface = instagramFeedSurfaces.any { screen.has(it) }
        val feedRow = instagramFeedRows.any { screen.has(it) }
        val ownFeedSurface = screen.has("feed_timeline")
        val homeHeader = instagramHomeHeaders.any { screen.has(it) }

        return (homeTabSelected && (ownFeedSurface || (feedSurface && feedRow))) ||
            (feedRow && homeHeader)
    }

    private fun isSnapchatDiscoverFeed(screen: ScreenSnapshot): Boolean =
        !screen.has(SNAPCHAT_STORY_VIEWER) && screen.snapchatDiscoverFeedRegionVisible &&
            screen.visibleResourceIds.any(snapchatDiscoverCardIds::contains)

    private fun isTikTokHost(host: String?): Boolean {
        val normalized = host?.let(::normalizeHost) ?: return false
        return normalized == "tiktok.com" || normalized.endsWith(".tiktok.com")
    }

    private fun normalizeHost(host: String): String = host.removeSuffix(".").lowercase(Locale.ROOT)

    private fun ScreenSnapshot.matches(patterns: List<Set<String>>): Boolean =
        patterns.any { pattern -> pattern.all { has(it) } }

    private fun ScreenSnapshot.has(id: String): Boolean = "$packageName:id/$id" in visibleResourceIds

    private fun ScreenSnapshot.hasSelected(id: String): Boolean =
        "$packageName:id/$id" in selectedResourceIds

    companion object {
        private const val INSTAGRAM = "com.instagram.android"
        private const val FACEBOOK = "com.facebook.katana"
        private const val FACEBOOK_REELS_VIEWER = "com.facebook.fbshorts.viewer.activity.FbShortsViewerActivity"
        private const val YOUTUBE = "com.google.android.youtube"
        private const val SNAPCHAT = "com.snapchat.android"
        const val SNAPCHAT_STORY_VIEWER = "opera_viewer"
        const val SNAPCHAT_PUBLISHER_FOOTER = "Tap to view the full Story"
        const val SNAPCHAT_PUBLIC_PROFILE = "View Profile"
        val snapchatPublicAddLabels = setOf("Add", "+ Add")
        private val schemePrefix = Regex("^[A-Za-z][A-Za-z0-9+.-]*://")

        private val tiktokPackages = setOf(
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.zhiliaoapp.musically.go",
            "com.ss.android.ugc.trill.go",
            "com.tiktok.lite.go",
        )

        private val addressBars = listOf(
            "com.android.chrome",
            "com.chrome.beta",
            "com.chrome.dev",
            "com.chrome.canary",
            "com.brave.browser",
        ).associateWith { setOf("$it:id/url_bar") } +
            ("org.mozilla.firefox" to setOf("org.mozilla.firefox:id/mozac_browser_toolbar_url_view"))

        val instagramFeedSurfaces = setOf(
            "feed_timeline",
            "feed_list",
            "recycler_view",
            "refreshable_container",
            "layout_listview_parent_container",
            "list",
        )
        val instagramInboxButtons = setOf(
            "action_bar_inbox_button",
            "action_bar_button_inbox",
            "action_bar_direct_button",
            "action_bar_button_direct",
            "direct_tab",
            "inbox_tab",
            "inbox_button",
        )
        private val instagramHomeHeaders =
            instagramInboxButtons.filter { it.startsWith("action_bar_") } +
                listOf("action_bar_logo", "instagram_wordmark")
        private val instagramFeedRows = setOf(
            "row_feed_view_group_buttons",
            "row_feed_profile_header",
            "row_feed_photo_profile_header",
            "row_feed_button_like",
        )
        private val instagramOtherSurfaces = setOf(
            "direct_inbox_action_bar",
            "direct_inbox_list",
            "inbox_refreshable_thread_list_recyclerview",
            "direct_message_list",
            "direct_thread_container",
            "direct_thread_list",
            "row_thread_composer",
            "row_thread_composer_edittext",
            "direct_thread_toolbar",
            "explore_action_bar",
            "search_edit_text",
            "search_query_edit_text",
            "profile_header_container",
            "reel_viewer_root",
            "reel_viewer_container",
            "media_capture_button",
        )
        private val instagramReels = listOf(
            setOf("clips_viewer_view_pager"),
            setOf("clips_viewer_video_container", "clips_viewer_like_button"),
        )
        private val facebookReels = listOf(
            setOf("reels_player_container", "reels_like_button"),
        )
        val facebookReelsComposerControls = setOf(
            "FbShortsComposerAttachmentComponentSpec_STICKER",
            "FbShortsComposerAttachmentComponentSpec_GIF",
        )
        // These exact labels belong to app controls, with a full-size video surface
        // also required. The bit flags let capture discard descriptions immediately.
        val facebookReelsPlaybackControls = mapOf(
            "Like reel" to 1,
            "Unlike reel" to 1,
            "Comment on reel" to 2,
            "Share reel" to 4,
        )
        const val FACEBOOK_REELS_ALL_PLAYBACK_CONTROLS = 7
        private val youtubeShorts = listOf(
            setOf("reel_player_page_container"),
            setOf("reel_watch_player", "reel_like_button"),
            setOf("reel_watch_fragment_root", "reel_recycler"),
        )
        private val snapchatSpotlight = listOf(
            setOf("spotlight_container"),
            setOf("spotlight_player_view", "spotlight_favorite_button"),
        )
        // Valdi publishes these literal IDs, without the Android package prefix.
        val snapchatDiscoverCardIds = setOf(
            "$SNAPCHAT:id/df_large_story",
            "content_discover/large_story_card",
            "content_discover/small_story_card",
            "content_discover/promoted_story_card",
        )
        val snapchatDiscoverFeedHeadings = setOf("Discover", "For You")
        val snapchatOtherStoriesHeadings = setOf("Friends", "Following", "Subscriptions")

        private val selectorIds = mapOf(
            INSTAGRAM to resourceIds(
                INSTAGRAM,
                setOf("feed_tab") + instagramReels.flatten() + instagramFeedSurfaces +
                    instagramInboxButtons + instagramHomeHeaders + instagramFeedRows + instagramOtherSurfaces,
            ),
            FACEBOOK to resourceIds(FACEBOOK, facebookReels.flatten()),
            YOUTUBE to resourceIds(YOUTUBE, youtubeShorts.flatten()),
            SNAPCHAT to resourceIds(
                SNAPCHAT,
                snapchatSpotlight.flatten() + SNAPCHAT_STORY_VIEWER,
            ) + snapchatDiscoverCardIds,
        )

        private fun resourceIds(packageName: String, names: Iterable<String>): Set<String> =
            names.mapTo(mutableSetOf()) { "$packageName:id/$it" }
    }
}
