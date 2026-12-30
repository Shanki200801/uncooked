package io.github.shanki200801.uncooked.core.rules

import io.github.shanki200801.uncooked.core.Box
import io.github.shanki200801.uncooked.core.FakeNode
import io.github.shanki200801.uncooked.core.Verdict
import io.github.shanki200801.uncooked.core.W
import org.junit.Assert.assertEquals
import org.junit.Test

private const val PKG = "com.snapchat.android"

class SnapchatRuleTest {
    @Test
    fun spotlightIsBackedOutOf() {
        assertEquals(BACK, SnapchatRule.verdict(PKG, FakeNode("spotlight_container")))
    }

    @Test
    fun spotlightOffScreenGivesNone() {
        val aside = FakeNode("spotlight_container", box = Box(W, 0, 2 * W, 100))

        assertEquals(Verdict.None, SnapchatRule.verdict(PKG, aside))
        assertEquals(Verdict.None, SnapchatRule.verdict(PKG, FakeNode("chat_list")))
    }

    @Test
    fun shortsOffDoesNoLookups() {
        SnapchatRule.assertShortsOffDoesNothing(PKG, FakeNode("spotlight_container"))
    }
}
