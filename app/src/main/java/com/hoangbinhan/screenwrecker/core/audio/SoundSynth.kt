package com.hoangbinhan.screenwrecker.core.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Every sound in the app is synthesized here from oscillators, filtered noise and envelopes.
 * No recorded or third-party audio is used (constitution principle II). Output is mono float
 * samples in [-1, 1] at [SAMPLE_RATE]; [WavWriter] turns them into WAV files for SoundPool.
 */
object SoundSynth {
    const val SAMPLE_RATE = 22050

    /** All sound effects. [loop] sounds are built to repeat without a click. */
    enum class Sfx(val loop: Boolean) {
        HAMMER(false),
        GUNSHOT(false),
        SHELL(false),
        FLAME_LOOP(true),
        TICK(false),
        EXPLOSION(false),
        THUNDER(false),
        LASER_LOOP(true),
        CHAINSAW_LOOP(true),
        CHEW(false),
        SQUISH(false),
        SWARM(false),
        WHOOSH(false),
        CLICK(false),
        WATER_LOOP(true),
        FIZZ(false),
    }

    fun render(sfx: Sfx): FloatArray {
        val rng = Random(sfx.ordinal * 7919 + 17)
        val raw = when (sfx) {
            Sfx.HAMMER -> hammer(rng)
            Sfx.GUNSHOT -> gunshot(rng)
            Sfx.SHELL -> shell(rng)
            Sfx.FLAME_LOOP -> flameLoop(rng)
            Sfx.TICK -> tick()
            Sfx.EXPLOSION -> explosion(rng)
            Sfx.THUNDER -> thunder(rng)
            Sfx.LASER_LOOP -> laserLoop()
            Sfx.CHAINSAW_LOOP -> chainsawLoop(rng)
            Sfx.CHEW -> chew(rng)
            Sfx.SQUISH -> squish(rng)
            Sfx.SWARM -> swarm(rng)
            Sfx.WHOOSH -> whoosh(rng)
            Sfx.CLICK -> click()
            Sfx.WATER_LOOP -> waterLoop(rng)
            Sfx.FIZZ -> fizz(rng)
        }
        return normalize(raw, 0.89f)
    }

    // ---- building blocks -------------------------------------------------------------------

    private fun buf(seconds: Float) = FloatArray((seconds * SAMPLE_RATE).toInt())

    private fun t(i: Int) = i.toFloat() / SAMPLE_RATE

    private fun noise(rng: Random) = rng.nextFloat() * 2f - 1f

    /** One-pole low-pass coefficient for cutoff [hz]. */
    private fun lpCoef(hz: Float) = 1f - exp(-2f * PI.toFloat() * hz / SAMPLE_RATE)

    private fun decay(time: Float, tau: Float) = exp(-time / tau)

    private fun attack(time: Float, ms: Float) = min(1f, time * 1000f / ms)

    /** Blends the tail into the head so a looping sample has no seam. */
    private fun makeLoopable(x: FloatArray, fadeSamples: Int): FloatArray {
        val n = x.size - fadeSamples
        val out = FloatArray(n)
        for (i in 0 until n) out[i] = x[i]
        for (i in 0 until fadeSamples) {
            val w = i.toFloat() / fadeSamples
            out[i] = x[i] * w + x[n + i] * (1f - w)
        }
        return out
    }

    fun normalize(x: FloatArray, peak: Float): FloatArray {
        var m = 0f
        for (v in x) m = maxOf(m, abs(v))
        if (m < 1e-6f) return x
        val g = peak / m
        for (i in x.indices) x[i] = (x[i] * g).coerceIn(-1f, 1f)
        return x
    }

    // ---- recipes ---------------------------------------------------------------------------

    /** Pressurised spray: band-limited hiss with small gurgling bubbles. Loopable. */
    private fun waterLoop(rng: Random): FloatArray {
        val x = buf(1.3f)
        var hi = 0f
        var lo = 0f
        val aHi = lpCoef(7000f)
        val aLo = lpCoef(700f)
        val bubbles = List(26) { floatArrayOf(rng.nextFloat() * 1.2f, 280f + rng.nextFloat() * 520f) }
        for (i in x.indices) {
            val tt = t(i)
            val n = noise(rng)
            hi += aHi * (n - hi)
            lo += aLo * (n - lo)
            val hiss = (hi - lo) * (0.85f + 0.15f * sin(2f * PI.toFloat() * 5f * tt))
            var gurgle = 0f
            for (b in bubbles) {
                val st = tt - b[0]
                if (st > 0f && st < 0.06f) {
                    // rising pitch blip, like a bubble
                    gurgle += sin(2f * PI.toFloat() * b[1] * (1f + st * 8f) * st) * decay(st, 0.015f) * 0.35f
                }
            }
            x[i] = hiss * 1.6f + gurgle
        }
        return makeLoopable(x, SAMPLE_RATE / 10)
    }

