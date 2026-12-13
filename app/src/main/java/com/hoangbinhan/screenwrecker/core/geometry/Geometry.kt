package com.hoangbinhan.screenwrecker.core.geometry

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure geometry helpers. A polyline is a FloatArray of x,y pairs: [x0, y0, x1, y1, ...].
 * No Android types here so everything is unit-testable on the JVM (constitution principle V).
 */
object Geo {
    const val TAU = (Math.PI * 2).toFloat()

    fun dist(x0: Float, y0: Float, x1: Float, y1: Float): Float = hypot(x1 - x0, y1 - y0)

    fun angle(x0: Float, y0: Float, x1: Float, y1: Float): Float = atan2(y1 - y0, x1 - x0)

    fun polar(cx: Float, cy: Float, r: Float, a: Float, out: FloatArray, index: Int) {
        out[index] = cx + cos(a) * r
        out[index + 1] = cy + sin(a) * r
    }

    fun pointCount(line: FloatArray): Int = line.size / 2

    /** Largest distance from (cx, cy) to any point of the polylines. */
    fun maxReach(lines: List<FloatArray>, cx: Float, cy: Float): Float {
        var m = 0f
        for (l in lines) {
            var i = 0
            while (i < l.size) {
                val d = dist(cx, cy, l[i], l[i + 1])
                if (d > m) m = d
                i += 2
            }
        }
        return m
    }
}

/** Random helpers on top of kotlin.random so generators stay deterministic for a given seed. */
fun Random.range(min: Float, max: Float): Float = min + nextFloat() * (max - min)

fun Random.chance(p: Float): Boolean = nextFloat() < p

/** Approximate gaussian (sum of uniforms), mean 0, sd ~1. */
fun Random.gauss(): Float {
    var s = 0f
    repeat(6) { s += nextFloat() }
    return (s - 3f) * 1.41f
}
