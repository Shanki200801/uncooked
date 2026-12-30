package io.github.shanki200801.uncooked.service

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import io.github.shanki200801.uncooked.R
import io.github.shanki200801.uncooked.core.Box

/**
 * Owns our windows over other apps: at most one of a cover over part of an app, a site panel over a
 * browser's page, or a panel over the whole screen. [windowsBeforePanel] is asked as a full-screen panel
 * opens, for [behindPanel].
 */
class OverlayHost(
    private val service: AccessibilityService,
    private val windowsBeforePanel: () -> Set<Int>,
) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private var coverView: View? = null
    private var panelView: View? = null
    private var pageView: View? = null
    private var pageBox: Box? = null
    private var pageLabel: String? = null

    var coverBox: Box? = null
        private set
    private var coverLetsTouchesThrough = false

    /** The snapshot of other apps' windows taken as the full-screen panel opened; empty without one. */
    var behindPanel: Set<Int> = emptySet()
        private set

    val isCover: Boolean get() = coverView != null
    /** A full-screen panel, which holds the focus. */
    val isPanel: Boolean get() = panelView != null
    val isPage: Boolean get() = pageView != null
    val isUp: Boolean get() = isCover || isPanel || isPage

    /** Our windows added and removed so far, and the one that is up, for the debug build's tests. */
    var adds = 0
        private set
    var removes = 0
        private set
    val view: View? get() = coverView ?: panelView ?: pageView

    /** The whole display, cutouts and bars included, in its current rotation. */
    fun screenBox(): Box {
        val r = windows.maximumWindowMetrics.bounds
        return Box(0, 0, r.width(), r.height())
    }

    /** [appArea] on this display. */
    fun appArea(bounds: Box, root: Box, titled: Boolean): AppArea {
        val margin = (WINDOW_MARGIN_DP * service.resources.displayMetrics.density).toInt()
        // Untried below Android 13, where a window floating free of every edge is left alone as well.
        val judgeByEdges = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
        return appArea(bounds, root, screenBox(), margin, judgeByEdges, titled, ::bars)
    }

    /** The area a site panel may use. */
    fun pageArea(): Box = betweenBars(screenBox(), bars())

    /**
     * Puts the cover at [wanted], in screen coordinates, short of the navigation bar. With [letTouchesThrough]
     * it only hides: the app under it is still scrolled by a swipe that starts on the cover.
     */
    fun cover(wanted: Box, letTouchesThrough: Boolean) {
        removePanel()
        removePage()
        val box = wanted.intersect(aboveNavigation(screenBox(), bars()))
        if (box.isEmpty) return removeCover()
        val view = coverView
        if (view == null) {
            val added = coverView(service)
            if (!add(added, coverParams(box, letTouchesThrough))) return
            coverView = added
        } else if (box != coverBox || letTouchesThrough != coverLetsTouchesThrough) {
            windows.updateViewLayout(view, coverParams(box, letTouchesThrough))
        }
        coverBox = box
        coverLetsTouchesThrough = letTouchesThrough
    }

    /** Puts the site panel at [box]. It takes no focus, so the browser around it stays usable. */
    fun page(p: Panel.SiteBlock, box: Box) {
        removeCover()
        removePanel()
        val view = pageView
        if (view != null && p.label == pageLabel) {
            if (box != pageBox) {
                windows.updateViewLayout(view, coverParams(box))
                pageBox = box
            }
            return
        }
        removePage()
        val added = PanelView(service, p)
        if (add(added, coverParams(box))) {
            pageView = added
            pageBox = box
            pageLabel = p.label
        }
    }

    /** Shows [p] unless a panel is already up: panels never stack. */
    fun panel(p: Panel) {
        if (isPanel) return
        removeCover()
        removePage()
        // Read before the panel is there to hide anything.
        val behind = windowsBeforePanel()
        val view = PanelView(service, p)
        if (add(view, panelParams())) {
            panelView = view
            behindPanel = behind
        }
    }

    /** Fits a full-screen panel to the screen again, after a rotation for one. */
    fun relayout() {
        panelView?.let { windows.updateViewLayout(it, panelParams()) }
    }

    fun clear() {
        removeCover()
        removePanel()
        removePage()
    }

    fun removePage() {
        pageView?.let(::remove)
        pageView = null
        pageBox = null
        pageLabel = null
    }

    private fun removeCover() {
        coverView?.let(::remove)
        coverView = null
        coverBox = null
    }

    private fun removePanel() {
        panelView?.let(::remove)
        panelView = null
        behindPanel = emptySet()
    }

    private fun remove(view: View) {
        windows.removeView(view)
        removes++
    }

    private fun add(view: View, params: LayoutParams): Boolean = try {
        windows.addView(view, params)
        adds++
        true
    } catch (e: WindowManager.BadTokenException) {
        false // the service is being disconnected and may no longer add windows
    }

    private fun coverParams(box: Box, letTouchesThrough: Boolean = false): LayoutParams {
        val flags = LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCH_MODAL or
            LayoutParams.FLAG_LAYOUT_NO_LIMITS
        return boxParams(box, if (letTouchesThrough) flags or LayoutParams.FLAG_NOT_TOUCHABLE else flags)
    }

    // Focusable, so it has the Back key, but touches outside it still reach the navigation bar.
    private fun panelParams(): LayoutParams {
        val flags = LayoutParams.FLAG_NOT_TOUCH_MODAL or LayoutParams.FLAG_LAYOUT_NO_LIMITS
        return boxParams(aboveNavigation(screenBox(), bars()), flags).apply {
            title = service.getString(R.string.app_name)
        }
    }

    private fun bars(): SystemBars {
        val insets = windows.maximumWindowMetrics.windowInsets
        val navigation = insets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars())
        val status = insets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars())
        return SystemBars(status.top, navigation.left, navigation.right, navigation.bottom)
    }

    private fun boxParams(box: Box, flags: Int) = params(box.width, box.height, flags).apply {
        x = box.l
        y = box.t
    }

    private fun params(width: Int, height: Int, flags: Int) = LayoutParams(
        width,
        height,
        LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        flags or LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.OPAQUE,
    ).apply {
        gravity = Gravity.TOP or Gravity.LEFT
        // Without these, x and y would be measured from inside the bars and the cutout.
        fitInsetsTypes = 0
        layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    }

    private companion object {
        /** Clearly more than the 30 dp around a floating window that resizes it. */
        const val WINDOW_MARGIN_DP = 40
    }
}
