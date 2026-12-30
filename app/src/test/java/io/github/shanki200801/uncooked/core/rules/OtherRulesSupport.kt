package io.github.shanki200801.uncooked.core.rules

import io.github.shanki200801.uncooked.core.AppConfig
import io.github.shanki200801.uncooked.core.AppRule
import io.github.shanki200801.uncooked.core.Box
import io.github.shanki200801.uncooked.core.FakeNode
import io.github.shanki200801.uncooked.core.H
import io.github.shanki200801.uncooked.core.Kind
import io.github.shanki200801.uncooked.core.Verdict
import io.github.shanki200801.uncooked.core.W
import io.github.shanki200801.uncooked.core.defaultAppConfig
import io.github.shanki200801.uncooked.core.screen
import org.junit.Assert.assertEquals

internal val BACK = Verdict.Back(Kind.SHORTS)

/** A box of the whole width from the top, [percent] of the screen high. */
internal fun tall(percent: Int) = Box(0, 0, W, H * percent / 100)

internal fun on(pkg: String) = defaultAppConfig(pkg).copy(shorts = true)

internal fun AppRule.verdict(pkg: String, vararg nodes: FakeNode, config: AppConfig = on(pkg)): Verdict =
    evaluate(screen(pkg, *nodes), config)

internal fun AppRule.assertShortsOffDoesNothing(pkg: String, vararg nodes: FakeNode) {
    val s = screen(pkg, *nodes)
    assertEquals(Verdict.None, evaluate(s, on(pkg).copy(shorts = false)))
    assertEquals(0, s.byIdCalls)
    assertEquals(0, s.fetched)
}

internal const val RECYCLER = "androidx.recyclerview.widget.RecyclerView"

/** A 16:9 video across the screen, as posts in a feed have. */
internal val WIDE_VIDEO = Box(0, 300, W, 908)

/** The video-pager shape: a list holding a page holding a video surface. */
internal fun videoPager(
    list: Box = tall(80),
    listClass: String = RECYCLER,
    listId: String? = null,
    page: Box = tall(80),
    pageClass: String = "android.widget.Button",
    longClickable: Boolean = true,
    surface: Box = tall(80),
    surfaceClass: String = "android.view.SurfaceView",
    scrollable: Boolean = true,
    visible: Boolean = true,
) = FakeNode(
    name = listId,
    cls = listClass,
    box = list,
    scrollable = scrollable,
    visible = visible,
    children = listOf(
        FakeNode(
            cls = pageClass,
            box = page,
            longClickable = longClickable,
            children = listOf(FakeNode(children = listOf(FakeNode(cls = surfaceClass, box = surface)))),
        ),
    ),
)

/** A tab pager holding a feed whose post has a 16:9 video. */
internal fun feedInTabPager() = FakeNode(
    cls = "androidx.viewpager.widget.ViewPager",
    scrollable = true,
    children = listOf(FakeNode(children = listOf(videoPager(list = tall(90), surface = WIDE_VIDEO)))),
)
