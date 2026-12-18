package com.screenwrecker.app.core.sim

import com.screenwrecker.app.core.geometry.Geo
import com.screenwrecker.app.core.geometry.chance
import com.screenwrecker.app.core.geometry.range
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Birds (spec 007 US5.1): a little flock that flies in, eats termites, pecks the glass and leaves.
 * Plain Kotlin, units px and ms; unit tested on the JVM.
 */
enum class BirdState { ARRIVE, HUNT, PECK, LEAVE }

enum class BirdEvent { NONE, EAT, PECK, POOP, GONE }

class Bird(var x: Float, var y: Float, var tx: Float, var ty: Float, var stayMs: Float) {
    var vx = 0f
    var vy = 0f
    var state = BirdState.ARRIVE

    /** Time left in the current state (pecking, swallowing). */
    var timerMs = 0f
    var nextPeckMs = 0f

    /** Wing beat phase in turns; on the ground it stops. */
    var flap = 0f
    var grounded = false
    var facingRight = true

    /** ms since the last peck, for the head bob. */
    var peckAgeMs = 1000f

    var prey: Termite? = null

    /** The termite eaten in the last step that returned [BirdEvent.EAT]. */
    var eaten: Termite? = null
    var retargetMs = 0f
    var fleeing = false
}

object BirdBrain {

    /** A flock of [count] birds coming in from the nearer side edge toward (x, y). */
    fun flock(x: Float, y: Float, count: Int, width: Float, height: Float, dp: Float, rng: Random): List<Bird> {
        val fromLeft = x > width / 2f
        return List(count) { k ->
            val sx = if (fromLeft) -30f * dp - k * 26f * dp else width + 30f * dp + k * 26f * dp
            val sy = (y - rng.range(80f, 220f) * dp).coerceAtLeast(10f * dp)
            val a = rng.nextFloat() * Geo.TAU
            val d = rng.range(10f, 46f) * dp
            Bird(
                sx, sy,
                (x + cos(a) * d).coerceIn(20f * dp, width - 20f * dp),
                (y + sin(a) * d).coerceIn(30f * dp, height - 30f * dp),
                rng.range(STAY_MIN_MS, STAY_MAX_MS),
            ).also { it.facingRight = fromLeft }
        }
    }

    /** Scares birds within [radius] of (x, y): they fly away from it. */
    fun scare(birds: List<Bird>, x: Float, y: Float, radius: Float) {
        for (b in birds) {
            if (b.state != BirdState.LEAVE && Geo.dist(x, y, b.x, b.y) < radius) flee(b, x, y)
        }
    }

    private fun flee(b: Bird, fromX: Float, fromY: Float) {
        b.state = BirdState.LEAVE
        b.fleeing = true
        b.grounded = false
        b.prey = null
        val a = Geo.angle(fromX, fromY, b.x, b.y)
        b.tx = b.x + cos(a) * 4000f
        b.ty = b.y + min(sin(a), -0.4f) * 4000f
    }

