package com.screenwrecker.app.overlay

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.screenwrecker.app.core.sim.AcidDrop
import com.screenwrecker.app.core.sim.Drop
import com.screenwrecker.app.core.sim.FireField
import com.screenwrecker.app.core.sim.PKind
import com.screenwrecker.app.core.sim.Particle
import com.screenwrecker.app.core.sim.Termite
import com.screenwrecker.app.core.sim.Vortex
import com.screenwrecker.app.core.sim.VortexPhysics
import kotlin.math.sin
import kotlin.math.sqrt

/** Live (animated) things that are not baked: particles, bombs, termites, bolts, glows. */
class Bomb(var x: Float, var y: Float, var fuseMs: Float, val totalMs: Float, dropHeightPx: Float = 0f) {
    var nextTickMs = fuseMs

    /** Spec 005: the bomb is dropped and bounces before it rests at (x, y). */
    val drop = Drop(dropHeightPx).also { if (dropHeightPx <= 0f) it.resting = true }
}

class LiveBolt(val main: FloatArray, val branches: List<FloatArray>, var lifeMs: Float, val totalMs: Float)

class HotLine(val x0: Float, val y0: Float, val x1: Float, val y1: Float) {
    var ageMs = 0f
}

class Shockwave(val x: Float, val y: Float, val maxR: Float, val color: Int = Color.WHITE) {
    var ageMs = 0f
}

/** Something flying from (sx, sy) to (tx, ty) over [durMs] (spec 004 rocket and meteor). */
class Flyer(val sx: Float, val sy: Float, val tx: Float, val ty: Float, val durMs: Float, val spin: Float) {
    var ageMs = 0f
    val t: Float get() = (ageMs / durMs).coerceIn(0f, 1f)

    /** Rockets speed up as they go; meteors fall at a steady rate. */
    fun pos(accelerate: Boolean): Float = if (accelerate) t * t * 0.4f + t * 0.6f else t
    fun x(accelerate: Boolean) = sx + (tx - sx) * pos(accelerate)
    fun y(accelerate: Boolean) = sy + (ty - sy) * pos(accelerate)
    val heading: Float get() = Math.toDegrees(kotlin.math.atan2((ty - sy).toDouble(), (tx - sx).toDouble())).toFloat()
}

/** A fading glow on the glass (hot crater rim, rocket blast). */
class Glow(val x: Float, val y: Float, val r: Float, val color: Int, val lifeMs: Float) {
    var ageMs = 0f
}

class EffectsRenderer(private val dp: Float) {

