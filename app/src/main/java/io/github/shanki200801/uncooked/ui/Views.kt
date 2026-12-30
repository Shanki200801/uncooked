package io.github.shanki200801.uncooked.ui

import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.CompoundButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import io.github.shanki200801.uncooked.R

internal val BACKGROUND = Color.parseColor("#0E0E0E")
internal val CARD = Color.parseColor("#1B1B1B")
internal val TEXT = Color.parseColor("#F2F2F2")
internal val SECONDARY = Color.parseColor("#A6A6A6")
private val ERROR = Color.parseColor("#FF8A80")
private val RIPPLE = ColorStateList.valueOf(Color.parseColor("#33FFFFFF"))

internal fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

internal fun Context.column(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

private fun rounded(context: Context, color: Int, radius: Int) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = context.dp(radius).toFloat()
}

internal fun LinearLayout.add(view: View, top: Int = 0): View {
    addView(view, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = context.dp(top) })
    return view
}

internal fun Context.text(value: CharSequence, sp: Float = 16f, color: Int = TEXT): TextView = TextView(this).apply {
    text = value
    setTextColor(color)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
}

private fun TextView.asHeading(): TextView = apply {
    isAccessibilityHeading = true
}

/** The title of a page. */
internal fun LinearLayout.title(value: String) {
    add(context.text(value, 28f).asHeading().apply { setPadding(context.dp(4), context.dp(12), 0, context.dp(4)) })
}

/** A rounded card, filled by [build]. */
internal fun LinearLayout.card(heading: String? = null, build: LinearLayout.() -> Unit): LinearLayout {
    val card = context.column().apply {
        background = rounded(context, CARD, 20)
        setPadding(context.dp(16), context.dp(14), context.dp(16), context.dp(14))
    }
    if (heading != null) card.add(context.text(heading, 18f).asHeading())
    card.build()
    add(card, 12)
    return card
}

internal fun LinearLayout.body(value: CharSequence, top: Int = 6): TextView =
    context.text(value, 14f, SECONDARY).also { add(it, top) }

/** The white button for the main action of a card. */
internal fun LinearLayout.primaryButton(label: String, tag: String, onClick: () -> Unit): Button {
    val button = context.button(label, tag, Color.BLACK, onClick)
    button.background = RippleDrawable(RIPPLE, rounded(context, Color.WHITE, 24), null)
    add(button, 12)
    return button
}

/** A button that is only text. */
internal fun Context.textButton(label: String, tag: String, onClick: () -> Unit): Button {
    val button = button(label, tag, TEXT, onClick)
    button.background = RippleDrawable(RIPPLE, null, rounded(this, Color.WHITE, 24))
    return button
}

private fun Context.button(label: String, tag: String, color: Int, onClick: () -> Unit) = Button(this).apply {
    text = label
    this.tag = tag
    isAllCaps = false
    setTextColor(color)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
    minHeight = dp(48)
    minimumHeight = dp(48)
    minWidth = 0
    minimumWidth = 0
    setPadding(dp(12), dp(8), dp(12), dp(8))
    stateListAnimator = null
    setOnClickListener { onClick() }
}

internal fun LinearLayout.toggle(label: String, tag: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val view = Switch(context).apply {
        text = label
        this.tag = tag
        isChecked = on
        setTextColor(TEXT)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        minHeight = context.dp(48)
        switchPadding = context.dp(12)
        setOnCheckedChangeListener { _: CompoundButton, checked: Boolean -> onChange(checked) }
    }
    add(view, 4)
}

/** One of several. */
internal fun <T : Any> LinearLayout.choice(
    tag: String,
    options: List<Pair<T, String>>,
    selected: T,
    onPick: (T) -> Unit,
) {
    val group = RadioGroup(context)
    for ((value, label) in options) {
        val radio = RadioButton(context).apply {
            id = View.generateViewId()
            text = label
            this.tag = "$tag:$value"
            isChecked = value == selected
            setTextColor(TEXT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            minHeight = context.dp(48)
            setPadding(context.dp(8), context.dp(4), 0, context.dp(4))
            setOnClickListener { if (value != selected) onPick(value) }
        }
        group.addView(radio, MATCH_PARENT, WRAP_CONTENT)
    }
    add(group, 4)
}

/** A line that does something when tapped: a title, what it is set to, and perhaps an icon. */
internal fun LinearLayout.row(
    title: String,
    value: String,
    tag: String,
    icon: ImageView? = null,
    onClick: () -> Unit,
): View {
    val line = object : LinearLayout(context) {
        // Read out as a button.
        override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(info)
            info.className = Button::class.java.name
        }
    }
    line.tag = tag
    line.gravity = Gravity.CENTER_VERTICAL
    line.minimumHeight = context.dp(56)
    line.setPadding(0, context.dp(8), 0, context.dp(8))
    line.background = RippleDrawable(RIPPLE, null, rounded(context, Color.WHITE, 12))
    line.isFocusable = true
    line.setOnClickListener { onClick() }
    if (icon != null) {
        line.addView(icon, LinearLayout.LayoutParams(context.dp(40), context.dp(40)).apply {
            marginEnd = context.dp(12)
        })
    }
    val words = context.column()
    words.add(context.text(title))
    if (value.isNotEmpty()) words.add(context.text(value, 14f, SECONDARY), 2)
    line.addView(words, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
    add(line, 4)
    return line
}

/** A line in a dialog saying what was wrong with the entry, read out when it changes. Empty until then. */
internal fun LinearLayout.errorLine(): TextView = body("", 4).apply {
    setTextColor(ERROR)
    accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
}

/**
 * A dialog with a Cancel button. [onConfirm] returns false to keep it open. Without a [confirm] label the
 * only button closes it.
 */
internal fun MainActivity.dialog(
    title: String,
    content: View?,
    confirm: String?,
    onConfirm: () -> Boolean = { true },
): AlertDialog {
    val builder = AlertDialog.Builder(this).setTitle(title)
    if (content != null) {
        content.setPadding(dp(24), dp(8), dp(24), 0)
        builder.setView(ScrollView(this).apply { addView(content) })
    }
    if (confirm != null) builder.setPositiveButton(confirm, null)
    builder.setNegativeButton(if (confirm != null) R.string.cancel else R.string.close, null)
    val dialog = builder.create()
    show(dialog)
    // Set after showing, so that a wrong entry does not close it.
    dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.let { button ->
        button.tag = "dialog:ok"
        button.setOnClickListener { if (onConfirm()) dialog.dismiss() }
    }
    dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.tag = "dialog:cancel"
    return dialog
}

internal fun MainActivity.show(dialog: AlertDialog) {
    dialogs += dialog
    dialog.setOnDismissListener { dialogs.remove(it) }
    // Or the keyboard lies over the buttons when the text is large.
    dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    dialog.show()
}

/** Asks for a whole number. [step] spaces out the values offered. */
internal fun MainActivity.pickNumber(title: String, value: Int, range: IntRange, step: Int = 1, onPick: (Int) -> Unit) {
    val values = (range.step(step).toList() + value).distinct().sorted()
    val picker = NumberPicker(this).apply {
        tag = "picker"
        minValue = 0
        maxValue = values.size - 1
        displayedValues = values.map(Int::toString).toTypedArray()
        this.value = values.indexOf(value)
        wrapSelectorWheel = false
        contentDescription = title
    }
    val content = column().apply { addView(picker, MATCH_PARENT, WRAP_CONTENT) }
    dialog(title, content, getString(R.string.save)) {
        picker.clearFocus() // takes over a typed number
        onPick(values[picker.value])
        true
    }
}
