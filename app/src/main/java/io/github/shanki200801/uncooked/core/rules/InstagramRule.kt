package io.github.shanki200801.uncooked.core.rules

import io.github.shanki200801.uncooked.core.AppConfig
import io.github.shanki200801.uncooked.core.AppRule
import io.github.shanki200801.uncooked.core.Box
import io.github.shanki200801.uncooked.core.FeedMode
import io.github.shanki200801.uncooked.core.Kind
import io.github.shanki200801.uncooked.core.Screen
import io.github.shanki200801.uncooked.core.UiNode
import io.github.shanki200801.uncooked.core.Verdict

/**
 * What marks a suggested Reel in the Home feed: the row of Reels, as recorded on a phone, and the two parts
 * that draw a single one.
 */
private val HOME_REEL_IDS = listOf("clips_container", "clips_media_component", "clips_video_container")

/** The checks run in order and the first screen recognised decides. */
object InstagramRule : AppRule {
    override fun evaluate(s: Screen, c: AppConfig): Verdict {
        val home = c.feed != FeedMode.OFF || c.hideHomeReels
        val tabs = home || c.explore
        // A screen is looked for when its own option, or one checked after it, is on.
        if (!(c.stories || c.comments || c.shorts || tabs)) return Verdict.None

        // The story viewer and the comment sheet lie over other screens, so they decide first. With their own
        // options off they can only stop what the screen beneath asks for, so that is worked out before them:
        // most looks ask for nothing and then need neither. Every lookup is a call into the app.
        val beneath = lazy(LazyThreadSafetyMode.NONE) { screenBeneath(s, c, home, tabs) }
        if (!c.stories && !c.comments && beneath.value == Verdict.None) return Verdict.None

        // Story viewer ids adapted from AwayDoomscrollin (InstagramStoryIdentity.kt).
        if (s.anyShowing("reel_viewer_root", "story_viewer_container")) {
            return if (c.stories) Verdict.Back(Kind.STORIES) else Verdict.None
        }
        if (!(c.comments || c.shorts || tabs)) return Verdict.None

        // Comment sheet ids adapted from AwayDoomscrollin (AntiScrollService.kt).
        // An allowed sheet also ends here: it hides the ids that mark a Reel from a DM.
        if (s.anyShowing("layout_comment_thread_edittext_multiline", "comment_thread")) {
            return if (c.comments) Verdict.Back(Kind.COMMENTS) else Verdict.None
        }
        return beneath.value
    }

    /** What the screen asks for when no story viewer or comment sheet is in front of it. */
    private fun screenBeneath(s: Screen, c: AppConfig, home: Boolean, tabs: Boolean): Verdict {
        if (!(c.shorts || tabs)) return Verdict.None

        val walker = Walker()
        val reelViewer = isReelViewer(s, walker)
        // A parent walk cut short cannot tell the Reel viewer from a Reel in the home feed.
        if (walker.exhausted) return Verdict.None
        if (reelViewer) {
            if (!c.shorts) return Verdict.None
            // Comes first: a Reel from a DM must play whatever the tab bar says.
            if (c.allowDmReels && isDmReel(s)) return Verdict.None
            // Instagram may open or restore on the Reels tab, where Back leaves the app and the next start is
            // there again, so another tab is tapped. A viewer with another tab selected, or none, is left by Back.
            if (isSelectedTab(s, walker, "clips_tab")) {
                (s.showing("feed_tab") ?: s.showing("direct_tab"))
                    ?.let { return Verdict.Tap(it, Kind.SHORTS, orBack = true) }
            }
            // DM ids vanish briefly while the keyboard moves or the Reel loads.
            return Verdict.Back(Kind.SHORTS, confirmMs = if (c.allowDmReels) 400 else 0)
        }
        if (!tabs) return Verdict.None
        // With only Reels on Home to hide, a screen showing none needs no telling apart.
        if (c.feed == FeedMode.OFF && !c.explore && HOME_REEL_IDS.none { s.showing(it) != null }) return Verdict.None

        // Bottom bar tabs adapted from curbox (UiHiderSamples.kt).
        val barTop = listOf("profile_tab", "search_tab", "direct_tab")
            .firstNotNullOfOrNull { s.showingBoxOf(it) }?.t ?: return Verdict.None
        // A page opened from a tab, such as a profile, a post or search results.
        if (s.showing("action_bar_button_back") != null) return Verdict.None
        if (c.explore) exploreCover(s, barTop)?.let { return it }
        if (!home || !isHome(s, walker)) return Verdict.None

        return when (c.feed) {
            FeedMode.OPEN_DMS -> s.showing("direct_tab")?.let { Verdict.Tap(it) } ?: Verdict.None
            FeedMode.COVER -> feedCover(s, c, barTop, walker)
            FeedMode.OFF -> homeReelCover(s, barTop, walker)
        }
    }

    // Pager id from Scrolless (BlockableApp.kt); the home feed exception adapted from curbox (ReelAppConfig.kt).
    private fun isReelViewer(s: Screen, walker: Walker): Boolean {
        val pagers = s.byId("clips_viewer_view_pager").filter { s.isAtLeast(it, 90, 70) }
        if (pagers.isEmpty() || s.showing("main_feed_action_bar") != null) return false
        return pagers.any { !isInHomeFeed(it, walker) }
    }

    private fun isInHomeFeed(pager: UiNode, walker: Walker): Boolean =
        generateSequence(walker.parent(pager)) { walker.parent(it) }
            .take(8)
            .any { it.shortId == "merged_feed_view_pager" }