    /** A fuse put out by water: bright hiss that dies away, with a few crackles. */
    private fun fizz(rng: Random): FloatArray {
        val x = buf(0.6f)
        var lo = 0f
        val aLo = lpCoef(1800f)
        for (i in x.indices) {
            val tt = t(i)
            val n = noise(rng)
            lo += aLo * (n - lo)
            val hiss = (n - lo) * decay(tt, 0.18f) * attack(tt, 4f)
            val crackle = if (rng.nextFloat() < 0.002f) noise(rng) * 2f * decay(tt, 0.2f) else 0f
            x[i] = hiss + crackle
        }
        return x
    }

    /** Low thud (falling sine) + crunch noise + a few glassy pings. */
    private fun hammer(rng: Random): FloatArray {
        val x = buf(0.7f)
        var phase = 0f
        var lp = 0f
        val a = lpCoef(1800f)
        val pings = List(5) { floatArrayOf(rng.nextFloat() * 3500f + 2500f, rng.nextFloat() * 0.06f) }
        for (i in x.indices) {
            val tt = t(i)
            val f = 45f + 90f * decay(tt, 0.05f)
            phase += 2f * PI.toFloat() * f / SAMPLE_RATE
            val thud = sin(phase) * decay(tt, 0.16f) * attack(tt, 2f)
            lp += a * (noise(rng) - lp)
            val crunch = lp * decay(tt, 0.045f) * 1.4f
            var glass = 0f
            for (p in pings) {
                val st = tt - p[1]
                if (st > 0f) glass += sin(2f * PI.toFloat() * p[0] * st) * decay(st, 0.09f) * 0.12f
            }
            x[i] = thud + crunch + glass
        }
        return x
    }

    /** Sharp noise crack + low punch. */
    private fun gunshot(rng: Random): FloatArray {
        val x = buf(0.32f)
        var lp = 0f
        val a = lpCoef(4200f)
        for (i in x.indices) {
            val tt = t(i)
            lp += a * (noise(rng) - lp)
            val crack = lp * decay(tt, 0.028f) * attack(tt, 0.6f)
            val punch = sin(2f * PI.toFloat() * 85f * tt) * decay(tt, 0.06f) * 0.8f
            val tail = noise(rng) * decay(tt, 0.11f) * 0.12f
            x[i] = crack + punch + tail
        }
        return x
    }

    /** Small brass clink: inharmonic partials. */
    private fun shell(rng: Random): FloatArray {
        val x = buf(0.25f)
        val partials = floatArrayOf(3150f, 4720f, 6130f, 8010f)
        for (i in x.indices) {
            val tt = t(i)
            var s = 0f
            for ((k, f) in partials.withIndex()) s += sin(2f * PI.toFloat() * f * tt) * decay(tt, 0.07f / (k + 1)) / (k + 1)
            x[i] = s + noise(rng) * decay(tt, 0.004f) * 0.3f
        }
        return x
    }

    /** Roaring low noise with random crackle pops. Loopable. */
    private fun flameLoop(rng: Random): FloatArray {
        val x = buf(1.6f)
        var lp1 = 0f
        var lp2 = 0f
        val a1 = lpCoef(600f)
        val a2 = lpCoef(2500f)
        var pop = 0f
        for (i in x.indices) {
            lp1 += a1 * (noise(rng) - lp1)
            lp2 += a2 * (noise(rng) - lp2)
            if (rng.nextFloat() < 0.0012f) pop = rng.nextFloat() * 0.9f + 0.3f
            pop *= 0.992f
            x[i] = lp1 * 2.2f + lp2 * 0.25f + noise(rng) * pop * 0.6f
        }
        return makeLoopable(x, SAMPLE_RATE / 10)
    }

    private fun tick(): FloatArray {
        val x = buf(0.05f)
        for (i in x.indices) {
            val tt = t(i)
            x[i] = sin(2f * PI.toFloat() * 1900f * tt) * decay(tt, 0.008f)
        }
        return x
    }

    /** Long boom: low-passed noise with falling cutoff + sub rumble. */
    private fun explosion(rng: Random): FloatArray {
        val x = buf(1.8f)
        var lp = 0f
        var lp2 = 0f
        for (i in x.indices) {
            val tt = t(i)
            val cutoff = 120f + 3800f * decay(tt, 0.12f)
            val a = lpCoef(cutoff)
            lp += a * (noise(rng) - lp)
            lp2 += a * (lp - lp2)
            val body = lp2 * 3.2f * decay(tt, 0.55f) * attack(tt, 3f)
            val sub = sin(2f * PI.toFloat() * (38f + 30f * decay(tt, 0.2f)) * tt) * decay(tt, 0.5f) * 0.8f
            x[i] = body + sub
        }
        return x
    }

