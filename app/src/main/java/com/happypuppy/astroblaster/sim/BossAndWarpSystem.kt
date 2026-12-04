package com.happypuppy.astroblaster.sim

import kotlin.math.hypot
import kotlin.math.roundToInt

object BossAndWarpSystem {
    const val WARP_DURATION_SEC = 18.0f
    const val WARP_CRYSTAL_POD_PTS = 250
    const val WARP_BONUS_CORE_PTS = 500
    const val WARP_NOVA_CORE_THRESHOLD = 8

    fun createBoss(kind: BossKind, hpMul: Float): BossEntity {
        val baseHp = when (kind) {
            BossKind.IRONCLAD_HARVESTER -> 42
            BossKind.CRYO_PRISM_CORE -> 56
            BossKind.DREADNOUGHT_SAUCER -> 72
            BossKind.APEX_GRAVITY_WELL -> 92
        }
        val scaledHp = (baseHp * hpMul).roundToInt().coerceAtLeast(baseHp)
        val boss = BossEntity(
            kind = kind,
            x = ToroidalMath.ARENA_W * 0.5f,
            y = ToroidalMath.ARENA_H - 96f,
            vx = 72f,
            vy = 0f,
            angleDeg = 0f,
            hp = scaledHp,
            maxHp = scaledHp,
            radius = 52f,
            phase = 1,
            attackTimer = 1.4f,
            secondaryTimer = 3.2f,
        )

        when (kind) {
            BossKind.IRONCLAD_HARVESTER -> {
                val turretHp = (14 * hpMul).roundToInt().coerceAtLeast(14)
                boss.turrets.add(BossTurret(offsetX = -56f, offsetY = -14f, hp = turretHp, maxHp = turretHp))
                boss.turrets.add(BossTurret(offsetX = 56f, offsetY = -14f, hp = turretHp, maxHp = turretHp))
            }
            BossKind.APEX_GRAVITY_WELL -> {
                val pylonHp = (14 * hpMul).roundToInt().coerceAtLeast(14)
                for (i in 0 until 3) {
                    boss.pylons.add(
                        BossPylon(
                            orbitAngleDeg = i * 120f,
                            orbitRadius = 88f,
                            hp = pylonHp,
                            maxHp = pylonHp,
                        ),
                    )
                }
            }
            else -> Unit
        }
        return boss
    }

    fun hasActivePylons(boss: BossEntity): Boolean {
        for (i in boss.pylons.indices) {
            if (boss.pylons[i].hp > 0) return true
        }
        return false
    }

