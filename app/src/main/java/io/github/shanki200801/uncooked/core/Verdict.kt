package io.github.shanki200801.uncooked.core

enum class Kind { SHORTS, STORIES, COMMENTS, FEED, EXPLORE, HOME_REELS }

/** What to do about the screen that is showing. */
sealed interface Verdict {
    data object None : Verdict
    /** With [confirmMs] above 0, act only if the screen still gives Back after that long. */
    data class Back(val kind: Kind, val confirmMs: Long = 0) : Verdict
    data class Cover(val box: Box, val kind: Kind) : Verdict
    /**
     * Tap [node]; a tap counts as one block of [kind]. With [orBack], press Back instead when the tap is
     * refused or taps do not leave the screen.
     */
    data class Tap(val node: UiNode, val kind: Kind = Kind.FEED, val orBack: Boolean = false) : Verdict
}

fun interface AppRule {
    fun evaluate(s: Screen, c: AppConfig): Verdict
}