    /** White radial "soft dot", tinted per draw via cached colour filters. All made in code. */
    private val soft: Bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).also { bmp ->
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(
            32f, 32f, 32f,
            intArrayOf(Color.WHITE, Color.argb(160, 255, 255, 255), Color.TRANSPARENT),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP,
        )
        c.drawCircle(32f, 32f, 32f, p)
    }
    private val filters = HashMap<Int, PorterDuffColorFilter>()
    private val spritePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val dst = RectF()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val outerFlames = Path()
    private val midFlames = Path()
    private val coreFlames = Path()

    /** Flame colour by age: white-hot → yellow → orange → red → smoke. */
    private val flamePalette = IntArray(16) { i ->
        val t = i / 15f
        when {
            t < 0.12f -> Color.rgb(255, 250, 220)
            t < 0.3f -> lerp(Color.rgb(255, 236, 120), Color.rgb(255, 170, 40), (t - 0.12f) / 0.18f)
            t < 0.6f -> lerp(Color.rgb(255, 150, 30), Color.rgb(220, 60, 20), (t - 0.3f) / 0.3f)
            t < 0.8f -> lerp(Color.rgb(200, 50, 20), Color.rgb(90, 60, 50), (t - 0.6f) / 0.2f)
            else -> Color.rgb(70, 66, 64)
        }
    }

    private fun filter(color: Int): PorterDuffColorFilter =
        filters.getOrPut(color) { PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN) }

    private fun sprite(c: Canvas, x: Float, y: Float, radius: Float, color: Int, alpha: Float) {
        if (alpha <= 0.01f || radius <= 0.5f) return
        spritePaint.colorFilter = filter(color)
        spritePaint.alpha = (alpha.coerceIn(0f, 1f) * 255).toInt()
        dst.set(x - radius, y - radius, x + radius, y + radius)
        c.drawBitmap(soft, null, dst, spritePaint)
    }

    // ---- spec 007: spreading fire, acid, black hole -------------------------------------------

    /**
     * Spreading fire (FR-004): embers glow dull red where cells burnt out. Every burning cell adds
     * a flickering, swaying flame tongue (a teardrop pointed up) to three merged layers, red-orange
     * outside, yellow inside, a pale core at the hottest cells, so a patch of cells reads as one
     * living fire and not as separate dots. A soft orange glow sits underneath. Extra tongues and
     * smoke are particles spawned by the view.
     */
    fun drawFire(c: Canvas, field: FireField, nowMs: Long) {
        val cell = field.cell
        field.forEachEmber { x, y, glow ->
            sprite(c, x, y, cell * 0.95f, EMBER, glow * 0.55f)
        }
        if (field.burningCells == 0) return
        val t = (nowMs % 100000L) / 1000f
        outerFlames.rewind()
        midFlames.rewind()
        coreFlames.rewind()
        field.forEachBurning { x, y, heat, strength ->
            if (strength <= 0.02f) return@forEachBurning
            sprite(c, x, y - cell * 0.4f, cell * (1.4f + 0.8f * strength), GLOW_ORANGE, 0.22f * strength)
            val ph = x * 0.071f + y * 0.043f
            val flick = 0.78f + 0.14f * sin(t * 11f + ph) + 0.08f * sin(t * 27f + ph * 1.7f)
            val sway = sin(t * 6.5f + ph * 1.3f) * cell * 0.35f
            val w = cell * (1.15f + 0.55f * strength)
            val h = cell * (1.5f + 2.6f * strength * (0.6f + 0.4f * heat)) * flick
            val base = y + cell * 0.35f
            tongue(outerFlames, x, base, w, h, sway)
            if (strength > 0.2f) tongue(midFlames, x + sway * 0.15f, base, w * 0.66f, h * 0.68f, sway * 0.7f)
            if (heat > 0.45f && strength > 0.35f) tongue(coreFlames, x + sway * 0.1f, base, w * 0.38f, h * 0.36f, sway * 0.4f)
        }
        fill.shader = null
        fill.color = Color.argb(200, 238, 74, 22)
        c.drawPath(outerFlames, fill)
        fill.color = Color.argb(215, 255, 156, 38)
        c.drawPath(midFlames, fill)
        fill.color = Color.argb(225, 255, 236, 150)
        c.drawPath(coreFlames, fill)
        fill.alpha = 255
    }

    /** Adds one flame tongue: round at the base [base], a curved point [h] above, bent by [sway]. */
    private fun tongue(p: Path, x: Float, base: Float, w: Float, h: Float, sway: Float) {
        val hw = w / 2f
        val top = base - h
        p.moveTo(x - hw, base)
        p.cubicTo(x - hw * 1.05f, base - h * 0.42f, x + sway * 0.5f - hw * 0.35f, base - h * 0.72f, x + sway, top)
        p.cubicTo(x + sway * 0.5f + hw * 0.35f, base - h * 0.72f, x + hw * 1.05f, base - h * 0.42f, x + hw, base)
        p.quadTo(x, base + hw * 0.8f, x - hw, base)
        p.close()
    }

    /** A glowing green drop running down, with a short wet tail above it. */
    fun drawAcidDrop(c: Canvas, d: AcidDrop) {
        val s = d.size * (0.55f + 0.45f * d.strength)
        sprite(c, d.x, d.y, s * 3.2f, ACID_GLOW, 0.45f * d.strength + 0.1f)
        path.rewind()
        path.moveTo(d.x - s, d.y)
        path.quadTo(d.x - s * 0.5f, d.y - s * 2.4f, d.x, d.y - s * 3f)
        path.quadTo(d.x + s * 0.5f, d.y - s * 2.4f, d.x + s, d.y)
        path.arcTo(d.x - s, d.y - s, d.x + s, d.y + s, 0f, 180f, false)
        path.close()
        fill.shader = null
        fill.color = 0xFF7BEA3C.toInt()
        c.drawPath(path, fill)
        fill.color = 0xFFC8FF8A.toInt()
        c.drawCircle(d.x - s * 0.35f, d.y - s * 0.3f, s * 0.35f, fill)
    }

    /**
     * The black hole: a purple and orange whirl turning around a black core with a thin bright
     * rim. It grows with [Vortex.strength].
     */
    fun drawVortex(c: Canvas, v: Vortex) {
        val h = VortexPhysics.horizon(v, dp)
        sprite(c, v.x, v.y, h * 4.2f, VOID_PURPLE, 0.35f + 0.25f * v.strength)
        sprite(c, v.x, v.y, h * 2.2f, GLOW_ORANGE, 0.25f + 0.2f * v.strength)
        val turn = v.spin * 360f
        for (k in 0..6) {
            val r = h * (1.12f + k * 0.3f)
            val col = lerp(0xFFFFC46B.toInt(), 0xFF9B4DFF.toInt(), k / 6f)
            stroke.color = col
            stroke.alpha = (230 - k * 26).coerceAtLeast(40)
            stroke.strokeWidth = (3.6f - k * 0.35f) * dp
            dst.set(v.x - r, v.y - r, v.x + r, v.y + r)
            val start = turn * (1.9f - k * 0.18f) + k * 53f
            c.drawArc(dst, start, 130f - k * 8f, false, stroke)
            c.drawArc(dst, start + 180f, 90f - k * 6f, false, stroke)
        }
        fill.alpha = 255
        fill.shader = RadialGradient(
            v.x, v.y, h * 1.25f,
            intArrayOf(Color.BLACK, Color.BLACK, Color.TRANSPARENT), floatArrayOf(0f, 0.78f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawCircle(v.x, v.y, h * 1.25f, fill)
        fill.shader = null
        stroke.color = 0xFFFFE9B0.toInt()
        stroke.alpha = 200
        stroke.strokeWidth = 1.6f * dp
        c.drawCircle(v.x, v.y, h * 1.02f, stroke)
        stroke.alpha = 255
    }

    // ---- particles ---------------------------------------------------------------------------

    fun drawParticles(c: Canvas, items: List<Particle>) {
        for (p in items) {
            val t = p.progress
            when (p.kind) {
                PKind.DUST -> sprite(c, p.x, p.y, p.size * (1f + t * 1.6f), Color.rgb(170, 165, 158), (1f - t) * 0.55f)
                PKind.SMOKE -> sprite(c, p.x, p.y, p.size * (1f + t * 2.2f), Color.rgb(60, 58, 56), (1f - t) * 0.42f)
                PKind.FLAME -> {
                    val col = flamePalette[(t * 15).toInt().coerceIn(0, 15)]
                    val a = if (t > 0.8f) (1f - t) * 1.5f else sqrt(1f - t)
                    sprite(c, p.x, p.y, p.size * (0.7f + t * 0.9f), col, a)
                }
                PKind.SPARK -> {
                    stroke.color = if (p.variant == 1) Color.rgb(255, 120, 60) else Color.rgb(255, 226, 140)
                    stroke.alpha = ((1f - t) * 255).toInt()
                    stroke.strokeWidth = p.size
                    c.drawLine(p.x, p.y, p.x - p.vx * 0.025f, p.y - p.vy * 0.025f, stroke)
                }
                PKind.FLASH -> {
                    sprite(c, p.x, p.y, p.size * (1f + t * 0.6f), Color.rgb(255, 238, 170), 1f - t)
                    sprite(c, p.x, p.y, p.size * 0.35f, Color.WHITE, 1f - t)
                    drawStar(c, p.x, p.y, p.size * (0.9f + t * 0.5f), p.rot, (1f - t))
                }
                PKind.SHELL -> drawShell(c, p)
                PKind.DEBRIS -> drawChunk(c, p, Color.rgb(48, 46, 44), Color.argb(160, 140, 140, 140))
                PKind.SHARD -> drawChunk(c, p, Color.argb(170, 235, 245, 255), Color.argb(230, 255, 255, 255))
                PKind.ICE -> {
                    drawChunk(c, p, Color.argb(200, 200, 236, 255), Color.argb(240, 255, 255, 255))
                    if (p.variant == 0) sprite(c, p.x, p.y, p.size * 1.4f, Color.rgb(190, 240, 255), (1f - t) * 0.5f)
                }
                PKind.PAINT -> {
                    val col = PAINT_COLORS[p.variant.mod(PAINT_COLORS.size)]
                    fill.color = col
                    fill.alpha = ((1f - t * t) * 255).toInt()
                    c.drawCircle(p.x, p.y, p.size, fill)
                    fill.color = Color.WHITE
                    fill.alpha = ((1f - t) * 120).toInt()
                    c.drawCircle(p.x - p.size * 0.3f, p.y - p.size * 0.3f, p.size * 0.3f, fill)
                }
                PKind.WATER -> {
                    sprite(c, p.x, p.y, p.size * 1.6f, Color.rgb(90, 180, 255), (1f - t) * 0.55f)
                    sprite(c, p.x, p.y, p.size * 0.6f, Color.rgb(225, 245, 255), (1f - t) * 0.9f)
                }
                PKind.FEATHER -> drawFeather(c, p, t)
                PKind.BUBBLE -> {
                    stroke.color = Color.rgb(190, 255, 80)
                    stroke.alpha = ((1f - t) * 220).toInt()
                    stroke.strokeWidth = 0.9f * dp
                    c.drawCircle(p.x, p.y, p.size * (0.6f + t * 0.6f), stroke)
                    sprite(c, p.x, p.y, p.size * 1.5f, Color.rgb(160, 255, 60), (1f - t) * 0.35f)
                }
                PKind.STEAM -> sprite(c, p.x, p.y, p.size * (1f + t * 2.4f), Color.rgb(235, 238, 242), (1f - t) * 0.5f)
            }
        }
    }

    /** Spec 007: a small soft feather drifting and rocking as it falls. */
    private fun drawFeather(c: Canvas, p: Particle, t: Float) {
        val a = ((1f - t * t) * 255).toInt()
        val len = p.size
        c.save()
        c.translate(p.x, p.y)
        c.rotate(p.rot + sin(p.life * 6f) * 35f)
        fill.color = if (p.variant == 0) Color.rgb(150, 110, 72) else Color.rgb(236, 222, 200)
        fill.alpha = a
        c.drawOval(-len, -len * 0.32f, len, len * 0.32f, fill)
        stroke.color = Color.rgb(90, 64, 40)
        stroke.alpha = a
        stroke.strokeWidth = 0.7f * dp
        c.drawLine(-len * 1.2f, 0f, len * 0.9f, 0f, stroke)
        c.restore()
    }

    private fun drawShell(c: Canvas, p: Particle) {
        val fade = if (p.progress > 0.8f) (1f - p.progress) * 5f else 1f
        c.save()
        c.translate(p.x, p.y)
        c.rotate(p.rot)
        val len = p.size * 2.3f
        dst.set(-len / 2, -p.size / 2, len / 2, p.size / 2)
        // variant 1: red plastic shotgun shell with a brass base
        fill.color = if (p.variant == 1) Color.rgb(214, 46, 46) else Color.rgb(214, 160, 62)
        fill.alpha = (fade * 255).toInt()
        c.drawRoundRect(dst, p.size / 2, p.size / 2, fill)
        fill.color = Color.argb(110, 255, 255, 255)
        fill.alpha = (fade * 110).toInt()
        c.drawRect(-len / 2 + p.size * 0.3f, -p.size * 0.32f, len / 2 - p.size * 0.6f, -p.size * 0.12f, fill)
        fill.color = if (p.variant == 1) Color.rgb(220, 170, 70) else Color.rgb(140, 96, 30)
        fill.alpha = (fade * 255).toInt()
        c.drawRect(len / 2 - p.size * 0.5f, -p.size / 2, len / 2, p.size / 2, fill)
        c.restore()
    }

    private fun drawChunk(c: Canvas, p: Particle, body: Int, edge: Int) {
        val fade = if (p.progress > 0.75f) (1f - p.progress) * 4f else 1f
        c.save()
        c.translate(p.x, p.y)
        c.rotate(p.rot)
        val s = p.size
        path.rewind()
        path.moveTo(-s, -s * 0.6f)
        path.lineTo(s * 0.8f, -s * 0.9f)
        path.lineTo(s, s * 0.5f)
        path.lineTo(-s * 0.4f, s * (0.7f + (p.variant % 3) * 0.2f))
        path.close()
        fill.color = body
        fill.alpha = (Color.alpha(body) * fade).toInt()
        c.drawPath(path, fill)
        stroke.color = edge
        stroke.alpha = (Color.alpha(edge) * fade).toInt()
        stroke.strokeWidth = 0.8f * dp
        c.drawPath(path, stroke)
        if (p.kind == PKind.SHARD || p.kind == PKind.ICE) {
            // a glint that flashes as the piece tumbles
            val g = (sin(Math.toRadians(p.rot.toDouble() * 2.0)).toFloat()).coerceAtLeast(0f)
            stroke.color = Color.WHITE
            stroke.alpha = (g * 255 * fade).toInt()
            stroke.strokeWidth = 1.2f * dp
            c.drawLine(-s * 0.5f, -s * 0.3f, s * 0.4f, -s * 0.55f, stroke)
        }
        c.restore()
    }

    private fun drawStar(c: Canvas, x: Float, y: Float, len: Float, rot: Float, a: Float) {
        if (a <= 0.02f) return
        c.save()
        c.translate(x, y)
        c.rotate(rot)
        stroke.color = Color.rgb(255, 248, 220)
        for (k in 0 until 4) {
            stroke.alpha = (a * 230).toInt()
            stroke.strokeWidth = (if (k % 2 == 0) 2.2f else 1.4f) * dp
            val l = if (k % 2 == 0) len else len * 0.6f
            c.drawLine(-l, 0f, l, 0f, stroke)
            c.rotate(45f)
        }
        c.restore()
    }

    // ---- agents ------------------------------------------------------------------------------

    private val fusePt = FloatArray(2)

    fun drawBomb(c: Canvas, b: Bomb, nowMs: Long) {
        val r = 15f * dp
        val h = b.drop.heightPx
        val urgent = b.fuseMs < 500f
        val pulse = if (urgent) 1f + 0.12f * sin(nowMs / 30f) else 1f
        // shadow on the glass: smaller and fainter while the bomb is high
        val lift = (h / (h + 160f * dp)).coerceIn(0f, 1f)
        val sw = r * (1.05f - 0.45f * lift)
        fill.color = Color.argb((80 * (1f - 0.6f * lift)).toInt(), 0, 0, 0)
        c.drawOval(b.x - sw, b.y + r * 0.78f, b.x + sw, b.y + r * 1.18f, fill)
        // body, squashed for a moment on each landing
        val sq = b.drop.squash * 0.28f
        val by = b.y - h
        val bx = b.x
        WeaponArt.drawBombBody(c, bx, by, r, (1f + sq) * pulse, (1f - sq) * pulse)
        if (urgent && (nowMs / 90) % 2 == 0L) {
            fill.color = Color.argb(110, 230, 30, 20)
            c.drawCircle(bx, by + r * sq, r * pulse * 0.98f, fill)
        }
        // the fuse cord burns down towards the cap
        val frac = (b.fuseMs / b.totalMs).coerceIn(0f, 1f)
        val rr = r * (1f - sq)
        stroke.color = Color.rgb(185, 138, 80)
        stroke.alpha = 255
        stroke.strokeWidth = 2.4f * dp
        var px = 0f
        var py = 0f
        val n = 10
        for (k in 0..n) {
            WeaponArt.bombFuse(k / n.toFloat() * frac, fusePt)
            val qx = bx + fusePt[0] * r
            val qy = by + r * sq + fusePt[1] * rr
            if (k > 0 && frac > 0.02f) c.drawLine(px, py, qx, qy, stroke)
            px = qx; py = qy
        }
        val flicker = 0.75f + 0.25f * sin(nowMs / 23f)
        sprite(c, px, py, 11f * dp * flicker, Color.rgb(255, 200, 80), 1f)
        sprite(c, px, py, 4f * dp, Color.WHITE, 1f)
    }

    /** A paintball in flight (spec 005): a shaded ball of the current colour. */
    fun drawPaintball(c: Canvas, x: Float, y: Float, radius: Float, color: Int) {
        fill.color = Color.argb(60, 0, 0, 0)
        c.drawCircle(x + radius * 0.5f, y + radius * 0.9f, radius, fill)
        // the shadow left the paint half transparent; the ball itself must be solid
        fill.alpha = 255
        fill.shader = RadialGradient(
            x - radius * 0.35f, y - radius * 0.35f, radius * 1.4f,
            intArrayOf(Color.WHITE, color, darker(color)), floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawCircle(x, y, radius, fill)
        fill.shader = null
    }

    /** Light flickering inside a gathering storm cloud (spec 005). */
    fun drawCloudFlicker(c: Canvas, x: Float, y: Float, radius: Float, alpha: Float) {
        if (alpha <= 0f) return
        sprite(c, x, y, radius, Color.rgb(200, 220, 255), alpha)
        sprite(c, x, y, radius * 0.4f, Color.WHITE, alpha)
    }

    private fun darker(color: Int): Int =
        Color.rgb((Color.red(color) * 0.55f).toInt(), (Color.green(color) * 0.55f).toInt(), (Color.blue(color) * 0.55f).toInt())

    fun drawTermite(c: Canvas, t: Termite) {
        val u = dp
        c.save()
        c.translate(t.x, t.y)
        c.rotate(Math.toDegrees(t.heading.toDouble()).toFloat() + 90f)
        // legs: three pairs, alternating swing
        stroke.color = Color.rgb(110, 76, 44)
        stroke.alpha = 255
        stroke.strokeWidth = 1.1f * u
        for (k in 0..2) {
            val baseY = (-1.5f + k * 2.2f) * u
            val swing = sin(t.phase + k * 2.1f) * 2.2f * u
            c.drawLine(0f, baseY, 5.5f * u, baseY + swing + (k - 1) * 2f * u, stroke)
            c.drawLine(0f, baseY, -5.5f * u, baseY - swing + (k - 1) * 2f * u, stroke)
        }
        // antennae
        stroke.strokeWidth = 0.8f * u
        c.drawLine(0f, -6.5f * u, 3f * u, -10f * u, stroke)
        c.drawLine(0f, -6.5f * u, -3f * u, -10f * u, stroke)
        // abdomen, thorax, head
        fill.color = Color.argb(60, 0, 0, 0)
        c.drawOval(-3.4f * u + 1.2f * u, 1.7f * u, 3.4f * u + 1.2f * u, 10.7f * u, fill)
        fill.color = Color.rgb(226, 178, 112)
        c.drawOval(-3.4f * u, 0.5f * u, 3.4f * u, 9.5f * u, fill)
        fill.color = Color.argb(140, 255, 240, 200)
        c.drawOval(-2.2f * u, 1.6f * u, -0.6f * u, 4.4f * u, fill)
        stroke.color = Color.argb(140, 120, 72, 30)
        stroke.strokeWidth = 0.6f * u
        c.drawLine(-2.8f * u, 3.5f * u, 2.8f * u, 3.5f * u, stroke)
        c.drawLine(-2.6f * u, 6f * u, 2.6f * u, 6f * u, stroke)
        fill.color = Color.rgb(206, 150, 88)
        c.drawOval(-2.4f * u, -3f * u, 2.4f * u, 1.5f * u, fill)
        fill.color = Color.rgb(196, 98, 40)
        c.drawCircle(0f, -5f * u, 2.6f * u, fill)
        fill.color = Color.WHITE
        c.drawCircle(-1f * u, -5.6f * u, 0.7f * u, fill)
        c.drawCircle(1f * u, -5.6f * u, 0.7f * u, fill)
        stroke.color = Color.rgb(60, 30, 15)
        stroke.strokeWidth = 0.9f * u
        c.drawLine(-1f * u, -7f * u, -0.3f * u, -8.6f * u, stroke)
        c.drawLine(1f * u, -7f * u, 0.3f * u, -8.6f * u, stroke)
        c.restore()
    }

    fun drawBolt(c: Canvas, b: LiveBolt) {
        val f = (b.lifeMs / b.totalMs).coerceIn(0f, 1f)
        // flicker: brief dim moments make it feel electric
        val flick = if (f in 0.45f..0.55f || f in 0.2f..0.26f) 0.35f else 1f
        val a = f * flick
        drawPoly(c, b.main, Color.rgb(140, 210, 255), (90 * a).toInt(), 11f * dp)
        drawPoly(c, b.main, Color.rgb(200, 235, 255), (170 * a).toInt(), 5f * dp)
        drawPoly(c, b.main, Color.WHITE, (255 * a).toInt(), 2.2f * dp)
        for (br in b.branches) {
            drawPoly(c, br, Color.rgb(140, 210, 255), (70 * a).toInt(), 6f * dp)
            drawPoly(c, br, Color.WHITE, (220 * a).toInt(), 1.3f * dp)
        }
    }

    private fun drawPoly(c: Canvas, l: FloatArray, color: Int, alpha: Int, width: Float) {
        if (alpha <= 0 || l.size < 4) return
        path.rewind()
        path.moveTo(l[0], l[1])
        var i = 2
        while (i < l.size) {
            path.lineTo(l[i], l[i + 1]); i += 2
        }
        stroke.color = color
        stroke.alpha = alpha.coerceIn(0, 255)
        stroke.strokeWidth = width
        c.drawPath(path, stroke)
    }

    /** Laser cut still glowing: hot white-yellow fading to red, revealing the baked slag. */
    fun drawHotLine(c: Canvas, h: HotLine, coolMs: Float) {
        val f = (h.ageMs / coolMs).coerceIn(0f, 1f)
        val a = 1f - f
        stroke.color = lerp(Color.rgb(255, 90, 30), Color.rgb(160, 20, 0), f)
        stroke.alpha = (a * 150).toInt()
        stroke.strokeWidth = 10f * dp
        c.drawLine(h.x0, h.y0, h.x1, h.y1, stroke)
        stroke.color = lerp(Color.rgb(255, 245, 200), Color.rgb(255, 80, 20), f)
        stroke.alpha = (a * 255).toInt()
        stroke.strokeWidth = 3f * dp
        c.drawLine(h.x0, h.y0, h.x1, h.y1, stroke)
    }

    fun drawLaserTip(c: Canvas, x: Float, y: Float, nowMs: Long) {
        val w = 1f + 0.15f * sin(nowMs / 20f)
        sprite(c, x, y, 26f * dp * w, Color.rgb(255, 40, 40), 0.9f)
        sprite(c, x, y, 9f * dp, Color.WHITE, 1f)
    }

    fun drawShockwave(c: Canvas, s: Shockwave, durationMs: Float) {
        val f = (s.ageMs / durationMs).coerceIn(0f, 1f)
        val ease = 1f - (1f - f) * (1f - f)
        stroke.color = s.color
        stroke.alpha = ((1f - f) * 180).toInt()
        stroke.strokeWidth = (1f - f) * 10f * dp + 1f
        c.drawCircle(s.x, s.y, 12f * dp + s.maxR * ease, stroke)
    }

    /** Laser beam from the emitter to the burn point. */
    fun drawBeam(c: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, nowMs: Long) {
        val w = 1f + 0.2f * sin(nowMs / 15f)
        stroke.color = Color.rgb(255, 40, 40)
        stroke.alpha = 110
        stroke.strokeWidth = 9f * dp * w
        c.drawLine(x0, y0, x1, y1, stroke)
        stroke.color = Color.rgb(255, 220, 220)
        stroke.alpha = 255
        stroke.strokeWidth = 2.5f * dp
        c.drawLine(x0, y0, x1, y1, stroke)
        sprite(c, x0, y0, 12f * dp * w, Color.rgb(120, 240, 255), 0.8f)
    }

    /** The water jet from the gun's nozzle to the finger. [wobble] animates the stream edge. */
    fun drawWaterJet(c: Canvas, nx: Float, ny: Float, x: Float, y: Float, nowMs: Long) {
        val wob = 1f + 0.12f * sin(nowMs / 37f)
        stroke.color = Color.rgb(70, 160, 255)
        stroke.alpha = 120
        stroke.strokeWidth = 11f * dp * wob
        c.drawLine(nx, ny, x, y, stroke)
        stroke.color = Color.rgb(200, 235, 255)
        stroke.alpha = 200
        stroke.strokeWidth = 4f * dp
        c.drawLine(nx, ny, x, y, stroke)
        sprite(c, x, y, 26f * dp * wob, Color.rgb(120, 200, 255), 0.5f)
        sprite(c, x, y, 10f * dp, Color.WHITE, 0.7f)
    }

    // ---- spec 004 live effects ----------------------------------------------------------------

    /** A rocket in flight: exhaust glow behind it, then the rocket picture. */
    fun drawRocket(c: Canvas, r: Flyer, nowMs: Long) {
        val x = r.x(true)
        val y = r.y(true)
        val a = Math.toRadians(r.heading.toDouble())
        val bx = x - kotlin.math.cos(a).toFloat() * 46f * dp
        val by = y - kotlin.math.sin(a).toFloat() * 46f * dp
        val flick = 0.8f + 0.2f * sin(nowMs / 17f)
        sprite(c, bx, by, 26f * dp * flick, Color.rgb(255, 140, 40), 0.9f)
        sprite(c, bx, by, 11f * dp * flick, Color.rgb(255, 250, 220), 1f)
        WeaponArt.drawMissile(c, x, y, r.heading, 48f * dp, 14f * dp)
    }

    /** A falling meteor: a fiery halo, then the spinning rock. */
    fun drawMeteor(c: Canvas, m: Flyer, nowMs: Long) {
        val x = m.x(false)
        val y = m.y(false)
        val flick = 0.85f + 0.15f * sin(nowMs / 23f)
        val size = 44f * dp
        sprite(c, x, y, size * 1.25f * flick, Color.rgb(255, 120, 30), 0.75f)
        sprite(c, x, y, size * 0.75f, Color.rgb(255, 230, 150), 0.6f)
        WeaponArt.drawRock(c, x, y, m.spin * m.ageMs / 1000f, size, 0f)
    }

    fun drawGlow(c: Canvas, g: Glow) {
        val f = (g.ageMs / g.lifeMs).coerceIn(0f, 1f)
        sprite(c, g.x, g.y, g.r * (1f + f * 0.2f), g.color, (1f - f) * (1f - f) * 0.75f)
    }

    /** Freeze ray: a pale blue beam with a frosty halo at the end. */
    fun drawFreezeBeam(c: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, nowMs: Long) {
        val w = 1f + 0.18f * sin(nowMs / 19f)
        stroke.color = Color.rgb(120, 210, 255)
        stroke.alpha = 100
        stroke.strokeWidth = 14f * dp * w
        c.drawLine(x0, y0, x1, y1, stroke)
        stroke.color = Color.rgb(220, 245, 255)
        stroke.alpha = 230
        stroke.strokeWidth = 4f * dp
        c.drawLine(x0, y0, x1, y1, stroke)
        sprite(c, x1, y1, 30f * dp * w, Color.rgb(170, 230, 255), 0.6f)
        sprite(c, x1, y1, 10f * dp, Color.WHITE, 0.9f)
        sprite(c, x0, y0, 12f * dp * w, Color.rgb(170, 230, 255), 0.8f)
    }

    companion object {
        private const val EMBER = 0xFFD8401A.toInt()
        private const val GLOW_ORANGE = 0xFFFF7A1E.toInt()
        private const val FLAME_YELLOW = 0xFFFFC43A.toInt()
        private const val FLAME_ORANGE = 0xFFFF8A24.toInt()
        private const val FLAME_CORE = 0xFFFFF6C8.toInt()
        private const val ACID_GLOW = 0xFF7CFF3A.toInt()
        private const val VOID_PURPLE = 0xFF7A2CFF.toInt()
        /** Paint blaster colours; spec 007 US3 picks one at random for every shot. */
        val PAINT_COLORS = intArrayOf(
            Color.rgb(255, 64, 129), Color.rgb(46, 196, 255), Color.rgb(255, 210, 63),
            Color.rgb(87, 217, 106), Color.rgb(170, 110, 255), Color.rgb(255, 128, 40),
        )

        fun lerp(a: Int, b: Int, t: Float): Int {
            val k = t.coerceIn(0f, 1f)
            return Color.argb(
                (Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * k).toInt(),
                (Color.red(a) + (Color.red(b) - Color.red(a)) * k).toInt(),
                (Color.green(a) + (Color.green(b) - Color.green(a)) * k).toInt(),
                (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k).toInt(),
            )
        }
    }
}
