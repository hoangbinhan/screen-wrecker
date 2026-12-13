package com.hoangbinhan.screenwrecker.overlay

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
import com.hoangbinhan.screenwrecker.core.sim.PKind
import com.hoangbinhan.screenwrecker.core.sim.Particle
import com.hoangbinhan.screenwrecker.core.sim.Termite
import kotlin.math.sin
import kotlin.math.sqrt

/** Live (animated) things that are not baked: particles, bombs, termites, bolts, glows. */
class Bomb(val x: Float, val y: Float, var fuseMs: Float, val totalMs: Float) {
    var nextTickMs = fuseMs
}

class LiveBolt(val main: FloatArray, val branches: List<FloatArray>, var lifeMs: Float, val totalMs: Float)

class HotLine(val x0: Float, val y0: Float, val x1: Float, val y1: Float) {
    var ageMs = 0f
}

class Shockwave(val x: Float, val y: Float, val maxR: Float) {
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
                }
                PKind.SHELL -> drawShell(c, p)
                PKind.DEBRIS -> drawChunk(c, p, Color.rgb(48, 46, 44), Color.argb(160, 140, 140, 140))
                PKind.SHARD -> drawChunk(c, p, Color.argb(170, 235, 245, 255), Color.argb(230, 255, 255, 255))
                PKind.WATER -> {
                    sprite(c, p.x, p.y, p.size * 1.6f, Color.rgb(90, 180, 255), (1f - t) * 0.55f)
                    sprite(c, p.x, p.y, p.size * 0.6f, Color.rgb(225, 245, 255), (1f - t) * 0.9f)
                }
            }
        }
    }

    private fun drawShell(c: Canvas, p: Particle) {
        val fade = if (p.progress > 0.8f) (1f - p.progress) * 5f else 1f
        c.save()
        c.translate(p.x, p.y)
        c.rotate(p.rot)
        val len = p.size * 2.3f
        dst.set(-len / 2, -p.size / 2, len / 2, p.size / 2)
        fill.color = Color.rgb(214, 160, 62)
        fill.alpha = (fade * 255).toInt()
        c.drawRoundRect(dst, p.size / 2, p.size / 2, fill)
        fill.color = Color.rgb(140, 96, 30)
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
        c.restore()
    }

    // ---- agents ------------------------------------------------------------------------------

    fun drawBomb(c: Canvas, b: Bomb, nowMs: Long) {
        val r = 15f * dp
        val urgent = b.fuseMs < 500f
        val pulse = if (urgent) 1f + 0.12f * sin(nowMs / 30f) else 1f
        // shadow
        fill.color = Color.argb(70, 0, 0, 0)
        c.drawOval(b.x - r, b.y + r * 0.7f, b.x + r, b.y + r * 1.2f, fill)
        // body
        fill.color = if (urgent && (nowMs / 90) % 2 == 0L) Color.rgb(120, 20, 20) else Color.rgb(30, 30, 36)
        c.drawCircle(b.x, b.y, r * pulse, fill)
        fill.color = Color.argb(90, 255, 255, 255)
        c.drawCircle(b.x - r * 0.38f, b.y - r * 0.38f, r * 0.22f, fill)
        // cap
        fill.color = Color.rgb(70, 70, 78)
        c.drawRect(b.x - r * 0.3f, b.y - r * 1.15f, b.x + r * 0.3f, b.y - r * 0.85f, fill)
        // fuse burns down
        val frac = (b.fuseMs / b.totalMs).coerceIn(0f, 1f)
        val sx = b.x
        val sy = b.y - r * 1.15f
        val ex = sx + 12f * dp * frac
        val ey = sy - 14f * dp * frac
        stroke.color = Color.rgb(200, 176, 138)
        stroke.alpha = 255
        stroke.strokeWidth = 2.2f * dp
        if (frac > 0.02f) c.drawLine(sx, sy, ex, ey, stroke)
        val flicker = 0.75f + 0.25f * sin(nowMs / 23f)
        sprite(c, ex, ey, 11f * dp * flicker, Color.rgb(255, 200, 80), 1f)
        sprite(c, ex, ey, 4f * dp, Color.WHITE, 1f)
    }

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
        fill.color = Color.argb(235, 236, 214, 170)
        c.drawOval(-3.4f * u, 0.5f * u, 3.4f * u, 9.5f * u, fill)
        stroke.color = Color.argb(120, 150, 120, 80)
        stroke.strokeWidth = 0.6f * u
        c.drawLine(-2.8f * u, 3.5f * u, 2.8f * u, 3.5f * u, stroke)
        c.drawLine(-2.6f * u, 6f * u, 2.6f * u, 6f * u, stroke)
        fill.color = Color.rgb(214, 182, 132)
        c.drawOval(-2.4f * u, -3f * u, 2.4f * u, 1.5f * u, fill)
        fill.color = Color.rgb(160, 84, 40)
        c.drawCircle(0f, -5f * u, 2.6f * u, fill)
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
        stroke.color = Color.WHITE
        stroke.alpha = ((1f - f) * 180).toInt()
        stroke.strokeWidth = (1f - f) * 10f * dp + 1f
        c.drawCircle(s.x, s.y, 18f * dp + s.maxR * f, stroke)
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

    companion object {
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
