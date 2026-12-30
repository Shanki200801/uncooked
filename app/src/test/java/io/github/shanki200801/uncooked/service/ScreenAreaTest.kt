package io.github.shanki200801.uncooked.service

import io.github.shanki200801.uncooked.core.Box
import org.junit.Assert.assertEquals
import org.junit.Test

private val PORTRAIT = Box(0, 0, 1080, 2400)
private val LANDSCAPE = Box(0, 0, 2400, 1080)
private const val MARGIN = 100

private fun full(display: Box) = AppArea.Of(display, part = false)

private fun area(
    bounds: Box,
    root: Box,
    display: Box = PORTRAIT,
    bars: SystemBars = SystemBars(status = 100, navBottom = 130),
    edges: Boolean = false,
    titled: Boolean = true,
) = appArea(bounds, root, display, MARGIN, edges, titled) { bars }

class ScreenAreaTest {
    @Test
    fun portraitKeepsClearOfTheNavigationBar() {
        val bars = SystemBars(status = 100, navBottom = 130)
        assertEquals(Box(0, 0, 1080, 2270), aboveNavigation(PORTRAIT, bars))
        assertEquals(Box(0, 100, 1080, 2270), betweenBars(PORTRAIT, bars))
    }

    @Test
    fun landscapeNavigationMayBeAtEitherSide() {
        assertEquals(Box(0, 0, 2270, 1080), aboveNavigation(LANDSCAPE, SystemBars(navRight = 130)))
        assertEquals(Box(130, 0, 2400, 1080), aboveNavigation(LANDSCAPE, SystemBars(navLeft = 130)))
    }

    @Test
    fun gestureNavigationKeepsItsHandleStrip() {
        val bars = SystemBars(status = 100, navBottom = 48)
        assertEquals(Box(0, 100, 1080, 2352), betweenBars(PORTRAIT, bars))
    }

    @Test
    fun theSitePanelStaysBetweenTheBars() {
        val area = betweenBars(PORTRAIT, SystemBars(status = 100, navBottom = 130))
        assertEquals(Box(0, 260, 1080, 2270), pageBox(Box(120, 140, 900, 260), area))
        assertEquals(Box(0, 100, 1080, 2150), pageBox(Box(120, 2150, 900, 2270), area))
    }

    @Test
    fun anAppReachingEveryBarIsMeasuredAgainstTheWholeDisplay() {
        val bars = SystemBars(status = 100, navBottom = 130)
        for (bounds in listOf(PORTRAIT, Box(0, 100, 1080, 2270), Box(0, 0, 1080, 2270), Box(-5, -5, 1085, 2405))) {
            assertEquals(full(PORTRAIT), area(bounds, PORTRAIT, PORTRAIT, bars))
        }
        // The keyboard, or a panned root, takes nothing from an app that otherwise fills the display.
        assertEquals(full(PORTRAIT), area(PORTRAIT, Box(0, -600, 1080, 1800), PORTRAIT, bars))
        val sideways = SystemBars(status = 80, navRight = 130)
        assertEquals(full(LANDSCAPE), area(Box(0, 80, 2270, 1080), LANDSCAPE, LANDSCAPE, sideways))
    }

    @Test
    fun theUsualFullScreenLookDoesNotAskForTheBars() {
        val area = appArea(PORTRAIT, PORTRAIT, PORTRAIT, MARGIN, false, true) { error("asked for the bars") }
        assertEquals(full(PORTRAIT), area)
    }

    @Test
    fun anAppInPartOfTheDisplayKeepsItsOwnWindow() {
        val bars = SystemBars(status = 100, navBottom = 130)
        val parts = listOf(
            Box(0, 0, 1080, 1125),
            Box(0, 1145, 1080, 2270),
            // Nearly all of the height, as beside a sliver of another app.
            Box(0, 0, 1080, 2040),
        )
        for (part in parts) assertEquals(AppArea.Of(part), area(part, part, PORTRAIT, bars))
    }

    @Test
    fun aWindowAllButAsLargeAsTheUsableAreaIsNoPartWindow() {
        val bars = SystemBars(status = 80, navRight = 130)
        // Letterboxed beside a cutout: its own box, but judged as a full screen is.
        val boxed = Box(120, 0, 2270, 1080)
        assertEquals(AppArea.Of(boxed, part = false), area(boxed, boxed, LANDSCAPE, bars))
        // Too narrow for that, or not as high as the usable area.
        val narrower = Box(250, 0, 2270, 1080)
        assertEquals(AppArea.Of(narrower), area(narrower, narrower, LANDSCAPE, bars))
        val lower = Box(120, 0, 2270, 900)
        assertEquals(AppArea.Of(lower), area(lower, lower, LANDSCAPE, bars))
    }

    @Test
    fun aMarginAroundAFloatingWindowIsNotPartOfIt() {
        val frame = Box(200, 500, 900, 1700)
        val withMargin = Box(120, 420, 980, 1780)
        assertEquals(AppArea.Of(frame), area(withMargin, frame))
        assertEquals(AppArea.Of(frame), area(frame, Box(0, 0, 0, 0)))
        val offEdge = Box(-300, 500, 400, 1700)
        assertEquals(AppArea.Of(Box(0, 500, 400, 1700)), area(offEdge, offEdge))
    }

