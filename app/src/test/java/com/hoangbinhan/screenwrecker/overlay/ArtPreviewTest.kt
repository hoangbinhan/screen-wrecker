package com.hoangbinhan.screenwrecker.overlay

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import com.hoangbinhan.screenwrecker.core.WeaponId
import com.hoangbinhan.screenwrecker.core.geometry.CrackGenerator
import com.hoangbinhan.screenwrecker.core.geometry.LightningGenerator
import com.hoangbinhan.screenwrecker.core.geometry.Shapes
import com.hoangbinhan.screenwrecker.core.sim.PKind
import com.hoangbinhan.screenwrecker.core.sim.ParticleSystem
import com.hoangbinhan.screenwrecker.core.sim.Termite
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.random.Random

/**
 * Spec 004: renders the code-drawn pictures to PNG files (app/build/art-preview) with real
 * Android graphics, so the art can be reviewed without a phone. CI prints them in its log.
 * Also catches crashes in the drawing code for every weapon.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ArtPreviewTest {

    private val out = File("build/art-preview").apply { mkdirs() }
    private val dp = 2.5f

    private fun save(bmp: Bitmap, name: String) {
        File(out, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun wallpaper(c: Canvas, w: Int, h: Int) {
        val p = Paint()
        p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), Color.rgb(40, 90, 160), Color.rgb(150, 70, 140), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
        p.color = Color.argb(70, 255, 255, 255)
        // fake app icons so effects can be judged against a home screen
        for (r in 0 until h / 150) for (k in 0 until w / 150) {
            c.drawRoundRect(30f + k * 150, 30f + r * 150, 130f + k * 150, 130f + r * 150, 26f, 26f, p)
        }
    }

    @Test
    fun weaponIcons() {
        val cell = 150
        val weapons = WeaponId.entries
        val cols = 5
        val rows = (weapons.size + cols - 1) / cols
        val bmp = Bitmap.createBitmap(cols * cell, rows * cell, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(24, 24, 30))
        weapons.forEachIndexed { i, w ->
            WeaponArt.drawIcon(c, w, (i % cols) * cell + cell / 2f, (i / cols) * cell + cell / 2f, cell * 0.86f)
        }
        save(bmp, "icons.png")
        assertTrue(bmp.getPixel(cell / 2, cell / 2) != 0)
    }

    @Test
    fun heldTools() {
        val held = WeaponId.entries.filter { WeaponArt.isTool(it) }
        val cellW = 480
        val cellH = 220
        val bmp = Bitmap.createBitmap(cellW * 2, cellH * ((held.size + 1) / 2), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(200, 205, 215))
        held.forEachIndexed { i, w ->
            val x = (i % 2) * cellW + cellW - 30f
            val y = (i / 2) * cellH + cellH / 2f
            WeaponArt.drawHeld(c, w, x, y, 0f, false, 1.9f, 1f)
        }
        save(bmp, "held.png")
    }

    @Test
    fun damageScene() {
        val w = 900
        val h = 600
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        wallpaper(c, w, h)
        val dmg = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val dc = Canvas(dmg)
        val rng = Random(7)
        val painter = MarkPainter(dp)
        painter.crack(dc, CrackGenerator.generate(150f, 150f, 110f * dp / 2, rng))
        painter.dent(dc, 150f, 150f, 12f * dp)
        for (k in 0 until 5) {
            val x = 330f + k * 28f
            val y = 120f + (k % 2) * 30f
            painter.bulletHole(dc, x, y, 4.4f * dp, CrackGenerator.generate(x, y, 20f * dp, rng, spokes = 5, withRings = false))
        }
        painter.scorch(dc, 680f, 150f, 95f * dp / 1.5f, 0.9f)
        painter.crack(dc, CrackGenerator.generate(680f, 150f, 150f * dp / 1.5f, rng, spokes = 10), 1.2f)
        painter.slag(dc, 80f, 380f, 300f, 330f, 3.6f * dp)
        painter.sawCut(dc, Shapes.sawCut(80f, 470f, 330f, 520f, 5f * dp, 4.5f * dp, rng), 4.2f * dp)
        painter.bite(dc, Shapes.bite(430f, 420f, 7f * dp, rng))
        painter.splat(dc, Shapes.splat(480f, 470f, 9f * dp, rng))
        painter.splat(dc, Shapes.splat(530f, 420f, 9f * dp, rng), burnt = true)
        val bolt = LightningGenerator.generate(760f, 330f, 720f, 560f, rng)
        painter.boltStreak(dc, bolt.main)
        painter.scorch(dc, 720f, 560f, 30f * dp, 0.75f)
        painter.wash(dc, 150f, 150f, 24f * dp, 0.8f)
        c.drawBitmap(dmg, 0f, 0f, null)

        val fx = EffectsRenderer(dp)
        fx.drawTermite(c, Termite(600f, 500f, 0.5f, 0f, 1000f))
        fx.drawTermite(c, Termite(630f, 530f, 2.5f, 0f, 1000f))
        fx.drawBomb(c, Bomb(420f, 250f, 900f, 1500f), 0L)
        fx.drawBolt(c, LiveBolt(bolt.main, bolt.branches, 200f, 280f))
        val ps = ParticleSystem(dp, 500)
        for (k in 0 until 14) {
            val a = k / 14f * 6.28f
            ps.spawn(PKind.FLAME, 250f + kotlin.math.cos(a) * 20f, 250f + kotlin.math.sin(a) * 20f, 0f, 0f, 0.6f, 16f * dp)
        }
        for (k in 0 until 10) ps.spawn(PKind.SPARK, 300f, 300f, (k - 5) * 60f, -200f, 0.4f, 2f * dp)
        for (k in 0 until 6) ps.spawn(PKind.SHARD, 200f + k * 20f, 220f, 0f, 0f, 0.8f, 3.5f * dp, rot = k * 40f, variant = k % 3)
        for (k in 0 until 8) ps.spawn(PKind.WATER, 820f + (k % 4) * 12f, 420f + (k / 4) * 14f, 0f, 0f, 0.5f, 3f * dp)
        ps.update(0.05f)
        fx.drawParticles(c, ps.items)
        fx.drawWaterJet(c, 860f, 520f, 780f, 420f, 0L)
        fx.drawBeam(c, 380f, 380f, 300f, 330f, 0L)
        WeaponArt.drawCloud(c, 760f, 320f, 150f * dp / 1.5f, 1f)
        save(bmp, "scene.png")
    }

    @Test
    fun barAndBubble() {
        // the weapon bar as it looks on a 412 dp wide phone
        val density = dp
        val w = (412 * density).toInt()
        val h = (180 * density).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        wallpaper(c, w, h)
        val bar = WeaponBar(org.robolectric.RuntimeEnvironment.getApplication(), density)
        bar.layout(w, h, 0, 0, top = true)
        bar.draw(c)
        save(bmp, "bar.png")
    }
}
