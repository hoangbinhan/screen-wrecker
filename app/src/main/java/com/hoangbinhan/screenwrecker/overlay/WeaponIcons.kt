package com.hoangbinhan.screenwrecker.overlay

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

/**
 * Utility icons for the bar and the restore bubble (weapon pictures live in [WeaponArt]).
 * Every icon is a hand-written vector path in unit coordinates (-0.5..0.5), drawn in code. No icon
 * fonts or image files (constitution principle II).
 */
enum class Icon { HIDE, SHOW, CLEAN, MOVE, EXIT }

object WeaponIcons {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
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
            Icon.HIDE, Icon.SHOW -> {
                line.strokeWidth = 0.08f
                val eye = tmp.apply {
                    rewind()
                    moveTo(-0.44f, 0f)
                    quadTo(0f, -0.42f, 0.44f, 0f)
                    quadTo(0f, 0.42f, -0.44f, 0f)
                    close()
                }
                c.drawPath(eye, line)
                c.drawCircle(0f, 0f, 0.13f, fill)
                if (icon == Icon.HIDE) {
                    line.strokeWidth = 0.1f
                    c.drawLine(-0.38f, -0.38f, 0.38f, 0.38f, line)
                }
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
