package com.happypuppy.astroblaster.sim

import kotlin.math.hypot

object AsteroidSystem {
    const val MIN_SPAWN_DIST = 170f
    const val SPLIT_OFFSET_PERP = 10f

    fun radiusFor(size: RockSize): Float = when (size) {
        RockSize.LARGE -> 34f
        RockSize.MEDIUM -> 21f
        RockSize.SMALL -> 12f
    }

    fun baseSpeedFor(size: RockSize, material: RockMaterial, speedMul: Float = 1f): Float {
        val tierSpeed = when (size) {
            RockSize.LARGE -> 48f
            RockSize.MEDIUM -> 78f
            RockSize.SMALL -> 118f
        }
        val matMul = when (material) {
            RockMaterial.BASALT -> 1.0f
            RockMaterial.CRYO -> 1.25f
            RockMaterial.FERRITE -> 0.85f
        }
        return tierSpeed * matMul * speedMul
    }

    fun hpFor(size: RockSize, material: RockMaterial): Int {
        if (material == RockMaterial.FERRITE && size != RockSize.SMALL) return 2
        return 1
    }

    fun pointsFor(size: RockSize, material: RockMaterial): Int {
        val base = when (size) {
            RockSize.LARGE -> 20
            RockSize.MEDIUM -> 50
            RockSize.SMALL -> 100
        }
        return if (material == RockMaterial.FERRITE) (base * 3) / 2 else base
    }

    fun unitValue(size: RockSize): Int = when (size) {
        RockSize.LARGE -> 4
        RockSize.MEDIUM -> 2
        RockSize.SMALL -> 1
    }

    fun totalRockUnits(asteroids: List<AsteroidEntity>): Int {
        var total = 0
        for (i in asteroids.indices) {
            total += unitValue(asteroids[i].size)
        }
        return total
    }

    fun spawnWaveAsteroids(
        count: Int,
        shipX: Float,
        shipY: Float,
        mode: GameMode,
        basaltWeight: Float,
        cryoWeight: Float,
        speedMul: Float,
        rng: SplitMix64,
        nextId: () -> Int,
    ): MutableList<AsteroidEntity> {
        val list = mutableListOf<AsteroidEntity>()
        val minDistSq = MIN_SPAWN_DIST * MIN_SPAWN_DIST

        repeat(count) {
            var sx = 0f
            var sy = 0f
            var found = false
            for (attempt in 0 until 32) {
                val edge = rng.nextInt(4)
                when (edge) {
                    0 -> {
                        sx = rng.nextRange(20f, ToroidalMath.ARENA_W - 20f)
                        sy = rng.nextRange(18f, 92f)
                    }
                    1 -> {
                        sx = rng.nextRange(20f, ToroidalMath.ARENA_W - 20f)
                        sy = rng.nextRange(ToroidalMath.ARENA_H - 92f, ToroidalMath.ARENA_H - 18f)
                    }
                    2 -> {
                        sx = rng.nextRange(18f, 110f)
                        sy = rng.nextRange(20f, ToroidalMath.ARENA_H - 20f)
                    }
                    else -> {
                        sx = rng.nextRange(ToroidalMath.ARENA_W - 110f, ToroidalMath.ARENA_W - 18f)
                        sy = rng.nextRange(20f, ToroidalMath.ARENA_H - 20f)
                    }
                }
                if (ToroidalMath.toroidalDistSq(shipX, shipY, sx, sy) >= minDistSq) {
                    found = true
                    break
                }
            }
            if (!found) {
                sx = ToroidalMath.wrapX(shipX + ToroidalMath.ARENA_W * 0.5f)
                sy = ToroidalMath.wrapY(shipY + ToroidalMath.ARENA_H * 0.5f)
            }

            val material = if (mode == GameMode.CLASSIC_1979) {
                RockMaterial.BASALT
            } else {
                val roll = rng.nextFloat()
                when {
                    roll < basaltWeight -> RockMaterial.BASALT
                    roll < basaltWeight + cryoWeight -> RockMaterial.CRYO
                    else -> RockMaterial.FERRITE
                }
            }

            val dirAngle = rng.nextRange(0f, 360f)
            val spd = baseSpeedFor(RockSize.LARGE, material, speedMul) * rng.nextRange(0.88f, 1.15f)
            val hp = hpFor(RockSize.LARGE, material)
            list.add(
                AsteroidEntity(
                    id = nextId(),
                    x = sx,
                    y = sy,
                    vx = ToroidalMath.cosDeg(dirAngle) * spd,
                    vy = ToroidalMath.sinDeg(dirAngle) * spd,
                    angleDeg = rng.nextRange(0f, 360f),
                    spinDegPerSec = rng.nextRange(-55f, 55f),
                    size = RockSize.LARGE,
                    material = material,
                    hp = hp,
                    maxHp = hp,
                    radius = radiusFor(RockSize.LARGE),
                ),
            )
        }
        return list
    }

