package io.github.shanki200801.uncooked.service

import io.github.shanki200801.uncooked.core.Kind

/** Holds a Back back until the same kind of screen has lasted its confirmation time. */
class ConfirmStep {
    private var kind: Kind? = null
    private var dueMs = 0L
    private var asked = false

    /**
     * Runs one look at the screen. A look that does not ask for the Back being waited for ends the wait,
     * whether it ended early or found something else, so that a later screen gets its whole confirmation time.
     */
    fun look(block: () -> Unit) {
        asked = false
        block()
        if (!asked) cancel()
    }

    /** The milliseconds still to wait; 0 means act now. Asking again does not move the deadline. */
    fun remaining(kind: Kind, confirmMs: Long, nowMs: Long): Long {
        asked = true
        if (confirmMs <= 0) {
            cancel()
            return 0
        }
        if (this.kind != kind) {
            this.kind = kind
            dueMs = nowMs + confirmMs
        }
        val left = dueMs - nowMs
        if (left > 0) return left
        cancel()
        return 0
    }

    fun cancel() {
        kind = null
    }
}

/** Spaces out taps, and gives up after three that did not leave the screen. */
class TapLimit {
    private var taps = 0
    private var lastMs: Long? = null

    /** True once no more taps will be allowed before [reset]. */
    val isSpent: Boolean get() = taps >= MAX_TAPS

    fun allow(nowMs: Long): Boolean {
        val last = lastMs
        if (isSpent || last != null && nowMs - last < SPACING_MS) return false
        taps++
        lastMs = nowMs
        return true
    }

    /** True once the last tap allowed has had its time and the screen still asks for another. */
    fun hasFailed(nowMs: Long): Boolean {
        val last = lastMs
        return isSpent && last != null && nowMs - last >= SPACING_MS
    }

    fun reset() {
        taps = 0
    }

    private companion object {
        const val MAX_TAPS = 3
        const val SPACING_MS = 700L
    }
}

/** Tells a new block from more events about the one already counted. */
class OncePerAppearance {
    private val lastSeenMs = mutableMapOf<Any, Long>()

    fun isNew(key: Any, nowMs: Long): Boolean {
        val last = lastSeenMs.put(key, nowMs)
        return last == null || nowMs - last >= SAME_MS
    }

    private companion object {
        const val SAME_MS = 2_000L
    }
}
