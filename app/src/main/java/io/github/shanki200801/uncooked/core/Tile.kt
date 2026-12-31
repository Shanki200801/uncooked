package io.github.shanki200801.uncooked.core

/** What a tap on the Quick Settings tile does while blocking is on. Switching off is what payment apps ask for. */
enum class TileAction(val pauseMinutes: Int?) { SWITCH_OFF(null), PAUSE_5(5), PAUSE_15(15), PAUSE_30(30) }

enum class TileTap { OPEN_SETTINGS, RESUME, ASK_PASSWORD, RUN }

/** Ending a pause needs no password, as it only makes things stricter. */
fun tileTap(action: TileAction, running: Boolean, paused: Boolean, locked: Boolean): TileTap = when {
    !running -> TileTap.OPEN_SETTINGS
    paused && action.pauseMinutes != null -> TileTap.RESUME
    locked -> TileTap.ASK_PASSWORD
    else -> TileTap.RUN
}
