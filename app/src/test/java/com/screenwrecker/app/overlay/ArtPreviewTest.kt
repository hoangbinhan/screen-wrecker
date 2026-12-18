package com.screenwrecker.app.overlay

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import com.screenwrecker.app.core.WeaponId
import com.screenwrecker.app.core.geometry.CrackGenerator
import com.screenwrecker.app.core.geometry.LightningGenerator
import com.screenwrecker.app.core.geometry.Shapes
import com.screenwrecker.app.core.sim.PKind
import com.screenwrecker.app.core.sim.ParticleSystem
import com.screenwrecker.app.core.sim.Termite
import com.screenwrecker.app.core.sim.AcidDrop
import com.screenwrecker.app.core.sim.Bird
import com.screenwrecker.app.core.sim.FireField
import com.screenwrecker.app.core.sim.Vortex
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
        val cellW = 500
        val cellH = 260
        val bmp = Bitmap.createBitmap(cellW * 2, cellH * ((held.size + 1) / 2), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(200, 205, 215))
        held.forEachIndexed { i, w ->
            // the hammer's face is its origin and the handle runs to the right; tools point right
            val x = (i % 2) * cellW + if (w == WeaponId.HAMMER) 60f else cellW - 40f
            val y = (i / 2) * cellH + cellH / 2f + if (w == WeaponId.HAMMER) 40f else 0f
            WeaponArt.drawHeld(c, w, x, y, 0f, false, 1.9f, 1f, shadowLift = 14f)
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
    fun newWeaponsScene() {
        val w = 900
        val h = 600
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        wallpaper(c, w, h)
        val dmg = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val dc = Canvas(dmg)
        val rng = Random(11)
        val painter = MarkPainter(dp)
        // shotgun spread
        for (k in 0 until 9) {
            val a = rng.nextFloat() * 6.28f
            val d = kotlin.math.sqrt(rng.nextFloat()) * 36f * dp
            val x = 130f + kotlin.math.cos(a) * d
            val y = 130f + kotlin.math.sin(a) * d
            painter.bulletHole(dc, x, y, 3f * dp, CrackGenerator.generate(x, y, 14f * dp, rng, spokes = 4, withRings = false))
        }
        // meteor crater and rocket crater
        painter.crack(dc, CrackGenerator.generate(450f, 150f, 170f * dp / 1.5f, rng, spokes = 11), 1.3f)
        painter.crater(dc, 450f, 150f, 33f * dp)
        painter.crack(dc, CrackGenerator.generate(760f, 140f, 100f * dp / 1.5f, rng, spokes = 9), 1.1f)
        painter.crater(dc, 760f, 140f, 20f * dp)
        // paint
        val cols = EffectsRenderer.PAINT_COLORS
        for (k in 0 until 6) {
            val x = 90f + k * 32f
            val y = 360f + (k % 2) * 16f
            val col = cols[k % cols.size]
            painter.paint(dc, Shapes.blob(x, y, 14f * dp, 14, 0.72f, 1.15f, rng), Color.argb(238, Color.red(col), Color.green(col), Color.blue(col)), floatArrayOf(x, y + 6f * dp, 30f * dp, 3.5f * dp))
        }
        // frost
        for (k in 0 until 6) {
            val x = 470f + k * 18f
            val y = 380f + (k % 3) * 10f
            val r = 26f * dp
            val lines = FloatArray(16)
            for (j in 0 until 4) {
                val a = rng.nextFloat() * 6.28f
                lines[j * 4] = x; lines[j * 4 + 1] = y
                lines[j * 4 + 2] = x + kotlin.math.cos(a) * r * 0.7f; lines[j * 4 + 3] = y + kotlin.math.sin(a) * r * 0.7f
            }
            painter.frost(dc, x, y, r, 0.4f, lines)
        }
        // claw gouges
        for (k in -1..1) {
            val o = k * 13f * dp
            painter.gouge(dc, 700f + o, 330f, 800f + o, 520f, (if (k == 0) 3.6f else 2.9f) * dp)
        }
        c.drawBitmap(dmg, 0f, 0f, null)

        val fx = EffectsRenderer(dp)
        fx.drawGlow(c, Glow(450f, 150f, 80f * dp, Color.rgb(255, 110, 30), 1500f).apply { ageMs = 200f })
        fx.drawShockwave(c, Shockwave(130f, 130f, 46f * dp).apply { ageMs = 120f }, 450f)
        val rocket = Flyer(0f, 600f, 340f, 260f, 400f, 0f).apply { ageMs = 250f }
        fx.drawRocket(c, rocket, 0L)
        val meteor = Flyer(900f, -200f, 600f, 300f, 600f, 200f).apply { ageMs = 400f }
        fx.drawMeteor(c, meteor, 0L)
        fx.drawFreezeBeam(c, 640f, 540f, 560f, 420f, 0L)
        fx.drawPaintball(c, 265f, 500f, 7f * dp, cols[0])
        val ps = ParticleSystem(dp, 500)
        for (k in 0 until 8) ps.spawn(PKind.ICE, 520f + k * 10f, 470f, 0f, 0f, 0.8f, 3f * dp, rot = k * 50f, variant = k % 2)
        for (k in 0 until 8) ps.spawn(PKind.PAINT, 240f + k * 12f, 480f, 0f, 0f, 0.6f, 3f * dp, variant = k)
        ps.spawn(PKind.SHELL, 230f, 200f, 0f, 0f, 2f, 5f * dp, rot = 30f, variant = 1)
        ps.spawn(PKind.SHELL, 260f, 220f, 0f, 0f, 2f, 3.5f * dp, rot = -20f)
        ps.spawn(PKind.FLASH, 130f, 130f, 0f, 0f, 0.5f, 30f * dp, rot = 20f)
        ps.update(0.02f)
        fx.drawParticles(c, ps.items)
        WeaponArt.drawHeld(c, WeaponId.FREEZE, 640f, 540f, -120f, true, 0.66f * dp, 1f, shadowLift = 12f * dp)
        WeaponArt.drawHeld(c, WeaponId.CLAW, 820f, 540f, -60f, false, 0.66f * dp, 1f, shadowLift = 12f * dp)
        save(bmp, "scene2.png")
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
        // scrolled all the way to the last weapon
        val bmp2 = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c2 = Canvas(bmp2)
        wallpaper(c2, w, h)
        bar.selected = WeaponId.entries.last()
        bar.scrollToSelected()
        bar.draw(c2)
        save(bmp2, "bar2.png")
    }

    @Test
    fun launcherIcon() {
        // Spec 005: the adaptive launcher icon in a circle mask, a rounded square, and the themed
        // (monochrome) version.
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val size = 300
        val bmp = Bitmap.createBitmap(size * 3 + 80, size + 40, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(230, 232, 238))
        val full = (size * 108f / 72f).toInt()
        val off = (full - size) / 2
        fun layers(dst: Canvas, ids: IntArray, tint: Int?) {
            for (id in ids) {
                val d = app.getDrawable(id)!!
                d.setBounds(-off, -off, full - off, full - off)
                if (tint != null) d.setTint(tint)
                d.draw(dst)
            }
        }
        for (k in 0 until 3) {
            val icon = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val ic = Canvas(icon)
            if (k < 2) {
                layers(ic, intArrayOf(com.screenwrecker.app.R.drawable.ic_launcher_background, com.screenwrecker.app.R.drawable.ic_launcher_foreground), null)
            } else {
                ic.drawColor(Color.rgb(40, 52, 70))
                layers(ic, intArrayOf(com.screenwrecker.app.R.drawable.ic_launcher_monochrome), Color.rgb(190, 215, 255))
            }
            val mask = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val mc = Canvas(mask)
            val mp = Paint(Paint.ANTI_ALIAS_FLAG)
            if (k == 1) mc.drawRoundRect(0f, 0f, size.toFloat(), size.toFloat(), size * 0.22f, size * 0.22f, mp)
            else mc.drawCircle(size / 2f, size / 2f, size / 2f, mp)
            mp.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN)
            ic.drawBitmap(mask, 0f, 0f, mp)
            c.drawBitmap(icon, 20f + k * (size + 20f), 20f, null)
        }
        save(bmp, "launcher.png")
    }

    @Test
    fun fireAndFoodChainScene() {
        // Spec 007: natural craters, a monster bite, acid, birds, spreading fire and a black hole.
        val w = 900
        val h = 600
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        wallpaper(c, w, h)
        val dmg = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val dc = Canvas(dmg)
        val rng = Random(11)
        val painter = MarkPainter(dp)
        painter.crater(dc, 130f, 130f, 34f * dp, Random(1))
        painter.crater(dc, 330f, 110f, 22f * dp, Random(2))
        painter.chomp(dc, Shapes.monsterBite(560f, 120f, 26f * dp, 7, rng), 560f, 120f, 26f * dp, rng)
        painter.acidTrail(dc, 780f, 60f, 790f, 260f, 5f * dp)
        painter.acidBlot(dc, 790f, 262f, 9f * dp, rng)
        painter.dropping(dc, 420f, 330f, 4f * dp, rng)
        painter.peck(dc, 460f, 340f, 2.5f * dp)
        painter.swirl(dc, 720f, 460f, 60f * dp, Shapes.spiral(720f, 460f, 60f * dp, 4, rng))
        c.drawBitmap(dmg, 0f, 0f, null)

        val fx = EffectsRenderer(dp)
        val fire = FireField(w.toFloat(), h.toFloat(), 12f * dp)
        fire.ignite(180f, 430f, 20f * dp, 1f, rng, null)
        for (k in 0 until 40) fire.step(50f, rng, null)
        fx.drawFire(c, fire, 0L)
        // the flame tongues the view spawns while the fire burns
        val ps = ParticleSystem(dp, 600)
        repeat(5) {
            repeat(30) {
                val i = fire.randomBurning(rng)
                if (i >= 0 && fire.strengthOf(i) > 0.15f) {
                    val s = fire.strengthOf(i)
                    ps.spawn(PKind.FLAME, fire.cx(i), fire.cy(i), 0f, -rng.nextFloat() * 70f * dp - 50f * dp, 0.3f + rng.nextFloat() * 0.25f, (8f + rng.nextFloat() * 6f) * dp * (0.6f + 0.6f * s))
                }
            }
            ps.update(0.08f)
        }
        fx.drawParticles(c, ps.items)
        fx.drawAcidDrop(c, AcidDrop(785f, 200f, 200f, 40f, 5f * dp, 2f))
        val v = Vortex(720f, 460f)
        v.strength = 0.8f
        v.spin = 0.3f
        fx.drawVortex(c, v)

        val art = CreatureArt(dp)
        val flying = Bird(380f, 260f, 500f, 300f, 4000f)
        flying.flap = 0.25f
        art.drawBird(c, flying)
        val sitting = Bird(460f, 330f, 460f, 330f, 4000f)
        sitting.grounded = true
        sitting.facingRight = false
        art.drawBird(c, sitting)
        val pecking = Bird(520f, 360f, 520f, 360f, 4000f)
        pecking.grounded = true
        pecking.peckAgeMs = 60f
        art.drawBird(c, pecking)
        val open = Chomp(560f, 260f, 26f * dp, 3)
        open.ageMs = Chomp.OPEN_MS * 0.9f
        art.drawJaws(c, open)
        save(bmp, "fire.png")
    }

    @Test
    fun feelScene() {
        // Spec 005: a dropped bomb at three moments, paintballs in flight, a gathering storm, a big swarm.
        val w = 900
        val h = 600
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        wallpaper(c, w, h)
        val fx = EffectsRenderer(dp)
        val falling = Bomb(120f, 420f, 1500f, 1500f, dropHeightPx = 110f * dp)
        fx.drawBomb(c, falling, 0L)
        val landing = Bomb(240f, 420f, 1300f, 1500f)
        landing.drop.squash = 1f
        fx.drawBomb(c, landing, 0L)
        val resting = Bomb(360f, 420f, 400f, 1500f)
        fx.drawBomb(c, resting, 0L)
        for (k in 0 until 4) {
            fx.drawPaintball(c, 520f + k * 40f, 460f - k * 30f, (5.5f + k * 0.8f) * dp, EffectsRenderer.PAINT_COLORS[k])
        }
        c.save()
        c.scale(0.9f, 0.9f, 700f, 90f)
        WeaponArt.drawCloud(c, 670f, 96f, 120f * dp, 0.85f)
        WeaponArt.drawCloud(c, 700f, 90f, 150f * dp, 1f)
        c.restore()
        fx.drawCloudFlicker(c, 690f, 94f, 46f * dp, 0.55f)
        val rng = Random(3)
        for (k in 0 until 60) {
            fx.drawTermite(c, Termite(560f + rng.nextFloat() * 300f, 220f + rng.nextFloat() * 120f, rng.nextFloat() * 6.28f, 0f, 1000f))
        }
        save(bmp, "feel.png")
    }
}
