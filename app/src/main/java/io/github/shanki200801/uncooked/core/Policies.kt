package io.github.shanki200801.uncooked.core

import java.time.LocalDateTime
import org.json.JSONObject

private const val MINUTE_MS = 60_000L

/** The pauses on offer. */
val PAUSE_MINUTES = listOf(5, 15, 30)

/** A range that passes midnight belongs to the day it starts on. Equal start and end cover that whole day. */
fun isOnBreak(ranges: List<BreakRange>, now: LocalDateTime): Boolean {
    val day = now.dayOfWeek.value
    val previousDay = now.dayOfWeek.minus(1).value
    val minute = now.hour * 60 + now.minute
    return ranges.any {
        when {
            it.startMin < it.endMin -> day in it.days && minute >= it.startMin && minute < it.endMin
            it.startMin > it.endMin ->
                day in it.days && minute >= it.startMin || previousDay in it.days && minute < it.endMin
            else -> day in it.days
        }
    }
}

/** [day] is the epoch day that [used] counts pauses for. */
data class PauseState(val untilMs: Long = 0, val day: Long = 0, val used: Int = 0)

/** More than the longest pause still to go means the clock was moved back, which ends the pause. */
fun PauseState.isActive(nowMs: Long): Boolean =
    nowMs < untilMs && untilMs - nowMs <= PAUSE_MINUTES.last() * MINUTE_MS

/** How many pauses [today] still allows. */
fun PauseState.left(today: Long, limit: Int): Int = (limit - usedOn(today)).coerceAtLeast(0)

// A day before [PauseState.day] means the clock was moved back, which must not give the pauses again.
private fun PauseState.usedOn(today: Long): Int = if (today <= day) used else 0

/** Null when [today] already has [limit] pauses. */
fun PauseState.start(minutes: Int, nowMs: Long, today: Long, limit: Int): PauseState? {
    val usedToday = usedOn(today)
    if (usedToday >= limit) return null
    return PauseState(nowMs + minutes * MINUTE_MS, maxOf(day, today), usedToday + 1)
}

/** Adds up how long each app has been scrolled without a real break. */
class ScrollMeter {
    private class Run(var lastMs: Long, var totalMs: Long = 0)

    private val runs = mutableMapOf<String, Run>()

    /** Returns the milliseconds scrolled so far. */
    fun onScroll(pkg: String, nowMs: Long): Long {
        val run = runs.getOrPut(pkg) { Run(nowMs) }
        val gap = nowMs - run.lastMs
        if (gap >= RESET_GAP_MS) run.totalMs = 0
        else if (gap in 0..SCROLL_GAP_MS) run.totalMs += gap // a clock set back adds nothing
        run.lastMs = nowMs
        return run.totalMs
    }

    fun reset(pkg: String) {
        runs.remove(pkg)
    }

    private companion object {
        const val SCROLL_GAP_MS = 15_000L
        const val RESET_GAP_MS = MINUTE_MS
    }
}

/** Decides when Mindful Open asks: until the user continues, and again after time away. */
class OpenGate {
    /** A key means the user continued; its value is when they left, or null while they are in the app. */
    private val continued = mutableMapOf<String, Long?>()

    /** True means ask. */
    fun onSeen(pkg: String, nowMs: Long): Boolean {
        if (pkg !in continued) return true
        val leftAt = continued[pkg]
        if (leftAt != null && nowMs - leftAt >= AWAY_MS) {
            continued.remove(pkg)
            return true
        }
        continued[pkg] = null
        return false
    }

    /** May be called repeatedly; the first call since the app was last seen counts. */
    fun onLeft(pkg: String, nowMs: Long) {
        if (pkg in continued && continued[pkg] == null) continued[pkg] = nowMs
    }

    fun onContinue(pkg: String) {
        continued[pkg] = null
    }

    private companion object {
        const val AWAY_MS = 5 * MINUTE_MS
    }
}

enum class BackStep { BACK, HOME, WAIT }

/** Limits how often Back is pressed, and gives up on it when it does not leave the blocked screen. */
class BackThrottle {
    private var backs = 0
    private var lastStepMs: Long? = null

    fun next(nowMs: Long): BackStep {
        val gap = lastStepMs?.let { nowMs - it }
        // A negative gap means the clock was set back, so it must not cause a wait.
        if (gap != null && gap in 0 until SPACING_MS) return BackStep.WAIT
        if (gap != null && gap >= IDLE_MS) backs = 0
        lastStepMs = nowMs
        if (backs >= MAX_BACKS) {
            backs = 0
            return BackStep.HOME
        }
        backs++
        return BackStep.BACK
    }

    /** The blocked screen is gone. The spacing still applies to the next step. */
    fun onClear() {
        backs = 0
    }

    private companion object {
        const val SPACING_MS = 700L
        const val IDLE_MS = 30_000L
        const val MAX_BACKS = 3
    }
}

object PauseJson {
    fun encode(p: PauseState): String = JSONObject()
        .put("untilMs", p.untilMs)
        .put("day", p.day)
        .put("used", p.used)
        .toString()

    fun decode(s: String): PauseState {
        val o = parseObject(s)
        return PauseState(o.optLong("untilMs"), o.optLong("day"), o.optInt("used"))
    }
}
