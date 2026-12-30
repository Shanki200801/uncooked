package io.github.shanki200801.uncooked.core.rules

import io.github.shanki200801.uncooked.core.Box
import io.github.shanki200801.uncooked.core.FakeNode
import io.github.shanki200801.uncooked.core.Kind
import io.github.shanki200801.uncooked.core.Verdict
import org.junit.Assert.assertEquals
import org.junit.Test

private const val PKG = "com.zhiliaoapp.musically"

class TikTokRuleTest {
    @Test
    fun playerIsCoveredWithItsBoxClippedToTheScreen() {
        val player = FakeNode("player_view", box = Box(-20, 100, 1000, 1600))

        assertEquals(Verdict.Cover(Box(0, 100, 1000, 1600), Kind.SHORTS), TikTokRule.verdict(PKG, player))
    }

    @Test
    fun smallOrHiddenPlayerGivesNone() {
        assertEquals(Verdict.None, TikTokRule.verdict(PKG, FakeNode("player_view", box = tall(59))))
        assertEquals(Verdict.None, TikTokRule.verdict(PKG, FakeNode("player_view", visible = false)))
    }

    @Test
    fun aSliverOfANeighbouringPlayerGivesNone() {
        assertEquals(Verdict.None, TikTokRule.verdict(PKG, FakeNode("player_view", box = Box(1079, 0, 2159, 2250))))
    }

    @Test
    fun shortsOffDoesNoLookups() {
        TikTokRule.assertShortsOffDoesNothing(PKG, FakeNode("player_view"))
    }
}