    @Test
    fun aDialogOverAPartWindowIsNotJudged() {
        val half = Box(0, 0, 1080, 1125)
        assertEquals(AppArea.Dialog, area(half, Box(150, 300, 930, 800)))
        // A sheet as wide as the window, up from its foot.
        assertEquals(AppArea.Dialog, area(half, Box(0, 500, 1080, 1125)))
    }

    @Test
    fun beforeAndroid13AWindowTouchingNoEdgeIsTakenForADialog() {
        val floating = Box(200, 500, 900, 1700)
        assertEquals(AppArea.Dialog, area(floating, floating, edges = true))
        assertEquals(AppArea.Of(floating), area(floating, floating, edges = false))
        val half = Box(0, 0, 1080, 1125)
        assertEquals(AppArea.Of(half), area(half, half, edges = true))
    }

    @Test
    fun aRootLargerThanItsWindowHasNotSettled() {
        val half = Box(0, 0, 1080, 1125)
        assertEquals(AppArea.Unsettled, area(half, PORTRAIT))
        assertEquals(AppArea.Unsettled, area(half, Box(0, 0, 1200, 1125)))
        // Moved but no larger, as a panned root is.
        assertEquals(AppArea.Of(Box(0, 0, 1080, 825)), area(half, Box(0, -300, 1080, 825)))
    }

    @Test
    fun aPillarboxedAppWithFullBoundsTakesItsSidesFromTheRoot() {
        val bars = SystemBars(status = 80, navRight = 130)
        val column = Box(700, 0, 1600, 1080)
        assertEquals(AppArea.Of(column), area(LANDSCAPE, column, LANDSCAPE, bars))
        // A tall dialog stops short of the display's top, and a root still portrait after turning is too high.
        assertEquals(full(LANDSCAPE), area(LANDSCAPE, Box(700, 80, 1600, 1080), LANDSCAPE, bars))
        assertEquals(full(LANDSCAPE), area(LANDSCAPE, PORTRAIT, LANDSCAPE, bars))
        // A dialog does not span the height, and a cutout strip is too narrow to tell.
        assertEquals(full(LANDSCAPE), area(LANDSCAPE, Box(700, 300, 1600, 800), LANDSCAPE, bars))
        assertEquals(full(LANDSCAPE), area(LANDSCAPE, Box(120, 0, 2270, 1080), LANDSCAPE, bars))
    }

    // As recorded on an API 36 emulator, 1080 x 2340: a modal dialog is listed with its own frame for both
    // boxes and no title, and the activity's window under it is left out of the list.

    @Test
    fun aRecordedDialogIsNotJudged() {
        val dialogs = listOf(
            // Wrapping its content: full screen, top half, left half in landscape, over a floating window.
            Box(155, 897, 925, 1447),
            Box(155, 371, 925, 921),
            Box(341, 832, 915, 1804),
        )
        for (dialog in dialogs) assertEquals(AppArea.Dialog, recorded(dialog, dialog, titled = false))
        val sideways = Box(262, 298, 1032, 848)
        assertEquals(AppArea.Dialog, recorded(sideways, sideways, titled = false, turned = true))
        // Filling most of the window: full screen, top half, both halves in landscape, floating.
        val big = listOf(
            Box(27, 136, 1053, 2208) to Box(27, 136, 1053, 2242),
            Box(27, 136, 1053, 1156) to Box(27, 136, 1053, 1176),
            Box(136, 87, 1158, 1059) to Box(136, 87, 1236, 1059),
            Box(1186, 87, 2208, 1059) to Box(1186, 87, 2282, 1059),
            Box(326, 1043, 931, 1593) to Box(326, 1043, 1096, 1593),
        )
        for ((bounds, root) in big) assertEquals(AppArea.Dialog, recorded(bounds, root, titled = false))
    }

    @Test
    fun aRecordedSplitHalfOrFloatingWindowIsJudged() {
        val windows = listOf(
            Box(0, 0, 1080, 1156),
            Box(0, 1184, 1080, 2340),
            Box(0, 0, 1158, 1080),
            Box(1186, 0, 2340, 1080),
            Box(326, 778, 931, 1858),
        )
        for (window in windows) assertEquals(AppArea.Of(window), recorded(window, window, titled = true))
    }

    /** On the recorded display, upright or turned as [bounds] need. */
    private fun recorded(bounds: Box, root: Box, titled: Boolean, turned: Boolean = bounds.r > 1080): AppArea {
        val display = if (turned) Box(0, 0, 2340, 1080) else Box(0, 0, 1080, 2340)
        val bars = if (turned) SystemBars(status = 66, navRight = 132) else SystemBars(status = 136, navBottom = 132)
        return appArea(bounds, root, display, 110, false, titled) { bars }
    }

}
