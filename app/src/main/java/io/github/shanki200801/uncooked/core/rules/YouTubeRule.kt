package io.github.shanki200801.uncooked.core.rules

import io.github.shanki200801.uncooked.core.AppConfig
import io.github.shanki200801.uncooked.core.AppRule
import io.github.shanki200801.uncooked.core.Kind
import io.github.shanki200801.uncooked.core.Screen
import io.github.shanki200801.uncooked.core.Verdict

object YouTubeRule : AppRule {
    // Player ids adapted from Scrolless (BlockableApp.kt) and curbox (ReelAppConfig.kt).
    override fun evaluate(s: Screen, c: AppConfig): Verdict {
        if (!c.shorts) return Verdict.None
        val playing = listOf("reel_player_page_container", "reel_recycler")
            .any { id -> s.byId(id).any { s.isAtLeast(it, 90, 70) } }
        return if (playing) Verdict.Back(Kind.SHORTS) else Verdict.None
    }
}