    /** Lightning: a bright crack then rolling rumble. */
    private fun thunder(rng: Random): FloatArray {
        val x = buf(1.2f)
        var lp = 0f
        val a = lpCoef(300f)
        for (i in x.indices) {
            val tt = t(i)
            val crack = noise(rng) * decay(tt, 0.03f) * 0.9f
            lp += a * (noise(rng) - lp)
            val roll = 1f + 0.5f * sin(2f * PI.toFloat() * 5f * tt)
            val rumble = lp * 4f * decay(tt, 0.4f) * roll * attack(tt, 40f)
            x[i] = crack + rumble
        }
        return x
    }

    /**
     * Humming beam. Every component completes whole cycles in 1 s, so the loop is seamless
     * without a crossfade.
     */
    private fun laserLoop(): FloatArray {
        val x = buf(1f)
        for (i in x.indices) {
            val tt = i.toDouble() / SAMPLE_RATE
            // Phase of a 660 Hz tone wobbling +-18 Hz at 7 Hz, integrated exactly (no float drift).
            val phase = 2.0 * PI * 660.0 * tt - (18.0 / 7.0) * cos(2.0 * PI * 7.0 * tt)
            x[i] = (sin(phase) * 0.6 + sin(2.0 * phase) * 0.25 + sin(2.0 * PI * 110.0 * tt) * 0.25).toFloat()
        }
        return x
    }

    /** Two-stroke engine: buzzy saw wave with throttle wobble and chain noise. Loopable. */
    private fun chainsawLoop(rng: Random): FloatArray {
        val x = buf(1.1f)
        var phase = 0f
        var lp = 0f
        val a = lpCoef(3000f)
        for (i in x.indices) {
            val tt = t(i)
            val f = 92f + 6f * sin(2f * PI.toFloat() * 9f * tt)
            phase += f / SAMPLE_RATE
            val saw = (phase % 1f) * 2f - 1f
            val am = 0.75f + 0.25f * sin(2f * PI.toFloat() * 23f * tt)
            lp += a * (noise(rng) - lp)
            x[i] = saw * am * 0.8f + lp * 0.5f
        }
        return makeLoopable(x, SAMPLE_RATE / 10)
    }

    /** Tiny crunch for a termite bite. */
    private fun chew(rng: Random): FloatArray {
        val x = buf(0.09f)
        for (i in x.indices) {
            val tt = t(i)
            val gate = if ((i / 300) % 2 == 0) 1f else 0.2f
            x[i] = noise(rng) * gate * decay(tt, 0.03f)
        }
        return x
    }

    /** Wet squash: falling tone + filtered noise. */
    private fun squish(rng: Random): FloatArray {
        val x = buf(0.3f)
        var phase = 0f
        var lp = 0f
        val a = lpCoef(900f)
        for (i in x.indices) {
            val tt = t(i)
            val f = 120f + 260f * decay(tt, 0.05f)
            phase += 2f * PI.toFloat() * f / SAMPLE_RATE
            lp += a * (noise(rng) - lp)
            x[i] = (sin(phase) * 0.6f + lp * 2f) * decay(tt, 0.09f) * attack(tt, 4f)
        }
        return x
    }

    /** Skittering swarm released. */
    private fun swarm(rng: Random): FloatArray {
        val x = buf(0.6f)
        var lp = 0f
        val a = lpCoef(5000f)
        for (i in x.indices) {
            val tt = t(i)
            lp += a * (noise(rng) - lp)
            val flutter = if (rng.nextFloat() < 0.15f) 1f else 0.15f
            x[i] = lp * flutter * decay(tt, 0.25f) * attack(tt, 20f)
        }
        return x
    }

    /** Sweep of air for Clean. */
    private fun whoosh(rng: Random): FloatArray {
        val x = buf(0.55f)
        var lp = 0f
        for (i in x.indices) {
            val tt = t(i)
            val p = tt / 0.55f
            val a = lpCoef(400f + 4000f * p)
            lp += a * (noise(rng) - lp)
            val env = sin(PI.toFloat() * p)
            x[i] = lp * env
        }
        return x
    }

    private fun click(): FloatArray {
        val x = buf(0.03f)
        for (i in x.indices) {
            val tt = t(i)
            x[i] = sin(2f * PI.toFloat() * 3000f * tt) * decay(tt, 0.004f)
        }
        return x
    }
}
