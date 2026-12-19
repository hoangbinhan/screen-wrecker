package com.screenwrecker.app.core.sim

import com.screenwrecker.app.core.geometry.range
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Spreading fire (spec 007 US4, FR-004). The screen is split into square cells [cell] px wide.
 * A cell that is lit burns for a while with some heat (0..1); while it burns it may light its
 * neighbours with a little less heat, so the fire creeps outward in an uneven front and stops by
 * itself once the heat is too low to spread. A cell that burnt out rests for [COOL_MS] before it
 * can catch again (a direct flame ignores that), so fire does not ping-pong.
 * Plain Kotlin, no Android types: unit tested on the JVM.
 */
class FireField(val width: Float, val height: Float, val cell: Float) {

    /** Receives cells as they light and as they go out. Coordinates are cell centres in px. */
    interface Listener {
        fun onIgnite(x: Float, y: Float, heat: Float)
        fun onBurnOut(x: Float, y: Float, heat: Float)
    }

    val cols = max(1, (width / cell).toInt() + 1)
    val rows = max(1, (height / cell).toInt() + 1)

    private val n = cols * rows
    private val heat = FloatArray(n)
    private val left = FloatArray(n) // ms of burning left
    private val life = FloatArray(n) // total burn time of the current fire, ms
    private val cool = FloatArray(n) // ms until the cell can catch again

    /** Burning cells, in no particular order. */
    private val burning = IntArray(n)
    private var burningCount = 0
    private val slot = IntArray(n) { -1 }

    /** Cells that just went out and still glow as embers. */
    private val embers = ArrayList<Int>()

    val burningCells: Int get() = burningCount
    val isEmpty: Boolean get() = burningCount == 0 && embers.isEmpty()

    fun cx(i: Int): Float = (i % cols) * cell + cell / 2f
    fun cy(i: Int): Float = (i / cols) * cell + cell / 2f

    private fun index(x: Float, y: Float): Int {
        val c = (x / cell).toInt()
        val r = (y / cell).toInt()
        if (c < 0 || r < 0 || c >= cols || r >= rows) return -1
        return r * cols + c
    }

    fun isBurningAt(x: Float, y: Float): Boolean {
        val i = index(x, y)
        return i >= 0 && left[i] > 0f
    }

    /** Heat of the cell under (x, y), 0 when it is not burning. */
    fun heatAt(x: Float, y: Float): Float {
        val i = index(x, y)
        return if (i >= 0 && left[i] > 0f) heat[i] else 0f
    }

    /**
     * Sets every cell within [radius] of (x, y) burning at [power] (a direct flame). A cell already
     * burning is fed: its heat goes up and its time is topped up. Returns how many cells caught.
     */
    fun ignite(x: Float, y: Float, radius: Float, power: Float, rng: Random, listener: Listener?): Int {
        var lit = 0
        val c0 = max(0, ((x - radius) / cell).toInt())
        val c1 = min(cols - 1, ((x + radius) / cell).toInt())
        val r0 = max(0, ((y - radius) / cell).toInt())
        val r1 = min(rows - 1, ((y + radius) / cell).toInt())
        val r2 = radius * radius
        for (r in r0..r1) for (c in c0..c1) {
            val i = r * cols + c
            val dx = cx(i) - x
            val dy = cy(i) - y
            if (dx * dx + dy * dy > r2 + cell * cell * 0.25f) continue
            if (left[i] > 0f) {
                heat[i] = min(1f, max(heat[i], power))
                left[i] = max(left[i], life[i] * 0.6f)
            } else if (light(i, power, rng, listener)) {
                lit++
            }
        }
        return lit
    }

    private fun light(i: Int, h: Float, rng: Random, listener: Listener?): Boolean {
        if (burningCount >= MAX_BURNING) return false
        heat[i] = h.coerceIn(0f, 1f)
        val t = rng.range(BURN_MIN_MS, BURN_MAX_MS) * (0.55f + 0.45f * heat[i])
        left[i] = t
        life[i] = t
        cool[i] = 0f
        slot[i] = burningCount
        burning[burningCount++] = i
        listener?.onIgnite(cx(i), cy(i), heat[i])
        return true
    }

    private fun unlist(i: Int) {
        val s = slot[i]
        if (s < 0) return
        val last = burning[--burningCount]
        burning[s] = last
        slot[last] = s
        slot[i] = -1
    }

