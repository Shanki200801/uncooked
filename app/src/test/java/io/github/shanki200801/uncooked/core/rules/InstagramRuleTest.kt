package io.github.shanki200801.uncooked.core.rules

import io.github.shanki200801.uncooked.core.AppConfig
import io.github.shanki200801.uncooked.core.Box
import io.github.shanki200801.uncooked.core.FakeNode
import io.github.shanki200801.uncooked.core.FakeScreen
import io.github.shanki200801.uncooked.core.FeedMode
import io.github.shanki200801.uncooked.core.H
import io.github.shanki200801.uncooked.core.Kind
import io.github.shanki200801.uncooked.core.Verdict
import io.github.shanki200801.uncooked.core.W
import io.github.shanki200801.uncooked.core.defaultAppConfig
import io.github.shanki200801.uncooked.core.hugeScreen
import io.github.shanki200801.uncooked.core.screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

private const val PKG = "com.instagram.android"
private const val BAR_TOP = 2250

/** Everything off, so that each test turns on what it is about. */
private val off = defaultAppConfig(PKG).copy(shorts = false, hideHomeReels = false, allowDmReels = false)
private val shorts = off.copy(shorts = true)
private val dmAllowed = shorts.copy(allowDmReels = true)
private val explore = off.copy(explore = true)
private val cover = off.copy(feed = FeedMode.COVER)
private val dms = off.copy(feed = FeedMode.OPEN_DMS)
private val homeReels = off.copy(hideHomeReels = true)
private val everything = off.copy(
    shorts = true, hideHomeReels = true, feed = FeedMode.COVER, stories = true, comments = true, explore = true,
)

private fun node(
    id: String? = null,
    box: Box = Box(0, 100, W, 200),
    visible: Boolean = true,
    selected: Boolean = false,
    scrollable: Boolean = false,
    focused: Boolean = false,
    desc: String? = null,
    vararg children: FakeNode,
) = FakeNode(
    name = id, box = box, visible = visible, selected = selected, scrollable = scrollable,
    focused = focused, desc = desc, children = children.toList(),
)

private fun tab(id: String, selected: Boolean = false, vararg children: FakeNode) =
    node(id, Box(0, BAR_TOP, 200, H), selected = selected, children = children)

private val bar = tab("direct_tab")
private val actionBar = node("main_feed_action_bar", Box(0, 80, W, 220))
private val tray = node("reels_tray_container", Box(0, 220, W, 520))
private val pager = node("clips_viewer_view_pager", Box(0, 0, W, 2250))

private fun dmReelNodes(vararg extra: FakeNode) = arrayOf(
    pager,
    node("sender_username_or_fullname"),
    node("sender_timestamp"),
    node("reply_bar_edittext"),
    *extra,
)

private val searchField = node("action_bar_search_edit_text", Box(30, 90, 1050, 210))
private val grid = node("grid_card_layout_container", Box(0, 220, 360, 580))

private fun verdict(c: AppConfig, vararg nodes: FakeNode): Verdict =
    InstagramRule.evaluate(screen(PKG, *nodes), c)

private val unsure = Verdict.Back(Kind.SHORTS, confirmMs = 400)

private fun covered(top: Int, kind: Kind = Kind.FEED, bottom: Int = BAR_TOP) =
    Verdict.Cover(Box(0, top, W, bottom), kind)

class InstagramRuleTest {
    @Test
    fun emptyTreeGivesNone() {
        assertEquals(Verdict.None, InstagramRule.evaluate(FakeScreen(PKG, null), everything))
        assertEquals(Verdict.None, verdict(everything))
    }

    // Rule 1: story viewer

    @Test
    fun storyViewerIsBackedOutOfWhenStoriesAreBlocked() {
        for (id in listOf("reel_viewer_root", "story_viewer_container")) {
            assertEquals(Verdict.Back(Kind.STORIES), verdict(off.copy(stories = true), node(id)))
        }
    }

    @Test
    fun allowedStoryViewerGivesNoneEvenOverHome() {
        assertEquals(Verdict.None, verdict(cover, node("reel_viewer_root"), actionBar, bar))
    }

