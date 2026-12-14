package com.hoangbinhan.screenwrecker.core

import com.hoangbinhan.screenwrecker.core.audio.SoundSynth
import com.hoangbinhan.screenwrecker.core.audio.WavWriter
import com.hoangbinhan.screenwrecker.core.geometry.CrackGenerator
import com.hoangbinhan.screenwrecker.core.geometry.Geo
import com.hoangbinhan.screenwrecker.core.geometry.LightningGenerator
import com.hoangbinhan.screenwrecker.core.geometry.Shapes
import com.hoangbinhan.screenwrecker.core.sim.PKind
import com.hoangbinhan.screenwrecker.core.sim.ParticleSystem
import com.hoangbinhan.screenwrecker.core.sim.TermiteBrain
import com.hoangbinhan.screenwrecker.core.sim.TermiteEvent
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class CrackGeneratorTest {
    @Test fun spokesStayNearRadius() {
        repeat(50) { seed ->
            val c = CrackGenerator.generate(500f, 800f, 100f, Random(seed))
            assertTrue(c.spokes.size >= 6)
            assertTrue("seed $seed reach", Geo.maxReach(c.all, 500f, 800f) <= 100f * 1.6f)
            c.all.forEach { assertTrue(it.size >= 4 && it.size % 2 == 0) }
        }
    }

    @Test fun sameSeedSameCrack() {
        val a = CrackGenerator.generate(10f, 10f, 50f, Random(42))
        val b = CrackGenerator.generate(10f, 10f, 50f, Random(42))
        assertEquals(a.all.size, b.all.size)
        a.all.zip(b.all).forEach { (x, y) -> assertArrayEquals(x, y, 0f) }
    }

    @Test fun fixedSpokeCountWithoutRings() {
        val c = CrackGenerator.generate(0f, 0f, 20f, Random(1), spokes = 4, withRings = false)
        assertTrue(c.rings.isEmpty())
        assertTrue(c.spokes.size >= 4)
    }
}

class LightningTest {
    @Test fun lineHitsBothEnds() {
        val l = LightningGenerator.line(0f, 0f, 100f, 400f, 6, 0.2f, Random(3))
        assertEquals((1 shl 6) + 1, l.size / 2)
        assertEquals(0f, l[0], 0f); assertEquals(0f, l[1], 0f)
        assertEquals(100f, l[l.size - 2], 0f); assertEquals(400f, l[l.size - 1], 0f)
    }

    @Test fun boltHasBranches() {
        val b = LightningGenerator.generate(200f, 0f, 220f, 900f, Random(9))
        assertTrue(b.branches.size in 2..4)
    }
}

class ShapesTest {
    @Test fun sawCutEndsOnSegment() {
        val s = Shapes.sawCut(0f, 0f, 100f, 0f, 6f, 5f, Random(2))
        assertEquals(0f, s[0], 0f); assertEquals(0f, s[1], 0f)
        assertEquals(100f, s[s.size - 2], 1e-3f); assertEquals(0f, s[s.size - 1], 1e-3f)
        for (i in 1 until s.size step 2) assertTrue(abs(s[i]) <= 5f + 1e-3f)
    }

    @Test fun zeroLengthSawCutIsSafe() {
        val s = Shapes.sawCut(5f, 5f, 5f, 5f, 6f, 5f, Random(2))
        assertEquals(4, s.size)
        s.forEach { assertFalse(it.isNaN()) }
    }

    @Test fun splatHasDroplets() {
        val s = Shapes.splat(0f, 0f, 20f, Random(5))
        assertEquals(40, s.outline.size)
        assertTrue(s.droplets.size in 5..9)
    }
}

