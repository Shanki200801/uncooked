package io.github.shanki200801.uncooked.core

/*
 * Screens recorded on a phone, structure only (debug/ScreenOutline.kt). A line is
 * `depth class #id [l,t][r,b] flags =Label`.
 */

/** The outlines were recorded on a screen of this size. */
private const val OUTLINE_W = 1220
private const val OUTLINE_H = 2712

private val LINE = Regex("""(\d+) (\S+) #(.*?) \[(-?\d+),(-?\d+)]\[(-?\d+),(-?\d+)] ([hSsfclTD]*)(?: =(\S+))?""")

/** An outline keeps simple class names; the rules compare some full ones. */
private val CLASSES = mapOf(
    "RecyclerView" to "androidx.recyclerview.widget.RecyclerView",
    "ViewPager" to "androidx.viewpager.widget.ViewPager",
    "Button" to "android.widget.Button",
    "SurfaceView" to "android.view.SurfaceView",
    "TextureView" to "android.view.TextureView",
)

private class Entry(val depth: Int, val values: MatchResult.Destructured)

fun outline(name: String): FakeScreen {
    val lines = FakeScreen::class.java.getResource("/outlines/$name.txt")!!.readText().trim().lines()
    val pkg = lines.first().removePrefix("pkg ")
    val entries = lines.drop(1).filterNot { it.startsWith("nodes ") }.map { line ->
        val match = requireNotNull(LINE.matchEntire(line.trimEnd().let { if (it.endsWith("]")) "$it " else it })) { line }
        Entry(match.groupValues[1].toInt(), match.destructured)
    }
    var next = 0

    fun build(): FakeNode {
        val entry = entries[next++]
        val children = mutableListOf<FakeNode>()
        while (next < entries.size && entries[next].depth > entry.depth) children += build()
        val (_, cls, id, l, t, r, b, flags, label) = entry.values
        // A label stands for a text that is it or starts with it; the comma is how Facebook goes on.
        val words = label.takeUnless { it.isEmpty() }?.replace('_', ' ')?.let { "$it," }
        return FakeNode(
            name = id.ifEmpty { null },
            cls = CLASSES[cls] ?: cls,
            desc = words.takeIf { 'D' in flags },
            text = words.takeIf { 'T' in flags },
            box = Box(l.toInt(), t.toInt(), r.toInt(), b.toInt()),
            visible = 'h' !in flags,
            selected = 's' in flags,
            scrollable = 'S' in flags,
            focused = 'f' in flags,
            longClickable = 'l' in flags,
            children = children,
        )
    }

    val root = build()
    check(next == entries.size) { "$name has more than one root" }
    return FakeScreen(pkg, root, OUTLINE_W, OUTLINE_H)
}
