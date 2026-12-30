package io.github.shanki200801.uncooked.service

import io.github.shanki200801.uncooked.core.AppConfig
import io.github.shanki200801.uncooked.core.Config
import io.github.shanki200801.uncooked.core.SiteMode
import io.github.shanki200801.uncooked.core.defaultAppConfig
import io.github.shanki200801.uncooked.core.withDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val OWN = "io.github.shanki200801.uncooked"
private const val INSTAGRAM = "com.instagram.android"
private val LAUNCHERS = setOf("com.example.launcher", "com.android.launcher3")
private val BROWSERS = setOf("com.android.chrome", "com.brave.browser")

private fun config(vararg apps: AppConfig) = Config(apps.associateBy { it.pkg })

private fun scope(c: Config, coverUp: Boolean = false) = scopeFor(c, LAUNCHERS, BROWSERS, OWN, coverUp)

private fun nothingOn(pkg: String) = defaultAppConfig(pkg).copy(shorts = false, hideHomeReels = false)

class EventScopeTest {
    @Test
    fun emptyConfigGivesOnlyTheOwnPackage() {
        assertEquals(setOf(OWN), scope(config()).packages)
    }

    @Test
    fun anAppWithNothingOnIsNotIncluded() {
        assertEquals(setOf(OWN), scope(config(nothingOn(INSTAGRAM))).packages)
    }

    @Test
    fun anEnabledAppAddsItAndTheLaunchersButNoBrowsers() {
        assertEquals(setOf(OWN, INSTAGRAM) + LAUNCHERS, scope(config(defaultAppConfig(INSTAGRAM))).packages)
    }

    @Test
    fun aSiteBlockAddsBrowsersButNotTheAppItself() {
        val c = config(nothingOn(INSTAGRAM).copy(site = SiteMode.ALL))
        assertEquals(setOf(OWN) + BROWSERS + LAUNCHERS, scope(c).packages)
        assertEquals(BROWSERS, watched(c, BROWSERS))
    }

    @Test
    fun normalScopeHasStateContentAndScrollEvents() {
        val s = scope(config())
        assertEquals(0x20 or 0x800 or 0x1000, s.eventTypes)
        assertEquals(100L, s.timeoutMs)
    }

    @Test
    fun coverUpListensToAllPackagesAndWindowChanges() {
        val s = scope(config(defaultAppConfig(INSTAGRAM)), coverUp = true)
        assertNull(s.packages)
        assertEquals(0x20 or 0x800 or 0x1000 or 0x400000, s.eventTypes)
    }

    @Test
    fun supportedAppsWithoutASavedConfigGetTheirDefaults() {
        val c = config().withDefaults()
        assertEquals(defaultAppConfig(INSTAGRAM), c.apps[INSTAGRAM])
        assertEquals(6, c.apps.size)
        assertEquals(nothingOn(INSTAGRAM), config(nothingOn(INSTAGRAM)).withDefaults().apps[INSTAGRAM])
    }

    @Test
    fun aCalmScreenIsLookedAtEvery300MsAndOneBeingGuardedEvery150() {
        assertEquals(150, lookDelayMs(calm = false, sinceLookMs = 0))
        assertEquals(300, lookDelayMs(calm = true, sinceLookMs = 0))
        assertEquals(200, lookDelayMs(calm = true, sinceLookMs = 100))
    }

    /** Opening a screen that is to be blocked, after a quiet spell, is not slowed down. */
    @Test
    fun anEventAfterAQuietSpellIsLookedAtAsSoonAsEver() {
        for (since in listOf(150L, 300L, 60_000L)) assertEquals(150, lookDelayMs(calm = true, sinceLookMs = since))
    }
}
