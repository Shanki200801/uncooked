package io.github.shanki200801.uncooked.core

const val W = 1080
const val H = 2400
val FULL = Box(0, 0, W, H)

/** [name] is the short view id; the screen it is put in adds the package prefix. */
class FakeNode(
    private val name: String? = null,
    override val cls: String? = null,
    override val desc: String? = null,
    override val box: Box = FULL,
    override val visible: Boolean = true,
    override val selected: Boolean = false,
    override val scrollable: Boolean = false,
    override val focused: Boolean = false,
    override val longClickable: Boolean = false,
    val children: List<FakeNode> = emptyList(),
    override val text: String? = null,
    /** A Compose test tag, which has no package prefix. */
    private val tag: String? = null,
) : UiNode {
    var screen: FakeScreen? = null
    var up: FakeNode? = null

    override val id: String? get() = tag ?: name?.let { "${screen?.pkg}:id/$it" }
    override val childCount get() = children.size

    override fun child(i: Int): UiNode? {
        screen!!.fetched++
        return children.getOrNull(i)
    }

    override fun parent(): UiNode? {
        screen!!.fetched++
        return up
    }

    fun all(): Sequence<FakeNode> = sequenceOf(this) + children.asSequence().flatMap { it.all() }
}

class FakeScreen(
    override val pkg: String,
    private val top: FakeNode?,
    width: Int = W,
    height: Int = H,
    /** The app's own window: the whole display unless the app is beside another or floating. */
    override val window: Box = Box(0, 0, width, height),
) : LookScreen() {
    override val partWindow = window != Box(0, 0, width, height)
    var byIdCalls = 0
    var fetched = 0

    init {
        top?.all()?.forEach { node ->
            node.screen = this
            node.children.forEach { it.up = node }
        }
    }

    override fun lookUp(shortId: String): List<UiNode> {
        byIdCalls++
        return top?.all()?.filter { it.id == "$pkg:id/$shortId" }?.toList().orEmpty()
    }

    override fun root(): UiNode? = top
}

fun screen(pkg: String, vararg nodes: FakeNode) = FakeScreen(pkg, FakeNode(children = nodes.toList()))

/** A screen with 5,000 plain nodes, all of them showing. */
fun hugeScreen(pkg: String, vararg nodes: FakeNode) =
    screen(pkg, *nodes, *Array(100) { FakeNode(children = List(49) { FakeNode() }) })