    @Test
    fun hiddenStoryViewerIsIgnored() {
        assertEquals(Verdict.None, verdict(off.copy(stories = true), node("reel_viewer_root", visible = false)))
    }

    // Rule 2: comments

    @Test
    fun commentsAreBackedOutOfWhenBlocked() {
        for (id in listOf("layout_comment_thread_edittext_multiline", "comment_thread")) {
            assertEquals(Verdict.Back(Kind.COMMENTS), verdict(off.copy(comments = true), node(id)))
        }
        assertEquals(Verdict.None, verdict(off.copy(comments = true), node("something_else")))
    }

    @Test
    fun dmReelWithAllowedCommentSheetOpenGivesNone() {
        assertEquals(Verdict.None, verdict(dmAllowed, pager, node("comment_thread")))
    }

    // Rule 3: Reel viewer

    @Test
    fun reelViewerIsBackedOutOf() {
        assertEquals(Verdict.Back(Kind.SHORTS), verdict(shorts, pager))
    }

    @Test
    fun reelViewerWithShortsOffGivesNone() {
        assertEquals(Verdict.None, verdict(cover, pager, bar))
    }

    @Test
    fun smallOrHiddenPagerIsNotAReelViewer() {
        assertEquals(Verdict.None, verdict(shorts, node("clips_viewer_view_pager", Box(0, 0, W, 1600))))
        assertEquals(Verdict.None, verdict(shorts, node("clips_viewer_view_pager", FULL_BOX, visible = false)))
        // Only the part on screen counts.
        assertEquals(Verdict.None, verdict(shorts, node("clips_viewer_view_pager", Box(0, 1200, W, 3600))))
    }

    @Test
    fun hiddenReelsPagerBehindHomeGivesNone() {
        val behind = node("clips_viewer_view_pager", Box(W, 0, 2 * W, 2250))

        assertEquals(Verdict.None, verdict(shorts, behind, actionBar, tab("feed_tab", selected = true), bar))
    }

    @Test
    fun pagerUnderTheHomeActionBarIsNotAReelViewer() {
        assertEquals(Verdict.None, verdict(shorts, pager, actionBar))
    }

    @Test
    fun pagerInsideTheHomeFeedIsNotAReelViewer() {
        val home = node("merged_feed_view_pager", FULL_BOX, children = arrayOf(node(children = arrayOf(pager))))

        assertEquals(Verdict.None, verdict(shorts, home))
    }

    @Test
    fun dmReelIsAllowed() {
        assertEquals(Verdict.None, verdict(dmAllowed, *dmReelNodes()))
    }

    @Test
    fun theReplyBarAloneMarksADmReel() {
        assertEquals(Verdict.None, verdict(dmAllowed, pager, node("reply_bar_edittext")))
    }

    @Test
    fun aFocusedCommentFieldMarksADmReelEvenWhenHidden() {
        fun field(focused: Boolean) = node("layout_comment_thread_edittext_multiline", visible = false, focused = focused)

        assertEquals(Verdict.None, verdict(dmAllowed, pager, field(true)))
        assertEquals(unsure, verdict(dmAllowed, pager, field(false)))
    }

    @Test
    fun aReelWithoutDmIdsIsBackedOutOfOnceConfirmed() {
        assertEquals(unsure, verdict(dmAllowed, pager))
        assertEquals(unsure, verdict(dmAllowed, pager, node("sender_username_or_fullname"), node("sender_timestamp")))
        assertEquals(unsure, verdict(dmAllowed, pager, node("reply_bar_edittext", visible = false)))
    }

    @Test
    fun dmReelWithSuggestionsIsBackedOutOf() {
        assertEquals(unsure, verdict(dmAllowed, *dmReelNodes(node("suggested_title"))))
    }

    @Test
    fun dmReelIsBackedOutOfAtOnceWhenNotAllowed() {
        assertEquals(Verdict.Back(Kind.SHORTS, confirmMs = 0), verdict(shorts, *dmReelNodes()))
    }

    @Test
    fun aSliverOfANeighbouringPagerIsNotAReelViewer() {
        assertEquals(Verdict.None, verdict(shorts, node("clips_viewer_view_pager", Box(1079, 0, 2159, 2250))))
    }

