package io.github.shanki200801.uncooked.core.rules

import io.github.shanki200801.uncooked.core.AppConfig
import io.github.shanki200801.uncooked.core.AppRule
import io.github.shanki200801.uncooked.core.Kind
import io.github.shanki200801.uncooked.core.Screen
import io.github.shanki200801.uncooked.core.UiNode
import io.github.shanki200801.uncooked.core.Verdict

/** Facebook strips view ids, so Reels are known by their labels and shape. */
object FacebookRule : AppRule {
    override fun evaluate(s: Screen, c: AppConfig): Verdict {
        if (!c.shorts) return Verdict.None
        val root = s.root() ?: return Verdict.None
        val walker = Walker()
        val reels = walker.find(root, expand = s::isShowing) {
            s.isShowing(it) && (hasReelsLabel(it) || s.isVideoPager(it, walker, ::isReelPage))
        }
        if (reels == null) return Verdict.None
        // Facebook can reopen on its Reels tab, where Back leaves the app. The Home tab leads out of Reels.
        val home = if (isReelsTab(reels)) homeTab(s, reels, walker) else null
        return if (home != null) Verdict.Tap(home, Kind.SHORTS, orBack = true) else Verdict.Back(Kind.SHORTS)
    }

    /**
     * The Home tab of the strip holding [reelsTab]. It is found by its label, not its place: Facebook orders
     * its tabs differently from phone to phone and moves them about.
     */
    private fun homeTab(s: Screen, reelsTab: UiNode, walker: Walker): UiNode? {
        val strip = walker.parent(reelsTab) ?: return null
        for (i in 0 until strip.childCount) {
            val tab = walker.child(strip, i) ?: continue
            val desc = tab.desc ?: continue
            if ((desc == "Home" || desc.startsWith("Home,")) && s.isShowing(tab)) return tab
        }
        return null
    }

    private fun isReelsTab(node: UiNode): Boolean = node.selected && node.desc?.startsWith("Reels,") == true

    // Page shape adapted from Scrolless (BlockableApp.kt).
    private fun isReelPage(node: UiNode): Boolean = node.cls == "android.widget.Button" && node.longClickable

    // Labels adapted from Scrolless (BlockableApp.kt).
    private fun hasReelsLabel(node: UiNode): Boolean {
        val desc = node.desc ?: return false
        return desc == "FbShortsComposerAttachmentComponentSpec_STICKER" ||
            desc == "FbShortsComposerAttachmentComponentSpec_GIF" ||
            isReelsTab(node)
    }
}
