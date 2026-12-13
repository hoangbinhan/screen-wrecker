package com.hoangbinhan.screenwrecker.core.sim

import com.hoangbinhan.screenwrecker.core.geometry.Geo
import com.hoangbinhan.screenwrecker.core.geometry.gauss
import com.hoangbinhan.screenwrecker.core.geometry.range
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** One termite of the swarm. Positions in px, times in ms. */
class Termite(
    var x: Float,
    var y: Float,
    var heading: Float,
    /** px per second */
    var speed: Float,
    var nextBiteMs: Float,
) {
    /** Walking phase for leg animation. */
    var phase = 0f
}

enum class TermiteEvent { NONE, BITE }

object TermiteBrain {

    fun spawnSwarm(cx: Float, cy: Float, count: Int, dp: Float, rng: Random): List<Termite> =
        List(count) {
            val a = rng.nextFloat() * Geo.TAU
            val d = rng.range(2f, 14f) * dp
            Termite(
                x = cx + cos(a) * d,
                y = cy + sin(a) * d,
                heading = a,
                speed = rng.range(38f, 75f) * dp,
                nextBiteMs = rng.range(500f, 1400f),
            )
        }

    /**
     * Advances one termite. It wanders with smooth random turns and steers back when it nears an
     * edge of the [width] x [height] area.
     */
    fun step(t: Termite, dtMs: Float, width: Float, height: Float, dp: Float, rng: Random): TermiteEvent {
        val dt = dtMs / 1000f
        t.heading += rng.gauss() * 2.2f * dt
        val margin = 24f * dp
        if (t.x < margin || t.x > width - margin || t.y < margin || t.y > height - margin) {
            val toCenter = atan2(height / 2f - t.y, width / 2f - t.x)
            t.heading = steer(t.heading, toCenter, 4f * dt)
        }
        t.x = (t.x + cos(t.heading) * t.speed * dt).coerceIn(0f, width)
        t.y = (t.y + sin(t.heading) * t.speed * dt).coerceIn(0f, height)
        t.phase += t.speed * dt * 0.25f
        t.nextBiteMs -= dtMs
        if (t.nextBiteMs <= 0f) {
            t.nextBiteMs = rng.range(700f, 1600f)
            return TermiteEvent.BITE
        }
        return TermiteEvent.NONE
    }

    /** Turns [from] toward [to] by at most [maxTurn] radians, taking the short way round. */
    fun steer(from: Float, to: Float, maxTurn: Float): Float {
        var d = (to - from) % Geo.TAU
        if (d > Math.PI) d -= Geo.TAU
        if (d < -Math.PI) d += Geo.TAU
        return from + d.coerceIn(-maxTurn, maxTurn)
    }

    /** Index of the termite nearest to (x, y) within [radius], or -1. */
    fun hitTest(termites: List<Termite>, x: Float, y: Float, radius: Float): Int {
        var best = -1
        var bestD = radius
        for (i in termites.indices) {
            val t = termites[i]
            val d = Geo.dist(x, y, t.x, t.y)
            if (d <= bestD) {
                bestD = d
                best = i
            }
        }
        return best
    }

    /** Indexes of every termite within [radius] of (x, y), highest index first (safe to remove in order). */
    fun hitAll(termites: List<Termite>, x: Float, y: Float, radius: Float): List<Int> {
        val out = ArrayList<Int>()
        for (i in termites.indices.reversed()) {
            val t = termites[i]
            if (Geo.dist(x, y, t.x, t.y) <= radius) out += i
        }
        return out
    }

    /** Indexes of every termite within [radius] of the segment (x0, y0)-(x1, y1), highest first. */
    fun hitSegment(termites: List<Termite>, x0: Float, y0: Float, x1: Float, y1: Float, radius: Float): List<Int> {
        val out = ArrayList<Int>()
        for (i in termites.indices.reversed()) {
            val t = termites[i]
            if (Geo.distToSegment(t.x, t.y, x0, y0, x1, y1) <= radius) out += i
        }
        return out
    }
}