    fun stepBoss(
        boss: BossEntity,
        ship: ShipState,
        asteroids: MutableList<AsteroidEntity>,
        raiders: MutableList<RaiderEntity>,
        projectiles: MutableList<ProjectileEntity>,
        speedMul: Float,
        rng: SplitMix64,
        dt: Float,
        events: MutableList<SimEvent>,
        nextId: () -> Int,
    ) {
        if (boss.hitFlashTimer > 0f) boss.hitFlashTimer = (boss.hitFlashTimer - dt).coerceAtLeast(0f)
        for (i in boss.turrets.indices) {
            val t = boss.turrets[i]
            if (t.hitFlashTimer > 0f) t.hitFlashTimer = (t.hitFlashTimer - dt).coerceAtLeast(0f)
        }
        for (i in boss.pylons.indices) {
            val p = boss.pylons[i]
            p.orbitAngleDeg = ToroidalMath.normalizeAngleDeg(p.orbitAngleDeg + 78f * dt)
            if (p.hitFlashTimer > 0f) p.hitFlashTimer = (p.hitFlashTimer - dt).coerceAtLeast(0f)
        }

        val hpRatio = boss.hp.toFloat() / boss.maxHp.toFloat().coerceAtLeast(1f)
        boss.phase = when {
            hpRatio <= 0.35f -> 3
            hpRatio <= 0.70f -> 2
            else -> 1
        }

        // Patrol smoothly across upper arena with slight vertical wave.
        boss.x += boss.vx * dt
        if (boss.x < 120f) {
            boss.x = 120f
            boss.vx = kotlin.math.abs(boss.vx)
        } else if (boss.x > ToroidalMath.ARENA_W - 120f) {
            boss.x = ToroidalMath.ARENA_W - 120f
            boss.vx = -kotlin.math.abs(boss.vx)
        }
        boss.y = (ToroidalMath.ARENA_H - 96f) + ToroidalMath.sinDeg(boss.angleDeg * 2f) * 26f
        boss.angleDeg = ToroidalMath.normalizeAngleDeg(boss.angleDeg + (if (boss.kind == BossKind.CRYO_PRISM_CORE) 55f else 28f) * dt)

        fun fireShot(ox: Float, oy: Float, deg: Float, speed: Float = 270f) {
            projectiles.add(
                ProjectileEntity(
                    id = nextId(),
                    x = ToroidalMath.wrapX(ox),
                    y = ToroidalMath.wrapY(oy),
                    vx = ToroidalMath.cosDeg(deg) * speed,
                    vy = ToroidalMath.sinDeg(deg) * speed,
                    angleDeg = deg,
                    ttl = 2.0f,
                    fromPlayer = false,
                    damage = 1,
                    piercing = false,
                    isPlasma = false,
                    radius = 6f,
                ),
            )
        }

        when (boss.kind) {
            BossKind.IRONCLAD_HARVESTER -> {
                boss.attackTimer -= dt
                if (boss.attackTimer <= 0f) {
                    boss.attackTimer = if (boss.phase >= 2) 1.25f else 1.75f
                    val dx = ship.x - boss.x
                    val dy = ship.y - boss.y
                    val aim = ToroidalMath.angleDeg(dx, dy)
                    for (t in boss.turrets) {
                        if (t.hp > 0) {
                            fireShot(boss.x + t.offsetX, boss.y + t.offsetY, aim - 8f)
                            fireShot(boss.x + t.offsetX, boss.y + t.offsetY, aim + 8f)
                        }
                    }
                    fireShot(boss.x, boss.y - 24f, aim, 290f)
                    events.add(SimEvent.EnemyShot)
                }
                boss.secondaryTimer -= dt
                if (boss.secondaryTimer <= 0f) {
                    boss.secondaryTimer = if (boss.phase >= 2) 4.0f else 5.2f
                    if (asteroids.size < 6) {
                        val ejectAngle = rng.nextRange(220f, 320f)
                        val spd = AsteroidSystem.baseSpeedFor(RockSize.MEDIUM, RockMaterial.BASALT, speedMul)
                        asteroids.add(
                            AsteroidEntity(
                                id = nextId(),
                                x = boss.x,
                                y = ToroidalMath.wrapY(boss.y - 44f),
                                vx = ToroidalMath.cosDeg(ejectAngle) * spd,
                                vy = ToroidalMath.sinDeg(ejectAngle) * spd,
                                angleDeg = 0f,
                                spinDegPerSec = rng.nextRange(-75f, 75f),
                                size = RockSize.MEDIUM,
                                material = RockMaterial.BASALT,
                                hp = 1,
                                maxHp = 1,
                                radius = AsteroidSystem.radiusFor(RockSize.MEDIUM),
                            ),
                        )
                    }
                }
            }

            BossKind.CRYO_PRISM_CORE -> {
                boss.shieldWindowTimer += dt
                boss.shieldActive = (boss.shieldWindowTimer % 6.0f) >= 4.4f
                boss.attackTimer -= dt
                if (boss.attackTimer <= 0f) {
                    boss.attackTimer = if (boss.phase >= 2) 1.05f else 1.45f
                    for (k in 0 until 3) {
                        val emitterDeg = ToroidalMath.normalizeAngleDeg(boss.angleDeg + k * 120f)
                        fireShot(boss.x, boss.y, emitterDeg, 265f)
                        if (boss.phase >= 2) {
                            fireShot(boss.x, boss.y, emitterDeg + 16f, 240f)
                        }
                    }
                    events.add(SimEvent.EnemyShot)
                }
            }

            BossKind.DREADNOUGHT_SAUCER -> {
                boss.attackTimer -= dt
                if (boss.attackTimer <= 0f) {
                    boss.attackTimer = if (boss.phase >= 3) 1.15f else 1.55f
                    val count = if (boss.phase >= 2) 8 else 6
                    val offset = boss.angleDeg * 0.5f
                    for (k in 0 until count) {
                        fireShot(boss.x, boss.y, offset + k * (360f / count), 275f)
                    }
                    events.add(SimEvent.EnemyShot)
                }
                boss.secondaryTimer -= dt
                if (boss.secondaryTimer <= 0f) {
                    boss.secondaryTimer = 4.8f
                    if (raiders.size < 4) {
                        val ang = ToroidalMath.angleDeg(ship.x - boss.x, ship.y - boss.y)
                        raiders.add(
                            RaiderEntity(
                                id = nextId(),
                                kind = RaiderKind.HUNTER_DRONE,
                                x = boss.x,
                                y = ToroidalMath.wrapY(boss.y - 42f),
                                vx = ToroidalMath.cosDeg(ang) * RaiderAiSystem.HUNTER_DRONE_SPEED,
                                vy = ToroidalMath.sinDeg(ang) * RaiderAiSystem.HUNTER_DRONE_SPEED,
                                angleDeg = ang,
                                radius = 11f,
                                hp = 1,
                                fireTimer = 99f,
                            ),
                        )
                    }
                }
            }

            BossKind.APEX_GRAVITY_WELL -> {
                if (boss.phase >= 2 && ship.alive && ship.hyperspaceVanishTimer <= 0f) {
                    val dx = ToroidalMath.toroidalDeltaX(ship.x, boss.x)
                    val dy = ToroidalMath.toroidalDeltaY(ship.y, boss.y)
                    val dist = hypot(dx, dy).coerceAtLeast(32f)
                    val pull = if (boss.phase == 3) 95f else 65f
                    ship.vx += (dx / dist) * pull * dt
                    ship.vy += (dy / dist) * pull * dt
                }
                boss.attackTimer -= dt
                if (boss.attackTimer <= 0f) {
                    boss.attackTimer = if (boss.phase == 3) 0.42f else 1.2f
                    if (boss.phase == 3) {
                        val spiralDeg = ToroidalMath.normalizeAngleDeg(boss.angleDeg * 3.1f)
                        fireShot(boss.x, boss.y, spiralDeg, 260f)
                        fireShot(boss.x, boss.y, spiralDeg + 180f, 260f)
                    } else {
                        val aim = ToroidalMath.angleDeg(ship.x - boss.x, ship.y - boss.y)
                        fireShot(boss.x, boss.y, aim - 18f, 275f)
                        fireShot(boss.x, boss.y, aim, 290f)
                        fireShot(boss.x, boss.y, aim + 18f, 275f)
                    }
                    events.add(SimEvent.EnemyShot)
                }
            }
        }
    }

