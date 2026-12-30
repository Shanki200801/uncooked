package io.github.shanki200801.uncooked.core.rules

import io.github.shanki200801.uncooked.core.Guarded
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RulesTest {
    @Test
    fun everyGuardedAppHasItsOwnRule() {
        assertEquals(
            listOf(InstagramRule, YouTubeRule, RedditRule, TikTokRule, FacebookRule, SnapchatRule),
            Guarded.entries.map { ruleFor(it.pkg) },
        )
    }

    @Test
    fun unknownPackageHasNoRule() {
        assertNull(ruleFor("com.example.other"))
    }
}
