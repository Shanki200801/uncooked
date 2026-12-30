package io.github.shanki200801.uncooked.fixture

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

/** Every fixture view is in the accessibility tree, as the ones the rules look for are in the real apps. */
fun <V : View> V.node(id: Int = View.NO_ID): V {
    if (id != View.NO_ID) this.id = id
    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
    return this
}

fun Context.label(text: String, color: Int = Color.rgb(230, 230, 230), id: Int = View.NO_ID) =
    TextView(this).node(id).also {
        it.text = text
        it.gravity = Gravity.CENTER
        it.setTextColor(Color.BLACK)
        it.setBackgroundColor(color)
    }

fun Context.column(id: Int = View.NO_ID, color: Int = Color.WHITE) = LinearLayout(this).node(id).also {
    it.orientation = LinearLayout.VERTICAL
    it.setBackgroundColor(color)
}

fun Context.row(id: Int = View.NO_ID, color: Int = Color.rgb(200, 210, 230)) = LinearLayout(this).node(id).also {
    it.orientation = LinearLayout.HORIZONTAL
    it.setBackgroundColor(color)
}

fun Context.frame(id: Int = View.NO_ID, color: Int = Color.WHITE) = FrameLayout(this).node(id).also {
    it.setBackgroundColor(color)
}

fun Context.button(text: String, id: Int = View.NO_ID, onClick: () -> Unit) = Button(this).node(id).also {
    it.text = text
    it.isAllCaps = false
    it.setOnClickListener { onClick() }
}

fun Context.field(hint: String, id: Int) = EditText(this).node(id).also {
    it.hint = hint
    it.isSingleLine = true
}

fun ViewGroup.add(view: View, height: Int = WRAP, weight: Float = 0f): View {
    addView(view, LinearLayout.LayoutParams(MATCH, height, weight))
    return view
}

fun LinearLayout.across(view: View) = addView(view, LinearLayout.LayoutParams(0, MATCH, 1f))

/** A scrolling list whose children are the given items, as a feed is. */
fun Context.list(id: Int, items: List<() -> View>, heights: List<Int>) = ListView(this).node(id).also { list ->
    list.adapter = object : BaseAdapter() {
        override fun getCount() = items.size
        override fun getItem(position: Int) = position
        override fun getItemId(position: Int) = position.toLong()
        override fun getViewTypeCount() = items.size
        override fun getItemViewType(position: Int) = position
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
            convertView ?: FrameLayout(this@list).node().also {
                it.addView(items[position](), FrameLayout.LayoutParams(MATCH, dp(heights[position])))
            }
    }
}

/** Reports itself as a scrolling RecyclerView, which is what the video-pager rules look for. */
class FakeRecycler(context: Context) : FrameLayout(context) {
    override fun getAccessibilityClassName(): CharSequence = "androidx.recyclerview.widget.RecyclerView"

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.isScrollable = true
    }
}

/**
 * A full-height list of one video page. [button] makes the page a long-clickable button, as Facebook's is. With
 * [square] the video is only as high as it is wide, as a feed's is, and has that id.
 */
fun Context.videoPager(button: Boolean, square: Int = View.NO_ID): View {
    val page: ViewGroup = if (button) object : FrameLayout(this) {
        override fun getAccessibilityClassName(): CharSequence = "android.widget.Button"
    }.also { it.setOnLongClickListener { true } } else FrameLayout(this)
    page.node()
    val video = if (square == View.NO_ID) SurfaceView(this).node() else object : SurfaceView(this) {
        override fun onMeasure(widthSpec: Int, heightSpec: Int) = super.onMeasure(widthSpec, widthSpec)
    }.node(square)
    page.addView(video, FrameLayout.LayoutParams(MATCH, MATCH))
    return FakeRecycler(this).node().also { it.addView(page, FrameLayout.LayoutParams(MATCH, MATCH)) }
}