    // DM Reel markers adapted from Scrolless (BlockableApp.kt).
    private fun isDmReel(s: Screen): Boolean =
        s.showing("suggested_title") == null && (
            s.showing("reply_bar_edittext") != null ||
                // Focus counts even while the field is hidden.
                s.byId("layout_comment_thread_edittext_multiline").any { it.focused }
            )

    /** Null when this is not the Explore grid. A focused search field means results are wanted. */
    // Explore detection adapted from curbox (UiHiderSamples.kt).
    private fun exploreCover(s: Screen, barTop: Int): Verdict? {
        val fields = s.byId("action_bar_search_edit_text").filter(s::isShowing)
        if (fields.isEmpty() || fields.any { it.focused }) return null
        // Shown above the results of a submitted search.
        if (s.showing("search_tab_bar_layout") != null) return null
        if (!s.anyShowing("grid_card_layout_container", "image_preview")) return null
        val top = s.showingBox(fields.first())?.b ?: return null
        return s.cover(Box(s.window.l, top, s.window.r, barTop), Kind.EXPLORE)
    }

    // Home detection adapted from curbox (UiHiderSamples.kt).
    private fun isHome(s: Screen, walker: Walker): Boolean =
        s.anyShowing("main_feed_action_bar", "merged_feed_view_pager") || isSelectedTab(s, walker, "feed_tab")

    /** The tab or its icon says it is the selected one. */
    private fun isSelectedTab(s: Screen, walker: Walker, id: String): Boolean =
        s.byId(id).filter(s::isShowing).any { tab ->
            tab.selected || walker.find(
                tab,
                maxDepth = 1,
                expand = { true },
                matches = { it.shortId == "tab_icon" && it.selected && s.isShowing(it) },
            ) != null
        }

    // Feed area adapted from curbox (UiHiderSamples.kt).
    private fun feedCover(s: Screen, c: AppConfig, barTop: Int, walker: Walker): Verdict {
        val actionBar = s.showingBoxOf("main_feed_action_bar")
        // Blocked stories are covered with the feed, so their row does not matter.
        var stories: Box? = null
        if (!c.stories) {
            stories = s.showingBoxOf("reels_tray_container")
            if (stories == null) {
                // If the budget runs out first, the row is taken to be absent: the feed must still be covered.
                val row = s.root()?.let { root ->
                    walker.find(root, expand = s::isShowing) { it.desc == "reels tray container" && s.isShowing(it) }
                }
                stories = row?.let(s::showingBox)
            }
        }
        val top = listOfNotNull(actionBar?.b, stories?.b).maxOrNull()
            ?: s.showingBoxOf("swipeable_tab_view_pager")?.t
            ?: s.window.t
        return s.cover(Box(s.window.l, top, s.window.r, barTop), Kind.FEED)
    }

    /**
     * Looks the Reel up by id and climbs from it to its post, which is the child of the list. Walking down
     * the tree instead fetched every node of the screen at each look, several times a second while scrolling.
     */
    private fun homeReelCover(s: Screen, barTop: Int, walker: Walker): Verdict {
        // The list can reach under the action bar, which stays usable.
        val actionBarBottom by lazy { s.showingBoxOf("main_feed_action_bar")?.b ?: s.window.t }
        // Of several, the post in the largest list counts, and of those the highest.
        var found: HomeReel? = null
        for (id in HOME_REEL_IDS) {
            for (reel in s.byId(id)) {
                if (!s.isShowing(reel)) continue
                val (item, holder) = postInList(s, reel, walker) ?: continue
                val listBox = s.showingBox(holder) ?: continue
                val area = listBox.intersect(Box(s.window.l, actionBarBottom, s.window.r, barTop))
                val box = s.onScreenIn(item, area) ?: continue
                val size = listBox.width * listBox.height
                val best = found
                if (best == null || size > best.listSize || size == best.listSize && box.t < best.box.t) {
                    found = HomeReel(box, area, holder, size)
                }
            }
        }
        val (box, area, list) = found ?: return Verdict.None
        // An item as high as the list may be a whole page taken for a post, unless it has neighbours.
        val fills = box.height * 100 >= area.height * 90
        if (fills && !hasNeighbourOnScreen(s, list, area, walker)) return Verdict.None
        return s.cover(box, Kind.HOME_REELS, minHeight = 1)
    }

    /** [box] is the post's part of the [area] of [list] that is on screen. */
    private data class HomeReel(val box: Box, val area: Box, val list: UiNode, val listSize: Int)

    /**
     * The post holding [reel] and the list holding that post: the nearest scrollable ancestor at least half
     * the screen high that is not a pager. Null when there is none within eight levels.
     */
    private fun postInList(s: Screen, reel: UiNode, walker: Walker): Pair<UiNode, UiNode>? {
        var item = reel
        repeat(8) {
            val parent = walker.parent(item) ?: return null
            if (parent.scrollable && !isPager(parent) && s.isAtLeast(parent, 0, 50)) return item to parent
            item = parent
        }
        return null
    }

    private fun Screen.onScreenIn(node: UiNode, area: Box): Box? =
        showingBox(node)?.intersect(area)?.takeUnless { it.isEmpty }

    /** True when the list shows something besides the one post. */
    private fun hasNeighbourOnScreen(s: Screen, list: UiNode, area: Box, walker: Walker): Boolean {
        var shown = 0
        for (i in 0 until list.childCount) {
            val child = walker.child(list, i) ?: continue
            if (s.onScreenIn(child, area) != null && ++shown > 1) return true
        }
        return false
    }
}
