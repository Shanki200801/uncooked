package io.github.shanki200801.uncooked.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConfigJsonTest {
    private val instagram = Guarded.INSTAGRAM.pkg
    private val youtube = Guarded.YOUTUBE.pkg
    private val empty = Config(emptyMap())

    @Test
    fun roundTripKeepsEveryNonDefaultValue() {
        val config = Config(
            apps = mapOf(
                instagram to AppConfig(
                    pkg = instagram, shorts = false, hideHomeReels = false, feed = FeedMode.OPEN_DMS,
                    allowDmReels = false, stories = true, comments = true, explore = true,
                    fullBlock = true, mindfulOpen = true, scroll = ScrollMode.CUSTOM, customScrollMin = 42,
                    site = SiteMode.ALL,
                    breaks = listOf(BreakRange(setOf(1, 7), 1320, 360), BreakRange(setOf(3), 0, 0)),
                ),
                youtube to AppConfig(
                    pkg = youtube, shorts = false, hideHomeReels = true, feed = FeedMode.COVER,
                    allowDmReels = true, stories = true, comments = true, explore = true,
                    fullBlock = true, mindfulOpen = true, scroll = ScrollMode.STRICT, customScrollMin = 1,
                    site = SiteMode.SHORTS, breaks = emptyList(),
                ),
            ),
            mindfulSeconds = 30,
            popupSeconds = 120,
            popupMessage = "Go \"outside\"\nnow",
            pausesPerDay = 7,
            lockHash = "c2FsdA==:aGFzaA==",
            tile = TileAction.PAUSE_15,
        )

        assertEquals(config, ConfigJson.decode(ConfigJson.encode(config)))
    }

    @Test
    fun unknownKeysAreIgnored() {
        val json = """{"future":1,"popupSeconds":90,"apps":{"$instagram":{"future":[],"stories":true}}}"""

        assertEquals(
            Config(mapOf(instagram to defaultAppConfig(instagram).copy(stories = true)), popupSeconds = 90),
            ConfigJson.decode(json),
        )
    }

    @Test
    fun missingKeysGiveDefaults() {
        assertEquals(empty, ConfigJson.decode("{}"))
        assertEquals(
            Config(mapOf(instagram to defaultAppConfig(instagram), youtube to defaultAppConfig(youtube))),
            ConfigJson.decode("""{"apps":{"$instagram":{},"$youtube":{}}}"""),
        )
    }

    @Test
    fun unknownEnumNameGivesTheDefault() {
        val json = """{"apps":{"$instagram":{"feed":"SHRED","scroll":"","site":7}}}"""

        assertEquals(defaultAppConfig(instagram), ConfigJson.decode(json).apps[instagram])
    }

    @Test
    fun corruptJsonGivesTheDefaultConfig() {
        for (bad in listOf("", "not json", """{"apps":""", "[1,2]")) {
            assertEquals(bad, empty, ConfigJson.decode(bad))
        }
    }

    @Test
    fun numbersBelowRangeAreClamped() {
        val c = ConfigJson.decode(
            """{"mindfulSeconds":0,"popupSeconds":-1,"pausesPerDay":-5,"apps":{"$instagram":{"customScrollMin":0}}}""",
        )

        assertEquals(listOf(3, 5, 0, 1), listOf(c.mindfulSeconds, c.popupSeconds, c.pausesPerDay, c.apps.getValue(instagram).customScrollMin))
    }

    @Test
    fun numbersAboveRangeAreClamped() {
        val c = ConfigJson.decode(
            """{"mindfulSeconds":61,"popupSeconds":301,"pausesPerDay":11,"apps":{"$instagram":{"customScrollMin":61}}}""",
        )

        assertEquals(listOf(60, 300, 10, 60), listOf(c.mindfulSeconds, c.popupSeconds, c.pausesPerDay, c.apps.getValue(instagram).customScrollMin))
    }

    @Test
    fun instagramDefaultsBlockShortsHideHomeReelsAndAllowDmReels() {
        assertEquals(
            AppConfig(
                pkg = instagram, shorts = true, hideHomeReels = true, feed = FeedMode.OFF,
                allowDmReels = true, stories = false, comments = false, explore = false,
                fullBlock = false, mindfulOpen = false, scroll = ScrollMode.OFF, customScrollMin = 5,
                site = SiteMode.OFF, breaks = emptyList(),
            ),
            defaultAppConfig(instagram),
        )
    }

    @Test
    fun everyOtherSupportedAppDefaultsToShortsOnly() {
        for (app in Guarded.entries - Guarded.INSTAGRAM) {
            val c = defaultAppConfig(app.pkg)
            assertEquals(app.name, listOf(true, false, false), listOf(c.shorts, c.hideHomeReels, c.allowDmReels))
        }
    }

    @Test
    fun unsupportedPackageHasShortsOff() {
        assertEquals(false, defaultAppConfig("com.example.game").shorts)
    }

    @Test
    fun nullLockHashMeansNoPassword() {
        assertNull(ConfigJson.decode("""{"lockHash":null}""").lockHash)
    }

    @Test
    fun invalidBreakRangesAreDropped() {
        val bad = listOf(
            """{"days":[1],"endMin":60}""",
            """{"days":[1],"startMin":60}""",
            """{"days":[1],"startMin":-1,"endMin":60}""",
            """{"days":[1],"startMin":0,"endMin":1440}""",
            """{"days":[1],"startMin":"x","endMin":60}""",
            """{"startMin":0,"endMin":60}""",
            """{"days":[],"startMin":0,"endMin":60}""",
            """{"days":[0],"startMin":0,"endMin":60}""",
            """{"days":[1,8],"startMin":0,"endMin":60}""",
        )
        val good = """{"days":[1,7],"startMin":0,"endMin":1439}"""
        val json = """{"apps":{"a.b":{"breaks":[${(bad + good).joinToString(",")}]}}}"""

        assertEquals(listOf(BreakRange(setOf(1, 7), 0, 1439)), ConfigJson.decode(json).apps.getValue("a.b").breaks)
    }
}