    @Test
    fun theSelectedReelsTabIsLeftByTappingHome() {
        val home = tab("feed_tab")
        val selected = tab("clips_tab", selected = true)
        val byIcon = tab("clips_tab", children = arrayOf(node("tab_icon", Box(0, BAR_TOP, 200, H), selected = true)))

        for (reels in listOf(selected, byIcon)) {
            for (config in listOf(shorts, dmAllowed)) {
                assertEquals(Verdict.Tap(home, Kind.SHORTS, orBack = true), verdict(config, pager, home, reels, bar))
            }
        }
    }

    @Test
    fun withoutAHomeTabTheSelectedReelsTabIsLeftForTheDms() {
        val dms = tab("direct_tab")

        assertEquals(
            Verdict.Tap(dms, Kind.SHORTS, orBack = true),
            verdict(shorts, pager, tab("clips_tab", selected = true), dms),
        )
    }

    @Test
    fun aDmReelPlaysEvenWithTheReelsTabSelected() {
        val nodes = dmReelNodes(tab("feed_tab"), tab("clips_tab", selected = true))

        assertEquals(Verdict.None, verdict(dmAllowed, *nodes))
    }

    @Test
    fun theReelsTabIsAllowedWithShortsOff() {
        assertEquals(Verdict.None, verdict(cover, pager, tab("feed_tab"), tab("clips_tab", selected = true), bar))
    }

    @Test
    fun aViewerOpenedFromAProfileOrExploreIsStillLeftByBack() {
        for (from in listOf("profile_tab", "search_tab", "feed_tab")) {
            val tabs = arrayOf(pager, tab("clips_tab"), tab(from, selected = true))

            assertEquals(Verdict.Back(Kind.SHORTS), verdict(shorts, *tabs))
            assertEquals(unsure, verdict(dmAllowed, *tabs))
        }
    }

    @Test
    fun aSelectedReelsTabWithoutAHomeTabFallsBackOnBack() {
        assertEquals(Verdict.Back(Kind.SHORTS), verdict(shorts, pager, tab("clips_tab", selected = true)))
    }

    @Test
    fun budgetRunningOutWhileLookingForTheHomeFeedGivesNone() {
        // The pager's eighth parent is the home feed's, so each one costs eight fetches and the 51st none.
        fun chain(): FakeNode = (1..7).fold(node("clips_viewer_view_pager", FULL_BOX)) { inner, _ ->
            node(box = FULL_BOX, children = arrayOf(inner))
        }
        val feed = node("merged_feed_view_pager", FULL_BOX, children = Array(51) { chain() })

        assertEquals(Verdict.None, verdict(shorts, feed))
    }

    // Rule 4: bottom bar

    @Test
    fun withoutABottomBarNothingIsCovered() {
        assertEquals(Verdict.None, verdict(cover, actionBar))
        assertEquals(Verdict.None, verdict(explore, searchField, grid))
    }

    @Test
    fun anyOfTheThreeTabsMarksTheBottomBar() {
        for (id in listOf("profile_tab", "search_tab", "direct_tab")) {
            assertEquals(covered(220), verdict(cover, actionBar, tab(id)))
        }
    }

    @Test
    fun aPageOpenedFromATabIsLeftAlone() {
        val back = node("action_bar_button_back")
        val home = tab("feed_tab", selected = true)
        val list = feed(post(900, 1900, "clips_container"))

        for (config in listOf(cover, dms, homeReels)) {
            assertEquals(Verdict.None, verdict(config, back, home, list, bar))
        }
    }

    // Rule 5: Explore

    @Test
    fun submittedSearchResultsAreNotCovered() {
        assertEquals(Verdict.None, verdict(explore, searchField, node("search_tab_bar_layout"), grid, bar))
    }

    @Test
    fun exploreIsCoveredBelowTheSearchField() {
        assertEquals(covered(210, Kind.EXPLORE), verdict(explore, searchField, grid, bar))
        assertEquals(covered(210, Kind.EXPLORE), verdict(explore, searchField, node("image_preview"), bar))
    }

