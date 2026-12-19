package com.screenwrecker.app.core

import com.screenwrecker.app.core.geometry.Geo
import com.screenwrecker.app.core.geometry.Shapes
import com.screenwrecker.app.core.sim.AcidFlow
import com.screenwrecker.app.core.sim.BirdBrain
import com.screenwrecker.app.core.sim.BirdEvent
import com.screenwrecker.app.core.sim.FireField
import com.screenwrecker.app.core.sim.TermiteBrain
import com.screenwrecker.app.core.sim.Vortex
import com.screenwrecker.app.core.sim.VortexPhysics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Spec 007: spreading fire, birds, acid, black hole and the new shapes. */
class FireFieldTest {
    private val dp = 3f

    @Test fun flameSpreadsThenDiesOut() {
        val f = FireField(1080f, 2200f, 12f * dp)
        val rng = Random(7)
        // a short spray in one spot, like 0.3 s of flamethrower
        repeat(10) { f.ignite(540f, 1100f, 18f * dp, 1f, rng, null) }
        val start = f.burningCells
        var peak = start
        var t = 0f
        var maxReach = 0f
        while (!f.isEmpty && t < 30000f) {
            f.step(16f, rng, null)
            t += 16f
            peak = maxOf(peak, f.burningCells)
            assertTrue("cap", f.burningCells <= FireField.MAX_BURNING)
            f.forEachBurning { x, y, _, _ -> maxReach = maxOf(maxReach, Geo.dist(540f, 1100f, x, y)) }
        }
        assertTrue("it spread: $start -> $peak", peak > start)
        assertTrue("it went beyond the flame: ${maxReach / dp} dp", maxReach > 26f * dp)
        // spec 009 FR-001: a small patch round the flame, not half the screen
        assertTrue("it stayed local: ${maxReach / dp} dp", maxReach < 130f * dp)
        assertTrue("it died out by itself, $t ms", f.isEmpty)
    }

    @Test fun waterPutsItOut() {
        val f = FireField(1080f, 2200f, 36f)
        val rng = Random(3)
        f.ignite(300f, 300f, 60f, 1f, rng, null)
        assertTrue(f.isBurningAt(300f, 300f))
        val out = f.extinguish(300f, 300f, 80f)
        assertTrue(out > 0)
        assertFalse(f.isBurningAt(300f, 300f))
        assertEquals(0f, f.heatAt(300f, 300f), 0f)
    }

    @Test fun listenerHearsIgniteAndBurnOut() {
        val f = FireField(400f, 400f, 20f)
        var lit = 0
        var out = 0
        val l = object : FireField.Listener {
            override fun onIgnite(x: Float, y: Float, heat: Float) { lit++ }
            override fun onBurnOut(x: Float, y: Float, heat: Float) { out++ }
        }
        val rng = Random(1)
        f.ignite(200f, 200f, 25f, 0.2f, rng, l) // too weak to spread
        repeat(400) { f.step(16f, rng, l) }
        assertTrue(lit > 0)
        assertEquals(lit, out)
    }
}

class BirdTest {
    private val dp = 3f

    @Test fun birdHuntsAndEatsATermite() {
        val rng = Random(5)
        val termites = ArrayList(TermiteBrain.spawnSwarm(500f, 1000f, 1, dp, rng))
        termites[0].speed = 0f
        val birds = BirdBrain.flock(500f, 1000f, 1, 1080f, 2200f, dp, rng)
        var eaten = false
        repeat(1000) {
            if (eaten) return@repeat
            if (BirdBrain.step(birds[0], 16f, termites, 1080f, 2200f, dp, rng) == BirdEvent.EAT) {
                eaten = true
                assertTrue(termites.remove(birds[0].eaten))
            }
        }
        assertTrue(eaten)
    }

    @Test fun birdLeavesAndIsGone() {
        val rng = Random(9)
        val b = BirdBrain.flock(500f, 1000f, 1, 1080f, 2200f, dp, rng)[0]
        var gone = false
        var t = 0f
        while (!gone && t < 40000f) {
            gone = BirdBrain.step(b, 16f, emptyList(), 1080f, 2200f, dp, rng) == BirdEvent.GONE
            t += 16f
        }
        assertTrue("left after its stay, $t ms", gone)
    }

