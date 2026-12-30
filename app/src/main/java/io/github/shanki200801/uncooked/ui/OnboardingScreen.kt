package io.github.shanki200801.uncooked.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.LinearLayout
import io.github.shanki200801.uncooked.R

/** Shown until the service is switched on. */
internal fun MainActivity.onboarding(column: LinearLayout) {
    column.title(getString(R.string.app_name))
    column.body(getString(R.string.tagline))
    column.card(getString(R.string.intro_read_title)) { body(getString(R.string.intro_read)) }
    column.card(getString(R.string.intro_stored_title)) { body(getString(R.string.intro_stored)) }
    column.card(getString(R.string.intro_on_title)) {
        body(getString(R.string.intro_on))
        primaryButton(getString(R.string.open_accessibility), "accessibility") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    column.card(getString(R.string.restricted_title)) {
        body(getString(R.string.restricted_help))
        add(textButton(getString(R.string.open_app_info), "appInfo") {
            val own = Uri.fromParts("package", packageName, null)
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, own))
        }, 8)
    }
}

private fun LinearLayout.textButton(label: String, tag: String, onClick: () -> Unit) =
    context.textButton(label, tag, onClick)
