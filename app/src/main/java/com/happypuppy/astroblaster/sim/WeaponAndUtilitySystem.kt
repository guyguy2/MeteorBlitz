package com.happypuppy.astroblaster.sim

import kotlin.math.hypot

object WeaponAndUtilitySystem {
    const val CLASSIC_SHOT_CAP = 4
    const val CLASSIC_SHOT_SPEED = 560f
    const val CLASSIC_SHOT_TTL = 0.85f
    const val CLASSIC_FIRE_COOLDOWN = 0.14f

    const val DELUXE_SHOT_SPEED = 560f
    const val OVERDRIVE_SHOT_SPEED = 640f
    const val DELUXE_SHOT_TTL = 0.92f
    const val OVERDRIVE_DURATION = 8.0f

    const val HYPERSPACE_VANISH_TIME = 0.35f
    const val HYPERSPACE_COOLDOWN = 1.5f
    const val HYPERSPACE_OVERLOAD_CHANCE = 0.08f

    const val SHIELD_MAX = 100f
    const val SHIELD_DRAIN_PER_SEC = 38f
    const val SHIELD_RECHARGE_PER_SEC = 16f
    const val SHIELD_RECHARGE_DELAY = 0.8f
    const val SHIELD_REENGAGE_MIN = 15f
    const val SHIELD_BOUNCE_COST = 18f
    const val SHIELD_BOUNCE_IMPULSE = 220f
    const val SHIELD_RADIUS = 38f

    const val NOVA_MAX_CHARGES = 3
    const val NOVA_BOSS_DAMAGE = 12
    const val NOVA_ASTEROID_DAMAGE = 2

    const val COMBO_MAX = 8
    const val COMBO_WINDOW = 2.8f

    fun shotCapFor(mode: GameMode, weaponTier: Int): Int {
        if (mode == GameMode.CLASSIC_1979) return CLASSIC_SHOT_CAP
        return when (weaponTier.coerceIn(1, 4)) {
            1 -> 6
            2 -> 8
            3 -> 10
            else -> 12
        }
    }

    fun fireCooldownFor(mode: GameMode, weaponTier: Int, isOverdrive: Boolean): Float {
        if (mode == GameMode.CLASSIC_1979) return CLASSIC_FIRE_COOLDOWN
        val base = when (weaponTier.coerceIn(1, 4)) {
            1 -> 0.15f
            2 -> 0.15f
            3 -> 0.16f
            else -> 0.17f
        }
        return if (isOverdrive) base * 0.60f else base
    }

    fun stepTimers(ship: ShipState, mode: GameMode, input: InputState, dt: Float) {
        if (ship.fireCooldown > 0f) {
            ship.fireCooldown = (ship.fireCooldown - dt).coerceAtLeast(0f)
        }
        if (ship.overdriveTimer > 0f) {
            ship.overdriveTimer = (ship.overdriveTimer - dt).coerceAtLeast(0f)
        }
        if (ship.hyperspaceCooldown > 0f) {
            ship.hyperspaceCooldown = (ship.hyperspaceCooldown - dt).coerceAtLeast(0f)
        }
        if (ship.warpHitFlashTimer > 0f) {
            ship.warpHitFlashTimer = (ship.warpHitFlashTimer - dt).coerceAtLeast(0f)
        }
        if (ship.comboTimer > 0f) {
            ship.comboTimer = (ship.comboTimer - dt).coerceAtLeast(0f)
            if (ship.comboTimer <= 0f) {
                ship.comboMultiplier = 1
            }
        }

        if (mode == GameMode.SUPER_BLASTER && ship.alive && ship.hyperspaceVanishTimer <= 0f) {
            val canEngage = !ship.shieldLockedOut || ship.shieldEnergy >= SHIELD_REENGAGE_MIN
            if (input.shieldHeld && canEngage && ship.shieldEnergy > 0f) {
                ship.shieldActive = true
                ship.shieldLockedOut = false
                ship.shieldEnergy = (ship.shieldEnergy - SHIELD_DRAIN_PER_SEC * dt).coerceAtLeast(0f)
                ship.shieldCooldownTimer = SHIELD_RECHARGE_DELAY
                if (ship.shieldEnergy <= 0f) {
                    ship.shieldActive = false
                    ship.shieldLockedOut = true
                }
            } else {
                ship.shieldActive = false
                if (ship.shieldCooldownTimer > 0f) {
                    ship.shieldCooldownTimer = (ship.shieldCooldownTimer - dt).coerceAtLeast(0f)
                } else {
                    ship.shieldEnergy = (ship.shieldEnergy + SHIELD_RECHARGE_PER_SEC * dt).coerceAtMost(SHIELD_MAX)
                    if (ship.shieldLockedOut && ship.shieldEnergy >= SHIELD_REENGAGE_MIN) {
                        ship.shieldLockedOut = false
                    }
                }
            }
        } else {
            ship.shieldActive = false
        }
    }