    @Test
    fun focusedSearchFieldGivesNone() {
        val typing = node("action_bar_search_edit_text", Box(30, 90, 1050, 210), focused = true)

        assertEquals(Verdict.None, verdict(everything, typing, grid, bar))
    }

    @Test
    fun exploreNeedsItsGridAndTheOption() {
        assertEquals(Verdict.None, verdict(explore, searchField, bar))
        assertEquals(Verdict.None, verdict(explore, grid, bar))
        assertEquals(Verdict.None, verdict(off, searchField, grid, bar))
    }

    @Test
    fun tinyExploreAreaGivesNone() {
        val low = node("action_bar_search_edit_text", Box(30, 1900, 1050, 2100))

        assertEquals(Verdict.None, verdict(explore, low, grid, bar))
    }

    // Rule 6: Home

    @Test
    fun everySignOfHomeIsRecognised() {
        assertEquals(covered(0), verdict(cover, tab("feed_tab", selected = true), bar))
        assertEquals(covered(0), verdict(cover, tab("feed_tab", children = arrayOf(node("tab_icon", selected = true))), bar))
        assertEquals(covered(220), verdict(cover, actionBar, bar))
        assertEquals(covered(0), verdict(cover, node("merged_feed_view_pager", FULL_BOX), bar))
    }

    @Test
    fun otherTabsAreNotHome() {
        assertEquals(Verdict.None, verdict(cover, tab("feed_tab", children = arrayOf(node("tab_icon"))), bar))
        assertEquals(Verdict.None, verdict(dms, tab("feed_tab"), bar))
    }

    @Test
    fun openDmsTapsTheDirectTab() {
        val direct = tab("direct_tab")

        val result = verdict(dms, actionBar, direct)

        assertSame(direct, (result as Verdict.Tap).node)
    }

    @Test
    fun openDmsWithoutADirectTabGivesNone() {
        assertEquals(Verdict.None, verdict(dms, actionBar, tab("profile_tab")))
    }

    @Test
    fun coverStartsBelowTheLowerOfActionBarAndStories() {
        assertEquals(covered(520), verdict(cover, actionBar, tray, bar))
        val described = node(box = Box(0, 220, W, 500), desc = "reels tray container")
        assertEquals(covered(500), verdict(cover, actionBar, node(box = FULL_BOX, children = arrayOf(described)), bar))
    }

    @Test
    fun blockedStoriesAreCoveredToo() {
        assertEquals(covered(220), verdict(cover.copy(stories = true), actionBar, tray, bar))
    }

    @Test
    fun withoutTopRowsTheCoverStartsAtThePager() {
        val tabs = node("swipeable_tab_view_pager", Box(0, 80, W, 2250))

        assertEquals(covered(80), verdict(cover, tab("feed_tab", selected = true), tabs, bar))
        assertEquals(covered(80), verdict(cover.copy(stories = true), tab("feed_tab", selected = true), tray, tabs, bar))
    }

    @Test
    fun tinyHomeAreaGivesNone() {
        val tall = node("reels_tray_container", Box(0, 220, W, 2100))

        assertEquals(Verdict.None, verdict(cover, actionBar, tall, bar))
    }

    // Rule 7: Reels in the Home feed

    private fun post(top: Int, bottom: Int, id: String) =
        node(box = Box(40, top, 1040, bottom), children = arrayOf(node(children = arrayOf(node(id, Box(40, top, 1040, bottom))))))

    private fun feed(vararg posts: FakeNode) =
        node("list", Box(0, 220, W, 2250), scrollable = true, children = posts)

    @Test
    fun homeReelPostIsCovered() {
        val list = feed(post(220, 900, "row_feed_photo"), post(900, 1900, "clips_video_container"), post(1900, 2250, "clips_media_component"))

        assertEquals(
            Verdict.Cover(Box(40, 900, 1040, 1900), Kind.HOME_REELS),
            verdict(homeReels, actionBar, node(box = FULL_BOX, children = arrayOf(list)), bar),
        )
    }

    @Test
    fun onlyTheListedReelIdsMarkAPost() {
        val list = feed(post(900, 1900, "clips_author_username"))

        assertEquals(Verdict.None, verdict(homeReels, actionBar, list, bar))
    }

