package com.hoangbinhan.screenwrecker.overlay

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.hoangbinhan.screenwrecker.core.WeaponId

/**
 * Every icon is a hand-written vector path in unit coordinates (-0.5..0.5), drawn in code. No icon
 * fonts or image files (constitution principle II).
 */
enum class Icon {
    HAMMER, MACHINE_GUN, FLAMETHROWER, BOMB, LIGHTNING, LASER, CHAINSAW, TERMITES,
    CLEAN, MOVE, EXIT;

    companion object {
        fun of(w: WeaponId): Icon = valueOf(w.name)
    }
}

object WeaponIcons {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val flame = Path().apply {
        moveTo(0f, -0.46f)
        cubicTo(0.22f, -0.2f, 0.4f, 0.02f, 0.32f, 0.24f)
        cubicTo(0.24f, 0.44f, -0.24f, 0.44f, -0.32f, 0.24f)
        cubicTo(-0.4f, 0.04f, -0.2f, -0.02f, -0.12f, -0.18f)
        cubicTo(-0.06f, -0.06f, 0.02f, -0.1f, 0f, -0.46f)
        close()
    }
    private val bolt = Path().apply {
        moveTo(0.1f, -0.48f)
        lineTo(-0.24f, 0.06f)
        lineTo(-0.02f, 0.06f)
        lineTo(-0.12f, 0.48f)
        lineTo(0.26f, -0.1f)
        lineTo(0.03f, -0.1f)
        lineTo(0.16f, -0.48f)
        close()
    }
    private val gun = Path().apply {
        addRect(-0.46f, -0.12f, 0.22f, 0.04f, Path.Direction.CW)        // body
        addRect(0.22f, -0.08f, 0.48f, -0.01f, Path.Direction.CW)        // barrel
        addRect(-0.02f, 0.04f, 0.09f, 0.3f, Path.Direction.CW)          // magazine
        moveTo(-0.3f, 0.04f); lineTo(-0.14f, 0.04f); lineTo(-0.2f, 0.36f); lineTo(-0.36f, 0.36f); close() // grip
        addRect(-0.4f, -0.2f, -0.2f, -0.12f, Path.Direction.CW)         // sight rail
    }
    private val sawBody = Path().apply {
        addRoundRect(-0.48f, -0.14f, -0.06f, 0.22f, 0.06f, 0.06f, Path.Direction.CW)
    }
    private val sawBar = Path().apply {
        addRoundRect(-0.08f, -0.03f, 0.48f, 0.13f, 0.08f, 0.08f, Path.Direction.CW)
        var x = -0.04f
        while (x < 0.42f) {
            moveTo(x, -0.03f); lineTo(x + 0.04f, -0.1f); lineTo(x + 0.08f, -0.03f); close()
            x += 0.08f
        }
    }

    private fun star(path: Path, cx: Float, cy: Float, r: Float) {
        path.moveTo(cx, cy - r)
        path.quadTo(cx, cy, cx + r, cy)
        path.quadTo(cx, cy, cx, cy + r)
        path.quadTo(cx, cy, cx - r, cy)
        path.quadTo(cx, cy, cx, cy - r)
        path.close()
    }

    private val sparkles = Path().apply {
        star(this, -0.08f, 0.06f, 0.36f)
        star(this, 0.3f, -0.28f, 0.16f)
    }

