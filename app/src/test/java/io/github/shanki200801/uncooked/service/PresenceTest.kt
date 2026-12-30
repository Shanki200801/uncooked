package io.github.shanki200801.uncooked.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val OWN = "io.github.shanki200801.uncooked"
private const val KEYBOARD = "com.google.android.inputmethod.latin"
private val IGNORED = setOf(KEYBOARD, "com.android.systemui")

private fun front(type: WindowType, pkg: String? = null, tall: Boolean = true) =
    frontOf(ActiveWindow(type, pkg, tall), IGNORED)

class PresenceTest {
    @Test
    fun anotherApplicationWindowIsInFront() {
        assertEquals(Front.App("com.android.settings"), front(WindowType.APP, "com.android.settings"))
    }

    @Test
    fun theKeyboardIsNotLeaving() {
        assertEquals(Front.Unchanged, front(WindowType.APP, KEYBOARD))
    }

    @Test
    fun recentsOwnedBySystemUiCoversTheApp() {
        assertEquals(Front.Shade, front(WindowType.APP, "com.android.systemui"))
    }

    @Test
    fun ourActivityIsSomewhereElse() {
        assertEquals(Front.App(OWN), front(WindowType.APP, OWN))
    }

    @Test
    fun ourOverlayAndTheKeyboardWindowAreNotLeaving() {
        assertEquals(Front.Unchanged, front(WindowType.OTHER))
    }

    @Test
    fun theNotificationShadeCoversTheApp() {
        assertEquals(Front.Shade, front(WindowType.SYSTEM))
    }

    @Test
    fun aSystemBarIsNotTheShade() {
        assertEquals(Front.Unchanged, front(WindowType.SYSTEM, tall = false))
    }

    @Test
    fun anUnreadableActiveWindowIsUnknown() {
        assertEquals(Front.Unknown, front(WindowType.APP, null))
        assertEquals(Front.Unknown, frontOf(null, IGNORED))
    }
}

private const val GUARDED = "com.instagram.android"
private const val LAUNCHER = "com.example.launcher"
private const val OTHER = "com.android.chrome"

class UnderPanelTest {
    private fun left(
        pkg: String?,
        vararg windows: AppWindow,
        stateChanged: Boolean = true,
        ourActivity: Boolean = false,
    ) = leftUnderPanel(
        WindowChange(pkg, stateChanged, ourActivity), GUARDED, OWN, setOf(LAUNCHER), IGNORED, windows.toList(),
    )

    @Test
    fun aLauncherWindowChangeIsLeaving() {
        assertTrue(left(LAUNCHER, AppWindow(GUARDED, 1)))
    }

    @Test
    fun aLauncherContentChangeIsNotLeaving() {
        assertFalse(left(LAUNCHER, AppWindow(LAUNCHER, 2), stateChanged = false))
    }

    @Test
    fun ourActivityIsLeaving() {
        assertTrue(left(OWN, AppWindow(GUARDED, 1), ourActivity = true))
    }

    @Test
    fun ourPanelAppearingIsNotLeaving() {
        assertFalse(left(OWN))
    }

    @Test
    fun theGuardedAppsOwnWindowChangeIsNotLeaving() {
        assertFalse(left(GUARDED, AppWindow(GUARDED, 1)))
    }

    @Test
    fun theKeyboardAndSystemUiNeverCount() {
        IGNORED.forEach { assertFalse(left(it, AppWindow(it, 5))) }
    }

    @Test
    fun anotherAppAboveTheGuardedOneIsLeaving() {
        assertTrue(left(OTHER, AppWindow(OTHER, 2), AppWindow(GUARDED, 1)))
    }

    @Test
    fun anotherAppBelowTheGuardedOneIsNotLeaving() {
        assertFalse(left(OTHER, AppWindow(OTHER, 1), AppWindow(GUARDED, 2)))
    }

    @Test
    fun anotherAppInPlaceOfTheGuardedOneIsLeaving() {
        assertTrue(left(OTHER, AppWindow(OTHER, 1)))
    }

    @Test
    fun anotherAppWithoutAWindowIsNotLeaving() {
        assertFalse(left(OTHER, AppWindow(GUARDED, 1)))
        assertFalse(left(OTHER))
    }
}

