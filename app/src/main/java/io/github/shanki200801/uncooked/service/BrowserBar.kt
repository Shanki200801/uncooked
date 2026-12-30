package io.github.shanki200801.uncooked.service

import io.github.shanki200801.uncooked.core.Box
import io.github.shanki200801.uncooked.core.Screen
import io.github.shanki200801.uncooked.core.UiNode
import io.github.shanki200801.uncooked.core.rules.Walker
import io.github.shanki200801.uncooked.core.rules.isShowing
import io.github.shanki200801.uncooked.core.rules.showing
import io.github.shanki200801.uncooked.core.rules.showingBox

/** A browser's address bar; [focused] means the user is typing in it. */
data class AddressBar(val text: String, val focused: Boolean, val box: Box)

/** Reads the address bar of the supported browsers. */
// Browser ids adapted from curbox (BrowserUrlBarIds.kt).
object BrowserBar {
    /** Firefox draws its bar with Compose, whose test tags cannot be looked up and have to be walked to. */
    private const val FIREFOX_TAG = "ADDRESSBAR_URL_BOX"

    val ids: Map<String, String> = mapOf(
        "com.android.chrome" to "url_bar",
        "com.brave.browser" to "url_bar",
        "com.vivaldi.browser" to "url_bar",
        "com.microsoft.emmx" to "url_bar",
        "app.vanadium.browser" to "url_bar",
        "org.cromite.cromite" to "url_bar",
        "com.opera.browser" to "url_field",
        "org.mozilla.focus" to "mozac_browser_toolbar_url_view",
        "org.mozilla.firefox" to FIREFOX_TAG,
        "org.mozilla.fennec_fdroid" to FIREFOX_TAG,
    )

    /** Null when there is no bar to read. */
    fun read(s: Screen): AddressBar? {
        val id = ids[s.pkg] ?: return null
        val walker = Walker()
        val bar = if (id == FIREFOX_TAG) taggedBar(s, walker) else s.showing(id)
        val box = bar?.let(s::showingBox) ?: return null
        val holder = walker.find(bar, maxDepth = 3, expand = { true }) { it.text != null }
        val text = holder?.text ?: bar.desc ?: return null
        return AddressBar(text, bar.focused || holder?.focused == true, box)
    }

    // Web pages are not entered: they hold most nodes, and a page could give an element the same id.
    private fun taggedBar(s: Screen, walker: Walker): UiNode? = s.root()?.let { root ->
        walker.find(root, expand = { s.isShowing(it) && it.cls != "android.webkit.WebView" }) {
            it.id == FIREFOX_TAG && s.isShowing(it)
        }
    }
}
