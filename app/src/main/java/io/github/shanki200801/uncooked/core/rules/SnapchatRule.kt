package io.github.shanki200801.uncooked.core.rules

import io.github.shanki200801.uncooked.core.AppConfig
import io.github.shanki200801.uncooked.core.AppRule
import io.github.shanki200801.uncooked.core.Kind
import io.github.shanki200801.uncooked.core.Screen
import io.github.shanki200801.uncooked.core.Verdict

object SnapchatRule : AppRule {
    // Spotlight id adapted from Scrolless (BlockableApp.kt).
    override fun evaluate(s: Screen, c: AppConfig): Verdict =
        if (c.shorts && s.anyShowing("spotlight_container")) Verdict.Back(Kind.SHORTS) else Verdict.None
}
