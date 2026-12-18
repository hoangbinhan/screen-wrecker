package com.screenwrecker.app.overlay

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.screenwrecker.app.R
import com.screenwrecker.app.core.WeaponId
import com.screenwrecker.app.core.geometry.CrackGenerator
import com.screenwrecker.app.core.geometry.LightningGenerator
import com.screenwrecker.app.core.geometry.Shapes
import com.screenwrecker.app.core.sim.PKind
import com.screenwrecker.app.core.sim.ParticleSystem
import com.screenwrecker.app.core.sim.Termite
import com.screenwrecker.app.core.sim.Bird
import com.screenwrecker.app.core.sim.FireField
import com.screenwrecker.app.core.sim.Vortex
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Spec 006 US4: draws the Google Play listing graphics (icon, feature graphic, phone screenshots in
 * English and Vietnamese) with the app's own drawing code, into app/build/store. CI prints them so
 * they can be committed to store/play. No stock pictures or outside art are used; text uses the
 * system font.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class StoreGraphicsTest {

    private val out = File("build/store").apply { mkdirs() }
    private val app = RuntimeEnvironment.getApplication()

    private val bold: Typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    private val black: Typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)

    private class Copy(val title: String, val sub: String)

    private val copy = mapOf(
        "en" to listOf(
            Copy("Smash your screen", "Swing a sledgehammer right over your home screen"),
            Copy("19 wild weapons", "Spreading fire, black hole, monster, birds and more"),
            Copy("Release the termites", "Up to 120 bugs chew holes in your screen"),
            Copy("Storms, bombs & meteors", "Call down lightning and watch bombs bounce"),
            Copy("One tap, good as new", "It's all a show. Your phone stays safe"),
        ),
        "vi" to listOf(
            Copy("Đập nát màn hình", "Vung búa tạ ngay trên màn hình chính"),
            Copy("19 vũ khí cực chất", "Lửa cháy lan, hố đen, quái vật, đàn chim và nhiều nữa"),
            Copy("Thả bầy mối", "Tới 120 con mối gặm thủng màn hình"),
            Copy("Sấm sét, bom, thiên thạch", "Gọi sét đánh, thả bom nảy tưng tưng"),
            Copy("Một chạm, sạch như mới", "Chỉ là hiệu ứng, điện thoại vẫn an toàn"),
        ),
    )

    private val featureCopy = mapOf(
        "en" to Copy("Screen Wrecker", "Smash your screen. Lose the stress."),
        "vi" to Copy("Screen Wrecker", "Đập nát màn hình, xả sạch stress"),
    )

    /** Poster background colours for each screenshot (top, bottom). */
    private val themes = listOf(
        intArrayOf(0xFFFF7A1A.toInt(), 0xFFD6203A.toInt()),
        intArrayOf(0xFF7A2CF0.toInt(), 0xFF1E6FE0.toInt()),
        intArrayOf(0xFF2FB36B.toInt(), 0xFF0E6E73.toInt()),
        intArrayOf(0xFF2B2F7A.toInt(), 0xFF8E2DE2.toInt()),
        intArrayOf(0xFF18A9E6.toInt(), 0xFF1B4FD6.toInt()),
    )

    // ---- files ------------------------------------------------------------------------------

    private fun savePng(bmp: Bitmap, name: String) {
        File(out, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun saveJpg(bmp: Bitmap, name: String) {
        File(out, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 93, it) }
    }

    private fun localized(lang: String): Context {
        val cfg = Configuration(app.resources.configuration)
        cfg.setLocale(Locale.forLanguageTag(lang))
        return app.createConfigurationContext(cfg)
    }

    // ---- shared drawing ---------------------------------------------------------------------

    /** The adaptive launcher icon (background and foreground layers) filling [size] px. */
    private fun launcherIcon(size: Int, mask: Boolean): Bitmap {
        val icon = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(icon)
        val full = (size * 108f / 72f).toInt()
        val off = (full - size) / 2
        for (id in intArrayOf(R.drawable.ic_launcher_background, R.drawable.ic_launcher_foreground)) {
            val d = app.getDrawable(id)!!
            d.setBounds(-off, -off, full - off, full - off)
            d.draw(c)
        }
        if (!mask) return icon
        val m = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val mc = Canvas(m)
        val mp = Paint(Paint.ANTI_ALIAS_FLAG)
        mc.drawRoundRect(0f, 0f, size.toFloat(), size.toFloat(), size * 0.23f, size * 0.23f, mp)
        mp.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN)
        c.drawBitmap(m, 0f, 0f, mp)
        return icon
    }

    /** Gradient poster background with soft light rays and a vignette. */
    private fun poster(c: Canvas, w: Int, h: Int, top: Int, bottom: Int, rayX: Float, rayY: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, w * 0.3f, h.toFloat(), top, bottom, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        // rays
        p.shader = null
        p.color = Color.argb(22, 255, 255, 255)
        val len = (w + h) * 1.2f
        for (k in 0 until 18) {
            val a0 = k / 18f * 6.2832f
            val a1 = a0 + 0.16f
            val path = Path().apply {
                moveTo(rayX, rayY)
                lineTo(rayX + cos(a0) * len, rayY + sin(a0) * len)
                lineTo(rayX + cos(a1) * len, rayY + sin(a1) * len)
                close()
            }
            c.drawPath(path, p)
        }
        // glow behind the focus point
        p.shader = RadialGradient(rayX, rayY, w * 0.7f, Color.argb(90, 255, 255, 255), Color.argb(0, 255, 255, 255), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        // vignette
        p.shader = RadialGradient(w / 2f, h / 2f, sqrt((w * w + h * h).toFloat()) * 0.6f, Color.argb(0, 0, 0, 0), Color.argb(90, 0, 0, 0), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
    }

    /** Draws [text] centred at [cx] on [baseline], shrinking it to fit [maxW]. Returns its size. */
    private fun headline(c: Canvas, text: String, cx: Float, baseline: Float, size: Float, maxW: Float, face: Typeface, color: Int, shadow: Boolean): Float {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = face
            textSize = size
            this.color = color
            textAlign = Paint.Align.CENTER
        }
        while (p.measureText(text) > maxW && p.textSize > 20f) p.textSize -= 2f
        if (shadow) p.setShadowLayer(p.textSize * 0.12f, 0f, p.textSize * 0.06f, Color.argb(110, 0, 0, 0))
        c.drawText(text, cx, baseline, p)
        return p.textSize
    }

    private fun leftText(c: Canvas, text: String, x: Float, baseline: Float, size: Float, maxW: Float, face: Typeface, color: Int, shadow: Boolean): Float {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = face
            textSize = size
            this.color = color
        }
        while (p.measureText(text) > maxW && p.textSize > 16f) p.textSize -= 2f
        if (shadow) p.setShadowLayer(p.textSize * 0.12f, 0f, p.textSize * 0.06f, Color.argb(110, 0, 0, 0))
        c.drawText(text, x, baseline, p)
        return p.textSize
    }

    /** A phone body with [screen] inside, top-left corner at (x, y), [w] wide, rotated by [deg]. */
    private fun phone(c: Canvas, screen: Bitmap, x: Float, y: Float, w: Float, deg: Float = 0f) {
        val bezel = w * 0.028f
        val sw = w - 2 * bezel
        val k = sw / screen.width
        val h = screen.height * k + 2 * bezel
        val r = w * 0.12f
        c.save()
        c.rotate(deg, x + w / 2f, y + h / 2f)
        // shadow
        val sh = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 0, 0, 0)
            maskFilter = BlurMaskFilter(w * 0.05f, BlurMaskFilter.Blur.NORMAL)
        }
        c.drawRoundRect(x + w * 0.02f, y + w * 0.05f, x + w + w * 0.02f, y + h + w * 0.05f, r, r, sh)
        // side buttons
        val btn = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2A2D34.toInt() }
        c.drawRoundRect(x + w - 2f, y + h * 0.16f, x + w + w * 0.012f, y + h * 0.24f, 4f, 4f, btn)
        c.drawRoundRect(x + w - 2f, y + h * 0.28f, x + w + w * 0.012f, y + h * 0.33f, 4f, 4f, btn)
        // body
        val body = Paint(Paint.ANTI_ALIAS_FLAG)
        body.shader = LinearGradient(x, y, x + w, y + h, 0xFF3A3E47.toInt(), 0xFF0E0F13.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(x, y, x + w, y + h, r, r, body)
        val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = w * 0.004f
            color = Color.argb(110, 255, 255, 255)
        }
        c.drawRoundRect(x + 1.5f, y + 1.5f, x + w - 1.5f, y + h - 1.5f, r, r, edge)
        // screen
        val sr = r - bezel
        val clip = Path().apply { addRoundRect(x + bezel, y + bezel, x + w - bezel, y + h - bezel, sr, sr, Path.Direction.CW) }
        c.save()
        c.clipPath(clip)
        c.translate(x + bezel, y + bezel)
        c.scale(k, k)
        c.drawBitmap(screen, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        c.restore()
        // camera hole
        val cam = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF050506.toInt() }
        c.drawCircle(x + w / 2f, y + bezel + w * 0.04f, w * 0.016f, cam)
        // glass glare
        val glare = Paint(Paint.ANTI_ALIAS_FLAG)
        glare.shader = LinearGradient(x, y, x + w * 0.6f, y + h * 0.35f, Color.argb(34, 255, 255, 255), Color.argb(0, 255, 255, 255), Shader.TileMode.CLAMP)
        c.save()
        c.clipPath(clip)
        c.drawRect(x, y, x + w, y + h * 0.4f, glare)
        c.restore()
        c.restore()
    }

    private val appNames = mapOf(
        "en" to listOf("Camera", "Photos", "Music", "Maps", "Mail", "Notes", "Clock", "Weather", "Files", "Games", "Chat", "Videos", "Shop", "News", "Fitness", "Settings"),
        "vi" to listOf("Máy ảnh", "Ảnh", "Nhạc", "Bản đồ", "Thư", "Ghi chú", "Đồng hồ", "Thời tiết", "Tệp", "Trò chơi", "Tin nhắn", "Video", "Mua sắm", "Tin tức", "Sức khỏe", "Cài đặt"),
    )

    private val tileColors = intArrayOf(
        0xFFFF5E57.toInt(), 0xFFFFA62B.toInt(), 0xFFFF4F9A.toInt(), 0xFF2ECC71.toInt(),
        0xFF3D8BFD.toInt(), 0xFFFFC93C.toInt(), 0xFF5B5F6B.toInt(), 0xFF48C6EF.toInt(),
        0xFF6C5CE7.toInt(), 0xFFE17055.toInt(), 0xFF00B894.toInt(), 0xFFD63031.toInt(),
        0xFFF39C12.toInt(), 0xFF0984E3.toInt(), 0xFFE84393.toInt(), 0xFF636E72.toInt(),
    )

    /** A simple white glyph for a made-up app icon (generic shapes, no real logos). */
    private fun glyph(c: Canvas, k: Int, cx: Float, cy: Float, s: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val st = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = s * 0.12f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        when (k % 8) {
            0 -> { c.drawRoundRect(cx - s * 0.5f, cy - s * 0.32f, cx + s * 0.5f, cy + s * 0.38f, s * 0.12f, s * 0.12f, st); c.drawCircle(cx, cy + s * 0.03f, s * 0.17f, st) }
            1 -> { c.drawCircle(cx - s * 0.12f, cy - s * 0.12f, s * 0.14f, p); c.drawPath(Path().apply { moveTo(cx - s * 0.5f, cy + s * 0.4f); lineTo(cx - s * 0.05f, cy - s * 0.05f); lineTo(cx + s * 0.5f, cy + s * 0.4f); close() }, p) }
            2 -> { c.drawCircle(cx - s * 0.18f, cy + s * 0.25f, s * 0.15f, p); c.drawLine(cx - s * 0.05f, cy + s * 0.25f, cx - s * 0.05f, cy - s * 0.38f, st); c.drawLine(cx - s * 0.05f, cy - s * 0.38f, cx + s * 0.3f, cy - s * 0.25f, st) }
            3 -> { c.drawPath(Path().apply { moveTo(cx, cy + s * 0.45f); cubicTo(cx - s * 0.55f, cy - s * 0.1f, cx - s * 0.3f, cy - s * 0.48f, cx, cy - s * 0.48f); cubicTo(cx + s * 0.3f, cy - s * 0.48f, cx + s * 0.55f, cy - s * 0.1f, cx, cy + s * 0.45f); close() }, p) }
            4 -> { c.drawRoundRect(cx - s * 0.48f, cy - s * 0.32f, cx + s * 0.48f, cy + s * 0.32f, s * 0.08f, s * 0.08f, st); c.drawPath(Path().apply { moveTo(cx - s * 0.45f, cy - s * 0.28f); lineTo(cx, cy + s * 0.05f); lineTo(cx + s * 0.45f, cy - s * 0.28f) }, st) }
            5 -> { for (j in 0..2) c.drawLine(cx - s * 0.35f, cy - s * 0.3f + j * s * 0.3f, cx + s * 0.35f, cy - s * 0.3f + j * s * 0.3f, st) }
            6 -> { c.drawCircle(cx, cy, s * 0.42f, st); c.drawLine(cx, cy, cx, cy - s * 0.25f, st); c.drawLine(cx, cy, cx + s * 0.18f, cy + s * 0.1f, st) }
            else -> { c.drawCircle(cx, cy, s * 0.3f, p); for (j in 0 until 8) { val a = j * 0.785f; c.drawLine(cx + cos(a) * s * 0.4f, cy + sin(a) * s * 0.4f, cx + cos(a) * s * 0.52f, cy + sin(a) * s * 0.52f, st) } }
        }
    }

    /** A made-up home screen: wallpaper, status bar, clock, app grid, dock. [d] = px per dp. */
    private fun homeScreen(c: Canvas, w: Int, h: Int, d: Float, lang: String, wall: IntArray, clockWidget: Boolean = true) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), wall[0], wall[1], Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        // soft colour blobs on the wallpaper
        val rng = Random(lang.hashCode() + wall[0])
        for (k in 0 until 5) {
            val bx = rng.nextFloat() * w
            val by = rng.nextFloat() * h
            val br = (120f + rng.nextFloat() * 160f) * d
            p.shader = RadialGradient(bx, by, br, Color.argb(70, 255, 255, 255), Color.argb(0, 255, 255, 255), Shader.TileMode.CLAMP)
            c.drawCircle(bx, by, br, p)
        }
        p.shader = null
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; typeface = bold; textSize = 14f * d }
        // status bar
        c.drawText("9:41", 22f * d, 26f * d, txt)
        p.color = Color.WHITE
        val sx = w - 26f * d
        c.drawRoundRect(sx - 22f * d, 15f * d, sx, 27f * d, 3f * d, 3f * d, p.apply { style = Paint.Style.STROKE; strokeWidth = 1.5f * d })
        p.style = Paint.Style.FILL
        c.drawRoundRect(sx - 20f * d, 17f * d, sx - 6f * d, 25f * d, 1.5f * d, 1.5f * d, p)
        for (j in 0 until 4) c.drawRect(sx - 50f * d + j * 5f * d, 27f * d - (j + 1) * 3f * d, sx - 47f * d + j * 5f * d, 27f * d, p)
        // clock widget, below where the weapon bar sits
        if (clockWidget) drawClock(c, w, d, lang)
        appGrid(c, w, h, d, lang)
    }

    private fun drawClock(c: Canvas, w: Int, d: Float, lang: String) {
        val clock = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 68f * d; textAlign = Paint.Align.CENTER; typeface = Typeface.create("sans-serif-light", Typeface.NORMAL) }
        clock.setShadowLayer(6f * d, 0f, 2f * d, Color.argb(60, 0, 0, 0))
        c.drawText("9:41", w / 2f, 238f * d, clock)
        clock.textSize = 16f * d
        clock.typeface = bold
        c.drawText(if (lang == "vi") "Thứ Hai, 14 tháng 12" else "Monday, December 14", w / 2f, 266f * d, clock)
    }

    private fun appGrid(c: Canvas, w: Int, h: Int, d: Float, lang: String) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // app grid
        val names = appNames.getValue(lang)
        val cols = 4
        val cell = (w - 32f * d) / cols
        val icon = 54f * d
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 11.5f * d; textAlign = Paint.Align.CENTER }
        label.setShadowLayer(3f * d, 0f, 1f * d, Color.argb(120, 0, 0, 0))
        for (i in 0 until 16) {
            val cx = 16f * d + cell * (i % cols) + cell / 2f
            val cy = 330f * d + (i / cols) * 96f * d
            tile(c, cx, cy, icon, tileColors[i], i)
            c.drawText(names[i], cx, cy + icon / 2f + 17f * d, label)
        }
        // search pill and dock
        val dockY = h - 96f * d
        p.color = Color.argb(70, 255, 255, 255)
        c.drawRoundRect(24f * d, dockY - 70f * d, w - 24f * d, dockY - 24f * d, 23f * d, 23f * d, p)
        p.color = Color.argb(200, 255, 255, 255)
        c.drawCircle(48f * d, dockY - 47f * d, 8f * d, Paint(p).apply { style = Paint.Style.STROKE; strokeWidth = 2.2f * d })
        p.color = Color.argb(55, 255, 255, 255)
        c.drawRoundRect(14f * d, dockY - 8f * d, w - 14f * d, dockY + 76f * d, 30f * d, 30f * d, p)
        for (i in 0 until 4) {
            val cx = 16f * d + cell * i + cell / 2f
            tile(c, cx, dockY + 34f * d, icon, tileColors[(i * 5 + 3) % 16], i * 3 + 1)
        }
    }

    private fun tile(c: Canvas, cx: Float, cy: Float, size: Float, color: Int, glyph: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = size * 0.28f
        p.shader = LinearGradient(0f, cy - size / 2f, 0f, cy + size / 2f, lighten(color, 0.25f), color, Shader.TileMode.CLAMP)
        p.setShadowLayer(size * 0.08f, 0f, size * 0.05f, Color.argb(70, 0, 0, 0))
        c.drawRoundRect(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f, r, r, p)
        glyph(c, glyph, cx, cy, size * 0.5f)
    }

    private fun lighten(c: Int, k: Float): Int = Color.rgb(
        (Color.red(c) + (255 - Color.red(c)) * k).toInt(),
        (Color.green(c) + (255 - Color.green(c)) * k).toInt(),
        (Color.blue(c) + (255 - Color.blue(c)) * k).toInt(),
    )

    /** One phone screen of the app at work: home screen, damage, effects, held tool and bar. */
    private class Screen(val w: Int, val h: Int, val d: Float) {
        val bmp: Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val dmg: Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val dc = Canvas(dmg)
        val painter = MarkPainter(d)
        val fx = EffectsRenderer(d)
        /** Bugs drawn a bit larger so they read on a store poster. */
        val fxBig = EffectsRenderer(d * 1.45f)
        val ps = ParticleSystem(d, 800)
    }

    private fun bar(s: Screen, lang: String, selected: WeaponId) {
        val bar = WeaponBar(localized(lang), s.d)
        bar.layout(s.w, s.h, (32f * s.d).toInt(), 0, top = true)
        bar.selected = selected
        bar.scrollToSelected()
        bar.draw(s.c)
    }

    /** Where a held tool's tip goes for a finger at (x, y), pointing at [deg] (as in SmashView). */
    private fun tip(x: Float, y: Float, deg: Float, standoffDp: Float, d: Float): FloatArray {
        val a = Math.toRadians(deg.toDouble())
        return floatArrayOf(x - cos(a).toFloat() * standoffDp * d, y - sin(a).toFloat() * standoffDp * d)
    }

    private fun held(s: Screen, w: WeaponId, x: Float, y: Float, deg: Float, big: Float = 1.5f) {
        val t = tip(x, y, deg, SmashView.standoff(w) * big, s.d)
        WeaponArt.drawHeld(s.c, w, t[0], t[1], deg, deg < -90f, SmashView.HELD_SCALE * s.d * big, 1f, shadowLift = 12f * s.d)
        if (w == WeaponId.MACHINE_GUN) WeaponArt.drawGatlingSpin(s.c, t[0], t[1], deg, deg < -90f, SmashView.HELD_SCALE * s.d * big, 0.3f, 1f)
    }

    // ---- the five scenes --------------------------------------------------------------------

    private fun sceneHammer(s: Screen, lang: String) {
        val d = s.d
        val rng = Random(21)
        val hx = s.w * 0.46f
        val hy = s.h * 0.52f
        s.painter.crack(s.dc, CrackGenerator.generate(hx, hy, 200f * d, rng, spokes = 13), 2.2f)
        s.painter.dent(s.dc, hx, hy, 22f * d)
        s.painter.crack(s.dc, CrackGenerator.generate(s.w * 0.22f, s.h * 0.78f, 120f * d, rng), 1.8f)
        s.painter.dent(s.dc, s.w * 0.22f, s.h * 0.78f, 11f * d)
        s.painter.crack(s.dc, CrackGenerator.generate(s.w * 0.8f, s.h * 0.34f, 100f * d, rng), 1.7f)
        s.painter.dent(s.dc, s.w * 0.8f, s.h * 0.34f, 9f * d)
        s.c.drawBitmap(s.dmg, 0f, 0f, null)
        s.fx.drawShockwave(s.c, Shockwave(hx, hy, 70f * d).apply { ageMs = 90f }, 450f)
        for (k in 0 until 16) {
            val a = rng.nextFloat() * 6.28f
            val r = (20f + rng.nextFloat() * 110f) * d
            s.ps.spawn(PKind.SHARD, hx + cos(a) * r, hy + sin(a) * r * 0.8f, 0f, 0f, 0.8f, (3f + rng.nextFloat() * 4f) * d, rot = rng.nextFloat() * 360f, variant = k % 3)
        }
        for (k in 0 until 14) {
            val a = rng.nextFloat() * 6.28f
            val r = (10f + rng.nextFloat() * 60f) * d
            s.ps.spawn(PKind.SPARK, hx + cos(a) * r, hy + sin(a) * r, cos(a) * 300f * d, sin(a) * 300f * d, 0.4f, 2.2f * d)
        }
        s.ps.spawn(PKind.FLASH, hx, hy, 0f, 0f, 0.3f, 60f * d, rot = 15f)
        s.ps.update(0.016f)
        s.fx.drawParticles(s.c, s.ps.items)
        // the hammer just after the blow, handle to the right
        val scale = 0.55f * d * 1.9f
        s.c.save()
        s.c.translate(hx, hy)
        s.c.rotate(8f, 200f * scale, -27f * scale)
        WeaponArt.drawHeld(s.c, WeaponId.HAMMER, 0f, 0f, 0f, false, scale, 1f, shadowLift = 12f * d)
        s.c.restore()
        bar(s, lang, WeaponId.HAMMER)
    }

    private fun sceneArsenal(s: Screen, lang: String) {
        // Spec 007: the new arsenal at once: spreading fire, a black hole, the monster, birds.
        val d = s.d
        val rng = Random(5)
        // a short gatling sweep across the top
        for (k in 0 until 7) {
            val t = k / 6f
            val x = s.w * (0.52f + 0.36f * t) + rng.nextFloat() * 14f * d
            val y = s.h * (0.33f + 0.04f * sin(t * 3.4f)) + rng.nextFloat() * 16f * d
            s.painter.bulletHole(s.dc, x, y, 5.4f * d, CrackGenerator.generate(x, y, 11f * d, rng, spokes = 4, withRings = false))
        }
        // a monster bite already taken out of the glass
        val bx = s.w * 0.7f
        val by = s.h * 0.44f
        s.painter.chomp(s.dc, Shapes.monsterBite(bx, by, 28f * d, 7, rng), bx, by, 28f * d, rng)
        // the black hole's swirl
        val vx = s.w * 0.7f
        val vy = s.h * 0.64f
        s.painter.swirl(s.dc, vx, vy, 80f * d, Shapes.spiral(vx, vy, 80f * d, 5, rng))
        // the fire spreading from where the flamethrower hit, scorch behind it
        val fx0 = s.w * 0.3f
        val fy0 = s.h * 0.8f
        s.painter.scorch(s.dc, fx0, fy0, 70f * d, 0.8f)
        s.painter.dropping(s.dc, s.w * 0.2f, s.h * 0.52f, 4f * d, rng)
        s.c.drawBitmap(s.dmg, 0f, 0f, null)

        val fire = FireField(s.w.toFloat(), s.h.toFloat(), SmashView.FIRE_CELL * d)
        fire.ignite(fx0, fy0, 22f * d, 1f, rng, null)
        for (k in 0 until 45) fire.step(50f, rng, null)
        s.fx.drawFire(s.c, fire, 0L)
        repeat(5) {
            repeat(36) {
                val i = fire.randomBurning(rng)
                if (i >= 0 && fire.strengthOf(i) > 0.15f) {
                    val st = fire.strengthOf(i)
                    s.ps.spawn(PKind.FLAME, fire.cx(i), fire.cy(i), 0f, -(50f + rng.nextFloat() * 70f) * d, 0.3f + rng.nextFloat() * 0.25f, (8f + rng.nextFloat() * 6f) * d * (0.6f + 0.6f * st))
                }
            }
            s.ps.update(0.08f)
        }
        s.fx.drawParticles(s.c, s.ps.items)
        s.ps.items.clear()

        val v = Vortex(vx, vy)
        v.strength = 0.85f
        v.spin = 0.2f
        s.fx.drawVortex(s.c, v)
        // termites being pulled into it
        for (k in 0 until 5) {
            val a = k * 1.25f
            val r = (40f + k * 12f) * d
            s.fxBig.drawTermite(s.c, Termite(vx + cos(a) * r, vy + sin(a) * r * 0.8f, a + 1.9f, 0f, 1000f))
        }

        val art = CreatureArt(d * 1.3f)
        val jaws = Chomp(s.w * 0.3f, s.h * 0.45f, 34f * d, 4)
        jaws.ageMs = Chomp.OPEN_MS * 0.95f
        art.drawJaws(s.c, jaws)
        val b1 = Bird(s.w * 0.5f, s.h * 0.55f, s.w * 0.6f, s.h * 0.5f, 4000f)
        b1.flap = 0.25f
        art.drawBird(s.c, b1)
        val b2 = Bird(s.w * 0.18f, s.h * 0.6f, 0f, 0f, 4000f)
        b2.grounded = true
        b2.peckAgeMs = 60f
        art.drawBird(s.c, b2)
        s.fxBig.drawTermite(s.c, Termite(s.w * 0.1f, s.h * 0.625f, 0.3f, 0f, 1000f))
        val b3 = Bird(s.w * 0.86f, s.h * 0.22f, s.w * 0.7f, s.h * 0.3f, 4000f)
        b3.flap = 0.7f
        b3.facingRight = false
        art.drawBird(s.c, b3)

        // the flamethrower still firing into the fire
        val hx = s.w * 0.4f
        val hy = s.h * 0.76f
        for (k in 0 until 10) {
            s.ps.spawn(PKind.FLAME, hx - k * 5f * d, hy + k * 3f * d, 0f, 0f, 0.4f, (10f + k) * d)
        }
        s.ps.update(0.02f)
        s.fx.drawParticles(s.c, s.ps.items)
        held(s, WeaponId.FLAMETHROWER, hx, hy, -150f)
        bar(s, lang, WeaponId.FLAMETHROWER)
    }

    private fun sceneTermites(s: Screen, lang: String) {
        val d = s.d
        val rng = Random(9)
        for (k in 0 until 34) {
            val x = s.w * (0.1f + rng.nextFloat() * 0.8f)
            val y = s.h * (0.42f + rng.nextFloat() * 0.45f)
            s.painter.bite(s.dc, Shapes.bite(x, y, (5f + rng.nextFloat() * 5f) * d, rng))
        }
        for (k in 0 until 4) s.painter.splat(s.dc, Shapes.splat(s.w * (0.2f + k * 0.2f), s.h * (0.5f + (k % 2) * 0.2f), 8f * d, rng))
        s.c.drawBitmap(s.dmg, 0f, 0f, null)
        val centers = listOf(floatArrayOf(0.3f, 0.55f), floatArrayOf(0.68f, 0.5f), floatArrayOf(0.5f, 0.74f), floatArrayOf(0.22f, 0.86f), floatArrayOf(0.8f, 0.82f))
        for (k in 0 until 115) {
            val cc = centers[k % centers.size]
            val a = rng.nextFloat() * 6.28f
            val r = sqrt(rng.nextFloat()) * 85f * d
            val x = s.w * cc[0] + cos(a) * r
            val y = s.h * cc[1] + sin(a) * r * 0.8f
            s.fxBig.drawTermite(s.c, Termite(x, y, a + 3.14f + rng.nextFloat() - 0.5f, 0f, 1000f).apply { phase = rng.nextFloat() * 6f })
        }
        bar(s, lang, WeaponId.TERMITES)
    }

    private fun sceneStorm(s: Screen, lang: String) {
        val d = s.d
        val rng = Random(17)
        val bx = s.w * 0.66f
        val by = s.h * 0.58f
        val bolt = LightningGenerator.generate(s.w * 0.62f, s.h * 0.30f, bx, by, rng)
        s.painter.boltStreak(s.dc, bolt.main)
        s.painter.scorch(s.dc, bx, by, 40f * d, 0.85f)
        s.painter.crack(s.dc, CrackGenerator.generate(bx, by, 100f * d, rng), 1.8f)
        val mx = s.w * 0.28f
        val my = s.h * 0.48f
        s.painter.crack(s.dc, CrackGenerator.generate(mx, my, 160f * d, rng, spokes = 11), 2f)
        s.painter.crater(s.dc, mx, my, 30f * d)
        s.painter.crack(s.dc, CrackGenerator.generate(s.w * 0.36f, s.h * 0.83f, 110f * d, rng, spokes = 9), 1.8f)
        s.painter.crater(s.dc, s.w * 0.36f, s.h * 0.83f, 18f * d)
        s.c.drawBitmap(s.dmg, 0f, 0f, null)
        s.fx.drawGlow(s.c, Glow(mx, my, 70f * d, Color.rgb(255, 110, 30), 1500f).apply { ageMs = 150f })
        s.fx.drawGlow(s.c, Glow(s.w * 0.36f, s.h * 0.83f, 50f * d, Color.rgb(255, 140, 40), 1500f).apply { ageMs = 300f })
        s.fx.drawMeteor(s.c, Flyer(s.w * 1.2f, -100f * d, s.w * 0.86f, s.h * 0.44f, 600f, 200f).apply { ageMs = 560f }, 0L)
        s.c.save()
        s.c.scale(1.1f, 1.1f, s.w * 0.62f, s.h * 0.28f)
        WeaponArt.drawCloud(s.c, s.w * 0.56f, s.h * 0.29f, 120f * d, 0.85f)
        WeaponArt.drawCloud(s.c, s.w * 0.62f, s.h * 0.28f, 150f * d, 1f)
        s.c.restore()
        s.fx.drawBolt(s.c, LiveBolt(bolt.main, bolt.branches, 220f, 280f))
        s.fx.drawCloudFlicker(s.c, s.w * 0.6f, s.h * 0.285f, 50f * d, 0.6f)
        // bombs: one falling, one squashed on landing, one waiting to blow
        val falling = Bomb(s.w * 0.18f, s.h * 0.7f, 1500f, 1500f, dropHeightPx = 90f * d)
        s.fx.drawBomb(s.c, falling, 0L)
        val landing = Bomb(s.w * 0.6f, s.h * 0.86f, 1200f, 1500f)
        landing.drop.squash = 1f
        s.fx.drawBomb(s.c, landing, 0L)
        s.fx.drawBomb(s.c, Bomb(s.w * 0.82f, s.h * 0.74f, 300f, 1500f), 0L)
        for (k in 0 until 10) s.ps.spawn(PKind.SPARK, bx, by, (k - 5) * 70f * d, -220f * d, 0.4f, 2.2f * d)
        for (k in 0 until 6) s.ps.spawn(PKind.DEBRIS, mx + (k - 3) * 14f * d, my - 10f * d, 0f, 0f, 1f, 3f * d, rot = k * 40f, variant = k % 3)
        s.ps.update(0.03f)
        s.fx.drawParticles(s.c, s.ps.items)
        bar(s, lang, WeaponId.LIGHTNING)
    }

    private fun sceneClean(s: Screen, lang: String) {
        val d = s.d
        val rng = Random(31)
        // damage everywhere first
        s.painter.crack(s.dc, CrackGenerator.generate(s.w * 0.3f, s.h * 0.5f, 170f * d, rng, spokes = 11), 2f)
        s.painter.dent(s.dc, s.w * 0.3f, s.h * 0.5f, 14f * d)
        s.painter.scorch(s.dc, s.w * 0.25f, s.h * 0.78f, 60f * d, 0.9f)
        for (k in 0 until 10) {
            val x = s.w * (0.1f + rng.nextFloat() * 0.8f)
            val y = s.h * (0.36f + rng.nextFloat() * 0.5f)
            s.painter.bulletHole(s.dc, x, y, 5.2f * d, CrackGenerator.generate(x, y, 11f * d, rng, spokes = 4, withRings = false))
        }
        val cols = EffectsRenderer.PAINT_COLORS
        for (k in 0 until 4) {
            val x = s.w * (0.55f + k * 0.1f)
            val y = s.h * (0.42f + (k % 2) * 0.1f)
            val col = cols[k % cols.size]
            s.painter.paint(s.dc, Shapes.blob(x, y, 16f * d, 14, 0.72f, 1.15f, rng), Color.argb(238, Color.red(col), Color.green(col), Color.blue(col)), floatArrayOf(x, y + 6f * d, 30f * d, 3.5f * d))
        }
        // the right part is already washed clean in a wavy band
        for (k in 0 until 70) {
            val t = k / 69f
            val y = s.h * (0.3f + t * 0.65f)
            val x = s.w * (0.62f + 0.06f * sin(t * 9f))
            var xx = x
            while (xx < s.w + 40f * d) {
                s.painter.wash(s.dc, xx, y, 30f * d, 1f)
                xx += 24f * d
            }
        }
        s.c.drawBitmap(s.dmg, 0f, 0f, null)
        // water jet from the held water gun onto the edge of the clean part
        val fx0 = s.w * 0.6f
        val fy0 = s.h * 0.52f
        val t = tip(fx0, fy0, -60f, SmashView.standoff(WeaponId.WATER_GUN) * 1.15f, d)
        for (k in 0 until 16) s.ps.spawn(PKind.WATER, fx0 + (rng.nextFloat() - 0.5f) * 50f * d, fy0 + (rng.nextFloat() - 0.5f) * 40f * d, 0f, 0f, 0.5f, 3.2f * d)
        for (k in 0 until 10) {
            val sx = s.w * (0.7f + rng.nextFloat() * 0.25f)
            val sy = s.h * (0.35f + rng.nextFloat() * 0.55f)
            s.ps.spawn(PKind.FLASH, sx, sy, 0f, 0f, 0.3f, (8f + rng.nextFloat() * 10f) * d, rot = rng.nextFloat() * 90f)
        }
        s.ps.update(0.016f)
        s.fx.drawParticles(s.c, s.ps.items)
        s.fx.drawWaterJet(s.c, t[0], t[1], fx0, fy0, 0L)
        held(s, WeaponId.WATER_GUN, fx0, fy0, -60f)
        bar(s, lang, WeaponId.WATER_GUN)
    }

    // ---- outputs ----------------------------------------------------------------------------

    @Test
    fun playIcon() {
        val icon = launcherIcon(512, mask = false)
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        Canvas(bmp).apply {
            drawColor(Color.BLACK)
            drawBitmap(icon, 0f, 0f, null)
        }
        savePng(bmp, "icon-512.png")
        assertEquals(512, bmp.width)
    }

    @Test
    fun phoneScreenshots() {
        val W = 1080
        val H = 1920
        val walls = listOf(
            intArrayOf(0xFF3A6FD8.toInt(), 0xFF8E44AD.toInt()),
            intArrayOf(0xFF1F3B73.toInt(), 0xFF3B8FA8.toInt()),
            intArrayOf(0xFF2C6E8F.toInt(), 0xFF6A4FB3.toInt()),
            intArrayOf(0xFF27355E.toInt(), 0xFF5A3A8C.toInt()),
            intArrayOf(0xFF3466C2.toInt(), 0xFF9B59B6.toInt()),
        )
        for ((lang, list) in copy) {
            list.forEachIndexed { i, cp ->
                val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
                val c = Canvas(bmp)
                val th = themes[i]
                poster(c, W, H, th[0], th[1], W / 2f, 1150f)
                val size = headline(c, cp.title, W / 2f, 205f, 112f, W - 110f, black, Color.WHITE, true)
                headline(c, cp.sub, W / 2f, 205f + size * 0.45f + 66f, 50f, W - 140f, bold, Color.argb(235, 255, 255, 255), true)
                // the app screen inside a phone
                val d = 1.75f
                val s = Screen((412 * d).toInt(), (892 * d).toInt(), d)
                homeScreen(s.c, s.w, s.h, d, lang, walls[i], clockWidget = i != 3)
                when (i) {
                    0 -> sceneHammer(s, lang)
                    1 -> sceneArsenal(s, lang)
                    2 -> sceneTermites(s, lang)
                    3 -> sceneStorm(s, lang)
                    else -> sceneClean(s, lang)
                }
                val pw = 800f
                phone(c, s.bmp, (W - pw) / 2f, 410f, pw)
                // a few weapons burst out of the frame around the phone
                val pops = when (i) {
                    0 -> listOf(WeaponId.BOMB to floatArrayOf(975f, 1560f, 250f))
                    1 -> listOf(WeaponId.MONSTER to floatArrayOf(112f, 1010f, 230f), WeaponId.BLACK_HOLE to floatArrayOf(980f, 1640f, 250f))
                    2 -> listOf(WeaponId.TERMITES to floatArrayOf(110f, 980f, 220f), WeaponId.TERMITES to floatArrayOf(985f, 1580f, 190f))
                    3 -> listOf(WeaponId.METEOR to floatArrayOf(985f, 395f, 230f), WeaponId.BOMB to floatArrayOf(110f, 1600f, 230f))
                    else -> emptyList()
                }
                for ((w, v) in pops) WeaponArt.drawIcon(c, w, v[0], v[1], v[2])
                saveJpg(bmp, "phone-$lang-${i + 1}.jpg")
                assertEquals(1080, bmp.width)
            }
        }
    }

    @Test
    fun featureGraphic() {
        val W = 1024
        val H = 500
        for ((lang, cp) in featureCopy) {
            val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            poster(c, W, H, 0xFFFF7A1A.toInt(), 0xFFB0154A.toInt(), W * 0.74f, H * 0.5f)
            // phone on the right, tilted, with a cracked screen
            val d = 1.1f
            val s = Screen((412 * d).toInt(), (892 * d).toInt(), d)
            homeScreen(s.c, s.w, s.h, d, lang, intArrayOf(0xFF3A6FD8.toInt(), 0xFF8E44AD.toInt()))
            sceneHammer(s, lang)
            phone(c, s.bmp, 650f, 40f, 260f, deg = 12f)
            WeaponArt.drawIcon(c, WeaponId.BOMB, 935f, 410f, 120f)
            WeaponArt.drawIcon(c, WeaponId.MACHINE_GUN, 590f, 110f, 130f)
            WeaponArt.drawIcon(c, WeaponId.TERMITES, 960f, 90f, 90f)
            // icon and title on the left
            val icon = launcherIcon(170, mask = true)
            val ip = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 0, 0, 0); maskFilter = BlurMaskFilter(14f, BlurMaskFilter.Blur.NORMAL) }
            c.drawRoundRect(64f, 84f, 234f, 254f, 40f, 40f, ip)
            c.drawBitmap(icon, 60f, 72f, null)
            leftText(c, cp.title, 60f, 345f, 78f, 520f, black, Color.WHITE, true)
            leftText(c, cp.sub, 62f, 405f, 36f, 520f, bold, Color.argb(240, 255, 255, 255), true)
            saveJpg(bmp, "feature-graphic-$lang.jpg")
            assertEquals(500, bmp.height)
        }
    }

    @Suppress("unused")
    private fun clamp(v: Float) = min(1f, v)
}