    @Test
    fun theTopmostReelPostIsTheOneCovered() {
        val list = feed(post(220, 800, "clips_video_container"), post(900, 1900, "clips_container"))

        assertEquals(Verdict.Cover(Box(40, 220, 1040, 800), Kind.HOME_REELS), verdict(homeReels, actionBar, list, bar))
    }

    @Test
    fun homeReelCoverIsClippedToTheList() {
        val list = feed(post(100, 260, "clips_video_container"))

        assertEquals(Verdict.Cover(Box(40, 220, 1040, 260), Kind.HOME_REELS), verdict(homeReels, actionBar, list, bar))
    }

    @Test
    fun homeReelCoverStaysAboveTheBottomBar() {
        val list = node("list", FULL_BOX, scrollable = true, children = arrayOf(post(2000, 2400, "clips_video_container")))

        assertEquals(Verdict.Cover(Box(40, 2000, 1040, BAR_TOP), Kind.HOME_REELS), verdict(homeReels, actionBar, list, bar))
    }

    @Test
    fun theLargestScrollableIsTheMainList() {
        val small = node("tray", Box(0, 220, W, 1500), scrollable = true, children = arrayOf(post(220, 1500, "clips_container")))
        val list = feed(post(900, 1900, "clips_media_component"))

        assertEquals(
            Verdict.Cover(Box(40, 900, 1040, 1900), Kind.HOME_REELS),
            verdict(homeReels, actionBar, small, list, bar),
        )
    }

    private fun scroller(id: String?, cls: String?, box: Box, vararg children: FakeNode) =
        FakeNode(name = id, cls = cls, box = box, scrollable = true, children = children.toList())

    private val pageBox = Box(0, 220, W, 2250)
    private val reelCover = Verdict.Cover(Box(40, 900, 1040, 1900), Kind.HOME_REELS)

    @Test
    fun theListInsideAPagerIsTheMainList() {
        val pagers = listOf(
            "swipeable_tab_view_pager" to null,
            "merged_feed_view_pager" to null,
            null to "androidx.viewpager.widget.ViewPager",
            "tabs" to "androidx.viewpager2.widget.ViewPager2",
        )

        for ((id, cls) in pagers) {
            val list = scroller(null, "androidx.recyclerview.widget.RecyclerView", pageBox, post(900, 1900, "clips_container"))
            val page = node(box = pageBox, children = arrayOf(list))

            assertEquals(reelCover, verdict(homeReels, actionBar, scroller(id, cls, FULL_BOX, page), bar))
        }
    }

    @Test
    fun pagerWithoutAListGivesNone() {
        val page = node(box = pageBox, children = arrayOf(post(900, 1900, "clips_container")))
        val pager = scroller("swipeable_tab_view_pager", null, FULL_BOX, page)

        assertEquals(Verdict.None, verdict(homeReels, actionBar, pager, bar))
    }

    @Test
    fun nestedCandidatesPickTheInnerOne() {
        val inner = scroller("list", null, Box(0, 220, W, 2000), post(900, 1900, "clips_container"))
        val outer = scroller("wrapper", null, pageBox, node(box = pageBox, children = arrayOf(inner)))

        assertEquals(reelCover, verdict(homeReels, actionBar, outer, bar))
    }

    @Test
    fun aSingleChildFillingTheListGivesNone() {
        // 1,827 of 2,030 is exactly the 90% that counts as filling it.
        assertEquals(Verdict.None, verdict(homeReels, actionBar, feed(post(220, 2047, "clips_container")), bar))
        val gone = post(2400, 2900, "row_feed_photo")
        assertEquals(Verdict.None, verdict(homeReels, actionBar, feed(post(220, 2250, "clips_container"), gone), bar))
        assertTrue(verdict(homeReels, actionBar, feed(post(220, 2046, "clips_container")), bar) is Verdict.Cover)
    }

    @Test
    fun aFillingItemIsCoveredWhenAnotherChildIsOnScreen() {
        val above = post(220, 260, "row_feed_photo")
        val below = post(2200, 2250, "row_feed_photo")

        for (list in listOf(feed(above, post(260, 2250, "clips_container")), feed(post(220, 2200, "clips_container"), below))) {
            assertTrue(verdict(homeReels, actionBar, list, bar) is Verdict.Cover)
        }
    }

