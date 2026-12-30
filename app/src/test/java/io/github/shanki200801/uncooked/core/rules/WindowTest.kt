package io.github.shanki200801.uncooked.core.rules

import io.github.shanki200801.uncooked.core.AppConfig
import io.github.shanki200801.uncooked.core.AppRule
import io.github.shanki200801.uncooked.core.Box
import io.github.shanki200801.uncooked.core.FakeNode
import io.github.shanki200801.uncooked.core.FakeScreen
import io.github.shanki200801.uncooked.core.FeedMode
import io.github.shanki200801.uncooked.core.H
import io.github.shanki200801.uncooked.core.Kind
import io.github.shanki200801.uncooked.core.Verdict
import io.github.shanki200801.uncooked.core.W
import io.github.shanki200801.uncooked.core.defaultAppConfig
import org.junit.Assert.assertEquals
import org.junit.Test

private const val INSTAGRAM = "com.instagram.android"
private const val YOUTUBE = "com.google.android.youtube"
private const val TIKTOK = "com.zhiliaoapp.musically"
private const val REDDIT = "com.reddit.frontpage"

/** Windows that leave part of the display to another app. */
private val TOP = Box(0, 0, W, H / 2 - 10)
private val BOTTOM = Box(0, H / 2 + 10, W, H)
private val LEFT = Box(0, 0, W / 2 - 10, H)
private val RIGHT = Box(W / 2 + 10, 0, W, H)
private val FREEFORM = Box(200, 500, 900, 1700)
private val PARTS = listOf(TOP, BOTTOM, LEFT, RIGHT, FREEFORM)

private val off = defaultAppConfig(INSTAGRAM).copy(shorts = false, hideHomeReels = false, allowDmReels = false)

/** A strip across [w], [from] its top to [to]. */
private fun strip(w: Box, from: Int, to: Int) = Box(w.l, w.t + from, w.r, w.t + to)

private fun AppRule.within(w: Box, pkg: String, vararg nodes: FakeNode, config: AppConfig = on(pkg)): Verdict =
    evaluate(FakeScreen(pkg, FakeNode(box = w, children = nodes.toList()), window = w), config)

private fun bottomBar(w: Box) = FakeNode("direct_tab", box = Box(w.l, w.b - 100, w.l + 100, w.b))

class WindowTest {
    @Test
    fun theFeedCoverStaysInsideTheAppsWindow() {
        for (w in PARTS) {
            val verdict = InstagramRule.within(
                w,
                INSTAGRAM,
                FakeNode("main_feed_action_bar", box = strip(w, 0, 100)),
                bottomBar(w),
                config = off.copy(feed = FeedMode.COVER),
            )
            assertEquals(Verdict.Cover(Box(w.l, w.t + 100, w.r, w.b - 100), Kind.FEED), verdict)
        }
    }

    @Test
    fun aFeedCoverWithNothingToStartUnderStartsAtTheWindowsTop() {
        for (w in PARTS) {
            val verdict = InstagramRule.within(
                w,
                INSTAGRAM,
                FakeNode("merged_feed_view_pager", box = w),
                bottomBar(w),
                config = off.copy(feed = FeedMode.COVER),
            )
            assertEquals(Verdict.Cover(Box(w.l, w.t, w.r, w.b - 100), Kind.FEED), verdict)
        }
    }

    @Test
    fun theExploreCoverStaysInsideTheAppsWindow() {
        for (w in PARTS) {
            val verdict = InstagramRule.within(
                w,
                INSTAGRAM,
                FakeNode("action_bar_search_edit_text", box = strip(w, 0, 100)),
                FakeNode("grid_card_layout_container", box = strip(w, 100, 400)),
                bottomBar(w),
                config = off.copy(explore = true),
            )
            assertEquals(Verdict.Cover(Box(w.l, w.t + 100, w.r, w.b - 100), Kind.EXPLORE), verdict)
        }
    }

    @Test
    fun aHomeReelIsCoveredInsideTheAppsWindow() {
        for (w in PARTS) {
            val post = strip(w, 100, 400)
            val reel = FakeNode(box = post, children = listOf(FakeNode("clips_video_container", box = post)))
            val list = FakeNode(box = w, scrollable = true, children = listOf(reel))
            val verdict = InstagramRule.within(
                w,
                INSTAGRAM,
                FakeNode("main_feed_action_bar", box = strip(w, 0, 100)),
                list,
                bottomBar(w),
                config = off.copy(hideHomeReels = true),
            )
            assertEquals(Verdict.Cover(strip(w, 100, 400), Kind.HOME_REELS), verdict)
        }
    }

    @Test
    fun shortsFillingAPartWindowAreBackedOutOf() {
        for (w in PARTS) {
            assertEquals(BACK, YouTubeRule.within(w, YOUTUBE, FakeNode("reel_recycler", box = w)))
        }
    }

    @Test
    fun aPlayerSmallForItsPartWindowGivesNone() {
        for (w in PARTS) {
            val small = strip(w, 0, w.height * 69 / 100)
            assertEquals(Verdict.None, YouTubeRule.within(w, YOUTUBE, FakeNode("reel_recycler", box = small)))
        }
    }

    @Test
    fun aReelFillingAPartWindowIsBackedOutOf() {
        for (w in PARTS) {
            val pager = FakeNode("clips_viewer_view_pager", box = w)
            val verdict = InstagramRule.within(w, INSTAGRAM, pager, config = off.copy(shorts = true))
            assertEquals(Verdict.Back(Kind.SHORTS), verdict)
        }
    }

    @Test
    fun aTikTokPlayerFillingAPartWindowIsCoveredThereOnly() {
        for (w in PARTS) {
            val verdict = TikTokRule.within(w, TIKTOK, FakeNode("player_view", box = w))
            assertEquals(Verdict.Cover(w, Kind.SHORTS), verdict)
        }
    }

    @Test
    fun aVideoPagerFillingATallPartWindowIsBackedOutOf() {
        for (w in listOf(LEFT, RIGHT, FREEFORM)) {
            assertEquals(BACK, RedditRule.within(w, REDDIT, videoPager(list = w, page = w, surface = w)))
        }
    }

    @Test
    fun aVideoPagerInAPartWindowThatIsNotTallIsLeftAlone() {
        for (w in listOf(TOP, BOTTOM)) {
            assertEquals(Verdict.None, RedditRule.within(w, REDDIT, videoPager(list = w, page = w, surface = w)))
        }
    }

    @Test
    fun aSquareFeedVideoInAHalfWindowIsLeftAlone() {
        val square = strip(TOP, 0, W)
        val pager = videoPager(list = TOP, page = TOP, surface = square)
        assertEquals(Verdict.None, RedditRule.within(TOP, REDDIT, pager))
        assertEquals(Verdict.None, FacebookRule.within(TOP, "com.facebook.katana", pager))
    }

    @Test
    fun aVideoPagerFillingAWideDisplayIsStillBackedOutOf() {
        val wide = Box(0, 0, W, 600)
        val pager = videoPager(list = wide, page = wide, surface = wide)
        val screen = FakeScreen(REDDIT, FakeNode(box = wide, children = listOf(pager)), W, 600)
        assertEquals(BACK, RedditRule.evaluate(screen, on(REDDIT)))
    }

    @Test
    fun nothingOutsideTheAppsWindowCounts() {
        val player = FakeNode("player_view", box = Box(0, 0, W, H))
        assertEquals(Verdict.Cover(RIGHT, Kind.SHORTS), TikTokRule.within(RIGHT, TIKTOK, player))
    }
}
