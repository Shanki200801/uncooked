package io.github.shanki200801.uncooked.fixture

import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast

/**
 * The screens of all flavors, built from the ids the rules look for, with the neighbours those screens have
 * in the real apps.
 */
class Screens(private val activity: MainActivity) {
    /** A view whose text the `tick` extra keeps changing. */
    var ticker: TextView? = null
        private set

    fun build(screen: String, intent: Intent): View = with(activity) {
        ticker = null
        when (packageName) {
            "com.instagram.android" -> instagram(screen)
            "com.google.android.youtube" -> youtube(screen)
            "com.zhiliaoapp.musically" -> tiktok(screen)
            "com.facebook.katana" -> facebook(screen)
            "com.snapchat.android" -> snapchat(screen)
            "com.reddit.frontpage" -> reddit(screen)
            "com.android.chrome" -> chrome(screen, intent)
            else -> label("Fixture: unknown package")
        }
    }

    /** The screen Back goes to, or null to leave the app. */
    fun backFrom(screen: String, intent: Intent): String? = when (screen) {
        "home" -> null
        // restores: opened on the Reels tab as the app last was, where Back leaves the app.
        "reels" -> if (intent.getBooleanExtra("restores", false)) null else "home"
        "comments" -> "home"
        "dm_thread" -> "dm_inbox"
        "dm_reel" -> "dm_thread"
        "focused_search", "submitted_search" -> "explore"
        "page" -> if (intent.getStringExtra("history") != null) "history" else null
        "history" -> null
        "tabs" -> "page"
        else -> "home"
    }

    private fun tickerView(): View = activity.label("Fixture").also { ticker = it }

    // Instagram

    private fun instagram(screen: String): View = when (screen) {
        "home" -> igHome()
        "profile" -> igPage("feed_tab", activity.column().apply {
            add(activity.button("Back", R.id.action_bar_button_back) { activity.go("home") })
            add(activity.label("Fixture profile"), 0, 1f)
        })
        "reels" -> igPage("clips_tab", activity.frame(R.id.clips_viewer_view_pager, Color.DKGRAY).apply {
            addView(activity.label("Fixture reel", Color.GRAY, R.id.clips_media_component))
        })
        "explore" -> igSearch(focused = false, submitted = false)
        "focused_search" -> igSearch(focused = true, submitted = false)
        "submitted_search" -> igSearch(focused = false, submitted = true)
        "dm_inbox" -> igPage("direct_tab", activity.column().apply {
            add(activity.label("Fixture messages"), activity.dp(56))
            repeat(5) { n -> add(activity.button("Fixture chat $n") { activity.go("dm_thread") }) }
        })
        "dm_thread" -> activity.column().apply {
            add(activity.button("Back", R.id.action_bar_button_back) { activity.go("dm_inbox") })
            add(activity.label("Fixture message"), 0, 1f)
            add(activity.button("Fixture sent reel") { activity.go("dm_reel") })
            add(activity.field("Message", R.id.row_thread_composer_edittext))
        }
        "dm_reel" -> activity.column().apply {
            // Shown above a Reel that was swiped to and not sent.
            if (activity.intent.getBooleanExtra("suggested", false)) {
                add(activity.label("Fixture suggested for you", id = R.id.suggested_title), activity.dp(48))
            }
            add(activity.frame(R.id.clips_viewer_view_pager, Color.DKGRAY).apply {
                addView(activity.label("Fixture reel from a chat", Color.GRAY, R.id.clips_media_component))
            }, 0, 1f)
            add(activity.field("Reply", R.id.reply_bar_edittext))
        }
        "comments" -> activity.column().apply {
            add(activity.label("Fixture post"), 0, 1f)
            add(activity.column(R.id.comment_thread).apply {
                add(activity.label("Fixture comment"), activity.dp(300))
                add(activity.field("Comment", R.id.layout_comment_thread_edittext_multiline))
            })
        }
        "story" -> activity.frame(R.id.reel_viewer_root, Color.DKGRAY).apply {
            addView(activity.label("Fixture story", Color.GRAY))
        }
        else -> activity.label("Fixture: unknown screen")
    }