    fun tryFire(
        ship: ShipState,
        mode: GameMode,
        fireHeld: Boolean,
        autoFire: Boolean,
        projectiles: MutableList<ProjectileEntity>,
        events: MutableList<SimEvent>,
        nextId: () -> Int,
    ): Boolean {
        if (!ship.alive || ship.hyperspaceVanishTimer > 0f) return false
        if (!(fireHeld || autoFire)) return false
        if (ship.fireCooldown > 0f) return false

        val activePlayerShots = projectiles.count { it.fromPlayer }
        val tier = if (mode == GameMode.CLASSIC_1979) 1 else ship.weaponTier.coerceIn(1, 4)
        val cap = shotCapFor(mode, tier)
        if (activePlayerShots >= cap) return false

        val isOverdrive = mode == GameMode.SUPER_BLASTER && ship.overdriveTimer > 0f
        val shotSpeed = if (mode == GameMode.CLASSIC_1979) {
            CLASSIC_SHOT_SPEED
        } else if (isOverdrive) {
            OVERDRIVE_SHOT_SPEED
        } else {
            DELUXE_SHOT_SPEED
        }
        val ttl = if (mode == GameMode.CLASSIC_1979) CLASSIC_SHOT_TTL else DELUXE_SHOT_TTL
        val noseDist = 18f
        val cosA = ToroidalMath.cosDeg(ship.angleDeg)
        val sinA = ToroidalMath.sinDeg(ship.angleDeg)
        val perpX = -sinA
        val perpY = cosA
        val spawnX = ToroidalMath.wrapX(ship.x + cosA * noseDist)
        val spawnY = ToroidalMath.wrapY(ship.y + sinA * noseDist)

        fun addBolt(
            offsetPerp: Float,
            angleOffsetDeg: Float,
            damage: Int,
            piercing: Boolean,
            isPlasma: Boolean,
        ) {
            val ang = ToroidalMath.normalizeAngleDeg(ship.angleDeg + angleOffsetDeg)
            val vx = ToroidalMath.cosDeg(ang) * shotSpeed + ship.vx * 0.15f
            val vy = ToroidalMath.sinDeg(ang) * shotSpeed + ship.vy * 0.15f
            projectiles.add(
                ProjectileEntity(
                    id = nextId(),
                    x = ToroidalMath.wrapX(spawnX + perpX * offsetPerp),
                    y = ToroidalMath.wrapY(spawnY + perpY * offsetPerp),
                    vx = vx,
                    vy = vy,
                    angleDeg = ang,
                    ttl = ttl,
                    fromPlayer = true,
                    damage = damage,
                    piercing = piercing,
                    isPlasma = isPlasma,
                    radius = if (isPlasma) 8f else 5f,
                ),
            )
        }

        if (mode == GameMode.CLASSIC_1979 || tier == 1) {
            addBolt(0f, 0f, 1, piercing = false, isPlasma = false)
        } else if (tier == 2) {
            addBolt(-8f, 0f, 1, piercing = false, isPlasma = false)
            addBolt(8f, 0f, 1, piercing = false, isPlasma = false)
        } else if (tier == 3) {
            addBolt(0f, -12f, 1, piercing = false, isPlasma = false)
            addBolt(0f, 0f, 1, piercing = false, isPlasma = false)
            addBolt(0f, 12f, 1, piercing = false, isPlasma = false)
        } else {
            addBolt(0f, 0f, 2, piercing = true, isPlasma = true)
            addBolt(-7f, -10f, 1, piercing = false, isPlasma = false)
            addBolt(7f, 10f, 1, piercing = false, isPlasma = false)
        }

        ship.fireCooldown = fireCooldownFor(mode, tier, isOverdrive)
        events.add(SimEvent.FireWeapon(tier = tier, isOverdrive = isOverdrive))
        return true
    }

    fun tryHyperspace(ship: ShipState, mode: GameMode, input: InputState, events: MutableList<SimEvent>): Boolean {
        if (mode != GameMode.CLASSIC_1979 || !input.hyperspacePressed) return false
        if (!ship.alive || ship.hyperspaceVanishTimer > 0f || ship.hyperspaceCooldown > 0f) return false
        ship.hyperspaceVanishTimer = HYPERSPACE_VANISH_TIME
        ship.hyperspaceCooldown = HYPERSPACE_COOLDOWN
        ship.thrusting = false
        events.add(SimEvent.HyperspaceJump(ship.x, ship.y, overloaded = false))
        return true
    }

