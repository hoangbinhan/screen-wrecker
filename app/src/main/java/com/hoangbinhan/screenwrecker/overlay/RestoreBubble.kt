package com.hoangbinhan.screenwrecker.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View
import com.hoangbinhan.screenwrecker.core.WeaponId
import kotlin.math.abs

/**
 * The small round button that floats over the phone while the smash layer is hidden (spec 003
 * US1). Tap it to bring the layer back; drag it to move it out of the way. It lives in its own
 * tiny window so the rest of the screen works normally.
 */
@SuppressLint("ViewConstructor")
class RestoreBubble(
    context: Context,
    private val onTap: () -> Unit,
    private val onDrag: (dx: Int, dy: Int) -> Unit,
    private val onDragEnd: () -> Unit,
) : View(context) {

    private val dp = resources.displayMetrics.density
    val sizePx = (56f * dp).toInt()

    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.rgb(255, 107, 53)
        strokeWidth = 2.5f * dp
    }

    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var dragging = false
    private var pressed = false

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(sizePx, sizePx)
    }

    override fun onDraw(canvas: Canvas) {
        val r = sizePx / 2f
        bg.shader = RadialGradient(
            r * 0.8f, r * 0.7f, r,
            Color.argb(235, 52, 48, 60), Color.argb(235, 18, 18, 24), Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(r, r, r - ring.strokeWidth, bg)
        canvas.drawCircle(r, r, r - ring.strokeWidth, ring)
        WeaponArt.drawIcon(canvas, WeaponId.HAMMER, r, r, sizePx * 0.62f)
        if (pressed) {
            bg.shader = null
            bg.color = Color.argb(60, 255, 255, 255)
            canvas.drawCircle(r, r, r - ring.strokeWidth, bg)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.rawX; downY = e.rawY
                lastX = downX; lastY = downY
                dragging = false
                pressed = true
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging && (abs(e.rawX - downX) > 10f * dp || abs(e.rawY - downY) > 10f * dp)) {
                    dragging = true
                    pressed = false
                    invalidate()
                }
                if (dragging) {
                    onDrag((e.rawX - lastX).toInt(), (e.rawY - lastY).toInt())
                    lastX += (e.rawX - lastX).toInt()
                    lastY += (e.rawY - lastY).toInt()
                }
            }
            MotionEvent.ACTION_UP -> {
                pressed = false
                invalidate()
                if (dragging) onDragEnd() else onTap()
                dragging = false
            }
            MotionEvent.ACTION_CANCEL -> {
                pressed = false
                dragging = false
                invalidate()
            }
        }
        return true
    }
}
