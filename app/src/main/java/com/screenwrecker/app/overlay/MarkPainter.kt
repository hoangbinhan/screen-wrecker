package com.screenwrecker.app.overlay

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.screenwrecker.app.core.geometry.CrackGenerator
import com.screenwrecker.app.core.geometry.Geo
import com.screenwrecker.app.core.geometry.Shapes
import com.screenwrecker.app.core.geometry.chance
import com.screenwrecker.app.core.geometry.range
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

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

    /**
     * Spec 007 US1: a rocket or meteor punches a ragged hole through the glass. Uneven soot in
     * several puffs, a crushed ring with short radial cracks and broken ring pieces, the jagged
     * hole with a deeper inner pit, lit broken-glass edges and chips. No circles.
     */
    fun crater(c: Canvas, x: Float, y: Float, r: Float, rng: Random = Random((x * 31f + y).toInt())) {
        // uneven soot: one main puff and a few offset ones
        scorch(c, x, y, r * 1.9f, 0.6f)
        repeat(4 + rng.nextInt(3)) {
            val a = rng.nextFloat() * Geo.TAU
            val d = r * rng.range(0.4f, 1.3f)
            scorch(c, x + cos(a) * d, y + sin(a) * d, r * rng.range(0.9f, 1.7f), rng.range(0.25f, 0.5f))
        }
        // crushed glass ring: a milky haze broken by short radial cracks and pieces of ring
        gradientPaint.shader = RadialGradient(
            x, y, r * 1.7f,
            intArrayOf(Color.argb(70, 235, 235, 240), Color.argb(40, 220, 220, 228), Color.TRANSPARENT),
            floatArrayOf(0.45f, 0.7f, 1f),
            Shader.TileMode.CLAMP,
        )
        c.drawCircle(x, y, r * 1.7f, gradientPaint)
        gradientPaint.shader = null
        val cracks = ArrayList<FloatArray>()
        val n = 16 + rng.nextInt(10)
        for (k in 0 until n) {
            val a = rng.nextFloat() * Geo.TAU
            val r0 = r * rng.range(0.7f, 0.95f)
            val r1 = r0 + r * rng.range(0.25f, 0.85f)
            val bend = rng.range(-0.12f, 0.12f)
            cracks += floatArrayOf(
                x + cos(a) * r0, y + sin(a) * r0,
                x + cos(a + bend) * (r0 + r1) / 2f, y + sin(a + bend) * (r0 + r1) / 2f,
                x + cos(a - bend * 0.5f) * r1, y + sin(a - bend * 0.5f) * r1,
            )
        }
        repeat(3 + rng.nextInt(3)) {
            val rr = r * rng.range(1.15f, 1.6f)
            val a0 = rng.nextFloat() * Geo.TAU
            val span = rng.range(0.4f, 1.1f)
            val seg = 5
            val arc = FloatArray((seg + 1) * 2)
            for (s in 0..seg) {
                val a = a0 + span * s / seg
                val j = rr * rng.range(0.96f, 1.04f)
                arc[s * 2] = x + cos(a) * j
                arc[s * 2 + 1] = y + sin(a) * j
            }
            cracks += arc
        }
        val cp = polyPath(cracks)
        shadow.strokeWidth = 2.2f * dp
        light.strokeWidth = 0.9f * dp
        c.drawPath(cp, shadow)
        c.drawPath(cp, light)
        punch(c, Shapes.jaggedHole(x, y, r, rng), x, y, r, rng)
    }

    /**
     * A hole through the glass with [outline]: near-black opening, a darker pit set down-right for
     * depth, a charred border, lit edges on some sides like broken glass, and little chips.
     */
    private fun punch(c: Canvas, outline: FloatArray, x: Float, y: Float, r: Float, rng: Random) {
        path.rewind()
        appendPoly(outline, true)
        // charred border just outside the opening
        stroke.color = Color.argb(200, 38, 26, 18)
        stroke.strokeWidth = 3.2f * dp
        c.drawPath(path, stroke)
        fill.color = Color.argb(250, 14, 11, 11)
        c.drawPath(path, fill)
        // inner pit: the same shape, smaller, shifted away from the light
        val inner = FloatArray(outline.size)
        val ox = r * 0.1f
        val oy = r * 0.14f
        var i = 0
        val k0 = rng.range(0.52f, 0.62f)
        while (i + 1 < outline.size) {
            val k = k0 + rng.range(-0.025f, 0.025f)
            inner[i] = x + ox + (outline[i] - x) * k
            inner[i + 1] = y + oy + (outline[i + 1] - y) * k
            i += 2
        }
        path.rewind()
        appendPoly(inner, true)
        fill.color = Color.argb(255, 2, 2, 3)
        c.drawPath(path, fill)
        // broken glass edges catching the light, mostly on the top-left sides
        val pts = outline.size / 2
        light.strokeWidth = 1.1f * dp
        shadow.strokeWidth = 1.6f * dp
        for (k in 0 until pts) {
            val x0 = outline[k * 2]
            val y0 = outline[k * 2 + 1]
            val x1 = outline[((k + 1) % pts) * 2]
            val y1 = outline[((k + 1) % pts) * 2 + 1]
            val mx = (x0 + x1) / 2f - x
            val my = (y0 + y1) / 2f - y
            val lit = (-mx - my) > 0f
            if (lit && rng.chance(0.75f) || !lit && rng.chance(0.2f)) {
                // a thin bright bevel just outside the edge
                val len = kotlin.math.hypot(mx, my).coerceAtLeast(1f)
                val ex = mx / len * 1.6f * dp
                val ey = my / len * 1.6f * dp
                c.drawLine(x0 + ex, y0 + ey, x1 + ex, y1 + ey, light)
            }
        }
        // chips of glass scattered round the rim
        repeat(8 + rng.nextInt(8)) {
            val a = rng.nextFloat() * Geo.TAU
            val d = r * rng.range(1.0f, 1.9f)
            val cx = x + cos(a) * d
            val cy = y + sin(a) * d
            val s = rng.range(1.2f, 3.2f) * dp
            val rot = rng.nextFloat() * Geo.TAU
            path.rewind()
            path.moveTo(cx + cos(rot) * s, cy + sin(rot) * s)
            path.lineTo(cx + cos(rot + 2.3f) * s * 0.8f, cy + sin(rot + 2.3f) * s * 0.8f)
            path.lineTo(cx + cos(rot + 4.1f) * s * 0.6f, cy + sin(rot + 4.1f) * s * 0.6f)
            path.close()
            fill.color = if (rng.chance(0.5f)) Color.argb(150, 20, 18, 18) else Color.argb(170, 235, 240, 245)
            c.drawPath(path, fill)
        }
    }

    /** Spec 007 US5.2: the chunk a monster bit out, with tooth notches and cracks from each tooth. */
    fun chomp(c: Canvas, outline: FloatArray, x: Float, y: Float, r: Float, rng: Random) {
        scorch(c, x, y, r * 1.6f, 0.25f)
        val pts = outline.size / 2
        val cracks = ArrayList<FloatArray>()
        for (k in 0 until pts) {
            if (!rng.chance(0.45f)) continue
            val px = outline[k * 2]
            val py = outline[k * 2 + 1]
            val a = Geo.angle(x, y, px, py) + rng.range(-0.3f, 0.3f)
            val len = r * rng.range(0.2f, 0.55f)
            cracks += floatArrayOf(px, py, px + cos(a) * len, py + sin(a) * len)
        }
        val cp = polyPath(cracks)
        shadow.strokeWidth = 2.2f * dp
        light.strokeWidth = 0.9f * dp
        c.drawPath(cp, shadow)
        c.drawPath(cp, light)
        punch(c, outline, x, y, r, rng)
    }

    /** Spec 007 US5.3: a bit of trail eaten by acid: a dark etched groove with a sickly green edge. */
    fun acidTrail(c: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, w: Float) {
        stroke.color = Color.argb(70, 170, 230, 40)
        stroke.strokeWidth = w * 2.6f
        c.drawLine(x0, y0, x1, y1, stroke)
        stroke.color = Color.argb(200, 70, 92, 20)
        stroke.strokeWidth = w * 1.5f
        c.drawLine(x0, y0, x1, y1, stroke)
        stroke.color = Color.argb(235, 22, 26, 10)
        stroke.strokeWidth = w * 0.8f
        c.drawLine(x0, y0, x1, y1, stroke)
    }

    /** Spec 007 US5.3: a corroded blot where acid pooled. */
    fun acidBlot(c: Canvas, x: Float, y: Float, r: Float, rng: Random) {
        path.rewind()
        appendPoly(Shapes.blob(x, y, r, 12, 0.7f, 1.15f, rng), true)
        stroke.color = Color.argb(90, 170, 230, 40)
        stroke.strokeWidth = r * 0.5f
        c.drawPath(path, stroke)
        fill.color = Color.argb(215, 52, 66, 16)
        c.drawPath(path, fill)
        fill.color = Color.argb(230, 20, 24, 8)
        c.drawCircle(x, y, r * 0.45f, fill)
    }

    /** Spec 007 US5.1: a little white bird dropping. */
    fun dropping(c: Canvas, x: Float, y: Float, r: Float, rng: Random) {
        path.rewind()
        appendPoly(Shapes.splat(x, y, r, rng).outline, true)
        fill.color = Color.argb(235, 246, 246, 240)
        c.drawPath(path, fill)
        stroke.color = Color.argb(120, 150, 150, 140)
        stroke.strokeWidth = 0.9f * dp
        c.drawPath(path, stroke)
        fill.color = Color.argb(200, 120, 118, 110)
        c.drawCircle(x + r * 0.15f, y + r * 0.1f, r * 0.32f, fill)
        fill.color = Color.argb(220, 255, 255, 255)
        c.drawCircle(x - r * 0.3f, y - r * 0.3f, r * 0.2f, fill)
    }

    /** Spec 007 US5.1: a beak chip: a tiny dark nick. Cracks are drawn by the caller. */
    fun peck(c: Canvas, x: Float, y: Float, r: Float) {
        fill.color = Color.argb(200, 20, 18, 18)
        c.drawCircle(x, y, r, fill)
        fill.color = Color.argb(160, 255, 255, 255)
        c.drawCircle(x - r * 0.4f, y - r * 0.4f, r * 0.3f, fill)
    }

    /** Spec 007 US5.4: where the black hole collapsed: a pinched dark core and spiral cracks. */
    fun swirl(c: Canvas, x: Float, y: Float, r: Float, arms: List<FloatArray>) {
        gradientPaint.shader = RadialGradient(
            x, y, r * 0.5f,
            intArrayOf(Color.argb(230, 10, 4, 20), Color.argb(120, 40, 16, 70), Color.TRANSPARENT),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP,
        )
        c.drawCircle(x, y, r * 0.5f, gradientPaint)
        gradientPaint.shader = null
        val p = polyPath(arms)
        shadow.strokeWidth = 3f * dp
        light.strokeWidth = 1.2f * dp
        c.drawPath(p, shadow)
        c.drawPath(p, light)
        fill.color = Color.argb(255, 4, 2, 8)
        c.drawCircle(x, y, r * 0.09f, fill)
    }

    private fun darker(color: Int, k: Float) = Color.argb(
        Color.alpha(color), (Color.red(color) * k).toInt(), (Color.green(color) * k).toInt(), (Color.blue(color) * k).toInt(),
    )
}
