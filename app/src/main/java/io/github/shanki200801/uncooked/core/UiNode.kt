package io.github.shanki200801.uncooked.core

data class Box(val l: Int, val t: Int, val r: Int, val b: Int) {
    val width get() = r - l
    val height get() = b - t
    val isEmpty get() = width <= 0 || height <= 0

    fun intersect(o: Box) = Box(maxOf(l, o.l), maxOf(t, o.t), minOf(r, o.r), minOf(b, o.b))
}

/** One node of the tree a guarded app exposes. */
interface UiNode {
    val id: String?
    val cls: String?
    val text: String?
    val desc: String?
    val box: Box
    val visible: Boolean
    val selected: Boolean
    val scrollable: Boolean
    val longClickable: Boolean
    val focused: Boolean
    val childCount: Int
    fun child(i: Int): UiNode?
    fun parent(): UiNode?
}

interface Screen {
    val pkg: String
    /**
     * The app's own window in screen coordinates: the whole display, or less when the app is beside another or
     * floating. Sizes are measured against it, and nothing outside it counts.
     */
    val window: Box

    /** True when [window] is well short of the whole display: beside another app, floating or narrow. */
    val partWindow: Boolean

    /** All nodes with the view id "$pkg:id/$shortId". */
    fun byId(shortId: String): List<UiNode>

    fun root(): UiNode?
}

/**
 * A [Screen] lasts for one look, so what an id found is kept and no id is looked up twice. Nothing is carried
 * from one look to the next.
 */
abstract class LookScreen : Screen {
    private val found = HashMap<String, List<UiNode>>()

    final override fun byId(shortId: String): List<UiNode> = found.getOrPut(shortId) { lookUp(shortId) }

    protected abstract fun lookUp(shortId: String): List<UiNode>
}
