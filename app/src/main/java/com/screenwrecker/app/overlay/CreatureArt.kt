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

/**
 * Animals (spec 007), drawn live each frame from vector paths: no image files
 * (constitution principle II). Birds are about 30 dp long. (The monster was removed in spec 009.)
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

    companion object {
        private const val OUTLINE = 0xFF231710.toInt()
        const val PECK_MS = 150f
    }
}
