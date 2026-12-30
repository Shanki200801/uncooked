package io.github.shanki200801.uncooked.core.rules

import io.github.shanki200801.uncooked.core.Box
import io.github.shanki200801.uncooked.core.FakeScreen
import io.github.shanki200801.uncooked.core.Verdict
import io.github.shanki200801.uncooked.core.H
import io.github.shanki200801.uncooked.core.hugeScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val PKG = "com.reddit.frontpage"
private val NARROW = Box(0, 0, 900, H)

class RedditRuleTest {
    @Test
    fun videoPagerIsBackedOutOf() {
        assertEquals(BACK, RedditRule.verdict(PKG, videoPager()))
        assertEquals(BACK, RedditRule.verdict(PKG, videoPager(surfaceClass = "android.view.TextureView")))
    }

    @Test
    fun anyMissingPartOfTheShapeGivesNone() {
        val broken = listOf(
            videoPager(list = tall(74)),
            videoPager(list = NARROW),
            videoPager(page = tall(74)),
            videoPager(page = NARROW),
            videoPager(surface = NARROW),
            videoPager(surfaceClass = "android.view.View"),
            videoPager(scrollable = false),
            videoPager(visible = false),
            videoPager(surface = tall(74)),
            videoPager(listClass = "android.widget.ScrollView"),
            videoPager(listId = "tab_pager"),
        )

        for ((i, pager) in broken.withIndex()) {
            assertEquals("case $i", Verdict.None, RedditRule.verdict(PKG, pager))
        }
    }

    @Test
    fun feedVideosGiveNone() {
        assertEquals(Verdict.None, RedditRule.verdict(PKG, feedInTabPager()))
        assertEquals(Verdict.None, RedditRule.verdict(PKG, videoPager(page = tall(75), surface = WIDE_VIDEO)))
    }

    @Test
    fun thePageNeedsNoButton() {
        assertEquals(BACK, RedditRule.verdict(PKG, videoPager(pageClass = "android.view.ViewGroup", longClickable = false)))
    }

    @Test
    fun emptyTreeGivesNone() {
        assertEquals(Verdict.None, RedditRule.evaluate(FakeScreen(PKG, null), on(PKG)))
    }

    @Test
    fun hugeTreeVisitsAtMost400Nodes() {
        val huge = hugeScreen(PKG)

        assertEquals(Verdict.None, RedditRule.evaluate(huge, on(PKG)))
        assertTrue("fetched ${huge.fetched}", huge.fetched in 1..400)
    }

    @Test
    fun shortsOffDoesNoLookups() {
        RedditRule.assertShortsOffDoesNothing(PKG, videoPager())
    }
}
