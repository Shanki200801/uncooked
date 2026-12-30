package io.github.shanki200801.uncooked.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.util.Base64
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.Checkable
import android.widget.TextView
import io.github.shanki200801.uncooked.core.Config
import io.github.shanki200801.uncooked.core.ConfigJson
import io.github.shanki200801.uncooked.core.PauseState
import io.github.shanki200801.uncooked.core.StatsBook
import io.github.shanki200801.uncooked.core.StatsJson
import io.github.shanki200801.uncooked.core.isActive
import io.github.shanki200801.uncooked.data.Store
import io.github.shanki200801.uncooked.service.GuardService
import io.github.shanki200801.uncooked.service.OverlayHost
import io.github.shanki200801.uncooked.ui.MainActivity
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * How the emulator tests set the app up and read it. The answer is the broadcast's result data. It holds
 * counters, the state of our own windows and, for `outline` and `fresh`, the structure of the screen in front
 * with a fixed list of interface words. It never holds other text from the screen.
 */
class E2eReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = Store.get(context)
        resultData = when (intent.getStringExtra("cmd")) {
            "config" -> {
                store.config = ConfigJson.decode(decoded(intent))
                "ok"
            }
            "reset" -> {
                store.config = Config(emptyMap())
                store.stats = StatsBook(0, emptyMap())
                store.pauses = PauseState()
                "ok"
            }
            "pause" -> {
                val millis = intent.getIntExtra("seconds", 0) * 1_000L
                store.pauses = PauseState(System.currentTimeMillis() + millis)
                "ok"
            }
            "dump" -> dump(store)
            "getconfig" -> ConfigJson.encode(store.config)
            "stats" -> {
                store.stats = StatsJson.decode(decoded(intent))
                "ok"
            }
            "find" -> find(intent.getStringExtra("key").orEmpty())
            "outline" -> GuardService.live?.let { outline(it) } ?: "not bound"
            "fresh" -> GuardService.live?.let { if (android.os.Build.VERSION.SDK_INT >= 33) it.clearCache(); outline(it) } ?: "not bound"
            else -> "unknown"
        }
    }

    private fun decoded(intent: Intent) =
        String(Base64.decode(intent.getStringExtra("json64").orEmpty(), Base64.DEFAULT))

    /**
     * Our own screen's view with the tag or text [key], scrolled into view: "l t r b checked". "absent" when
     * the screen, or the dialog on top of it, has none; empty when there is no screen of ours at all.
     */
    private fun find(key: String): String {
        val activity = MainActivity.live ?: return ""
        val window = activity.dialogs.lastOrNull()?.window ?: activity.window
        val view = search(window.decorView, key) ?: return "absent"
        view.requestRectangleOnScreen(Rect(0, 0, view.width, view.height), true)
        val at = IntArray(2).also(view::getLocationOnScreen)
        val on = (view as? Checkable)?.isChecked ?: view.isSelected
        return "${at[0]} ${at[1]} ${at[0] + view.width} ${at[1] + view.height} $on"
    }

    private fun search(view: View, key: String): View? {
        if (view.visibility != View.VISIBLE) return null
        if (view.tag == key || (view as? TextView)?.text?.toString() == key) return view
        if (view !is ViewGroup) return null
        return (0 until view.childCount).firstNotNullOfOrNull { search(view.getChildAt(it), key) }
    }

    private fun dump(store: Store): String {
        val state = GuardService.live?.inspect()
        val today = store.stats.days[LocalDate.now().toEpochDay()]
        val blocked = JSONObject()
        today?.blocked?.forEach { (pkg, count) -> blocked.put(pkg, count) }
        val json = JSONObject()
            .put("bound", state != null)
            .put("blocked", blocked)
            .put("resisted", today?.resisted ?: 0)
            .put("alerts", today?.scrollAlerts ?: 0)
            .put("paused", store.pauses.isActive(System.currentTimeMillis()))
        if (state == null) return json.toString()
        val overlay = state.overlay
        json.put("current", state.current ?: "")
            .put("scope", state.packages?.let { JSONArray(it.sorted()) } ?: "all")
            .put("overlay", kind(overlay))
            .put("looks", state.looks)
            .put("adds", overlay.adds)
            .put("removes", overlay.removes)
        overlay.view?.let { view ->
            json.put("box", box(view))
            json.put("buttons", JSONArray(buttons(view).map { box(it).put("enabled", it.isEnabled) }))
        }
        return json.toString()
    }

    private fun kind(o: OverlayHost) = when {
        o.isCover -> "cover"
        o.isPanel -> "panel"
        o.isPage -> "page"
        else -> "none"
    }

    private fun box(view: View): JSONObject {
        val at = IntArray(2).also(view::getLocationOnScreen)
        return JSONObject().put("l", at[0]).put("t", at[1]).put("r", at[0] + view.width).put("b", at[1] + view.height)
    }

    // Leave is added before the delayed button, so it comes first.
    private fun buttons(view: View): List<Button> = when (view) {
        is Button -> listOf(view)
        is ViewGroup -> (0 until view.childCount).flatMap { buttons(view.getChildAt(it)) }
        else -> emptyList()
    }
}
