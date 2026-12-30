package io.github.shanki200801.uncooked.core.rules

import io.github.shanki200801.uncooked.core.AppRule
import io.github.shanki200801.uncooked.core.Box
import io.github.shanki200801.uncooked.core.FakeNode
import io.github.shanki200801.uncooked.core.Kind
import io.github.shanki200801.uncooked.core.Verdict
import io.github.shanki200801.uncooked.core.defaultAppConfig
import io.github.shanki200801.uncooked.core.outline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val INSTAGRAM = "com.instagram.android"
private const val FACEBOOK = "com.facebook.katana"
private const val TAB_BAR_TOP = 2498

/** The rules on whole screens recorded on a phone, and how much of the node budget each one takes. */
class RecordedScreensTest {
    private val homeReels = defaultAppConfig(INSTAGRAM).copy(shorts = true, hideHomeReels = true)

    private fun check(rule: AppRule, name: String, pkg: String, expected: Verdict, fetched: Int) {
        val screen = outline(name)
        assertEquals(pkg, screen.pkg)
        assertEquals(expected, rule.evaluate(screen, if (pkg == INSTAGRAM) homeReels else on(pkg)))
        println("$name fetched ${screen.fetched} of 400")
        assertTrue("$name fetched ${screen.fetched}", screen.fetched <= fetched)
    }

    @Test
    fun instagramReelsRowIsCoveredExactly() {
        val row = Verdict.Cover(Box(0, 1888, 1220, TAB_BAR_TOP), Kind.HOME_REELS)

        check(InstagramRule, "ig-home-reels-row", INSTAGRAM, row, fetched = 100)
    }

    @Test
    fun instagramReelsRowScrolledHalfAwayIsCoveredExactly() {
        val row = Verdict.Cover(Box(0, 128, 1220, 1104), Kind.HOME_REELS)

        check(InstagramRule, "ig-home-reels-row-partly", INSTAGRAM, row, fetched = 100)
    }

    @Test
    fun instagramPhotoFeedIsNotCovered() {
        check(InstagramRule, "ig-home-photo", INSTAGRAM, Verdict.None, fetched = 100)
    }

    @Test
    fun facebookReelsTabTapsTheHomeTab() {
        val screen = outline("fb-reels-tab")

        val verdict = FacebookRule.evaluate(screen, on(FACEBOOK))

        val tap = verdict as Verdict.Tap
        assertEquals("Home,", tap.node.desc)
        assertEquals(Box(204, 252, 408, 376), tap.node.box)
        assertEquals(Kind.SHORTS, tap.kind)
        assertTrue(tap.orBack)
        println("fb-reels-tab fetched ${screen.fetched} of 400")
        assertTrue("fetched ${screen.fetched}", screen.fetched <= 100)
    }

    @Test
    fun facebookHomeGivesNone() {
        check(FacebookRule, "fb-home-tab", FACEBOOK, Verdict.None, fetched = 200)
        check(FacebookRule, "fb-home-scrolled", FACEBOOK, Verdict.None, fetched = 200)
    }

    @Test
    fun youTubeShortsPlayerIsBackedOutOf() {
        check(YouTubeRule, "yt-shorts", "com.google.android.youtube", BACK, fetched = 0)
    }
}
