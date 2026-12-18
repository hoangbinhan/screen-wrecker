package com.screenwrecker.app.core.sim

import kotlin.math.min
import kotlin.math.sqrt

/**
 * Black hole (spec 007 US5.4): a vortex under the finger that grows while held, drags things in
 * on a spiral and swallows them at its edge. Plain Kotlin, units px and ms; unit tested.
 */
class Vortex(var x: Float, var y: Float) {
    /** 0..1, grows while the finger is held. */
    var strength = 0f
    var ageMs = 0f

    /** Spin of the drawing, in turns. */
    var spin = 0f
    var swallowed = 0
}

object VortexPhysics {
    const val GROW_MS = 2600f

    fun grow(v: Vortex, dtMs: Float) {
        v.ageMs += dtMs
        v.strength = min(1f, v.strength + dtMs / GROW_MS)
        v.spin = (v.spin + dtMs / 1000f * (0.6f + 1.6f * v.strength)) % 1f
    }

    /** Radius of the dark core (swallowing edge), px. */
    fun horizon(v: Vortex, dp: Float): Float = (10f + 22f * v.strength) * dp

    /** How far it pulls, px. */
    fun reach(v: Vortex, dp: Float): Float = (90f + 170f * v.strength) * dp

    /**
     * Pulls the point at (px, py) toward the centre on an inward spiral for [dtMs]. Writes the new
     * position into [out] and returns true when the point crossed the core and is swallowed.
     * Points out of reach are left where they are.
     */
    fun pull(v: Vortex, px: Float, py: Float, dtMs: Float, dp: Float, out: FloatArray): Boolean {
        val dx = v.x - px
        val dy = v.y - py
        val d = sqrt(dx * dx + dy * dy)
        out[0] = px
        out[1] = py
        val reach = reach(v, dp)
        if (d >= reach) return false
        if (d <= horizon(v, dp)) return true
        val dt = dtMs / 1000f
        val k = 1f - d / reach
        // faster the closer it gets, with a sideways swirl
        val inward = (80f + 900f * k * k) * dp * (0.4f + 0.6f * v.strength) * dt
        val side = inward * 0.9f
        val ux = dx / d
        val uy = dy / d
        val step = min(inward, d)
        out[0] = px + ux * step - uy * side
        out[1] = py + uy * step + ux * side
        val nd = sqrt((v.x - out[0]) * (v.x - out[0]) + (v.y - out[1]) * (v.y - out[1]))
        return nd <= horizon(v, dp)
    }
}
