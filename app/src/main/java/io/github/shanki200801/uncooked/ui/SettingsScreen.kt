package io.github.shanki200801.uncooked.ui

import android.annotation.TargetApi
import android.app.AlertDialog
import android.app.StatusBarManager
import android.content.ComponentName
import android.graphics.drawable.Icon
import android.os.Build
import android.text.InputFilter
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import io.github.shanki200801.uncooked.R
import io.github.shanki200801.uncooked.core.LockHash
import io.github.shanki200801.uncooked.core.TileAction
import io.github.shanki200801.uncooked.service.BlockingTile

private const val MESSAGE_LENGTH = 200

internal fun MainActivity.settingsPage(column: LinearLayout) {
    val config = store.config
    column.title(getString(R.string.tab_settings))
    column.card(getString(R.string.mindful_card)) {
        number(R.string.countdown, getString(R.string.seconds, config.mindfulSeconds), "countdown") {
            pickNumber(getString(R.string.countdown), config.mindfulSeconds, 3..60) { value ->
                change { it.copy(mindfulSeconds = value) }
            }
        }
    }
    column.card(getString(R.string.scroll_card)) {
        number(R.string.popup_timeout, getString(R.string.seconds, config.popupSeconds), "timeout") {
            pickNumber(getString(R.string.popup_timeout), config.popupSeconds, 5..300, step = 5) { value ->
                change { it.copy(popupSeconds = value) }
            }
        }
        val message = config.popupMessage.ifBlank { getString(R.string.break_message) }
        number(R.string.popup_message, message, "message") { editMessage() }
    }
    column.card(getString(R.string.pause_card)) {
        number(R.string.pauses_per_day, config.pausesPerDay.toString(), "pauses") {
            pickNumber(getString(R.string.pauses_per_day), config.pausesPerDay, 0..10) { value ->
                change { it.copy(pausesPerDay = value) }
            }
        }
    }
    column.card(getString(R.string.tile_card)) {
        body(getString(R.string.tile_help))
        val options = TileAction.entries.map {
            it to (it.pauseMinutes?.let { m -> getString(R.string.tile_pause, m) } ?: getString(R.string.tile_switch_off))
        }
        choice("tile", options, config.tile) { action -> change { it.copy(tile = action) } }
        body(getString(if (config.tile == TileAction.SWITCH_OFF) R.string.tile_switch_off_help else R.string.tile_pause_help))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            primaryButton(getString(R.string.tile_add), "addTile") { addTile() }
        } else {
            body(getString(R.string.tile_add_help))
        }
    }
    column.card(getString(R.string.password_card)) {
        if (config.lockHash == null) {
            body(getString(R.string.password_off))
            primaryButton(getString(R.string.set_password), "setPassword") { setPassword() }
        } else {
            body(getString(R.string.password_on))
            primaryButton(getString(R.string.change_password), "setPassword") { guarded { setPassword() } }
            add(context.textButton(getString(R.string.remove_password), "removePassword") {
                change { it.copy(lockHash = null) }
            }, 4)
        }
    }
    column.card(getString(R.string.about_card)) {
        @Suppress("DEPRECATION")
        val version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        body(getString(R.string.about, version))
        body(getString(R.string.credits), 10)
    }
}

/** Android asks the user, and does nothing if the tile is there already. */
@TargetApi(Build.VERSION_CODES.TIRAMISU)
private fun MainActivity.addTile() {
    getSystemService(StatusBarManager::class.java).requestAddTileService(
        ComponentName(this, BlockingTile::class.java),
        getString(R.string.app_name),
        Icon.createWithResource(this, R.drawable.ic_tile),
        mainExecutor,
    ) { result ->
        if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
            Toast.makeText(this, R.string.tile_already_added, Toast.LENGTH_SHORT).show()
        }
    }
}

private fun LinearLayout.number(title: Int, value: String, tag: String, onClick: () -> Unit) =
    row(context.getString(title), value, tag, onClick = onClick)

private fun MainActivity.editMessage() {
    val field = EditText(this).apply {
        tag = "field:message"
        setText(store.config.popupMessage)
        minHeight = dp(48)
        hint = getString(R.string.break_message)
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
            InputType.TYPE_TEXT_FLAG_MULTI_LINE
        filters = arrayOf(InputFilter.LengthFilter(MESSAGE_LENGTH))
    }
    val content = column().apply { add(field) }
    dialog(getString(R.string.popup_message), content, getString(R.string.save)) {
        val message = field.text.toString().trim()
        change { it.copy(popupMessage = message) }
        true
    }
}

private fun MainActivity.setPassword() {
    val first = passwordField(R.string.new_password, "field:new")
    val second = passwordField(R.string.repeat_password, "field:repeat")
    val content = column()
    content.body(getString(R.string.no_recovery), 0)
    content.add(first, 8)
    content.add(second)
    val error = content.errorLine()
    lateinit var dialog: AlertDialog
    dialog = dialog(getString(R.string.set_password), content, getString(R.string.save)) {
        val password = first.text.toString()
        when {
            password.isEmpty() -> error.setText(R.string.password_empty)
            password != second.text.toString() -> error.setText(R.string.password_mismatch)
            else -> dialog.offMain({ LockHash.create(password) }) { hash ->
                dialog.dismiss()
                change { it.copy(lockHash = hash) }
            }
        }
        false
    }
}