    /** Advances the fire by [dtMs]. */
    fun step(dtMs: Float, rng: Random, listener: Listener?) {
        val dt = dtMs / 1000f
        // embers cool down
        var e = embers.size - 1
        while (e >= 0) {
            val i = embers[e]
            cool[i] -= dtMs
            if (cool[i] <= 0f || left[i] > 0f) {
                if (cool[i] < 0f) cool[i] = 0f
                embers[e] = embers[embers.size - 1]
                embers.removeAt(embers.size - 1)
            }
            e--
        }
        // spread first, from the cells burning at the start of the step
        val count = burningCount
        for (k in 0 until count) {
            val i = burning[k]
            val h = heat[i]
            if (h < MIN_SPREAD_HEAT) continue
            // only a fire that has taken hold spreads, and mostly in its first part
            val age = 1f - left[i] / life[i]
            if (age < 0.1f || age > 0.65f) continue
            if (rng.nextFloat() >= SPREAD_PER_S * h * dt) continue
            val c = i % cols
            val r = i / cols
            val dc = rng.nextInt(3) - 1
            val dr = rng.nextInt(3) - 1
            if (dc == 0 && dr == 0) continue
            val nc = c + dc
            val nr = r + dr
            if (nc < 0 || nr < 0 || nc >= cols || nr >= rows) continue
            val j = nr * cols + nc
            if (left[j] > 0f || cool[j] > 0f) continue
            // diagonal neighbours are farther, so they get a little less heat
            val loss = if (dc != 0 && dr != 0) rng.range(0.68f, 0.8f) else rng.range(0.76f, 0.88f)
            light(j, h * loss, rng, listener)
        }
        // burn down
        var k = burningCount - 1
        while (k >= 0) {
            val i = burning[k]
            left[i] -= dtMs
            if (left[i] <= 0f) {
                left[i] = 0f
                unlist(i)
                cool[i] = COOL_MS
                embers += i
                listener?.onBurnOut(cx(i), cy(i), heat[i])
            }
            k--
        }
    }

    /** Puts out every cell within [radius] of (x, y) (water, ice). Returns how many went out. */
    fun extinguish(x: Float, y: Float, radius: Float): Int {
        var out = 0
        val c0 = max(0, ((x - radius) / cell).toInt())
        val c1 = min(cols - 1, ((x + radius) / cell).toInt())
        val r0 = max(0, ((y - radius) / cell).toInt())
        val r1 = min(rows - 1, ((y + radius) / cell).toInt())
        val r2 = radius * radius
        for (r in r0..r1) for (c in c0..c1) {
            val i = r * cols + c
            val dx = cx(i) - x
            val dy = cy(i) - y
            if (dx * dx + dy * dy > r2 + cell * cell * 0.25f) continue
            if (left[i] > 0f) {
                left[i] = 0f
                unlist(i)
                out++
            }
            // soaked: no embers, and it will not catch again for a while
            cool[i] = COOL_MS
        }
        embers.removeAll { cool[it] > 0f && dist2(it, x, y) <= r2 + cell * cell * 0.25f }
        return out
    }

    private fun dist2(i: Int, x: Float, y: Float): Float {
        val dx = cx(i) - x
        val dy = cy(i) - y
        return dx * dx + dy * dy
    }

    /**
     * Visits every burning cell: centre, heat and flame strength 0..1 (flares up quickly, holds,
     * then dies down over the last part of its time).
     */
    inline fun forEachBurning(visit: (x: Float, y: Float, heat: Float, strength: Float) -> Unit) {
        for (k in 0 until burningCellsCount()) {
            val i = burningAt(k)
            visit(cx(i), cy(i), heatOf(i), strengthOf(i))
        }
    }

    /** Visits glowing embers: centre and glow 0..1. */
    inline fun forEachEmber(visit: (x: Float, y: Float, glow: Float) -> Unit) {
        for (k in 0 until emberCount()) {
            val i = emberAt(k)
            val g = emberGlow(i)
            if (g > 0f) visit(cx(i), cy(i), g)
        }
    }

    fun burningCellsCount(): Int = burningCount
    fun burningAt(k: Int): Int = burning[k]
    fun heatOf(i: Int): Float = heat[i]
    fun emberCount(): Int = embers.size
    fun emberAt(k: Int): Int = embers[k]

    fun strengthOf(i: Int): Float {
        val t = 1f - left[i] / life[i]
        val rise = (t / 0.12f).coerceAtMost(1f)
        val fall = ((1f - t) / 0.45f).coerceAtMost(1f)
        return min(rise, fall) * (0.35f + 0.65f * heat[i])
    }

    /** Embers glow for the first part of the cool-down, fading out. */
    fun emberGlow(i: Int): Float {
        val t = 1f - cool[i] / COOL_MS
        return ((1f - t / EMBER_PART) * heat[i]).coerceIn(0f, 1f)
    }

    /** A random burning cell, or -1. */
    fun randomBurning(rng: Random): Int = if (burningCount == 0) -1 else burning[rng.nextInt(burningCount)]

    fun clear() {
        heat.fill(0f)
        left.fill(0f)
        life.fill(0f)
        cool.fill(0f)
        slot.fill(-1)
        burningCount = 0
        embers.clear()
    }

    companion object {
        const val MAX_BURNING = 180 // spec 009 FR-001
        const val MIN_SPREAD_HEAT = 0.33f
        const val SPREAD_PER_S = 5f // spec 009 FR-001: about a third of the cells of spec 007
        const val BURN_MIN_MS = 900f
        const val BURN_MAX_MS = 1700f
        const val COOL_MS = 2600f
        const val EMBER_PART = 0.45f
    }
}
