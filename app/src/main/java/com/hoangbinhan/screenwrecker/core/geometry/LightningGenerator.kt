package com.hoangbinhan.screenwrecker.core.geometry

import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Fractal lightning by midpoint displacement, with a few side branches. */
object LightningGenerator {

    data class Bolt(val main: FloatArray, val branches: List<FloatArray>)

    /** Returns 2^depth + 1 points from (sx, sy) to (ex, ey). */
    fun line(sx: Float, sy: Float, ex: Float, ey: Float, depth: Int, roughness: Float, rng: Random): FloatArray {
        val count = (1 shl depth) + 1
        val xs = FloatArray(count)
        val ys = FloatArray(count)
        xs[0] = sx; ys[0] = sy
        xs[count - 1] = ex; ys[count - 1] = ey
        var step = count - 1
        var offset = Geo.dist(sx, sy, ex, ey) * roughness
        while (step > 1) {
            val half = step / 2
            var i = half
            while (i < count) {
                val ax = xs[i - half]; val ay = ys[i - half]
                val bx = xs[i + half]; val by = ys[i + half]
                // Displace perpendicular to the segment.
                val dx = bx - ax
                val dy = by - ay
                val len = maxOf(Geo.dist(ax, ay, bx, by), 0.001f)
                val px = -dy / len
                val py = dx / len
                val d = rng.range(-offset, offset)
                xs[i] = (ax + bx) / 2f + px * d
                ys[i] = (ay + by) / 2f + py * d
                i += step
            }
            offset *= 0.5f
            step = half
        }
        val out = FloatArray(count * 2)
        for (i in 0 until count) {
            out[i * 2] = xs[i]
            out[i * 2 + 1] = ys[i]
        }
        return out
    }

    fun generate(sx: Float, sy: Float, ex: Float, ey: Float, rng: Random, depth: Int = 7): Bolt {
        val main = line(sx, sy, ex, ey, depth, 0.22f, rng)
        val total = Geo.dist(sx, sy, ex, ey)
        val pts = main.size / 2
        val branches = ArrayList<FloatArray>()
        val n = 2 + rng.nextInt(3)
        repeat(n) {
            val k = (pts * rng.range(0.15f, 0.75f)).toInt().coerceIn(1, pts - 2)
            val bx = main[k * 2]
            val by = main[k * 2 + 1]
            val mainDir = Geo.angle(sx, sy, ex, ey)
            val side = if (rng.nextBoolean()) 1f else -1f
            val a = mainDir + side * rng.range(0.35f, 0.9f)
            val len = total * rng.range(0.12f, 0.3f)
            branches += line(bx, by, bx + cos(a) * len, by + sin(a) * len, depth - 2, 0.3f, rng)
        }
        return Bolt(main, branches)
    }
}
