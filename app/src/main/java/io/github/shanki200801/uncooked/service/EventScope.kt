package io.github.shanki200801.uncooked.service

import io.github.shanki200801.uncooked.core.AppConfig
import io.github.shanki200801.uncooked.core.Config
import io.github.shanki200801.uncooked.core.FeedMode
import io.github.shanki200801.uncooked.core.ScrollMode
import io.github.shanki200801.uncooked.core.SiteMode

// The values of the AccessibilityEvent constants, which keeps this file free of Android.
private const val WINDOW_STATE_CHANGED = 0x20
private const val CONTENT_CHANGED = 0x800
private const val VIEW_SCROLLED = 0x1000
private const val WINDOWS_CHANGED = 0x400000

/** What the service asks Android to send. Null [packages] means every package. */
data class Scope(val packages: Set<String>?, val eventTypes: Int, val timeoutMs: Long)

/** [coverUp] is true while something of ours is on screen, or is only hidden for the notification shade. */
fun scopeFor(
    c: Config,
    launchers: Set<String>,
    browsers: Set<String>,
    own: String,
    coverUp: Boolean,
): Scope {
    val types = WINDOW_STATE_CHANGED or CONTENT_CHANGED or VIEW_SCROLLED
    if (coverUp) return Scope(null, types or WINDOWS_CHANGED, TIMEOUT_MS)
    val apps = watched(c, browsers)
    val packages = setOf(own) + apps + if (apps.isEmpty()) emptySet() else launchers
    return Scope(packages, types, TIMEOUT_MS)
}

/** The apps that need watching: those with something switched on, and the browsers if a website is blocked. */
fun watched(c: Config, browsers: Set<String>): Set<String> {
    val apps = c.apps.values.filter { it.isEnabled() }.map { it.pkg }.toSet()
    return if (c.apps.values.any { it.site != SiteMode.OFF }) apps + browsers else apps
}

private fun AppConfig.isEnabled() = shorts || hideHomeReels || feed != FeedMode.OFF || stories || comments ||
    explore || fullBlock || mindfulOpen || scroll != ScrollMode.OFF

private const val TIMEOUT_MS = 100L

private const val COALESCE_MS = 150L
private const val CALM_MS = 300L

/**
 * How long to wait before looking, after a content or scroll event, [sinceLookMs] after the last look. While
 * there is nothing to act on ([calm]) looks are 300 ms apart. An event after a quieter spell is looked at as
 * soon as ever.
 */
fun lookDelayMs(calm: Boolean, sinceLookMs: Long): Long =
    if (calm) (CALM_MS - sinceLookMs).coerceIn(COALESCE_MS, CALM_MS) else COALESCE_MS
