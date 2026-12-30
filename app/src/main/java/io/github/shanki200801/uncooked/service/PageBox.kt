package io.github.shanki200801.uncooked.service

import io.github.shanki200801.uncooked.core.Box

/**
 * The part of the browser's [window] that holds its page: below its address [bar], or above it when the bar is
 * in the lower half. The bar's row stays usable. [screen] is the area of the display a panel may use. Null
 * when nothing is left.
 */
fun pageBox(bar: Box, screen: Box, window: Box = screen): Box? {
    val area = screen.intersect(window)
    val barAtBottom = bar.t + bar.b > area.t + area.b
    val page = if (barAtBottom) Box(area.l, area.t, area.r, bar.t) else Box(area.l, bar.b, area.r, area.b)
    return page.intersect(area).takeUnless { it.isEmpty }
}