class WeaponTest {
    @Test fun barHasFifteenWeaponsAndDefaultIsHammer() {
        assertEquals(15, WeaponId.entries.size)
        assertEquals(FireMode.CONTINUOUS, WeaponId.TERMITES.mode)
        assertTrue(Limits.MAX_TERMITES >= 100)
        assertEquals(FireMode.TAP, WeaponId.ROCKET.mode)
        assertEquals(FireMode.CONTINUOUS, WeaponId.PAINT.mode)
        assertEquals(FireMode.CONTINUOUS, WeaponId.WATER_GUN.mode)
        assertEquals(WeaponId.HAMMER, WeaponId.fromName(null))
        assertEquals(WeaponId.HAMMER, WeaponId.fromName("NOPE"))
        assertEquals(WeaponId.LASER, WeaponId.fromName("LASER"))
    }

    @Test fun continuousWeaponsHaveIntervals() {
        WeaponId.entries.filter { it.mode == FireMode.CONTINUOUS }.forEach { assertTrue(it.intervalMs > 0) }
    }

    @Test fun fireGateRespectsInterval() {
        val g = FireGate(80)
        assertTrue(g.tryFire(1000))
        assertFalse(g.tryFire(1050))
        assertTrue(g.tryFire(1080))
        g.reset()
        assertTrue(g.tryFire(1081))
    }
}

class ParticleTest {
    @Test fun particlesDieAndShellsBounce() {
        val ps = ParticleSystem(dp = 1f, max = 10)
        ps.floorY = 100f
        var clinks = 0
        ps.onShellBounce = { clinks++ }
        ps.spawn(PKind.SHELL, 0f, 90f, 0f, 400f, 2f, 4f)
        ps.spawn(PKind.DUST, 0f, 0f, 10f, 0f, 0.1f, 4f)
        repeat(30) { ps.update(1f / 60f) }
        assertEquals(1, ps.items.size)
        assertTrue(ps.items[0].y <= 100f)
        assertTrue(clinks >= 1)
        repeat(200) { ps.update(1f / 60f) }
        assertTrue(ps.isEmpty)
    }

    @Test fun capIsRespected() {
        val ps = ParticleSystem(1f, 3)
        repeat(5) { ps.spawn(PKind.SPARK, 0f, 0f, 0f, 0f, 1f, 1f) }
        assertEquals(3, ps.items.size)
    }
}

class TermiteTest {
    @Test fun termitesStayOnScreenBiteAndNeverVanish() {
        val rng = Random(11)
        val swarm = TermiteBrain.spawnSwarm(50f, 50f, 6, 1f, rng)
        var bites = 0
        // five simulated minutes
        repeat(60 * 60 * 5) {
            for (t in swarm) {
                if (TermiteBrain.step(t, 16f, 400f, 800f, 1f, rng) == TermiteEvent.BITE) bites++
                assertTrue(t.x in 0f..400f && t.y in 0f..800f)
            }
        }
        assertEquals(6, swarm.size)
        assertTrue(bites > 6 * 60)
    }

    @Test fun weaponsKillTermitesInRange() {
        val s = TermiteBrain.spawnSwarm(0f, 0f, 4, 1f, Random(3))
        s[0].x = 10f; s[0].y = 10f
        s[1].x = 50f; s[1].y = 10f
        s[2].x = 100f; s[2].y = 100f
        s[3].x = 12f; s[3].y = 30f
        assertEquals(listOf(3, 0), TermiteBrain.hitAll(s, 10f, 15f, 20f))
        // segment from (0,0) to (100,0): termites at y=10 are within 12
        assertEquals(listOf(1, 0), TermiteBrain.hitSegment(s, 0f, 0f, 100f, 0f, 12f))
        assertTrue(TermiteBrain.hitAll(s, 300f, 300f, 20f).isEmpty())
    }

    @Test fun distanceToSegment() {
        assertEquals(5f, Geo.distToSegment(5f, 5f, 0f, 0f, 10f, 0f), 1e-4f)
        assertEquals(5f, Geo.distToSegment(-3f, 4f, 0f, 0f, 10f, 0f), 1e-4f)
        assertEquals(5f, Geo.distToSegment(3f, 4f, 0f, 0f, 0f, 0f), 1e-4f)
    }