    fun startWarpTunnel(warp: WarpTunnelState, ship: ShipState) {
        warp.active = true
        warp.timeRemaining = WARP_DURATION_SEC
        warp.totalDuration = WARP_DURATION_SEC
        warp.ringPhase = 0f
        warp.spawnTimer = 0.4f
        warp.coresCollected = 0
        warp.crystalsDestroyed = 0
        warp.bonusScoreEarned = 0
        warp.novaAwarded = false
        warp.streakActive = true
        warp.entities.clear()

        ship.alive = true
        ship.x = ToroidalMath.ARENA_W * 0.5f
        ship.y = 140f
        ship.vx = 0f
        ship.vy = 0f
        ship.angleDeg = 90f
        ship.invulnTimer = 0f
        ship.shieldActive = false
        ship.hyperspaceVanishTimer = 0f
        ship.warpHitFlashTimer = 0f
    }

    fun stepWarpTunnel(
        warp: WarpTunnelState,
        ship: ShipState,
        input: InputState,
        autoFire: Boolean,
        projectiles: MutableList<ProjectileEntity>,
        rng: SplitMix64,
        dt: Float,
        events: MutableList<SimEvent>,
        onAwardScore: (Int, Float, Float, String, String) -> Unit,
        nextId: () -> Int,
    ): Boolean {
        if (!warp.active) return false

        warp.timeRemaining = (warp.timeRemaining - dt).coerceAtLeast(0f)
        warp.ringPhase = (warp.ringPhase + dt * 1.45f) % 1f
        if (ship.warpHitFlashTimer > 0f) {
            ship.warpHitFlashTimer = (ship.warpHitFlashTimer - dt).coerceAtLeast(0f)
        }
        if (ship.fireCooldown > 0f) {
            ship.fireCooldown = (ship.fireCooldown - dt).coerceAtLeast(0f)
        }

        // Responsive 2D glide steering inside the Warp Tunnel corridor.
        var moveX = 0f
        var moveY = 0f
        if (input.stickActive) {
            val mag = hypot(input.stickX, input.stickY)
            if (mag > ShipPhysics.STICK_DEADZONE) {
                moveX = input.stickX.coerceIn(-1f, 1f)
                moveY = input.stickY.coerceIn(-1f, 1f)
            }
        } else {
            if (input.rotateLeft) moveX -= 1f
            if (input.rotateRight) moveX += 1f
            if (input.thrustHeld) moveY += 1f
            if (input.shieldHeld) moveY -= 1f
        }
        val glideSpeed = 290f
        ship.vx = moveX * glideSpeed
        ship.vy = moveY * glideSpeed
        ship.x = (ship.x + ship.vx * dt).coerceIn(64f, ToroidalMath.ARENA_W - 64f)
        ship.y = (ship.y + ship.vy * dt).coerceIn(48f, ToroidalMath.ARENA_H - 48f)
        ship.angleDeg = 90f
        ship.thrusting = true

        // Allow blasting oncoming crystal pods straight ahead.
        if ((input.fireHeld || autoFire) && ship.fireCooldown <= 0f) {
            ship.fireCooldown = 0.14f
            projectiles.add(
                ProjectileEntity(
                    id = nextId(),
                    x = ship.x,
                    y = ship.y + 18f,
                    vx = 0f,
                    vy = 620f,
                    angleDeg = 90f,
                    ttl = 0.75f,
                    fromPlayer = true,
                    damage = 1,
                    piercing = false,
                    isPlasma = false,
                    radius = 6f,
                ),
            )
            events.add(SimEvent.FireWeapon(tier = ship.weaponTier, isOverdrive = false))
        }

        val pIter = projectiles.iterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.ttl -= dt
            if (p.ttl <= 0f || p.y > ToroidalMath.ARENA_H + 10f) {
                pIter.remove()
            }
        }

