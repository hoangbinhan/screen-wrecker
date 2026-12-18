package com.screenwrecker.app.core.geometry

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

    /**
     * Spec 007: a hole punched through glass. Jagged and uneven, with a few deep notches and
     * sharp spikes, never a circle. [r] is the typical radius.
     */
    fun jaggedHole(cx: Float, cy: Float, r: Float, rng: Random): FloatArray {
        // Many small broken edges around a roughly round, slightly squashed opening, like real
        // glass hit from the front: a few short shard spikes and shallow notches, no big lobes.
        val pts = 26 + rng.nextInt(9)
        val out = FloatArray(pts * 2)
        val rot = rng.nextFloat() * Geo.TAU
        val sx = rng.range(0.9f, 1.1f)
        val sy = 2f - sx
        // a gentle low-frequency wobble so the outline is not a perfect oval
        val w1 = rng.range(0.04f, 0.09f)
        val p1 = rng.nextFloat() * Geo.TAU
        for (i in 0 until pts) {
            val a = rot + (i + rng.range(-0.25f, 0.25f)) * Geo.TAU / pts
            val f = when {
                rng.chance(0.12f) -> rng.range(1.1f, 1.24f) // shard spike
                rng.chance(0.12f) -> rng.range(0.76f, 0.86f) // notch
                i % 2 == 0 -> rng.range(0.95f, 1.04f)
                else -> rng.range(0.86f, 0.95f)
            } + w1 * sin(a * 2f + p1)
            out[i * 2] = cx + cos(a) * r * f * sx
            out[i * 2 + 1] = cy + sin(a) * r * f * sy
        }
        return out
    }

    /**
     * Spec 007: a monster bite. A wide oval taken out of the glass whose top and bottom edges are
     * rows of sharp tooth notches. [teeth] per jaw.
     */
    fun monsterBite(cx: Float, cy: Float, r: Float, teeth: Int, rng: Random): FloatArray {
        val n = teeth * 2
        val pts = ArrayList<Float>(n * 4 + 8)
        val rx = r * 1.3f
        val ry = r * 0.85f
        // upper jaw: from the left corner over the top to the right corner
        for (i in 0..n) {
            val a = Math.PI.toFloat() + i * Math.PI.toFloat() / n
            val f = if (i % 2 == 1) rng.range(0.72f, 0.82f) else rng.range(0.97f, 1.05f)
            pts += cx + cos(a) * rx * (if (i == 0 || i == n) 1f else f)
            pts += cy + sin(a) * ry * f
        }
        // lower jaw: back along the bottom
        for (i in 1 until n) {
            val a = i * Math.PI.toFloat() / n
            val f = if (i % 2 == 1) rng.range(0.72f, 0.82f) else rng.range(0.97f, 1.05f)
            pts += cx + cos(a) * rx * f
            pts += cy + sin(a) * ry * f
        }
        return pts.toFloatArray()
    }

    /** Spec 007: [arms] spiral cracks winding out from (cx, cy) to [r], as polylines. */
    fun spiral(cx: Float, cy: Float, r: Float, arms: Int, rng: Random): List<FloatArray> {
        val out = ArrayList<FloatArray>(arms)
        val rot = rng.nextFloat() * Geo.TAU
        for (k in 0 until arms) {
            val start = rot + k * Geo.TAU / arms
            val steps = 18
            val turn = rng.range(1.6f, 2.4f)
            val reach = r * rng.range(0.75f, 1.05f)
            val line = FloatArray((steps + 1) * 2)
            for (s in 0..steps) {
                val t = s.toFloat() / steps
                val rr = reach * (0.12f + 0.88f * t) + rng.range(-1.5f, 1.5f)
                val a = start + turn * t + rng.range(-0.05f, 0.05f)
                line[s * 2] = cx + cos(a) * rr
                line[s * 2 + 1] = cy + sin(a) * rr
            }
            out += line
        }
        return out
    }
}
