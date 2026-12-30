package io.github.shanki200801.uncooked.core

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val MIN = 60_000L
private const val PKG = "com.instagram.android"
private const val OTHER = "com.reddit.frontpage"

class PoliciesTest {
    /** 2026-12-28 is a Monday. */
    private fun monday(hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 12, 28, hour, minute)

    @Test
    fun breakPastMidnightEndsNextMorning() {
        val ranges = listOf(BreakRange(setOf(1), 22 * 60, 6 * 60))

        assertTrue(isOnBreak(ranges, monday(22)))
        assertTrue(isOnBreak(ranges, monday(5, 59).plusDays(1)))
        assertFalse(isOnBreak(ranges, monday(6).plusDays(1)))
        assertFalse(isOnBreak(ranges, monday(5)))
        assertFalse(isOnBreak(ranges, monday(22).plusDays(1)))
    }

    @Test
    fun breakFromSundayReachesMonday() {
        val ranges = listOf(BreakRange(setOf(7), 22 * 60, 6 * 60))

        assertTrue(isOnBreak(ranges, monday(5)))
    }

    @Test
    fun breakWithinOneDayIncludesStartAndExcludesEnd() {
        val ranges = listOf(BreakRange(setOf(1), 9 * 60, 10 * 60))

        assertFalse(isOnBreak(ranges, monday(8, 59)))
        assertTrue(isOnBreak(ranges, monday(9)))
        assertTrue(isOnBreak(ranges, monday(9, 59)))
        assertFalse(isOnBreak(ranges, monday(10)))
        assertFalse(isOnBreak(ranges, monday(9).plusDays(1)))
    }

    @Test
    fun equalStartAndEndMeansTheWholeDay() {
        val ranges = listOf(BreakRange(setOf(1), 600, 600))

        assertTrue(isOnBreak(ranges, monday(0)))
        assertTrue(isOnBreak(ranges, monday(23, 59)))
        assertFalse(isOnBreak(ranges, monday(0).plusDays(1)))
        assertFalse(isOnBreak(ranges, monday(23, 59).minusDays(1)))
    }

    @Test
    fun anyOfSeveralBreaksCounts() {
        val ranges = listOf(BreakRange(setOf(2), 0, 60), BreakRange(setOf(1), 60, 120))

        assertTrue(isOnBreak(ranges, monday(1)))
        assertFalse(isOnBreak(emptyList(), monday(1)))
    }

    @Test
    fun pausesAreLimitedPerDay() {
        var pause = PauseState()
        repeat(3) { pause = pause.start(5, 1_000, today = 100, limit = 3)!! }

        assertEquals(PauseState(1_000 + 5 * MIN, 100, 3), pause)
        assertNull(pause.start(5, 2_000, today = 100, limit = 3))
        assertEquals(PauseState(2_000 + 15 * MIN, 101, 1), pause.start(15, 2_000, today = 101, limit = 3))
    }

    @Test
    fun zeroLimitAllowsNoPause() {
        assertNull(PauseState().start(5, 0, today = 100, limit = 0))
    }

    @Test
    fun pauseEndsExactlyAtUntil() {
        val pause = PauseState(untilMs = 5_000)

        assertTrue(pause.isActive(4_999))
        assertFalse(pause.isActive(5_000))
    }

    @Test
    fun scrollingAccumulatesAcrossShortGaps() {
        val meter = ScrollMeter()

        assertEquals(0, meter.onScroll(PKG, 0))
        assertEquals(10_000, meter.onScroll(PKG, 10_000))
        assertEquals(20_000, meter.onScroll(PKG, 20_000))
        assertEquals(35_000, meter.onScroll(PKG, 35_000))
    }

    @Test
    fun longerGapAddsNothingAndAMinuteResets() {
        val meter = ScrollMeter()
        meter.onScroll(PKG, 0)
        meter.onScroll(PKG, 10_000)

        assertEquals(10_000, meter.onScroll(PKG, 40_000))
        assertEquals(10_000, meter.onScroll(PKG, 55_001))
        assertEquals(10_000, meter.onScroll(PKG, 115_000))
        assertEquals(0, meter.onScroll(PKG, 175_000))
        assertEquals(5_000, meter.onScroll(PKG, 180_000))
    }

    @Test
    fun clockGoingBackwardsAddsNothingToScrolling() {
        val meter = ScrollMeter()
        meter.onScroll(PKG, 100_000)
        meter.onScroll(PKG, 110_000)

        assertEquals(10_000, meter.onScroll(PKG, 5_000))
        assertEquals(12_000, meter.onScroll(PKG, 7_000))
    }

    @Test
    fun scrollTotalsArePerAppAndResettable() {
        val meter = ScrollMeter()
        meter.onScroll(PKG, 0)
        meter.onScroll(PKG, 10_000)

        assertEquals(0, meter.onScroll(OTHER, 11_000))
        meter.reset(PKG)
        assertEquals(0, meter.onScroll(PKG, 12_000))
        assertEquals(2_000, meter.onScroll(OTHER, 13_000))
    }

