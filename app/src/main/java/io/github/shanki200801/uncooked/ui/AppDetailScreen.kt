package io.github.shanki200801.uncooked.ui

import android.app.TimePickerDialog
import android.text.format.DateFormat
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.CheckBox
import android.widget.LinearLayout
import io.github.shanki200801.uncooked.R
import io.github.shanki200801.uncooked.core.AppConfig
import io.github.shanki200801.uncooked.core.BreakRange
import io.github.shanki200801.uncooked.core.FeedMode
import io.github.shanki200801.uncooked.core.Guarded
import io.github.shanki200801.uncooked.core.ScrollMode
import io.github.shanki200801.uncooked.core.SiteMode
import io.github.shanki200801.uncooked.data.InstalledApps
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Calendar
import java.util.Locale

internal fun MainActivity.detailPage(column: LinearLayout) {
    val pkg = detail
    val app = appConfig(pkg)
    val site = Guarded.entries.firstOrNull { it.pkg == pkg }
    column.addView(textButton(getString(R.string.back), "back") { open(MainActivity.Page.APPS) }, WRAP_CONTENT, WRAP_CONTENT)
    column.title(InstalledApps.get(this, pkg).label)

    if (site != null) shortsCard(column, app, site)
    column.card(getString(R.string.mindful_card)) {
        body(getString(R.string.mindful_help, store.config.mindfulSeconds))
        toggle(getString(R.string.mindful_toggle), "mindful", app.mindfulOpen) { on ->
            changeApp(pkg) { it.copy(mindfulOpen = on) }
        }
    }
    scrollCard(column, app)
    if (site != null) websiteCard(column, app, site)
    breaksCard(column, app)
    column.card(getString(R.string.full_block_card)) {
        body(getString(R.string.full_block_help))
        toggle(getString(R.string.full_block_toggle), "fullBlock", app.fullBlock) { on ->
            changeApp(pkg) { it.copy(fullBlock = on) }
        }
    }
    // Supported apps can only be switched off.
    if (site == null) {
        column.add(column.context.textButton(getString(R.string.remove_app), "removeApp") {
            change({ open(MainActivity.Page.APPS) }) { it.copy(apps = it.apps - pkg) }
        }, 12)
    }
}

private fun MainActivity.shortsCard(column: LinearLayout, app: AppConfig, site: Guarded) {
    val pkg = app.pkg
    column.card(getString(R.string.shorts_card)) {
        if (site == Guarded.REDDIT) body(getString(R.string.experimental))
        toggle(getString(R.string.shorts_toggle), "shorts", app.shorts) { on -> changeApp(pkg) { it.copy(shorts = on) } }
        // The rest are things only Instagram has.
        if (site != Guarded.INSTAGRAM) return@card
        if (app.shorts) {
            toggle(getString(R.string.dm_reels_toggle), "dmReels", app.allowDmReels) { on ->
                changeApp(pkg) { it.copy(allowDmReels = on) }
            }
        }
        toggle(getString(R.string.home_reels_toggle), "homeReels", app.hideHomeReels) { on ->
            changeApp(pkg) { it.copy(hideHomeReels = on) }
        }
        toggle(getString(R.string.stories_toggle), "stories", app.stories) { on ->
            changeApp(pkg) { it.copy(stories = on) }
        }
        toggle(getString(R.string.comments_toggle), "comments", app.comments) { on ->
            changeApp(pkg) { it.copy(comments = on) }
        }
        toggle(getString(R.string.explore_toggle), "explore", app.explore) { on ->
            changeApp(pkg) { it.copy(explore = on) }
        }
        body(getString(R.string.feed_title), 12)
        choice(
            "feed",
            listOf(
                FeedMode.OFF to getString(R.string.feed_off),
                FeedMode.COVER to getString(R.string.feed_cover),
                FeedMode.OPEN_DMS to getString(R.string.feed_dms),
            ),
            app.feed,
        ) { mode -> changeApp(pkg) { it.copy(feed = mode) } }
    }
}

