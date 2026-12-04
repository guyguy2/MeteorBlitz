package com.happypuppy.astroblaster.sim

import kotlin.math.abs
import kotlin.math.sign

object RaiderAiSystem {
    const val LARGE_SAUCER_SPEED = 115f
    const val SMALL_SAUCER_SPEED = 165f
    const val LARGE_SAUCER_RADIUS = 18f
    const val SMALL_SAUCER_RADIUS = 11f
    const val LARGE_SAUCER_ENTRY_DELAY = 16f
    const val ANTI_LURK_THRESHOLD_SEC = 14f

    const val HUNTER_CLUSTER_SPEED = 75f
    const val HUNTER_DRONE_SPEED = 145f
    const val HUNTER_DRONE_TURN_RATE = 150f

    const val MINE_LAYER_SPEED = 85f
    const val MINE_ARM_DELAY = 1.2f
    const val MINE_BLAST_RADIUS = 42f
    const val ENEMY_SHOT_SPEED = 320f

    fun smallSaucerSpreadDeg(score: Int): Float {
        val t = (score.toFloat() / 35000f).coerceIn(0f, 1f)
        return 14f - (14f - 2.5f) * t
    }

    fun smallSaucerSpawnWeight(score: Int): Float {
        val t = (score.toFloat() / 30000f).coerceIn(0f, 1f)
        return 0.25f + 0.65f * t
    }

    fun pointsFor(kind: RaiderKind): Int = when (kind) {
        RaiderKind.LARGE_SAUCER -> 200
        RaiderKind.SMALL_SAUCER -> 1000
        RaiderKind.HUNTER_CLUSTER -> 300
        RaiderKind.HUNTER_DRONE -> 150
        RaiderKind.MINE_LAYER -> 350
        RaiderKind.SPACE_MINE -> 100
    }

    fun spawnSaucer(
        small: Boolean,
        rng: SplitMix64,
        nextId: () -> Int,
    ): RaiderEntity {
        val fromLeft = rng.nextBool(0.5f)
        val x = if (fromLeft) 16f else ToroidalMath.ARENA_W - 16f
        val y = rng.nextRange(64f, ToroidalMath.ARENA_H - 64f)
        val spd = if (small) SMALL_SAUCER_SPEED else LARGE_SAUCER_SPEED
        val vx = if (fromLeft) spd else -spd
        return RaiderEntity(
            id = nextId(),
            kind = if (small) RaiderKind.SMALL_SAUCER else RaiderKind.LARGE_SAUCER,
            x = x,
            y = y,
            vx = vx,
            vy = rng.nextRange(-45f, 45f),
            angleDeg = 0f,
            radius = if (small) SMALL_SAUCER_RADIUS else LARGE_SAUCER_RADIUS,
            hp = 1,
            fireTimer = if (small) 1.05f else 1.35f,
            aiTimer = rng.nextRange(1.4f, 2.4f),
        )
    }

    fun spawnHunterCluster(rng: SplitMix64, nextId: () -> Int): RaiderEntity {
        val fromLeft = rng.nextBool(0.5f)
        val x = if (fromLeft) 24f else ToroidalMath.ARENA_W - 24f
        val y = rng.nextRange(70f, ToroidalMath.ARENA_H - 70f)
        val ang = if (fromLeft) rng.nextRange(-28f, 28f) else rng.nextRange(152f, 208f)
        return RaiderEntity(
            id = nextId(),
            kind = RaiderKind.HUNTER_CLUSTER,
            x = x,
            y = y,
            vx = ToroidalMath.cosDeg(ang) * HUNTER_CLUSTER_SPEED,
            vy = ToroidalMath.sinDeg(ang) * HUNTER_CLUSTER_SPEED,
            angleDeg = rng.nextRange(0f, 360f),
            radius = 18f,
            hp = 1,
            fireTimer = 99f,
        )
    }

    fun spawnHunterDronesFromCluster(
        cluster: RaiderEntity,
        shipX: Float,
        shipY: Float,
        nextId: () -> Int,
    ): List<RaiderEntity> {
        val baseAngle = ToroidalMath.angleDeg(
            ToroidalMath.toroidalDeltaX(cluster.x, shipX),
            ToroidalMath.toroidalDeltaY(cluster.y, shipY),
        )
        val drones = ArrayList<RaiderEntity>(3)
        for (i in -1..1) {
            val ang = ToroidalMath.normalizeAngleDeg(baseAngle + i * 50f)
            drones.add(
                RaiderEntity(
                    id = nextId(),
                    kind = RaiderKind.HUNTER_DRONE,
                    x = ToroidalMath.wrapX(cluster.x + ToroidalMath.cosDeg(ang) * 14f),
                    y = ToroidalMath.wrapY(cluster.y + ToroidalMath.sinDeg(ang) * 14f),
                    vx = ToroidalMath.cosDeg(ang) * HUNTER_DRONE_SPEED,
                    vy = ToroidalMath.sinDeg(ang) * HUNTER_DRONE_SPEED,
                    angleDeg = ang,
                    radius = 11f,
                    hp = 1,
                    fireTimer = 99f,
                ),
            )
        }
        return drones
    }

    fun spawnMineLayer(rng: SplitMix64, nextId: () -> Int): RaiderEntity {
        val fromLeft = rng.nextBool(0.5f)
        val x = if (fromLeft) 24f else ToroidalMath.ARENA_W - 24f
        val y = rng.nextRange(110f, ToroidalMath.ARENA_H - 110f)
        val vx = if (fromLeft) MINE_LAYER_SPEED else -MINE_LAYER_SPEED
        return RaiderEntity(
            id = nextId(),
            kind = RaiderKind.MINE_LAYER,
            x = x,
            y = y,
            vx = vx,
            vy = rng.nextRange(-24f, 24f),
            angleDeg = if (fromLeft) 0f else 180f,
            radius = 18f,
            hp = 2,
            fireTimer = 1.6f,
            minesRemaining = 3,
        )
    }

