package com.screenwrecker.app.core.audio

import com.screenwrecker.app.core.geometry.range
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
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
        SHOTGUN(false),
        PUMP(false),
        ROCKET(false),
        METEOR(false),
        PAINT_LOOP(true),
        SPLAT(false),
        FREEZE_LOOP(true),
        ICE(false),
        CLAW(false),
        GROWL(false),

        // spec 005 (added at the end so the sounds above keep their random seeds)
        RUMBLE(false),
        THUD(false),
        POP(false),

        // spec 007
        CRACKLE_LOOP(true),
        CHIRP(false),
        PECK(false),
        CHOMP(false),
        ACID_LOOP(true),
        VORTEX_LOOP(true),
        COLLAPSE(false),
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
            Sfx.SHOTGUN -> shotgun(rng)
            Sfx.PUMP -> pump(rng)
            Sfx.ROCKET -> rocket(rng)
            Sfx.METEOR -> meteor(rng)
            Sfx.PAINT_LOOP -> paintLoop(rng)
            Sfx.SPLAT -> splat(rng)
            Sfx.FREEZE_LOOP -> freezeLoop(rng)
            Sfx.ICE -> ice(rng)
            Sfx.CLAW -> claw(rng)
            Sfx.GROWL -> growl(rng)
            Sfx.RUMBLE -> rumble(rng)
            Sfx.THUD -> thud(rng)
            Sfx.POP -> pop(rng)
            Sfx.CRACKLE_LOOP -> crackleLoop(rng)
            Sfx.CHIRP -> chirp(rng)
            Sfx.PECK -> peck(rng)
            Sfx.CHOMP -> chomp(rng)
            Sfx.ACID_LOOP -> acidLoop(rng)
            Sfx.VORTEX_LOOP -> vortexLoop(rng)
            Sfx.COLLAPSE -> collapse(rng)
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

    // ---- spec 004 recipes ---------------------------------------------------------------------

    private val tau = 2f * PI.toFloat()

    /** Big, wide blast: heavier and longer than the machine gun. */
    private fun shotgun(rng: Random): FloatArray {
        val x = buf(0.7f)
        var lp = 0f
        var lp2 = 0f
        for (i in x.indices) {
            val tt = t(i)
            val a = lpCoef(600f + 5200f * decay(tt, 0.03f))
            lp += a * (noise(rng) - lp)
            lp2 += lpCoef(250f) * (noise(rng) - lp2)
            val crack = lp * 1.6f * decay(tt, 0.05f) * attack(tt, 0.5f)
            val boom = sin(tau * (55f + 50f * decay(tt, 0.04f)) * tt) * decay(tt, 0.12f) * 0.9f
            val tail = lp2 * 2.5f * decay(tt, 0.22f)
            x[i] = crack + boom + tail
        }
        return x
    }

    /** Pump action: two short mechanical clacks. */
    private fun pump(rng: Random): FloatArray {
        val x = buf(0.32f)
        val hits = floatArrayOf(0.0f, 0.17f)
        var bp = 0f
        for (i in x.indices) {
            val tt = t(i)
            var s = 0f
            for ((k, h) in hits.withIndex()) {
                val st = tt - h
                if (st >= 0f) {
                    s += (noise(rng) * 0.6f + sin(tau * (k * 300f + 900f) * st) * 0.5f) * decay(st, 0.012f)
                    s += sin(tau * 2400f * st) * decay(st, 0.02f) * 0.25f
                }
            }
            bp += lpCoef(5000f) * (s - bp)
            x[i] = bp
        }
        return x
    }

    /** Rocket launch: ignition pop, then a roaring whoosh that moves away. */
    private fun rocket(rng: Random): FloatArray {
        val x = buf(0.6f)
        var lp = 0f
        for (i in x.indices) {
            val tt = t(i)
            val pop = sin(tau * 110f * tt) * decay(tt, 0.03f) * 0.8f
            lp += lpCoef(900f + 2500f * (1f - decay(tt, 0.12f))) * (noise(rng) - lp)
            val env = attack(tt, 25f) * decay(tt, 0.3f)
            x[i] = pop + lp * 2.4f * env
        }
        return x
    }

    /** Meteor coming in: a descending fiery roar. */
    private fun meteor(rng: Random): FloatArray {
        val x = buf(0.75f)
        var lp = 0f
        var crackle = 0f
        for (i in x.indices) {
            val tt = t(i)
            val p = tt / 0.75f
            lp += lpCoef(2600f - 2000f * p) * (noise(rng) - lp)
            if (rng.nextFloat() < 0.003f) crackle = rng.nextFloat()
            crackle *= 0.985f
            val env = (0.2f + p) * (1f - decay(0.75f - tt, 0.02f))
            x[i] = (lp * 2.5f + noise(rng) * crackle * 0.4f) * env
        }
        return x
    }

    /** Aerosol paint: hissy spray with a soft rattle. Loopable. */
    private fun paintLoop(rng: Random): FloatArray {
        val x = buf(1.2f)
        var hi = 0f
        var lo = 0f
        for (i in x.indices) {
            val tt = t(i)
            val n = noise(rng)
            hi += lpCoef(9000f) * (n - hi)
            lo += lpCoef(2200f) * (n - lo)
            val rattle = sin(tau * 9f * tt) * 0.08f
            x[i] = (hi - lo) * (1.3f + rattle)
        }
        return makeLoopable(x, SAMPLE_RATE / 10)
    }

    /** Wet paint splat. */
    private fun splat(rng: Random): FloatArray {
        val x = buf(0.25f)
        var lp = 0f
        for (i in x.indices) {
            val tt = t(i)
            lp += lpCoef(1400f) * (noise(rng) - lp)
            x[i] = (lp * 2.2f + sin(tau * (200f + 300f * decay(tt, 0.02f)) * tt) * 0.4f) * decay(tt, 0.05f) * attack(tt, 1f)
        }
        return x
    }

    /** Freeze ray: icy hiss with a shimmering high chord. Loopable (whole cycles per second). */
    private fun freezeLoop(rng: Random): FloatArray {
        val x = buf(1f)
        var hi = 0f
        var lo = 0f
        for (i in x.indices) {
            val tt = i.toDouble() / SAMPLE_RATE
            val n = noise(rng)
            hi += lpCoef(8000f) * (n - hi)
            lo += lpCoef(3000f) * (n - lo)
            val shimmer = (kotlin.math.sin(2 * PI * 1760 * tt) + kotlin.math.sin(2 * PI * 2217 * tt) * 0.7 +
                kotlin.math.sin(2 * PI * 2637 * tt) * 0.5).toFloat() * (0.5f + 0.5f * kotlin.math.sin(2 * PI * 6 * tt).toFloat())
            x[i] = (hi - lo) * 0.9f + shimmer * 0.12f
        }
        return makeLoopable(x, SAMPLE_RATE / 10)
    }

    /** Ice cracking and shattering. */
    private fun ice(rng: Random): FloatArray {
        val x = buf(0.45f)
        val pings = List(7) { floatArrayOf(rng.nextFloat() * 0.25f, 2500f + rng.nextFloat() * 4500f) }
        for (i in x.indices) {
            val tt = t(i)
            var s = noise(rng) * decay(tt, 0.02f) * 0.8f
            for (p in pings) {
                val st = tt - p[0]
                if (st >= 0f) s += sin(tau * p[1] * st) * decay(st, 0.05f) * 0.3f
            }
            x[i] = s
        }
        return x
    }

    /** Claws dragged across glass: three quick scraping strokes. */
    private fun claw(rng: Random): FloatArray {
        val x = buf(0.4f)
        var bp = 0f
        var lo = 0f
        for (i in x.indices) {
            val tt = t(i)
            val n = noise(rng)
            bp += lpCoef(6000f) * (n - bp)
            lo += lpCoef(1500f) * (n - lo)
            var env = 0f
            for (k in 0..2) {
                val st = tt - k * 0.03f
                if (st >= 0f) env += attack(st, 3f) * decay(st, 0.09f)
            }
            val squeal = sin(tau * (3200f - 900f * tt) * tt) * 0.15f
            x[i] = ((bp - lo) * 1.8f + squeal) * env
        }
        return x
    }

    /** Low monster growl: rough saw wave with fast tremolo. */
    private fun growl(rng: Random): FloatArray {
        val x = buf(0.7f)
        var phase = 0f
        var lp = 0f
        for (i in x.indices) {
            val tt = t(i)
            val f = 75f + 15f * sin(tau * 3f * tt) + noise(rng) * 4f
            phase = (phase + f / SAMPLE_RATE) % 1f
            val saw = phase * 2f - 1f
            lp += lpCoef(700f) * (saw - lp)
            val trem = 0.6f + 0.4f * sin(tau * 28f * tt)
            val env = attack(tt, 60f) * decay(tt, 0.35f)
            x[i] = (lp * 1.5f + noise(rng) * 0.1f) * trem * env
        }
        return x
    }

    /** Storm gathering (spec 005): a slow swelling low rumble of filtered noise. */
    private fun rumble(rng: Random): FloatArray {
        val x = buf(0.9f)
        var lp = 0f
        var lp2 = 0f
        val a = lpCoef(160f)
        for (i in x.indices) {
            val tt = t(i)
            lp += a * (noise(rng) - lp)
            lp2 += a * (lp - lp2)
            val swell = attack(tt, 380f) * decay(max(0f, tt - 0.45f), 0.18f)
            val wobble = 0.75f + 0.25f * sin(tau * 7f * tt)
            x[i] = (lp2 * 6f + sin(tau * 42f * tt) * 0.15f) * swell * wobble
        }
        return x
    }

    /** Bomb landing (spec 005): a dull iron thud with a short knock. */
    private fun thud(rng: Random): FloatArray {
        val x = buf(0.22f)
        var lp = 0f
        for (i in x.indices) {
            val tt = t(i)
            lp += lpCoef(900f) * (noise(rng) - lp)
            val body = sin(tau * (70f + 60f * decay(tt, 0.015f)) * tt) * decay(tt, 0.06f)
            val knock = sin(tau * 480f * tt) * decay(tt, 0.012f) * 0.35f
            x[i] = body + knock + lp * decay(tt, 0.01f) * 1.2f
        }
        return x
    }

    /** Paintball marker (spec 005): a soft compressed-air pop. */
    private fun pop(rng: Random): FloatArray {
        val x = buf(0.12f)
        var lp = 0f
        for (i in x.indices) {
            val tt = t(i)
            lp += lpCoef(2600f) * (noise(rng) - lp)
            val thump = sin(tau * (260f - 140f * (1f - decay(tt, 0.02f))) * tt) * decay(tt, 0.025f)
            x[i] = (lp * 1.6f * decay(tt, 0.018f) + thump * 0.8f) * attack(tt, 0.6f)
        }
        return x
    }

    // ---- spec 007 ----------------------------------------------------------------------------

    /** Burning glass: a soft low roar under lots of small dry crackles and a few pops. Loopable. */
    private fun crackleLoop(rng: Random): FloatArray {
        val x = buf(2.2f)
        var lo = 0f
        var hp = 0f
        var crack = 0f
        var pop = 0f
        for (i in x.indices) {
            val n = noise(rng)
            lo += lpCoef(380f) * (n - lo)
            hp += lpCoef(3000f) * (n - hp)
            if (rng.nextFloat() < 0.0028f) crack = rng.range(0.4f, 1f)
            crack *= 0.93f
            if (rng.nextFloat() < 0.00035f) pop = rng.range(0.6f, 1f)
            pop *= 0.985f
            x[i] = lo * 1.3f + (n - hp) * crack * 1.4f + lo * pop * 3f
        }
        return makeLoopable(x, SAMPLE_RATE / 8)
    }

    /** A small bird: two quick rising whistles. */
    private fun chirp(rng: Random): FloatArray {
        val x = buf(0.26f)
        var phase = 0f
        val base = rng.range(2600f, 3200f)
        for (i in x.indices) {
            val tt = t(i)
            val k = if (tt < 0.1f) tt / 0.1f else (tt - 0.13f) / 0.1f
            val on = tt < 0.1f || (tt > 0.13f && tt < 0.23f)
            val f = base * (0.85f + 0.4f * k.coerceIn(0f, 1f)) + 300f * sin(tau * 40f * tt)
            phase += tau * f / SAMPLE_RATE
            val env = if (on) sin(PI.toFloat() * k.coerceIn(0f, 1f)) else 0f
            x[i] = sin(phase) * env
        }
        return x
    }

    /** A beak tapping glass: a tiny bright knock. */
    private fun peck(rng: Random): FloatArray {
        val x = buf(0.07f)
        for (i in x.indices) {
            val tt = t(i)
            x[i] = (sin(tau * 2400f * tt) * 0.6f + sin(tau * 5100f * tt) * 0.3f) * decay(tt, 0.008f) +
                noise(rng) * decay(tt, 0.002f) * 0.4f
        }
        return x
    }

    /** A monster bite: a short growl, the clack of teeth and a crunch of glass. */
    private fun chomp(rng: Random): FloatArray {
        val x = buf(0.75f)
        var phase = 0f
        var lp = 0f
        var crunch = 0f
        for (i in x.indices) {
            val tt = t(i)
            val f = 70f + 20f * sin(tau * 5f * tt)
            phase = (phase + f / SAMPLE_RATE) % 1f
            lp += lpCoef(600f) * ((phase * 2f - 1f) - lp)
            val growl = lp * attack(tt, 30f) * decay(tt, 0.22f) * 1.2f
            val ct = tt - 0.05f
            val clack = if (ct > 0f) (sin(tau * 1300f * ct) + noise(rng) * 0.8f) * decay(ct, 0.012f) else 0f
            crunch += lpCoef(2500f) * (noise(rng) - crunch)
            val cr = if (ct > 0f) crunch * decay(ct, 0.09f) * 2.2f else 0f
            x[i] = growl + clack + cr
        }
        return x
    }

    /** Acid eating glass: a sharp sizzle with small bubbling pops. Loopable. */
    private fun acidLoop(rng: Random): FloatArray {
        val x = buf(1.4f)
        var lo = 0f
        var bub = 0f
        var bf = 600f
        var bt = 1f
        for (i in x.indices) {
            val tt = t(i)
            val n = noise(rng)
            lo += lpCoef(2200f) * (n - lo)
            val sizzle = (n - lo) * (0.7f + 0.3f * sin(tau * 9f * tt))
            if (rng.nextFloat() < 0.0012f) {
                bt = 0f
                bf = rng.range(350f, 900f)
            }
            bt += 1f / SAMPLE_RATE
            bub = sin(tau * bf * (1f + bt * 10f) * bt) * decay(bt, 0.02f)
            x[i] = sizzle * 0.8f + bub * 0.5f
        }
        return makeLoopable(x, SAMPLE_RATE / 10)
    }

    /** The black hole: a deep wobbling hum with a whistling swirl of air around it. Loopable. */
    private fun vortexLoop(rng: Random): FloatArray {
        val x = buf(2f)
        var bp = 0f
        var lo = 0f
        for (i in x.indices) {
            val tt = t(i)
            val hum = sin(tau * 48f * tt) * 0.6f + sin(tau * 72f * tt + sin(tau * 0.5f * tt) * 2f) * 0.3f
            val n = noise(rng)
            lo += lpCoef(500f) * (n - lo)
            bp += lpCoef(1200f) * (n - bp)
            val swirl = (bp - lo) * (0.5f + 0.5f * sin(tau * 2f * tt)) * 1.6f
            x[i] = (hum + swirl) * (0.8f + 0.2f * sin(tau * 4f * tt))
        }
        return makeLoopable(x, SAMPLE_RATE / 6)
    }

    /** The black hole collapses: a quick inward suck, then a deep boom. */
    private fun collapse(rng: Random): FloatArray {
        val x = buf(1.3f)
        var lp = 0f
        var sub = 0f
        for (i in x.indices) {
            val tt = t(i)
            val n = noise(rng)
            // rising filtered noise for the suck
            val cutoff = 300f + 4000f * (tt / 0.25f).coerceIn(0f, 1f)
            lp += lpCoef(cutoff) * (n - lp)
            val suck = if (tt < 0.25f) lp * (tt / 0.25f) * 1.2f else 0f
            val bt = tt - 0.25f
            if (bt > 0f) sub += lpCoef(140f + 1800f * decay(bt, 0.06f)) * (n - sub)
            val boom = if (bt > 0f) (sub * 3f + sin(tau * (38f + 50f * decay(bt, 0.08f)) * bt)) * decay(bt, 0.35f) * attack(bt, 2f) else 0f
            x[i] = suck + boom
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
