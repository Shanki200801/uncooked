package io.github.shanki200801.uncooked.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import io.github.shanki200801.uncooked.R
import io.github.shanki200801.uncooked.core.AppConfig
import io.github.shanki200801.uncooked.core.Config
import io.github.shanki200801.uncooked.core.LockHash
import io.github.shanki200801.uncooked.core.defaultAppConfig
import io.github.shanki200801.uncooked.core.touch
import io.github.shanki200801.uncooked.data.Store
import io.github.shanki200801.uncooked.service.GuardService
import io.github.shanki200801.uncooked.service.runTileAction
import java.time.LocalDate
import kotlin.concurrent.thread

/** The one screen of the app. Each page is rebuilt from the [store] after anything changes. */
class MainActivity : Activity() {
    internal enum class Page { APPS, STATS, SETTINGS, DETAIL }

    internal lateinit var store: Store
        private set

    internal var page = Page.APPS
        private set

    /** The app shown by [Page.DETAIL]. */
    internal var detail = ""
        private set

    internal var statsDays = 1

    /** Screen time, read while the Stats page is open; null until it has been read. */
    internal var usage: Map<String, Long>? = null
    internal var usageDays = 0

    internal val dialogs = mutableListOf<AlertDialog>()

    /** Opened by a tap on the Quick Settings tile that is still to be carried out. */
    private var fromTile = false

    private lateinit var scroll: ScrollView
    private val later = Runnable { render() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store.get(this)
        savedInstanceState?.let {
            page = Page.entries[it.getInt(PAGE)]
            detail = it.getString(DETAIL).orEmpty()
            statsDays = it.getInt(DAYS, 1)
        }
        // Opened again from Recents, Android repeats the first intent; the tile was not tapped again.
        val repeated = savedInstanceState != null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        fromTile = !repeated && intent.getBooleanExtra(TILE, false)
        live = this
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(PAGE, page.ordinal)
        outState.putString(DETAIL, detail)
        outState.putInt(DAYS, statsDays)
    }

    override fun onResume() {
        super.onResume()
        // The service and usage access are switched in system settings, so both may have changed.
        usage = null
        // Posted, so as not to draw from inside the service's own start or stop.
        GuardService.onLiveChange = { window.decorView.post { render() } }
        if (isServiceOn()) {
            val today = LocalDate.now().toEpochDay()
            // Starts the no-pause streak on the first day.
            store.stats = store.stats.touch(today)
        }
        render()
        continueFromTile()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        fromTile = intent.getBooleanExtra(TILE, false)
    }

    /**
     * The tile sends its tap here when the password is needed. Any app can start this activity, so without a
     * password to ask for nothing happens.
     */
    private fun continueFromTile() {
        if (!fromTile) return
        fromTile = false
        if (store.config.lockHash == null || !isServiceOn()) return
        guarded {
            runTileAction(this, store.config.tile)
            render()
        }
    }

    override fun onPause() {
        GuardService.onLiveChange = null
        window.decorView.removeCallbacks(later)
        // Leaving the app ends the visit. A pause says so for Home, Recents and the screen going off alike;
        // a stop can come seconds later or, under Recents, not at all. A rotation is not leaving.
        if (!isChangingConfigurations) endVisit()
        super.onPause()
    }

