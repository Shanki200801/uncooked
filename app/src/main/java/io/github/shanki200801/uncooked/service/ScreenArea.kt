package io.github.shanki200801.uncooked.service

import io.github.shanki200801.uncooked.core.Box

/** The pixels the system bars take: [status] at the top, the navigation bar at the bottom or a side. */
data class SystemBars(val status: Int = 0, val navLeft: Int = 0, val navRight: Int = 0, val navBottom: Int = 0)

/** Where our windows may go, so that Home, Back and Recents stay reachable. */
fun aboveNavigation(screen: Box, bars: SystemBars) =
    Box(screen.l + bars.navLeft, screen.t, screen.r - bars.navRight, screen.b - bars.navBottom)

/** [aboveNavigation] without the status bar too, so that the shade can still be pulled down. */
fun betweenBars(screen: Box, bars: SystemBars) = aboveNavigation(screen, bars).let { it.copy(t = it.t + bars.status) }

/** What to measure an app against. */
sealed interface AppArea {
    /** [box] in screen coordinates; [part] unless it is, or all but is, everything the bars leave. */
    data class Of(val box: Box, val part: Boolean = true) : AppArea

    /** A dialog over the app's window, which is not judged. */
    data object Dialog : AppArea

    /** The bounds and the root node disagree, as while a window changes its size. */
    data object Unsettled : AppArea
}

/**
 * The window an app is measured against. [bounds] are what Android reports for it and [root] the box of its
 * root node.
 *
 * An app reaching every bar fills the display and gets the whole [display]: bounds that stop at a bar, or above
 * the keyboard, change nothing. Only a root exactly as high as the display and more than twice [margin]
 * narrower than the bars leave makes it pillarboxed, with its sides taken from the root.
 *
 * In part of the display only a window with a title is judged, which activities have. A modal dialog is listed
 * as its own frame, alone and like a floating window in every other way. Most have no title; one that sets one,
 * as a titled AlertDialog does from Android 12, is judged like the app. The smaller of the two
 * boxes is taken, as a floating window's bounds can include the [margin] it is resized by. A root smaller than
 * that allows is taken for a dialog too. So, with [judgeByEdges], is a window
 * touching no edge. A window as high as the bars leave and within twice [margin] of their width, as beside a
 * cutout, keeps its box without counting as a part. [bars] is only asked for when needed, as it costs a call to
 * the system.
 */
fun appArea(
    bounds: Box,
    root: Box,
    display: Box,
    margin: Int,
    judgeByEdges: Boolean,
    titled: Boolean,
    bars: () -> SystemBars,
): AppArea {
    val full = AppArea.Of(display, part = false)
    if (bounds.intersect(display) == display && root.width >= display.width) return full
    val usable = betweenBars(display, bars())
    if (usable.intersect(bounds) == usable) {
        val pillarboxed = root.t == display.t && root.b == display.b && usable.width - root.width > 2 * margin
        return if (pillarboxed) AppArea.Of(Box(root.l, display.t, root.r, display.b).intersect(display)) else full
    }
    if (!titled) return AppArea.Dialog
    if (!root.isEmpty) {
        // Sizes, not places: a panned root is moved and no larger.
        if (root.width > bounds.width + ROUNDING || root.height > bounds.height + ROUNDING) return AppArea.Unsettled
        if (bounds.width - root.width > 2 * margin || bounds.height - root.height > 2 * margin) return AppArea.Dialog
    }
    val floating = bounds.l > usable.l && bounds.t > usable.t && bounds.r < usable.r && bounds.b < usable.b
    if (judgeByEdges && floating) return AppArea.Dialog
    val inner = bounds.intersect(root)
    val box = (if (inner.isEmpty) bounds else inner).intersect(display)
    val allButFull = box.t <= usable.t && box.b >= usable.b && usable.width - box.width <= 2 * margin
    return AppArea.Of(box, part = !allButFull)
}

/** What scaling a window may add to its root. */
private const val ROUNDING = 2
