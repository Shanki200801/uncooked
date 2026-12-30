package io.github.shanki200801.uncooked.core.rules

import io.github.shanki200801.uncooked.core.AppConfig
import io.github.shanki200801.uncooked.core.AppRule
import io.github.shanki200801.uncooked.core.Kind
import io.github.shanki200801.uncooked.core.Screen
import io.github.shanki200801.uncooked.core.Verdict

object RedditRule : AppRule {
    override fun evaluate(s: Screen, c: AppConfig): Verdict {
        if (!c.shorts) return Verdict.None
        val root = s.root() ?: return Verdict.None
        val walker = Walker()
        // Everything around the video pager is at least as high as it is.
        val pager = walker.find(root, expand = { s.isAtLeast(it, 0, 75) }) { s.isVideoPager(it, walker) }
        return if (pager != null) Verdict.Back(Kind.SHORTS) else Verdict.None
    }
}