    // Under Recents the activity can stay resumed, and only this is called. From Android 10.
    override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
        super.onTopResumedActivityChanged(isTopResumedActivity)
        if (!isTopResumedActivity) endVisit()
    }

    /** Forgets the password, and closes dialogs with whatever was typed into them. */
    private fun endVisit() {
        unlocked = false
        dialogs.toList().forEach { it.dismiss() }
    }

    override fun onDestroy() {
        dialogs.toList().forEach { it.dismiss() }
        if (live === this) live = null
        super.onDestroy()
    }

    @Deprecated("The manifest opts out of the predictive back callback")
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (page == Page.APPS || !isServiceOn()) super.onBackPressed() else open(Page.APPS)
    }

    internal fun open(target: Page, pkg: String = "") {
        page = target
        detail = pkg
        usage = null
        render(keepPosition = false)
    }

    /** Draws the current page. The scroll position and the screen reader's focus stay where they were. */
    internal fun render(keepPosition: Boolean = true) {
        val onboarding = !isServiceOn()
        val y = if (keepPosition && ::scroll.isInitialized) scroll.scrollY else 0
        val focused = if (keepPosition) accessibilityFocus() else null

        val column = column().apply { setPadding(dp(16), dp(8), dp(16), dp(24)) }
        when {
            onboarding -> onboarding(column)
            page == Page.APPS -> appsPage(column)
            page == Page.STATS -> statsPage(column)
            page == Page.SETTINGS -> settingsPage(column)
            else -> detailPage(column)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BACKGROUND)
        }
        scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            addView(column, MATCH_PARENT, WRAP_CONTENT)
        }
        root.addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        if (!onboarding && page != Page.DETAIL) root.addView(tabBar(), MATCH_PARENT, WRAP_CONTENT)
        root.setOnApplyWindowInsetsListener(::pad)
        setContentView(root)
        root.requestApplyInsets()
        scroll.post {
            scroll.scrollTo(0, y)
            focused?.let { column.findViewWithTag<View>(it) }
                ?.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
        }
    }

    /** Draws again after [delayMs], if the app is still open by then. */
    internal fun renderAfter(delayMs: Long) {
        window.decorView.removeCallbacks(later)
        window.decorView.postDelayed(later, delayMs)
    }

    private fun accessibilityFocus(): Any? {
        fun find(v: View): View? = when {
            v.isAccessibilityFocused -> v
            v is android.view.ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it)) }
            else -> null
        }
        return find(window.decorView)?.tag
    }

    private fun tabBar(): View = LinearLayout(this).apply {
        setBackgroundColor(CARD)
        val tabs = listOf(Page.APPS to R.string.tab_apps, Page.STATS to R.string.tab_stats,
            Page.SETTINGS to R.string.tab_settings)
        for ((target, name) in tabs) {
            val tab = textButton(getString(name), "tab:${target.name}") { open(target) }
            tab.isSelected = page == target
            tab.setTextColor(if (tab.isSelected) TEXT else SECONDARY)
            if (tab.isSelected) tab.paint.isUnderlineText = true
            // Each as wide as its word, plus a share of the rest: large text then needs no line break.
            tab.setPadding(dp(4), dp(8), dp(4), dp(8))
            addView(tab, LinearLayout.LayoutParams(WRAP_CONTENT, MATCH_PARENT, 1f))
        }
    }

    /** Keeps the content clear of the system bars, the cutout and the keyboard. */
    private fun pad(root: View, insets: WindowInsets): WindowInsets {
        val types = WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime()
        val i = insets.getInsets(types)
        root.setPadding(i.left, i.top, i.right, i.bottom)
        return insets
    }

    internal fun isServiceOn(): Boolean = GuardService.isOn(this)

    // --- changes

    /** Runs [action], after asking for the password if one is set and this visit has not given it. */
    internal fun guarded(action: () -> Unit) {
        val hash = store.config.lockHash
        if (hash == null || unlocked) return action()
        val field = passwordField(R.string.password_hint, "field:unlock")
        var done = false
        val content = column().apply { add(field) }
        val error = content.errorLine()
        lateinit var dialog: AlertDialog
        dialog = dialog(getString(R.string.unlock_title), content, getString(R.string.unlock)) {
            val password = field.text.toString()
            dialog.offMain({ LockHash.verify(password, hash) }) { right ->
                if (right) {
                    unlocked = true
                    done = true
                    dialog.dismiss()
                    action()
                } else {
                    error.setText(R.string.wrong_password)
                }
            }
            false
        }
        dialog.setOnDismissListener {
            dialogs.remove(it)
            // Puts back a switch that moved without the password.
            if (!done && !isDestroyed) render()
        }
    }

    /**
     * Runs [work], which is slow, on another thread, as this one is shared with the accessibility service.
     * The dialog's button is off meanwhile. If the dialog has been closed by then, [then] is not run.
     */
    internal fun <T> AlertDialog.offMain(work: () -> T, then: (T) -> Unit) {
        val button = getButton(AlertDialog.BUTTON_POSITIVE)
        button.isEnabled = false
        thread {
            val result = work()
            runOnUiThread {
                if (!isShowing) return@runOnUiThread
                button.isEnabled = true
                then(result)
            }
        }
    }

    internal fun passwordField(hint: Int, tag: String): EditText = EditText(this).apply {
        this.tag = tag
        setHint(hint)
        isSingleLine = true
        minHeight = dp(48)
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        // Password fields default to a monospace font, whose hint does not fit at large text sizes.
        typeface = Typeface.DEFAULT
    }

    /** Every write of the settings goes through here, and so past the password. */
    internal fun change(then: () -> Unit = { render() }, edit: (Config) -> Config) = guarded {
        store.config = edit(store.config)
        then()
    }

    internal fun appConfig(pkg: String): AppConfig = store.config.apps[pkg] ?: defaultAppConfig(pkg)

    internal fun changeApp(pkg: String, edit: (AppConfig) -> AppConfig) =
        change { it.copy(apps = it.apps + (pkg to edit(it.apps[pkg] ?: defaultAppConfig(pkg)))) }

    companion object {
        /** The activity that exists, for the debug build's tests. */
        internal var live: MainActivity? = null
            private set

        /** The password was given in this visit. It outlives a rotation, not the process. */
        private var unlocked = false

        /** The extra that marks a start by the tile. */
        internal const val TILE = "tile"

        private const val PAGE = "page"
        private const val DETAIL = "detail"
        private const val DAYS = "days"
    }
}
