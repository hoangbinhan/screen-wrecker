package com.screenwrecker.app.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.text.TextUtils
import android.text.TextPaint
import com.screenwrecker.app.R
import com.screenwrecker.app.core.FireMode
import com.screenwrecker.app.core.WeaponId

/**
 * The floating weapon bar, drawn inside SmashView so it always sits above the damage and never
 * needs a second window. Two rows: a utility row (weapon name, Hide, Clean, Move, Exit) and the
 * weapons, each shown with its colour picture from [WeaponArt]. When the weapons do not all fit,
 * the weapon row scrolls sideways with a drag (spec 004 FR-005); a short tap still selects.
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

    // horizontal scroll of the weapon row
    private var slotW = 0f
    private var scrollX = 0f
    private var maxScroll = 0f
    private var downX = 0f
    private var downScroll = 0f
    private var dragging = false
    private val fade = Paint(Paint.ANTI_ALIAS_FLAG)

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

    // Spec 005: each weapon sits on a glossy tile of its own colour; the selected one glows.
    private val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tileShine = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tileEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tileShaders = HashMap<WeaponId, LinearGradient>()
    private var shineShader: LinearGradient? = null
    private val tileMatrix = Matrix()
    private var tileH = 1f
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
        val pad = 6f * dp
        val inner = barW - 2 * pad
        slotW = maxOf(inner / weapons.size, 54f * dp)
        maxScroll = maxOf(0f, slotW * weapons.size - inner)
        scrollX = scrollX.coerceIn(0f, maxScroll)
        placeSlots()
        if (maxScroll > 0f) scrollToSelected()
        iconPx = minOf(slotW * 0.9f, rowH * 0.78f)
        tileH = rowH - 6f * dp
        tileShaders.clear()
        for (w in weapons) {
            val col = tileColor(w)
            tileShaders[w] = LinearGradient(
                0f, 0f, 0f, tileH,
                intArrayOf(shade(col, 1.25f, 235), shade(col, 0.85f, 225), shade(col, 0.45f, 230)),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP,
            )
        }
        shineShader = LinearGradient(
            0f, 0f, 0f, tileH * 0.5f, Color.argb(110, 255, 255, 255), Color.argb(0, 255, 255, 255), Shader.TileMode.CLAMP,
        )
        tileEdge.strokeWidth = 1f * dp
        label.textSize = 14f * dp
        hint.textSize = 11f * dp
        border.strokeWidth = 1f * dp
        highlight.strokeWidth = 2f * dp
    }

    private fun placeSlots() {
        val x0 = weaponRow.left + 6f * dp - scrollX
        for (i in weapons.indices) {
            slots[i].set(x0 + i * slotW, weaponRow.top, x0 + (i + 1) * slotW, weaponRow.bottom)
        }
    }

    /** Scrolls just enough that the selected weapon is fully visible. */
    fun scrollToSelected() {
        if (maxScroll <= 0f) return
        val i = weapons.indexOf(selected)
        val viewL = weaponRow.left + 6f * dp
        val viewR = weaponRow.right - 6f * dp
        val l = viewL + i * slotW - scrollX
        val r = l + slotW
        if (l < viewL) scrollX -= viewL - l + slotW * 0.5f
        if (r > viewR) scrollX += r - viewR + slotW * 0.5f
        scrollX = scrollX.coerceIn(0f, maxScroll)
        placeSlots()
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
        if (weaponRow.contains(x, y)) {
            for (i in slots.indices) if (slots[i].contains(x, y)) return i
        }
        for (k in utilSlots.indices) if (utilSlots[k].contains(x, y)) return 100 + k
        return -1
    }

    fun press(x: Float, y: Float) {
        pressed = indexAt(x, y)
        downX = x
        downScroll = scrollX
        dragging = false
    }

    /** Finger moved during a press: drags the weapon row once it moves past a small slop. */
    fun drag(x: Float): Boolean {
        if (maxScroll <= 0f || pressed !in weapons.indices) return false
        if (!dragging && kotlin.math.abs(x - downX) > 8f * dp) dragging = true
        if (!dragging) return false
        scrollX = (downScroll - (x - downX)).coerceIn(0f, maxScroll)
        placeSlots()
        return true
    }

    /** Ends a press; returns the action when the finger lifts on the same button it went down on. */
    fun release(x: Float, y: Float, commit: Boolean): Hit {
        val start = pressed
        pressed = -1
        if (dragging) {
            dragging = false
            return Hit(Action.NONE)
        }
        if (!commit || start < 0 || indexAt(x, y) != start) return Hit(Action.NONE)
        return when (start) {
            100 -> Hit(Action.HIDE)
            101 -> Hit(Action.CLEAN)
            102 -> Hit(Action.MOVE)
            103 -> Hit(Action.EXIT)
            else -> Hit(Action.SELECT, weapons[start])
        }
    }

    /** Tile colour for each kind of weapon. */
    private fun tileColor(w: WeaponId): Int = when (w) {
        WeaponId.HAMMER -> 0xFFE0692B.toInt()
        WeaponId.MACHINE_GUN, WeaponId.SHOTGUN -> 0xFFC73A3A.toInt()
        WeaponId.FLAMETHROWER -> 0xFFE8501F.toInt()
        WeaponId.BOMB, WeaponId.ROCKET -> 0xFFD99A1E.toInt()
        WeaponId.LIGHTNING -> 0xFF6A4BD6.toInt()
        WeaponId.METEOR -> 0xFFB8431C.toInt()
        WeaponId.LASER -> 0xFF1FA7B8.toInt()
        WeaponId.CHAINSAW -> 0xFFE0A21F.toInt()
        WeaponId.CLAW -> 0xFFE8892E.toInt()
        WeaponId.MONSTER -> 0xFF3FA637.toInt()
        WeaponId.ACID -> 0xFF7AB51F.toInt()
        WeaponId.BLACK_HOLE -> 0xFF5B2DA8.toInt()
        WeaponId.BIRDS -> 0xFF3B9BD6.toInt()
        WeaponId.FREEZE -> 0xFF3DA9E8.toInt()
        WeaponId.PAINT -> 0xFFE0408C.toInt()
        WeaponId.TERMITES -> 0xFF4E9E3A.toInt()
        WeaponId.WATER_GUN -> 0xFF2F72D8.toInt()
    }

    private fun shade(color: Int, k: Float, alpha: Int): Int = Color.argb(
        alpha.coerceIn(0, 255),
        (Color.red(color) * k).toInt().coerceIn(0, 255),
        (Color.green(color) * k).toInt().coerceIn(0, 255),
        (Color.blue(color) * k).toInt().coerceIn(0, 255),
    )

    fun draw(c: Canvas) {
        val r = 18f * dp
        // weapons row
        c.drawRoundRect(weaponRow, r, r, bg)
        c.drawRoundRect(weaponRow, r, r, border)
        c.save()
        c.clipRect(weaponRow.left + 3f * dp, weaponRow.top, weaponRow.right - 3f * dp, weaponRow.bottom)
        for (i in weapons.indices) {
            val s = slots[i]
            if (s.right < weaponRow.left || s.left > weaponRow.right) continue
            val cx = s.centerX()
            val cy = s.centerY()
            val inset = 3f * dp
            tmpRect.set(s.left + inset, s.top + inset, s.right - inset, s.bottom - inset)
            val rr = 12f * dp
            val w = weapons[i]
            val sel = w == selected
            if (sel) {
                // soft coloured glow around the selected tile (layered, works without blur filters)
                val col = tileColor(w)
                for (k in 3 downTo 1) {
                    val g = k * 2.2f * dp
                    glowPaint.color = shade(col, 1.3f, 38 + (3 - k) * 30)
                    c.drawRoundRect(tmpRect.left - g, tmpRect.top - g, tmpRect.right + g, tmpRect.bottom + g, rr + g, rr + g, glowPaint)
                }
            }
            tileMatrix.setTranslate(0f, tmpRect.top)
            tileShaders[w]?.let { it.setLocalMatrix(tileMatrix); tilePaint.shader = it }
            tilePaint.alpha = if (sel) 255 else 205
            c.drawRoundRect(tmpRect, rr, rr, tilePaint)
            shineShader?.let { it.setLocalMatrix(tileMatrix); tileShine.shader = it }
            c.drawRoundRect(tmpRect.left + 2f * dp, tmpRect.top + 2f * dp, tmpRect.right - 2f * dp, tmpRect.centerY(), rr - 2f * dp, rr - 2f * dp, tileShine)
            tileEdge.color = if (sel) Color.WHITE else Color.argb(70, 255, 255, 255)
            tileEdge.strokeWidth = if (sel) 2f * dp else 1f * dp
            c.drawRoundRect(tmpRect, rr, rr, tileEdge)
            if (pressed == i && !dragging && !sel) c.drawRoundRect(tmpRect, rr, rr, pressPaint)
            WeaponArt.drawIcon(c, w, cx, cy, if (sel) iconPx * 1.1f else iconPx)
        }
        c.restore()
        // soft edges hint that more weapons are hidden on that side
        if (maxScroll > 0f) {
            val fw = 22f * dp
            if (scrollX > 1f) edgeFade(c, weaponRow.left, weaponRow.left + fw, r, true)
            if (scrollX < maxScroll - 1f) edgeFade(c, weaponRow.right - fw, weaponRow.right, r, false)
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

    private fun edgeFade(c: Canvas, l: Float, rgt: Float, rad: Float, left: Boolean) {
        val solid = Color.argb(235, 18, 18, 24)
        val clear = Color.argb(0, 18, 18, 24)
        fade.shader = LinearGradient(l, 0f, rgt, 0f, if (left) solid else clear, if (left) clear else solid, Shader.TileMode.CLAMP)
        c.save()
        c.clipRect(l, weaponRow.top, rgt, weaponRow.bottom)
        c.drawRoundRect(weaponRow, rad, rad, fade)
        c.restore()
        fade.shader = null
        // a small chevron
        val cy = weaponRow.centerY()
        val cx = if (left) l + 7f * dp else rgt - 7f * dp
        val d = if (left) -1f else 1f
        chevron.strokeWidth = 2f * dp
        c.drawLine(cx - d * 3f * dp, cy - 6f * dp, cx + d * 3f * dp, cy, chevron)
        c.drawLine(cx + d * 3f * dp, cy, cx - d * 3f * dp, cy + 6f * dp, chevron)
    }

    private val chevron = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.argb(200, 255, 255, 255)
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
            WeaponId.SHOTGUN -> R.string.weapon_shotgun
            WeaponId.ROCKET -> R.string.weapon_rocket
            WeaponId.METEOR -> R.string.weapon_meteor
            WeaponId.CLAW -> R.string.weapon_claw
            WeaponId.FREEZE -> R.string.weapon_freeze
            WeaponId.PAINT -> R.string.weapon_paint
            WeaponId.MONSTER -> R.string.weapon_monster
            WeaponId.ACID -> R.string.weapon_acid
            WeaponId.BLACK_HOLE -> R.string.weapon_black_hole
            WeaponId.BIRDS -> R.string.weapon_birds
        }

        fun nameOf(context: Context, w: WeaponId): String = context.getString(nameRes(w))
    }
}
