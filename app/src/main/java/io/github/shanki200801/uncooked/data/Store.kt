package io.github.shanki200801.uncooked.data

import android.content.Context
import android.content.SharedPreferences
import io.github.shanki200801.uncooked.core.Config
import io.github.shanki200801.uncooked.core.ConfigJson
import io.github.shanki200801.uncooked.core.PauseJson
import io.github.shanki200801.uncooked.core.PauseState
import io.github.shanki200801.uncooked.core.StatsBook
import io.github.shanki200801.uncooked.core.StatsJson
import io.github.shanki200801.uncooked.core.markPaused
import io.github.shanki200801.uncooked.core.start
import io.github.shanki200801.uncooked.core.withDefaults
import java.time.LocalDate

/**
 * Everything the app keeps. There is one per process, which holds the decoded values, so reading is cheap.
 * Use it on the main thread.
 */
class Store private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("uncooked", Context.MODE_PRIVATE)

    // SharedPreferences holds listeners weakly; this list keeps them alive.
    private val listeners = mutableListOf<SharedPreferences.OnSharedPreferenceChangeListener>()

    private var cachedConfig: Config? = null
    private var cachedStats: StatsBook? = null
    private var cachedPauses: PauseState? = null

    /** Supported apps that were never configured come with their defaults. */
    var config: Config
        get() = cachedConfig ?: ConfigJson.decode(read(CONFIG)).withDefaults().also { cachedConfig = it }
        set(value) {
            cachedConfig = value.withDefaults()
            write(CONFIG, ConfigJson.encode(value))
        }

    var stats: StatsBook
        get() = cachedStats ?: StatsJson.decode(read(STATS)).also { cachedStats = it }
        set(value) {
            cachedStats = value
            write(STATS, StatsJson.encode(value))
        }

    var pauses: PauseState
        get() = cachedPauses ?: PauseJson.decode(read(PAUSES)).also { cachedPauses = it }
        set(value) {
            cachedPauses = value
            write(PAUSES, PauseJson.encode(value))
        }

    /** False when today has no pause left. */
    fun startPause(minutes: Int): Boolean {
        val today = LocalDate.now().toEpochDay()
        pauses = pauses.start(minutes, System.currentTimeMillis(), today, config.pausesPerDay) ?: return false
        stats = stats.markPaused(today)
        return true
    }

    /** The pause still counts as used. */
    fun endPause() {
        pauses = pauses.copy(untilMs = 0)
    }

    /** Calls [l] after the config changes. Call the returned function to stop. */
    fun onConfigChange(l: () -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key -> if (key == CONFIG) l() }
        listeners += listener
        prefs.registerOnSharedPreferenceChangeListener(listener)
        return {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
            listeners -= listener
        }
    }

    private fun read(key: String): String = prefs.getString(key, null).orEmpty()

    private fun write(key: String, json: String) = prefs.edit().putString(key, json).apply()

    companion object {
        private const val CONFIG = "config"
        private const val STATS = "stats"
        private const val PAUSES = "pauses"

        private var instance: Store? = null

        fun get(context: Context): Store = instance ?: Store(context.applicationContext).also { instance = it }
    }
}
