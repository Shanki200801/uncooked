package io.github.shanki200801.uncooked.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import io.github.shanki200801.uncooked.R
import io.github.shanki200801.uncooked.core.TileAction
import io.github.shanki200801.uncooked.core.TileTap
import io.github.shanki200801.uncooked.core.isActive
import io.github.shanki200801.uncooked.core.tileTap
import io.github.shanki200801.uncooked.data.Store
import io.github.shanki200801.uncooked.ui.MainActivity

/** The Quick Settings tile. Android binds it only while Quick Settings is open. */
class BlockingTile : TileService() {
    override fun onStartListening() = refresh()

    override fun onClick() {
        if (isLocked) unlockAndRun(::tapped) else tapped()
    }

    private fun tapped() {
        val config = Store.get(this).config
        when (tileTap(config.tile, GuardService.live != null, isPaused(), config.lockHash != null)) {
            TileTap.OPEN_SETTINGS -> open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            TileTap.ASK_PASSWORD -> open(Intent(this, MainActivity::class.java).putExtra(MainActivity.TILE, true))
            TileTap.RESUME -> {
                Store.get(this).endPause()
                GuardService.live?.pauseChanged()
            }
            TileTap.RUN -> runTileAction(this, config.tile)
        }
        refresh()
    }

    private fun isPaused() = Store.get(this).pauses.isActive(System.currentTimeMillis())

    private fun refresh() {
        val tile = qsTile ?: return
        val on = GuardService.isOn(this)
        val paused = on && isPaused()
        tile.state = if (on && !paused) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = getString(if (paused) R.string.tile_paused else if (on) R.string.tile_on else R.string.off)
        tile.updateTile()
    }

    private fun open(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }
}

/** Does what the tile is set to do. The caller has dealt with the password. */
internal fun runTileAction(context: Context, action: TileAction) {
    val minutes = action.pauseMinutes
    when {
        // Android offers no way for a service to switch itself on again.
        minutes == null -> GuardService.live?.disableSelf()
        Store.get(context).startPause(minutes) -> GuardService.live?.pauseChanged()
        else -> Toast.makeText(context, R.string.no_pauses_left, Toast.LENGTH_SHORT).show()
    }
}