    fun splitAsteroid(
        parent: AsteroidEntity,
        hitVx: Float,
        hitVy: Float,
        speedMul: Float,
        rng: SplitMix64,
        nextId: () -> Int,
    ): List<AsteroidEntity> {
        val childSize = when (parent.size) {
            RockSize.LARGE -> RockSize.MEDIUM
            RockSize.MEDIUM -> RockSize.SMALL
            RockSize.SMALL -> return emptyList()
        }

        val hitMag = hypot(hitVx, hitVy)
        val shotAngle = if (hitMag > 1e-3f) {
            ToroidalMath.angleDeg(hitVx, hitVy)
        } else {
            ToroidalMath.angleDeg(parent.vx, parent.vy)
        }

        val perpAngle = shotAngle + 90f
        val px = ToroidalMath.cosDeg(perpAngle)
        val py = ToroidalMath.sinDeg(perpAngle)

        val childHp = hpFor(childSize, parent.material)
        val childRadius = radiusFor(childSize)
        val results = ArrayList<AsteroidEntity>(2)

        for (side in -1..1 step 2) {
            val scatterDeg = side * rng.nextRange(32f, 58f)
            val impulseAngle = shotAngle + scatterDeg
            val impulseMag = rng.nextRange(55f, 95f) * speedMul *
                (if (parent.material == RockMaterial.CRYO) 1.15f else 1f)
            val cvx = parent.vx * 0.65f + ToroidalMath.cosDeg(impulseAngle) * impulseMag
            val cvy = parent.vy * 0.65f + ToroidalMath.sinDeg(impulseAngle) * impulseMag

            results.add(
                AsteroidEntity(
                    id = nextId(),
                    x = ToroidalMath.wrapX(parent.x + px * SPLIT_OFFSET_PERP * side),
                    y = ToroidalMath.wrapY(parent.y + py * SPLIT_OFFSET_PERP * side),
                    vx = cvx,
                    vy = cvy,
                    angleDeg = rng.nextRange(0f, 360f),
                    spinDegPerSec = rng.nextRange(-95f, 95f),
                    size = childSize,
                    material = parent.material,
                    hp = childHp,
                    maxHp = childHp,
                    radius = childRadius,
                ),
            )
        }
        return results
    }

    fun stepAsteroids(asteroids: List<AsteroidEntity>, dt: Float) {
        for (i in asteroids.indices) {
            val a = asteroids[i]
            a.x = ToroidalMath.wrapX(a.x + a.vx * dt)
            a.y = ToroidalMath.wrapY(a.y + a.vy * dt)
            a.angleDeg = ToroidalMath.normalizeAngleDeg(a.angleDeg + a.spinDegPerSec * dt)
            if (a.hitFlashTimer > 0f) {
                a.hitFlashTimer = (a.hitFlashTimer - dt).coerceAtLeast(0f)
            }
        }
    }
}