    /** Draws [icon] centred at (cx, cy) in a box of [size] px using [color]. */
    fun draw(c: Canvas, icon: Icon, cx: Float, cy: Float, size: Float, color: Int) {
        fill.color = color
        line.color = color
        line.strokeWidth = 0.085f
        c.save()
        c.translate(cx, cy)
        c.scale(size, size)
        when (icon) {
            Icon.HAMMER -> {
                c.rotate(-38f)
                c.drawRoundRect(-0.05f, -0.12f, 0.05f, 0.5f, 0.04f, 0.04f, fill)
                c.drawRoundRect(-0.3f, -0.36f, 0.3f, -0.1f, 0.05f, 0.05f, fill)
            }
            Icon.MACHINE_GUN -> c.drawPath(gun, fill)
            Icon.FLAMETHROWER -> c.drawPath(flame, fill)
            Icon.BOMB -> {
                c.drawCircle(-0.06f, 0.1f, 0.3f, fill)
                c.drawRect(-0.14f, -0.26f, 0.06f, -0.14f, fill)
                line.strokeWidth = 0.06f
                c.drawLine(-0.04f, -0.26f, 0.16f, -0.38f, line)
                star(tmp.apply { rewind() }, 0.22f, -0.42f, 0.11f)
                c.drawPath(tmp, fill)
            }
            Icon.LIGHTNING -> c.drawPath(bolt, fill)
            Icon.LASER -> {
                c.rotate(-40f)
                c.drawRoundRect(-0.12f, 0.14f, 0.12f, 0.5f, 0.05f, 0.05f, fill)
                line.strokeWidth = 0.09f
                c.drawLine(0f, 0.12f, 0f, -0.36f, line)
                star(tmp.apply { rewind() }, 0f, -0.4f, 0.14f)
                c.drawPath(tmp, fill)
            }
            Icon.CHAINSAW -> {
                c.drawPath(sawBody, fill)
                c.drawPath(sawBar, fill)
                line.strokeWidth = 0.07f
                c.drawArc(-0.42f, -0.34f, -0.12f, -0.04f, 180f, 180f, false, line)
            }
            Icon.TERMITES -> {
                line.strokeWidth = 0.05f
                for (k in 0..2) {
                    val y = -0.06f + k * 0.12f
                    c.drawLine(0f, y, 0.3f, y - 0.08f + k * 0.08f, line)
                    c.drawLine(0f, y, -0.3f, y - 0.08f + k * 0.08f, line)
                }
                c.drawLine(0f, -0.3f, 0.14f, -0.46f, line)
                c.drawLine(0f, -0.3f, -0.14f, -0.46f, line)
                c.drawOval(-0.15f, 0.02f, 0.15f, 0.46f, fill)
                c.drawOval(-0.1f, -0.16f, 0.1f, 0.06f, fill)
                c.drawCircle(0f, -0.26f, 0.1f, fill)
            }
            Icon.CLEAN -> c.drawPath(sparkles, fill)
            Icon.MOVE -> {
                line.strokeWidth = 0.1f
                c.drawLine(0f, -0.4f, 0f, 0.4f, line)
                c.drawLine(0f, -0.4f, -0.18f, -0.2f, line)
                c.drawLine(0f, -0.4f, 0.18f, -0.2f, line)
                c.drawLine(0f, 0.4f, -0.18f, 0.2f, line)
                c.drawLine(0f, 0.4f, 0.18f, 0.2f, line)
            }
            Icon.EXIT -> {
                line.strokeWidth = 0.12f
                c.drawLine(-0.3f, -0.3f, 0.3f, 0.3f, line)
                c.drawLine(0.3f, -0.3f, -0.3f, 0.3f, line)
            }
        }
        c.restore()
    }

    private val tmp = Path()

    private val cache = HashMap<Long, Bitmap>()
    private val blit = Paint(Paint.FILTER_BITMAP_FLAG)

    /**
     * Same as [draw] but rendered once into a software bitmap and reused. Hardware canvases can
     * blur tiny unit-space paths when scaled, so overlay/UI drawing goes through this.
     */
    fun drawCached(c: Canvas, icon: Icon, cx: Float, cy: Float, size: Float, color: Int) {
        val px = size.toInt().coerceAtLeast(4)
        val key = (icon.ordinal.toLong() shl 48) or ((px.toLong() and 0xffff) shl 32) or (color.toLong() and 0xffffffffL)
        val bmp = cache.getOrPut(key) {
            Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also {
                draw(Canvas(it), icon, px / 2f, px / 2f, px.toFloat(), color)
            }
        }
        c.drawBitmap(bmp, cx - px / 2f, cy - px / 2f, blit)
    }
}
