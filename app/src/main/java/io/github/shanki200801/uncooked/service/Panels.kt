package io.github.shanki200801.uncooked.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import io.github.shanki200801.uncooked.R

private val BACKGROUND = Color.parseColor("#0E0E0E")
private val TEXT = Color.parseColor("#F2F2F2")
private val SECONDARY = Color.parseColor("#A6A6A6")

/**
 * A message of ours with a Leave button. [SiteBlock] lies over a browser's page only; the others fill the
 * screen down to the navigation bar, and there the Back key does what [onLeave] does.
 */
sealed interface Panel {
    val onLeave: () -> Unit

    data class MindfulOpen(val seconds: Int, override val onLeave: () -> Unit, val onContinue: () -> Unit) : Panel

    /** A blank [message] shows the default one. */
    data class ScrollBreak(
        val message: String,
        val seconds: Int,
        override val onLeave: () -> Unit,
        val onContinue: () -> Unit,
    ) : Panel

    data class FullBlock(val label: String, override val onLeave: () -> Unit) : Panel

    data class SiteBlock(val label: String, override val onLeave: () -> Unit) : Panel
}

internal fun coverView(context: Context): View =
    text(context, context.getString(R.string.cover_text), 16f, SECONDARY).apply { setBackgroundColor(BACKGROUND) }

/** The content of one panel. Its countdown runs only while it is on screen. */
@SuppressLint("ViewConstructor") // built in code only
internal class PanelView(context: Context, private val panel: Panel) : FrameLayout(context) {
    private var countdown: Runnable? = null

    init {
        setBackgroundColor(BACKGROUND)
        isFocusableInTouchMode = true
        // The panel takes the focus only to get the Back key; a highlight over all of it would dim it.
        defaultFocusHighlightEnabled = false
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(32), dp(48), dp(32), dp(48))
        }
        when (panel) {
            is Panel.MindfulOpen -> {
                column.heading(context.getString(R.string.mindful_title), context.getString(R.string.mindful_message))
                column.leaveButton()
                column.delayedButton(R.string.continue_now, R.string.continue_in, panel.seconds, panel.onContinue)
            }
            is Panel.ScrollBreak -> {
                val message = panel.message.ifBlank { context.getString(R.string.break_message) }
                column.heading(context.getString(R.string.break_title), message)
                column.leaveButton()
                column.delayedButton(R.string.keep_going, R.string.keep_going_in, panel.seconds, panel.onContinue)
            }
            is Panel.FullBlock -> {
                val title = context.getString(R.string.blocked_title, panel.label)
                column.heading(title, context.getString(R.string.blocked_app_message))
                column.leaveButton()
            }
            is Panel.SiteBlock -> {
                val title = context.getString(R.string.blocked_title, panel.label)
                column.heading(title, context.getString(R.string.blocked_site_message))
                column.leaveButton()
            }
        }
        // Scrolls when large text does not fit.
        val scroll = ScrollView(context).apply { isFillViewport = true }
        scroll.addView(column, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        addView(scroll, LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requestFocus()
        countdown?.run()
    }

    override fun onDetachedFromWindow() {
        countdown?.let(::removeCallbacks)
        super.onDetachedFromWindow()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) panel.onLeave()
        return true
    }

    private fun LinearLayout.heading(title: String, message: String) {
        val titleView = text(context, title, 24f, TEXT)
        titleView.isAccessibilityHeading = true
        addView(titleView, row(0))
        addView(text(context, message, 16f, SECONDARY), row(12))
    }

    private fun LinearLayout.leaveButton() {
        val button = button(context.getString(R.string.leave), Color.BLACK).apply {
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(24).toFloat()
            }
            setOnClickListener { panel.onLeave() }
        }
        addView(button, row(32))
    }

    /** A plain button that can be pressed once [seconds] have passed. */
    private fun LinearLayout.delayedButton(readyText: Int, waitText: Int, seconds: Int, onClick: () -> Unit) {
        val button = button("", TEXT).apply {
            background = null
            setOnClickListener { onClick() }
        }
        addView(button, row(12))
        var left = seconds
        countdown = object : Runnable {
            override fun run() {
                button.isEnabled = left <= 0
                button.setTextColor(if (left <= 0) TEXT else SECONDARY)
                button.text = if (left <= 0) context.getString(readyText) else context.getString(waitText, left)
                if (left > 0) {
                    left--
                    this@PanelView.postDelayed(this, 1_000)
                }
            }
        }
    }

    private fun button(label: String, color: Int) = Button(context).apply {
        text = label
        isAllCaps = false
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        minHeight = dp(48)
        minimumHeight = dp(48)
        stateListAnimator = null
    }

    private fun row(topDp: Int) = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(topDp) }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

private fun text(context: Context, value: String, sp: Float, color: Int) = TextView(context).apply {
    text = value
    gravity = Gravity.CENTER
    setTextColor(color)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
}
