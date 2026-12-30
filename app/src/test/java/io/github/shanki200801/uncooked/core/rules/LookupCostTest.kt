package io.github.shanki200801.uncooked.core.rules

import io.github.shanki200801.uncooked.core.AppConfig
import io.github.shanki200801.uncooked.core.FeedMode
import io.github.shanki200801.uncooked.core.Verdict
import io.github.shanki200801.uncooked.core.defaultAppConfig
import io.github.shanki200801.uncooked.core.outline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val INSTAGRAM = "com.instagram.android"

private val DEFAULTS = defaultAppConfig(INSTAGRAM)
private val SHORTS_ONLY = DEFAULTS.copy(hideHomeReels = false)
private val FEED_COVER = DEFAULTS.copy(feed = FeedMode.COVER)

/**
 * The id lookups one look costs on Home screens recorded on a phone. Each is a call into the app, made
 * several times a second while scrolling, and is what most of a look's time goes to.
 */
class LookupCostTest {
    private fun cost(name: String, c: AppConfig, ceiling: Int): Verdict {
        val screen = outline(name)
        val verdict = InstagramRule.evaluate(screen, c)
        assertTrue("$name took ${screen.byIdCalls} lookups", screen.byIdCalls <= ceiling)
        return verdict
    }

    @Test
    fun hidingReelsOnHomeAsksFourIdsWhileNoneIsInView() {
        assertEquals(Verdict.None, cost("ig-home-photo", DEFAULTS, ceiling = 4))
    }

    @Test
    fun coveringAReelOnHomeAsksWhichScreenItIsAndWhatIsOverIt() {
        for (name in listOf("ig-home-reels-row", "ig-home-reels-row-partly")) {
            assertTrue(cost(name, DEFAULTS, ceiling = 13) is Verdict.Cover)
        }
    }

    @Test
    fun blockingShortsAloneAsksOneId() {
        for (name in listOf("ig-home-photo", "ig-home-reels-row")) {
            assertEquals(Verdict.None, cost(name, SHORTS_ONLY, ceiling = 1))
        }
    }

    @Test
    fun coveringTheFeed() {
        assertTrue(cost("ig-home-photo", FEED_COVER, ceiling = 12) is Verdict.Cover)
    }
}
