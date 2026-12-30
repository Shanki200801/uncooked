package io.github.shanki200801.uncooked.service

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import io.github.shanki200801.uncooked.core.Box
import io.github.shanki200801.uncooked.core.LookScreen
import io.github.shanki200801.uncooked.core.UiNode

/**
 * A real window as the rules see it. Android may call nodes under our cover invisible, which would take the
 * cover's own reason away, so a node wholly inside [coverBox] counts as visible.
 */
class NodeScreen(
    override val pkg: String,
    private val top: AccessibilityNodeInfo,
    override val window: Box,
    override val partWindow: Boolean,
    private val coverBox: Box?,
    /** False while the window's size is changing, when nothing is to be done with what it shows. */
    val settled: Boolean = true,
) : LookScreen() {
    override fun lookUp(shortId: String): List<UiNode> =
        top.findAccessibilityNodeInfosByViewId("$pkg:id/$shortId").map(::Node)

    override fun root(): UiNode = Node(top)

    inner class Node(val info: AccessibilityNodeInfo) : UiNode {
        override val id: String? get() = info.viewIdResourceName
        override val cls: String? get() = info.className?.toString()
        override val text: String? get() = info.text?.toString()
        override val desc: String? get() = info.contentDescription?.toString()
        override val box: Box by lazy {
            Rect().also(info::getBoundsInScreen).toBox()
        }
        override val visible: Boolean get() = info.isVisibleToUser || isUnderCover()
        override val selected: Boolean get() = info.isSelected
        override val scrollable: Boolean get() = info.isScrollable
        override val longClickable: Boolean get() = info.isLongClickable
        override val focused: Boolean get() = info.isFocused
        override val childCount: Int get() = info.childCount

        override fun child(i: Int): UiNode? = info.getChild(i)?.let(::Node)

        override fun parent(): UiNode? = info.parent?.let(::Node)

        private fun isUnderCover(): Boolean {
            val cover = coverBox ?: return false
            return !box.isEmpty && box.intersect(cover) == box
        }
    }
}

internal fun Rect.toBox() = Box(left, top, right, bottom)
