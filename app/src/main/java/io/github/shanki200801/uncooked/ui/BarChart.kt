package io.github.shanki200801.uncooked.ui

import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.LinearLayout
import io.github.shanki200801.uncooked.R

/** Horizontal bars, so that the labels have the whole width and grow with the text size. */
internal fun LinearLayout.barChart(bars: List<Pair<String, Int>>) {
    val max = bars.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: return
    for ((label, value) in bars) {
        val item = context.column()
        item.isFocusable = true
        item.contentDescription = context.getString(R.string.bar_description, label, value)
        item.add(context.text(context.getString(R.string.bar_label, label, value), 14f))
        val track = LinearLayout(context).apply { weightSum = max.toFloat() }
        val bar = View(context).apply {
            background = GradientDrawable().apply {
                setColor(TEXT)
                cornerRadius = context.dp(4).toFloat()
            }
        }
        track.addView(bar, LinearLayout.LayoutParams(0, context.dp(8), value.toFloat()))
        item.add(track, 4)
        add(item, 10)
    }
}