    private fun igHome(): View {
        val tray = {
            HorizontalScrollView(activity).node(R.id.reels_tray_container).apply {
                contentDescription = "reels tray container"
                addView(activity.row().apply {
                    repeat(8) { addView(activity.label("story $it"), LinearLayout.LayoutParams(activity.dp(72), MATCH)) }
                })
            }
        }
        val items = mutableListOf<() -> View>(
            tray,
            { activity.label("Fixture post", Color.rgb(220, 240, 220)) },
            // The row of suggested Reels, shaped as recorded on a phone: one list item, itself marked.
            {
                activity.column(R.id.clips_container, Color.LTGRAY).apply {
                    add(activity.label("Fixture suggested reels", Color.LTGRAY, R.id.clips_header_title), activity.dp(48))
                    add(HorizontalScrollView(activity).node(R.id.clips_items_view).apply {
                        addView(activity.row().apply {
                            repeat(4) { addView(activity.label("reel $it"), LinearLayout.LayoutParams(activity.dp(160), MATCH)) }
                        })
                    }, 0, 1f)
                }
            },
        )
        val heights = mutableListOf(96, 220, 240)
        // noReel: the feed of someone who is shown no suggested Reels.
        if (activity.intent.getBooleanExtra("noReel", false)) {
            items.removeAt(2)
            heights.removeAt(2)
        }
        repeat(30) { n ->
            items += { activity.label("Fixture post $n", Color.rgb(220, 240 - n % 3 * 15, 220)) }
            heights += 220
        }
        return igPage("feed_tab", activity.column().apply {
            add(activity.row(R.id.main_feed_action_bar).apply { across(tickerView()) }, activity.dp(56))
            add(activity.list(R.id.feed_list, items, heights), 0, 1f)
        })
    }

    private fun igSearch(focused: Boolean, submitted: Boolean): View = igPage("search_tab", activity.column().apply {
        // Takes the first focus, so that the field has it only when asked to.
        isFocusableInTouchMode = true
        val search = activity.field("Search", R.id.action_bar_search_edit_text)
        add(search, activity.dp(56))
        if (submitted) add(activity.row(R.id.search_tab_bar_layout).apply { across(activity.label("Accounts")) }, activity.dp(48))
        add(activity.column(R.id.grid_card_layout_container).apply {
            repeat(4) {
                add(activity.row().apply {
                    repeat(3) { across(activity.label("tile", Color.rgb(240, 220, 200), R.id.image_preview)) }
                }, 0, 1f)
            }
        }, 0, 1f)
        // The keyboard is only given to a window that has the focus.
        if (focused) search.postDelayed(object : Runnable {
            var tries = 0

            override fun run() {
                if (!search.hasWindowFocus() && tries++ < 30) {
                    search.postDelayed(this, 100)
                    return
                }
                search.requestFocus()
                // Refused while the keyboard is not ready for this window yet.
                val keyboard = activity.getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                if (!keyboard.showSoftInput(search, 0) && tries++ < 30) search.postDelayed(this, 100)
            }
        }, 100) else requestFocus()
    })

    /** [content] over the bottom bar, with the pagers of the other tabs kept off screen beside it. */
    private fun igPage(selected: String, content: View): View {
        val width = activity.resources.displayMetrics.widthPixels
        val body = activity.frame().apply {
            addView(content, FrameLayout.LayoutParams(MATCH, MATCH))
            val hidden = listOfNotNull(
                R.id.clips_viewer_view_pager.takeIf { selected != "clips_tab" },
                R.id.swipeable_tab_view_pager,
            )
            for (id in hidden) {
                val pager = activity.frame(id).apply { addView(activity.label("Fixture hidden tab")) }
                addView(pager, FrameLayout.LayoutParams(MATCH, MATCH))
                pager.translationX = width * 2f
            }
        }
        fun tab(id: Int, name: String, to: String) = activity.frame(id, Color.TRANSPARENT).apply {
            val icon = activity.label(name, Color.TRANSPARENT, R.id.tab_icon)
            icon.isSelected = selected == resources.getResourceEntryName(id)
            isSelected = icon.isSelected
            addView(icon)
            // deadTabs: a tab that no longer answers to a tap.
            setOnClickListener {
                Log.i(TAG, "com.instagram.android tap ${resources.getResourceEntryName(id)}")
                if (!activity.intent.getBooleanExtra("deadTabs", false)) activity.go(to)
            }
        }
        return activity.column().apply {
            add(body, 0, 1f)
            add(activity.row(R.id.bottom_bar).apply {
                across(tab(R.id.feed_tab, "Home", "home"))
                across(tab(R.id.search_tab, "Search", "explore"))
                across(tab(R.id.clips_tab, "Reels", "reels"))
                across(tab(R.id.direct_tab, "Chats", "dm_inbox"))
                across(tab(R.id.profile_tab, "Me", "profile"))
            }, activity.dp(56))
        }
    }

    // Others

    private fun feed(): View = activity.list(
        R.id.feed_list,
        List(30) { n -> { activity.label("Fixture video $n", Color.rgb(230, 230 - n % 3 * 20, 240)) } },
        List(30) { 220 },
    )

    private fun video(id: Int, text: String): View = activity.frame(id, Color.DKGRAY).apply {
        addView(tickerView().also { (it as TextView).text = text }, FrameLayout.LayoutParams(MATCH, activity.dp(48)))
    }