private fun MainActivity.scrollCard(column: LinearLayout, app: AppConfig) {
    val pkg = app.pkg
    column.card(getString(R.string.scroll_card)) {
        body(getString(R.string.scroll_help))
        val options = ScrollMode.entries.map { mode ->
            mode to when (mode) {
                ScrollMode.OFF -> getString(R.string.off)
                ScrollMode.GENTLE -> getString(R.string.scroll_gentle, mode.minutes)
                ScrollMode.BALANCED -> getString(R.string.scroll_balanced, mode.minutes)
                ScrollMode.STRICT -> getString(R.string.scroll_strict, mode.minutes)
                ScrollMode.CUSTOM -> getString(R.string.scroll_custom, app.customScrollMin)
            }
        }
        choice("scroll", options, app.scroll) { mode -> changeApp(pkg) { it.copy(scroll = mode) } }
        if (app.scroll == ScrollMode.CUSTOM) {
            row(getString(R.string.scroll_custom_title), getString(R.string.minutes, app.customScrollMin), "custom") {
                pickNumber(getString(R.string.scroll_custom_title), app.customScrollMin, 1..60) { value ->
                    changeApp(pkg) { it.copy(customScrollMin = value) }
                }
            }
        }
    }
}

private fun MainActivity.websiteCard(column: LinearLayout, app: AppConfig, site: Guarded) {
    column.card(getString(R.string.website_card)) {
        body(getString(R.string.website_help, site.hosts.first()))
        // Reddit has no address that means a short video.
        val modes = SiteMode.entries.filter { it != SiteMode.SHORTS || site != Guarded.REDDIT }
        val options = modes.map {
            it to getString(
                when (it) {
                    SiteMode.OFF -> R.string.off
                    SiteMode.SHORTS -> R.string.site_shorts
                    SiteMode.ALL -> R.string.site_all
                },
            )
        }
        choice("site", options, app.site) { mode -> changeApp(app.pkg) { it.copy(site = mode) } }
    }
}

private fun MainActivity.breaksCard(column: LinearLayout, app: AppConfig) {
    column.card(getString(R.string.breaks_card)) {
        body(getString(R.string.breaks_help))
        app.breaks.forEachIndexed { index, range ->
            val label = describe(range)
            add(context.text(label), 12)
            val remove = context.textButton(getString(R.string.remove), "removeBreak:$index") {
                changeApp(app.pkg) { it.copy(breaks = it.breaks - range) }
            }
            remove.contentDescription = getString(R.string.remove_break, label)
            add(remove)
        }
        primaryButton(getString(R.string.add_break), "addBreak") { editBreak(app.pkg) }
    }
}

private fun dayName(day: Int): String = DayOfWeek.of(day).getDisplayName(TextStyle.SHORT, Locale.getDefault())

private fun MainActivity.timeText(minute: Int): String {
    val time = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, minute / 60)
        set(Calendar.MINUTE, minute % 60)
    }
    return DateFormat.getTimeFormat(this).format(time.time)
}

private fun MainActivity.describe(range: BreakRange): String {
    val days = if (range.days.size == 7) getString(R.string.every_day)
    else range.days.sorted().joinToString(", ", transform = ::dayName)
    val times = if (range.startMin == range.endMin) getString(R.string.all_day)
    else getString(R.string.time_range, timeText(range.startMin), timeText(range.endMin))
    return "$days · $times"
}

private fun MainActivity.editBreak(pkg: String) {
    var start = 18 * 60
    var end = 19 * 60
    val content = column()
    content.body(getString(R.string.break_times_help), 0)
    val boxes = (1..7).map { day ->
        CheckBox(this).apply {
            text = dayName(day)
            tag = "day:$day"
            minHeight = dp(48)
        }.also { content.add(it) }
    }
    val times = column()
    content.add(times)
    fun showTimes() {
        times.removeAllViews()
        times.row(getString(R.string.from), timeText(start), "from") {
            pickTime(start) { start = it; showTimes() }
        }
        times.row(getString(R.string.until), timeText(end), "until") {
            pickTime(end) { end = it; showTimes() }
        }
    }
    showTimes()
    val error = content.errorLine()
    dialog(getString(R.string.add_break), content, getString(R.string.save)) {
        val days = (1..7).filter { boxes[it - 1].isChecked }.toSet()
        if (days.isEmpty()) {
            error.setText(R.string.pick_day)
            return@dialog false
        }
        changeApp(pkg) { it.copy(breaks = it.breaks + BreakRange(days, start, end)) }
        true
    }
}

private fun MainActivity.pickTime(minute: Int, onPick: (Int) -> Unit) {
    val dialog = TimePickerDialog(
        this,
        { _, hour, min -> onPick(hour * 60 + min) },
        minute / 60,
        minute % 60,
        DateFormat.is24HourFormat(this),
    )
    show(dialog)
}
