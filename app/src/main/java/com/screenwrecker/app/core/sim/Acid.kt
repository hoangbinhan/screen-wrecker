package com.screenwrecker.app.core.sim

import com.screenwrecker.app.core.geometry.range
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Acid (spec 007 US5.3): drops that run down the glass with a wobble, eating a trail, and slow to
 * a stop. Plain Kotlin, units px and ms; unit tested on the JVM.
 */
class AcidDrop(var x: Float, var y: Float, val runPx: Float, val speedPx: Float, val size: Float, val wobbleHz: Float) {
    var runLeft = runPx
    var phase = 0f
    var prevX = x
    var prevY = y

    /** Start x of the trail, so the wobble is measured from it. */
    val baseX = x

    /** 1 when it starts, 0 when it has stopped. */
    val strength: Float get() = (runLeft / runPx).coerceIn(0f, 1f)
}

object AcidFlow {

    fun spawn(x: Float, y: Float, dp: Float, rng: Random): AcidDrop =
        AcidDrop(
            x, y,
            runPx = rng.range(70f, 220f) * dp,
            speedPx = rng.range(90f, 150f) * dp,
            size = rng.range(3.2f, 5.2f) * dp,
            wobbleHz = rng.range(0.6f, 1.4f),
        ).also { it.phase = rng.nextFloat() * 6.28f }

    /**
     * Moves the drop down. Afterwards (prevX, prevY)-(x, y) is the bit of trail it just ate.
     * Returns false once it has stopped (the caller removes it).
     */
    fun step(d: AcidDrop, dtMs: Float, dp: Float, floorY: Float): Boolean {
        d.prevX = d.x
        d.prevY = d.y
        if (d.runLeft <= 0f) return false
        val dt = dtMs / 1000f
        // slows down as the acid is used up: a thinning trickle
        val v = d.speedPx * (0.25f + 0.75f * sqrt(d.strength))
        val dy = v * dt
        d.y += dy
        d.runLeft -= dy
        d.phase += dt * d.wobbleHz * 6.283f
        d.x = d.baseX + sin(d.phase) * 3.5f * dp + sin(d.phase * 2.3f) * 1.5f * dp
        if (d.y >= floorY) d.runLeft = 0f
        return d.runLeft > 0f
    }
}