        // Spawn oncoming barrier gates, crystal pods, and bonus cores.
        warp.spawnTimer -= dt
        if (warp.spawnTimer <= 0f) {
            warp.spawnTimer = rng.nextRange(0.42f, 0.72f)
            val roll = rng.nextFloat()
            val kind = when {
                roll < 0.42f -> WarpEntityKind.BONUS_CORE
                roll < 0.72f -> WarpEntityKind.CRYSTAL_POD
                else -> WarpEntityKind.BARRIER_GATE
            }
            warp.entities.add(
                WarpEntity(
                    id = nextId(),
                    kind = kind,
                    x = rng.nextRange(130f, ToroidalMath.ARENA_W - 130f),
                    y = ToroidalMath.ARENA_H + 24f,
                    zDepth = 0.05f,
                    speedZ = 185f,
                    radius = if (kind == WarpEntityKind.BARRIER_GATE) 34f else 22f,
                    width = if (kind == WarpEntityKind.BARRIER_GATE) 96f else 44f,
                    height = if (kind == WarpEntityKind.BARRIER_GATE) 24f else 44f,
                ),
            )
        }

        val wIter = warp.entities.iterator()
        while (wIter.hasNext()) {
            val e = wIter.next()
            e.y -= e.speedZ * dt
            e.zDepth = (1f - (e.y / ToroidalMath.ARENA_H)).coerceIn(0f, 1.2f)

            var removed = false
            if (e.kind == WarpEntityKind.CRYSTAL_POD) {
                val shotIter = projectiles.iterator()
                while (shotIter.hasNext()) {
                    val p = shotIter.next()
                    val dx = p.x - e.x
                    val dy = p.y - e.y
                    if (dx * dx + dy * dy <= (e.radius + p.radius) * (e.radius + p.radius)) {
                        shotIter.remove()
                        warp.crystalsDestroyed += 1
                        warp.bonusScoreEarned += WARP_CRYSTAL_POD_PTS
                        onAwardScore(WARP_CRYSTAL_POD_PTS, e.x, e.y, "+$WARP_CRYSTAL_POD_PTS", AstroPaletteTokens.ACCENT_PRIMARY)
                        events.add(SimEvent.CryoShatter(e.x, e.y))
                        wIter.remove()
                        removed = true
                        break
                    }
                }
            }
            if (removed) continue

            val hitDist = when (e.kind) {
                WarpEntityKind.BARRIER_GATE -> {
                    kotlin.math.abs(ship.x - e.x) < e.width * 0.5f + 12f &&
                        kotlin.math.abs(ship.y - e.y) < e.height * 0.5f + 12f
                }
                else -> {
                    val dx = ship.x - e.x
                    val dy = ship.y - e.y
                    dx * dx + dy * dy <= (e.radius + 16f) * (e.radius + 16f)
                }
            }

            if (hitDist) {
                when (e.kind) {
                    WarpEntityKind.BONUS_CORE -> {
                        warp.coresCollected += 1
                        warp.bonusScoreEarned += WARP_BONUS_CORE_PTS
                        onAwardScore(WARP_BONUS_CORE_PTS, e.x, e.y, "+$WARP_BONUS_CORE_PTS", AstroPaletteTokens.ACCENT_SUCCESS)
                        events.add(SimEvent.WarpCoreCollected(e.x, e.y))
                        if (!warp.novaAwarded && warp.coresCollected >= WARP_NOVA_CORE_THRESHOLD) {
                            warp.novaAwarded = true
                            if (ship.novaBombs < WeaponAndUtilitySystem.NOVA_MAX_CHARGES) {
                                ship.novaBombs += 1
                            }
                            events.add(SimEvent.PickupCollected(DropType.NOVA_BOMB, ship.x, ship.y, 0))
                        }
                        wIter.remove()
                        continue
                    }
                    WarpEntityKind.CRYSTAL_POD -> {
                        // Ship grazing pod bounces gently with zero life loss.
                        ship.warpHitFlashTimer = 0.35f
                        warp.streakActive = false
                        events.add(SimEvent.ShieldBounce(ship.x, ship.y))
                        wIter.remove()
                        continue
                    }
                    WarpEntityKind.BARRIER_GATE -> {
                        // Zero life loss: bounces ship sideways and trims bonus streak.
                        ship.warpHitFlashTimer = 0.45f
                        warp.streakActive = false
                        val pushDir = if (ship.x >= e.x) 1f else -1f
                        ship.x = (ship.x + pushDir * 34f).coerceIn(64f, ToroidalMath.ARENA_W - 64f)
                        events.add(SimEvent.ShieldBounce(ship.x, ship.y))
                        wIter.remove()
                        continue
                    }
                }
            }

            if (e.y < -40f) {
                wIter.remove()
            }
        }

        if (warp.timeRemaining <= 0f) {
            warp.active = false
            warp.entities.clear()
            projectiles.clear()
            return true
        }
        return false
    }
}
