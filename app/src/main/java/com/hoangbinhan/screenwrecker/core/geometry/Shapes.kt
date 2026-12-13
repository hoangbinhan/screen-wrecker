package com.hoangbinhan.screenwrecker.core.geometry

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/** Irregular shapes for saw cuts, termite bites and splats. */
object Shapes {

    /**
     * Zigzag along a segment: alternating perpendicular offsets of up to [amp], one tooth every
     * [step]. Always includes both end points.
     */
    fun sawCut(x0: Float, y0: Float, x1: Float, y1: Float, step: Float, amp: Float, rng: Random): FloatArray {
        val len = Geo.dist(x0, y0, x1, y1)
        val teeth = max(1, (len / max(step, 1f)).toInt())
        val out = FloatArray((teeth + 1) * 2)
        val dx = (x1 - x0) / teeth
        val dy = (y1 - y0) / teeth
        val nx = if (len > 0f) -(y1 - y0) / len else 0f
        val ny = if (len > 0f) (x1 - x0) / len else 0f
        for (i in 0..teeth) {
            val sign = if (i % 2 == 0) 1f else -1f
            val o = if (i == 0 || i == teeth) 0f else sign * amp * rng.range(0.4f, 1f)
            out[i * 2] = x0 + dx * i + nx * o
            out[i * 2 + 1] = y0 + dy * i + ny * o
        }
        return out
    }

    /** Closed blob outline around (cx, cy): [points] vertices at radius r * [minF..maxF]. */
    fun blob(cx: Float, cy: Float, r: Float, points: Int, minF: Float, maxF: Float, rng: Random): FloatArray {
        val out = FloatArray(points * 2)
        val rot = rng.nextFloat() * Geo.TAU
        for (i in 0 until points) {
            val a = rot + i * Geo.TAU / points
            val rr = r * rng.range(minF, maxF)
            out[i * 2] = cx + cos(a) * rr
            out[i * 2 + 1] = cy + sin(a) * rr
        }
        return out
    }

    /** Termite bite: a nibbled, mostly round hole. */
    fun bite(cx: Float, cy: Float, r: Float, rng: Random): FloatArray = blob(cx, cy, r, 14, 0.65f, 1.1f, rng)

    data class Splat(val outline: FloatArray, val droplets: List<FloatArray>) // droplet = [x, y, radius]

    fun splat(cx: Float, cy: Float, r: Float, rng: Random): Splat {
        val pts = 20
        val outline = FloatArray(pts * 2)
        val rot = rng.nextFloat() * Geo.TAU
        for (i in 0 until pts) {
            val a = rot + i * Geo.TAU / pts
            // Mostly round with occasional long splash spikes.
            val rr = if (rng.chance(0.2f)) r * rng.range(1.3f, 1.8f) else r * rng.range(0.7f, 1.05f)
            outline[i * 2] = cx + cos(a) * rr
            outline[i * 2 + 1] = cy + sin(a) * rr
        }
        val drops = ArrayList<FloatArray>()
        repeat(5 + rng.nextInt(5)) {
            val a = rng.nextFloat() * Geo.TAU
            val d = r * rng.range(1.4f, 2.4f)
            drops += floatArrayOf(cx + cos(a) * d, cy + sin(a) * d, r * rng.range(0.08f, 0.22f))
        }
        return Splat(outline, drops)
    }
}
