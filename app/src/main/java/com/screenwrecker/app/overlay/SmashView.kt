package com.screenwrecker.app.overlay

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
import com.screenwrecker.app.audio.SoundBank
import com.screenwrecker.app.core.FireGate
import com.screenwrecker.app.core.FireMode
import com.screenwrecker.app.core.Limits
import com.screenwrecker.app.core.WeaponId
import com.screenwrecker.app.core.audio.SoundSynth.Sfx
import com.screenwrecker.app.core.geometry.CrackGenerator
import com.screenwrecker.app.core.geometry.Geo
import com.screenwrecker.app.core.geometry.LightningGenerator
import com.screenwrecker.app.core.geometry.Shapes
import com.screenwrecker.app.core.geometry.chance
import com.screenwrecker.app.core.geometry.gauss
import com.screenwrecker.app.core.geometry.range
import com.screenwrecker.app.core.sim.AcidDrop
import com.screenwrecker.app.core.sim.AcidFlow
import com.screenwrecker.app.core.sim.Bird
import com.screenwrecker.app.core.sim.BirdBrain
import com.screenwrecker.app.core.sim.BirdEvent
import com.screenwrecker.app.core.sim.BirdState
import com.screenwrecker.app.core.sim.DropPhysics
import com.screenwrecker.app.core.sim.FireField
import com.screenwrecker.app.core.sim.HeldFacing
import com.screenwrecker.app.core.sim.PKind
import com.screenwrecker.app.core.sim.ParticleSystem
import com.screenwrecker.app.core.sim.Termite
import com.screenwrecker.app.core.sim.TermiteBrain
import com.screenwrecker.app.core.sim.TermiteEvent
import com.screenwrecker.app.core.sim.Vortex
import com.screenwrecker.app.core.sim.VortexPhysics
import com.screenwrecker.app.haptics.Haptics
import com.screenwrecker.app.settings.WreckPrefs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * The full-screen smash layer (spec 001). Owns:
 *  - a damage bitmap where permanent marks are baked once (history never redraws),
 *  - live particles / bombs / termites / bolts drawn on top each frame,
 *  - the weapon in the hand (spec 003: hammer swing, held tools, storm cloud),
 *  - the weapon bar, drawn last so it is always visible.
 * It can be hidden (spec 003 US1): time stops and nothing is drawn until it is shown again.
 * The render loop only runs while something is alive (constitution principle IV).
 */
