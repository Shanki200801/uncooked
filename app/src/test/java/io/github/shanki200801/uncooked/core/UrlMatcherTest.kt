package io.github.shanki200801.uncooked.core

import org.junit.Assert.assertEquals
import org.junit.Test

class UrlMatcherTest {
    private fun apps(mode: SiteMode) = Guarded.entries.map { defaultAppConfig(it.pkg).copy(site = mode) }

    private fun assertMatches(expected: Guarded?, mode: SiteMode, vararg texts: String) {
        for (text in texts) assertEquals(text, expected, matchUrl(text, focused = false, apps(mode)))
    }

    @Test
    fun shortVideoPathsMatch() {
        assertMatches(
            Guarded.INSTAGRAM, SiteMode.SHORTS,
            "https://www.instagram.com/reels/x", "instagram.com/reel/abc?x=1", "instagram.com/reels",
            "instagram.com/reels/", "instagram.com/reels#top", "instagram.com/reels?a=b",
        )
        assertMatches(Guarded.YOUTUBE, SiteMode.SHORTS, "m.youtube.com/shorts/1")
        assertMatches(Guarded.FACEBOOK, SiteMode.SHORTS, "facebook.com/watch?v=1", "facebook.com/reel/1")
        assertMatches(Guarded.SNAPCHAT, SiteMode.SHORTS, "www.snapchat.com/spotlight")
    }

    @Test
    fun urlInTheQueryOrFragmentIsNotTheScheme() {
        assertMatches(Guarded.INSTAGRAM, SiteMode.SHORTS, "instagram.com/reels?u=https://a.b")
        assertMatches(Guarded.YOUTUBE, SiteMode.SHORTS, "youtube.com/shorts/abc#://")
        assertMatches(Guarded.INSTAGRAM, SiteMode.ALL, "instagram.com/?u=https://a.b")
    }

    @Test
    fun otherPagesDoNotMatchInShortsMode() {
        assertMatches(
            null, SiteMode.SHORTS,
            "instagram.com/direct/inbox", "instagram.com", "https://www.instagram.com/",
            "instagram.com/reelsfoo", "instagram.com/p/reels", "youtu.be/x",
            "instagram.com?next=/reels", "reddit.com/r/all", "reddit.com/shorts",
        )
    }

    @Test
    fun allOfTikTokButMessagesIsShortVideo() {
        assertMatches(
            Guarded.TIKTOK, SiteMode.SHORTS,
            "tiktok.com", "https://www.tiktok.com/", "tiktok.com/@a/video/1", "tiktok.com/messagesfoo",
        )
        assertMatches(null, SiteMode.SHORTS, "tiktok.com/messages", "tiktok.com/messages/1?x=y")
    }

    @Test
    fun wholeSiteMatchesAnyPathAndSubdomain() {
        assertMatches(
            Guarded.INSTAGRAM, SiteMode.ALL,
            "instagram.com", "  HTTPS://WWW.Instagram.COM/direct/inbox  ", "help.instagram.com/x",
            "instagram.com:443/", "http://instagram.com.", "user:pw@instagram.com",
        )
        assertMatches(Guarded.YOUTUBE, SiteMode.ALL, "youtu.be/x", "m.youtube.com")
        assertMatches(Guarded.REDDIT, SiteMode.ALL, "old.reddit.com/r/all", "redd.it/abc")
        assertMatches(Guarded.TIKTOK, SiteMode.ALL, "tiktok.com/messages")
    }

    @Test
    fun lookalikesAndSearchesNeverMatch() {
        assertMatches(
            null, SiteMode.ALL,
            "notinstagram.com", "instagram.com.evil.com", "google.com/search?q=instagram.com",
            "evil.com/instagram.com", "evil.com#@instagram.com", "evil.com\\@instagram.com",
            "https://instagram.com@evil.com", "https://instagram.com:443@evil.com/reels",
            "instagram.com login", "what is instagram.com", "ftp://instagram.com",
            "evil.com/?u=https://instagram.com", "instagram", "", "   ",
        )
    }

    @Test
    fun focusedBarNeverMatches() {
        assertEquals(null, matchUrl("instagram.com", focused = true, apps(SiteMode.ALL)))
    }

    @Test
    fun onlyTheSiteSettingOfAConfiguredAppCounts() {
        assertMatches(null, SiteMode.OFF, "instagram.com/reels", "tiktok.com")
        assertEquals(null, matchUrl("instagram.com", focused = false, emptyList()))
    }
}