class BehindPanelTest {
    private fun left(vararg windows: AppWindow) = leftBehindPanel(GUARDED, IGNORED, windows.toList())

    @Test
    fun aLauncherOrOurActivityAboveTheAppIsLeaving() {
        assertTrue(left(AppWindow(LAUNCHER, 2), AppWindow(GUARDED, 1)))
        assertTrue(left(AppWindow(OWN, 2), AppWindow(GUARDED, 1)))
    }

    @Test
    fun anotherAppInPlaceOfTheGuardedOneIsLeaving() {
        assertTrue(left(AppWindow(OTHER, 1)))
    }

    @Test
    fun windowsBelowAndIgnoredOnesDoNotCount() {
        assertFalse(left(AppWindow(OTHER, 1), AppWindow(GUARDED, 2)))
        assertFalse(left(AppWindow(KEYBOARD, 3), AppWindow(GUARDED, 2)))
        assertFalse(left())
    }

    @Test
    fun recentsOwnedBySystemUiRemovesThePanel() {
        assertTrue(left(AppWindow("com.android.systemui", 2), AppWindow(GUARDED, 1)))
        assertTrue(left(AppWindow("com.android.systemui", 1)))
        assertFalse(left(AppWindow("com.android.systemui", 1), AppWindow(GUARDED, 2)))
    }

    @Test
    fun anUnreadableWindowMayBeTheGuardedOne() {
        assertFalse(left(AppWindow(null, 1), AppWindow(OTHER, 2)))
        assertTrue(left(AppWindow(null, 3), AppWindow(OTHER, 2), AppWindow(GUARDED, 1)))
    }
}

class IdleNoiseTest {
    private val launchers = setOf(LAUNCHER)

    @Test
    fun launcherContentWithNoAppInFrontIsNoise() {
        assertTrue(isIdleNoise(null, LAUNCHER, windowChange = false, launchers))
    }

    @Test
    fun everythingElseIsLookedAt() {
        assertFalse(isIdleNoise(null, LAUNCHER, windowChange = true, launchers))
        assertFalse(isIdleNoise(GUARDED, LAUNCHER, windowChange = false, launchers))
        assertFalse(isIdleNoise(null, GUARDED, windowChange = false, launchers))
    }

    @Test
    fun settingsIsNotALauncher() {
        assertEquals(launchers, launchersAmong(listOf(LAUNCHER, "com.android.settings")))
    }
}

class SplitScreenTest {
    private val app = AppWindow(GUARDED, layer = 1, id = 10)
    private val beside = AppWindow(OTHER, layer = 2, id = 20)
    private val before = panelSnapshot(GUARDED, IGNORED, listOf(app, beside))

    private fun left(vararg windows: AppWindow) = leftBehindPanel(GUARDED, IGNORED, windows.toList(), before)

    @Test
    fun theSnapshotHoldsOtherAppsButNotTheGuardedOrIgnoredOnes() {
        val windows = listOf(app, beside, AppWindow(KEYBOARD, 3, 30), AppWindow(OWN, 4, 40))
        assertEquals(setOf(20, 40), panelSnapshot(GUARDED, IGNORED, windows))
    }

    @Test
    fun aWindowThatWasAlreadyAboveDoesNotRemoveThePanel() {
        repeat(3) { assertFalse(left(app, beside)) }
    }

    @Test
    fun itsOwnWindowChangeDoesNotRemoveThePanelEither() {
        val change = WindowChange(OTHER, stateChanged = true, ourActivity = false)
        assertFalse(leftUnderPanel(change, GUARDED, OWN, setOf(LAUNCHER), IGNORED, listOf(app, beside), before))
    }

    @Test
    fun aWindowThatAppearsLaterIsLeaving() {
        assertTrue(left(app, beside, AppWindow("com.android.settings", 3, 50)))
    }

    @Test
    fun aNewWindowOfAnAppInTheSnapshotIsLeaving() {
        assertTrue(left(app, beside, AppWindow(OTHER, 3, 21)))
    }

    @Test
    fun theSnapshotCountsOnceTheGuardedAppIsGone() {
        assertTrue(left(beside))
    }
}