    @Test fun scaredBirdFliesOff() {
        val rng = Random(2)
        val b = BirdBrain.flock(500f, 1000f, 1, 1080f, 2200f, dp, rng)[0]
        b.x = 500f; b.y = 1000f
        BirdBrain.scare(listOf(b), 500f, 1000f, 100f)
        var gone = false
        repeat(600) { if (!gone) gone = BirdBrain.step(b, 16f, emptyList(), 1080f, 2200f, dp, rng) == BirdEvent.GONE }
        assertTrue(gone)
    }
}

class AcidTest {
    @Test fun dropRunsDownAndStops() {
        val dp = 3f
        val d = AcidFlow.spawn(300f, 300f, dp, Random(4))
        var t = 0f
        var alive = true
        while (alive && t < 20000f) {
            alive = AcidFlow.step(d, 16f, dp, 2200f)
            assertTrue(d.y >= d.prevY)
            t += 16f
        }
        assertFalse(alive)
        assertTrue(d.y > 300f + 60f * dp)
        assertTrue(Math.abs(d.x - 300f) < 8f * dp)
    }

    @Test fun dropStopsAtTheFloor() {
        val d = AcidFlow.spawn(300f, 2190f, 3f, Random(1))
        var alive = true
        repeat(200) { if (alive) alive = AcidFlow.step(d, 16f, 3f, 2200f) }
        assertFalse(alive)
    }
}

class VortexTest {
    private val dp = 3f

    @Test fun pullsCloserAndSwallows() {
        val v = Vortex(500f, 500f)
        repeat(100) { VortexPhysics.grow(v, 16f) }
        val out = FloatArray(2)
        var x = 500f + 150f * dp
        var y = 500f
        var swallowed = false
        var steps = 0
        var last = Geo.dist(x, y, 500f, 500f)
        while (!swallowed && steps < 2000) {
            swallowed = VortexPhysics.pull(v, x, y, 16f, dp, out)
            x = out[0]; y = out[1]
            val d = Geo.dist(x, y, 500f, 500f)
            if (!swallowed) assertTrue("closer", d <= last + 0.5f)
            last = d
            steps++
        }
        assertTrue(swallowed)
    }

    @Test fun outOfReachStaysPut() {
        val v = Vortex(0f, 0f)
        val out = FloatArray(2)
        assertFalse(VortexPhysics.pull(v, 1000f * dp, 0f, 16f, dp, out))
        assertEquals(1000f * dp, out[0], 0f)
    }

    @Test fun growsToFull() {
        val v = Vortex(0f, 0f)
        repeat(400) { VortexPhysics.grow(v, 16f) }
        assertEquals(1f, v.strength, 0f)
        assertTrue(VortexPhysics.horizon(v, dp) > 20f * dp)
    }
}

class Spec007ShapesTest {
    @Test fun jaggedHoleAroundCentre() {
        repeat(20) { seed ->
            val p = Shapes.jaggedHole(100f, 100f, 30f, Random(seed))
            assertTrue(p.size >= 30 && p.size % 2 == 0)
            for (k in 0 until p.size / 2) assertTrue(Geo.dist(100f, 100f, p[k * 2], p[k * 2 + 1]) < 30f * 1.6f)
        }
    }

    @Test fun monsterBiteHasTeeth() {
        val p = Shapes.monsterBite(0f, 0f, 40f, 5, Random(1))
        assertTrue(p.size >= 20 && p.size % 2 == 0)
        for (k in 0 until p.size / 2) assertTrue(Geo.dist(0f, 0f, p[k * 2], p[k * 2 + 1]) < 40f * 1.5f)
    }

    @Test fun spiralArms() {
        val arms = Shapes.spiral(0f, 0f, 100f, 5, Random(2))
        assertEquals(5, arms.size)
        arms.forEach { a ->
            assertTrue(a.size >= 8 && a.size % 2 == 0)
            for (k in 0 until a.size / 2) assertTrue(Geo.dist(0f, 0f, a[k * 2], a[k * 2 + 1]) <= 100f * 1.1f)
        }
    }
}
