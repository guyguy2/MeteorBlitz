package com.happypuppy.astroblaster.sim

import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sign

object ShipPhysics {
    const val TURN_RATE_DEG = 245f
    const val THRUST_ACCEL = 340f
    const val MAX_SPEED = 310f
    const val HITBOX_RADIUS = 11f
    const val DRAG_SUPER_BLASTER = 0.86f
    const val DRAG_CLASSIC = 0.992f
    const val RESPAWN_X = ToroidalMath.ARENA_W * 0.5f
    const val RESPAWN_Y = ToroidalMath.ARENA_H * 0.5f
    const val DEATH_DELAY = 1.1f
    const val RESPAWN_SAFE_RADIUS = 96f
    const val RESPAWN_MAX_WAIT = 3.5f
    const val INVULN_DURATION = 2.2f
    const val STICK_DEADZONE = 0.12f
    const val STICK_THRUST_THRESHOLD = 0.25f

    fun stepShipMotion(ship: ShipState, input: InputState, mode: GameMode, dt: Float) {
        if (!ship.alive) return
        if (ship.hyperspaceVanishTimer > 0f) {
            ship.thrusting = false
            return
        }

        if (ship.invulnTimer > 0f) {
            ship.invulnTimer = (ship.invulnTimer - dt).coerceAtLeast(0f)
        }

        var thrustFraction = 0f

        if (input.stickActive) {
            val mag = hypot(input.stickX, input.stickY).coerceAtMost(1f)
            if (mag > STICK_DEADZONE) {
                val targetAngle = ToroidalMath.angleDeg(input.stickX, input.stickY)
                val delta = ToroidalMath.shortestAngleDeltaDeg(ship.angleDeg, targetAngle)
                val maxTurn = TURN_RATE_DEG * dt
                val step = if (kotlin.math.abs(delta) <= maxTurn) delta else sign(delta) * maxTurn
                ship.angleDeg = ToroidalMath.normalizeAngleDeg(ship.angleDeg + step)
                if (mag > STICK_THRUST_THRESHOLD) {
                    thrustFraction = ((mag - STICK_THRUST_THRESHOLD) / (1f - STICK_THRUST_THRESHOLD)).coerceIn(0.25f, 1f)
                }
            }
        } else {
            var turnDir = 0f
            if (input.rotateLeft) turnDir += 1f
            if (input.rotateRight) turnDir -= 1f
            if (turnDir != 0f) {
                ship.angleDeg = ToroidalMath.normalizeAngleDeg(ship.angleDeg + turnDir * TURN_RATE_DEG * dt)
            }
            if (input.thrustHeld) {
                thrustFraction = 1f
            }
        }

        if (input.thrustHeld && thrustFraction < 1f) {
            thrustFraction = 1f
        }

        ship.thrusting = thrustFraction > 0f
        if (ship.thrusting) {
            val ax = ToroidalMath.cosDeg(ship.angleDeg) * THRUST_ACCEL * thrustFraction
            val ay = ToroidalMath.sinDeg(ship.angleDeg) * THRUST_ACCEL * thrustFraction
            ship.vx += ax * dt
            ship.vy += ay * dt
        }

        val dragBase = if (mode == GameMode.CLASSIC_1979) DRAG_CLASSIC else DRAG_SUPER_BLASTER
        val dragFactor = dragBase.toDouble().pow(dt.toDouble()).toFloat()
        ship.vx *= dragFactor
        ship.vy *= dragFactor

        val speed = hypot(ship.vx, ship.vy)
        if (speed > MAX_SPEED) {
            val scale = MAX_SPEED / speed
            ship.vx *= scale
            ship.vy *= scale
        }

        ship.x = ToroidalMath.wrapX(ship.x + ship.vx * dt)
        ship.y = ToroidalMath.wrapY(ship.y + ship.vy * dt)
    }

