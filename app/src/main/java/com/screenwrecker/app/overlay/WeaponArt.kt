package com.screenwrecker.app.overlay

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.screenwrecker.app.core.WeaponId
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
        fill.alpha = 255; fill.shader = LinearGradient(0f, tmpR.top, 0f, tmpR.bottom, top, bottom, Shader.TileMode.CLAMP)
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
        WeaponId.MACHINE_GUN -> RectF(-216f, -46f, 4f, 62f)
        WeaponId.FLAMETHROWER -> RectF(-176f, -38f, 4f, 52f)
        WeaponId.LASER -> RectF(-190f, -39f, 6f, 54f)
        WeaponId.CHAINSAW -> RectF(-240f, -66f, 4f, 32f)
        WeaponId.WATER_GUN -> RectF(-180f, -58f, 4f, 58f)
        WeaponId.BOMB -> RectF(-50f, -66f, 50f, 50f)
        WeaponId.LIGHTNING -> RectF(-80f, -50f, 80f, 70f)
        WeaponId.TERMITES -> RectF(-42f, -56f, 42f, 50f)
        WeaponId.SHOTGUN -> RectF(-222f, -24f, 4f, 46f)
        WeaponId.ROCKET -> RectF(-226f, -34f, 10f, 56f)
        WeaponId.METEOR -> RectF(-46f, -64f, 66f, 46f)
        WeaponId.CLAW -> RectF(-172f, -48f, 6f, 48f)
        WeaponId.FREEZE -> RectF(-182f, -50f, 8f, 54f)
        WeaponId.PAINT -> RectF(-180f, -60f, 8f, 54f)
        WeaponId.MONSTER -> RectF(-62f, -66f, 62f, 50f)
        WeaponId.ACID -> RectF(-42f, -62f, 42f, 56f)
        WeaponId.BLACK_HOLE -> RectF(-60f, -46f, 60f, 46f)
        WeaponId.BIRDS -> RectF(-58f, -50f, 56f, 40f)
    }

    private fun drawDesign(c: Canvas, w: WeaponId) {
        when (w) {
            WeaponId.HAMMER -> hammer(c)
            WeaponId.MACHINE_GUN -> gatling(c)
            WeaponId.FLAMETHROWER -> flamethrower(c)
            WeaponId.LASER -> laser(c)
            WeaponId.CHAINSAW -> chainsaw(c)
            WeaponId.WATER_GUN -> waterGun(c)
            WeaponId.BOMB -> bomb(c)
            WeaponId.LIGHTNING -> stormIcon(c)
            WeaponId.TERMITES -> termite(c)
            WeaponId.SHOTGUN -> shotgun(c)
            WeaponId.ROCKET -> rocketLauncher(c)
            WeaponId.METEOR -> meteorIcon(c)
            WeaponId.CLAW -> claw(c)
            WeaponId.FREEZE -> freezeRay(c)
            WeaponId.PAINT -> paintBlaster(c)
            WeaponId.MONSTER -> monsterIcon(c)
            WeaponId.ACID -> acidFlask(c)
            WeaponId.BLACK_HOLE -> blackHoleIcon(c)
            WeaponId.BIRDS -> birdIcon(c)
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
        shine(c, -22f, -4f, 22f, -4f, 1.5f, 90)
        shine(c, -22f, -54f, 22f, -54f, 1.5f, 90)
        // steel wedge in the head
        flat(c, rr(10f, -40f, 18f, -18f, 2f), 0xFF8E96A1.toInt(), outline = true)
    }

    /** Spec 006: a gatling gun. Barrel cluster ends at the origin; motor and grips behind. */
    private fun gatling(c: Canvas) {
        val steelTop = 0xFFDDE3EA.toInt()
        val steelBot = 0xFF59616B.toInt()
        // carry handle over the receiver
        thick(c, Path().apply { moveTo(-196f, -20f); cubicTo(-192f, -44f, -150f, -44f, -146f, -20f) }, 0xFF2B2E34.toInt(), 6f)
        // ammo box hanging under the receiver, with a brass belt feeding the rotor
        part(c, rr(-190f, 22f, -146f, 58f, 4f), 0xFF7E8C44.toInt(), 0xFF3E4820.toInt())
        flat(c, rr(-184f, 34f, -152f, 39f, 1.5f), 0xFFF1C40F.toInt())
        flat(c, rr(-172f, 22f, -164f, 28f, 1.5f), 0xFF2B2E34.toInt(), outline = true)
        shine(c, -186f, 26f, -150f, 26f, 2f, 90)
        val belt = Path().apply { moveTo(-152f, 27f); cubicTo(-144f, 34f, -134f, 30f, -130f, 16f) }
        thick(c, belt, 0xFFE0A93A.toInt(), 6f)
        val oldW = line.strokeWidth
        line.color = 0xFF7A5414.toInt()
        line.strokeWidth = 1.5f
        for (t in floatArrayOf(0.2f, 0.45f, 0.7f)) {
            val u = 1f - t
            val x = u * u * u * -152f + 3f * u * u * t * -144f + 3f * u * t * t * -134f + t * t * t * -130f
            val y = u * u * u * 27f + 3f * u * u * t * 34f + 3f * u * t * t * 30f + t * t * t * 16f
            c.drawLine(x - 3f, y - 3f, x + 3f, y + 3f, line)
        }
        line.color = OUTLINE
        line.strokeWidth = oldW
        // pistol grip at the back
        part(c, poly(-212f, 10f, -196f, 10f, -191f, 48f, -207f, 52f), 0xFF3A3F47.toInt(), 0xFF16181C.toInt())
        // receiver and motor
        part(c, rr(-204f, -22f, -146f, 22f, 9f), 0xFF6A717B.toInt(), 0xFF262A30.toInt())
        flat(c, rr(-198f, -3f, -152f, 4f, 2f), 0xFFFF6A2B.toInt())
        fill.color = 0xFF1B1E23.toInt()
        for (x in floatArrayOf(-192f, -184f, -176f)) c.drawRoundRect(x, -16f, x + 4f, -8f, 1.5f, 1.5f, fill)
        shine(c, -198f, -16f, -152f, -16f, 2.5f, 120)
        // rotor housing (cylinder seen from the side)
        part(c, rr(-150f, -19f, -122f, 19f, 5f), 0xFF8A929C.toInt(), 0xFF2F343B.toInt())
        line.color = Color.argb(150, 20, 22, 26)
        line.strokeWidth = 2f
        for (x in floatArrayOf(-142f, -136f, -130f)) c.drawLine(x, -16f, x, 16f, line)
        line.color = OUTLINE
        line.strokeWidth = oldW
        shine(c, -147f, -14f, -125f, -14f, 2f, 130)
        // barrels: two behind (darker), three in front
        for (yc in floatArrayOf(-4.5f, 4.5f)) part(c, rr(-124f, yc - 3f, -3f, yc + 3f, 2f), 0xFF7C848E.toInt(), 0xFF30353C.toInt())
        for (yc in floatArrayOf(-9f, 0f, 9f)) {
            part(c, rr(-124f, yc - 3.2f, -1f, yc + 3.2f, 2f), steelTop, steelBot)
            shine(c, -120f, yc - 1.6f, -6f, yc - 1.6f, 1.2f, 150)
            fill.color = 0xFF0C0D10.toInt()
            c.drawRoundRect(-3f, yc - 1.6f, 0f, yc + 1.6f, 1f, 1f, fill)
        }
        // clamps holding the barrels together
        for (x in floatArrayOf(-80f, -24f)) {
            part(c, rr(x, -15f, x + 8f, 15f, 3f), 0xFF4A5059.toInt(), 0xFF1B1E23.toInt())
            shine(c, x + 2f, -12f, x + 2f, 12f, 1.5f, 110)
        }
    }

    /**
     * Spec 006: bright streaks that run across the gatling barrels to show them spinning, drawn on
     * top of the held picture with the same placement as [drawHeld]. [phase] is in turns.
     */
    fun drawGatlingSpin(
        c: Canvas, x: Float, y: Float, degrees: Float, mirror: Boolean, scale: Float, phase: Float, strength: Float,
    ) {
        if (strength <= 0.02f) return
        c.save()
        c.translate(x, y)
        c.rotate(degrees)
        if (mirror) c.scale(1f, -1f)
        c.scale(scale, scale)
        val oldW = line.strokeWidth
        val oldC = line.color
        line.strokeWidth = 2.2f
        for (k in 0 until 3) {
            var f = (phase + k / 3f) % 1f
            if (f < 0f) f += 1f
            // a streak sweeps from the top barrel to the bottom one, fading at the edges
            val yy = -12f + f * 24f
            val a = (kotlin.math.sin(f * Math.PI).toFloat() * 200f * strength).toInt().coerceIn(0, 255)
            line.color = Color.argb(a, 255, 255, 255)
            for (seg in floatArrayOf(-118f, -72f, -16f)) {
                val end = if (seg == -118f) -82f else if (seg == -72f) -26f else -4f
                c.drawLine(seg, yy, end, yy, line)
            }
        }
        line.strokeWidth = oldW
        line.color = oldC
        c.restore()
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
        fill.alpha = 255; fill.shader = RadialGradient(3f, 13f, 7f, 0xFFBFE9FF.toInt(), 0x002E7BFF, Shader.TileMode.CLAMP)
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
        fill.alpha = 255; fill.shader = RadialGradient(-4f, 0f, 9f, 0xFFFFFFFF.toInt(), 0xFF22D3EE.toInt(), Shader.TileMode.CLAMP)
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
        fill.alpha = 255; fill.shader = LinearGradient(0f, -36f, 0f, -18f, 0xFF4FC3F7.toInt(), 0xFF0D6EFD.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(-146f, -36f, -84f, -19f, 7f, 7f, fill)
        fill.shader = null
        c.drawPath(tank, line)
        shine(c, -140f, -44f, -100f, -44f, 3f, 170)
        flat(c, rr(-122f, -57f, -108f, -50f, 2f), 0xFFFF7A00.toInt(), outline = true)
        shine(c, -166f, -11f, -66f, -11f, 3f, 120)
    }

    private fun bomb(c: Canvas) {
        bombBody(c)
        thick(c, Path().apply { moveTo(0f, -30f); cubicTo(4f, -44f, 16f, -46f, 22f, -54f) }, 0xFFB98A50.toInt(), 3f)
        spark(c, 24f, -56f, 11f)
    }

    /** The bomb without its fuse cord: ball, highlight and cap (spec 005 dropped bomb). */
    private fun bombBody(c: Canvas) {
        fill.alpha = 255; fill.shader = RadialGradient(-14f, 0f, 46f, 0xFF4A4A58.toInt(), 0xFF0B0B0F.toInt(), Shader.TileMode.CLAMP)
        c.drawCircle(0f, 12f, 34f, fill)
        fill.shader = null
        c.drawCircle(0f, 12f, 34f, line)
        fill.color = Color.argb(120, 255, 255, 255)
        c.drawOval(-22f, -10f, -6f, 2f, fill)
        part(c, rr(-11f, -30f, 11f, -19f, 3f), 0xFF7A7F88.toInt(), 0xFF3A3F47.toInt())
    }

    private fun spark(c: Canvas, x: Float, y: Float, r: Float) {
        fill.alpha = 255; fill.shader = RadialGradient(x, y, r * 1.6f, 0xFFFFF3B0.toInt(), 0x00FF9A00, Shader.TileMode.CLAMP)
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
        fill.alpha = 255; fill.shader = LinearGradient(0f, -48f, 0f, 26f, Color.argb(alphaTop, 110, 116, 132), 0xFF262931.toInt(), Shader.TileMode.CLAMP)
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
        val leg = 0xFF4A2E18.toInt()
        val oldW = line.strokeWidth
        // six jointed legs
        line.color = leg
        line.strokeWidth = 4f
        for (k in 0..2) {
            val y = -8f + k * 11f
            val bend = -8f + k * 9f
            for (sx in floatArrayOf(-1f, 1f)) {
                c.drawLine(0f, y, sx * 20f, y + bend * 0.4f - 6f, line)
                c.drawLine(sx * 20f, y + bend * 0.4f - 6f, sx * 32f, y + bend + 2f, line)
            }
        }
        // antennae with little knobs
        line.strokeWidth = 3f
        for (sx in floatArrayOf(-1f, 1f)) {
            c.drawLine(sx * 4f, -32f, sx * 12f, -44f, line)
            c.drawLine(sx * 12f, -44f, sx * 22f, -50f, line)
        }
        line.color = OUTLINE
        line.strokeWidth = oldW
        // abdomen: honey-coloured, striped, glossy
        val abdomen = Path().apply { addOval(-16f, 0f, 16f, 46f, Path.Direction.CW) }
        fill.alpha = 255; fill.shader = RadialGradient(-5f, 14f, 30f, 0xFFFFE6B0.toInt(), 0xFFC8893E.toInt(), Shader.TileMode.CLAMP)
        c.drawPath(abdomen, fill)
        fill.shader = null
        line.color = Color.argb(140, 110, 66, 24)
        line.strokeWidth = 2.5f
        for (y in floatArrayOf(13f, 22f, 31f)) c.drawLine(-14f, y, 14f, y, line)
        line.color = OUTLINE
        line.strokeWidth = oldW
        c.drawPath(abdomen, line)
        fill.color = Color.argb(150, 255, 255, 255)
        c.drawOval(-10f, 6f, -3f, 18f, fill)
        // thorax
        part(c, Path().apply { addOval(-11f, -16f, 11f, 4f, Path.Direction.CW) }, 0xFFE7B573.toInt(), 0xFFA8692E.toInt())
        // head with mandibles
        fill.color = 0xFF3A1E0C.toInt()
        c.drawPath(poly(-6f, -32f, -12f, -42f, -3f, -38f), fill)
        c.drawPath(poly(6f, -32f, 12f, -42f, 3f, -38f), fill)
        part(c, Path().apply { addCircle(0f, -25f, 11f, Path.Direction.CW) }, 0xFFD9772F.toInt(), 0xFF7E3A12.toInt())
        fill.color = Color.WHITE
        c.drawCircle(-4f, -27f, 3f, fill)
        c.drawCircle(4f, -27f, 3f, fill)
        fill.color = OUTLINE
        c.drawCircle(-3.5f, -26.5f, 1.5f, fill)
        c.drawCircle(4.5f, -26.5f, 1.5f, fill)
        fill.color = Color.argb(120, 255, 255, 255)
        c.drawCircle(-5f, -31f, 3f, fill)
    }

    private fun shotgun(c: Canvas) {
        // wooden stock with a rubber butt pad
        part(c, poly(-150f, -10f, -212f, -2f, -216f, 30f, -200f, 34f, -150f, 12f), 0xFFC8843F.toInt(), 0xFF7A4520.toInt())
        flat(c, poly(-212f, -2f, -220f, 0f, -222f, 30f, -216f, 30f), 0xFF26282D.toInt(), outline = true)
        shine(c, -200f, 4f, -158f, -2f, 2.5f, 90)
        // grip and trigger guard
        thick(c, Path().apply { moveTo(-138f, 12f); quadTo(-134f, 28f, -118f, 24f); lineTo(-112f, 12f) }, 0xFF3A3F47.toInt(), 3f)
        flat(c, rr(-128f, 12f, -124f, 22f, 2f), OUTLINE)
        // receiver
        part(c, rr(-158f, -14f, -104f, 13f, 5f), 0xFF4A5059.toInt(), 0xFF1B1E23.toInt())
        flat(c, rr(-150f, -6f, -120f, 0f, 2f), 0xFF22252A.toInt())
        // magazine tube under the barrel
        part(c, rr(-108f, 1f, -18f, 10f, 4f), 0xFF5A616B.toInt(), 0xFF22252A.toInt())
        // barrel
        part(c, rr(-108f, -11f, 0f, -1f, 3f), 0xFF9AA2AD.toInt(), 0xFF3F444C.toInt())
        flat(c, rr(-6f, -12f, 0f, 0f, 2f), 0xFF33373E.toInt(), outline = true)
        // brass bead sight
        fill.color = 0xFFFFD166.toInt()
        c.drawCircle(-10f, -14f, 3.5f, fill)
        c.drawCircle(-10f, -14f, 3.5f, line)
        // wooden pump with grip grooves
        part(c, rr(-86f, -3f, -40f, 16f, 6f), 0xFFD08A45.toInt(), 0xFF83491F.toInt())
        line.color = Color.argb(130, 70, 36, 12)
        for (k in 0..5) {
            val x = -80f + k * 7f
            c.drawLine(x, 1f, x, 12f, line)
        }
        line.color = OUTLINE
        shine(c, -100f, -8f, -8f, -8f, 2f, 150)
        shine(c, -152f, -9f, -110f, -9f)
    }

    private fun rocketLauncher(c: Canvas) {
        // grips under the tube
        part(c, poly(-120f, 14f, -104f, 14f, -98f, 50f, -115f, 53f), 0xFF3A3F47.toInt(), 0xFF16181C.toInt())
        part(c, poly(-70f, 14f, -56f, 14f, -54f, 40f, -68f, 42f), 0xFF3A3F47.toInt(), 0xFF16181C.toInt())
        flat(c, rr(-128f, 14f, -124f, 26f, 2f), OUTLINE)
        // olive tube, flared at the back
        part(c, poly(-224f, -22f, -200f, -16f, -200f, 16f, -224f, 22f), 0xFF7E8C4A.toInt(), 0xFF3E4722.toInt())
        part(c, rr(-206f, -16f, -16f, 16f, 6f), 0xFF8C9A52.toInt(), 0xFF46502A.toInt())
        // front lip
        part(c, rr(-22f, -19f, -10f, 19f, 3f), 0xFF5D6834.toInt(), 0xFF2E3518.toInt())
        // yellow and black warning band
        flat(c, rr(-170f, -16f, -146f, 16f, 1f), 0xFFFFC93C.toInt())
        fill.color = OUTLINE
        for (k in 0..2) c.drawPath(poly(-170f + k * 9f, 16f, -164f + k * 9f, 16f, -158f + k * 9f, -16f, -164f + k * 9f, -16f), fill)
        c.drawRect(-170f, -16f, -146f, 16f, line)
        // sight box
        part(c, rr(-120f, -32f, -86f, -16f, 3f), 0xFF3A3F47.toInt(), 0xFF16181C.toInt())
        fill.color = 0xFF7FE7FF.toInt()
        c.drawCircle(-92f, -24f, 4f, fill)
        // red warhead peeking out of the front
        part(c, poly(-12f, -12f, 8f, 0f, -12f, 12f), 0xFFFF5A4A.toInt(), 0xFFB3241A.toInt())
        shine(c, -196f, -10f, -30f, -10f, 3f, 110)
    }

    /** The flying rocket: nose at the origin pointing +x. */
    private fun missile(c: Canvas) {
        // fins
        part(c, poly(-62f, -6f, -78f, -18f, -84f, -18f, -76f, -6f), 0xFFFF5A4A.toInt(), 0xFFB3241A.toInt())
        part(c, poly(-62f, 6f, -78f, 18f, -84f, 18f, -76f, 6f), 0xFFFF5A4A.toInt(), 0xFFB3241A.toInt())
        // body
        part(c, rr(-80f, -8f, -18f, 8f, 4f), 0xFFF4F5F7.toInt(), 0xFF9AA2AD.toInt())
        flat(c, rr(-50f, -8f, -42f, 8f, 1f), 0xFFFFC93C.toInt(), outline = true)
        // nose cone
        part(c, Path().apply { moveTo(-20f, -8f); quadTo(-4f, -8f, 2f, 0f); quadTo(-4f, 8f, -20f, 8f); close() }, 0xFFFF5A4A.toInt(), 0xFFB3241A.toInt())
        shine(c, -74f, -4f, -24f, -4f, 2f, 170)
    }

    private fun rock(c: Canvas) {
        val p = poly(-30f, -6f, -20f, -26f, 2f, -32f, 24f, -22f, 32f, 0f, 24f, 24f, 0f, 32f, -22f, 24f, -32f, 10f)
        fill.alpha = 255; fill.shader = RadialGradient(-10f, -12f, 46f, 0xFF8E7A6A.toInt(), 0xFF2F241E.toInt(), Shader.TileMode.CLAMP)
        c.drawPath(p, fill)
        fill.shader = null
        // glowing cracks
        val oldW = line.strokeWidth
        line.strokeWidth = 3f
        line.color = 0xFFFF8A1E.toInt()
        c.drawLine(-14f, 4f, 2f, 10f, line)
        c.drawLine(2f, 10f, 12f, 22f, line)
        c.drawLine(2f, 10f, 18f, 2f, line)
        line.color = OUTLINE
        line.strokeWidth = oldW
        // craters
        fill.color = Color.argb(110, 0, 0, 0)
        c.drawCircle(-12f, -14f, 6f, fill)
        c.drawCircle(14f, -10f, 4f, fill)
        c.drawCircle(-14f, 16f, 4f, fill)
        fill.color = Color.argb(70, 255, 255, 255)
        c.drawCircle(-14f, -16f, 3f, fill)
        c.drawPath(p, line)
    }

    private fun meteorIcon(c: Canvas) {
        // fire tail streaming up and to the right
        val tail = Path().apply {
            moveTo(-24f, -18f)
            quadTo(20f, -60f, 64f, -62f)
            quadTo(40f, -30f, 30f, 20f)
            quadTo(10f, 4f, -24f, -18f)
            close()
        }
        fill.alpha = 255; fill.shader = LinearGradient(64f, -62f, -10f, 0f, 0x00FFD23F, 0xFFFF5A1F.toInt(), Shader.TileMode.CLAMP)
        c.drawPath(tail, fill)
        val inner = Path().apply {
            moveTo(-10f, -10f)
            quadTo(20f, -40f, 46f, -46f)
            quadTo(28f, -20f, 22f, 10f)
            close()
        }
        fill.alpha = 255; fill.shader = LinearGradient(46f, -46f, 0f, 0f, 0x00FFFFFF, 0xFFFFE680.toInt(), Shader.TileMode.CLAMP)
        c.drawPath(inner, fill)
        fill.shader = null
        c.save()
        c.translate(-6f, 10f)
        rock(c)
        c.restore()
    }

    /**
     * Spec 007 US2: a cat's paw swiping. Orange tabby forearm with fluffy edges and stripes, the
     * paw seen from below with pink toe beans, and four curved glossy claws reaching the origin.
     */
    private fun claw(c: Canvas) {
        val oldW = line.strokeWidth
        // fluffy forearm: a soft scalloped edge top and bottom
        val arm = Path().apply {
            moveTo(-172f, -20f)
            var x = -172f
            while (x < -84f) {
                quadTo(x + 6f, -30f, x + 12f, -23f); x += 12f
            }
            lineTo(-70f, -26f)
            lineTo(-70f, 26f)
            x = -84f
            while (x > -172f) {
                quadTo(x - 6f, 32f, x - 12f, 24f); x -= 12f
            }
            close()
        }
        part(c, arm, 0xFFFFB55E.toInt(), 0xFFC8661E.toInt())
        // tabby stripes, slightly curved, darker at the top
        line.color = 0xCC8A3C10.toInt()
        line.strokeWidth = 6f
        for (x in floatArrayOf(-158f, -134f, -110f, -88f)) {
            c.drawPath(Path().apply { moveTo(x - 4f, -24f); quadTo(x + 5f, -12f, x, -2f) }, line)
            c.drawPath(Path().apply { moveTo(x + 2f, 24f); quadTo(x + 8f, 14f, x + 4f, 7f) }, line)
        }
        line.color = OUTLINE
        line.strokeWidth = oldW
        c.drawPath(arm, line)
        // fur tufts on the edge
        shine(c, -160f, -18f, -96f, -20f, 3f, 120)
        // claws: thin crescents from each toe, curving down at the tip
        val toes = floatArrayOf(-29f, -10f, 10f, 29f)
        for (ty in toes) {
            val spread = ty * 0.22f
            val bx = -30f + kotlin.math.abs(ty) * 0.12f
            val tipX = 4f - kotlin.math.abs(ty) * 0.22f
            val tipY = ty + spread + 7f
            val p = Path().apply {
                moveTo(bx, ty - 4.5f)
                quadTo(tipX - 6f, ty - 6f + spread, tipX, tipY)
                quadTo(tipX - 10f, ty + 1f + spread, bx, ty + 4.5f)
                close()
            }
            part(c, p, 0xFFFFFFFF.toInt(), 0xFFD8CDB8.toInt())
            shine(c, bx + 3f, ty - 2.5f, tipX - 8f, ty - 2f + spread, 1.4f, 200)
        }
        // paw (underside): cream oval plus four toe lobes
        val paw = Path().apply {
            addOval(-92f, -36f, -36f, 36f, Path.Direction.CW)
            for (ty in toes) addCircle(-36f, ty, 11.5f, Path.Direction.CW)
        }
        part(c, paw, 0xFFFFF4E4.toInt(), 0xFFE9C9A4.toInt())
        // pink main pad (three lobes) and toe beans
        val pad = Path().apply {
            addOval(-76f, -17f, -52f, 17f, Path.Direction.CW)
            addCircle(-70f, -11f, 10f, Path.Direction.CW)
            addCircle(-70f, 11f, 10f, Path.Direction.CW)
        }
        part(c, pad, 0xFFFFA9C0.toInt(), 0xFFE27393.toInt(), outline = false)
        for (ty in toes) {
            part(c, Path().apply { addOval(-42f, ty - 7f, -29f, ty + 7f, Path.Direction.CW) }, 0xFFFFA9C0.toInt(), 0xFFE27393.toInt(), outline = false)
            fill.color = Color.argb(150, 255, 255, 255)
            c.drawOval(-39f, ty - 5f, -34f, ty - 1f, fill)
        }
        fill.color = Color.argb(150, 255, 255, 255)
        c.drawOval(-72f, -12f, -62f, -4f, fill)
        c.drawPath(paw, line)
    }

    // ---- spec 007 new weapon icons ----------------------------------------------------------------

    /** A green horned monster head with its mouth wide open. */
    private fun monsterIcon(c: Canvas) {
        val oldW = line.strokeWidth
        // horns
        for (sx in floatArrayOf(-1f, 1f)) {
            part(c, poly(sx * 26f, -40f, sx * 46f, -66f, sx * 44f, -36f), 0xFFFFF4D6.toInt(), 0xFFC9B486.toInt())
        }
        // head
        val head = Path().apply { addRoundRect(-58f, -48f, 58f, 46f, 46f, 40f, Path.Direction.CW) }
        part(c, head, 0xFF86E85A.toInt(), 0xFF2E7A1E.toInt())
        fill.color = 0x553A7A1E
        c.drawCircle(-38f, -30f, 6f, fill)
        c.drawCircle(42f, -22f, 4f, fill)
        // open mouth
        val mouth = Path().apply { addOval(-42f, -2f, 42f, 38f, Path.Direction.CW) }
        flat(c, mouth, 0xFF5A0E18.toInt(), outline = true)
        fill.color = 0xFFE0607A.toInt()
        c.drawOval(-22f, 22f, 22f, 36f, fill)
        // fangs top and bottom
        for (k in 0..4) {
            val x = -30f + k * 15f
            val big = k == 0 || k == 4
            flat(c, poly(x - 6f, 2f, x, if (big) 18f else 12f, x + 6f, 2f), 0xFFFFFBEA.toInt(), outline = true)
        }
        for (k in 0..3) {
            val x = -22f + k * 15f
            flat(c, poly(x - 5f, 36f, x, 26f, x + 5f, 36f), 0xFFFFFBEA.toInt(), outline = true)
        }
        // angry eyes and brows
        for (sx in floatArrayOf(-1f, 1f)) {
            fill.color = 0xFFFFE04A.toInt()
            c.drawCircle(sx * 22f, -20f, 11f, fill)
            c.drawCircle(sx * 22f, -20f, 11f, line)
            fill.color = OUTLINE
            c.drawOval(sx * 22f - 3f, -28f, sx * 22f + 3f, -12f, fill)
            fill.color = Color.WHITE
            c.drawCircle(sx * 22f - 4f, -24f, 2.5f, fill)
            line.strokeWidth = 5f
            c.drawLine(sx * 8f, -32f, sx * 34f, -38f, line)
            line.strokeWidth = oldW
        }
        shine(c, -40f, -38f, -16f, -44f, 4f, 120)
    }

    /** A round glass flask of glowing green acid with bubbles and a drip. */
    private fun acidFlask(c: Canvas) {
        // glow behind
        fill.alpha = 255; fill.shader = RadialGradient(0f, 20f, 56f, 0x8866FF3A.toInt(), 0x0066FF3A, Shader.TileMode.CLAMP)
        c.drawCircle(0f, 20f, 56f, fill)
        fill.shader = null
        val glass = Path().apply {
            addCircle(0f, 20f, 34f, Path.Direction.CW)
            addRect(-11f, -44f, 11f, -6f, Path.Direction.CW)
        }
        flat(c, glass, 0x55DFF6FF)
        // liquid: lower part of the bulb
        val liquid = Path().apply { addCircle(0f, 20f, 31f, Path.Direction.CW) }
        liquid.op(Path().apply { addRect(-40f, 8f, 40f, 60f, Path.Direction.CW) }, Path.Op.INTERSECT)
        part(c, liquid, 0xFFB6FF5A.toInt(), 0xFF2FA82A.toInt(), outline = false)
        // surface ellipse and bubbles
        fill.color = 0xFFD8FF8A.toInt()
        c.drawOval(-28f, 5f, 28f, 12f, fill)
        fill.color = Color.argb(200, 230, 255, 200)
        c.drawCircle(-10f, 24f, 4f, fill)
        c.drawCircle(8f, 34f, 3f, fill)
        c.drawCircle(14f, 18f, 2.5f, fill)
        c.drawCircle(-2f, -2f, 3f, fill)
        c.drawCircle(4f, -14f, 2f, fill)
        c.drawPath(glass, line)
        // cork
        part(c, rr(-14f, -60f, 14f, -42f, 4f), 0xFFD9A56A.toInt(), 0xFF8C5A2A.toInt())
        // glass shine
        shine(c, -22f, 4f, -24f, 28f, 4f, 170)
        shine(c, -6f, -38f, -6f, -16f, 3f, 150)
        // drip running down the side
        fill.color = 0xFF7BEA3C.toInt()
        val drip = Path().apply { moveTo(26f, 36f); quadTo(30f, 46f, 32f, 50f); quadTo(26f, 56f, 22f, 50f); close() }
        c.drawPath(drip, fill)
    }

    /** A black hole: dark core and a tilted, glowing accretion disc. */
    private fun blackHoleIcon(c: Canvas) {
        c.save()
        c.rotate(-18f)
        // outer glow
        fill.alpha = 255; fill.shader = RadialGradient(0f, 0f, 60f, intArrayOf(0x00000000, 0x88B04CFF.toInt(), 0x00B04CFF), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawOval(-60f, -40f, 60f, 40f, fill)
        fill.shader = null
        // back half of the disc
        val oldW = line.strokeWidth
        line.strokeCap = Paint.Cap.ROUND
        for ((k, col) in listOf(0xFFFF8A2E.toInt(), 0xFFFFD66E.toInt(), 0xFFC26BFF.toInt()).withIndex()) {
            line.color = col
            line.strokeWidth = 7f - k * 2f
            val r = 50f - k * 9f
            c.drawArc(-r, -r * 0.34f, r, r * 0.34f, 180f, 180f, false, line)
        }
        // core with a light ring
        fill.color = 0xFF050208.toInt()
        c.drawCircle(0f, 0f, 22f, fill)
        line.color = 0xFFFFE9B0.toInt()
        line.strokeWidth = 2.5f
        c.drawCircle(0f, 0f, 23f, line)
        // front half of the disc over the core
        for ((k, col) in listOf(0xFFFF8A2E.toInt(), 0xFFFFD66E.toInt(), 0xFFC26BFF.toInt()).withIndex()) {
            line.color = col
            line.strokeWidth = 7f - k * 2f
            val r = 50f - k * 9f
            c.drawArc(-r, -r * 0.34f, r, r * 0.34f, 0f, 180f, false, line)
        }
        line.color = OUTLINE
        line.strokeWidth = oldW
        c.restore()
        // a few stars being pulled in
        fill.color = Color.WHITE
        c.drawCircle(-44f, -34f, 2.5f, fill)
        c.drawCircle(40f, 30f, 2f, fill)
        c.drawCircle(46f, -28f, 1.8f, fill)
    }

    /** A little sparrow in flight. */
    private fun birdIcon(c: Canvas) {
        val oldW = line.strokeWidth
        // far wing
        part(c, Path().apply { moveTo(-6f, -6f); quadTo(-4f, -40f, 18f, -48f); quadTo(18f, -20f, 10f, -4f); close() }, 0xFF8A5A30.toInt(), 0xFF5E3D22.toInt())
        // tail
        part(c, poly(-30f, -2f, -56f, -14f, -58f, -2f, -54f, 10f, -30f, 8f), 0xFF7A4E2A.toInt(), 0xFF4A2E18.toInt())
        // body
        val body = Path().apply { addOval(-38f, -20f, 22f, 22f, Path.Direction.CW) }
        part(c, body, 0xFFC08A54.toInt(), 0xFF7A4E2A.toInt(), outline = false)
        fill.color = 0xFFF5E8CE.toInt()
        c.drawOval(-18f, -2f, 22f, 22f, fill)
        c.drawPath(body, line)
        // head
        val head = Path().apply { addCircle(26f, -18f, 17f, Path.Direction.CW) }
        part(c, head, 0xFFB07A48.toInt(), 0xFF7A4E2A.toInt(), outline = false)
        fill.color = 0xFF7A3E1E.toInt()
        c.drawArc(9f, -35f, 43f, -1f, 190f, 160f, false, fill)
        fill.color = 0xFFF5E8CE.toInt()
        c.drawOval(22f, -16f, 38f, -4f, fill)
        c.drawPath(head, line)
        // beak and eye
        flat(c, poly(40f, -24f, 56f, -18f, 40f, -12f), 0xFFF2A033.toInt(), outline = true)
        fill.color = OUTLINE
        c.drawCircle(32f, -22f, 4f, fill)
        fill.color = Color.WHITE
        c.drawCircle(33.5f, -23.5f, 1.4f, fill)
        // near wing raised
        part(c, Path().apply { moveTo(-20f, -4f); quadTo(-26f, -38f, -4f, -50f); quadTo(4f, -24f, 6f, -2f); close() }, 0xFFA06C3C.toInt(), 0xFF6E4626.toInt())
        line.color = Color.argb(120, 255, 240, 210)
        line.strokeWidth = 2.5f
        c.drawLine(-14f, -14f, 0f, -14f, line)
        c.drawLine(-16f, -26f, -4f, -28f, line)
        line.color = OUTLINE
        line.strokeWidth = oldW
        // tiny legs tucked
        line.color = 0xFFD9893A.toInt()
        c.drawLine(-4f, 22f, -8f, 32f, line)
        c.drawLine(4f, 22f, 2f, 32f, line)
        line.color = OUTLINE
    }

    private fun freezeRay(c: Canvas) {
        // grip
        part(c, poly(-130f, 12f, -112f, 12f, -106f, 50f, -123f, 52f), 0xFF2F6BB5.toInt(), 0xFF173A6B.toInt())
        flat(c, rr(-138f, 12f, -134f, 24f, 2f), OUTLINE)
        // body
        part(c, rr(-178f, -18f, -70f, 14f, 12f), 0xFFE9F6FF.toInt(), 0xFF8DB6D6.toInt())
        flat(c, rr(-168f, -4f, -80f, 1f, 2f), 0xFF5BC8FF.toInt())
        // glass tank with ice-blue liquid and a snowflake
        val tank = Path().apply { addCircle(-128f, -28f, 18f, Path.Direction.CW) }
        fill.alpha = 255; fill.shader = RadialGradient(-134f, -34f, 22f, 0xFFE6FBFF.toInt(), 0xFF2AA8F2.toInt(), Shader.TileMode.CLAMP)
        c.drawPath(tank, fill)
        fill.shader = null
        c.drawPath(tank, line)
        val oldW = line.strokeWidth
        line.color = Color.WHITE
        line.strokeWidth = 2.5f
        for (k in 0..2) {
            val a = Math.toRadians(k * 60.0)
            val dx = (10 * Math.cos(a)).toFloat()
            val dy = (10 * Math.sin(a)).toFloat()
            c.drawLine(-128f - dx, -28f - dy, -128f + dx, -28f + dy, line)
        }
        line.color = OUTLINE
        line.strokeWidth = oldW
        // coil rings around the emitter
        part(c, rr(-74f, -7f, -14f, 7f, 3f), 0xFFBFD6E6.toInt(), 0xFF5D7A90.toInt())
        for (x in floatArrayOf(-62f, -46f, -30f)) part(c, rr(x, -15f, x + 8f, 15f, 3f), 0xFF7FE0FF.toInt(), 0xFF1C7FB8.toInt())
        // emitter dish
        part(c, poly(-16f, -8f, 4f, -18f, 4f, 18f, -16f, 8f), 0xFFDDF3FF.toInt(), 0xFF7AA6C4.toInt())
        fill.alpha = 255; fill.shader = RadialGradient(2f, 0f, 10f, 0xFFFFFFFF.toInt(), 0x002AA8F2, Shader.TileMode.CLAMP)
        c.drawCircle(2f, 0f, 10f, fill)
        fill.shader = null
        shine(c, -168f, -12f, -78f, -12f, 3f, 170)
    }

    private fun paintBlaster(c: Canvas) {
        // grip and trigger
        part(c, poly(-136f, 12f, -116f, 12f, -110f, 50f, -128f, 52f), 0xFF2D2F36.toInt(), 0xFF101114.toInt())
        flat(c, rr(-144f, 12f, -140f, 24f, 2f), OUTLINE)
        // body
        part(c, rr(-176f, -18f, -64f, 14f, 13f), 0xFFFF5FA2.toInt(), 0xFFC21E66.toInt())
        // paint can on top with three colours inside
        val can = rr(-150f, -56f, -96f, -18f, 7f)
        fill.color = 0xFFF0F1F4.toInt()
        c.drawPath(can, fill)
        fill.color = 0xFF2EC4FF.toInt(); c.drawRect(-148f, -30f, -98f, -20f, fill)
        fill.color = 0xFFFFD23F.toInt(); c.drawRect(-148f, -40f, -98f, -30f, fill)
        fill.color = 0xFF57D96A.toInt(); c.drawRect(-148f, -46f, -98f, -40f, fill)
        c.drawPath(can, line)
        flat(c, rr(-154f, -60f, -92f, -52f, 3f), 0xFF8E96A1.toInt(), outline = true)
        shine(c, -144f, -50f, -144f, -24f, 3f, 150)
        // drip on the body
        fill.color = 0xFF2EC4FF.toInt()
        c.drawPath(Path().apply { moveTo(-110f, -18f); quadTo(-108f, -6f, -104f, -2f); quadTo(-100f, -6f, -98f, -18f); close() }, fill)
        // barrel and wide nozzle
        part(c, rr(-68f, -8f, -22f, 8f, 4f), 0xFF8E96A1.toInt(), 0xFF3F444C.toInt())
        part(c, poly(-24f, -9f, 6f, -16f, 6f, 16f, -24f, 9f), 0xFFFFD23F.toInt(), 0xFFC88A00.toInt())
        shine(c, -168f, -12f, -72f, -12f, 3f, 150)
    }

    // ---- bitmaps ------------------------------------------------------------------------------

    /** A rendered picture and where the design origin sits inside it, plus its soft shadow. */
    class Sprite(val bitmap: Bitmap, val originX: Float, val originY: Float) {
        /** Blurred alpha copy of [bitmap]; drawn at (shadowDx, shadowDy) relative to [bitmap]. */
        var shadow: Bitmap? = null
        var shadowDx = 0f
        var shadowDy = 0f
    }

    private val heldCache = HashMap<Long, Sprite>()
    private val iconCache = HashMap<Long, Bitmap>()
    private val extraCache = HashMap<Long, Sprite>()
    private var cloudCache: Sprite? = null
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        color = Color.argb(95, 0, 0, 0)
    }

    /** Pictures that are tools held in the hand (not bombs, clouds, rocks or bugs). */
    fun isTool(w: WeaponId): Boolean =
        w != WeaponId.BOMB && w != WeaponId.LIGHTNING && w != WeaponId.TERMITES && w != WeaponId.METEOR &&
            w != WeaponId.MONSTER && w != WeaponId.ACID && w != WeaponId.BLACK_HOLE && w != WeaponId.BIRDS

    /** Length in design units used to size held pictures. */
    fun designLength(w: WeaponId): Float = bounds(w).width()

    /** Height in design units (across the long axis). */
    fun designHeight(w: WeaponId): Float = bounds(w).height()

    private fun withShadow(s: Sprite, blurPx: Float): Sprite {
        if (blurPx < 0.5f) return s
        val p = Paint().apply { maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL) }
        val off = IntArray(2)
        s.shadow = s.bitmap.extractAlpha(p, off)
        s.shadowDx = off[0].toFloat()
        s.shadowDy = off[1].toFloat()
        return s
    }

    private fun render(b: RectF, scale: Float, draw: (Canvas) -> Unit): Sprite {
        val bw = ceil(b.width() * scale).toInt().coerceAtLeast(1)
        val bh = ceil(b.height() * scale).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(scale, scale)
        c.translate(-b.left, -b.top)
        draw(c)
        return withShadow(Sprite(bmp, -b.left * scale, -b.top * scale), max(1f, 5f * scale))
    }

    /** The held picture at [scale] px per design unit. */
    fun held(w: WeaponId, scale: Float): Sprite {
        val key = (w.ordinal.toLong() shl 32) or (scale * 1000f).toLong()
        return heldCache.getOrPut(key) { render(bounds(w), scale) { drawDesign(it, w) } }
    }

    private fun drawSprite(
        c: Canvas, s: Sprite, x: Float, y: Float, degrees: Float, mirror: Boolean, alpha: Float,
        shadowLift: Float,
    ) {
        if (alpha <= 0f) return
        val a = alpha.coerceIn(0f, 1f)
        val sh = s.shadow
        if (sh != null && shadowLift > 0f) {
            // Light from the top left: the shadow falls down and to the right on the screen.
            shadowPaint.alpha = (95 * a).toInt()
            c.save()
            c.translate(x + shadowLift * 0.6f, y + shadowLift)
            c.rotate(degrees)
            if (mirror) c.scale(1f, -1f)
            c.drawBitmap(sh, -s.originX + s.shadowDx, -s.originY + s.shadowDy, shadowPaint)
            c.restore()
        }
        blit.alpha = (a * 255).toInt()
        c.save()
        c.translate(x, y)
        c.rotate(degrees)
        if (mirror) c.scale(1f, -1f)
        c.drawBitmap(s.bitmap, -s.originX, -s.originY, blit)
        c.restore()
        blit.alpha = 255
    }

    /**
     * Draws a held picture with its design origin at (x, y), rotated by [degrees]. [mirror] flips it
     * across its long axis so the grip stays below the barrel when it points left. [shadowLift] is
     * how far (px) the soft shadow falls below the picture; 0 for none.
     */
    fun drawHeld(
        c: Canvas, w: WeaponId, x: Float, y: Float, degrees: Float, mirror: Boolean, scale: Float, alpha: Float,
        shadowLift: Float = 0f,
    ) = drawSprite(c, held(w, scale), x, y, degrees, mirror, alpha, shadowLift)

    private fun extra(id: Int, scale: Float, b: RectF, draw: (Canvas) -> Unit): Sprite {
        val key = (id.toLong() shl 32) or (scale * 1000f).toLong()
        return extraCache.getOrPut(key) { render(b, scale, draw) }
    }

    /** A flying rocket, nose at (x, y), pointing along [degrees]. [lengthPx] is its full length. */
    fun drawMissile(c: Canvas, x: Float, y: Float, degrees: Float, lengthPx: Float, shadowLift: Float) {
        val b = RectF(-88f, -22f, 6f, 22f)
        val scale = lengthPx / 86f
        drawSprite(c, extra(1, quant(scale), b) { missile(it) }, x, y, degrees, false, 1f, shadowLift)
    }

    /** A falling meteor rock centred at (x, y), [sizePx] across, spun by [degrees]. */
    fun drawRock(c: Canvas, x: Float, y: Float, degrees: Float, sizePx: Float, shadowLift: Float) {
        val b = RectF(-36f, -36f, 36f, 36f)
        val scale = sizePx / 66f
        drawSprite(c, extra(2, quant(scale), b) { rock(it) }, x, y, degrees, false, 1f, shadowLift)
    }

    /**
     * The live bomb body (no fuse cord) with the ball's centre at (x, y), [radiusPx] the ball radius.
     * [sx]/[sy] stretch it for the squash on landing, anchored at the bottom of the ball.
     */
    fun drawBombBody(c: Canvas, x: Float, y: Float, radiusPx: Float, sx: Float = 1f, sy: Float = 1f) {
        val b = RectF(-36f, -32f, 36f, 48f)
        val scale = radiusPx / 34f
        val s = extra(3, quant(scale), b) { bombBody(it) }
        val bottom = y + radiusPx
        c.save()
        c.scale(sx, sy, x, bottom)
        drawSprite(c, s, x, y - 12f * quant(scale), 0f, false, 1f, 0f)
        c.restore()
    }

    /** Where the fuse cord leaves the cap, relative to the ball centre, in units of the ball radius. */
    fun bombFuse(t: Float, out: FloatArray) {
        // cubic from (0,-30) via (4,-44), (16,-46) to (22,-54); ball centre at (0,12), radius 34
        val u = 1f - t
        val x = 3f * u * u * t * 4f + 3f * u * t * t * 16f + t * t * t * 22f
        val y = u * u * u * -30f + 3f * u * u * t * -44f + 3f * u * t * t * -46f + t * t * t * -54f
        out[0] = x / 34f
        out[1] = (y - 12f) / 34f
    }

    /** Rounds a scale so cached sprites are reused instead of re-rendered every size. */
    private fun quant(s: Float) = (s * 20f).toInt().coerceAtLeast(1) / 20f

    /** A square icon of [sizePx] with a soft drop shadow, tools shown diagonally. */
    fun drawIcon(c: Canvas, w: WeaponId, cx: Float, cy: Float, sizePx: Float) {
        val px = sizePx.toInt().coerceAtLeast(8)
        val bmp = iconCache.getOrPut((w.ordinal.toLong() shl 32) or px.toLong()) { renderIcon(w, px) }
        c.drawBitmap(bmp, cx - px / 2f, cy - px / 2f, blit)
    }

    private fun renderIcon(w: WeaponId, px: Int): Bitmap {
        val art = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(art)
        val b = bounds(w)
        // Tools point up-right; the hammer's handle points down-left with the head on top.
        val angle = when (w) {
            WeaponId.HAMMER -> 140f
            WeaponId.BOMB, WeaponId.LIGHTNING, WeaponId.TERMITES, WeaponId.METEOR,
            WeaponId.MONSTER, WeaponId.ACID, WeaponId.BLACK_HOLE, WeaponId.BIRDS -> 0f
            else -> -35f
        }
        val rb = RectF(b)
        Matrix().apply { postRotate(angle) }.mapRect(rb)
        val k = px * 0.86f / max(rb.width(), rb.height())
        c.translate(px * 0.48f, px * 0.47f)
        c.scale(k, k)
        c.rotate(angle)
        c.translate(-b.centerX(), -b.centerY())
        drawDesign(c, w)
        // Compose: blurred shadow offset down-right, then the picture.
        val out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val oc = Canvas(out)
        val blur = max(1f, px * 0.035f)
        val off = IntArray(2)
        val shadow = art.extractAlpha(Paint().apply { maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL) }, off)
        val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(110, 0, 0, 0) }
        oc.drawBitmap(shadow, off[0] + px * 0.03f, off[1] + px * 0.045f, sp)
        oc.drawBitmap(art, 0f, 0f, null)
        shadow.recycle()
        art.recycle()
        return out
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