    @Test fun hitTestFindsNearest() {
        val s = TermiteBrain.spawnSwarm(100f, 100f, 3, 1f, Random(1))
        s[0].x = 10f; s[0].y = 10f
        s[1].x = 200f; s[1].y = 200f
        s[2].x = 15f; s[2].y = 10f
        assertEquals(0, TermiteBrain.hitTest(s, 11f, 10f, 20f))
        assertEquals(-1, TermiteBrain.hitTest(s, 100f, 100f, 20f))
    }
}

class SoundSynthTest {
    @Test fun everySoundRendersInRange() {
        for (sfx in SoundSynth.Sfx.entries) {
            val x = SoundSynth.render(sfx)
            assertTrue("$sfx empty", x.size > SoundSynth.SAMPLE_RATE / 50)
            var peak = 0f
            for (v in x) {
                assertFalse("$sfx NaN", v.isNaN())
                peak = maxOf(peak, abs(v))
            }
            assertTrue("$sfx peak $peak", peak in 0.5f..1f)
        }
    }

    @Test fun loopsJoinWithoutBigJump() {
        for (sfx in SoundSynth.Sfx.entries.filter { it.loop }) {
            val x = SoundSynth.render(sfx)
            // The wrap-around step must be no worse than the steps inside the sound itself.
            var maxStep = 0f
            for (i in 1 until x.size) maxStep = maxOf(maxStep, abs(x[i] - x[i - 1]))
            val seam = abs(x.last() - x.first())
            assertTrue("$sfx seam $seam > $maxStep", seam <= maxStep + 1e-4f)
        }
    }

    @Test fun wavHeaderIsValid() {
        val bytes = WavWriter.encode(floatArrayOf(0f, 1f, -1f), 22050)
        assertEquals(WavWriter.HEADER_SIZE + 6, bytes.size)
        assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))
        assertEquals("data", String(bytes, 36, 4, Charsets.US_ASCII))
        // 1.0 → 32767 little-endian
        assertEquals(0xff.toByte(), bytes[46]); assertEquals(0x7f.toByte(), bytes[47])
    }

    @Test fun droppedBombBouncesLowerEachTimeThenRests() {
        val dp = 2f
        val d = com.hoangbinhan.screenwrecker.core.sim.Drop(Limits.BOMB_DROP_DP * dp)
        val peaks = ArrayList<Float>()
        var lastImpact = Float.MAX_VALUE
        var impacts = 0
        var peak = 0f
        var rising = false
        repeat(200) {
            val imp = com.hoangbinhan.screenwrecker.core.sim.DropPhysics.step(d, 0.008f, dp)
            if (imp > 0f) {
                impacts++
                assertTrue("each landing softer", imp < lastImpact)
                lastImpact = imp
                if (rising) peaks += peak
                peak = 0f
                rising = true
            }
            if (rising) peak = maxOf(peak, d.heightPx)
            assertTrue(d.heightPx >= 0f)
        }
        assertTrue(d.resting)
        assertEquals(0f, d.heightPx, 0f)
        assertTrue(impacts in 2..com.hoangbinhan.screenwrecker.core.sim.DropPhysics.MAX_BOUNCES)
        for (k in 1 until peaks.size) assertTrue(peaks[k] < peaks[k - 1])
    }

    @Test fun heldToolFlipsOnlyNearEdges() {
        val hf = com.hoangbinhan.screenwrecker.core.sim.HeldFacing
        val w = 1080f
        val reach = 200f
        // pointing up-left (body right of the finger): crossing the middle does not flip
        assertEquals(false, hf.update(false, 600f, reach, w, 12f))
        assertEquals(false, hf.update(false, 860f, reach, w, 12f))
        // body would touch the right edge: flip
        assertEquals(true, hf.update(false, 900f, reach, w, 12f))
        // pointing up-right: dragging back left keeps it until the left edge
        assertEquals(true, hf.update(true, 400f, reach, w, 12f))
        assertEquals(true, hf.update(true, 220f, reach, w, 12f))
        assertEquals(false, hf.update(true, 200f, reach, w, 12f))
    }
}
