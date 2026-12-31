package io.github.shanki200801.uncooked.core

import org.junit.Assert.assertEquals
import org.junit.Test

class TileTest {
    private fun tap(action: TileAction, running: Boolean = true, paused: Boolean = false, locked: Boolean = false) =
        tileTap(action, running, paused, locked)

    @Test
    fun aServiceThatIsOffCanOnlyBeSwitchedOnInSettings() {
        for (action in TileAction.entries) {
            assertEquals(TileTap.OPEN_SETTINGS, tap(action, running = false, paused = true, locked = true))
        }
    }

    @Test
    fun withoutAPasswordTheActionRuns() {
        for (action in TileAction.entries) assertEquals(TileTap.RUN, tap(action))
    }

    @Test
    fun withAPasswordItIsAskedFor() {
        for (action in TileAction.entries) assertEquals(TileTap.ASK_PASSWORD, tap(action, locked = true))
    }

    @Test
    fun aTapDuringAPauseEndsItWithoutThePassword() {
        assertEquals(TileTap.RESUME, tap(TileAction.PAUSE_15, paused = true, locked = true))
    }

    @Test
    fun aPauseDoesNotStandInTheWayOfSwitchingOff() {
        assertEquals(TileTap.RUN, tap(TileAction.SWITCH_OFF, paused = true))
        assertEquals(TileTap.ASK_PASSWORD, tap(TileAction.SWITCH_OFF, paused = true, locked = true))
    }

    @Test
    fun everyPauseIsOneTheAppOffers() {
        assertEquals(PAUSE_MINUTES, TileAction.entries.mapNotNull { it.pauseMinutes })
    }
}
