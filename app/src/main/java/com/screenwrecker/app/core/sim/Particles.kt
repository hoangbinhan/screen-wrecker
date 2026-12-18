package com.screenwrecker.app.core.sim

/**
 * Short-lived animated bits (dust, sparks, flames, shells...). Pure Kotlin: units are pixels and
 * seconds; [dp] converts the per-kind constants (defined in dp) to pixels.
 */
enum class PKind(val gravityDp: Float, val drag: Float) {
    DUST(0f, 2.8f),
    SPARK(900f, 0.6f),
    FLAME(-260f, 1.8f),
    SMOKE(-70f, 1.2f),
    SHELL(1700f, 0.15f),
    DEBRIS(1400f, 0.35f),
    SHARD(1500f, 0.25f),
    FLASH(0f, 0f),
    WATER(1300f, 0.5f),
    ICE(1400f, 0.3f),
    PAINT(1100f, 0.6f),

    // spec 007
    FEATHER(90f, 3.2f),
    BUBBLE(-60f, 2f),
    STEAM(-120f, 1.4f),
}

class Particle {
    var kind = PKind.DUST
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var life = 0f
    var maxLife = 1f
    var size = 1f
    var rot = 0f
    var spin = 0f
    var bounces = 0
    /** Free slot for the renderer (colour variant etc.). */
    var variant = 0

    /** 0 at birth → 1 at death. */
    val progress: Float get() = (1f - life / maxLife).coerceIn(0f, 1f)
}

class ParticleSystem(private val dp: Float, private val max: Int) {
    val items = ArrayList<Particle>(256)
    private val pool = ArrayDeque<Particle>()

    /** Y where shells and debris bounce (bottom of the screen). */
    var floorY = Float.MAX_VALUE

    /** Called when a shell hits the floor hard enough to clink. */
    var onShellBounce: ((Particle) -> Unit)? = null

    val isEmpty: Boolean get() = items.isEmpty()

    fun spawn(
        kind: PKind,
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        life: Float,
        size: Float,
        rot: Float = 0f,
        spin: Float = 0f,
        variant: Int = 0,
    ): Particle? {
        if (items.size >= max) return null
        val p = pool.removeLastOrNull() ?: Particle()
        p.kind = kind
        p.x = x; p.y = y; p.vx = vx; p.vy = vy
        p.life = life; p.maxLife = life
        p.size = size; p.rot = rot; p.spin = spin
        p.bounces = 0
        p.variant = variant
        items += p
        return p
    }

    fun clear() {
        pool.addAll(items)
        items.clear()
    }

    fun update(dt: Float) {
        var i = items.size - 1
        while (i >= 0) {
            val p = items[i]
            p.life -= dt
            if (p.life <= 0f || p.y > floorY + 400f * dp) {
                removeAt(i)
                i--
                continue
            }
            p.vy += p.kind.gravityDp * dp * dt
            val damp = (1f - p.kind.drag * dt).coerceAtLeast(0f)
            p.vx *= damp
            p.vy *= damp
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.rot += p.spin * dt
            if ((p.kind == PKind.SHELL || p.kind == PKind.DEBRIS) && p.y > floorY && p.vy > 0f) {
                p.y = floorY
                val impact = p.vy
                p.vy = -p.vy * 0.42f
                p.vx *= 0.7f
                p.spin *= 0.6f
                p.bounces++
                if (p.kind == PKind.SHELL && p.bounces <= 2 && impact > 220f * dp) onShellBounce?.invoke(p)
            }
            i--
        }
    }

    private fun removeAt(i: Int) {
        val last = items.size - 1
        val p = items[i]
        if (i != last) items[i] = items[last]
        items.removeAt(last)
        pool.addLast(p)
    }
}