    @Test
    fun homeReelsNeedsAListOfHalfTheScreen() {
        val short = node("list", Box(0, 220, W, 1300), scrollable = true, children = arrayOf(post(220, 900, "clips_container")))

        assertEquals(Verdict.None, verdict(homeReels, actionBar, short, bar))
    }

    @Test
    fun homeReelsGivesNoneWhenOffOrAwayFromHome() {
        val list = feed(post(900, 1900, "clips_video_container"))

        assertEquals(Verdict.None, verdict(off, actionBar, list, bar))
        assertEquals(Verdict.None, verdict(homeReels, list, bar))
        assertEquals(Verdict.None, verdict(homeReels, actionBar, list))
    }

    @Test
    fun offScreenAndHiddenReelsAreIgnored() {
        val gone = node(box = Box(40, 2400, 1040, 2900), children = arrayOf(node("clips_container", Box(40, 2400, 1040, 2900))))
        val hidden = node(box = Box(40, 220, 1040, 900), children = arrayOf(node("clips_media_component", visible = false)))

        assertEquals(Verdict.None, verdict(homeReels, actionBar, feed(hidden, gone), bar))
    }

    @Test
    fun reelsDeeperThanEightLevelsFromTheListAreNotSeen() {
        fun nested(levels: Int): FakeNode =
            if (levels == 1) node("clips_container", Box(0, 300, W, 900))
            else node(box = Box(0, 300, W, 900), children = arrayOf(nested(levels - 1)))

        assertTrue(verdict(homeReels, actionBar, feed(nested(8)), bar) is Verdict.Cover)
        assertEquals(Verdict.None, verdict(homeReels, actionBar, feed(nested(9)), bar))
    }

    @Test
    fun homeReelCoverStartsBelowTheActionBar() {
        val list = node("list", FULL_BOX, scrollable = true, children = arrayOf(post(100, 900, "clips_container")))

        assertEquals(Verdict.Cover(Box(40, 220, 1040, 900), Kind.HOME_REELS), verdict(homeReels, actionBar, list, bar))
    }

    // Cost

    @Test
    fun hugeTreeVisitsAtMost400Nodes() {
        // A Reel filling a list of 1,000 hidden posts: the search for a neighbour is the walk that is left.
        val hidden = Array(1_000) { FakeNode(visible = false) }
        val huge = hugeScreen(PKG, actionBar, feed(post(220, 2250, "clips_container"), *hidden), bar)

        assertEquals(Verdict.None, InstagramRule.evaluate(huge, homeReels))
        assertTrue("fetched ${huge.fetched}", huge.fetched in 1..400)
    }

    @Test
    fun feedIsStillCoveredWhenTheStoriesRowSearchRunsOut() {
        val pagerTop = node("swipeable_tab_view_pager", Box(0, 80, W, 2250))
        val cases = listOf(
            covered(220) to hugeScreen(PKG, actionBar, bar),
            covered(80) to hugeScreen(PKG, tab("feed_tab", selected = true), pagerTop, bar),
            covered(0) to hugeScreen(PKG, tab("feed_tab", selected = true), bar),
        )

        for ((expected, huge) in cases) {
            assertEquals(expected, InstagramRule.evaluate(huge, cover))
            assertTrue("fetched ${huge.fetched}", huge.fetched in 1..400)
        }
    }

    @Test
    fun hugeTreeWithStoriesByIdNeedsNoWalk() {
        val huge = hugeScreen(PKG, actionBar, tray, bar)

        assertEquals(covered(520), InstagramRule.evaluate(huge, cover))
        assertEquals(0, huge.fetched)
    }

    @Test
    fun everythingOffDoesNoLookups() {
        val s = screen(PKG, pager, actionBar, bar)

        assertEquals(Verdict.None, InstagramRule.evaluate(s, off))
        assertEquals(0, s.byIdCalls)
        assertEquals(0, s.fetched)
    }
}

private val FULL_BOX = Box(0, 0, W, H)
