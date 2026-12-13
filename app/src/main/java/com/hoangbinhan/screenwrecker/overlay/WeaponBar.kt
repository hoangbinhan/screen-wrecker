package com.hoangbinhan.screenwrecker.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.text.TextUtils
import android.text.TextPaint
import com.hoangbinhan.screenwrecker.R
import com.hoangbinhan.screenwrecker.core.FireMode
import com.hoangbinhan.screenwrecker.core.WeaponId

/**
 * The floating weapon bar, drawn inside SmashView so it always sits above the damage and never
 * needs a second window. Two rows: a utility row (weapon name, Hide, Clean, Move, Exit) and the
 * weapons, each shown with its colour picture from [WeaponArt].
 */
class WeaponBar(private val context: Context, private val dp: Float) {

    enum class Action { NONE, SELECT, HIDE, CLEAN, MOVE, EXIT }

    class Hit(val action: Action, val weapon: WeaponId? = null)

    var selected: WeaponId = WeaponId.DEFAULT
    var onTop = false
        private set

    private val weapons = WeaponId.entries
    private val weaponRow = RectF()
    private val labelPill = RectF()
    private val slots = Array(weapons.size) { RectF() }
    private val utilSlots = Array(UTIL.size) { RectF() } // HIDE, CLEAN, MOVE, EXIT
    private var iconPx = 28f
    private var pressed = -1 // weapon index, or 100+k for utility buttons

    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 18, 18, 24) }
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.argb(70, 255, 255, 255)
    }
    private val highlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.rgb(255, 107, 53)
    }
    private val highlightFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(80, 255, 107, 53) }
    private val tmpRect = RectF()
    private val pressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(60, 255, 255, 255) }
    private val exitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(214, 48, 49) }
    private val label = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        isFakeBoldText = true
    }
    private val hint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(170, 255, 255, 255) }

    private val names: Map<WeaponId, String> = WeaponId.entries.associateWith { nameOf(context, it) }
    private val hintTap = context.getString(R.string.hint_tap)
    private val hintHold = context.getString(R.string.hint_hold)

    fun layout(width: Int, height: Int, insetTop: Int, insetBottom: Int, top: Boolean) {
        onTop = top
        val margin = 10f * dp
        val barW = minOf(width - 2 * margin, 520f * dp)
        val left = (width - barW) / 2f
        val rowH = 62f * dp
        val utilH = 40f * dp
        val gap = 6f * dp
        if (top) {
            val y0 = insetTop + margin
            weaponRow.set(left, y0, left + barW, y0 + rowH)
            layoutUtil(left, barW, y0 + rowH + gap, utilH)
        } else {
            val y1 = height - insetBottom - margin
            weaponRow.set(left, y1 - rowH, left + barW, y1)
            layoutUtil(left, barW, y1 - rowH - gap - utilH, utilH)
        }
        val slotW = barW / weapons.size
        for (i in weapons.indices) {
            slots[i].set(left + i * slotW, weaponRow.top, left + (i + 1) * slotW, weaponRow.bottom)
        }
        iconPx = minOf(slotW * 0.86f, rowH * 0.7f)
        label.textSize = 14f * dp
        hint.textSize = 11f * dp
        border.strokeWidth = 1f * dp
        highlight.strokeWidth = 2f * dp
    }

    private fun layoutUtil(left: Float, barW: Float, top: Float, h: Float) {
        val btn = h
        val gap = 6f * dp
        val right = left + barW
        val n = UTIL.size
        for (k in 0 until n) {
            val r = right - (n - k) * btn - (n - 1 - k) * gap
            utilSlots[k].set(r, top, r + btn, top + h)
        }
        labelPill.set(left, top, utilSlots[0].left - gap, top + h)
    }

    /** The bar swallows touches anywhere on its rows (with a little slop). */
    fun contains(x: Float, y: Float): Boolean {
        val s = 4f * dp
        if (x >= weaponRow.left - s && x <= weaponRow.right + s && y >= weaponRow.top - s && y <= weaponRow.bottom + s) return true
        for (u in utilSlots) if (x >= u.left - s && x <= u.right + s && y >= u.top - s && y <= u.bottom + s) return true
        return labelPill.contains(x, y)
    }

    private fun indexAt(x: Float, y: Float): Int {
        for (i in slots.indices) if (slots[i].contains(x, y)) return i
        for (k in utilSlots.indices) if (utilSlots[k].contains(x, y)) return 100 + k
        return -1
    }

    fun press(x: Float, y: Float) {
        pressed = indexAt(x, y)
    }

    /** Ends a press; returns the action when the finger lifts on the same button it went down on. */
    fun release(x: Float, y: Float, commit: Boolean): Hit {
        val start = pressed
        pressed = -1
        if (!commit || start < 0 || indexAt(x, y) != start) return Hit(Action.NONE)
        return when (start) {
            100 -> Hit(Action.HIDE)
            101 -> Hit(Action.CLEAN)
            102 -> Hit(Action.MOVE)
            103 -> Hit(Action.EXIT)
            else -> Hit(Action.SELECT, weapons[start])
        }
    }

    fun draw(c: Canvas) {
        val r = 18f * dp
        // weapons row
        c.drawRoundRect(weaponRow, r, r, bg)
        c.drawRoundRect(weaponRow, r, r, border)
        for (i in weapons.indices) {
            val s = slots[i]
            val cx = s.centerX()
            val cy = s.centerY()
            val inset = 3f * dp
            tmpRect.set(s.left + inset, s.top + inset, s.right - inset, s.bottom - inset)
            val rr = 12f * dp
            if (weapons[i] == selected) {
                c.drawRoundRect(tmpRect, rr, rr, highlightFill)
                c.drawRoundRect(tmpRect, rr, rr, highlight)
            } else if (pressed == i) c.drawRoundRect(tmpRect, rr, rr, pressPaint)
            WeaponArt.drawIcon(c, weapons[i], cx, cy, iconPx)
        }
        // label pill: current weapon + gesture hint
        c.drawRoundRect(labelPill, labelPill.height() / 2, labelPill.height() / 2, bg)
        val name = names[selected] ?: ""
        val gesture = if (selected.mode == FireMode.TAP) hintTap else hintHold
        val pad = 14f * dp
        val avail = labelPill.width() - 2 * pad
        if (avail > 20f * dp) {
            val nameText = TextUtils.ellipsize(name, label, avail * 0.6f, TextUtils.TruncateAt.END)
            val baseline = labelPill.centerY() - (label.descent() + label.ascent()) / 2
            c.drawText(nameText, 0, nameText.length, labelPill.left + pad, baseline, label)
            val nameW = label.measureText(nameText, 0, nameText.length)
            val rest = avail - nameW - 8f * dp
            if (rest > 24f * dp) {
                val hintText = TextUtils.ellipsize(gesture, hint, rest, TextUtils.TruncateAt.END)
                val hb = labelPill.centerY() - (hint.descent() + hint.ascent()) / 2
                c.drawText(hintText, 0, hintText.length, labelPill.left + pad + nameW + 8f * dp, hb, hint)
            }
        }
        // utility buttons
        for (k in UTIL.indices) {
            val u = utilSlots[k]
            val rad = u.width() / 2
            c.drawCircle(u.centerX(), u.centerY(), rad, if (UTIL[k] == Icon.EXIT) exitPaint else bg)
            if (pressed == 100 + k) c.drawCircle(u.centerX(), u.centerY(), rad, pressPaint)
            WeaponIcons.drawCached(c, UTIL[k], u.centerX(), u.centerY(), u.width() * 0.5f, Color.WHITE)
        }
    }

    fun nameOf(w: WeaponId): String = names[w] ?: w.name

    companion object {
        private val UTIL = arrayOf(Icon.HIDE, Icon.CLEAN, Icon.MOVE, Icon.EXIT)

        fun nameRes(w: WeaponId): Int = when (w) {
            WeaponId.HAMMER -> R.string.weapon_hammer
            WeaponId.MACHINE_GUN -> R.string.weapon_machine_gun
            WeaponId.FLAMETHROWER -> R.string.weapon_flamethrower
            WeaponId.BOMB -> R.string.weapon_bomb
            WeaponId.LIGHTNING -> R.string.weapon_lightning
            WeaponId.LASER -> R.string.weapon_laser
            WeaponId.CHAINSAW -> R.string.weapon_chainsaw
            WeaponId.TERMITES -> R.string.weapon_termites
            WeaponId.WATER_GUN -> R.string.weapon_water_gun
        }

        fun nameOf(context: Context, w: WeaponId): String = context.getString(nameRes(w))
    }
}