    fun stepRaiders(
        raiders: MutableList<RaiderEntity>,
        projectiles: MutableList<ProjectileEntity>,
        ship: ShipState,
        score: Int,
        rng: SplitMix64,
        dt: Float,
        events: MutableList<SimEvent>,
        nextId: () -> Int,
    ) {
        val spawned = mutableListOf<RaiderEntity>()
        for (i in raiders.indices) {
            val r = raiders[i]
            if (r.hitFlashTimer > 0f) {
                r.hitFlashTimer = (r.hitFlashTimer - dt).coerceAtLeast(0f)
            }

            when (r.kind) {
                RaiderKind.LARGE_SAUCER, RaiderKind.SMALL_SAUCER -> {
                    val isSmall = r.kind == RaiderKind.SMALL_SAUCER
                    r.aiTimer -= dt
                    if (r.aiTimer <= 0f) {
                        r.aiTimer = rng.nextRange(1.1f, 2.2f)
                        r.vy = rng.nextRange(-75f, 75f)
                    }
                    r.x = ToroidalMath.wrapX(r.x + r.vx * dt)
                    r.y = ToroidalMath.wrapY(r.y + r.vy * dt)

                    r.fireTimer -= dt
                    if (r.fireTimer <= 0f && ship.alive && ship.hyperspaceVanishTimer <= 0f) {
                        r.fireTimer = if (isSmall) 1.15f else 1.35f
                        val aimDeg = if (isSmall) {
                            val dx = ToroidalMath.toroidalDeltaX(r.x, ship.x)
                            val dy = ToroidalMath.toroidalDeltaY(r.y, ship.y)
                            val exact = ToroidalMath.angleDeg(dx, dy)
                            val spread = smallSaucerSpreadDeg(score)
                            ToroidalMath.normalizeAngleDeg(exact + rng.nextRange(-spread, spread))
                        } else {
                            rng.nextRange(0f, 360f)
                        }
                        projectiles.add(
                            ProjectileEntity(
                                id = nextId(),
                                x = r.x,
                                y = r.y,
                                vx = ToroidalMath.cosDeg(aimDeg) * ENEMY_SHOT_SPEED,
                                vy = ToroidalMath.sinDeg(aimDeg) * ENEMY_SHOT_SPEED,
                                angleDeg = aimDeg,
                                ttl = 1.45f,
                                fromPlayer = false,
                                damage = 1,
                                piercing = false,
                                isPlasma = false,
                                radius = 5f,
                            ),
                        )
                        events.add(SimEvent.EnemyShot)
                    }
                }

                RaiderKind.HUNTER_CLUSTER -> {
                    r.x = ToroidalMath.wrapX(r.x + r.vx * dt)
                    r.y = ToroidalMath.wrapY(r.y + r.vy * dt)
                    r.angleDeg = ToroidalMath.normalizeAngleDeg(r.angleDeg + 45f * dt)
                }

                RaiderKind.HUNTER_DRONE -> {
                    if (ship.alive && ship.hyperspaceVanishTimer <= 0f) {
                        val dx = ToroidalMath.toroidalDeltaX(r.x, ship.x)
                        val dy = ToroidalMath.toroidalDeltaY(r.y, ship.y)
                        val desired = ToroidalMath.angleDeg(dx, dy)
                        val delta = ToroidalMath.shortestAngleDeltaDeg(r.angleDeg, desired)
                        val maxTurn = HUNTER_DRONE_TURN_RATE * dt
                        val step = if (abs(delta) <= maxTurn) delta else sign(delta) * maxTurn
                        r.angleDeg = ToroidalMath.normalizeAngleDeg(r.angleDeg + step)
                    }
                    r.vx = ToroidalMath.cosDeg(r.angleDeg) * HUNTER_DRONE_SPEED
                    r.vy = ToroidalMath.sinDeg(r.angleDeg) * HUNTER_DRONE_SPEED
                    r.x = ToroidalMath.wrapX(r.x + r.vx * dt)
                    r.y = ToroidalMath.wrapY(r.y + r.vy * dt)
                }

                RaiderKind.MINE_LAYER -> {
                    r.x = ToroidalMath.wrapX(r.x + r.vx * dt)
                    r.y = ToroidalMath.wrapY(r.y + r.vy * dt)
                    if (r.minesRemaining > 0) {
                        r.fireTimer -= dt
                        if (r.fireTimer <= 0f) {
                            r.fireTimer = 2.0f
                            r.minesRemaining -= 1
                            spawned.add(
                                RaiderEntity(
                                    id = nextId(),
                                    kind = RaiderKind.SPACE_MINE,
                                    x = r.x,
                                    y = r.y,
                                    vx = 0f,
                                    vy = 0f,
                                    angleDeg = 0f,
                                    radius = 11f,
                                    hp = 1,
                                    fireTimer = 99f,
                                    armTimer = MINE_ARM_DELAY,
                                    armed = false,
                                ),
                            )
                            events.add(SimEvent.MineBeep(r.x, r.y))
                        }
                    }
                }

                RaiderKind.SPACE_MINE -> {
                    if (!r.armed) {
                        r.armTimer -= dt
                        if (r.armTimer <= 0f) {
                            r.armed = true
                            r.armTimer = 0f
                            events.add(SimEvent.MineBeep(r.x, r.y))
                        }
                    }
                    r.angleDeg = ToroidalMath.normalizeAngleDeg(r.angleDeg + 30f * dt)
                }
            }
        }
        if (spawned.isNotEmpty()) {
            raiders.addAll(spawned)
        }
    }
}
