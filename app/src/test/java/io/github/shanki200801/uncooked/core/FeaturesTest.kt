package io.github.shanki200801.uncooked.core

import org.junit.Assert.assertEquals
import org.junit.Test

class FeaturesTest {
    private val off = defaultAppConfig("x").copy(shorts = false)

    @Test fun nothingSwitchedOnIsNoFeature() {
        assertEquals(emptyList<Feature>(), off.features())
        // Breaks only lift blocks, and these two options only change another one.
        val lifting = off.copy(breaks = listOf(BreakRange(setOf(1), 0, 60)), allowDmReels = true, customScrollMin = 9)
        assertEquals(emptyList<Feature>(), lifting.features())
    }

    @Test fun featuresComeInTheOrderOfTheCards() {
        val all = off.copy(
            fullBlock = true, site = SiteMode.ALL, scroll = ScrollMode.GENTLE, mindfulOpen = true, explore = true,
            comments = true, stories = true, feed = FeedMode.COVER, hideHomeReels = true, shorts = true,
        )
        assertEquals(Feature.entries, all.features())
    }

    @Test fun defaultsOfInstagram() {
        val features = defaultAppConfig(Guarded.INSTAGRAM.pkg).features()
        assertEquals(listOf(Feature.SHORTS, Feature.HOME_REELS), features)
    }
}