@SuppressLint("ViewConstructor")
class SmashView(
    context: Context,
    private val prefs: WreckPrefs,
    private val sounds: SoundBank,
    private val haptics: Haptics,
    private val onExit: () -> Unit,
    private val onHide: () -> Unit,
) : View(context), FireField.Listener {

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
    private val swings = ArrayList<Swing>()
    private val clouds = ArrayList<Cloud>()
    private val rockets = ArrayList<Flyer>()
    private val meteors = ArrayList<Flyer>()
    private val glows = ArrayList<Glow>()
    private val paintballs = ArrayList<PaintShot>()

    // spec 007: spreading fire, birds, monster bites, acid drops and the black hole
    private var fire: FireField? = null
    private var fireStream = 0
    private var fireVol = 0f
    private val birds = ArrayList<Bird>()
    private val chomps = ArrayList<Chomp>()
    private val acidDrops = ArrayList<AcidDrop>()
    private var vortex: Vortex? = null
    private val creatures = CreatureArt(dp)
    private val pullOut = FloatArray(2)

    /** Held tools: false = pointing up-left with the body to the right of the finger (spec 005 US6). */
    private var faceRight = false

    /** Termites: a held finger keeps hatching more only when the touch started a swarm. */
    private var hatching = false
    private var downMs = 0L

    /** Paint blaster: index of the last colour shot (spec 007 US3 picks a new random one per shot). */
    private var paintIdx = 0

    /** Claw: last point a scratch was cut to, so gouges are drawn in even steps. */
    private var clawX = 0f
    private var clawY = 0f

    /** Held-tool state: fades out after the finger lifts, recoils on each shot. */
    private var heldAlpha = 0f
    private var heldWeapon: WeaponId? = null
    private var heldX = 0f
    private var heldY = 0f
    private var recoilMs = 0f
    private var recoilDp = 6f
    private var hidden = false

    /** Spec 006: gatling barrel spin, in turns, and how fast it is spinning (0..1). */
    private var spinPhase = 0f
    private var spinSpeed = 0f

    private var flashAlpha = 0f
    private val flashPaint = Paint().apply { color = Color.WHITE }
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
        // Spec 006: spent shells bounce silently for every gun, the shotgun included.
        particles.onShellBounce = null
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
        stopCrackle()
        fire = FireField(w.toFloat(), h.toFloat(), FIRE_CELL * dp)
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
            hotLines.isNotEmpty() || shockwaves.isNotEmpty() || flashAlpha > 0f ||
            cleanFadeMs >= 0f || swings.isNotEmpty() || clouds.isNotEmpty() || heldAlpha > 0f || recoilMs > 0f || spinSpeed > 0f ||
            rockets.isNotEmpty() || meteors.isNotEmpty() || glows.isNotEmpty() || paintballs.isNotEmpty() ||
            fire?.isEmpty == false || birds.isNotEmpty() || chomps.isNotEmpty() || acidDrops.isNotEmpty() || vortex != null

    override fun onDraw(canvas: Canvas) {
        if (hidden) {
            lastFrameMs = 0L
            return
        }
        val now = SystemClock.uptimeMillis()
        val dtMs = if (lastFrameMs == 0L) 16f else min((now - lastFrameMs).toFloat(), 50f)
        lastFrameMs = now
        step(now, dtMs)

        canvas.save()
        damage?.let { bmp ->
            damagePaint.alpha = if (cleanFadeMs >= 0f) (cleanFadeMs / CLEAN_MS * 255).toInt().coerceIn(0, 255) else 255
            canvas.drawBitmap(bmp, 0f, 0f, damagePaint)
        }
        for (h in hotLines) fx.drawHotLine(canvas, h, LASER_COOL_MS)
        for (g in glows) fx.drawGlow(canvas, g)
        fire?.let { fx.drawFire(canvas, it, now) }
        for (d in acidDrops) fx.drawAcidDrop(canvas, d)
        for (t in termites) fx.drawTermite(canvas, t)
        for (b in bombs) fx.drawBomb(canvas, b, now)
        fx.drawParticles(canvas, particles.items)
        vortex?.let { fx.drawVortex(canvas, it) }
        for (b in birds) creatures.drawBird(canvas, b)
        for (s in shockwaves) fx.drawShockwave(canvas, s, SHOCK_MS)
        for (ch in chomps) creatures.drawJaws(canvas, ch)
        for (b in bolts) fx.drawBolt(canvas, b)
        for (r in rockets) fx.drawRocket(canvas, r, now)
        for (m in meteors) fx.drawMeteor(canvas, m, now)
        val firing = fingerDown && owner == Owner.SMASH
        if (weapon == WeaponId.FREEZE && firing) {
            val (nx, ny) = nozzle(WeaponId.FREEZE)
            fx.drawFreezeBeam(canvas, nx, ny, fingerX, fingerY, now)
        }
        if (weapon == WeaponId.LASER && firing) {
            val (nx, ny) = nozzle(WeaponId.LASER)
            fx.drawBeam(canvas, nx, ny, fingerX, fingerY, now)
            fx.drawLaserTip(canvas, fingerX, fingerY, now)
        }
        if (weapon == WeaponId.WATER_GUN && firing) {
            val (nx, ny) = nozzle(WeaponId.WATER_GUN)
            fx.drawWaterJet(canvas, nx, ny, fingerX, fingerY, now)
        }
        canvas.restore()
        for (cl in clouds) drawStorm(canvas, cl)
        drawHeld(canvas)
        for (pb in paintballs) {
            val t = (pb.ageMs / PAINTBALL_MS).coerceIn(0f, 1f)
            val e = 1f - (1f - t) * (1f - t)
            val arc = sin(t * Math.PI.toFloat()) * 10f * dp
            fx.drawPaintball(canvas, pb.sx + (pb.tx - pb.sx) * e, pb.sy + (pb.ty - pb.sy) * e - arc, (5.5f + 2.5f * t) * dp, pb.color)
        }
        for (sw in swings) drawSwing(canvas, sw)

        if (flashAlpha > 0f) {
            flashPaint.alpha = (flashAlpha.coerceIn(0f, 1f) * 255).toInt()
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), flashPaint)
        }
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
            val impact = DropPhysics.step(b.drop, dtMs / 1000f, dp)
            if (impact > 0f) bombLanded(b, impact)
            b.fuseMs -= dtMs
            if (b.fuseMs <= b.nextTickMs) {
                sounds.play(Sfx.TICK, 0.5f, 1f + (1f - b.fuseMs / b.totalMs) * 0.4f)
                b.nextTickMs = b.fuseMs - (90f + b.fuseMs * 0.22f)
            }
            if (rng.chance(0.5f)) {
                val r = 15f * dp
                val frac = (b.fuseMs / b.totalMs).coerceIn(0f, 1f)
                particles.spawn(
                    PKind.SPARK, b.x + 12f * dp * frac, b.y - b.drop.heightPx - r * 1.15f - 14f * dp * frac,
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
                TermiteEvent.NONE -> {}
            }
            i--
        }

        stepFire(dtMs)
        stepBirds(dtMs)
        stepChomps(dtMs)
        stepAcid(dtMs)
        stepVortex(dtMs)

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
        i = swings.size - 1
        while (i >= 0) {
            val sw = swings[i]
            val before = sw.ageMs
            sw.ageMs += dtMs
            if (before < SWING_IMPACT_MS && sw.ageMs >= SWING_IMPACT_MS) hammer(sw.x, sw.y)
            if (sw.ageMs >= SWING_MS) swings.removeAt(i)
            i--
        }
        i = clouds.size - 1
        while (i >= 0) {
            val cl = clouds[i]
            cl.ageMs += dtMs
            if (!cl.struck && cl.ageMs >= Limits.LIGHTNING_DELAY_MS) strike(cl)
            if (cl.ageMs >= Limits.LIGHTNING_DELAY_MS + CLOUD_AFTER_MS) clouds.removeAt(i)
            i--
        }
        i = paintballs.size - 1
        while (i >= 0) {
            val pb = paintballs[i]
            pb.ageMs += dtMs
            if (pb.ageMs >= PAINTBALL_MS) {
                paintballs.removeAt(i)
                paintSplat(pb.tx, pb.ty, pb.color)
            }
            i--
        }
        stepFlyers(dtMs)
        i = glows.size - 1
        while (i >= 0) {
            glows[i].ageMs += dtMs
            if (glows[i].ageMs >= glows[i].lifeMs) glows.removeAt(i)
            i--
        }
        if (recoilMs > 0f) recoilMs = max(0f, recoilMs - dtMs)
        // spin up quickly while the gatling fires, spin down slowly after
        val firingGatling = fingerDown && owner == Owner.SMASH && weapon == WeaponId.MACHINE_GUN
        spinSpeed = if (firingGatling) min(1f, spinSpeed + dtMs / 180f) else max(0f, spinSpeed - dtMs / 700f)
        spinPhase = (spinPhase + spinSpeed * dtMs / SPIN_TURN_MS) % 1f
        val holding = fingerDown && owner == Owner.SMASH && weapon in HELD
        if (holding) {
            updateFacing(weapon, fingerX)
            heldWeapon = weapon
            heldX = fingerX
            heldY = fingerY
            heldAlpha = 1f
        } else if (heldAlpha > 0f) {
            heldAlpha = max(0f, heldAlpha - dtMs / HELD_FADE_MS)
        }
        if (flashAlpha > 0f) flashAlpha = max(0f, flashAlpha - dtMs / 220f)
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
            MotionEvent.ACTION_MOVE -> if (owner == Owner.BAR) {
                if (bar.drag(e.x)) invalidate()
            } else if (owner == Owner.SMASH) {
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
            WeaponBar.Action.HIDE -> {
                sounds.play(Sfx.CLICK, 0.5f)
                haptics.pulse(10, 0.3f, force = true)
                onHide()
            }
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
        downMs = now
        if (weapon in HELD) updateFacing(weapon, x)
        when (weapon) {
            WeaponId.HAMMER -> swingHammer(x, y)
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
            WeaponId.TERMITES -> {
                gates[WeaponId.TERMITES]?.tryFire(now)
                hatching = termitesTap(x, y)
            }
            WeaponId.WATER_GUN -> {
                startLoop(Sfx.WATER_LOOP, 0.7f)
                holdFire(now)
            }
            WeaponId.SHOTGUN -> shotgun(x, y)
            WeaponId.ROCKET -> launchRocket(x, y)
            WeaponId.METEOR -> dropMeteor(x, y)
            WeaponId.CLAW -> {
                clawX = x
                clawY = y
                sounds.play(Sfx.GROWL, 0.55f, rng.range(0.9f, 1.1f), minGapMs = 1500)
                haptics.pulse(20, 0.4f, force = true)
            }
            WeaponId.FREEZE -> {
                startLoop(Sfx.FREEZE_LOOP, 0.6f)
                holdFire(now)
            }
            WeaponId.PAINT -> holdFire(now)
            WeaponId.MONSTER -> summonMonster(x, y)
            WeaponId.ACID -> {
                startLoop(Sfx.ACID_LOOP, 0.5f)
                holdFire(now)
            }
            WeaponId.BLACK_HOLE -> {
                startLoop(Sfx.VORTEX_LOOP, 0.6f)
                vortex = Vortex(x, y)
                haptics.pulse(30, 0.4f, force = true)
            }
            WeaponId.BIRDS -> releaseBirds(x, y)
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
                    val px = x0 + (x1 - x0) * t
                    val py = y0 + (y1 - y0) * t
                    painter.scorch(c, px, py, rng.range(14f, 22f) * dp, 0.07f)
                    igniteAt(px, py, 14f * dp, 1f)
                }
            }
            WeaponId.LASER -> laserSegment(x0, y0, x1, y1)
            WeaponId.CHAINSAW -> sawSegment(x0, y0, x1, y1)
            WeaponId.WATER_GUN -> {
                val c = damageCanvas ?: return
                val d = Geo.dist(x0, y0, x1, y1)
                val steps = max(1, (d / (8f * dp)).toInt())
                for (k in 1..steps) {
                    val t = k.toFloat() / steps
                    painter.wash(c, x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, WATER_R * dp, 0.3f)
                    extinguishAt(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, WATER_R * 1.4f * dp)
                }
                killTermitesOnSegment(x0, y0, x1, y1, WATER_R * dp, burnt = false)
            }
            WeaponId.CLAW -> clawTo(x1, y1)
            WeaponId.BLACK_HOLE -> vortex?.let {
                it.x = x1
                it.y = y1
            }
            WeaponId.FREEZE -> {
                val c = damageCanvas ?: return
                val d = Geo.dist(x0, y0, x1, y1)
                val steps = (d / (12f * dp)).toInt()
                for (k in 1..steps) {
                    val t = k.toFloat() / steps
                    val fx0 = x0 + (x1 - x0) * t
                    val fy0 = y0 + (y1 - y0) * t
                    val r = rng.range(16f, 24f) * dp
                    painter.frost(c, fx0, fy0, r, 0.1f, if (rng.chance(0.2f)) crystals(fx0, fy0, r) else NO_LINES)
                }
                killTermitesOnSegment(x0, y0, x1, y1, 22f * dp, burnt = false, frozen = true)
            }
            else -> {}
        }
    }

    private fun weaponUp() {
        stopLoop()
        if (weapon == WeaponId.BLACK_HOLE) collapseVortex()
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
            WeaponId.WATER_GUN -> water(fingerX, fingerY, now)
            WeaponId.FREEZE -> freeze(fingerX, fingerY, now)
            WeaponId.PAINT -> firePaintball(fingerX, fingerY, now)
            WeaponId.ACID -> acid(fingerX, fingerY, now)
            WeaponId.BLACK_HOLE -> vortex?.let { if (rng.chance(0.12f)) haptics.pulse(25, 0.2f + 0.5f * it.strength) }
            WeaponId.TERMITES -> if (hatching && now - downMs > HATCH_AFTER_MS) hatchOne(fingerX, fingerY)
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
        shockwaves += Shockwave(x, y, 46f * dp)
        particles.spawn(PKind.FLASH, x, y, 0f, 0f, 0.07f, 26f * dp, rot = rng.range(0f, 90f))
        sounds.play(Sfx.HAMMER, 1f, rng.range(0.9f, 1.1f))
        haptics.pulse(55, 1f, force = true)
        killTermitesNear(x, y, 60f * dp, burnt = false)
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
        particles.spawn(PKind.FLASH, sx, sy, 0f, 0f, 0.07f, rng.range(18f, 28f) * dp, rot = rng.range(0f, 90f))
        val side = if (rng.nextBoolean()) 1f else -1f
        particles.spawn(
            PKind.SHELL, sx + side * 8f * dp, sy,
            side * rng.range(80f, 240f) * dp, -rng.range(260f, 460f) * dp, 2.6f, rng.range(3f, 3.8f) * dp,
            rot = rng.range(0f, 360f), spin = rng.range(-900f, 900f),
        )
        repeat(3) {
            particles.spawn(PKind.DUST, sx, sy, rng.gauss() * 60f * dp, rng.gauss() * 60f * dp, 0.4f, rng.range(3f, 6f) * dp)
        }
        val (mx, my) = nozzle(WeaponId.MACHINE_GUN)
        particles.spawn(PKind.FLASH, mx, my, 0f, 0f, 0.06f, rng.range(14f, 20f) * dp, rot = rng.range(0f, 90f))
        recoilMs = RECOIL_MS
        recoilDp = 6f
        sounds.play(Sfx.GUNSHOT, 0.85f, rng.range(0.93f, 1.08f))
        haptics.pulse(22, 0.75f, force = true)
        killTermitesNear(sx, sy, 14f * dp, burnt = false)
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
        // flame stream from the nozzle to the finger
        val (nx, ny) = nozzle(WeaponId.FLAMETHROWER)
        repeat(2) {
            val f = rng.range(0f, 0.8f)
            particles.spawn(
                PKind.FLAME, nx + (x - nx) * f, ny + (y - ny) * f,
                (x - nx) * 2.2f + rng.gauss() * 20f * dp, (y - ny) * 2.2f + rng.gauss() * 20f * dp,
                rng.range(0.18f, 0.3f), rng.range(8f, 13f) * dp,
            )
        }
        damageCanvas?.let { painter.scorch(it, x, y, rng.range(16f, 26f) * dp, 0.09f) }
        // spec 007 US4: where the flame touches, the glass catches fire and it spreads by itself
        igniteAt(x, y, 18f * dp, 1f)
        haptics.pulse(30, 0.22f)
        killTermitesNear(x, y, 22f * dp, burnt = true)
        streamHit(now, x, y)
    }

    private fun placeBomb(x: Float, y: Float) {
        if (bombs.size >= Limits.MAX_BOMBS) {
            sounds.play(Sfx.CLICK, 0.4f, 0.7f)
            return
        }
        val fuse = Limits.BOMB_FUSE_MS.toFloat()
        // Spec 005: dropped from above, it bounces before it rests at the tap point.
        bombs += Bomb(x, y, fuse, fuse, dropHeightPx = Limits.BOMB_DROP_DP * dp)
        sounds.play(Sfx.WHOOSH, 0.25f, 1.3f, minGapMs = 60)
        haptics.pulse(10, 0.25f, force = true)
    }

    /** A dropped bomb hits the glass: thud, a puff of dust, and a chip on the first landing. */
    private fun bombLanded(b: Bomb, impactDp: Float) {
        val k = (impactDp / 850f).coerceIn(0.15f, 1f)
        sounds.play(Sfx.THUD, 0.35f + 0.6f * k, rng.range(0.92f, 1.08f))
        haptics.pulse((15 + 30 * k).toLong(), 0.3f + 0.6f * k, force = true)
        val r = 15f * dp
        repeat((3 + 6 * k).toInt()) {
            val side = if (rng.nextBoolean()) 1f else -1f
            particles.spawn(
                PKind.DUST, b.x + side * r * 0.6f, b.y + r * 0.9f,
                side * rng.range(40f, 140f) * dp * k, -rng.range(10f, 60f) * dp * k, 0.45f, rng.range(4f, 8f) * dp,
            )
        }
        if (b.drop.bounces == 1) {
            damageCanvas?.let {
                painter.crack(it, CrackGenerator.generate(b.x, b.y + r * 0.9f, rng.range(22f, 32f) * dp, rng, spokes = 5, withRings = false), 0.7f)
            }
            killTermitesNear(b.x, b.y, 20f * dp, burnt = false)
            hit(b.x, b.y)
        }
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
        particles.spawn(PKind.FLASH, x, y, 0f, 0f, 0.16f, 130f * dp, rot = rng.range(0f, 90f))
        shockwaves += Shockwave(x, y, 240f * dp)
        flashAlpha = max(flashAlpha, 0.5f)
        sounds.play(Sfx.EXPLOSION, 1f, rng.range(0.92f, 1.06f))
        haptics.boom()
        killTermitesNear(x, y, 120f * dp, burnt = true)
        igniteAt(x, y, 50f * dp, 0.6f)
        BirdBrain.scare(birds, x, y, 300f * dp)
        hit(x, y)
        // Chain reaction: nearby bombs go off almost at once.
        chainBombs(x, y, 130f * dp)
    }

    /** Spec 005: a tap gathers a dark storm cloud; the bolt strikes after [Limits.LIGHTNING_DELAY_MS]. */
    private fun lightning(x: Float, y: Float) {
        val cx = (x + rng.range(-60f, 60f) * dp).coerceIn(70f * dp, width - 70f * dp)
        val cy = min(insetTop + 54f * dp, y - 40f * dp).coerceAtLeast(20f * dp)
        clouds += Cloud(cx, cy, x, y)
        if (clouds.size > MAX_CLOUDS) {
            val old = clouds.removeAt(0)
            if (!old.struck) strike(old)
        }
        sounds.play(Sfx.RUMBLE, 0.8f, rng.range(0.9f, 1.1f), minGapMs = 120)
        haptics.pulse(25, 0.25f, force = true)
    }

    private fun strike(cl: Cloud) {
        cl.struck = true
        val x = cl.tx
        val y = cl.ty
        val sx = cl.x + rng.range(-20f, 20f) * dp
        val sy = cl.y + 14f * dp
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
        sounds.play(Sfx.THUNDER, 1f, rng.range(0.9f, 1.12f))
        haptics.pulse(140, 1f, force = true)
        killTermitesNear(x, y, 45f * dp, burnt = true)
        igniteAt(x, y, 20f * dp, 0.8f)
        BirdBrain.scare(birds, x, y, 260f * dp)
        hit(x, y)
    }

    /** The storm cloud grows and darkens while it gathers, flickers inside, then fades after the strike. */
    private fun drawStorm(c: Canvas, cl: Cloud) {
        val d = Limits.LIGHTNING_DELAY_MS.toFloat()
        val t = cl.ageMs
        val grow = (t / 220f).coerceIn(0f, 1f)
        val ease = 1f - (1f - grow) * (1f - grow)
        val alpha = if (t <= d) ease else 1f - ((t - d) / CLOUD_AFTER_MS).coerceIn(0f, 1f)
        val k = 0.6f + 0.4f * ease
        c.save()
        c.scale(k, k, cl.x, cl.y)
        // a second, darker layer behind makes the cloud look heavier as it gathers
        WeaponArt.drawCloud(c, cl.x - 30f * dp, cl.y + 6f * dp, 120f * dp, alpha * 0.85f)
        WeaponArt.drawCloud(c, cl.x, cl.y, 150f * dp, alpha)
        c.restore()
        if (!cl.struck && t > 150f) {
            // flickers of light inside, faster as the strike nears
            val phase = (t / (90f - 40f * (t / d))).toInt()
            if ((phase * 7919 + cl.seed) % 3 == 0) {
                fx.drawCloudFlicker(c, cl.x + ((phase * 37 + cl.seed) % 60 - 30) * dp, cl.y + 4f * dp, 46f * dp, 0.55f)
            }
        }
    }

    private fun laserSegment(x0: Float, y0: Float, x1: Float, y1: Float) {
        val c = damageCanvas ?: return
        painter.slag(c, x0, y0, x1, y1, 3.6f * dp)
        hotLines += HotLine(x0, y0, x1, y1)
        if (hotLines.size > 400) hotLines.removeAt(0)
        sparks(x1, y1, 2, 220f, warm = true)
        haptics.pulse(12, 0.3f)
        killTermitesOnSegment(x0, y0, x1, y1, 10f * dp, burnt = true)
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
        killTermitesOnSegment(x0, y0, x1, y1, 10f * dp, burnt = false)
        streamHit(SystemClock.uptimeMillis(), x1, y1)
    }

    /** A tap squashes a termite, or hatches a swarm. Returns true when a swarm was hatched. */
    private fun termitesTap(x: Float, y: Float): Boolean {
        val idx = TermiteBrain.hitTest(termites, x, y, 22f * dp)
        if (idx >= 0) {
            val t = termites[idx]
            killTermite(idx, burnt = false)
            haptics.pulse(40, 0.9f, force = true)
            hit(t.x, t.y)
            return false
        }
        val room = Limits.MAX_TERMITES - termites.size
        if (room <= 0) {
            sounds.play(Sfx.CLICK, 0.4f, 0.7f)
            return false
        }
        termites += TermiteBrain.spawnSwarm(x, y, min(room, Limits.TERMITES_PER_TAP), dp, rng)
        damageCanvas?.let { painter.bite(it, Shapes.bite(x, y, 7f * dp, rng)) }
        sounds.play(Sfx.SWARM, 0.8f)
        haptics.pulse(20, 0.4f, force = true)
        hit(x, y)
        return true
    }

    /** Spec 005: holding the finger keeps hatching termites where it is, up to the limit. */
    private fun hatchOne(x: Float, y: Float) {
        if (termites.size >= Limits.MAX_TERMITES) return
        termites += TermiteBrain.spawnSwarm(x, y, 1, dp, rng)
        if (rng.chance(0.3f)) damageCanvas?.let { painter.bite(it, Shapes.bite(x, y, 4f * dp, rng)) }
        sounds.play(Sfx.CHEW, 0.35f, rng.range(1.1f, 1.4f), minGapMs = 140)
        haptics.pulse(8, 0.2f)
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

    // ---- spec 004: six new weapons -------------------------------------------------------------

    private fun shotgun(x: Float, y: Float) {
        val c = damageCanvas ?: return
        val spread = 36f * dp
        repeat(Limits.SHOTGUN_PELLETS) {
            val a = rng.nextFloat() * Geo.TAU
            val d = kotlin.math.sqrt(rng.nextFloat()) * spread
            val sx = x + cos(a) * d
            val sy = y + sin(a) * d
            painter.bulletHole(
                c, sx, sy, rng.range(2.6f, 3.5f) * dp,
                CrackGenerator.generate(sx, sy, rng.range(8f, 18f) * dp, rng, spokes = 3 + rng.nextInt(3), withRings = false),
            )
            particles.spawn(PKind.DUST, sx, sy, rng.gauss() * 50f * dp, rng.gauss() * 50f * dp, 0.4f, rng.range(3f, 6f) * dp)
            killTermitesNear(sx, sy, 14f * dp, burnt = false)
        }
        painter.crack(c, CrackGenerator.generate(x, y, rng.range(45f, 70f) * dp, rng, spokes = 6, withRings = false), 0.8f)
        repeat(5) {
            val a = rng.nextFloat() * Geo.TAU
            val s = rng.range(120f, 320f) * dp
            particles.spawn(
                PKind.SHARD, x, y, cos(a) * s, sin(a) * s - 160f * dp, rng.range(0.6f, 1f), rng.range(2f, 3.5f) * dp,
                rot = rng.range(0f, 360f), spin = rng.range(-720f, 720f), variant = rng.nextInt(3),
            )
        }
        particles.spawn(PKind.FLASH, x, y, 0f, 0f, 0.08f, 44f * dp, rot = rng.range(0f, 90f))
        val (mx, my) = nozzle(WeaponId.SHOTGUN)
        particles.spawn(PKind.FLASH, mx, my, 0f, 0f, 0.08f, 28f * dp, rot = rng.range(0f, 90f))
        repeat(3) {
            particles.spawn(PKind.SMOKE, mx, my, rng.gauss() * 30f * dp, -rng.range(20f, 60f) * dp, 0.9f, rng.range(8f, 14f) * dp)
        }
        recoilMs = RECOIL_MS * 2f
        recoilDp = 8f
        sounds.play(Sfx.SHOTGUN, 1f, rng.range(0.95f, 1.05f))
        haptics.pulse(60, 1f, force = true)
        hit(x, y)
        // pump and eject a red shell a moment later
        postDelayed({
            if (!hidden && isAttachedToWindow) {
                sounds.play(Sfx.PUMP, 0.6f, rng.range(0.95f, 1.05f))
                val side = if (faceRight) -1f else 1f
                particles.spawn(
                    PKind.SHELL, x + side * 20f * dp, y + 30f * dp,
                    side * rng.range(90f, 200f) * dp, -rng.range(320f, 480f) * dp, 2.6f, rng.range(4.5f, 5.2f) * dp,
                    rot = rng.range(0f, 360f), spin = rng.range(-700f, 700f), variant = 1,
                )
                kick()
            }
        }, PUMP_DELAY_MS)
    }

    private fun launchRocket(x: Float, y: Float) {
        if (rockets.size >= Limits.MAX_ROCKETS) {
            sounds.play(Sfx.CLICK, 0.4f, 0.7f)
            return
        }
        // Fired from the bottom corner on the far side, so the flight is long enough to see.
        val fromLeft = x > width / 2f
        val sx = if (fromLeft) -40f * dp else width + 40f * dp
        val sy = height - insetBottom - rng.range(20f, 80f) * dp
        val dur = (Geo.dist(sx, sy, x, y) / (ROCKET_SPEED * dp)).coerceIn(220f, 650f)
        rockets += Flyer(sx, sy, x, y, dur, 0f)
        sounds.play(Sfx.ROCKET, 0.9f, rng.range(0.95f, 1.08f))
        haptics.pulse(25, 0.5f, force = true)
    }

    private fun dropMeteor(x: Float, y: Float) {
        if (meteors.size >= Limits.MAX_METEORS) {
            sounds.play(Sfx.CLICK, 0.4f, 0.7f)
            return
        }
        // Falls at a slant from above the screen, coming in from the wider side.
        val dir = if (x < width / 2f) 1f else -1f
        val sy = -90f * dp
        val sx = x + dir * (y - sy) * 0.55f
        val dur = (Geo.dist(sx, sy, x, y) / (METEOR_SPEED * dp)).coerceIn(380f, 820f)
        meteors += Flyer(sx, sy, x, y, dur, rng.range(-300f, 300f))
        sounds.play(Sfx.METEOR, 0.9f, rng.range(0.92f, 1.08f))
    }

    private fun stepFlyers(dtMs: Float) {
        var i = rockets.size - 1
        while (i >= 0) {
            val r = rockets[i]
            r.ageMs += dtMs
            val x = r.x(true)
            val y = r.y(true)
            val a = Math.toRadians(r.heading.toDouble())
            val bx = x - cos(a).toFloat() * 46f * dp
            val by = y - sin(a).toFloat() * 46f * dp
            particles.spawn(PKind.SMOKE, bx, by, rng.gauss() * 25f * dp, rng.gauss() * 25f * dp, rng.range(0.8f, 1.3f), rng.range(9f, 14f) * dp)
            particles.spawn(PKind.FLAME, bx, by, -cos(a).toFloat() * 120f * dp, -sin(a).toFloat() * 120f * dp, 0.18f, rng.range(8f, 12f) * dp)
            if (r.ageMs >= r.durMs) {
                rockets.removeAt(i)
                rocketBlast(r.tx, r.ty)
            }
            i--
        }
        i = meteors.size - 1
        while (i >= 0) {
            val m = meteors[i]
            m.ageMs += dtMs
            val x = m.x(false)
            val y = m.y(false)
            repeat(3) {
                particles.spawn(
                    PKind.FLAME, x + rng.gauss() * 10f * dp, y + rng.gauss() * 10f * dp,
                    (m.sx - m.tx) / m.durMs * 300f + rng.gauss() * 30f * dp, (m.sy - m.ty) / m.durMs * 300f,
                    rng.range(0.25f, 0.45f), rng.range(14f, 24f) * dp,
                )
            }
            if (rng.chance(0.5f)) particles.spawn(PKind.SMOKE, x, y, rng.gauss() * 20f * dp, -rng.range(10f, 50f) * dp, 1.2f, rng.range(12f, 20f) * dp)
            if (rng.chance(0.4f)) sparks(x, y, 1, 200f, warm = true)
            if (m.ageMs >= m.durMs) {
                meteors.removeAt(i)
                meteorImpact(m.tx, m.ty)
            }
            i--
        }
    }

    private fun rocketBlast(x: Float, y: Float) {
        damageCanvas?.let { c ->
            painter.crack(c, CrackGenerator.generate(x, y, rng.range(90f, 120f) * dp, rng, spokes = 8 + rng.nextInt(3)), 1.1f)
            painter.crater(c, x, y, rng.range(18f, 22f) * dp, rng)
        }
        blastParticles(x, y, debris = 22, power = 0.75f)
        glows += Glow(x, y, 60f * dp, Color.rgb(255, 120, 40), 650f)
        shockwaves += Shockwave(x, y, 170f * dp)
        flashAlpha = max(flashAlpha, 0.3f)
        sounds.play(Sfx.EXPLOSION, 0.85f, rng.range(1.1f, 1.22f))
        haptics.boom()
        killTermitesNear(x, y, 100f * dp, burnt = true)
        igniteAt(x, y, 34f * dp, 0.6f)
        BirdBrain.scare(birds, x, y, 260f * dp)
        chainBombs(x, y, 110f * dp)
        hit(x, y)
    }

    private fun meteorImpact(x: Float, y: Float) {
        damageCanvas?.let { c ->
            painter.crack(c, CrackGenerator.generate(x, y, rng.range(150f, 190f) * dp, rng, spokes = 10 + rng.nextInt(3)), 1.3f)
            painter.crater(c, x, y, rng.range(30f, 36f) * dp, rng)
        }
        blastParticles(x, y, debris = 34, power = 1f)
        // hot molten rim that cools down
        glows += Glow(x, y, 80f * dp, Color.rgb(255, 110, 30), 1500f)
        glows += Glow(x, y, 40f * dp, Color.rgb(255, 230, 160), 500f)
        shockwaves += Shockwave(x, y, 260f * dp, Color.rgb(255, 210, 160))
        flashAlpha = max(flashAlpha, 0.45f)
        sounds.play(Sfx.EXPLOSION, 1f, rng.range(0.74f, 0.82f))
        haptics.boom()
        killTermitesNear(x, y, 110f * dp, burnt = true)
        igniteAt(x, y, 46f * dp, 0.7f)
        BirdBrain.scare(birds, x, y, 320f * dp)
        chainBombs(x, y, 140f * dp)
        hit(x, y)
    }

    private fun blastParticles(x: Float, y: Float, debris: Int, power: Float) {
        repeat(debris) {
            val a = rng.nextFloat() * Geo.TAU
            val s = rng.range(260f, 850f) * dp * power
            particles.spawn(
                PKind.DEBRIS, x, y, cos(a) * s, sin(a) * s - 250f * dp, rng.range(0.9f, 1.6f), rng.range(2.5f, 7f) * dp,
                rot = rng.range(0f, 360f), spin = rng.range(-800f, 800f), variant = rng.nextInt(3),
            )
        }
        sparks(x, y, (24 * power).toInt(), 650f * power, warm = true)
        repeat((12 * power).toInt()) {
            val a = rng.nextFloat() * Geo.TAU
            val s = rng.range(20f, 120f) * dp
            particles.spawn(PKind.SMOKE, x, y, cos(a) * s, sin(a) * s, rng.range(1.2f, 2f), rng.range(20f, 34f) * dp)
        }
        repeat((10 * power).toInt()) {
            val a = rng.nextFloat() * Geo.TAU
            val s = rng.range(60f, 240f) * dp
            particles.spawn(PKind.FLAME, x, y, cos(a) * s, sin(a) * s, rng.range(0.35f, 0.6f), rng.range(22f, 36f) * dp)
        }
        particles.spawn(PKind.FLASH, x, y, 0f, 0f, 0.15f, 110f * dp * power, rot = rng.range(0f, 90f))
    }

    /** Bombs near a blast go off almost at once. */
    private fun chainBombs(x: Float, y: Float, radius: Float) {
        for (b in bombs) {
            if (Geo.dist(x, y, b.x, b.y) < radius && b.fuseMs > 140f) {
                b.fuseMs = 140f
                b.nextTickMs = 0f
            }
        }
    }

    /** Cat paw: four parallel scratches along the drag, cut in even steps. */
    private fun clawTo(x: Float, y: Float) {
        val c = damageCanvas ?: return
        val d = Geo.dist(clawX, clawY, x, y)
        if (d < CLAW_STEP * dp) return
        val nx = -(y - clawY) / d
        val ny = (x - clawX) / d
        // spec 007 US2: a cat paw has four claws
        for (k in 0..3) {
            val off = (k - 1.5f) * CLAW_GAP * dp
            val w = (if (k == 1 || k == 2) 3.4f else 2.8f) * dp
            painter.gouge(c, clawX + nx * off, clawY + ny * off, x + nx * off, y + ny * off, w)
        }
        if (rng.chance(0.5f)) {
            particles.spawn(
                PKind.SHARD, x, y, rng.gauss() * 120f * dp, -rng.range(80f, 220f) * dp, 0.7f, rng.range(1.5f, 2.6f) * dp,
                rot = rng.range(0f, 360f), spin = rng.range(-900f, 900f),
            )
        }
        sounds.play(Sfx.CLAW, 0.6f, rng.range(0.9f, 1.15f), minGapMs = 120)
        haptics.pulse(15, 0.5f)
        killTermitesOnSegment(clawX, clawY, x, y, 18f * dp, burnt = false)
        streamHit(SystemClock.uptimeMillis(), x, y)
        clawX = x
        clawY = y
    }

    /** Freeze ray: frost spreads where it points, ice cools lasers, freezes bombs and bugs. */
    private fun freeze(x: Float, y: Float, now: Long) {
        val r = rng.range(20f, 30f) * dp
        val fx0 = x + rng.gauss() * 4f * dp
        val fy0 = y + rng.gauss() * 4f * dp
        damageCanvas?.let { painter.frost(it, fx0, fy0, r, 0.12f, if (rng.chance(0.3f)) crystals(fx0, fy0, r) else NO_LINES) }
        repeat(2) {
            val a = rng.nextFloat() * Geo.TAU
            val sp = rng.range(40f, 160f) * dp
            particles.spawn(
                PKind.ICE, x, y, cos(a) * sp, sin(a) * sp - 60f * dp, rng.range(0.3f, 0.6f), rng.range(1.2f, 2.2f) * dp,
                rot = rng.range(0f, 360f), spin = rng.range(-600f, 600f), variant = rng.nextInt(2),
            )
        }
        val cold = 26f * dp
        var i = hotLines.size - 1
        while (i >= 0) {
            val h = hotLines[i]
            if (Geo.distToSegment(x, y, h.x0, h.y0, h.x1, h.y1) < cold) hotLines.removeAt(i)
            i--
        }
        i = bombs.size - 1
        while (i >= 0) {
            val b = bombs[i]
            if (Geo.dist(x, y, b.x, b.y) < 30f * dp) {
                bombs.removeAt(i)
                damageCanvas?.let { painter.frost(it, b.x, b.y, 22f * dp, 0.8f, crystals(b.x, b.y, 18f * dp)) }
                sounds.play(Sfx.ICE, 0.8f, rng.range(0.9f, 1.1f))
                repeat(8) {
                    val a = rng.nextFloat() * Geo.TAU
                    particles.spawn(
                        PKind.ICE, b.x, b.y, cos(a) * 160f * dp, sin(a) * 160f * dp - 100f * dp, 0.8f, rng.range(2f, 3.5f) * dp,
                        rot = rng.range(0f, 360f), spin = rng.range(-600f, 600f),
                    )
                }
            }
            i--
        }
        killTermitesNear(x, y, 24f * dp, burnt = false, frozen = true)
        extinguishAt(x, y, 30f * dp)
        haptics.pulse(15, 0.18f)
        streamHit(now, x, y)
    }

    /** A little frost fern: a few branches out from the centre, each with two twigs. */
    private fun crystals(x: Float, y: Float, r: Float): FloatArray {
        val n = 3 + rng.nextInt(3)
        val out = FloatArray(n * 12)
        for (k in 0 until n) {
            val a = rng.nextFloat() * Geo.TAU
            val len = rng.range(0.45f, 0.85f) * r
            val ex = x + cos(a) * len
            val ey = y + sin(a) * len
            val mx = x + cos(a) * len * 0.55f
            val my = y + sin(a) * len * 0.55f
            val tw = len * 0.35f
            val o = k * 12
            out[o] = x; out[o + 1] = y; out[o + 2] = ex; out[o + 3] = ey
            out[o + 4] = mx; out[o + 5] = my
            out[o + 6] = mx + cos(a + 1f) * tw; out[o + 7] = my + sin(a + 1f) * tw
            out[o + 8] = mx; out[o + 9] = my
            out[o + 10] = mx + cos(a - 1f) * tw; out[o + 11] = my + sin(a - 1f) * tw
        }
        return out
    }

    /** Spec 005: the paint blaster fires paintballs that splat only when they land. */
    private fun firePaintball(x: Float, y: Float, now: Long) {
        val (nx, ny) = nozzle(WeaponId.PAINT)
        val tx = x + rng.gauss() * 4f * dp
        val ty = y + rng.gauss() * 4f * dp
        paintballs += PaintShot(nx, ny, tx, ty, nextPaintColor())
        repeat(3) {
            particles.spawn(PKind.DUST, nx, ny, rng.gauss() * 40f * dp, rng.gauss() * 40f * dp, 0.25f, rng.range(3f, 5f) * dp)
        }
        recoilMs = RECOIL_MS
        recoilDp = 4f
        sounds.play(Sfx.POP, 0.6f, rng.range(0.92f, 1.1f))
        haptics.pulse(14, 0.3f, force = true)
        streamHit(now, x, y)
    }

    private fun paintSplat(x: Float, y: Float, color: Int) {
        damageCanvas?.let { paintBlob(it, x, y, rng.range(13f, 19f) * dp, drips = rng.chance(0.55f), base = color) }
        repeat(8) {
            val a = rng.nextFloat() * Geo.TAU
            val sp = rng.range(120f, 280f) * dp
            particles.spawn(
                PKind.PAINT, x, y, cos(a) * sp, sin(a) * sp - 60f * dp, rng.range(0.25f, 0.45f), rng.range(1.6f, 3f) * dp,
                variant = EffectsRenderer.PAINT_COLORS.indexOf(color).coerceAtLeast(0),
            )
        }
        sounds.play(Sfx.SPLAT, 0.55f, rng.range(0.9f, 1.15f), minGapMs = 30)
        haptics.pulse(10, 0.2f)
        killTermitesNear(x, y, 22f * dp, burnt = false)
    }

    private fun paintBlob(c: Canvas, x: Float, y: Float, r: Float, drips: Boolean, base: Int = EffectsRenderer.PAINT_COLORS[paintIdx]) {
        val color = Color.argb(238, Color.red(base), Color.green(base), Color.blue(base))
        val outline = Shapes.blob(x, y, r, 14, 0.72f, 1.15f, rng)
        val d = if (!drips) NO_LINES else {
            val n = 1 + rng.nextInt(2)
            FloatArray(n * 4).also { arr ->
                for (k in 0 until n) {
                    arr[k * 4] = x + rng.range(-0.6f, 0.6f) * r
                    arr[k * 4 + 1] = y + r * 0.4f
                    arr[k * 4 + 2] = rng.range(12f, 42f) * dp
                    arr[k * 4 + 3] = rng.range(2.5f, 4.5f) * dp
                }
            }
        }
        painter.paint(c, outline, color, d)
    }

    // ---- weapon in the hand (spec 003 US2) ---------------------------------------------------

    private class Swing(val x: Float, val y: Float, val flip: Boolean) {
        var ageMs = 0f
    }

    /** A storm cloud gathering over (tx, ty); it strikes once (spec 005). */
    private class Cloud(val x: Float, val y: Float, val tx: Float, val ty: Float) {
        var ageMs = 0f
        var struck = false
        val seed = (x.toInt() * 31 + y.toInt()) and 0xffff
    }

    private class PaintShot(val sx: Float, val sy: Float, val tx: Float, val ty: Float, val color: Int) {
        var ageMs = 0f
    }

    private fun swingHammer(x: Float, y: Float) {
        if (swings.size >= MAX_SWINGS) {
            val old = swings.removeAt(0)
            if (old.ageMs < SWING_IMPACT_MS) hammer(old.x, old.y)
        }
        faceRight = HeldFacing.update(faceRight, x, HAMMER_REACH * HAMMER_SCALE * dp, width.toFloat(), EDGE_MARGIN * dp)
        swings += Swing(x, y, flip = faceRight)
        sounds.play(Sfx.WHOOSH, 0.25f, 1.6f, minGapMs = 60)
    }

    private fun drawSwing(c: Canvas, sw: Swing) {
        val t = sw.ageMs
        val angle: Float
        val alpha: Float
        when {
            t < SWING_IMPACT_MS -> {
                val k = t / SWING_IMPACT_MS
                angle = 42f * (1f - k * k)
                alpha = 1f
            }
            t < SWING_IMPACT_MS * 2f -> {
                angle = 0f
                alpha = 1f
            }
            else -> {
                val k = ((t - SWING_IMPACT_MS * 2f) / (SWING_MS - SWING_IMPACT_MS * 2f)).coerceIn(0f, 1f)
                angle = 16f * k
                alpha = 1f - k
            }
        }
        val scale = HAMMER_SCALE * dp
        c.save()
        c.translate(sw.x, sw.y)
        if (sw.flip) c.scale(-1f, 1f)
        // pivot = the end of the handle, where the hand would be
        c.rotate(angle, 200f * scale, -27f * scale)
        WeaponArt.drawHeld(c, WeaponId.HAMMER, 0f, 0f, 0f, false, scale, alpha, shadowLift = 8f * dp * (1f + angle / 42f))
        c.restore()
    }

    /** Direction the held tool points, in degrees: up-left, or up-right once it was flipped. */
    @Suppress("UNUSED_PARAMETER")
    private fun heldAngle(x: Float): Float = if (faceRight) -60f else -120f

    /** How far a held tool's picture reaches sideways from the finger, in px. */
    private fun reach(w: WeaponId): Float {
        val len = standoff(w) * dp + WeaponArt.designLength(w) * HELD_SCALE * dp
        val half = WeaponArt.designHeight(w) * 0.5f * HELD_SCALE * dp
        return len * 0.5f + half * 0.87f + 12f * dp * 0.6f
    }

    /** Spec 005 US6: flip only when the tool's body would reach a side edge. */
    private fun updateFacing(w: WeaponId, x: Float) {
        faceRight = HeldFacing.update(faceRight, x, reach(w), width.toFloat(), EDGE_MARGIN * dp)
    }

    /** Where the tool's tip (muzzle, nozzle, blade end) sits for a finger at (x, y). */
    private fun tipFor(w: WeaponId, x: Float, y: Float): Pair<Float, Float> {
        val a = Math.toRadians(heldAngle(x).toDouble())
        val back = standoff(w) * dp + recoilMs / RECOIL_MS * recoilDp * dp
        return Pair(x - cos(a).toFloat() * back, y - sin(a).toFloat() * back)
    }

    private fun nozzle(w: WeaponId): Pair<Float, Float> = tipFor(w, fingerX, fingerY)

    private fun drawHeld(c: Canvas) {
        val w = heldWeapon ?: return
        if (heldAlpha <= 0f) return
        var (tx, ty) = tipFor(w, heldX, heldY)
        if (w == WeaponId.CHAINSAW && fingerDown) {
            tx += rng.range(-1.5f, 1.5f) * dp
            ty += rng.range(-1.5f, 1.5f) * dp
        }
        val angle = heldAngle(heldX)
        WeaponArt.drawHeld(
            c, w, tx, ty, angle, mirror = angle < -90f, scale = HELD_SCALE * dp, alpha = heldAlpha,
            shadowLift = 12f * dp,
        )
        if (w == WeaponId.MACHINE_GUN) {
            WeaponArt.drawGatlingSpin(c, tx, ty, angle, angle < -90f, HELD_SCALE * dp, spinPhase, spinSpeed * heldAlpha)
        }
    }

    // ---- water gun (spec 003 US3) --------------------------------------------------------------

    private fun water(x: Float, y: Float, now: Long) {
        val r = WATER_R * dp
        damageCanvas?.let { painter.wash(it, x, y, r, 0.35f) }
        // hot laser lines cool down
        var i = hotLines.size - 1
        while (i >= 0) {
            val h = hotLines[i]
            if (Geo.distToSegment(x, y, h.x0, h.y0, h.x1, h.y1) < r) hotLines.removeAt(i)
            i--
        }
        // bombs are defused
        i = bombs.size - 1
        while (i >= 0) {
            val b = bombs[i]
            if (Geo.dist(x, y, b.x, b.y) < 30f * dp) {
                bombs.removeAt(i)
                sounds.play(Sfx.FIZZ, 0.8f, rng.range(0.9f, 1.1f))
                repeat(6) {
                    particles.spawn(PKind.SMOKE, b.x, b.y, rng.gauss() * 30f * dp, -rng.range(30f, 90f) * dp, 1.2f, rng.range(10f, 18f) * dp)
                }
            }
            i--
        }
        killTermitesNear(x, y, r, burnt = false)
        extinguishAt(x, y, r * 1.4f)
        // droplets splash out of the spot
        repeat(3) {
            val a = rng.nextFloat() * Geo.TAU
            val sp = rng.range(80f, 260f) * dp
            particles.spawn(PKind.WATER, x, y, cos(a) * sp, sin(a) * sp - 120f * dp, rng.range(0.35f, 0.6f), rng.range(2f, 3.5f) * dp)
        }
        haptics.pulse(20, 0.18f)
        streamHit(now, x, y)
    }

    // ---- termites die to every weapon (spec 003 US4) -------------------------------------------

    private fun killTermite(idx: Int, burnt: Boolean, frozen: Boolean = false) {
        if (frozen) {
            freezeTermite(idx)
            return
        }
        val t = termites.removeAt(idx)
        damageCanvas?.let { painter.splat(it, Shapes.splat(t.x, t.y, rng.range(7f, 10f) * dp, rng), burnt) }
        repeat(5) {
            val a = rng.nextFloat() * Geo.TAU
            particles.spawn(PKind.DEBRIS, t.x, t.y, cos(a) * 90f * dp, sin(a) * 90f * dp - 60f * dp, 0.5f, 1.5f * dp, variant = rng.nextInt(3))
        }
        sounds.play(Sfx.SQUISH, 0.8f, rng.range(0.9f, 1.15f), minGapMs = 40)
    }

    private fun killTermitesNear(x: Float, y: Float, radius: Float, burnt: Boolean, frozen: Boolean = false) {
        if (termites.isEmpty()) return
        for (idx in TermiteBrain.hitAll(termites, x, y, radius)) killTermite(idx, burnt, frozen)
    }

    private fun killTermitesOnSegment(
        x0: Float, y0: Float, x1: Float, y1: Float, radius: Float, burnt: Boolean, frozen: Boolean = false,
    ) {
        if (termites.isEmpty()) return
        for (idx in TermiteBrain.hitSegment(termites, x0, y0, x1, y1, radius)) killTermite(idx, burnt, frozen)
    }

    /** Freeze ray: the bug turns to ice and shatters. */
    private fun freezeTermite(idx: Int) {
        val t = termites.removeAt(idx)
        damageCanvas?.let { painter.frost(it, t.x, t.y, 14f * dp, 0.8f, crystals(t.x, t.y, 12f * dp)) }
        repeat(7) {
            val a = rng.nextFloat() * Geo.TAU
            val sp = rng.range(80f, 220f) * dp
            particles.spawn(
                PKind.ICE, t.x, t.y, cos(a) * sp, sin(a) * sp - 120f * dp, rng.range(0.5f, 0.9f), rng.range(1.8f, 3.2f) * dp,
                rot = rng.range(0f, 360f), spin = rng.range(-720f, 720f), variant = rng.nextInt(2),
            )
        }
        sounds.play(Sfx.ICE, 0.7f, rng.range(0.9f, 1.2f), minGapMs = 60)
    }

    // ---- spec 007: spreading fire ---------------------------------------------------------------

    /** A cell caught fire: the glass under it starts to brown. */
    override fun onIgnite(x: Float, y: Float, heat: Float) {
        val f = fire ?: return
        damageCanvas?.let { painter.scorch(it, x, y, f.cell * 1.3f, 0.1f * heat) }
    }

    /** A cell burnt out: it leaves a darker sooty patch and sometimes a curl of smoke. */
    override fun onBurnOut(x: Float, y: Float, heat: Float) {
        val f = fire ?: return
        damageCanvas?.let { painter.scorch(it, x, y, f.cell * 1.15f, 0.22f * heat) }
        if (rng.chance(0.25f)) {
            particles.spawn(PKind.SMOKE, x, y, rng.gauss() * 12f * dp, -rng.range(20f, 50f) * dp, rng.range(0.9f, 1.5f), rng.range(10f, 16f) * dp)
        }
    }

    private fun igniteAt(x: Float, y: Float, radius: Float, power: Float) {
        fire?.ignite(x, y, radius, power, rng, this)
    }

    /** Water and ice put fire out with a hiss and a puff of steam. */
    private fun extinguishAt(x: Float, y: Float, radius: Float) {
        val n = fire?.extinguish(x, y, radius) ?: 0
        if (n <= 0) return
        repeat(min(6, 1 + n / 2)) {
            particles.spawn(
                PKind.STEAM, x + rng.gauss() * radius * 0.4f, y + rng.gauss() * radius * 0.4f,
                rng.gauss() * 20f * dp, -rng.range(30f, 80f) * dp, rng.range(0.8f, 1.4f), rng.range(12f, 20f) * dp,
            )
        }
        sounds.play(Sfx.FIZZ, 0.5f, rng.range(1f, 1.2f), minGapMs = 160)
    }

    private fun stepFire(dtMs: Float) {
        val f = fire ?: return
        if (f.isEmpty) {
            stopCrackle()
            return
        }
        f.step(dtMs, rng, this)
        val n = f.burningCells
        // flame tongues lick up from a few burning cells, smoke rises from the bigger fires
        repeat(min(6, (n + 3) / 4)) {
            val i = f.randomBurning(rng)
            if (i >= 0) {
                val s = f.strengthOf(i)
                if (s > 0.15f) {
                    particles.spawn(
                        PKind.FLAME, f.cx(i) + rng.gauss() * 3f * dp, f.cy(i),
                        rng.gauss() * 14f * dp, -rng.range(50f, 120f) * dp, rng.range(0.3f, 0.55f), rng.range(8f, 14f) * dp * (0.6f + 0.6f * s),
                    )
                }
            }
        }
        if (n > 0 && rng.chance(min(0.5f, n * 0.015f))) {
            val i = f.randomBurning(rng)
            if (i >= 0) {
                particles.spawn(PKind.SMOKE, f.cx(i), f.cy(i) - 8f * dp, rng.gauss() * 14f * dp, -rng.range(30f, 70f) * dp, rng.range(1.2f, 2f), rng.range(14f, 24f) * dp)
            }
        }
        if (n > 0 && rng.chance(0.08f)) {
            val i = f.randomBurning(rng)
            if (i >= 0) sparks(f.cx(i), f.cy(i), 1, 120f, warm = true)
        }
        if (n > 0) {
            // bugs caught by the flames burn, bombs on fire go off, birds fly away from it
            var k = termites.size - 1
            while (k >= 0) {
                if (k < termites.size && f.isBurningAt(termites[k].x, termites[k].y)) killTermite(k, burnt = true)
                k--
            }
            for (b in bombs) {
                if (b.drop.resting && b.fuseMs > FIRE_FUSE_MS && f.isBurningAt(b.x, b.y)) {
                    b.fuseMs = FIRE_FUSE_MS
                    b.nextTickMs = 0f
                }
            }
            for (b in birds) {
                if (b.grounded && f.heatAt(b.x, b.y + 6f * dp) > 0f) BirdBrain.scare(birds, b.x, b.y, 10f * dp)
            }
            // crackle louder as more of the glass burns
            val vol = (0.15f + n / 110f).coerceAtMost(0.75f)
            if (fireStream == 0) {
                fireStream = sounds.play(Sfx.CRACKLE_LOOP, vol, 1f, minGapMs = 400, loop = true)
                fireVol = vol
            } else if (kotlin.math.abs(vol - fireVol) > 0.04f) {
                sounds.setVolume(fireStream, vol)
                fireVol = vol
            }
            if (rng.chance(0.06f)) haptics.pulse(12, 0.12f)
        } else {
            stopCrackle()
        }
    }

    private fun stopCrackle() {
        if (fireStream != 0) {
            sounds.stop(fireStream)
            fireStream = 0
        }
    }

    // ---- spec 007: birds -------------------------------------------------------------------------

    /** A tap calls in a few sparrows that hunt the bugs, then peck the glass. */
    private fun releaseBirds(x: Float, y: Float) {
        val room = Limits.MAX_BIRDS - birds.count { it.state != BirdState.LEAVE }
        if (room <= 0) {
            sounds.play(Sfx.CLICK, 0.4f, 0.7f)
            return
        }
        birds += BirdBrain.flock(x, y, min(room, Limits.BIRDS_PER_TAP), width.toFloat(), height.toFloat(), dp, rng)
        // birds leaving for good are dropped first when the flock is too big
        while (birds.size > Limits.MAX_BIRDS * 2) birds.removeAt(0)
        sounds.play(Sfx.CHIRP, 0.8f, rng.range(0.95f, 1.1f))
        haptics.pulse(12, 0.25f, force = true)
    }

    private fun stepBirds(dtMs: Float) {
        if (birds.isEmpty()) return
        val w = width.toFloat()
        val h = height.toFloat()
        var i = birds.size - 1
        while (i >= 0) {
            val b = birds[i]
            when (BirdBrain.step(b, dtMs, termites, w, h, dp, rng)) {
                BirdEvent.EAT -> b.eaten?.let { t -> if (termites.remove(t)) gulp(t.x, t.y) }
                BirdEvent.PECK -> peckGlass(b)
                BirdEvent.POOP -> damageCanvas?.let {
                    painter.dropping(it, b.x + rng.gauss() * 3f * dp, b.y + 8f * dp, rng.range(3.5f, 5.5f) * dp, rng)
                    sounds.play(Sfx.SPLAT, 0.25f, rng.range(1.3f, 1.6f), minGapMs = 200)
                }
                BirdEvent.GONE -> birds.removeAt(i)
                BirdEvent.NONE -> {}
            }
            if (i < birds.size && birds[i] === b && !b.grounded && rng.chance(0.004f * dtMs / 16f)) {
                sounds.play(Sfx.CHIRP, 0.45f, rng.range(0.9f, 1.25f), minGapMs = 500)
            }
            i--
        }
    }

    /** A bird swallows a termite: a tiny squish and a happy chirp. */
    private fun gulp(x: Float, y: Float) {
        repeat(3) {
            val a = rng.nextFloat() * Geo.TAU
            particles.spawn(PKind.DEBRIS, x, y, cos(a) * 60f * dp, sin(a) * 60f * dp - 40f * dp, 0.35f, 1.2f * dp, variant = rng.nextInt(3))
        }
        sounds.play(Sfx.SQUISH, 0.35f, rng.range(1.2f, 1.45f), minGapMs = 60)
        sounds.play(Sfx.CHIRP, 0.55f, rng.range(1f, 1.2f), minGapMs = 250)
        pendingHits++ // not hit(): that would scare the bird that just ate
    }

    /** Where the beak lands when the bird tips forward, matching [CreatureArt.drawBird]. */
    private fun peckGlass(b: Bird) {
        val c = damageCanvas ?: return
        val px = b.x + (if (b.facingRight) 1f else -1f) * 25f * dp
        val py = b.y + 3f * dp
        painter.peck(c, px, py, rng.range(1.1f, 1.8f) * dp)
        if (rng.chance(0.3f)) {
            painter.crack(c, CrackGenerator.generate(px, py, rng.range(6f, 12f) * dp, rng, spokes = 3, withRings = false), 0.5f)
        }
        if (rng.chance(0.4f)) {
            particles.spawn(
                PKind.SHARD, px, py, rng.gauss() * 60f * dp, -rng.range(40f, 110f) * dp, 0.45f, rng.range(0.9f, 1.5f) * dp,
                rot = rng.range(0f, 360f), spin = rng.range(-700f, 700f),
            )
        }
        sounds.play(Sfx.PECK, 0.4f, rng.range(0.9f, 1.2f), minGapMs = 45)
        pendingHits++
    }

    /** Feathers fly when a bird is caught by the monster or the black hole. */
    private fun featherPuff(x: Float, y: Float, n: Int) {
        repeat(n) {
            val a = rng.nextFloat() * Geo.TAU
            val sp = rng.range(40f, 160f) * dp
            particles.spawn(
                PKind.FEATHER, x, y, cos(a) * sp, sin(a) * sp - 60f * dp, rng.range(1.2f, 2f), rng.range(4f, 6f) * dp,
                rot = rng.range(0f, 360f), spin = rng.range(-200f, 200f), variant = rng.nextInt(2),
            )
        }
    }

    // ---- spec 007: monster -----------------------------------------------------------------------

    private fun summonMonster(x: Float, y: Float) {
        if (chomps.size >= Limits.MAX_CHOMPS) {
            val old = chomps.removeAt(0)
            if (!old.bitten) monsterBite(old)
        }
        chomps += Chomp(x, y, rng.range(42f, 50f) * dp, rng.nextInt())
        sounds.play(Sfx.GROWL, 0.7f, rng.range(0.75f, 0.9f))
        haptics.pulse(30, 0.5f, force = true)
        damageCanvas?.let { painter.crack(it, CrackGenerator.generate(x, y, rng.range(40f, 60f) * dp, rng, spokes = 6, withRings = false), 0.7f) }
    }

    private fun stepChomps(dtMs: Float) {
        var i = chomps.size - 1
        while (i >= 0) {
            val ch = chomps[i]
            ch.ageMs += dtMs
            if (!ch.bitten && ch.ageMs >= Chomp.BITE_AT) monsterBite(ch)
            if (ch.ageMs >= Chomp.TOTAL_MS) chomps.removeAt(i)
            i--
        }
    }

    /** The jaws snap shut: a toothed chunk is bitten out and everything in it is eaten. */
    private fun monsterBite(ch: Chomp) {
        ch.bitten = true
        val x = ch.x
        val y = ch.y
        val r = ch.r * 0.8f
        damageCanvas?.let { c ->
            painter.crack(c, CrackGenerator.generate(x, y, r * 2.6f, rng, spokes = 8 + rng.nextInt(3)), 1f)
            painter.chomp(c, Shapes.monsterBite(x, y, r, 5, rng), x, y, r, rng)
        }
        repeat(14) {
            val a = rng.nextFloat() * Geo.TAU
            val s = rng.range(160f, 420f) * dp
            particles.spawn(
                PKind.SHARD, x + cos(a) * r, y + sin(a) * r * 0.6f, cos(a) * s, sin(a) * s - 180f * dp, rng.range(0.6f, 1.1f), rng.range(2f, 4f) * dp,
                rot = rng.range(0f, 360f), spin = rng.range(-720f, 720f), variant = rng.nextInt(3),
            )
        }
        // eat what is in the mouth
        killTermitesNear(x, y, r * 1.1f, burnt = false)
        var i = birds.size - 1
        while (i >= 0) {
            val b = birds[i]
            if (Geo.dist(x, y, b.x, b.y) < r * 1.2f) {
                birds.removeAt(i)
                featherPuff(b.x, b.y, 8)
            }
            i--
        }
        i = bombs.size - 1
        while (i >= 0) {
            if (Geo.dist(x, y, bombs[i].x, bombs[i].y) < r) {
                bombs.removeAt(i)
                sounds.play(Sfx.THUD, 0.8f, 0.7f, minGapMs = 60)
            }
            i--
        }
        extinguishAt(x, y, r)
        BirdBrain.scare(birds, x, y, 220f * dp)
        shockwaves += Shockwave(x, y, 120f * dp)
        sounds.play(Sfx.CHOMP, 1f, rng.range(0.9f, 1.08f))
        haptics.boom()
        hit(x, y)
    }

    // ---- spec 007: acid --------------------------------------------------------------------------

    /** Held acid: a blot eats in under the finger and drops run down from it. */
    private fun acid(x: Float, y: Float, now: Long) {
        damageCanvas?.let { painter.acidBlot(it, x + rng.gauss() * 3f * dp, y + rng.gauss() * 3f * dp, rng.range(5f, 9f) * dp, rng) }
        val n = if (rng.chance(0.4f)) 2 else 1
        repeat(n) {
            if (acidDrops.size < Limits.MAX_ACID_DROPS) acidDrops += AcidFlow.spawn(x + rng.gauss() * 6f * dp, y + rng.range(2f, 6f) * dp, dp, rng)
        }
        repeat(2) {
            particles.spawn(PKind.BUBBLE, x + rng.gauss() * 6f * dp, y + rng.gauss() * 4f * dp, rng.gauss() * 15f * dp, -rng.range(10f, 40f) * dp, rng.range(0.4f, 0.8f), rng.range(1.5f, 3f) * dp)
        }
        if (rng.chance(0.25f)) particles.spawn(PKind.STEAM, x, y, rng.gauss() * 10f * dp, -rng.range(20f, 50f) * dp, 1f, rng.range(8f, 14f) * dp)
        killTermitesNear(x, y, 14f * dp, burnt = false)
        haptics.pulse(12, 0.15f)
        streamHit(now, x, y)
    }

    private fun stepAcid(dtMs: Float) {
        if (acidDrops.isEmpty()) return
        val c = damageCanvas
        var i = acidDrops.size - 1
        while (i >= 0) {
            val d = acidDrops[i]
            val alive = AcidFlow.step(d, dtMs, dp, particles.floorY)
            if (c != null && (d.x != d.prevX || d.y != d.prevY)) painter.acidTrail(c, d.prevX, d.prevY, d.x, d.y, d.size * (0.45f + 0.55f * d.strength))
            if (termites.isNotEmpty()) killTermitesOnSegment(d.prevX, d.prevY, d.x, d.y, 8f * dp, burnt = false)
            if (rng.chance(0.06f)) particles.spawn(PKind.BUBBLE, d.x, d.y, rng.gauss() * 10f * dp, -rng.range(10f, 30f) * dp, 0.5f, rng.range(1.2f, 2.2f) * dp)
            if (!alive) {
                acidDrops.removeAt(i)
                if (c != null) painter.acidBlot(c, d.x, d.y, d.size * 1.7f, rng)
                particles.spawn(PKind.STEAM, d.x, d.y, 0f, -rng.range(20f, 40f) * dp, 0.9f, rng.range(8f, 12f) * dp)
                sounds.play(Sfx.FIZZ, 0.3f, rng.range(1.2f, 1.5f), minGapMs = 220)
            }
            i--
        }
    }

    // ---- spec 007: black hole --------------------------------------------------------------------

    private fun stepVortex(dtMs: Float) {
        val v = vortex ?: return
        VortexPhysics.grow(v, dtMs)
        sounds.setRate(loopStream, 0.8f + 0.5f * v.strength)
        val reach = VortexPhysics.reach(v, dp)
        // dust and glass bits are torn off the glass at the edge and drawn in
        repeat(1 + (2 * v.strength).toInt()) {
            val a = rng.nextFloat() * Geo.TAU
            val d = reach * rng.range(0.55f, 0.95f)
            if (rng.chance(0.5f)) {
                particles.spawn(PKind.DUST, v.x + cos(a) * d, v.y + sin(a) * d, 0f, 0f, 1.5f, rng.range(3f, 6f) * dp)
            } else {
                particles.spawn(
                    PKind.SHARD, v.x + cos(a) * d, v.y + sin(a) * d, 0f, 0f, 1.5f, rng.range(1f, 2.2f) * dp,
                    rot = rng.range(0f, 360f), spin = rng.range(-900f, 900f), variant = rng.nextInt(3),
                )
            }
        }
        for (p in particles.items) {
            if (p.life <= 0f) continue
            if (VortexPhysics.pull(v, p.x, p.y, dtMs, dp, pullOut)) {
                p.life = 0f
            } else {
                p.x = pullOut[0]
                p.y = pullOut[1]
            }
        }
        var i = termites.size - 1
        while (i >= 0) {
            val t = termites[i]
            if (VortexPhysics.pull(v, t.x, t.y, dtMs, dp, pullOut)) {
                termites.removeAt(i)
                v.swallowed++
            } else {
                t.x = pullOut[0]
                t.y = pullOut[1]
            }
            i--
        }
        if (birds.isNotEmpty()) BirdBrain.scare(birds, v.x, v.y, reach)
        i = birds.size - 1
        while (i >= 0) {
            val b = birds[i]
            if (VortexPhysics.pull(v, b.x, b.y, dtMs * 0.6f, dp, pullOut)) {
                birds.removeAt(i)
                featherPuff(v.x, v.y, 5)
                v.swallowed++
            } else {
                b.x = pullOut[0]
                b.y = pullOut[1]
            }
            i--
        }
        i = bombs.size - 1
        while (i >= 0) {
            val b = bombs[i]
            if (b.drop.resting) {
                if (VortexPhysics.pull(v, b.x, b.y, dtMs * 0.7f, dp, pullOut)) {
                    bombs.removeAt(i)
                    v.swallowed++
                } else {
                    b.x = pullOut[0]
                    b.y = pullOut[1]
                }
            }
            i--
        }
        fire?.let { if (!it.isEmpty) it.extinguish(v.x, v.y, VortexPhysics.horizon(v, dp) * 1.4f) }
    }

    /** Letting go: the black hole collapses with a bang and leaves a spiral scar. */
    private fun collapseVortex() {
        val v = vortex ?: return
        vortex = null
        val s = v.strength
        val x = v.x
        val y = v.y
        val r = (60f + 120f * s) * dp
        damageCanvas?.let { c ->
            painter.crack(c, CrackGenerator.generate(x, y, r * 1.2f, rng, spokes = 7 + (5 * s).toInt()), 0.8f + 0.5f * s)
            painter.swirl(c, x, y, r, Shapes.spiral(x, y, r, 5, rng))
        }
        // it spits out bits of what it swallowed
        repeat(10 + (20 * s).toInt() + min(20, v.swallowed * 2)) {
            val a = rng.nextFloat() * Geo.TAU
            val sp = rng.range(200f, 700f) * dp * (0.5f + 0.5f * s)
            particles.spawn(
                PKind.DEBRIS, x, y, cos(a) * sp, sin(a) * sp - 150f * dp, rng.range(0.8f, 1.4f), rng.range(2f, 5f) * dp,
                rot = rng.range(0f, 360f), spin = rng.range(-800f, 800f), variant = rng.nextInt(3),
            )
        }
        sparks(x, y, 10 + (16 * s).toInt(), 500f, warm = false)
        particles.spawn(PKind.FLASH, x, y, 0f, 0f, 0.12f, (50f + 70f * s) * dp, rot = rng.range(0f, 90f))
        shockwaves += Shockwave(x, y, (120f + 200f * s) * dp, Color.rgb(190, 140, 255))
        flashAlpha = max(flashAlpha, 0.15f + 0.35f * s)
        sounds.play(Sfx.COLLAPSE, 0.5f + 0.5f * s, rng.range(0.95f, 1.05f))
        if (s > 0.3f) haptics.boom() else haptics.pulse(60, 0.7f, force = true)
        killTermitesNear(x, y, r * 0.6f, burnt = false)
        BirdBrain.scare(birds, x, y, 400f * dp)
        chainBombs(x, y, r * 0.7f)
        hit(x, y)
    }

    // ---- spec 007: paint, one random colour per shot -------------------------------------------

    /** A random paint colour, never the same as the last shot. */
    private fun nextPaintColor(): Int {
        val n = EffectsRenderer.PAINT_COLORS.size
        var k = rng.nextInt(n - 1)
        if (k >= paintIdx) k++
        paintIdx = k
        return EffectsRenderer.PAINT_COLORS[k]
    }

    // ---- hide / show (spec 003 US1) ----------------------------------------------------------

    /** Hidden: nothing is drawn, sounds stop and time stands still; the damage is kept. */
    fun setHidden(h: Boolean) {
        if (h == hidden) return
        hidden = h
        if (h) {
            stopLoop()
            haptics.cancel()
            fingerDown = false
            owner = Owner.NONE
            heldAlpha = 0f
            vortex = null
            stopCrackle()
            flushHits()
            visibility = INVISIBLE
        } else {
            visibility = VISIBLE
            lastFrameMs = 0L
            kick()
        }
    }

    // ---- scoring -----------------------------------------------------------------------------

    /** Continuous weapons count one hit per 150 ms of use. */
    private fun streamHit(now: Long, x: Float, y: Float) {
        if (now - lastStreamHitMs >= 150) {
            lastStreamHitMs = now
            hit(x, y)
        }
    }

    @Suppress("UNUSED_PARAMETER")
    private fun hit(x: Float, y: Float) {
        // birds flutter away from anything smashed close to them
        if (birds.isNotEmpty() && weapon != WeaponId.BIRDS) BirdBrain.scare(birds, x, y, 60f * dp)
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
        swings.clear()
        clouds.clear()
        flashAlpha = 0f
        rockets.clear()
        meteors.clear()
        glows.clear()
        paintballs.clear()
        fire?.clear()
        stopCrackle()
        birds.clear()
        chomps.clear()
        acidDrops.clear()
        vortex = null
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
        stopCrackle()
        haptics.cancel()
        flushHits()
        damage?.recycle()
        damage = null
        damageCanvas = null
        particles.clear()
    }

    internal companion object {
        /** Spec 007 US4: size of one fire cell, in dp, and how soon a burning bomb goes off. */
        const val FIRE_CELL = 12f
        const val FIRE_FUSE_MS = 300f
        const val CLEAN_MS = 420f
        const val LASER_COOL_MS = 1300f
        const val SHOCK_MS = 450f
        const val BOLT_MS = 280f
        const val CLOUD_AFTER_MS = 450f
        const val MAX_CLOUDS = 6
        val PAINTBALL_MS = Limits.PAINTBALL_FLIGHT_MS.toFloat()
        const val HATCH_AFTER_MS = 250L
        const val EDGE_MARGIN = 6f
        const val HAMMER_REACH = 214f
        const val SWING_IMPACT_MS = 70f
        const val SWING_MS = 300f
        const val MAX_SWINGS = 4
        const val HELD_FADE_MS = 220f
        const val RECOIL_MS = 50f
        const val PUMP_DELAY_MS = 320L
        const val WATER_R = 24f
        const val HELD_SCALE = 0.66f
        /** Spec 006: one full barrel turn at top speed, in ms. */
        const val SPIN_TURN_MS = 140f
        const val HAMMER_SCALE = 0.55f

        /** Tools drawn in the hand while the finger is down. */
        val HELD = setOf(
            WeaponId.MACHINE_GUN, WeaponId.SHOTGUN, WeaponId.FLAMETHROWER, WeaponId.LASER, WeaponId.CHAINSAW,
            WeaponId.CLAW, WeaponId.FREEZE, WeaponId.PAINT, WeaponId.WATER_GUN,
        )

        private val NO_LINES = FloatArray(0)
        const val CLAW_GAP = 11f
        const val CLAW_STEP = 9f
        const val ROCKET_SPEED = 1.5f // dp per ms
        const val METEOR_SPEED = 1.15f // dp per ms

        /** How far the tool's tip sits back from the finger, in dp. */
        fun standoff(w: WeaponId): Float = when (w) {
            WeaponId.MACHINE_GUN -> 64f
            WeaponId.FLAMETHROWER -> 46f
            WeaponId.LASER -> 56f
            WeaponId.WATER_GUN -> 66f
            WeaponId.SHOTGUN -> 70f
            WeaponId.FREEZE -> 58f
            WeaponId.PAINT -> 62f
            else -> 0f
        }
    }
}
