package com.hoangbinhan.screenwrecker.core.combo

/**
 * Counts hits that land within [windowMs] of each other (spec 001, User Story 3).
 */
class ComboTracker(private val windowMs: Long = 700) {
    private var count = 0
    private var lastHit = Long.MIN_VALUE

    /** Registers a hit and returns the combo count including it. */
    fun hit(nowMs: Long): Int {
        count = if (lastHit != Long.MIN_VALUE && nowMs - lastHit <= windowMs) count + 1 else 1
        lastHit = nowMs
        return count
    }

    /** The running combo, or 0 when it has expired. */
    fun current(nowMs: Long): Int =
        if (lastHit != Long.MIN_VALUE && nowMs - lastHit <= windowMs) count else 0

    fun reset() {
        count = 0
        lastHit = Long.MIN_VALUE
    }
}
