package io.github.shanki200801.uncooked.ui

import android.content.Intent
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.text.format.DateFormat
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import io.github.shanki200801.uncooked.R
import io.github.shanki200801.uncooked.core.Feature
import io.github.shanki200801.uncooked.core.Guarded
import io.github.shanki200801.uncooked.core.PAUSE_MINUTES
import io.github.shanki200801.uncooked.core.defaultAppConfig
import io.github.shanki200801.uncooked.core.features
import io.github.shanki200801.uncooked.core.isActive
import io.github.shanki200801.uncooked.core.left
import io.github.shanki200801.uncooked.core.markPaused
import io.github.shanki200801.uncooked.core.start
import io.github.shanki200801.uncooked.data.InstalledApp
import io.github.shanki200801.uncooked.data.InstalledApps
import io.github.shanki200801.uncooked.data.addableApps
import io.github.shanki200801.uncooked.service.GuardService
import java.time.LocalDate
import java.util.Date
import kotlin.concurrent.thread

/** The installed supported apps, which have detection built in, and then the apps the user added. */
internal fun MainActivity.guardedApps(): List<InstalledApp> {
    val added = store.config.apps.keys
        .filter { pkg -> Guarded.entries.none { it.pkg == pkg } }
        .map { InstalledApps.get(this, it) }
    return InstalledApps.supported(this) + addableApps(added, emptySet(), emptySet())
}

internal fun MainActivity.appsPage(column: LinearLayout) {
    column.title(getString(R.string.app_name))
    statusCard(column)

    val guarded = guardedApps()
    column.card(getString(R.string.guarded_apps)) {
        if (guarded.isEmpty()) body(getString(R.string.no_supported_apps))
        for (app in guarded) {
            row(app.label, summary(app.pkg), "app:${app.pkg}", ImageView(context).apply { setImageDrawable(InstalledApps.icon(context, app.pkg)) }) { open(MainActivity.Page.DETAIL, app.pkg) }
        }
        primaryButton(getString(R.string.add_app), "addApp") { addApp(guarded.map { it.pkg }.toSet()) }
    }
}

private fun MainActivity.statusCard(column: LinearLayout) {
    val pauses = store.pauses
    val now = System.currentTimeMillis()
    val paused = pauses.isActive(now)
    val running = GuardService.live != null
    column.card(getString(
        when {
            !running -> R.string.status_stopped
            paused -> R.string.status_paused
            else -> R.string.status_on
        },
    )) {
        if (!running) {
            body(getString(R.string.status_stopped_help))
            primaryButton(getString(R.string.open_accessibility), "accessibility") {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            return@card
        }
        if (paused) {
            val until = DateFormat.getTimeFormat(context).format(Date(pauses.untilMs))
            body(getString(R.string.paused_until, until))
            renderAfter(pauses.untilMs - now + 100)
            return@card
        }
        val limit = store.config.pausesPerDay
        val left = pauses.left(LocalDate.now().toEpochDay(), limit)
        body(resources.getQuantityString(R.plurals.pauses_left, left, left))
        if (left > 0) primaryButton(getString(R.string.pause), "pause") { choosePause() }
    }
}

private fun MainActivity.choosePause() {
    val content = column()
    val dialog = dialog(getString(R.string.pause_title), content, null)
    for (minutes in PAUSE_MINUTES) {
        content.add(textButton(getString(R.string.minutes, minutes), "pause:$minutes") {
            dialog.dismiss()
            guarded { pause(minutes) }
        })
    }
}

private fun MainActivity.pause(minutes: Int) {
    val today = LocalDate.now().toEpochDay()
    val started = store.pauses.start(minutes, System.currentTimeMillis(), today, store.config.pausesPerDay)
    if (started != null) {
        store.pauses = started
        store.stats = store.stats.markPaused(today)
    }
    render()
}

/** A searchable list of the other apps. It and then the icons are read off the main thread. */
private fun MainActivity.addApp(listed: Set<String>) {
    val search = EditText(this).apply {
        tag = "field:search"
        hint = getString(R.string.search_apps)
        isSingleLine = true
        minHeight = dp(48)
    }
    val list = column()
    val content = column().apply {
        add(search)
        add(list)
    }
    list.body(getString(R.string.loading))
    val dialog = dialog(getString(R.string.add_app), content, null)
    val context = applicationContext
    // Off the main thread, which the accessibility service shares.
    thread {
        val apps = InstalledApps.addable(context, listed)
        val icons = mutableMapOf<String, ImageView>()
        runOnUiThread {
            list.removeAllViews()
            val none = list.body(getString(R.string.no_apps_found))
            val rows = apps.map { app ->
                val icon = ImageView(this)
                icons[app.pkg] = icon
                app.label to list.row(app.label, "", "add:${app.pkg}", icon) {
                    dialog.dismiss()
                    add(app.pkg)
                }
            }
            fun filter() {
                val wanted = search.text.toString().trim()
                rows.forEach { (label, row) ->
                    row.visibility = if (label.contains(wanted, ignoreCase = true)) View.VISIBLE else View.GONE
                }
                none.visibility = if (rows.any { it.second.visibility == View.VISIBLE }) View.GONE else View.VISIBLE
            }
            search.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = filter()
                override fun afterTextChanged(s: Editable?) = Unit
            })
            filter()
            thread {
                for (app in apps) {
                    if (!dialog.isShowing) break
                    val image = InstalledApps.loadIcon(context, app.pkg)
                    runOnUiThread { icons[app.pkg]?.setImageDrawable(image) }
                }
            }
        }
    }
}

/** Adds an app with everything off and opens its settings. */
private fun MainActivity.add(pkg: String) =
    change({ open(MainActivity.Page.DETAIL, pkg) }) { it.copy(apps = it.apps + (pkg to defaultAppConfig(pkg))) }

private fun MainActivity.summary(pkg: String): String {
    val features = appConfig(pkg).features()
    if (features.isEmpty()) return getString(R.string.nothing_on)
    return features.joinToString(" · ") {
        getString(
            when (it) {
                Feature.SHORTS -> R.string.sum_shorts
                Feature.HOME_REELS -> R.string.sum_home_reels
                Feature.FEED -> R.string.sum_feed
                Feature.STORIES -> R.string.sum_stories
                Feature.COMMENTS -> R.string.sum_comments
                Feature.EXPLORE -> R.string.sum_explore
                Feature.MINDFUL -> R.string.mindful_card
                Feature.SCROLL -> R.string.scroll_card
                Feature.WEBSITE -> R.string.website_card
                Feature.FULL_BLOCK -> R.string.full_block_card
                },
        )
    }
}
