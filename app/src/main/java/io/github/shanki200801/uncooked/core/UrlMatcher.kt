package io.github.shanki200801.uncooked.core

/** Anchored at the start: a `://` further on belongs to the path or query. */
private val SCHEME = Regex("^([A-Za-z][A-Za-z0-9+.-]*)://")

/**
 * The guarded site that a browser's address bar shows and that its app's settings block, or null.
 * A [focused] bar holds what the user is typing, not the page, so it never matches.
 */
fun matchUrl(barText: String, focused: Boolean, apps: Collection<AppConfig>): Guarded? {
    if (focused) return null
    val text = barText.trim()
    if (text.any { it.isWhitespace() }) return null // a search, not an address

    val prefix = SCHEME.find(text)
    val scheme = prefix?.groupValues?.get(1)
    if (scheme != null && !scheme.equals("http", true) && !scheme.equals("https", true)) return null
    val address = text.substring(prefix?.value?.length ?: 0)

    // Browsers read a backslash as a slash, and only what follows the last @ is the host.
    val authority = address.takeWhile { it !in "/\\?#" }
    val host = authority.substringAfterLast('@').substringBefore(':').removeSuffix(".").lowercase()
    val site = Guarded.entries.firstOrNull { g -> g.hosts.any { host == it || host.endsWith(".$it") } } ?: return null

    val path = address.substring(authority.length).takeWhile { it != '?' && it != '#' }
    return when (apps.firstOrNull { it.pkg == site.pkg }?.site) {
        SiteMode.ALL -> site
        SiteMode.SHORTS -> site.takeIf { isShortVideo(it, path) }
        SiteMode.OFF, null -> null
    }
}

private fun isShortVideo(site: Guarded, path: String): Boolean {
    fun under(prefix: String) = path == prefix || path.startsWith("$prefix/")
    // All of TikTok is short video, apart from its messages.
    return if (site == Guarded.TIKTOK) !under("/messages") else site.shortPaths.any(::under)
}
