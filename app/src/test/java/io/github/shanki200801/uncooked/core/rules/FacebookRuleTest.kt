package io.github.shanki200801.uncooked.core.rules

import io.github.shanki200801.uncooked.core.Box
import io.github.shanki200801.uncooked.core.FakeNode
import io.github.shanki200801.uncooked.core.Kind
import io.github.shanki200801.uncooked.core.Verdict
import io.github.shanki200801.uncooked.core.hugeScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val PKG = "com.facebook.katana"
private val SMALL = Box(10, 10, 100, 100)

private fun deep(node: FakeNode) = FakeNode(children = listOf(FakeNode(children = listOf(node))))

class FacebookRuleTest {
    @Test
    fun composerAttachmentDescriptionsAreBackedOutOf() {
        for (kind in listOf("STICKER", "GIF")) {
            val node = FakeNode(desc = "FbShortsComposerAttachmentComponentSpec_$kind", box = SMALL)

            assertEquals(BACK, FacebookRule.verdict(PKG, deep(node)))
        }
    }

    @Test
    fun selectedReelsTabIsBackedOutOf() {
        val reels = FakeNode(desc = "Reels, tab 2 of 6", box = SMALL, selected = true)

        assertEquals(BACK, FacebookRule.verdict(PKG, deep(reels)))
    }

    private fun tab(desc: String, selected: Boolean = false, visible: Boolean = true) =
        FakeNode(desc = desc, box = SMALL, selected = selected, visible = visible)

    private fun strip(vararg tabs: FakeNode) = FakeNode(children = tabs.toList())

    @Test
    fun selectedReelsTabTapsTheHomeTabBesideIt() {
        val reels = tab("Reels, tab 1 of 6", selected = true)
        val home = tab("Home, tab 2 of 6")

        for (tabs in listOf(strip(reels, home), strip(home, reels))) {
            assertEquals(Verdict.Tap(home, Kind.SHORTS, orBack = true), FacebookRule.verdict(PKG, deep(tabs)))
        }
    }

    @Test
    fun withoutAShowingHomeTabTheReelsTabIsBackedOutOf() {
        val hidden = tab("Home, tab 2 of 6", visible = false)
        val other = tab("Friends, tab 3 of 6")

        assertEquals(BACK, FacebookRule.verdict(PKG, strip(tab("Reels, tab 1 of 6", selected = true), hidden, other)))
    }

    @Test
    fun aHomeButtonOutsideTheTabStripIsNotTapped() {
        val reels = strip(tab("Reels, tab 1 of 6", selected = true))

        assertEquals(BACK, FacebookRule.verdict(PKG, reels, deep(tab("Home, tab 2 of 6"))))
    }

    @Test
    fun unselectedOrHiddenDescriptionsGiveNone() {
        val tab = FakeNode(desc = "Reels, tab 2 of 6", box = SMALL)
        val hidden = FakeNode(desc = "FbShortsComposerAttachmentComponentSpec_GIF", box = SMALL, visible = false)

        assertEquals(Verdict.None, FacebookRule.verdict(PKG, tab, hidden))
    }

    @Test
    fun videoPagerIsBackedOutOf() {
        assertEquals(BACK, FacebookRule.verdict(PKG, deep(videoPager())))
    }

    @Test
    fun newsFeedGivesNone() {
        assertEquals(Verdict.None, FacebookRule.verdict(PKG, videoPager(page = tall(30))))
    }

    @Test
    fun feedVideosGiveNone() {
        assertEquals(Verdict.None, FacebookRule.verdict(PKG, feedInTabPager()))
        assertEquals(Verdict.None, FacebookRule.verdict(PKG, videoPager(page = tall(75), surface = WIDE_VIDEO)))
    }

    @Test
    fun thePageMustBeALongClickableButton() {
        assertEquals(Verdict.None, FacebookRule.verdict(PKG, videoPager(longClickable = false)))
        assertEquals(Verdict.None, FacebookRule.verdict(PKG, videoPager(pageClass = "android.view.ViewGroup")))
    }

    @Test
    fun hugeTreeVisitsAtMost400Nodes() {
        val huge = hugeScreen(PKG)

        assertEquals(Verdict.None, FacebookRule.evaluate(huge, on(PKG)))
        assertTrue("fetched ${huge.fetched}", huge.fetched in 1..400)
    }

    @Test
    fun shortsOffDoesNoLookups() {
        FacebookRule.assertShortsOffDoesNothing(PKG, videoPager())
    }
}