    fun isCenterSafe(
        asteroids: List<AsteroidEntity>,
        raiders: List<RaiderEntity>,
        projectiles: List<ProjectileEntity>,
    ): Boolean {
        val safeSq = RESPAWN_SAFE_RADIUS * RESPAWN_SAFE_RADIUS
        for (i in asteroids.indices) {
            val a = asteroids[i]
            if (ToroidalMath.toroidalDistSq(RESPAWN_X, RESPAWN_Y, a.x, a.y) < safeSq) return false
        }
        for (i in raiders.indices) {
            val r = raiders[i]
            if (ToroidalMath.toroidalDistSq(RESPAWN_X, RESPAWN_Y, r.x, r.y) < safeSq) return false
        }
        for (i in projectiles.indices) {
            val p = projectiles[i]
            if (!p.fromPlayer && ToroidalMath.toroidalDistSq(RESPAWN_X, RESPAWN_Y, p.x, p.y) < safeSq) return false
        }
        return true
    }

    fun nudgeEncroachingRocks(asteroids: List<AsteroidEntity>) {
        val safeSq = RESPAWN_SAFE_RADIUS * RESPAWN_SAFE_RADIUS
        for (i in asteroids.indices) {
            val a = asteroids[i]
            val dx = ToroidalMath.toroidalDeltaX(RESPAWN_X, a.x)
            val dy = ToroidalMath.toroidalDeltaY(RESPAWN_Y, a.y)
            val distSq = dx * dx + dy * dy
            if (distSq < safeSq) {
                val dist = kotlin.math.sqrt(distSq).coerceAtLeast(1f)
                val nx = dx / dist
                val ny = dy / dist
                val push = (RESPAWN_SAFE_RADIUS + 18f) - dist
                a.x = ToroidalMath.wrapX(a.x + nx * push)
                a.y = ToroidalMath.wrapY(a.y + ny * push)
                a.vx += nx * 60f
                a.vy += ny * 60f
            }
        }
    }

    fun updateRespawn(
        ship: ShipState,
        asteroids: List<AsteroidEntity>,
        raiders: List<RaiderEntity>,
        projectiles: List<ProjectileEntity>,
        dt: Float,
    ): Boolean {
        if (ship.alive) return false
        if (ship.respawnDelayTimer > 0f) {
            ship.respawnDelayTimer = (ship.respawnDelayTimer - dt).coerceAtLeast(0f)
            return false
        }
        ship.respawnWaitTimer += dt
        val safe = isCenterSafe(asteroids, raiders, projectiles)
        if (safe || ship.respawnWaitTimer >= RESPAWN_MAX_WAIT) {
            if (!safe) {
                nudgeEncroachingRocks(asteroids)
            }
            ship.x = RESPAWN_X
            ship.y = RESPAWN_Y
            ship.vx = 0f
            ship.vy = 0f
            ship.angleDeg = 0f
            ship.alive = true
            ship.invulnTimer = INVULN_DURATION
            ship.respawnWaitTimer = 0f
            ship.thrusting = false
            ship.shieldActive = false
            return true
        }
        return false
    }
}

class HeartbeatController {
    companion object {
        const val MAX_INTERVAL = 0.95f
        const val MIN_INTERVAL = 0.22f
    }

    private var timer = MAX_INTERVAL
    private var nextHighPitch = false

    fun reset(waveInitialUnits: Int) {
        val interval = computeInterval(waveInitialUnits, waveInitialUnits)
        timer = interval * 0.5f
        nextHighPitch = false
    }

    fun computeInterval(remainingUnits: Int, waveInitialUnits: Int): Float {
        if (remainingUnits <= 1 || waveInitialUnits <= 1) return MIN_INTERVAL
        val denom = (waveInitialUnits - 1).coerceAtLeast(1)
        val t = ((remainingUnits - 1).toFloat() / denom.toFloat()).coerceIn(0f, 1f)
        return MIN_INTERVAL + (MAX_INTERVAL - MIN_INTERVAL) * t
    }

    fun step(
        remainingUnits: Int,
        waveInitialUnits: Int,
        active: Boolean,
        dt: Float,
        events: MutableList<SimEvent>,
    ) {
        if (!active || remainingUnits <= 0) return
        val interval = computeInterval(remainingUnits, waveInitialUnits)
        timer -= dt
        if (timer <= 0f) {
            events.add(SimEvent.HeartbeatTick(highPitch = nextHighPitch))
            nextHighPitch = !nextHighPitch
            timer += interval
            if (timer <= 0f) timer = interval
        }
    }
}
