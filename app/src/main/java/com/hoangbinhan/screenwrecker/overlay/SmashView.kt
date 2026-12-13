package com.hoangbinhan.screenwrecker.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import com.hoangbinhan.screenwrecker.audio.SoundBank
import com.hoangbinhan.screenwrecker.core.FireGate
import com.hoangbinhan.screenwrecker.core.FireMode
import com.hoangbinhan.screenwrecker.core.Limits
import com.hoangbinhan.screenwrecker.core.WeaponId
import com.hoangbinhan.screenwrecker.core.audio.SoundSynth.Sfx
import com.hoangbinhan.screenwrecker.core.combo.ComboTracker
import com.hoangbinhan.screenwrecker.core.geometry.CrackGenerator
import com.hoangbinhan.screenwrecker.core.geometry.Geo
import com.hoangbinhan.screenwrecker.core.geometry.LightningGenerator
import com.hoangbinhan.screenwrecker.core.geometry.Shapes
import com.hoangbinhan.screenwrecker.core.geometry.chance
import com.hoangbinhan.screenwrecker.core.geometry.gauss
import com.hoangbinhan.screenwrecker.core.geometry.range
import com.hoangbinhan.screenwrecker.core.sim.PKind
import com.hoangbinhan.screenwrecker.core.sim.ParticleSystem
import com.hoangbinhan.screenwrecker.core.sim.Termite
import com.hoangbinhan.screenwrecker.core.sim.TermiteBrain
import com.hoangbinhan.screenwrecker.core.sim.TermiteEvent
import com.hoangbinhan.screenwrecker.haptics.Haptics
import com.hoangbinhan.screenwrecker.settings.WreckPrefs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * The full-screen smash layer (spec 001). Owns:
 *  - a damage bitmap where permanent marks are baked once (history never redraws),
 *  - live particles / bombs / termites / bolts drawn on top each frame,
 *  - the weapon bar, drawn last so it is always visible.
 * The render loop only runs while something is alive (constitution principle IV).
 */
