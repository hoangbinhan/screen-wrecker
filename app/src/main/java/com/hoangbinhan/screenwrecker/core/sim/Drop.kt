package com.hoangbinhan.screenwrecker.core.sim

import kotlin.math.abs

/**
 * Something dropped onto the glass from above (spec 005 bomb). [heightPx] is how high it is above
 * its resting point, [speed] its vertical speed in px/s (positive = rising).
 */
class Drop(var heightPx: Float) {
    var speed = 0f
    var bounces = 0
    var resting = false

    /** 0..1, how squashed the object is right after a landing; fades quickly. */
    var squash = 0f
}

object DropPhysics {
    const val GRAVITY_DP = 2600f
    const val RESTITUTION = 0.45f
    const val MAX_BOUNCES = 3

    /**
     * Advances [d] by [dtS] seconds. Returns the impact speed in dp/s when it hits the glass in
     * this step (0 otherwise), so the caller can play a thud scaled by it.
     */
    fun step(d: Drop, dtS: Float, dp: Float): Float {
        d.squash = (d.squash - dtS * 7f).coerceAtLeast(0f)
        if (d.resting) return 0f
        d.speed -= GRAVITY_DP * dp * dtS
        d.heightPx += d.speed * dtS
        if (d.heightPx > 0f) return 0f
        val impact = abs(d.speed) / dp
        d.heightPx = 0f
        d.bounces++
        d.squash = (impact / 900f).coerceIn(0.15f, 1f)
        if (d.bounces >= MAX_BOUNCES || impact * RESTITUTION < 60f) {
            d.speed = 0f
            d.resting = true
        } else {
            d.speed = abs(d.speed) * RESTITUTION
        }
        return impact
    }
}

/**
 * Which way a held tool faces (spec 005 US6). It keeps its side while the finger moves and flips
 * only when its body would reach a side edge.
 *
 * [faceRight] false: the tool points up-left and its body lies to the right of the finger.
 * [reach] is how far the body extends sideways from the finger, in px.
 */
object HeldFacing {
    fun update(faceRight: Boolean, x: Float, reach: Float, width: Float, margin: Float): Boolean {
        val fitsLeftward = x - reach >= margin // body to the left of the finger fits
        val fitsRightward = x + reach <= width - margin // body to the right fits
        return if (faceRight) {
            if (fitsLeftward) true else if (fitsRightward) false else x >= width / 2f
        } else {
            if (fitsRightward) false else if (fitsLeftward) true else x >= width / 2f
        }
    }
}
