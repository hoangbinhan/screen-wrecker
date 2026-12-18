package com.screenwrecker.app.core

/** How a weapon reacts to a touch. */
enum class FireMode {
    /** One action per finger-down. */
    TAP,

    /** Keeps acting while the finger is down (and along the drag path). */
    CONTINUOUS,
}

/**
 * The arsenal (spec 001 US2, spec 003 water gun, spec 004 six more, spec 007 birds, monster,
 * acid and black hole). Order here is the order on the weapon bar.
 * [intervalMs] is the minimum time between repeated actions for CONTINUOUS weapons.
 */
enum class WeaponId(
    val mode: FireMode,
    val intervalMs: Long,
    val loopSound: Boolean,
) {
    HAMMER(FireMode.TAP, 0, false),
    MACHINE_GUN(FireMode.CONTINUOUS, 80, false),
    SHOTGUN(FireMode.TAP, 0, false),
    FLAMETHROWER(FireMode.CONTINUOUS, 30, true),
    BOMB(FireMode.TAP, 0, false),
    ROCKET(FireMode.TAP, 0, false),
    LIGHTNING(FireMode.TAP, 0, false),
    METEOR(FireMode.TAP, 0, false),
    LASER(FireMode.CONTINUOUS, 16, true),
    CHAINSAW(FireMode.CONTINUOUS, 25, true),
    CLAW(FireMode.CONTINUOUS, 20, false),
    MONSTER(FireMode.TAP, 0, false),
    FREEZE(FireMode.CONTINUOUS, 30, true),
    PAINT(FireMode.CONTINUOUS, 120, false),
    ACID(FireMode.CONTINUOUS, 90, true),
    BLACK_HOLE(FireMode.CONTINUOUS, 16, true),
    TERMITES(FireMode.CONTINUOUS, 70, false),
    BIRDS(FireMode.TAP, 0, false),
    WATER_GUN(FireMode.CONTINUOUS, 30, true),
    ;

    companion object {
        val DEFAULT = HAMMER

        /** Tolerant lookup for values read back from preferences. */
        fun fromName(name: String?): WeaponId = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/** Rate limiter for continuous weapons. */
class FireGate(private val intervalMs: Long) {
    private var last = Long.MIN_VALUE

    fun reset() {
        last = Long.MIN_VALUE
    }

    /** True (and arms the gate) when at least [intervalMs] passed since the last accepted call. */
    fun tryFire(nowMs: Long): Boolean {
        if (last == Long.MIN_VALUE || nowMs - last >= intervalMs) {
            last = nowMs
            return true
        }
        return false
    }
}

/** Game-wide limits, kept together so tests and the view agree. */
object Limits {
    const val MAX_BOMBS = 5
    const val BOMB_FUSE_MS = 1500L
    const val MAX_TERMITES = 120
    const val TERMITES_PER_TAP = 10
    const val MAX_PARTICLES = 700
    const val MAX_ROCKETS = 6
    const val MAX_METEORS = 4
    const val SHOTGUN_PELLETS = 9
    const val LIGHTNING_DELAY_MS = 600L
    const val PAINTBALL_FLIGHT_MS = 150L
    const val BOMB_DROP_DP = 140f

    // spec 007
    const val MAX_BIRDS = 12
    const val BIRDS_PER_TAP = 3
    const val MAX_ACID_DROPS = 40
    const val MAX_CHOMPS = 3
}
