package io.github.shanki200801.uncooked.debug

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo

/** Interface labels worth naming. Only the matching entry is written, never the rest of the label. */
private val LABELS = listOf(
    "Home", "Shorts", "Create", "Subscriptions", "You", "Library", "Reels", "Reel by", "Video by", "Photo by",
    "Watch", "Video", "Friends", "Marketplace", "Notifications", "Menu", "Feeds", "Communities", "Chat",
    "Inbox", "Answers", "Games", "Profile", "Spotlight", "Stories", "Map", "Camera", "Search", "Back", "Close",
    "Allow", "Not now", "Skip",
)

/** Instagram puts account numbers into some view ids. */
private val ACCOUNT_ID = Regex("[0-9]{6,}")

private fun label(node: AccessibilityNodeInfo): String {
    val names = listOfNotNull(node.contentDescription, node.text).map { it.toString().trim() }
    return LABELS.firstOrNull { l -> names.any { it == l || it.startsWith("$l ") || it.startsWith("$l,") } }
        ?.let { " =" + it.replace(' ', '_') }.orEmpty()
}

/**
 * The structure of the window in front, for writing detection rules: ids, classes, boxes and flags. It only
 * says that a text is there, never what it is.
 */
internal fun outline(service: AccessibilityService, limit: Int = 900): String {
    val root = service.rootInActiveWindow ?: return "no root"
    val out = StringBuilder("pkg ${root.packageName}|")
    var seen = 0
    fun walk(node: AccessibilityNodeInfo, depth: Int) {
        if (seen++ >= limit) return
        val r = Rect().also(node::getBoundsInScreen)
        val flags = buildString {
            if (!node.isVisibleToUser) append('h')
            if (node.isScrollable) append('S')
            if (node.isSelected) append('s')
            if (node.isFocused) append('f')
            if (node.isClickable) append('c')
            if (node.isLongClickable) append('l')
            if (!node.text.isNullOrEmpty()) append('T')
            if (!node.contentDescription.isNullOrEmpty()) append('D')
        }
        out.append(depth).append(' ').append(node.className?.toString()?.substringAfterLast('.'))
            .append(" #").append(node.viewIdResourceName?.substringAfter("id/").orEmpty().replace(ACCOUNT_ID, "N"))
            .append(" [${r.left},${r.top}][${r.right},${r.bottom}] ").append(flags).append(label(node)).append('|')
        for (i in 0 until node.childCount) node.getChild(i)?.let { walk(it, depth + 1) }
    }
    walk(root, 0)
    return out.append("nodes $seen").toString()
}
