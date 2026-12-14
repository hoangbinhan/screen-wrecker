package com.hoangbinhan.screenwrecker.overlay

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.hoangbinhan.screenwrecker.core.geometry.CrackGenerator
import com.hoangbinhan.screenwrecker.core.geometry.Shapes

/**
 * Bakes permanent damage into the damage bitmap. Everything is drawn from code: no image assets
 * (constitution principle II).
 */
class MarkPainter(private val dp: Float) {

    private val path = Path()

    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.argb(120, 0, 0, 0)
    }
    private val light = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.argb(230, 255, 255, 255)
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val gradientPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun polyPath(lines: List<FloatArray>, closed: Boolean = false): Path {
        path.rewind()
        for (l in lines) appendPoly(l, closed)
        return path
    }

    private fun appendPoly(l: FloatArray, closed: Boolean) {
        if (l.size < 4) return
        path.moveTo(l[0], l[1])
        var i = 2
        while (i < l.size) {
            path.lineTo(l[i], l[i + 1])
            i += 2
        }
        if (closed) path.close()
    }

    /** Glass crack: dark shadow line under a bright hairline, so it reads on light and dark wallpapers. */
    fun crack(c: Canvas, crack: CrackGenerator.Crack, thickness: Float = 1f) {
        val p = polyPath(crack.spokes)
        shadow.strokeWidth = 2.8f * dp * thickness
        light.strokeWidth = 1.1f * dp * thickness
        c.drawPath(p, shadow)
        c.drawPath(p, light)
        val r = polyPath(crack.rings)
        shadow.strokeWidth = 2.2f * dp * thickness
        light.strokeWidth = 0.9f * dp * thickness
        c.drawPath(r, shadow)
        c.drawPath(r, light)
    }

    /** Pulverized centre of an impact. */
    fun dent(c: Canvas, x: Float, y: Float, r: Float, darkness: Float = 1f) {
        gradientPaint.shader = RadialGradient(
            x, y, r,
            intArrayOf(Color.argb((150 * darkness).toInt(), 10, 10, 12), Color.argb((60 * darkness).toInt(), 30, 30, 34), Color.TRANSPARENT),
            floatArrayOf(0f, 0.6f, 1f),
            Shader.TileMode.CLAMP,
        )
        c.drawCircle(x, y, r, gradientPaint)
        gradientPaint.shader = null
        fill.color = Color.argb(150, 255, 255, 255)
        c.drawCircle(x, y, r * 0.28f, fill)
        fill.color = Color.argb(200, 255, 255, 255)
        c.drawCircle(x + r * 0.35f, y - r * 0.2f, r * 0.08f, fill)
        c.drawCircle(x - r * 0.25f, y + r * 0.3f, r * 0.06f, fill)
    }

    fun bulletHole(c: Canvas, x: Float, y: Float, r: Float, cracks: CrackGenerator.Crack) {
        crack(c, cracks, 0.7f)
        gradientPaint.shader = RadialGradient(
            x, y, r * 2.4f,
            intArrayOf(Color.argb(110, 0, 0, 0), Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP,
        )
        c.drawCircle(x, y, r * 2.4f, gradientPaint)
        gradientPaint.shader = null
        fill.color = Color.rgb(28, 28, 30)
        c.drawCircle(x, y, r, fill)
        stroke.color = Color.argb(170, 170, 170, 175)
        stroke.strokeWidth = 1.2f * dp
        c.drawCircle(x, y, r + 0.6f * dp, stroke)
        fill.color = Color.BLACK
        c.drawCircle(x, y, r * 0.55f, fill)
        fill.color = Color.argb(150, 255, 255, 255)
        c.drawCircle(x - r * 0.35f, y - r * 0.35f, r * 0.16f, fill)
    }

    /** Soot. Low [strength] values stack up nicely when called repeatedly (flamethrower). */
    fun scorch(c: Canvas, x: Float, y: Float, r: Float, strength: Float) {
        val s = strength.coerceIn(0f, 1f)
        gradientPaint.shader = RadialGradient(
            x, y, r,
            intArrayOf(
                Color.argb((255 * s).toInt(), 16, 9, 5),
                Color.argb((175 * s).toInt(), 34, 20, 10),
                Color.argb((60 * s).toInt(), 60, 40, 20),
                Color.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.45f, 0.75f, 1f),
            Shader.TileMode.CLAMP,
        )
        c.drawCircle(x, y, r, gradientPaint)
        gradientPaint.shader = null
    }

    /** Cooled laser cut. */
    fun slag(c: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, w: Float) {
        stroke.color = Color.argb(150, 70, 30, 10)
        stroke.strokeWidth = w * 1.8f
        c.drawLine(x0, y0, x1, y1, stroke)
        stroke.color = Color.argb(240, 22, 8, 3)
        stroke.strokeWidth = w
        c.drawLine(x0, y0, x1, y1, stroke)
        stroke.color = Color.argb(220, 0, 0, 0)
        stroke.strokeWidth = w * 0.4f
        c.drawLine(x0, y0, x1, y1, stroke)
    }

    /** Ragged chainsaw tear along a zigzag. */
    fun sawCut(c: Canvas, zigzag: FloatArray, w: Float) {
        path.rewind()
        appendPoly(zigzag, false)
        stroke.color = Color.argb(190, 110, 110, 112)
        stroke.strokeWidth = w * 2f
        c.drawPath(path, stroke)
        stroke.color = Color.argb(245, 12, 12, 12)
        stroke.strokeWidth = w
        c.drawPath(path, stroke)
        stroke.color = Color.argb(160, 255, 255, 255)
        stroke.strokeWidth = 0.7f * dp
        c.drawPath(path, stroke)
    }

    /** Termite bite: a chewed hole with a woody rim. */
    fun bite(c: Canvas, outline: FloatArray) {
        path.rewind()
        appendPoly(outline, true)
        fill.color = Color.argb(240, 18, 13, 8)
        c.drawPath(path, fill)
        stroke.color = Color.argb(210, 140, 96, 52)
        stroke.strokeWidth = 1.3f * dp
        c.drawPath(path, stroke)
    }

    /** A squashed bug. [burnt] gives the charred mark left by fire, laser and lightning. */
    fun splat(c: Canvas, s: Shapes.Splat, burnt: Boolean = false) {
        path.rewind()
        appendPoly(s.outline, true)
        fill.color = if (burnt) Color.argb(235, 34, 24, 18) else Color.argb(225, 190, 200, 90)
        c.drawPath(path, fill)
        stroke.color = if (burnt) Color.argb(200, 90, 50, 20) else Color.argb(220, 100, 110, 40)
        stroke.strokeWidth = 1.4f * dp
        c.drawPath(path, stroke)
        fill.color = if (burnt) Color.argb(220, 20, 14, 10) else Color.argb(225, 175, 186, 80)
        for (d in s.droplets) c.drawCircle(d[0], d[1], d[2], fill)
    }

    private val eraser = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_OUT)
    }

    /** Water: washes damage away with a soft round brush ([strength] 0..1 per dab). */
    fun wash(c: Canvas, x: Float, y: Float, r: Float, strength: Float) {
        val a = (strength.coerceIn(0f, 1f) * 255).toInt()
        eraser.shader = RadialGradient(
            x, y, r,
            intArrayOf(Color.argb(a, 0, 0, 0), Color.argb(a * 3 / 4, 0, 0, 0), Color.TRANSPARENT),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        c.drawCircle(x, y, r, eraser)
        eraser.shader = null
    }

    /** Faint scorched streak left by a lightning bolt. */
    fun boltStreak(c: Canvas, line: FloatArray) {
        path.rewind()
        appendPoly(line, false)
        stroke.color = Color.argb(55, 0, 0, 0)
        stroke.strokeWidth = 3f * dp
        c.drawPath(path, stroke)
    }

    // ---- spec 004 marks ---------------------------------------------------------------------

    /**
     * Wet paint: a glossy blob in [color] with drips running down. Drips are (x, y, length, width)
     * groups in [drips].
     */
    fun paint(c: Canvas, outline: FloatArray, color: Int, drips: FloatArray) {
        path.rewind()
        appendPoly(outline, true)
        fill.color = color
        c.drawPath(path, fill)
        // darker rim so the colour reads on bright wallpapers
        stroke.color = darker(color, 0.7f)
        stroke.alpha = 150
        stroke.strokeWidth = 1.2f * dp
        c.drawPath(path, stroke)
        var i = 0
        while (i + 3 < drips.size) {
            val x = drips[i]
            val y = drips[i + 1]
            val len = drips[i + 2]
            val w = drips[i + 3]
            stroke.color = color
            stroke.strokeWidth = w
            c.drawLine(x, y, x, y + len, stroke)
            fill.color = color
            c.drawCircle(x, y + len, w * 0.75f, fill)
            fill.color = Color.argb(110, 255, 255, 255)
            c.drawCircle(x - w * 0.2f, y + len - w * 0.2f, w * 0.22f, fill)
            i += 4
        }
        // glossy highlight
        if (outline.size >= 4) {
            var cx = 0f
            var cy = 0f
            var n = 0
            var k = 0
            while (k + 1 < outline.size) {
                cx += outline[k]; cy += outline[k + 1]; n++; k += 2
            }
            cx /= n; cy /= n
            fill.color = Color.argb(90, 255, 255, 255)
            c.drawOval(cx - 6f * dp, cy - 7f * dp, cx + 1f * dp, cy - 3f * dp, fill)
        }
    }

    /** Frost: a pale icy haze with fern-like crystals. [crystals] are line segments x0,y0,x1,y1. */
    fun frost(c: Canvas, x: Float, y: Float, r: Float, strength: Float, crystals: FloatArray) {
        val s = strength.coerceIn(0f, 1f)
        gradientPaint.shader = RadialGradient(
            x, y, r,
            intArrayOf(
                Color.argb((200 * s).toInt(), 236, 248, 255),
                Color.argb((140 * s).toInt(), 190, 228, 255),
                Color.argb((50 * s).toInt(), 160, 210, 255),
                Color.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.4f, 0.75f, 1f),
            Shader.TileMode.CLAMP,
        )
        c.drawCircle(x, y, r, gradientPaint)
        gradientPaint.shader = null
        stroke.strokeWidth = 1.6f * dp
        stroke.color = Color.argb(70, 40, 90, 140)
        var i = 0
        while (i + 3 < crystals.size) {
            c.drawLine(crystals[i], crystals[i + 1] + 0.8f * dp, crystals[i + 2], crystals[i + 3] + 0.8f * dp, stroke)
            i += 4
        }
        stroke.strokeWidth = 1f * dp
        stroke.color = Color.argb(235, 255, 255, 255)
        i = 0
        while (i + 3 < crystals.size) {
            c.drawLine(crystals[i], crystals[i + 1], crystals[i + 2], crystals[i + 3], stroke)
            i += 4
        }
    }

    /** One deep claw gouge from (x0, y0) to (x1, y1), [w] wide in the middle. */
    fun gouge(c: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, w: Float) {
        // thin lit edge on the upper-left side, then the dark cut
        val o = w * 0.75f
        stroke.color = Color.argb(150, 255, 255, 255)
        stroke.strokeWidth = 0.9f * dp
        c.drawLine(x0 - o, y0 - o, x1 - o, y1 - o, stroke)
        stroke.color = Color.argb(245, 14, 10, 12)
        stroke.strokeWidth = w
        c.drawLine(x0, y0, x1, y1, stroke)
        stroke.color = Color.argb(150, 120, 30, 40)
        stroke.strokeWidth = w * 0.35f
        c.drawLine(x0, y0, x1, y1, stroke)
    }

    /** Meteor or rocket crater: dark pit, raised pale rim, charred halo. */
    fun crater(c: Canvas, x: Float, y: Float, r: Float) {
        scorch(c, x, y, r * 2.2f, 0.85f)
        gradientPaint.shader = RadialGradient(
            x, y, r,
            intArrayOf(Color.argb(250, 8, 6, 6), Color.argb(240, 24, 18, 16), Color.argb(230, 70, 58, 52), Color.argb(0, 70, 58, 52)),
            floatArrayOf(0f, 0.55f, 0.85f, 1f),
            Shader.TileMode.CLAMP,
        )
        c.drawCircle(x, y, r, gradientPaint)
        gradientPaint.shader = null
        // lit rim on the top-left, shaded rim on the bottom-right
        stroke.strokeWidth = r * 0.16f
        stroke.color = Color.argb(150, 210, 200, 190)
        c.drawArc(x - r * 0.8f, y - r * 0.8f, x + r * 0.8f, y + r * 0.8f, 160f, 140f, false, stroke)
        stroke.color = Color.argb(160, 0, 0, 0)
        c.drawArc(x - r * 0.8f, y - r * 0.8f, x + r * 0.8f, y + r * 0.8f, -20f, 140f, false, stroke)
    }

    private fun darker(color: Int, k: Float) = Color.argb(
        Color.alpha(color), (Color.red(color) * k).toInt(), (Color.green(color) * k).toInt(), (Color.blue(color) * k).toInt(),
    )
}