@SuppressLint("ViewConstructor")
class SmashView(
    context: Context,
    private val prefs: WreckPrefs,
    private val sounds: SoundBank,
    private val haptics: Haptics,
    private val onExit: () -> Unit,
) : View(context) {

    private val dp = resources.displayMetrics.density
    private val rng = Random(SystemClock.uptimeMillis())

    private var damage: Bitmap? = null
    private var damageCanvas: Canvas? = null
    private val damagePaint = Paint(Paint.FILTER_BITMAP_FLAG)

    private val painter = MarkPainter(dp)
    private val fx = EffectsRenderer(dp)
    private val bar = WeaponBar(context, dp)
    private val particles = ParticleSystem(dp, Limits.MAX_PARTICLES)

    private val bombs = ArrayList<Bomb>()
    private val termites = ArrayList<Termite>()
    private val bolts = ArrayList<LiveBolt>()
    private val hotLines = ArrayList<HotLine>()
    private val shockwaves = ArrayList<Shockwave>()
    private var comboPopup: ComboPopup? = null
    private val combo = ComboTracker()

    private var flashAlpha = 0f
    private val flashPaint = Paint().apply { color = Color.WHITE }
    private var shakeMs = 0f
    private var shakeAmp = 0f
    private var cleanFadeMs = -1f

    private var weapon: WeaponId = prefs.selectedWeapon
    private val gates = WeaponId.entries.associateWith { FireGate(it.intervalMs) }
    private var lastStreamHitMs = 0L
    private var pendingHits = 0L

    private enum class Owner { NONE, BAR, SMASH }

    private var owner = Owner.NONE
    private var fingerDown = false
    private var fingerX = 0f
    private var fingerY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var lastMoveMs = 0L
    private var loopStream = 0
    private var loopFast = false

    private var insetTop = 0
    private var insetBottom = 0
    private var lastFrameMs = 0L

    init {
        bar.selected = weapon
        insetTop = systemDimen("status_bar_height")
        insetBottom = systemDimen("navigation_bar_height")
        particles.onShellBounce = { sounds.play(Sfx.SHELL, 0.35f, rng.range(0.9f, 1.15f), minGapMs = 45) }
        isHapticFeedbackEnabled = false
    }

    @SuppressLint("DiscouragedApi", "InternalInsetResource")
    private fun systemDimen(name: String): Int {
        val id = resources.getIdentifier(name, "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else 0
    }

    // ---- layout ------------------------------------------------------------------------------

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            if (bars.top > 0) insetTop = bars.top
            if (bars.bottom > 0) insetBottom = bars.bottom
        } else {
            @Suppress("DEPRECATION")
            if (insets.systemWindowInsetTop > 0) insetTop = insets.systemWindowInsetTop
            @Suppress("DEPRECATION")
            if (insets.systemWindowInsetBottom > 0) insetBottom = insets.systemWindowInsetBottom
        }
        relayoutBar()
        invalidate()
        return super.onApplyWindowInsets(insets)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        val old = damage
        val fresh = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(fresh)
        if (old != null) {
            // Keep existing damage, stretched to the new size (rotation / split screen).
            canvas.drawBitmap(old, null, Rect(0, 0, w, h), damagePaint)
            old.recycle()
        }
        damage = fresh
        damageCanvas = canvas
        particles.floorY = h - insetBottom.toFloat()
        relayoutBar()
    }

    private fun relayoutBar() {
        if (width <= 0) return
        bar.layout(width, height, insetTop, insetBottom, prefs.barOnTop)
        particles.floorY = height - insetBottom.toFloat()
    }

    // ---- frame loop --------------------------------------------------------------------------

    private fun kick() {
        postInvalidateOnAnimation()
    }

    private fun needsFrame(): Boolean =
        (fingerDown && owner == Owner.SMASH && weapon.mode == FireMode.CONTINUOUS) ||
            !particles.isEmpty || bombs.isNotEmpty() || termites.isNotEmpty() || bolts.isNotEmpty() ||
            hotLines.isNotEmpty() || shockwaves.isNotEmpty() || flashAlpha > 0f || shakeMs > 0f ||
            cleanFadeMs >= 0f || comboPopup != null

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        val dtMs = if (lastFrameMs == 0L) 16f else min((now - lastFrameMs).toFloat(), 50f)
        lastFrameMs = now
        step(now, dtMs)

        canvas.save()
        if (shakeMs > 0f) {
            val k = min(1f, shakeMs / 120f)
            canvas.translate(rng.range(-1f, 1f) * shakeAmp * k, rng.range(-1f, 1f) * shakeAmp * k)
        }
        damage?.let { bmp ->
            damagePaint.alpha = if (cleanFadeMs >= 0f) (cleanFadeMs / CLEAN_MS * 255).toInt().coerceIn(0, 255) else 255
            canvas.drawBitmap(bmp, 0f, 0f, damagePaint)
        }
        for (h in hotLines) fx.drawHotLine(canvas, h, LASER_COOL_MS)
        for (t in termites) fx.drawTermite(canvas, t)
        for (b in bombs) fx.drawBomb(canvas, b, now)
        fx.drawParticles(canvas, particles.items)
        for (s in shockwaves) fx.drawShockwave(canvas, s, SHOCK_MS)
        for (b in bolts) fx.drawBolt(canvas, b)
        if (weapon == WeaponId.LASER && fingerDown && owner == Owner.SMASH) fx.drawLaserTip(canvas, fingerX, fingerY, now)
        canvas.restore()

        if (flashAlpha > 0f) {
            flashPaint.alpha = (flashAlpha.coerceIn(0f, 1f) * 255).toInt()
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), flashPaint)
        }
        comboPopup?.let { fx.drawCombo(canvas, it, COMBO_MS) }
        bar.draw(canvas)

        if (needsFrame()) postInvalidateOnAnimation() else lastFrameMs = 0L
    }

    private fun step(now: Long, dtMs: Float) {
        if (fingerDown && owner == Owner.SMASH && weapon.mode == FireMode.CONTINUOUS) holdFire(now)

        particles.update(dtMs / 1000f)

        // bombs
        var i = bombs.size - 1
        while (i >= 0) {
            val b = bombs[i]
            b.fuseMs -= dtMs
            if (b.fuseMs <= b.nextTickMs) {
                sounds.play(Sfx.TICK, 0.5f, 1f + (1f - b.fuseMs / b.totalMs) * 0.4f)
                b.nextTickMs = b.fuseMs - (90f + b.fuseMs * 0.22f)
            }
            if (rng.chance(0.5f)) {
                val r = 15f * dp
                val frac = (b.fuseMs / b.totalMs).coerceIn(0f, 1f)
                particles.spawn(
                    PKind.SPARK, b.x + 12f * dp * frac, b.y - r * 1.15f - 14f * dp * frac,
                    rng.gauss() * 60f * dp, -rng.range(40f, 140f) * dp, 0.3f, 1.4f * dp,
                )
            }
            if (b.fuseMs <= 0f) {
                bombs.removeAt(i)
                explode(b.x, b.y)
            }
            i--
        }

        // termites
        val w = width.toFloat()
        val h = height.toFloat()
        i = termites.size - 1
        while (i >= 0) {
            val t = termites[i]
            when (TermiteBrain.step(t, dtMs, w, h, dp, rng)) {
                TermiteEvent.BITE -> {
                    val hx = t.x + cos(t.heading) * 5f * dp
                    val hy = t.y + sin(t.heading) * 5f * dp
                    damageCanvas?.let { painter.bite(it, Shapes.bite(hx, hy, rng.range(3.5f, 6.5f) * dp, rng)) }
                    sounds.play(Sfx.CHEW, 0.45f, rng.range(0.85f, 1.25f), minGapMs = 90)
                    particles.spawn(PKind.DEBRIS, hx, hy, rng.gauss() * 30f * dp, -rng.range(20f, 60f) * dp, 0.5f, 1.2f * dp, variant = rng.nextInt(3))
                }
                TermiteEvent.DUG_IN -> {
                    damageCanvas?.let { painter.bite(it, Shapes.bite(t.x, t.y, rng.range(6f, 9f) * dp, rng)) }
                    termites.removeAt(i)
                }
                TermiteEvent.NONE -> {}
            }
            i--
        }

        i = bolts.size - 1
        while (i >= 0) {
            bolts[i].lifeMs -= dtMs
            if (bolts[i].lifeMs <= 0f) bolts.removeAt(i)
            i--
        }
        i = hotLines.size - 1
        while (i >= 0) {
            hotLines[i].ageMs += dtMs
            if (hotLines[i].ageMs >= LASER_COOL_MS) hotLines.removeAt(i)
            i--
        }
        i = shockwaves.size - 1
        while (i >= 0) {
            shockwaves[i].ageMs += dtMs
            if (shockwaves[i].ageMs >= SHOCK_MS) shockwaves.removeAt(i)
            i--
        }
        comboPopup?.let {
            it.ageMs += dtMs
            if (it.ageMs >= COMBO_MS) comboPopup = null
        }
        if (flashAlpha > 0f) flashAlpha = max(0f, flashAlpha - dtMs / 220f)
        if (shakeMs > 0f) shakeMs -= dtMs
        if (cleanFadeMs >= 0f) {
            cleanFadeMs -= dtMs
            if (cleanFadeMs < 0f) {
                damage?.eraseColor(Color.TRANSPARENT)
                cleanFadeMs = -1f
            }
        }
        // chainsaw idles down when the finger stops moving
        if (weapon == WeaponId.CHAINSAW && loopFast && now - lastMoveMs > 140) {
            sounds.setRate(loopStream, 1f)
            loopFast = false
        }
    }

    // ---- touch -------------------------------------------------------------------------------

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val x = e.x
                val y = e.y
                if (bar.contains(x, y)) {
                    owner = Owner.BAR
                    bar.press(x, y)
                    invalidate()
                    return true
                }
                owner = Owner.SMASH
                fingerDown = true
                fingerX = x; fingerY = y; lastX = x; lastY = y
                lastMoveMs = SystemClock.uptimeMillis()
                weaponDown(x, y)
                kick()
            }
            MotionEvent.ACTION_MOVE -> if (owner == Owner.SMASH) {
                for (hIdx in 0 until e.historySize) moveTo(e.getHistoricalX(0, hIdx), e.getHistoricalY(0, hIdx))
                moveTo(e.x, e.y)
                kick()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (owner == Owner.BAR) {
                    handleBar(bar.release(e.x, e.y, e.actionMasked == MotionEvent.ACTION_UP))
                } else if (owner == Owner.SMASH) {
                    weaponUp()
                }
                owner = Owner.NONE
                fingerDown = false
                invalidate()
            }
        }
        return true
    }

    private fun moveTo(x: Float, y: Float) {
        fingerX = x; fingerY = y
        if (Geo.dist(lastX, lastY, x, y) < 1.5f * dp) return
        weaponMove(lastX, lastY, x, y)
        lastX = x; lastY = y
        lastMoveMs = SystemClock.uptimeMillis()
    }

    private fun handleBar(hit: WeaponBar.Hit) {
        when (hit.action) {
            WeaponBar.Action.SELECT -> hit.weapon?.let { selectWeapon(it) }
            WeaponBar.Action.CLEAN -> clean()
            WeaponBar.Action.MOVE -> {
                prefs.barOnTop = !prefs.barOnTop
                relayoutBar()
                sounds.play(Sfx.CLICK, 0.5f)
                haptics.pulse(10, 0.3f, force = true)
            }
            WeaponBar.Action.EXIT -> {
                flushHits()
                onExit()
            }
            WeaponBar.Action.NONE -> {}
        }
    }

    private fun selectWeapon(w: WeaponId) {
        stopLoop()
        weapon = w
        bar.selected = w
        prefs.selectedWeapon = w
        sounds.play(Sfx.CLICK, 0.5f)
        haptics.pulse(10, 0.3f, force = true)
    }

    // ---- weapons -----------------------------------------------------------------------------

    private fun weaponDown(x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        gates[weapon]?.reset()
        lastStreamHitMs = 0L
        when (weapon) {
            WeaponId.HAMMER -> hammer(x, y)
            WeaponId.MACHINE_GUN -> holdFire(now)
            WeaponId.FLAMETHROWER -> {
                startLoop(Sfx.FLAME_LOOP, 0.8f)
                holdFire(now)
            }
            WeaponId.BOMB -> placeBomb(x, y)
            WeaponId.LIGHTNING -> lightning(x, y)
            WeaponId.LASER -> {
                startLoop(Sfx.LASER_LOOP, 0.55f)
                laserSegment(x, y, x, y)
            }
            WeaponId.CHAINSAW -> {
                startLoop(Sfx.CHAINSAW_LOOP, 0.75f)
                haptics.pulse(60, 0.6f, force = true)
            }
            WeaponId.TERMITES -> termitesTap(x, y)
        }
    }

    private fun weaponMove(x0: Float, y0: Float, x1: Float, y1: Float) {
        when (weapon) {
            WeaponId.FLAMETHROWER -> {
                val c = damageCanvas ?: return
                val d = Geo.dist(x0, y0, x1, y1)
                val steps = max(1, (d / (9f * dp)).toInt())
                for (s in 1..steps) {
                    val t = s.toFloat() / steps
                    painter.scorch(c, x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, rng.range(14f, 22f) * dp, 0.07f)
                }
            }
            WeaponId.LASER -> laserSegment(x0, y0, x1, y1)
            WeaponId.CHAINSAW -> sawSegment(x0, y0, x1, y1)
            else -> {}
        }
    }

    private fun weaponUp() {
        stopLoop()
        if (weapon == WeaponId.CHAINSAW || weapon == WeaponId.FLAMETHROWER) haptics.cancel()
    }

    /** Called every frame while a continuous weapon is held. */
    private fun holdFire(now: Long) {
        val gate = gates[weapon] ?: return
        if (!gate.tryFire(now)) return
        when (weapon) {
            WeaponId.MACHINE_GUN -> shoot()
            WeaponId.FLAMETHROWER -> flame(fingerX, fingerY, now)
            WeaponId.LASER -> {
                if (rng.chance(0.35f)) sparks(fingerX, fingerY, 1, 140f, warm = true)
                streamHit(now, fingerX, fingerY)
            }
            WeaponId.CHAINSAW -> {
                if (rng.chance(0.25f)) sparks(fingerX, fingerY, 1, 120f, warm = true)
                haptics.pulse(30, 0.35f)
            }
            else -> {}
        }
    }

    private fun startLoop(sfx: Sfx, volume: Float) {
        stopLoop()
        loopStream = sounds.play(sfx, volume, 1f, loop = true)
        loopFast = false
    }

    private fun stopLoop() {
        sounds.stop(loopStream)
        loopStream = 0
        loopFast = false
    }

    private fun hammer(x: Float, y: Float) {
        val c = damageCanvas ?: return
        val r = rng.range(70f, 120f) * dp
        painter.crack(c, CrackGenerator.generate(x, y, r, rng))
        painter.dent(c, x, y, rng.range(9f, 13f) * dp)
        repeat(12) {
            val a = rng.nextFloat() * Geo.TAU
            val s = rng.range(30f, 160f) * dp
            particles.spawn(PKind.DUST, x, y, cos(a) * s, sin(a) * s, rng.range(0.4f, 0.8f), rng.range(5f, 10f) * dp)
        }
        repeat(7) {
            val a = rng.nextFloat() * Geo.TAU
            val s = rng.range(120f, 380f) * dp
            particles.spawn(
                PKind.SHARD, x, y, cos(a) * s, sin(a) * s - 200f * dp, rng.range(0.6f, 1.1f), rng.range(2f, 4.5f) * dp,
                rot = rng.range(0f, 360f), spin = rng.range(-720f, 720f), variant = rng.nextInt(3),
            )
        }
        sounds.play(Sfx.HAMMER, 1f, rng.range(0.9f, 1.1f))
        haptics.pulse(55, 1f, force = true)
        shake(110f, 3f * dp)
        hit(x, y)
    }

    private fun shoot() {
        val c = damageCanvas ?: return
        val sx = fingerX + rng.gauss() * 7f * dp
        val sy = fingerY + rng.gauss() * 7f * dp
        val holeR = rng.range(3.8f, 5f) * dp
        painter.bulletHole(
            c, sx, sy, holeR,
            CrackGenerator.generate(sx, sy, rng.range(12f, 26f) * dp, rng, spokes = 4 + rng.nextInt(3), withRings = false),
        )
        particles.spawn(PKind.FLASH, sx, sy, 0f, 0f, 0.07f, rng.range(18f, 28f) * dp)
        val side = if (rng.nextBoolean()) 1f else -1f
        particles.spawn(
            PKind.SHELL, sx + side * 8f * dp, sy,
            side * rng.range(80f, 240f) * dp, -rng.range(260f, 460f) * dp, 2.6f, rng.range(3f, 3.8f) * dp,
            rot = rng.range(0f, 360f), spin = rng.range(-900f, 900f),
        )
        repeat(3) {
            particles.spawn(PKind.DUST, sx, sy, rng.gauss() * 60f * dp, rng.gauss() * 60f * dp, 0.4f, rng.range(3f, 6f) * dp)
        }
        sounds.play(Sfx.GUNSHOT, 0.85f, rng.range(0.93f, 1.08f))
        haptics.pulse(22, 0.75f, force = true)
        shake(50f, 1.6f * dp)
        hit(sx, sy)
    }

    private fun flame(x: Float, y: Float, now: Long) {
        repeat(4) {
            particles.spawn(
                PKind.FLAME, x + rng.gauss() * 4f * dp, y + rng.gauss() * 4f * dp,
                rng.gauss() * 45f * dp, -rng.range(60f, 170f) * dp, rng.range(0.45f, 0.85f), rng.range(13f, 22f) * dp,
            )
        }
        if (rng.chance(0.25f)) particles.spawn(PKind.SMOKE, x, y - 20f * dp, rng.gauss() * 20f * dp, -rng.range(30f, 70f) * dp, 1.3f, rng.range(14f, 20f) * dp)
        if (rng.chance(0.3f)) sparks(x, y, 1, 160f, warm = true)
        damageCanvas?.let { painter.scorch(it, x, y, rng.range(16f, 26f) * dp, 0.09f) }
        haptics.pulse(30, 0.22f)
        streamHit(now, x, y)
    }

    private fun placeBomb(x: Float, y: Float) {
        if (bombs.size >= Limits.MAX_BOMBS) {
            sounds.play(Sfx.CLICK, 0.4f, 0.7f)
            return
        }
        val fuse = Limits.BOMB_FUSE_MS.toFloat()
        bombs += Bomb(x, y, fuse, fuse)
        sounds.play(Sfx.TICK, 0.6f)
        haptics.pulse(15, 0.4f, force = true)
    }

    private fun explode(x: Float, y: Float) {
        val c = damageCanvas
        if (c != null) {
            painter.scorch(c, x, y, rng.range(85f, 105f) * dp, 0.9f)
            painter.crack(c, CrackGenerator.generate(x, y, rng.range(130f, 170f) * dp, rng, spokes = 9 + rng.nextInt(4)), 1.2f)
            painter.dent(c, x, y, 24f * dp, 1.6f)
        }
        repeat(36) {
            val a = rng.nextFloat() * Geo.TAU
            val s = rng.range(300f, 950f) * dp
            particles.spawn(
                PKind.DEBRIS, x, y, cos(a) * s, sin(a) * s - 250f * dp, rng.range(1f, 1.8f), rng.range(2.5f, 7f) * dp,
                rot = rng.range(0f, 360f), spin = rng.range(-800f, 800f), variant = rng.nextInt(3),
            )
        }
        sparks(x, y, 28, 700f, warm = true)
        repeat(14) {
            val a = rng.nextFloat() * Geo.TAU
            val s = rng.range(20f, 120f) * dp
            particles.spawn(PKind.SMOKE, x, y, cos(a) * s, sin(a) * s, rng.range(1.2f, 2f), rng.range(22f, 38f) * dp)
        }
        repeat(10) {
            val a = rng.nextFloat() * Geo.TAU
            val s = rng.range(60f, 260f) * dp
            particles.spawn(PKind.FLAME, x, y, cos(a) * s, sin(a) * s, rng.range(0.35f, 0.6f), rng.range(26f, 40f) * dp)
        }
        particles.spawn(PKind.FLASH, x, y, 0f, 0f, 0.16f, 130f * dp)
        shockwaves += Shockwave(x, y, 240f * dp)
        flashAlpha = max(flashAlpha, 0.5f)
        shake(450f, 12f * dp)
        sounds.play(Sfx.EXPLOSION, 1f, rng.range(0.92f, 1.06f))
        haptics.boom()
        hit(x, y)
        // Chain reaction: nearby bombs go off almost at once.
        for (b in bombs) {
            if (Geo.dist(x, y, b.x, b.y) < 130f * dp && b.fuseMs > 140f) {
                b.fuseMs = 140f
                b.nextTickMs = 0f
            }
        }
    }

    private fun lightning(x: Float, y: Float) {
        val sx = (x + rng.range(-140f, 140f) * dp).coerceIn(0f, width.toFloat())
        val sy = -20f * dp
        val bolt = LightningGenerator.generate(sx, sy, x, y, rng)
        bolts += LiveBolt(bolt.main, bolt.branches, BOLT_MS, BOLT_MS)
        damageCanvas?.let { c ->
            painter.boltStreak(c, bolt.main)
            painter.scorch(c, x, y, rng.range(28f, 38f) * dp, 0.75f)
            painter.crack(c, CrackGenerator.generate(x, y, rng.range(40f, 60f) * dp, rng, spokes = 6, withRings = false))
        }
        sparks(x, y, 22, 500f, warm = false)
        repeat(6) {
            particles.spawn(PKind.SMOKE, x, y, rng.gauss() * 40f * dp, -rng.range(20f, 80f) * dp, 1.4f, rng.range(14f, 24f) * dp)
        }
        particles.spawn(PKind.FLASH, x, y, 0f, 0f, 0.12f, 70f * dp)
        flashAlpha = max(flashAlpha, 0.7f)
        shake(160f, 5f * dp)
        sounds.play(Sfx.THUNDER, 1f, rng.range(0.9f, 1.12f))
        haptics.pulse(140, 1f, force = true)
        hit(x, y)
    }

    private fun laserSegment(x0: Float, y0: Float, x1: Float, y1: Float) {
        val c = damageCanvas ?: return
        painter.slag(c, x0, y0, x1, y1, 3.6f * dp)
        hotLines += HotLine(x0, y0, x1, y1)
        if (hotLines.size > 400) hotLines.removeAt(0)
        sparks(x1, y1, 2, 220f, warm = true)
        haptics.pulse(12, 0.3f)
        streamHit(SystemClock.uptimeMillis(), x1, y1)
    }

    private fun sawSegment(x0: Float, y0: Float, x1: Float, y1: Float) {
        if (Geo.dist(x0, y0, x1, y1) < 2.5f * dp) return
        damageCanvas?.let { painter.sawCut(it, Shapes.sawCut(x0, y0, x1, y1, 5f * dp, 4.5f * dp, rng), 4.2f * dp) }
        // sparks fly backwards from the cut direction
        val back = Geo.angle(x1, y1, x0, y0)
        repeat(4) {
            val a = back + rng.range(-0.7f, 0.7f)
            val s = rng.range(250f, 650f) * dp
            particles.spawn(PKind.SPARK, x1, y1, cos(a) * s, sin(a) * s - 80f * dp, rng.range(0.25f, 0.5f), rng.range(1.2f, 2.2f) * dp, variant = rng.nextInt(2))
        }
        if (rng.chance(0.3f)) {
            particles.spawn(
                PKind.SHARD, x1, y1, cos(back) * 200f * dp, -rng.range(100f, 260f) * dp, 0.8f, rng.range(1.5f, 3f) * dp,
                rot = rng.range(0f, 360f), spin = rng.range(-900f, 900f),
            )
        }
        if (!loopFast) {
            sounds.setRate(loopStream, 1.3f)
            loopFast = true
        }
        haptics.pulse(35, 0.85f)
        streamHit(SystemClock.uptimeMillis(), x1, y1)
    }

    private fun termitesTap(x: Float, y: Float) {
        val idx = TermiteBrain.hitTest(termites, x, y, 22f * dp)
        if (idx >= 0) {
            val t = termites.removeAt(idx)
            damageCanvas?.let { painter.splat(it, Shapes.splat(t.x, t.y, rng.range(7f, 10f) * dp, rng)) }
            repeat(6) {
                val a = rng.nextFloat() * Geo.TAU
                particles.spawn(PKind.DEBRIS, t.x, t.y, cos(a) * 90f * dp, sin(a) * 90f * dp - 60f * dp, 0.5f, 1.5f * dp, variant = rng.nextInt(3))
            }
            sounds.play(Sfx.SQUISH, 0.9f, rng.range(0.9f, 1.15f))
            haptics.pulse(40, 0.9f, force = true)
            hit(t.x, t.y)
            return
        }
        val room = Limits.MAX_TERMITES - termites.size
        if (room <= 0) {
            sounds.play(Sfx.CLICK, 0.4f, 0.7f)
            return
        }
        termites += TermiteBrain.spawnSwarm(x, y, min(room, Limits.TERMITES_PER_TAP), dp, rng)
        damageCanvas?.let { painter.bite(it, Shapes.bite(x, y, 7f * dp, rng)) }
        sounds.play(Sfx.SWARM, 0.8f)
        haptics.pulse(20, 0.4f, force = true)
        hit(x, y)
    }

    private fun sparks(x: Float, y: Float, n: Int, speedDp: Float, warm: Boolean) {
        repeat(n) {
            val a = rng.nextFloat() * Geo.TAU
            val s = rng.range(0.3f, 1f) * speedDp * dp
            particles.spawn(
                PKind.SPARK, x, y, cos(a) * s, sin(a) * s - 60f * dp, rng.range(0.2f, 0.5f), rng.range(1.2f, 2.2f) * dp,
                variant = if (warm) rng.nextInt(2) else 0,
            )
        }
    }

    private fun shake(ms: Float, amp: Float) {
        shakeAmp = if (shakeMs > 0f) max(shakeAmp, amp) else amp
        shakeMs = max(shakeMs, ms)
    }

    // ---- scoring -----------------------------------------------------------------------------

    /** Continuous weapons count one hit per 150 ms of use. */
    private fun streamHit(now: Long, x: Float, y: Float) {
        if (now - lastStreamHitMs >= 150) {
            lastStreamHitMs = now
            hit(x, y)
        }
    }

    private fun hit(x: Float, y: Float) {
        val n = combo.hit(SystemClock.uptimeMillis())
        if (n >= 3) {
            val py = (y - 48f * dp).coerceAtLeast(insetTop + 40f * dp)
            comboPopup = ComboPopup("x$n", x.coerceIn(40f * dp, width - 40f * dp), py)
        }
        pendingHits++
        if (pendingHits >= 40) flushHits()
    }

    fun flushHits() {
        prefs.addHits(pendingHits)
        pendingHits = 0
    }

    private fun clean() {
        stopLoop()
        particles.clear()
        bombs.clear()
        termites.clear()
        bolts.clear()
        hotLines.clear()
        shockwaves.clear()
        comboPopup = null
        combo.reset()
        flashAlpha = 0f
        shakeMs = 0f
        cleanFadeMs = CLEAN_MS
        sounds.play(Sfx.WHOOSH, 0.8f)
        haptics.pulse(25, 0.4f, force = true)
        kick()
    }

    /** Sound/vibration switches changed in the app while running. */
    fun applySettings() {
        sounds.enabled = prefs.soundOn
        haptics.enabled = prefs.vibrationOn
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stopLoop()
        haptics.cancel()
        flushHits()
        damage?.recycle()
        damage = null
        damageCanvas = null
        particles.clear()
    }

    private companion object {
        const val CLEAN_MS = 420f
        const val LASER_COOL_MS = 1300f
        const val SHOCK_MS = 450f
        const val BOLT_MS = 280f
        const val COMBO_MS = 750f
    }
}
