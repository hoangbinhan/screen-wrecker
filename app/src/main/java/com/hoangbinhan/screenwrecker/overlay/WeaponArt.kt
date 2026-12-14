package com.hoangbinhan.screenwrecker.overlay

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.hoangbinhan.screenwrecker.core.WeaponId
import kotlin.math.ceil
import kotlin.math.max

/**
 * Colour pictures of every weapon, drawn with hand-written vector paths (no image files, see
 * ASSETS_LICENSES.md). Each picture is rendered once into a bitmap and reused.
 *
 * Held tools are designed pointing along +x with their working tip (muzzle, nozzle, blade end) at
 * the origin, in "design units" (about 200 units long). The hammer is designed with the centre of
 * its striking face at the origin and the handle running along +x.
 */
object WeaponArt {

    private const val OUTLINE = 0xFF1A1418.toInt()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        color = OUTLINE
        strokeWidth = 3f
    }
    private val tmpR = RectF()
    private val blit = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

    // ---- path helpers (only used while rendering a bitmap) -----------------------------------

    private fun rr(l: Float, t: Float, r: Float, b: Float, rad: Float) =
        Path().apply { addRoundRect(l, t, r, b, rad, rad, Path.Direction.CW) }

    private fun poly(vararg p: Float) = Path().apply {
        moveTo(p[0], p[1])
        var i = 2
        while (i < p.size) {
            lineTo(p[i], p[i + 1]); i += 2
        }
        close()
    }

    /** Fills [p] with a top-to-bottom gradient and outlines it. */
    private fun part(c: Canvas, p: Path, top: Int, bottom: Int, outline: Boolean = true) {
        p.computeBounds(tmpR, true)
        fill.shader = LinearGradient(0f, tmpR.top, 0f, tmpR.bottom, top, bottom, Shader.TileMode.CLAMP)
        c.drawPath(p, fill)
        fill.shader = null
        if (outline) c.drawPath(p, line)
    }

    private fun flat(c: Canvas, p: Path, color: Int, outline: Boolean = false) {
        fill.color = color
        c.drawPath(p, fill)
        if (outline) c.drawPath(p, line)
    }

    private fun shine(c: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, width: Float = 2.5f, alpha: Int = 110) {
        val old = line.color
        val oldW = line.strokeWidth
        line.color = Color.argb(alpha, 255, 255, 255)
        line.strokeWidth = width
        c.drawLine(x0, y0, x1, y1, line)
        line.color = old
        line.strokeWidth = oldW
    }

    private fun thick(c: Canvas, p: Path, color: Int, width: Float) {
        val oldW = line.strokeWidth
        line.strokeWidth = width + 6f
        line.color = OUTLINE
        c.drawPath(p, line)
        line.strokeWidth = width
        line.color = color
        c.drawPath(p, line)
        line.strokeWidth = oldW
        line.color = OUTLINE
    }

    // ---- designs ------------------------------------------------------------------------------

    /** Design-space bounds of each held picture (including outline). */
    private fun bounds(w: WeaponId): RectF = when (w) {
        WeaponId.HAMMER -> RectF(-32f, -62f, 212f, 6f)
        WeaponId.MACHINE_GUN -> RectF(-212f, -30f, 4f, 60f)
        WeaponId.FLAMETHROWER -> RectF(-176f, -38f, 4f, 52f)
        WeaponId.LASER -> RectF(-190f, -39f, 6f, 54f)
        WeaponId.CHAINSAW -> RectF(-240f, -66f, 4f, 32f)
        WeaponId.WATER_GUN -> RectF(-180f, -58f, 4f, 58f)
        WeaponId.BOMB -> RectF(-50f, -66f, 50f, 50f)
        WeaponId.LIGHTNING -> RectF(-80f, -50f, 80f, 70f)
        WeaponId.TERMITES -> RectF(-40f, -50f, 40f, 50f)
    }

    private fun drawDesign(c: Canvas, w: WeaponId) {
        when (w) {
            WeaponId.HAMMER -> hammer(c)
            WeaponId.MACHINE_GUN -> machineGun(c)
            WeaponId.FLAMETHROWER -> flamethrower(c)
            WeaponId.LASER -> laser(c)
            WeaponId.CHAINSAW -> chainsaw(c)
            WeaponId.WATER_GUN -> waterGun(c)
            WeaponId.BOMB -> bomb(c)
            WeaponId.LIGHTNING -> stormIcon(c)
            WeaponId.TERMITES -> termite(c)
        }
    }

    private fun hammer(c: Canvas) {
        // handle
        part(c, rr(16f, -35f, 200f, -19f, 8f), 0xFFD49A58.toInt(), 0xFF7A4E24.toInt())
        shine(c, 24f, -31f, 135f, -31f, 2f, 90)
        // rubber grip with orange bands
        part(c, rr(138f, -38f, 208f, -16f, 9f), 0xFF3A3F47.toInt(), 0xFF16181C.toInt())
        for (x in floatArrayOf(152f, 172f, 192f)) flat(c, rr(x, -38f, x + 5f, -16f, 1f), 0xFFFF6A2B.toInt())
        // head
        part(c, rr(-26f, -58f, 26f, 0f, 6f), 0xFFB8C0CA.toInt(), 0xFF4A4F57.toInt())
        flat(c, rr(-28f, -10f, 28f, 0f, 3f), 0xFF33373E.toInt(), outline = true)
        flat(c, rr(-28f, -58f, 28f, -48f, 3f), 0xFF33373E.toInt(), outline = true)
        shine(c, -18f, -44f, -18f, -14f, 3f, 120)
    }

    private fun machineGun(c: Canvas) {
        // stock
        part(c, poly(-175f, -14f, -205f, -10f, -208f, 22f, -197f, 27f, -175f, 10f), 0xFFB0743A.toInt(), 0xFF6E4220.toInt())
        // magazine (curved banana mag drawn as a quad)
        part(c, poly(-150f, 12f, -128f, 12f, -120f, 50f, -142f, 56f), 0xFF454B54.toInt(), 0xFF1B1E23.toInt())
        // grip
        part(c, poly(-117f, 12f, -101f, 12f, -95f, 46f, -112f, 49f), 0xFF3A3F47.toInt(), 0xFF16181C.toInt())
        // trigger
        flat(c, rr(-128f, 12f, -124f, 24f, 2f), OUTLINE)
        // body
        part(c, rr(-178f, -18f, -108f, 13f, 5f), 0xFF5A616B.toInt(), 0xFF22252A.toInt())
        flat(c, rr(-172f, -7f, -114f, -2f, 2f), 0xFFFF6A2B.toInt())
        // top sight rail
        part(c, rr(-162f, -26f, -124f, -18f, 2f), 0xFF3A3F47.toInt(), 0xFF1B1E23.toInt())
        // shroud with cooling holes
        part(c, rr(-122f, -12f, -66f, 9f, 4f), 0xFF454B54.toInt(), 0xFF1B1E23.toInt())
        fill.color = 0xFF0C0D10.toInt()
        for (x in floatArrayOf(-110f, -96f, -82f)) c.drawCircle(x, -1.5f, 3.5f, fill)
        // barrel, front sight, muzzle
        part(c, rr(-76f, -5f, -8f, 3f, 2f), 0xFFAEB5BF.toInt(), 0xFF4A4F57.toInt())
        part(c, rr(-72f, -14f, -66f, -5f, 1f), 0xFF3A3F47.toInt(), 0xFF1B1E23.toInt())
        part(c, rr(-12f, -8f, 0f, 6f, 2f), 0xFF5A616B.toInt(), 0xFF22252A.toInt())
        shine(c, -170f, -14f, -114f, -14f)
        shine(c, -70f, -3f, -14f, -3f, 1.5f, 140)
    }

    private fun flamethrower(c: Canvas) {
        // fuel tank under the body
        part(c, rr(-170f, 15f, -88f, 45f, 15f), 0xFFF05A4A.toInt(), 0xFF922B21.toInt())
        flat(c, rr(-142f, 24f, -116f, 36f, 3f), 0xFFF1C40F.toInt(), outline = true)
        fill.color = OUTLINE
        c.drawPath(poly(-129f, 26f, -124f, 34f, -134f, 34f), fill)
        shine(c, -160f, 21f, -98f, 21f, 3f, 120)
        // front grip
        part(c, poly(-86f, 8f, -70f, 8f, -64f, 46f, -80f, 48f), 0xFF3A3F47.toInt(), 0xFF16181C.toInt())
        // carry handle
        thick(c, Path().apply { moveTo(-152f, -15f); cubicTo(-150f, -36f, -112f, -36f, -110f, -15f) }, 0xFF2B2E34.toInt(), 5f)
        // body
        part(c, rr(-162f, -16f, -98f, 14f, 7f), 0xFFD84535.toInt(), 0xFF7E1F16.toInt())
        // brass pipe with heat rings
        part(c, rr(-104f, -5f, -20f, 5f, 3f), 0xFFF3C15A.toInt(), 0xFF9C6B1E.toInt())
        part(c, rr(-62f, -8f, -55f, 8f, 1.5f), 0xFF5B6069.toInt(), 0xFF2F3237.toInt())
        part(c, rr(-42f, -8f, -35f, 8f, 1.5f), 0xFF5B6069.toInt(), 0xFF2F3237.toInt())
        // nozzle cone
        part(c, poly(-22f, -8f, 0f, -12f, 0f, 12f, -22f, 8f), 0xFF6B717A.toInt(), 0xFF2F3237.toInt())
        // pilot light
        fill.shader = RadialGradient(3f, 13f, 7f, 0xFFBFE9FF.toInt(), 0x002E7BFF, Shader.TileMode.CLAMP)
        c.drawCircle(3f, 13f, 7f, fill)
        fill.shader = null
        shine(c, -156f, -10f, -104f, -10f)
    }

    private fun laser(c: Canvas) {
        // rear power cell
        part(c, rr(-186f, -12f, -166f, 8f, 5f), 0xFF5FF4FA.toInt(), 0xFF0E8C96.toInt())
        // grip
        part(c, poly(-122f, 12f, -104f, 12f, -98f, 50f, -115f, 52f), 0xFF46505F.toInt(), 0xFF1E232B.toInt())
        // top fin
        part(c, poly(-142f, -18f, -122f, -35f, -94f, -35f, -100f, -18f), 0xFFE4E8EE.toInt(), 0xFF8C96A4.toInt())
        // body
        part(c, rr(-170f, -20f, -56f, 14f, 11f), 0xFFFAFBFD.toInt(), 0xFF9AA4B2.toInt())
        flat(c, rr(-160f, -5f, -70f, 1f, 3f), 0xFF2EE6F0.toInt())
        // emitter barrel
        part(c, poly(-60f, -10f, -9f, -6f, -9f, 6f, -60f, 10f), 0xFFF2F4F8.toInt(), 0xFFAEB6C2.toInt())
        flat(c, rr(-48f, -9f, -44f, 9f, 1f), 0xFF2EE6F0.toInt())
        flat(c, rr(-32f, -8f, -28f, 8f, 1f), 0xFF2EE6F0.toInt())
        // lens
        fill.shader = RadialGradient(-4f, 0f, 9f, 0xFFFFFFFF.toInt(), 0xFF22D3EE.toInt(), Shader.TileMode.CLAMP)
        c.drawCircle(-4f, 0f, 7f, fill)
        fill.shader = null
        c.drawCircle(-4f, 0f, 7f, line)
        shine(c, -160f, -14f, -66f, -14f, 3f, 160)
    }

    private fun chainsaw(c: Canvas) {
        // guide bar with chain
        fill.color = 0xFF2B2E34.toInt()
        var x = -120f
        while (x < -6f) {
            c.drawPath(poly(x, -11f, x + 5f, -18f, x + 10f, -11f), fill)
            c.drawPath(poly(x, 11f, x + 5f, 18f, x + 10f, 11f), fill)
            x += 10f
        }
        part(c, rr(-126f, -12f, 0f, 12f, 12f), 0xFFE2E6EB.toInt(), 0xFF8A929C.toInt())
        flat(c, rr(-118f, -4f, -10f, 4f, 4f), 0xFF6B737D.toInt())
        // rear handle loop
        thick(c, Path().apply { addRoundRect(-234f, -14f, -200f, 22f, 12f, 12f, Path.Direction.CW) }, 0xFF2B2E34.toInt(), 7f)
        // top handle
        thick(c, Path().apply { moveTo(-186f, -30f); lineTo(-172f, -56f); lineTo(-132f, -56f); lineTo(-122f, -30f) }, 0xFF2B2E34.toInt(), 7f)
        // engine housing
        part(c, rr(-206f, -32f, -118f, 26f, 13f), 0xFFFF9A2E.toInt(), 0xFFC25400.toInt())
        part(c, rr(-192f, -20f, -142f, 14f, 8f), 0xFF3A3F47.toInt(), 0xFF16181C.toInt())
        line.color = 0xFF5A616B.toInt()
        for (k in 0..3) {
            val y = -12f + k * 7f
            c.drawLine(-184f, y, -150f, y, line)
        }
        line.color = OUTLINE
        // chain guard
        part(c, rr(-124f, -26f, -116f, 20f, 3f), 0xFF3A3F47.toInt(), 0xFF16181C.toInt())
        shine(c, -198f, -26f, -126f, -26f, 3f, 120)
    }

    private fun waterGun(c: Canvas) {
        // handle and pump in sunny yellow
        part(c, poly(-162f, 14f, -140f, 14f, -132f, 52f, -154f, 55f), 0xFFFFDA44.toInt(), 0xFFE0A800.toInt())
        flat(c, rr(-76f, 8f, -70f, 18f, 1f), 0xFF2B2E34.toInt())
        part(c, rr(-98f, 16f, -44f, 29f, 6f), 0xFFFFDA44.toInt(), 0xFFE0A800.toInt())
        // trigger
        flat(c, rr(-130f, 14f, -125f, 26f, 2f), 0xFFFF7A00.toInt(), outline = true)
        // body
        part(c, rr(-176f, -17f, -58f, 16f, 13f), 0xFF4EA1FF.toInt(), 0xFF1456C8.toInt())
        // barrel and orange nozzle
        part(c, rr(-62f, -8f, -18f, 8f, 4f), 0xFF4EA1FF.toInt(), 0xFF1456C8.toInt())
        part(c, rr(-20f, -5f, 0f, 5f, 2f), 0xFFFFA23A.toInt(), 0xFFC45E00.toInt())
        // water tank on top: clear plastic with water inside
        val tank = rr(-150f, -50f, -80f, -16f, 11f)
        fill.color = Color.argb(150, 190, 230, 255)
        c.drawPath(tank, fill)
        fill.shader = LinearGradient(0f, -36f, 0f, -18f, 0xFF4FC3F7.toInt(), 0xFF0D6EFD.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(-146f, -36f, -84f, -19f, 7f, 7f, fill)
        fill.shader = null
        c.drawPath(tank, line)
        shine(c, -140f, -44f, -100f, -44f, 3f, 170)
        flat(c, rr(-122f, -57f, -108f, -50f, 2f), 0xFFFF7A00.toInt(), outline = true)
        shine(c, -166f, -11f, -66f, -11f, 3f, 120)
    }

    private fun bomb(c: Canvas) {
        fill.shader = RadialGradient(-14f, 0f, 46f, 0xFF4A4A58.toInt(), 0xFF0B0B0F.toInt(), Shader.TileMode.CLAMP)
        c.drawCircle(0f, 12f, 34f, fill)
        fill.shader = null
        c.drawCircle(0f, 12f, 34f, line)
        fill.color = Color.argb(120, 255, 255, 255)
        c.drawOval(-22f, -10f, -6f, 2f, fill)
        part(c, rr(-11f, -30f, 11f, -19f, 3f), 0xFF7A7F88.toInt(), 0xFF3A3F47.toInt())
        thick(c, Path().apply { moveTo(0f, -30f); cubicTo(4f, -44f, 16f, -46f, 22f, -54f) }, 0xFFB98A50.toInt(), 3f)
        spark(c, 24f, -56f, 11f)
    }

    private fun spark(c: Canvas, x: Float, y: Float, r: Float) {
        fill.shader = RadialGradient(x, y, r * 1.6f, 0xFFFFF3B0.toInt(), 0x00FF9A00, Shader.TileMode.CLAMP)
        c.drawCircle(x, y, r * 1.6f, fill)
        fill.shader = null
        fill.color = 0xFFFFE066.toInt()
        val p = Path()
        p.moveTo(x, y - r); p.quadTo(x, y, x + r, y); p.quadTo(x, y, x, y + r); p.quadTo(x, y, x - r, y); p.quadTo(x, y, x, y - r)
        c.drawPath(p, fill)
    }

    private fun cloudShape(c: Canvas, alphaTop: Int = 255) {
        val p = Path()
        p.addCircle(-48f, 2f, 26f, Path.Direction.CW)
        p.addCircle(-14f, -14f, 34f, Path.Direction.CW)
        p.addCircle(26f, -6f, 29f, Path.Direction.CW)
        p.addCircle(54f, 6f, 20f, Path.Direction.CW)
        p.addRoundRect(-72f, 0f, 72f, 26f, 13f, 13f, Path.Direction.CW)
        p.op(Path().apply { addRect(-200f, -200f, 200f, 200f, Path.Direction.CW) }, Path.Op.INTERSECT)
        fill.shader = LinearGradient(0f, -48f, 0f, 26f, Color.argb(alphaTop, 110, 116, 132), 0xFF262931.toInt(), Shader.TileMode.CLAMP)
        c.drawPath(p, fill)
        fill.shader = null
        c.drawPath(p, line)
        fill.color = Color.argb(70, 255, 255, 255)
        c.drawCircle(-20f, -26f, 12f, fill)
    }

    private fun stormIcon(c: Canvas) {
        c.save()
        c.translate(0f, -14f)
        c.scale(0.9f, 0.9f)
        cloudShape(c)
        c.restore()
        val bolt = poly(4f, 6f, -18f, 40f, -2f, 40f, -12f, 68f, 20f, 30f, 4f, 30f, 14f, 6f)
        fill.color = 0xFFFFD23F.toInt()
        c.drawPath(bolt, fill)
        c.drawPath(bolt, line)
    }

    private fun termite(c: Canvas) {
        val leg = 0xFF6E4C2C.toInt()
        val oldW = line.strokeWidth
        line.color = leg
        line.strokeWidth = 4f
        for (k in 0..2) {
            val y = -6f + k * 10f
            c.drawLine(0f, y, 28f, y - 10f + k * 10f, line)
            c.drawLine(0f, y, -28f, y - 10f + k * 10f, line)
        }
        line.strokeWidth = 3f
        c.drawLine(0f, -30f, 12f, -46f, line)
        c.drawLine(0f, -30f, -12f, -46f, line)
        line.color = OUTLINE
        line.strokeWidth = oldW
        part(c, Path().apply { addOval(-15f, 0f, 15f, 44f, Path.Direction.CW) }, 0xFFF3E2C0.toInt(), 0xFFC8A878.toInt())
        line.color = Color.argb(120, 120, 90, 50)
        c.drawLine(-12f, 16f, 12f, 16f, line)
        c.drawLine(-11f, 28f, 11f, 28f, line)
        line.color = OUTLINE
        part(c, Path().apply { addOval(-11f, -16f, 11f, 6f, Path.Direction.CW) }, 0xFFE0C08C.toInt(), 0xFFB48A50.toInt())
        part(c, Path().apply { addCircle(0f, -24f, 11f, Path.Direction.CW) }, 0xFFC26A32.toInt(), 0xFF7A3A16.toInt())
        fill.color = Color.WHITE
        c.drawCircle(-4f, -27f, 2.5f, fill)
        c.drawCircle(4f, -27f, 2.5f, fill)
    }

    // ---- bitmaps ------------------------------------------------------------------------------

    /** A rendered picture and where the design origin sits inside it. */
    class Sprite(val bitmap: Bitmap, val originX: Float, val originY: Float)

    private val heldCache = HashMap<Long, Sprite>()
    private val iconCache = HashMap<Long, Bitmap>()
    private var cloudCache: Sprite? = null

    /** Pictures that are tools held in the hand (not bombs, clouds or bugs). */
    fun isTool(w: WeaponId): Boolean = w != WeaponId.BOMB && w != WeaponId.LIGHTNING && w != WeaponId.TERMITES

    /** Length in design units used to size held pictures. */
    fun designLength(w: WeaponId): Float = bounds(w).width()

    /** The held picture at [scale] px per design unit. */
    fun held(w: WeaponId, scale: Float): Sprite {
        val key = (w.ordinal.toLong() shl 32) or (scale * 1000f).toLong()
        return heldCache.getOrPut(key) {
            val b = bounds(w)
            val bw = ceil(b.width() * scale).toInt().coerceAtLeast(1)
            val bh = ceil(b.height() * scale).toInt().coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.scale(scale, scale)
            c.translate(-b.left, -b.top)
            drawDesign(c, w)
            Sprite(bmp, -b.left * scale, -b.top * scale)
        }
    }

    /**
     * Draws a held picture with its design origin at (x, y), rotated by [degrees]. [mirror] flips it
     * across its long axis so the grip stays below the barrel when it points left.
     */
    fun drawHeld(c: Canvas, w: WeaponId, x: Float, y: Float, degrees: Float, mirror: Boolean, scale: Float, alpha: Float) {
        if (alpha <= 0f) return
        val s = held(w, scale)
        blit.alpha = (alpha.coerceIn(0f, 1f) * 255).toInt()
        c.save()
        c.translate(x, y)
        c.rotate(degrees)
        if (mirror) c.scale(1f, -1f)
        c.drawBitmap(s.bitmap, -s.originX, -s.originY, blit)
        c.restore()
        blit.alpha = 255
    }

    /** A square icon of [sizePx], tools shown diagonally. */
    fun drawIcon(c: Canvas, w: WeaponId, cx: Float, cy: Float, sizePx: Float) {
        val px = sizePx.toInt().coerceAtLeast(8)
        val bmp = iconCache.getOrPut((w.ordinal.toLong() shl 32) or px.toLong()) { renderIcon(w, px) }
        c.drawBitmap(bmp, cx - px / 2f, cy - px / 2f, blit)
    }

    private fun renderIcon(w: WeaponId, px: Int): Bitmap {
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val b = bounds(w)
        // Tools point up-right; the hammer's handle points down-left with the head on top.
        val angle = when (w) {
            WeaponId.HAMMER -> 140f
            WeaponId.BOMB, WeaponId.LIGHTNING, WeaponId.TERMITES -> 0f
            else -> -35f
        }
        val rb = RectF(b)
        Matrix().apply { postRotate(angle) }.mapRect(rb)
        val k = px * 0.94f / max(rb.width(), rb.height())
        c.translate(px / 2f, px / 2f)
        c.scale(k, k)
        c.rotate(angle)
        c.translate(-b.centerX(), -b.centerY())
        drawDesign(c, w)
        return bmp
    }

    /** Storm cloud for lightning, [widthPx] wide, centred at (cx, cy). */
    fun drawCloud(c: Canvas, cx: Float, cy: Float, widthPx: Float, alpha: Float) {
        if (alpha <= 0f) return
        val scale = widthPx / 150f
        val cached = cloudCache
        val s = if (cached != null && cached.bitmap.width == ceil(150f * scale).toInt()) cached else {
            val bw = ceil(150f * scale).toInt().coerceAtLeast(1)
            val bh = ceil(84f * scale).toInt().coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val cc = Canvas(bmp)
            cc.scale(scale, scale)
            cc.translate(75f, 54f)
            cloudShape(cc)
            Sprite(bmp, 75f * scale, 54f * scale).also { cloudCache = it }
        }
        blit.alpha = (alpha.coerceIn(0f, 1f) * 255).toInt()
        c.drawBitmap(s.bitmap, cx - s.originX, cy - s.originY, blit)
        blit.alpha = 255
    }
}
