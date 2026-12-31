package io.github.shanki200801.uncooked.core

/** The apps with built-in detection, and the websites that stand for them. */
enum class Guarded(val pkg: String, val hosts: List<String>, val shortPaths: List<String>) {
    INSTAGRAM("com.instagram.android", listOf("instagram.com"), listOf("/reels", "/reel")),
    YOUTUBE("com.google.android.youtube", listOf("youtube.com", "youtu.be"), listOf("/shorts")),
    REDDIT("com.reddit.frontpage", listOf("reddit.com", "redd.it"), emptyList()),
    TIKTOK("com.zhiliaoapp.musically", listOf("tiktok.com"), emptyList()),
    FACEBOOK("com.facebook.katana", listOf("facebook.com"), listOf("/reel", "/reels", "/watch")),
    SNAPCHAT("com.snapchat.android", listOf("snapchat.com"), listOf("/spotlight")),
}

enum class FeedMode { OFF, COVER, OPEN_DMS }

enum class SiteMode { OFF, SHORTS, ALL }

enum class ScrollMode(val minutes: Int?) { OFF(null), GENTLE(10), BALANCED(5), STRICT(2), CUSTOM(null) }

/** [days] are 1 = Monday to 7 = Sunday; the times are minutes after midnight. */
data class BreakRange(val days: Set<Int>, val startMin: Int, val endMin: Int)

data class AppConfig(
    val pkg: String,
    val shorts: Boolean,
    val hideHomeReels: Boolean,
    val feed: FeedMode,
    val allowDmReels: Boolean,
    val stories: Boolean,
    val comments: Boolean,
    val explore: Boolean,
    val fullBlock: Boolean,
    val mindfulOpen: Boolean,
    val scroll: ScrollMode,
    val customScrollMin: Int,
    val site: SiteMode,
    val breaks: List<BreakRange>,
)

data class Config(
    val apps: Map<String, AppConfig>,
    val mindfulSeconds: Int = 10,
    val popupSeconds: Int = 60,
    val popupMessage: String = "",
    val pausesPerDay: Int = 3,
    val lockHash: String? = null,
    val tile: TileAction = TileAction.SWITCH_OFF,
)

fun defaultAppConfig(pkg: String): AppConfig {
    val instagram = pkg == Guarded.INSTAGRAM.pkg
    return AppConfig(
        pkg = pkg,
        shorts = Guarded.entries.any { it.pkg == pkg },
        hideHomeReels = instagram,
        feed = FeedMode.OFF,
        allowDmReels = instagram,
        stories = false,
        comments = false,
        explore = false,
        fullBlock = false,
        mindfulOpen = false,
        scroll = ScrollMode.OFF,
        customScrollMin = 5,
        site = SiteMode.OFF,
        breaks = emptyList(),
    )
}

/** What can be switched on for an app, in the order of the cards in its settings. */
enum class Feature { SHORTS, HOME_REELS, FEED, STORIES, COMMENTS, EXPLORE, MINDFUL, SCROLL, WEBSITE, FULL_BLOCK }

fun AppConfig.features(): List<Feature> = Feature.entries.filter {
    when (it) {
        Feature.SHORTS -> shorts
        Feature.HOME_REELS -> hideHomeReels
        Feature.FEED -> feed != FeedMode.OFF
        Feature.STORIES -> stories
        Feature.COMMENTS -> comments
        Feature.EXPLORE -> explore
        Feature.MINDFUL -> mindfulOpen
        Feature.SCROLL -> scroll != ScrollMode.OFF
        Feature.WEBSITE -> site != SiteMode.OFF
        Feature.FULL_BLOCK -> fullBlock
    }
}

/** Adds the defaults for every supported app the config does not mention. */
fun Config.withDefaults(): Config =
    copy(apps = Guarded.entries.associate { it.pkg to defaultAppConfig(it.pkg) } + apps)
