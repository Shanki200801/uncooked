package io.github.shanki200801.uncooked.data

import io.github.shanki200801.uncooked.data.UsageType.DROP
import io.github.shanki200801.uncooked.data.UsageType.PAUSED
import io.github.shanki200801.uncooked.data.UsageType.RESUMED
import io.github.shanki200801.uncooked.data.UsageType.SCREEN_OFF
import io.github.shanki200801.uncooked.data.UsageType.STOPPED
import org.junit.Assert.assertEquals
import org.junit.Test

private const val DAY = 86_400_000L

class UsageReaderTest {
    private val days = listOf(10 * DAY, 11 * DAY)

    private fun event(at: Long, type: UsageType, pkg: String = "a", activity: String = "Main") =
        UsageEvent(pkg, activity, at, type)

    private fun bucket(vararg events: UsageEvent, now: Long = 11 * DAY + 5_000) =
        foregroundByDay(events.toList(), days, now)

    @Test fun aSessionAcrossMidnightIsSplit() {
        val result = bucket(event(11 * DAY - 2_000, RESUMED), event(11 * DAY + 3_000, PAUSED))
        assertEquals(listOf(mapOf("a" to 2_000L), mapOf("a" to 3_000L)), result)
    }

    @Test fun aSessionStillOpenIsCountedToNow() {
        val result = bucket(event(11 * DAY + 1_000, RESUMED))
        assertEquals(listOf(emptyMap(), mapOf("a" to 4_000L)), result)
    }

    @Test fun timeBeforeTheFirstDayIsLeftOut() {
        val result = bucket(event(10 * DAY - 5_000, RESUMED), event(10 * DAY + 1_000, PAUSED))
        assertEquals(mapOf("a" to 1_000L), result[0])
    }

    @Test fun movingBetweenScreensOfAnAppIsOneSession() {
        val result = bucket(
            event(10 * DAY, RESUMED, activity = "One"),
            event(10 * DAY + 1_000, RESUMED, activity = "Two"),
            event(10 * DAY + 1_500, PAUSED, activity = "One"),
            event(10 * DAY + 3_000, PAUSED, activity = "Two"),
        )
        assertEquals(mapOf("a" to 3_000L), result[0])
    }

    @Test fun aPauseWithNoStartCountsNothing() {
        assertEquals(listOf(emptyMap<String, Long>(), emptyMap()), bucket(event(10 * DAY + 1_000, PAUSED)))
    }

    @Test fun theScreenGoingOffEndsEverySession() {
        val result = bucket(
            event(10 * DAY, RESUMED),
            event(10 * DAY, RESUMED, pkg = "b"),
            event(10 * DAY + 2_000, SCREEN_OFF, pkg = "android"),
        )
        assertEquals(mapOf("a" to 2_000L, "b" to 2_000L), result[0])
        assertEquals(emptyMap<String, Long>(), result[1])
    }

    @Test fun aSessionCutOffByARestartIsNotCounted() {
        val result = bucket(event(10 * DAY, RESUMED), event(10 * DAY + 9_000, DROP, pkg = "android"))
        assertEquals(emptyMap<String, Long>(), result[0])
    }

    @Test fun anAppThatDiesInFrontStopsCounting() {
        val result = bucket(event(10 * DAY, RESUMED), event(10 * DAY + 2_000, STOPPED))
        assertEquals(mapOf("a" to 2_000L), result[0])
        assertEquals(emptyMap<String, Long>(), result[1])
    }

    @Test fun theStopAfterAPauseEndsNothingNew() {
        // A second screen of the same class opens before the first has stopped.
        val result = bucket(
            event(10 * DAY, RESUMED),
            event(10 * DAY + 1_000, PAUSED),
            event(10 * DAY + 1_000, RESUMED),
            event(10 * DAY + 1_500, STOPPED),
            event(10 * DAY + 4_000, PAUSED),
        )
        assertEquals(mapOf("a" to 4_000L), result[0])
    }
}