    private fun youtube(screen: String): View = when (screen) {
        "home" -> activity.column().apply { add(tickerView(), activity.dp(56)); add(feed(), 0, 1f) }
        "watch" -> activity.column().apply {
            add(video(R.id.player_view, "Fixture video"), activity.dp(220))
            add(feed(), 0, 1f)
        }
        // Full height, as the Shorts player is.
        "shorts" -> video(R.id.reel_player_page_container, "Fixture short")
        // A dialog over Home, holding what would be a Short if the dialog were the app's window.
        "dialog" -> youtube("home").also { it.post { playerDialog() } }
        else -> activity.label("Fixture: unknown screen")
    }

    private fun playerDialog() {
        Dialog(activity).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(video(R.id.reel_player_page_container, "Fixture dialog"))
            setOnCancelListener { Log.i(TAG, "com.google.android.youtube dialog closed") }
            // Without a background there is no padding, so the player fills the dialog's window.
            window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            show()
            // `big`: most of the app's window, rather than a box in the middle of it.
            val app = activity.window.decorView
            if (activity.intent.getBooleanExtra("big", false)) {
                window?.setLayout(app.width * 95 / 100, app.height * 90 / 100)
            } else {
                window?.setLayout(activity.dp(280), activity.dp(200))
            }
        }
    }

    private fun tiktok(screen: String): View = when (screen) {
        "home" -> activity.column().apply {
            add(tickerView(), activity.dp(48))
            add(video(R.id.player_view, "Fixture short"), 0, 1f)
            add(activity.button("Inbox") { activity.go("chat") })
        }
        else -> activity.label("Fixture inbox")
    }

    private fun facebook(screen: String): View = when (screen) {
        "viewer" -> activity.videoPager(button = true)
        else -> activity.column().apply { add(tickerView(), activity.dp(56)); add(feed(), 0, 1f) }
    }

    private fun reddit(screen: String): View = when (screen) {
        "viewer" -> activity.videoPager(button = false)
        "square" -> activity.videoPager(button = false, square = R.id.player_view)
        else -> activity.column().apply { add(tickerView(), activity.dp(56)); add(feed(), 0, 1f) }
    }

    private fun snapchat(screen: String): View = when (screen) {
        "spotlight" -> video(R.id.spotlight_container, "Fixture spotlight")
        "chat" -> activity.column().apply {
            add(tickerView(), 0, 1f)
            add(activity.field("Chat", R.id.row_thread_composer_edittext))
        }
        else -> activity.label("Fixture camera")
    }

    // Chrome

    /** A page under or over an address bar. No WebView: the rules only read the bar. */
    private fun chrome(screen: String, intent: Intent): View {
        if (screen == "tabs") return activity.column().apply {
            add(activity.label("Fixture tab switcher"), 0, 1f)
            add(activity.button("Fixture tab") { activity.go("page") })
        }
        val url = intent.getStringExtra(if (screen == "history") "history" else "url") ?: "example.org"
        val bar = activity.row().apply {
            val field = activity.field("Address", R.id.url_bar).apply { setText(url) }
            addView(field, LinearLayout.LayoutParams(0, MATCH, 1f))
            addView(activity.button("Tabs", R.id.tab_switcher) { activity.go("tabs") },
                LinearLayout.LayoutParams(activity.dp(80), MATCH))
            addView(activity.button("Menu", R.id.menu_button) {}.also { button ->
                button.setOnClickListener { menu(button, focusable = true) }
            }, LinearLayout.LayoutParams(activity.dp(80), MATCH))
            if (intent.getBooleanExtra("typing", false)) field.postDelayed({ field.requestFocus() }, 100)
        }
        val page = activity.column().apply {
            isFocusableInTouchMode = true
            add(tickerView(), activity.dp(200))
            add(activity.label("Fixture page"), 0, 1f)
            requestFocus()
            // Shown by themselves, since a panel over the page takes the taps.
            if (intent.getBooleanExtra("toast", false)) postDelayed({
                Toast.makeText(activity, "Fixture toast", Toast.LENGTH_SHORT).show()
                Log.i(TAG, "com.android.chrome toast")
            }, 2_000)
            if (intent.getBooleanExtra("popup", false)) postDelayed({
                menu(this, focusable = false)
                Log.i(TAG, "com.android.chrome popup")
            }, 2_000)
        }
        return activity.column().apply {
            if (intent.getStringExtra("bar") == "bottom") {
                add(page, 0, 1f)
                add(bar, activity.dp(56))
            } else {
                add(bar, activity.dp(56))
                add(page, 0, 1f)
            }
        }
    }

    /** A focusable one is as Chrome's three-dot menu; the other as a small popup of the page. */
    private fun menu(anchor: View, focusable: Boolean) {
        val content = activity.column(color = Color.rgb(250, 250, 210)).apply {
            add(activity.label("Fixture menu"), activity.dp(120))
        }
        val popup = PopupWindow(content, activity.dp(180), ViewGroup.LayoutParams.WRAP_CONTENT, focusable)
        popup.showAtLocation(anchor, Gravity.CENTER, 0, 0)
        content.postDelayed({ popup.dismiss() }, 3_000)
    }
}