    @Test
    fun gateAsksUntilContinued() {
        val gate = OpenGate()

        assertTrue(gate.onSeen(PKG, 0))
        assertTrue(gate.onSeen(PKG, 100))
        gate.onContinue(PKG)
        assertFalse(gate.onSeen(PKG, 200))
        assertTrue(gate.onSeen(OTHER, 300))
    }

    @Test
    fun gateAsksAgainFiveMinutesAfterLeaving() {
        val gate = OpenGate()
        gate.onSeen(PKG, 0)
        gate.onContinue(PKG)

        gate.onLeft(PKG, 1_000)
        assertFalse(gate.onSeen(PKG, 1_000 + 5 * MIN - 1_000))
        gate.onLeft(PKG, 10 * MIN)
        assertTrue(gate.onSeen(PKG, 15 * MIN))
        assertTrue(gate.onSeen(PKG, 15 * MIN + 1))
    }

    @Test
    fun repeatedLeftCallsDoNotPostponeTheGate() {
        val gate = OpenGate()
        gate.onSeen(PKG, 0)
        gate.onContinue(PKG)

        gate.onLeft(PKG, 0)
        gate.onLeft(PKG, 4 * MIN)
        assertTrue(gate.onSeen(PKG, 5 * MIN))
    }

    @Test
    fun gateDoesNotAskWhileTheAppStaysOpen() {
        val gate = OpenGate()
        gate.onSeen(PKG, 0)
        gate.onContinue(PKG)

        assertFalse(gate.onSeen(PKG, 10 * MIN))
    }

    @Test
    fun backIsThrottledThenGoesHome() {
        val throttle = BackThrottle()

        val steps = listOf(0L, 100, 700, 1400, 2100).map(throttle::next)

        assertEquals(listOf(BackStep.BACK, BackStep.WAIT, BackStep.BACK, BackStep.BACK, BackStep.HOME), steps)
    }

    @Test
    fun homeIsThrottledAndBackIsTriedAgainAfterIt() {
        val throttle = BackThrottle()
        listOf(0L, 700, 1400, 2100).forEach { throttle.next(it) }

        assertEquals(BackStep.WAIT, throttle.next(2200))
        assertEquals(BackStep.BACK, throttle.next(2800))
    }

    @Test
    fun slowRepeatsStillSendHome() {
        val throttle = BackThrottle()

        val steps = listOf(0L, 2_000, 4_000, 6_000).map(throttle::next)

        assertEquals(listOf(BackStep.BACK, BackStep.BACK, BackStep.BACK, BackStep.HOME), steps)
    }

    @Test
    fun thirtyIdleSecondsStartOver() {
        val throttle = BackThrottle()

        val steps = (0L..5).map { throttle.next(it * 30_000) }

        assertEquals(List(6) { BackStep.BACK }, steps)
    }

    @Test
    fun clearStartsOverButKeepsTheSpacing() {
        val throttle = BackThrottle()
        throttle.next(0)

        throttle.onClear() // at 100 ms

        assertEquals(BackStep.WAIT, throttle.next(200))
        val steps = listOf(700L, 1400, 2100, 2800).map(throttle::next)
        assertEquals(listOf(BackStep.BACK, BackStep.BACK, BackStep.BACK, BackStep.HOME), steps)
    }

    @Test
    fun clockGoingBackwardsDoesNotStallBack() {
        val throttle = BackThrottle()
        throttle.next(100_000)

        assertEquals(BackStep.BACK, throttle.next(1_000))
        assertEquals(BackStep.WAIT, throttle.next(1_100))
    }

    @Test
    fun pausesLeftCountsTodayOnly() {
        assertEquals(1, PauseState(day = 5, used = 2).left(today = 5, limit = 3))
        assertEquals(3, PauseState(day = 4, used = 2).left(today = 5, limit = 3))
        assertEquals(0, PauseState(day = 5, used = 3).left(today = 5, limit = 1))
    }

    @Test
    fun movingTheClockBackGivesNoNewPauses() {
        val used = PauseState(untilMs = 0, day = 100, used = 3)
        assertEquals(0, used.left(today = 99, limit = 3))
        assertNull(used.start(5, 1_000, today = 99, limit = 3))
    }

    @Test
    fun aPauseTakenAfterTheClockMovedBackStaysOnTheLaterDay() {
        val pause = PauseState(day = 100, used = 1).start(5, 1_000, today = 99, limit = 3)!!
        assertEquals(PauseState(1_000 + 5 * MIN, 100, 2), pause)
    }

    @Test
    fun aPauseWithMoreThanHalfAnHourLeftHasEnded() {
        val pause = PauseState(untilMs = 100 * MIN)
        assertTrue(pause.isActive(70 * MIN))
        assertFalse(pause.isActive(70 * MIN - 1))
    }
}
