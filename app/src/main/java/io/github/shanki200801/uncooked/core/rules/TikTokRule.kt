package io.github.shanki200801.uncooked.core.rules

import io.github.shanki200801.uncooked.core.AppConfig
import io.github.shanki200801.uncooked.core.AppRule
import io.github.shanki200801.uncooked.core.Kind
import io.github.shanki200801.uncooked.core.Screen
import io.github.shanki200801.uncooked.core.Verdict

/** TikTok is covered rather than left, so only its player is hidden. */
object TikTokRule : AppRule {
    // Player id adapted from Scrolless (BlockableApp.kt).
    override fun evaluate(s: Screen, c: AppConfig): Verdict {
        if (!c.shorts) return Verdict.None
        val player = s.byId("player_view").firstOrNull { s.isAtLeast(it, 90, 60) } ?: return Verdict.None
        return s.showingBox(player)?.let { s.cover(it, Kind.SHORTS) } ?: Verdict.None
    }
}
