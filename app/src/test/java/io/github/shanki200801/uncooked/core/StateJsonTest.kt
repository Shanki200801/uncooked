package io.github.shanki200801.uncooked.core

import org.junit.Assert.assertEquals
import org.junit.Test

class StateJsonTest {
    @Test
    fun statsRoundTrip() {
        val book = StatsBook(
            firstDay = 20_000,
            days = mapOf(
                20_000L to DayStats(mapOf("com.instagram.android" to 3, "com.reddit.frontpage" to 1), 2, 1, true),
                20_001L to DayStats(),
            ),
        )

        assertEquals(book, StatsJson.decode(StatsJson.encode(book)))
    }

    @Test
    fun pauseRoundTrip() {
        val pause = PauseState(untilMs = 1_800_000_000_000, day = 20_000, used = 2)

        assertEquals(pause, PauseJson.decode(PauseJson.encode(pause)))
    }

    @Test
    fun corruptJsonGivesEmptyValues() {
        for (bad in listOf("", "not json", "[1]")) {
            assertEquals(bad, StatsBook(0, emptyMap()), StatsJson.decode(bad))
            assertEquals(bad, PauseState(), PauseJson.decode(bad))
        }
    }

    @Test
    fun dayWithUnreadableNumberIsSkipped() {
        val json = """{"firstDay":5,"days":{"x":{},"6":{"resisted":1}}}"""

        assertEquals(StatsBook(5, mapOf(6L to DayStats(resisted = 1))), StatsJson.decode(json))
    }
}