    fun stepHyperspaceReentry(
        ship: ShipState,
        rng: SplitMix64,
        dt: Float,
        events: MutableList<SimEvent>,
        onOverloadDeath: () -> Unit,
    ) {
        if (!ship.alive || ship.hyperspaceVanishTimer <= 0f) return
        ship.hyperspaceVanishTimer = (ship.hyperspaceVanishTimer - dt).coerceAtLeast(0f)
        if (ship.hyperspaceVanishTimer <= 0f) {
            ship.x = rng.nextRange(80f, 880f)
            ship.y = rng.nextRange(60f, 424f)
            ship.vx *= 0.25f
            ship.vy *= 0.25f
            val overloaded = rng.nextBool(HYPERSPACE_OVERLOAD_CHANCE)
            events.add(SimEvent.HyperspaceJump(ship.x, ship.y, overloaded = overloaded))
            if (overloaded) {
                onOverloadDeath()
            }
        }
    }

    fun tryTriggerNova(
        ship: ShipState,
        mode: GameMode,
        input: InputState,
        nova: NovaWaveState,
        events: MutableList<SimEvent>,
    ): Boolean {
        if (mode != GameMode.SUPER_BLASTER || !input.novaPressed) return false
        if (!ship.alive || ship.hyperspaceVanishTimer > 0f || ship.novaBombs <= 0 || nova.active) return false
        ship.novaBombs -= 1
        nova.active = true
        nova.x = ship.x
        nova.y = ship.y
        nova.elapsed = 0f
        nova.radius = 24f
        events.add(SimEvent.NovaDetonate(ship.x, ship.y))
        return true
    }

    fun registerKill(ship: ShipState, mode: GameMode) {
        if (mode != GameMode.SUPER_BLASTER) return
        ship.comboMultiplier = (ship.comboMultiplier + 1).coerceAtMost(COMBO_MAX)
        ship.comboTimer = COMBO_WINDOW
    }

    fun bounceAsteroidWithShield(
        ship: ShipState,
        asteroid: AsteroidEntity,
        events: MutableList<SimEvent>,
    ): Boolean {
        if (!ship.shieldActive) return false
        val dx = ToroidalMath.toroidalDeltaX(ship.x, asteroid.x)
        val dy = ToroidalMath.toroidalDeltaY(ship.y, asteroid.y)
        val dist = hypot(dx, dy).coerceAtLeast(1f)
        val nx = dx / dist
        val ny = dy / dist
        val push = (SHIELD_RADIUS + asteroid.radius + 6f) - dist
        if (push > 0f) {
            asteroid.x = ToroidalMath.wrapX(asteroid.x + nx * push)
            asteroid.y = ToroidalMath.wrapY(asteroid.y + ny * push)
        }
        asteroid.vx = nx * SHIELD_BOUNCE_IMPULSE
        asteroid.vy = ny * SHIELD_BOUNCE_IMPULSE
        ship.shieldEnergy = (ship.shieldEnergy - SHIELD_BOUNCE_COST).coerceAtLeast(0f)
        if (ship.shieldEnergy <= 0f) {
            ship.shieldActive = false
            ship.shieldLockedOut = true
        }
        events.add(SimEvent.ShieldBounce(asteroid.x, asteroid.y))
        return true
    }

    fun bounceRaiderWithShield(
        ship: ShipState,
        raider: RaiderEntity,
        events: MutableList<SimEvent>,
    ): Boolean {
        if (!ship.shieldActive) return false
        val dx = ToroidalMath.toroidalDeltaX(ship.x, raider.x)
        val dy = ToroidalMath.toroidalDeltaY(ship.y, raider.y)
        val dist = hypot(dx, dy).coerceAtLeast(1f)
        val nx = dx / dist
        val ny = dy / dist
        val push = (SHIELD_RADIUS + raider.radius + 6f) - dist
        if (push > 0f) {
            raider.x = ToroidalMath.wrapX(raider.x + nx * push)
            raider.y = ToroidalMath.wrapY(raider.y + ny * push)
        }
        raider.vx = nx * SHIELD_BOUNCE_IMPULSE
        raider.vy = ny * SHIELD_BOUNCE_IMPULSE
        ship.shieldEnergy = (ship.shieldEnergy - SHIELD_BOUNCE_COST).coerceAtLeast(0f)
        if (ship.shieldEnergy <= 0f) {
            ship.shieldActive = false
            ship.shieldLockedOut = true
        }
        events.add(SimEvent.ShieldBounce(raider.x, raider.y))
        return true
    }
}
