package io.github.shanki200801.uncooked.fixture

import android.app.Activity
import android.app.Notification
import android.app.PendingIntent
import android.provider.Settings
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets

const val TAG = "Fixture"

/**
 * One screen of the app this flavor stands for, named by the `screen` extra. Every screen change and the
 * place of each view with an id is logged, which is how the tests see the app.
 */
class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var screens: Screens

    var screen = ""
        private set

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        screens = Screens(this)
        show(intent)
    }

    // Coming back from another screen of the app, the log says again which screen this is.
    override fun onRestart() {
        super.onRestart()
        Log.i(TAG, "$packageName screen=$screen")
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        show(intent)
    }

    private fun show(intent: Intent) {
        handler.removeCallbacksAndMessages(null)
        go(intent.getStringExtra("screen") ?: "home")
    }

    /** Shows [name]; the extras of the last intent still apply. */
    fun go(name: String) {
        screen = name
        val root = screens.build(name, intent)
        val log = Runnable { logBounds(root) }
        root.setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            // After layout, so the places are the final ones. Insets also change when the screen turns over
            // from one landscape to the other, which is no configuration change.
            view.removeCallbacks(log)
            view.postDelayed(log, 300)
            WindowInsets.CONSUMED
        }
        setContentView(root)
        Log.i(TAG, "$packageName screen=$name")
        schedule(root, intent)
    }

    private fun schedule(root: View, intent: Intent) {
        // Content changes without end, as a video's counter or a loading feed makes them.
        if (intent.getBooleanExtra("tick", false)) {
            var n = 0
            val tick = object : Runnable {
                override fun run() {
                    screens.ticker?.text = "tick ${n++}"
                    handler.postDelayed(this, 80)
                }
            }
            handler.post(tick)
        }
        // The ids that mark a DM Reel vanish for 200 ms, as when the keyboard moves.
        if (intent.getBooleanExtra("blink", false)) {
            val blink = object : Runnable {
                override fun run() {
                    val reply = root.findViewById<View>(R.id.reply_bar_edittext) ?: return
                    reply.visibility = View.INVISIBLE
                    Log.i(TAG, "blink")
                    handler.postDelayed({ reply.visibility = View.VISIBLE }, 200)
                    handler.postDelayed(this, 2_000)
                }
            }
            handler.postDelayed(blink, 1_500)
        }
        if (intent.getBooleanExtra("notify", false)) postNotification()
    }

    private fun logBounds(view: View) {
        if (view.id != View.NO_ID && view.id ushr 24 == 0x7f && view.isShown) {
            val rect = Rect()
            val at = IntArray(2).also(view::getLocationOnScreen)
            rect.set(at[0], at[1], at[0] + view.width, at[1] + view.height)
            val name = resources.getResourceEntryName(view.id)
            Log.i(TAG, "$packageName bounds $name=${rect.left},${rect.top},${rect.right},${rect.bottom}")
        }
        if (view is ViewGroup) (0 until view.childCount).forEach { logBounds(view.getChildAt(it)) }
    }

    private fun postNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        // Default importance, so that it waits in the shade and does not pop up over the screen.
        manager.createNotificationChannel(NotificationChannel("fixture", "Fixture", NotificationManager.IMPORTANCE_DEFAULT))
        val settings = Intent(Settings.ACTION_SETTINGS)
        val open = PendingIntent.getActivity(this, 0, settings, PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this, "fixture")
            .setSmallIcon(android.R.drawable.star_on)
            .setContentTitle("Fixture jump")
            .setContentText("Opens Settings")
            .setContentIntent(open)
            .build()
        manager.notify(1, notification)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        Log.i(TAG, "$packageName back screen=$screen")
        if (intent.getBooleanExtra("ignoreBack", false)) return
        val previous = screens.backFrom(screen, intent)
        if (previous == null) finish() else go(previous)
    }
}
