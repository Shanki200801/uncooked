package io.github.shanki200801.uncooked.core

import org.json.JSONObject

private const val KEPT_DAYS = 60

/** One day's counters. [blocked] is keyed by package. */
data class DayStats(
    val blocked: Map<String, Int> = emptyMap(),
    val resisted: Int = 0,
    val scrollAlerts: Int = 0,
    val paused: Boolean = false,
)

/** [days] is keyed by epoch day. A [firstDay] of 0 means nothing has been recorded. */
data class StatsBook(val firstDay: Long, val days: Map<Long, DayStats>)

/**
 * Starts the book on [today] if it is unset and drops days older than the last 60.
 * A dropped pause moves [StatsBook.firstDay] up to it, so the streak cannot grow when the day is forgotten.
 */
fun StatsBook.touch(today: Long): StatsBook {
    val (kept, dropped) = days.entries.partition { it.key > today - KEPT_DAYS }
    val start = if (firstDay == 0L) today else firstDay
    val lastDroppedPause = dropped.filter { it.value.paused }.maxOfOrNull { it.key } ?: start
    return StatsBook(maxOf(start, lastDroppedPause), kept.associate { it.key to it.value })
}

fun StatsBook.addBlocked(pkg: String, today: Long): StatsBook =
    record(today) { it.copy(blocked = it.blocked + (pkg to (it.blocked[pkg] ?: 0) + 1)) }

fun StatsBook.addResisted(today: Long): StatsBook = record(today) { it.copy(resisted = it.resisted + 1) }

fun StatsBook.addScrollAlert(today: Long): StatsBook = record(today) { it.copy(scrollAlerts = it.scrollAlerts + 1) }

fun StatsBook.markPaused(today: Long): StatsBook = record(today) { it.copy(paused = true) }

private fun StatsBook.record(today: Long, change: (DayStats) -> DayStats): StatsBook {
    val book = touch(today)
    return book.copy(days = book.days + (today to change(book.days[today] ?: DayStats())))
}

/** Days since the last paused day, or since the first day if there was none. */
fun StatsBook.streak(today: Long): Int {
    if (firstDay == 0L) return 0
    val since = pausedDays(today).lastOrNull() ?: firstDay
    return (today - since).coerceAtLeast(0).toInt()
}

/** The highest [streak] reached on any day up to [today]. */
fun StatsBook.bestStreak(today: Long): Int {
    if (firstDay == 0L) return 0
    var best = streak(today)
    var since = firstDay
    for (pause in pausedDays(today)) {
        best = maxOf(best, (pause - 1 - since).toInt())
        since = pause
    }
    return best
}

private fun StatsBook.pausedDays(today: Long): List<Long> =
    days.filter { (day, stats) -> stats.paused && day in firstDay..today }.keys.sorted()

/** The totals of some days up to today. [perDay] has the blocked count of each, the oldest first. */
data class Summary(
    val perDay: List<Int>,
    val perApp: Map<String, Int>,
    val resisted: Int,
    val scrollAlerts: Int,
) {
    val blocked: Int get() = perDay.sum()
}

fun StatsBook.summary(today: Long, count: Int): Summary {
    val period = (today - count + 1..today).map { days[it] ?: DayStats() }
    val perApp = mutableMapOf<String, Int>()
    period.forEach { day -> day.blocked.forEach { (pkg, n) -> perApp[pkg] = (perApp[pkg] ?: 0) + n } }
    return Summary(
        perDay = period.map { it.blocked.values.sum() },
        perApp = perApp,
        resisted = period.sumOf { it.resisted },
        scrollAlerts = period.sumOf { it.scrollAlerts },
    )
}

object StatsJson {
    fun encode(book: StatsBook): String {
        val days = JSONObject()
        book.days.forEach { (day, stats) -> days.put(day.toString(), encodeDay(stats)) }
        return JSONObject().put("firstDay", book.firstDay).put("days", days).toString()
    }

    fun decode(s: String): StatsBook {
        val o = parseObject(s)
        val days = o.optJSONObject("days") ?: JSONObject()
        return StatsBook(
            firstDay = o.optLong("firstDay"),
            days = days.keys().asSequence()
                .mapNotNull { key ->
                    val day = key.toLongOrNull() ?: return@mapNotNull null
                    days.optJSONObject(key)?.let { day to decodeDay(it) }
                }
                .toMap(),
        )
    }

    private fun encodeDay(d: DayStats): JSONObject {
        val blocked = JSONObject()
        d.blocked.forEach { (pkg, count) -> blocked.put(pkg, count) }
        return JSONObject()
            .put("blocked", blocked)
            .put("resisted", d.resisted)
            .put("scrollAlerts", d.scrollAlerts)
            .put("paused", d.paused)
    }

    private fun decodeDay(o: JSONObject): DayStats {
        val blocked = o.optJSONObject("blocked") ?: JSONObject()
        return DayStats(
            blocked = blocked.keys().asSequence().associateWith { blocked.optInt(it) },
            resisted = o.optInt("resisted"),
            scrollAlerts = o.optInt("scrollAlerts"),
            paused = o.optBoolean("paused"),
        )
    }
}
