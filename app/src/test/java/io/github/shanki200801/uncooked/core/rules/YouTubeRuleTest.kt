package io.github.shanki200801.uncooked.core.rules

import io.github.shanki200801.uncooked.core.Box
import io.github.shanki200801.uncooked.core.FakeNode
import io.github.shanki200801.uncooked.core.Verdict
import org.junit.Assert.assertEquals
import org.junit.Test

private const val PKG = "com.google.android.youtube"

class YouTubeRuleTest {
    @Test
    fun shortsPlayerIsBackedOutOf() {
        for (id in listOf("reel_player_page_container", "reel_recycler")) {
            assertEquals(BACK, YouTubeRule.verdict(PKG, FakeNode(id, box = tall(70))))
        }
    }

    @Test
    fun smallOrHiddenPlayerGivesNone() {
        assertEquals(Verdict.None, YouTubeRule.verdict(PKG, FakeNode("reel_recycler", box = tall(69))))
        assertEquals(Verdict.None, YouTubeRule.verdict(PKG, FakeNode("reel_recycler", visible = false)))
        assertEquals(Verdict.None, YouTubeRule.verdict(PKG, FakeNode("player_view")))
    }

    @Test
    fun aSliverOfANeighbouringPlayerGivesNone() {
        assertEquals(Verdict.None, YouTubeRule.verdict(PKG, FakeNode("reel_recycler", box = Box(1079, 0, 2159, 2250))))
    }

    @Test
    fun shortsOffDoesNoLookups() {
        YouTubeRule.assertShortsOffDoesNothing(PKG, FakeNode("reel_recycler"))
    }
}
