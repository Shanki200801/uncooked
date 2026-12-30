package io.github.shanki200801.uncooked.service

import io.github.shanki200801.uncooked.core.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfirmStepTest {
    private val step = ConfirmStep()

    @Test
    fun actsAfterTheDelayWithoutBeingPostponed() {
        assertEquals(400L, step.remaining(Kind.SHORTS, 400, 1_000))
        assertEquals(250L, step.remaining(Kind.SHORTS, 400, 1_150))
        assertEquals(0L, step.remaining(Kind.SHORTS, 400, 1_400))
    }

    @Test
    fun cancelStartsAgain() {
        step.remaining(Kind.SHORTS, 400, 1_000)
        step.cancel()
        assertEquals(400L, step.remaining(Kind.SHORTS, 400, 1_500))
    }

    @Test
    fun anotherKindStartsAgain() {
        step.remaining(Kind.SHORTS, 400, 1_000)
        assertEquals(400L, step.remaining(Kind.STORIES, 400, 1_500))
    }

    @Test
    fun actingEndsTheWait() {
        step.remaining(Kind.SHORTS, 400, 1_000)
        step.remaining(Kind.SHORTS, 400, 1_400)
        assertEquals(400L, step.remaining(Kind.SHORTS, 400, 1_500))
    }

    @Test
    fun noDelayActsAtOnce() {
        assertEquals(0L, step.remaining(Kind.SHORTS, 0, 1_000))
    }
}

class ConfirmLookTest {
    private val confirm = ConfirmStep()
    private var left = -1L

    private fun backLook(now: Long) = confirm.look { left = confirm.remaining(Kind.SHORTS, 400, now) }

    @Test
    fun looksThatKeepAskingCountDown() {
        backLook(1000)
        backLook(1300)

        assertEquals(100, left)
    }

    /** As a look that ends early does, or one that finds nothing in front. */
    @Test
    fun aLookThatDoesNotAskStartsTheWaitOver() {
        backLook(1000)
        confirm.look { }
        backLook(5000)

        assertEquals(400, left)
    }
}

class TapLimitTest {
    private val limit = TapLimit()

    @Test
    fun tapsAreSpaced() {
        assertTrue(limit.allow(1_000))
        assertFalse(limit.allow(1_699))
        assertTrue(limit.allow(1_700))
    }

    @Test
    fun stopsAfterThreeUntilReset() {
        assertTrue(limit.allow(1_000))
        assertTrue(limit.allow(2_000))
        assertTrue(limit.allow(3_000))
        assertFalse(limit.allow(60_000))
        limit.reset()
        assertTrue(limit.allow(61_000))
    }

    @Test
    fun onlyThreeTapsSpendIt() {
        limit.allow(1_000)
        limit.allow(1_100)
        assertFalse(limit.isSpent)
        limit.allow(2_000)
        limit.allow(3_000)
        assertTrue(limit.isSpent)
    }

    @Test
    fun theLastTapHasFailedOnlyOnceItHadItsTime() {
        limit.allow(1_000)
        limit.allow(2_000)
        assertFalse(limit.hasFailed(9_000))
        limit.allow(3_000)
        assertFalse(limit.hasFailed(3_699))
        assertTrue(limit.hasFailed(3_700))
        limit.reset()
        assertFalse(limit.hasFailed(9_000))
    }

    @Test
    fun resetKeepsTheSpacing() {
        limit.allow(1_000)
        limit.reset()
        assertFalse(limit.allow(1_100))
    }
}

class OncePerAppearanceTest {
    private val once = OncePerAppearance()

    @Test
    fun repeatsWithinTwoSecondsCountOnce() {
        assertTrue(once.isNew(Kind.SHORTS, 1_000))
        assertFalse(once.isNew(Kind.SHORTS, 2_500))
        assertFalse(once.isNew(Kind.SHORTS, 4_000))
        assertTrue(once.isNew(Kind.SHORTS, 6_000))
    }

    @Test
    fun kindsAreCountedApart() {
        assertTrue(once.isNew(Kind.SHORTS, 1_000))
        assertTrue(once.isNew(Kind.FEED, 1_100))
    }
}
