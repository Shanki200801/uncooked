package io.github.shanki200801.uncooked.core.rules

import io.github.shanki200801.uncooked.core.AppRule
import io.github.shanki200801.uncooked.core.Box
import io.github.shanki200801.uncooked.core.Guarded
import io.github.shanki200801.uncooked.core.Kind
import io.github.shanki200801.uncooked.core.Screen
import io.github.shanki200801.uncooked.core.UiNode
import io.github.shanki200801.uncooked.core.Verdict

fun ruleFor(pkg: String): AppRule? = when (Guarded.entries.firstOrNull { it.pkg == pkg }) {
    Guarded.INSTAGRAM -> InstagramRule
    Guarded.YOUTUBE -> YouTubeRule
    Guarded.REDDIT -> RedditRule
    Guarded.TIKTOK -> TikTokRule
    Guarded.FACEBOOK -> FacebookRule
    Guarded.SNAPCHAT -> SnapchatRule
    null -> null
}

/** The part of [node] that is on screen, or null when it is not showing. Apps keep hidden copies in the tree. */
internal fun Screen.showingBox(node: UiNode): Box? =
    if (!node.visible) null else node.box.intersect(window).takeUnless { it.isEmpty }

internal fun Screen.isShowing(node: UiNode): Boolean = showingBox(node) != null

internal fun Screen.showing(shortId: String): UiNode? = byId(shortId).firstOrNull(::isShowing)

internal fun Screen.showingBoxOf(shortId: String): Box? = showing(shortId)?.let(::showingBox)

internal fun Screen.anyShowing(vararg shortIds: String): Boolean = shortIds.any { showing(it) != null }

/** Showing, and at least this share of the window's width and height. */
internal fun Screen.isAtLeast(node: UiNode, widthPercent: Int, heightPercent: Int): Boolean {
    val box = showingBox(node) ?: return false
    return box.width * 100 >= window.width * widthPercent && box.height * 100 >= window.height * heightPercent
}

/** A cover lower than [minHeight], a tenth of the window unless said otherwise, is taken for a misread. */
internal fun Screen.cover(box: Box, kind: Kind, minHeight: Int = (window.height + 9) / 10): Verdict {
    val clipped = box.intersect(window)
    return if (clipped.isEmpty || clipped.height < minHeight) Verdict.None else Verdict.Cover(clipped, kind)
}

internal val UiNode.shortId: String? get() = id?.substringAfter(":id/")

/**
 * Walks the tree for one evaluation. All its walks share one budget of fetched nodes. Once [exhausted],
 * a walk that found nothing proves nothing.
 */
internal class Walker {
    private var left = 400

    var exhausted = false
        private set

    fun child(node: UiNode, i: Int): UiNode? = if (take()) node.child(i) else null

    fun parent(node: UiNode): UiNode? = if (take()) node.parent() else null

    /**
     * The nearest node at or below [start] that [matches]. Children are fetched only for nodes that
     * [expand] accepts, down to [maxDepth] levels below [start].
     */
    fun find(
        start: UiNode,
        maxDepth: Int = Int.MAX_VALUE,
        expand: (UiNode) -> Boolean,
        matches: (UiNode) -> Boolean,
    ): UiNode? {
        if (matches(start)) return start
        val queue = ArrayDeque(listOf(start to 0))
        while (queue.isNotEmpty()) {
            val (node, depth) = queue.removeFirst()
            if (depth >= maxDepth || !expand(node)) continue
            for (i in 0 until node.childCount) {
                val child = child(node, i)
                if (exhausted) return null
                if (child == null) continue
                if (matches(child)) return child
                queue.add(child to depth + 1)
            }
        }
        return null
    }

    private fun take(): Boolean {
        if (left == 0) {
            exhausted = true
            return false
        }
        left--
        return true
    }
}

/** A pager turns whole pages, such as the tabs, so it is never the list being scrolled. */
internal fun isPager(node: UiNode): Boolean =
    node.cls?.contains("ViewPager") == true || node.shortId?.contains("pager") == true

/**
 * A large scrolling list holding a large page that holds a video surface as large. The video of a post
 * in a feed is not that high.
 */
// Video-pager shape adapted from Scrolless (BlockableApp.kt).
internal fun Screen.isVideoPager(node: UiNode, walker: Walker, isPage: (UiNode) -> Boolean = { true }): Boolean {
    if (node.cls != "androidx.recyclerview.widget.RecyclerView" || !node.scrollable || isPager(node)) return false
    // In part of the display a square or 4:5 video of a feed can be 75 % of the height. In a window at least
    // 1.7 times as high as wide it cannot.
    if (partWindow && window.height * 10 < window.width * 17) return false
    if (!isAtLeast(node, 90, 75)) return false
    return (0 until node.childCount).any { i ->
        val page = walker.child(node, i)
        page != null && isAtLeast(page, 90, 75) && isPage(page) && walker.find(
            page,
            expand = { isAtLeast(it, 90, 75) },
            matches = { it !== page && isVideoSurface(it) && isAtLeast(it, 90, 75) },
        ) != null
    }
}

private fun isVideoSurface(node: UiNode): Boolean =
    node.cls == "android.view.SurfaceView" || node.cls == "android.view.TextureView"
