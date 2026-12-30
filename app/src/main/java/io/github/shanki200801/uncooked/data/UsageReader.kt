package io.github.shanki200801.uncooked.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Process
import java.time.LocalDate
import java.time.ZoneId

/** [STOPPED] is an activity going out of sight, which normally follows its [PAUSED]. [DROP] is a restart of the device: what was open then has no known end. */
enum class UsageType { RESUMED, PAUSED, STOPPED, SCREEN_OFF, DROP }

data class UsageEvent(val pkg: String, val activity: String, val timeMs: Long, val type: UsageType)

/**
 * The milliseconds each app was in front on each day. [dayStarts] holds the start of each day, oldest first;
 * the last day ends at [nowMs]. [events] must be in time order. An app still in front counts to [nowMs].
 */
fun foregroundByDay(events: List<UsageEvent>, dayStarts: List<Long>, nowMs: Long): List<Map<String, Long>> {
    val days = dayStarts.map { mutableMapOf<String, Long>() }
    val screens = mutableMapOf<String, MutableSet<String>>()
    val since = mutableMapOf<String, Long>()
    // Paused activities that have yet to stop, so that their stop is not taken for that of a newer one.
    val stopping = mutableMapOf<Pair<String, String>, Int>()

    fun add(pkg: String, from: Long, to: Long) {
        for (i in dayStarts.indices) {
            val end = dayStarts.getOrNull(i + 1) ?: nowMs
            val inDay = minOf(to, end) - maxOf(from, dayStarts[i])
            if (inDay > 0) days[i][pkg] = (days[i][pkg] ?: 0) + inDay
        }
    }

    fun closeAll(atMs: Long?) {
        if (atMs != null) since.forEach { (pkg, from) -> add(pkg, from, atMs) }
        since.clear()
        screens.clear()
        stopping.clear()
    }

    fun close(e: UsageEvent) {
        val open = screens[e.pkg] ?: return
        if (open.remove(e.activity) && open.isEmpty()) since.remove(e.pkg)?.let { add(e.pkg, it, e.timeMs) }
    }

    for (e in events) {
        when (e.type) {
            UsageType.RESUMED -> {
                screens.getOrPut(e.pkg) { mutableSetOf() }.add(e.activity)
                since.getOrPut(e.pkg) { e.timeMs }
            }
            UsageType.PAUSED -> {
                stopping.merge(e.pkg to e.activity, 1, Int::plus)
                close(e)
            }
            // Without a pause before it, the app died in front.
            UsageType.STOPPED -> {
                val owed = stopping[e.pkg to e.activity] ?: 0
                if (owed > 0) stopping[e.pkg to e.activity] = owed - 1 else close(e)
            }
            UsageType.SCREEN_OFF -> closeAll(e.timeMs)
            UsageType.DROP -> closeAll(null)
        }
    }
    closeAll(nowMs)
    return days
}

/** Screen time from the system, which the user has to grant. Nothing of it is kept. */
object UsageReader {
    fun isGranted(context: Context): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val op = AppOpsManager.OPSTR_GET_USAGE_STATS
        val mode = ops.unsafeCheckOpNoThrow(op, Process.myUid(), context.packageName)
        if (mode != AppOpsManager.MODE_DEFAULT) return mode == AppOpsManager.MODE_ALLOWED
        return context.checkSelfPermission(android.Manifest.permission.PACKAGE_USAGE_STATS) ==
            PackageManager.PERMISSION_GRANTED
    }

    /** Milliseconds in front per package over the last [count] days, today included. Slow; not for the main thread. */
    fun read(context: Context, count: Int): Map<String, Long> {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val starts = (count - 1 downTo 0).map {
            today.minusDays(it.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
        }
        val now = System.currentTimeMillis()
        val manager = context.getSystemService(UsageStatsManager::class.java)
        // A day early, for what was already open at the start.
        val raw = manager.queryEvents(starts.first() - DAY_MS, now) ?: return emptyMap()
        val events = mutableListOf<UsageEvent>()
        val e = UsageEvents.Event()
        while (raw.getNextEvent(e)) {
            val type = when (e.eventType) {
                RESUMED -> UsageType.RESUMED
                PAUSED -> UsageType.PAUSED
                STOPPED -> UsageType.STOPPED
                SCREEN_NON_INTERACTIVE, SHUTDOWN -> UsageType.SCREEN_OFF
                STARTUP -> UsageType.DROP
                else -> continue
            }
            events += UsageEvent(e.packageName.orEmpty(), e.className.orEmpty(), e.timeStamp, type)
        }
        val total = mutableMapOf<String, Long>()
        foregroundByDay(events, starts, now).forEach { day ->
            day.forEach { (pkg, ms) -> total[pkg] = (total[pkg] ?: 0) + ms }
        }
        return total
    }

    // The values of UsageEvents.Event constants, some of which are newer than the oldest Android we run on.
    private const val RESUMED = 1
    private const val PAUSED = 2
    private const val SCREEN_NON_INTERACTIVE = 16
    private const val STOPPED = 23
    private const val SHUTDOWN = 26
    private const val STARTUP = 27
    private const val DAY_MS = 86_400_000L
}