    fun step(b: Bird, dtMs: Float, termites: List<Termite>, width: Float, height: Float, dp: Float, rng: Random): BirdEvent {
        val dt = dtMs / 1000f
        b.eaten = null
        b.peckAgeMs += dtMs
        b.stayMs -= dtMs
        if (b.state != BirdState.LEAVE && b.stayMs <= 0f) {
            b.state = BirdState.LEAVE
            b.grounded = false
            b.prey = null
            b.tx = if (b.x < width / 2f) -400f * dp else width + 400f * dp
            b.ty = -300f * dp
            return if (rng.chance(0.35f)) BirdEvent.POOP else BirdEvent.NONE
        }
        when (b.state) {
            BirdState.ARRIVE -> {
                if (termites.isNotEmpty()) {
                    b.state = BirdState.HUNT
                    b.retargetMs = 0f
                } else if (fly(b, b.tx, b.ty, FLY_DP * dp, dt, dp)) {
                    land(b, rng)
                }
            }
            BirdState.HUNT -> {
                b.retargetMs -= dtMs
                val prey = b.prey
                if (prey == null || prey !in termites || b.retargetMs <= 0f) {
                    b.prey = nearest(termites, b.x, b.y)
                    b.retargetMs = 300f
                }
                val p = b.prey
                if (p == null) {
                    // nothing left to eat: settle where it is
                    land(b, rng)
                } else {
                    b.grounded = false
                    fly(b, p.x, p.y - 4f * dp, HUNT_DP * dp, dt, dp)
                    if (Geo.dist(b.x, b.y, p.x, p.y - 4f * dp) < CATCH_DP * dp) {
                        b.eaten = p
                        b.prey = null
                        b.state = BirdState.PECK
                        b.grounded = true
                        b.vx = 0f; b.vy = 0f
                        b.timerMs = SWALLOW_MS
                        b.nextPeckMs = SWALLOW_MS + 1f
                        b.peckAgeMs = 0f
                        return BirdEvent.EAT
                    }
                }
            }
            BirdState.PECK -> {
                b.grounded = true
                b.timerMs -= dtMs
                b.nextPeckMs -= dtMs
                if (termites.isNotEmpty() && b.timerMs <= 0f) {
                    b.state = BirdState.HUNT
                    b.retargetMs = 0f
                    return BirdEvent.NONE
                }
                if (b.timerMs <= 0f) {
                    // hop over to a nearby spot, sometimes leaving a dropping behind
                    val a = rng.nextFloat() * Geo.TAU
                    val d = rng.range(30f, 90f) * dp
                    b.tx = (b.x + cos(a) * d).coerceIn(20f * dp, width - 20f * dp)
                    b.ty = (b.y + sin(a) * d).coerceIn(40f * dp, height - 40f * dp)
                    b.state = BirdState.ARRIVE
                    b.grounded = false
                    return if (rng.chance(POOP_CHANCE)) BirdEvent.POOP else BirdEvent.NONE
                }
                if (b.nextPeckMs <= 0f) {
                    b.nextPeckMs = rng.range(260f, 620f)
                    b.peckAgeMs = 0f
                    if (rng.chance(0.3f)) b.facingRight = !b.facingRight
                    return BirdEvent.PECK
                }
            }
            BirdState.LEAVE -> {
                b.grounded = false
                fly(b, b.tx, b.ty, (if (b.fleeing) FLEE_DP else FLY_DP) * dp, dt, dp)
                if (b.x < -80f * dp || b.x > width + 80f * dp || b.y < -80f * dp) return BirdEvent.GONE
            }
        }
        return BirdEvent.NONE
    }

    private fun land(b: Bird, rng: Random) {
        b.state = BirdState.PECK
        b.grounded = true
        b.vx = 0f
        b.vy = 0f
        b.timerMs = rng.range(1400f, 2800f)
        b.nextPeckMs = rng.range(150f, 400f)
    }

    /** Steers toward (x, y) at up to [speed] px/s. Returns true once there. */
    private fun fly(b: Bird, x: Float, y: Float, speed: Float, dt: Float, dp: Float): Boolean {
        val dx = x - b.x
        val dy = y - b.y
        val d = sqrt(dx * dx + dy * dy)
        if (d < 4f * dp) {
            b.x = x; b.y = y
            return true
        }
        // ease in near the target so the landing looks soft
        val want = min(speed, max(60f * dp, d * 4f))
        val k = min(1f, dt * 7f)
        b.vx += (dx / d * want - b.vx) * k
        b.vy += (dy / d * want - b.vy) * k
        b.x += b.vx * dt
        b.y += b.vy * dt
        if (kotlin.math.abs(b.vx) > 20f * dp) b.facingRight = b.vx > 0f
        b.flap = (b.flap + dt * FLAPS_PER_S) % 1f
        return false
    }

    private fun nearest(termites: List<Termite>, x: Float, y: Float): Termite? {
        var best: Termite? = null
        var bestD = Float.MAX_VALUE
        for (t in termites) {
            val d = Geo.dist(x, y, t.x, t.y)
            if (d < bestD) {
                bestD = d
                best = t
            }
        }
        return best
    }

    const val FLY_DP = 300f
    const val HUNT_DP = 340f
    const val FLEE_DP = 520f
    const val CATCH_DP = 9f
    const val SWALLOW_MS = 380f
    const val STAY_MIN_MS = 9000f
    const val STAY_MAX_MS = 13000f
    const val POOP_CHANCE = 0.22f
    const val FLAPS_PER_S = 7f
}
