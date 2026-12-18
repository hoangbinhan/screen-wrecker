package com.screenwrecker.app.overlay

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.screenwrecker.app.core.sim.Bird
import kotlin.math.PI
import kotlin.math.sin

/** A monster bite in progress (spec 007 US5.2). */
class Chomp(val x: Float, val y: Float, val r: Float, val seed: Int) {
    var ageMs = 0f
    var bitten = false

    companion object {
        const val OPEN_MS = 210f
        const val SNAP_MS = 70f
        const val HOLD_MS = 260f
        const val SINK_MS = 260f
        const val BITE_AT = OPEN_MS + SNAP_MS
        const val TOTAL_MS = OPEN_MS + SNAP_MS + HOLD_MS + SINK_MS
    }
}

/**
 * Animals and monsters (spec 007), drawn live each frame from vector paths: no image files
 * (constitution principle II). Birds are about 30 dp long, the monster jaws scale with the bite.
 */
class CreatureArt(private val dp: Float) {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val path = Path()

    // ---- bird --------------------------------------------------------------------------------

    /** A sparrow: brown back, cream belly, chestnut cap, orange beak. Faces its flight direction. */
    fun drawBird(c: Canvas, b: Bird) {
        val s = dp * 1.05f
        // shadow on the glass: right under the feet when standing, further away in flight
        fill.shader = null
        fill.color = Color.argb(if (b.grounded) 70 else 40, 0, 0, 0)
        val lift = if (b.grounded) 0f else 14f * s
        c.drawOval(b.x - 10f * s + lift * 0.5f, b.y + 9f * s + lift, b.x + 10f * s + lift * 0.5f, b.y + 13f * s + lift, fill)

        c.save()
        c.translate(b.x, b.y)
        if (!b.facingRight) c.scale(-1f, 1f)
        c.scale(s, s)
        // peck: the bird tips forward over its feet
        val bob = if (b.grounded && b.peckAgeMs < PECK_MS) sin(PI.toFloat() * b.peckAgeMs / PECK_MS) else 0f
        c.rotate(28f * bob, 2f, 10f)
        val beat = if (b.grounded) 0f else sin(b.flap * 2f * PI.toFloat())

        line.color = OUTLINE
        line.strokeWidth = 1.1f
        // far wing behind the body
        if (!b.grounded) wing(c, beat * 0.8f, 0xFF6E4626.toInt())
        // tail
        path.rewind()
        path.moveTo(-10f, -2f); path.lineTo(-21f, -7f); path.lineTo(-22f, -3f); path.lineTo(-20f, 1f); path.lineTo(-10f, 3f); path.close()
        fill.color = 0xFF5E3D22.toInt()
        c.drawPath(path, fill)
        c.drawPath(path, line)
        // legs
        if (b.grounded) {
            line.color = 0xFFD9893A.toInt()
            line.strokeWidth = 1.4f
            c.drawLine(-1f, 5f, -2f, 11f, line)
            c.drawLine(3f, 5f, 4f, 11f, line)
            c.drawLine(-4f, 11f, 1f, 11f, line)
            c.drawLine(2f, 11f, 7f, 11f, line)
            line.color = OUTLINE
            line.strokeWidth = 1.1f
        }
        // body with a light belly
        fill.shader = LinearGradient(0f, -8f, 0f, 8f, 0xFFB07A48.toInt(), 0xFF7A4E2A.toInt(), Shader.TileMode.CLAMP)
        c.drawOval(-13f, -8f, 9f, 7f, fill)
        fill.shader = null
        fill.color = 0xFFF2E3C6.toInt()
        c.drawOval(-6f, -1f, 9f, 7f, fill)
        c.drawOval(-13f, -8f, 9f, 7f, line)
        // folded wing with stripes
        if (b.grounded) {
            fill.color = 0xFF7E5230.toInt()
            c.drawOval(-14f, -6f, 3f, 2f, fill)
            c.drawOval(-14f, -6f, 3f, 2f, line)
            line.color = 0xFFE8CFA0.toInt()
            line.strokeWidth = 1f
            c.drawLine(-11f, -3f, -2f, -4f, line)
            c.drawLine(-12f, -1f, -4f, -1f, line)
            line.color = OUTLINE
            line.strokeWidth = 1.1f
        } else {
            wing(c, beat, 0xFF8C5C34.toInt())
        }
        // head
        fill.color = 0xFF9A6A3E.toInt()
        c.drawCircle(9f, -8f, 6.2f, fill)
        fill.color = 0xFF7A3E1E.toInt() // chestnut cap
        c.drawArc(3f, -14.2f, 15f, -2f, 190f, 160f, false, fill)
        fill.color = 0xFFF2E3C6.toInt() // cheek
        c.drawOval(7.5f, -7f, 13.5f, -3f, fill)
        c.drawCircle(9f, -8f, 6.2f, line)
        // beak
        path.rewind()
        path.moveTo(14.2f, -9.6f); path.lineTo(20f, -7.6f); path.lineTo(14.2f, -5.8f); path.close()
        fill.color = 0xFFF2A033.toInt()
        c.drawPath(path, fill)
        line.strokeWidth = 0.8f
        c.drawPath(path, line)
        // eye
        fill.color = OUTLINE
        c.drawCircle(11.4f, -9.2f, 1.5f, fill)
        fill.color = Color.WHITE
        c.drawCircle(11.9f, -9.7f, 0.5f, fill)
        c.restore()
    }

