package com.hoangbinhan.screenwrecker.core.geometry

import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates a shattered-glass crack pattern: jagged radial spokes with forks, plus partial
 * concentric rings joining neighbouring spokes (the classic "spider web" impact).
 */
object CrackGenerator {

    data class Crack(
        val cx: Float,
        val cy: Float,
        val radius: Float,
        /** Radial spokes and their forks. */
        val spokes: List<FloatArray>,
        /** Ring segments joining neighbouring spokes. */
        val rings: List<FloatArray>,
    ) {
        val all: List<FloatArray> get() = spokes + rings
    }

    /**
     * @param spokes number of main spokes, or 0 to pick 6..10.
     * @param withRings whether to add the concentric web.
     */
    fun generate(
        cx: Float,
        cy: Float,
        radius: Float,
        rng: Random,
        spokes: Int = 0,
        withRings: Boolean = true,
    ): Crack {
        val n = if (spokes > 0) spokes else 6 + rng.nextInt(5)
        val mainSpokes = ArrayList<FloatArray>(n)
        val forks = ArrayList<FloatArray>()
        val baseRot = rng.nextFloat() * Geo.TAU

        for (i in 0 until n) {
            val a = baseRot + i * Geo.TAU / n + rng.range(-0.25f, 0.25f) * Geo.TAU / n
            val len = radius * rng.range(0.55f, 1.0f)
            val spoke = walk(cx, cy, a, len, radius / 7f, 0.32f, rng)
            mainSpokes += spoke
            // Forks branch off the middle part of a spoke.
            val pts = spoke.size / 2
            if (pts >= 4 && rng.chance(0.55f)) {
                val k = 1 + rng.nextInt(pts - 2)
                val fx = spoke[k * 2]
                val fy = spoke[k * 2 + 1]
                val side = if (rng.nextBoolean()) 1f else -1f
                val fa = a + side * rng.range(0.35f, 0.8f)
                forks += walk(fx, fy, fa, len * rng.range(0.25f, 0.45f), radius / 9f, 0.4f, rng)
            }
        }

        val rings = ArrayList<FloatArray>()
        if (withRings) {
            val ringFractions = if (rng.chance(0.6f)) floatArrayOf(0.28f, 0.58f) else floatArrayOf(0.4f)
            for (f in ringFractions) {
                for (i in 0 until n) {
                    if (!rng.chance(0.72f)) continue
                    val s0 = mainSpokes[i]
                    val s1 = mainSpokes[(i + 1) % n]
                    val p0 = pointAtFraction(s0, f) ?: continue
                    val p1 = pointAtFraction(s1, f) ?: continue
                    val mx = (p0[0] + p1[0]) / 2f
                    val my = (p0[1] + p1[1]) / 2f
                    // Push the middle outward a little and jitter it, so rings look hand-broken.
                    val ox = mx - cx
                    val oy = my - cy
                    val bulge = rng.range(1.02f, 1.12f)
                    rings += floatArrayOf(
                        p0[0], p0[1],
                        cx + ox * bulge + rng.range(-2f, 2f), cy + oy * bulge + rng.range(-2f, 2f),
                        p1[0], p1[1],
                    )
                }
            }
        }
        return Crack(cx, cy, radius, mainSpokes + forks, rings)
    }

    /** A jagged walk from (x, y) in direction [a] for [length], segment length ~[step]. */
    fun walk(x: Float, y: Float, a: Float, length: Float, step: Float, jitter: Float, rng: Random): FloatArray {
        val segs = maxOf(2, (length / maxOf(step, 1f)).toInt())
        val out = FloatArray((segs + 1) * 2)
        out[0] = x
        out[1] = y
        var cxp = x
        var cyp = y
        var dir = a
        val segLen = length / segs
        for (s in 1..segs) {
            // Keep the walk heading roughly outward: jitter around the original angle.
            dir = a + (dir - a) * 0.5f + rng.range(-jitter, jitter)
            val l = segLen * rng.range(0.7f, 1.3f)
            cxp += cos(dir) * l
            cyp += sin(dir) * l
            out[s * 2] = cxp
            out[s * 2 + 1] = cyp
        }
        return out
    }

    private fun pointAtFraction(line: FloatArray, f: Float): FloatArray? {
        val pts = line.size / 2
        if (pts < 2) return null
        val idx = ((pts - 1) * f).toInt().coerceIn(1, pts - 1)
        return floatArrayOf(line[idx * 2], line[idx * 2 + 1])
    }
}
