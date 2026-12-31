package io.github.shanki200801.uncooked.core

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** An unreadable string parses as an empty object, so every value falls back to its default. */
internal fun parseObject(s: String): JSONObject =
    try {
        JSONObject(s)
    } catch (e: JSONException) {
        JSONObject()
    }

object ConfigJson {
    private val MINUTES = 0 until 24 * 60

    fun encode(c: Config): String {
        val apps = JSONObject()
        c.apps.forEach { (pkg, app) -> apps.put(pkg, encodeApp(app)) }
        return JSONObject()
            .put("apps", apps)
            .put("mindfulSeconds", c.mindfulSeconds)
            .put("popupSeconds", c.popupSeconds)
            .put("popupMessage", c.popupMessage)
            .put("pausesPerDay", c.pausesPerDay)
            .put("lockHash", c.lockHash) // a null value leaves the key out
            .put("tile", c.tile.name)
            .toString()
    }

    fun decode(s: String): Config {
        val o = parseObject(s)
        val d = Config(emptyMap())
        val apps = o.optJSONObject("apps") ?: JSONObject()
        return Config(
            apps = apps.keys().asSequence()
                .mapNotNull { pkg -> apps.optJSONObject(pkg)?.let { pkg to decodeApp(pkg, it) } }
                .toMap(),
            mindfulSeconds = o.optInt("mindfulSeconds", d.mindfulSeconds).coerceIn(3, 60),
            popupSeconds = o.optInt("popupSeconds", d.popupSeconds).coerceIn(5, 300),
            popupMessage = o.optString("popupMessage", d.popupMessage),
            pausesPerDay = o.optInt("pausesPerDay", d.pausesPerDay).coerceIn(0, 10),
            lockHash = if (o.isNull("lockHash")) null else o.optString("lockHash"),
            tile = o.optEnum("tile", d.tile),
        )
    }

    private fun encodeApp(a: AppConfig): JSONObject = JSONObject()
        .put("shorts", a.shorts)
        .put("hideHomeReels", a.hideHomeReels)
        .put("feed", a.feed.name)
        .put("allowDmReels", a.allowDmReels)
        .put("stories", a.stories)
        .put("comments", a.comments)
        .put("explore", a.explore)
        .put("fullBlock", a.fullBlock)
        .put("mindfulOpen", a.mindfulOpen)
        .put("scroll", a.scroll.name)
        .put("customScrollMin", a.customScrollMin)
        .put("site", a.site.name)
        .put("breaks", JSONArray(a.breaks.map(::encodeBreak)))

    private fun decodeApp(pkg: String, o: JSONObject): AppConfig {
        val d = defaultAppConfig(pkg)
        val breaks = o.optJSONArray("breaks") ?: JSONArray()
        return AppConfig(
            pkg = pkg,
            shorts = o.optBoolean("shorts", d.shorts),
            hideHomeReels = o.optBoolean("hideHomeReels", d.hideHomeReels),
            feed = o.optEnum("feed", d.feed),
            allowDmReels = o.optBoolean("allowDmReels", d.allowDmReels),
            stories = o.optBoolean("stories", d.stories),
            comments = o.optBoolean("comments", d.comments),
            explore = o.optBoolean("explore", d.explore),
            fullBlock = o.optBoolean("fullBlock", d.fullBlock),
            mindfulOpen = o.optBoolean("mindfulOpen", d.mindfulOpen),
            scroll = o.optEnum("scroll", d.scroll),
            customScrollMin = o.optInt("customScrollMin", d.customScrollMin).coerceIn(1, 60),
            site = o.optEnum("site", d.site),
            breaks = (0 until breaks.length()).mapNotNull { breaks.optJSONObject(it)?.let(::decodeBreak) },
        )
    }

    private fun encodeBreak(b: BreakRange): JSONObject = JSONObject()
        .put("days", JSONArray(b.days))
        .put("startMin", b.startMin)
        .put("endMin", b.endMin)

    /** Null for a range that could never have been saved. */
    private fun decodeBreak(o: JSONObject): BreakRange? {
        val days = o.optJSONArray("days") ?: return null
        val range = BreakRange(
            days = (0 until days.length()).map { days.optInt(it) }.toSet(),
            startMin = o.optInt("startMin", -1),
            endMin = o.optInt("endMin", -1),
        )
        val valid = range.days.isNotEmpty() && range.days.all { it in 1..7 } &&
            range.startMin in MINUTES && range.endMin in MINUTES
        return range.takeIf { valid }
    }

    private inline fun <reified E : Enum<E>> JSONObject.optEnum(key: String, fallback: E): E {
        val name = optString(key)
        return enumValues<E>().firstOrNull { it.name == name } ?: fallback
    }
}