    /** One wing hinged at the shoulder; [beat] -1..1 swings it from down to up. */
    private fun wing(c: Canvas, beat: Float, color: Int) {
        c.save()
        c.scale(1f, if (beat >= 0f) 0.25f + 0.75f * beat else 0.25f + 0.6f * beat, 0f, -3f)
        path.rewind()
        path.moveTo(-8f, -3f)
        path.quadTo(-16f, -14f, -12f, -22f)
        path.quadTo(-4f, -18f, 3f, -4f)
        path.close()
        fill.color = color
        c.drawPath(path, fill)
        line.strokeWidth = 1f
        c.drawPath(path, line)
        line.color = 0x66FFFFFF
        c.drawLine(-9f, -8f, -3f, -7f, line)
        c.drawLine(-10f, -13f, -5f, -12f, line)
        line.color = OUTLINE
        line.strokeWidth = 1.1f
        c.restore()
    }

    // ---- monster jaws ------------------------------------------------------------------------

    /**
     * A green monster bursts out of the glass, opens wide and snaps shut (spec 007 US5.2).
     * [ch].r is the bite radius; the head is a bit wider than the bite.
     */
    fun drawJaws(c: Canvas, ch: Chomp) {
        val t = ch.ageMs
        val open = when {
            t < Chomp.OPEN_MS -> easeOut(t / Chomp.OPEN_MS)
            t < Chomp.BITE_AT -> 1f - (t - Chomp.OPEN_MS) / Chomp.SNAP_MS
            else -> 0f
        }
        val grow = 0.55f + 0.45f * easeOut((t / 140f).coerceAtMost(1f))
        val sink = ((t - Chomp.BITE_AT - Chomp.HOLD_MS) / Chomp.SINK_MS).coerceIn(0f, 1f)
        val alpha = ((1f - sink) * 255).toInt()
        if (alpha <= 0) return
        val s = ch.r / 50f * grow
        // a little shake on the bite
        val shake = if (t > Chomp.BITE_AT && t < Chomp.BITE_AT + 120f) sin(t * 0.9f) * 2.5f * dp else 0f
        c.saveLayerAlpha(ch.x - 120f * s * 1.4f, ch.y - 120f * s * 1.4f, ch.x + 120f * s * 1.4f, ch.y + 120f * s * 1.4f + sink * 40f * dp, alpha)
        c.translate(ch.x + shake, ch.y + sink * 30f * dp)
        c.scale(s, s)
        val gap = open * 44f

        // the dark hole it comes out of
        fill.shader = RadialGradient(0f, 0f, 80f, intArrayOf(0x99000000.toInt(), 0x00000000), null, Shader.TileMode.CLAMP)
        c.drawOval(-80f, -60f, 80f, 60f, fill)
        fill.shader = null

        // mouth inside
        if (gap > 1f) {
            fill.color = 0xFF5A0E18.toInt()
            c.drawOval(-52f, -gap / 2f - 6f, 52f, gap / 2f + 6f, fill)
            fill.color = 0xFF2A0408.toInt()
            c.drawOval(-30f, -gap / 3f, 30f, gap / 3f, fill)
            fill.color = 0xFFE0607A.toInt() // tongue
            c.drawOval(-26f, gap / 2f - 14f, 22f, gap / 2f + 4f, fill)
        }

        line.color = OUTLINE
        line.strokeWidth = 3f
        // lower jaw, teeth pointing up
        c.save()
        c.translate(0f, gap / 2f)
        path.rewind()
        path.moveTo(-60f, 0f)
        path.cubicTo(-56f, 38f, 56f, 38f, 60f, 0f)
        path.close()
        fill.shader = LinearGradient(0f, 0f, 0f, 34f, 0xFF4FA332.toInt(), 0xFF2A6A1A.toInt(), Shader.TileMode.CLAMP)
        c.drawPath(path, fill)
        fill.shader = null
        teeth(c, -50f, 50f, 6, up = true, offset = 0.5f)
        c.drawPath(path, line)
        c.restore()

        // upper jaw: the head, teeth pointing down
        c.save()
        c.translate(0f, -gap / 2f)
        path.rewind()
        path.moveTo(-64f, 0f)
        path.cubicTo(-66f, -70f, 66f, -70f, 64f, 0f)
        path.close()
        fill.shader = LinearGradient(0f, -56f, 0f, 0f, 0xFF7DDB4E.toInt(), 0xFF3C8C25.toInt(), Shader.TileMode.CLAMP)
        c.drawPath(path, fill)
        fill.shader = null
        // spots
        fill.color = 0x553A7A1E
        c.drawCircle(-36f, -30f, 7f, fill)
        c.drawCircle(30f, -38f, 5f, fill)
        c.drawCircle(44f, -16f, 4f, fill)
        teeth(c, -54f, 54f, 7, up = false, offset = 0f)
        c.drawPath(path, line)
        // horns
        for (sx in floatArrayOf(-1f, 1f)) {
            path.rewind()
            path.moveTo(sx * 30f, -46f)
            path.quadTo(sx * 44f, -72f, sx * 56f, -70f)
            path.quadTo(sx * 46f, -58f, sx * 44f, -40f)
            path.close()
            fill.color = 0xFFF4E6C0.toInt()
            c.drawPath(path, fill)
            line.strokeWidth = 2.5f
            c.drawPath(path, line)
        }
        // angry eyes
        for (sx in floatArrayOf(-1f, 1f)) {
            fill.color = 0xFFFFE04A.toInt()
            c.drawCircle(sx * 22f, -28f, 11f, fill)
            line.strokeWidth = 2.5f
            c.drawCircle(sx * 22f, -28f, 11f, line)
            fill.color = OUTLINE
            c.drawOval(sx * 22f - 2.6f, -36f, sx * 22f + 2.6f, -20f, fill)
            fill.color = Color.WHITE
            c.drawCircle(sx * 22f - 4f, -32f, 2.4f, fill)
            line.strokeWidth = 4f
            c.drawLine(sx * 8f, -38f, sx * 34f, -44f, line)
        }
        c.restore()
        c.restore()
    }

    /** A row of [n] white fangs between [x0] and [x1] on the jaw line. */
    private fun teeth(c: Canvas, x0: Float, x1: Float, n: Int, up: Boolean, offset: Float) {
        val w = (x1 - x0) / n
        val dir = if (up) -1f else 1f
        for (k in 0 until n) {
            val cx = x0 + (k + 0.5f + offset * 0.5f) * w
            if (cx > x1) continue
            val big = k == 1 || k == n - 2
            val h = if (big) 20f else 13f
            path.rewind()
            path.moveTo(cx - w * 0.45f, 0f)
            path.lineTo(cx, dir * h)
            path.lineTo(cx + w * 0.45f, 0f)
            path.close()
            fill.color = 0xFFFFFBEA.toInt()
            c.drawPath(path, fill)
            line.strokeWidth = 1.8f
            c.drawPath(path, line)
        }
        line.strokeWidth = 3f
    }

    private fun easeOut(t: Float): Float {
        val k = t.coerceIn(0f, 1f)
        return 1f - (1f - k) * (1f - k)
    }

    companion object {
        private const val OUTLINE = 0xFF231710.toInt()
        const val PECK_MS = 150f
    }
}
