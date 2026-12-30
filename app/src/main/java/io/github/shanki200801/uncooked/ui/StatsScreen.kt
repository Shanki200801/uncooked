package io.github.shanki200801.uncooked.ui

import android.content.Intent
import android.provider.Settings
import android.widget.LinearLayout
import io.github.shanki200801.uncooked.R
import io.github.shanki200801.uncooked.core.bestStreak
import io.github.shanki200801.uncooked.core.streak
import io.github.shanki200801.uncooked.core.summary
import io.github.shanki200801.uncooked.data.InstalledApps
import io.github.shanki200801.uncooked.data.UsageReader
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.concurrent.thread

internal fun MainActivity.statsPage(column: LinearLayout) {
    val today = LocalDate.now()
    val summary = store.stats.summary(today.toEpochDay(), statsDays)
    column.title(getString(R.string.tab_stats))
    column.card {
        choice("period", listOf(1 to getString(R.string.today), 7 to getString(R.string.week)), statsDays) {
            statsDays = it
            usage = null
            render()
        }
    }
    column.card(getString(R.string.blocked_total)) {
        add(context.text(summary.blocked.toString(), 40f))
        val bars = if (statsDays == 1) {
            summary.perApp.entries.sortedByDescending { it.value }
                .map { InstalledApps.get(context, it.key).label to it.value }
        } else {
            summary.perDay.mapIndexed { i, count ->
                val date = today.minusDays((statsDays - 1 - i).toLong())
                date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) to count
            }
        }
        if (summary.blocked == 0) body(getString(R.string.nothing_blocked)) else barChart(bars)
    }
    column.card {
        fact(getString(R.string.resisted), summary.resisted.toString())
        fact(getString(R.string.scroll_alerts), summary.scrollAlerts.toString())
    }
    column.card(getString(R.string.streak_title)) {
        val streak = store.stats.streak(today.toEpochDay())
        add(context.text(resources.getQuantityString(R.plurals.days, streak, streak), 28f), 4)
        val best = store.stats.bestStreak(today.toEpochDay())
        body(getString(R.string.best_streak, resources.getQuantityString(R.plurals.days, best, best)))
    }
    screenTimeCard(column)
}

private fun LinearLayout.fact(label: String, value: String) {
    val line = context.column().apply { isFocusable = true }
    line.add(context.text(value, 28f))
    line.add(context.text(label, 14f, SECONDARY))
    add(line, 4)
}

private fun MainActivity.screenTimeCard(column: LinearLayout) {
    column.card(getString(R.string.screen_time)) {
        if (!UsageReader.isGranted(context)) {
            body(getString(R.string.screen_time_help))
            primaryButton(getString(R.string.grant_access), "grant") {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
            return@card
        }
        val read = usage
        if (read == null || usageDays != statsDays) {
            body(getString(R.string.loading))
            readUsage()
            return@card
        }
        val apps = guardedApps()
        if (apps.isEmpty()) body(getString(R.string.no_supported_apps))
        for (app in apps) fact(app.label, duration(read[app.pkg] ?: 0))
        if (statsDays > 1) body(getString(R.string.screen_time_limit), 10)
    }
}

private fun MainActivity.readUsage() {
    val days = statsDays
    val context = applicationContext
    // Off the main thread, which the accessibility service shares.
    thread {
        val read = UsageReader.read(context, days)
        runOnUiThread {
            if (page != MainActivity.Page.STATS || days != statsDays || isDestroyed) return@runOnUiThread
            usage = read
            usageDays = days
            render()
        }
    }
}

private fun MainActivity.duration(ms: Long): String {
    val minutes = (ms / 60_000).toInt()
    return if (minutes < 60) getString(R.string.minutes, minutes)
    else getString(R.string.hours_minutes, minutes / 60, minutes % 60)
}
