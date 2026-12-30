package io.github.shanki200801.uncooked.service

enum class WindowType { APP, SYSTEM, OTHER }

internal const val SYSTEM_UI = "com.android.systemui"

/** It answers the home intent only as a stand-in while the device starts. */
private const val SETTINGS = "com.android.settings"

/** The window that has the user's attention. [tall] means more than half as high as the screen. */
data class ActiveWindow(val type: WindowType, val pkg: String?, val tall: Boolean)

/** What the active window says about where the user is. */
sealed interface Front {
    /** Nothing says the user has moved. */
    data object Unchanged : Front

    /** It cannot be told, so nothing may be done. */
    data object Unknown : Front

    /** The notification shade, Recents or something else of the system's is over the app. */
    data object Shade : Front

    data class App(val pkg: String) : Front
}

/**
 * Without a panel up, the user is elsewhere only when another application window is active, our own
 * activity included. Our panels and covers are overlay windows, and like the keyboard they can become active
 * without the user going anywhere, and can hide the app's window from the list.
 * [ignored] holds the keyboard's package and the system UI's. On some phones Recents is an application
 * window of the system UI: the app is out of sight then, but the user has not chosen another.
 */
fun frontOf(active: ActiveWindow?, ignored: Set<String>): Front = when (active?.type) {
    null -> Front.Unknown
    WindowType.APP -> when (val pkg = active.pkg) {
        null -> Front.Unknown
        SYSTEM_UI -> Front.Shade
        in ignored -> Front.Unchanged
        else -> Front.App(pkg)
    }
    // The status and navigation bars are system windows too, but small.
    WindowType.SYSTEM -> if (active.tall) Front.Shade else Front.Unchanged
    WindowType.OTHER -> Front.Unchanged
}

/**
 * An application window; a higher [layer] is further in front. A null [pkg] could not be read. The [id]
 * stays the same for as long as the window lives.
 */
data class AppWindow(val pkg: String?, val layer: Int, val id: Int = 0)

/** An event that arrived while a panel was up. [ourActivity] means it names our activity, not a panel. */
data class WindowChange(val pkg: String?, val stateChanged: Boolean, val ourActivity: Boolean)

/**
 * A panel holds the focus, so the active window says nothing while one is up. A window that changed state
 * can show at once that the user left [guarded]. [ignored] is as for [frontOf].
 */
fun leftUnderPanel(
    change: WindowChange,
    guarded: String,
    own: String,
    launchers: Set<String>,
    ignored: Set<String>,
    windows: List<AppWindow>,
    before: Set<Int> = emptySet(),
): Boolean {
    val pkg = change.pkg
    if (!change.stateChanged || pkg == null || pkg == guarded || pkg in ignored) return false
    if (pkg == own) return change.ourActivity
    if (pkg in launchers) return true
    val concerned = windows.filter { it.pkg == null || it.pkg == guarded || it.pkg == pkg }
    return leftBehindPanel(guarded, ignored, concerned, before)
}

/**
 * The later look, from the application windows alone: another one is above [guarded]'s, or is there while
 * [guarded]'s is not. An unreadable window may be [guarded]'s, so then its absence proves nothing. The
 * system UI counts here: its application window is Recents, whereas the shade is not one.
 *
 * [before] holds the [panelSnapshot]. Those windows were above or beside [guarded]'s when the panel opened,
 * as in split screen, so they only count once [guarded]'s window is gone.
 */
fun leftBehindPanel(
    guarded: String,
    ignored: Set<String>,
    windows: List<AppWindow>,
    before: Set<Int> = emptySet(),
): Boolean {
    val under = windows.filter { it.pkg == guarded }.maxOfOrNull { it.layer }
    if (under == null && windows.any { it.pkg == null }) return false
    return windows.any {
        it.pkg != null && it.pkg != guarded && (it.pkg == SYSTEM_UI || it.pkg !in ignored) &&
            (under == null || it.id !in before && it.layer > under)
    }
}

/** The ids of the other apps' windows that are listed as a panel opens over [guarded]. */
fun panelSnapshot(guarded: String, ignored: Set<String>, windows: List<AppWindow>): Set<Int> =
    windows.filter { it.pkg != guarded && it.pkg !in ignored }.map { it.id }.toSet()

/** True for events not worth reading the windows for: a launcher redrawing while no app is watched. */
fun isIdleNoise(current: String?, pkg: String?, windowChange: Boolean, launchers: Set<String>): Boolean =
    current == null && !windowChange && pkg in launchers

/** The launchers among the packages that answer the home intent. */
fun launchersAmong(homes: List<String>): Set<String> = homes.toSet() - SETTINGS
