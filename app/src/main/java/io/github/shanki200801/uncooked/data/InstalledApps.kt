package io.github.shanki200801.uncooked.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.telecom.TelecomManager
import io.github.shanki200801.uncooked.core.Guarded
import java.util.concurrent.ConcurrentHashMap

class InstalledApp(val pkg: String, val label: String)

/** The apps that can be added, by name: not [listed] already and not [excluded]. */
fun addableApps(apps: List<InstalledApp>, listed: Set<String>, excluded: Set<String>): List<InstalledApp> = apps
    .filter { it.pkg !in listed && it.pkg !in excluded }
    .distinctBy { it.pkg }
    .sortedWith(compareBy<InstalledApp, String>(String.CASE_INSENSITIVE_ORDER) { it.label }.thenBy { it.pkg })

/**
 * The apps that are never offered: home screens, Settings, the phone app and ourselves, so that nobody can
 * lock themselves out of the phone or of emergency calls.
 */
fun excludedApps(homes: List<String>, own: String, vararg dialers: String?): Set<String> =
    homes.toSet() + own + "com.android.settings" + dialers.filterNotNull()

object InstalledApps {
    // Of the listed apps only, which are drawn again after every change.
    private val icons = ConcurrentHashMap<String, Drawable>()

    /** The supported apps that are on this phone. */
    fun supported(context: Context): List<InstalledApp> = Guarded.entries
        .filter { context.packageManager.getLaunchIntentForPackage(it.pkg) != null }
        .map { get(context, it.pkg) }

    /** Every app with a launcher icon that may be added. Slow; not for the main thread. */
    fun addable(context: Context, listed: Set<String>): List<InstalledApp> {
        val packages = context.packageManager
        fun activities(category: String) = Intent(Intent.ACTION_MAIN).addCategory(category).let {
            @Suppress("DEPRECATION")
            packages.queryIntentActivities(it, 0)
        }
        val apps = activities(Intent.CATEGORY_LAUNCHER).map {
            InstalledApp(it.activityInfo.packageName, it.activityInfo.applicationInfo.loadLabel(packages).toString())
        }
        // The one the user chose and the one the phone came with, which still places emergency calls.
        val telecom = context.getSystemService(TelecomManager::class.java)
        val excluded = excludedApps(
            activities(Intent.CATEGORY_HOME).map { it.activityInfo.packageName },
            context.packageName,
            telecom?.defaultDialerPackage,
            telecom?.systemDialerPackage,
        )
        return addableApps(apps, listed, excluded)
    }

    /** An app that is gone is named after its package. */
    fun get(context: Context, pkg: String): InstalledApp {
        val packages = context.packageManager
        return try {
            @Suppress("DEPRECATION")
            val info = packages.getApplicationInfo(pkg, 0)
            InstalledApp(pkg, packages.getApplicationLabel(info).toString())
        } catch (e: PackageManager.NameNotFoundException) {
            val known = Guarded.entries.firstOrNull { it.pkg == pkg }
            InstalledApp(pkg, known?.name?.lowercase()?.replaceFirstChar(Char::uppercase) ?: pkg)
        }
    }

    /** Null for an app that is gone. */
    fun loadIcon(context: Context, pkg: String): Drawable? = try {
        context.packageManager.getApplicationIcon(pkg)
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }

    /** [loadIcon], kept for the next time. */
    fun icon(context: Context, pkg: String): Drawable? =
        icons[pkg] ?: loadIcon(context, pkg)?.also { icons[pkg] = it }
}
