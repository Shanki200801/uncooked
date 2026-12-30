package io.github.shanki200801.uncooked.core

import org.junit.Assert.assertEquals
import org.junit.Test

private const val PKG = "com.instagram.android"

class StatsTest {
    private val empty = StatsBook(0, emptyMap())

    @Test
    fun firstRecordSetsFirstDay() {
        assertEquals(StatsBook(100, emptyMap()), empty.touch(100))
        assertEquals(100L, empty.touch(100).touch(105).firstDay)
        assertEquals(100L, empty.addResisted(100).firstDay)
    }

    @Test
    fun countersAddUpPerDay() {
        val book = empty
            .addBlocked(PKG, 100)
            .addBlocked(PKG, 100)
            .addBlocked("com.reddit.frontpage", 100)
            .addResisted(100)
            .addScrollAlert(100)
            .addScrollAlert(100)
            .addBlocked(PKG, 101)

        assertEquals(
            mapOf(
                100L to DayStats(mapOf(PKG to 2, "com.reddit.frontpage" to 1), resisted = 1, scrollAlerts = 2),
                101L to DayStats(mapOf(PKG to 1)),
            ),
            book.days,
        )
    }

    @Test
    fun pauseKeepsTheDaysCounters() {
        val book = empty.addResisted(100).markPaused(100)

        assertEquals(DayStats(resisted = 1, paused = true), book.days[100L])
    }

    @Test
    fun onlyTheLastSixtyDaysAreKept() {
        val book = empty.addResisted(100).addResisted(101).touch(160)

        assertEquals(setOf(101L), book.days.keys)
        assertEquals(setOf(101L, 160L), book.addResisted(160).days.keys)
    }

    @Test
    fun unsetBookHasNoStreak() {
        assertEquals(0, empty.streak(20_000))
        assertEquals(0, empty.bestStreak(20_000))
    }

    @Test
    fun streakCountsFromFirstDay() {
        val book = empty.touch(100)

        assertEquals(0, book.streak(100))
        assertEquals(1, book.streak(101))
        assertEquals(10, book.streak(110))
        assertEquals(0, book.streak(99))
    }

    @Test
    fun streakCountsSinceLastPause() {
        val book = empty.touch(100).markPaused(103).markPaused(105)

        assertEquals(0, book.streak(105))
        assertEquals(1, book.streak(106))
        assertEquals(5, book.streak(110))
    }

    @Test
    fun pausesBeforeFirstDayDoNotCount() {
        val book = StatsBook(100, mapOf(90L to DayStats(paused = true)))

        assertEquals(2, book.streak(102))
        assertEquals(2, book.bestStreak(102))
    }

    @Test
    fun bestStreakIsTheLongestRun() {
        val book = empty.touch(100).markPaused(108).markPaused(110)

        assertEquals(2, book.streak(112))
        assertEquals(7, book.bestStreak(112))
        assertEquals(20, book.bestStreak(130))
    }

    @Test
    fun droppingAnOldPauseDoesNotLengthenTheStreak() {
        val book = empty.touch(100).markPaused(110).touch(200)

        assertEquals(emptyMap<Long, DayStats>(), book.days)
        assertEquals(90, book.streak(200))
        assertEquals(90, book.bestStreak(200))
    }

    @Test
    fun summaryAddsUpTheLastDays() {
        val book = StatsBook(1, mapOf(
            93L to DayStats(blocked = mapOf("a" to 9), resisted = 9, scrollAlerts = 9),
            94L to DayStats(blocked = mapOf("a" to 1), resisted = 1),
            100L to DayStats(blocked = mapOf("a" to 2, "b" to 5), scrollAlerts = 2),
        ))
        val week = book.summary(100, 7)
        assertEquals(listOf(1, 0, 0, 0, 0, 0, 7), week.perDay)
        assertEquals(mapOf("a" to 3, "b" to 5), week.perApp)
        assertEquals(listOf(8, 1, 2), listOf(week.blocked, week.resisted, week.scrollAlerts))
        assertEquals(7, book.summary(100, 1).blocked)
    }
}
