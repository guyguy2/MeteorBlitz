package com.happypuppy.astroblaster.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class AsteroidMaterialAndSplitTest {

    @Test
    fun asteroidStatsMatchDesignTable() {
        assertEquals(34f, AsteroidSystem.radiusFor(RockSize.LARGE), 0.01f)
        assertEquals(21f, AsteroidSystem.radiusFor(RockSize.MEDIUM), 0.01f)
        assertEquals(12f, AsteroidSystem.radiusFor(RockSize.SMALL), 0.01f)

        assertEquals(1, AsteroidSystem.hpFor(RockSize.LARGE, RockMaterial.BASALT))
        assertEquals(2, AsteroidSystem.hpFor(RockSize.LARGE, RockMaterial.FERRITE))
        assertEquals(2, AsteroidSystem.hpFor(RockSize.MEDIUM, RockMaterial.FERRITE))
        assertEquals(1, AsteroidSystem.hpFor(RockSize.SMALL, RockMaterial.FERRITE))

        assertEquals(20, AsteroidSystem.pointsFor(RockSize.LARGE, RockMaterial.BASALT))
        assertEquals(30, AsteroidSystem.pointsFor(RockSize.LARGE, RockMaterial.FERRITE))
        assertEquals(50, AsteroidSystem.pointsFor(RockSize.MEDIUM, RockMaterial.CRYO))
        assertEquals(75, AsteroidSystem.pointsFor(RockSize.MEDIUM, RockMaterial.FERRITE))
        assertEquals(100, AsteroidSystem.pointsFor(RockSize.SMALL, RockMaterial.BASALT))
        assertEquals(150, AsteroidSystem.pointsFor(RockSize.SMALL, RockMaterial.FERRITE))
    }

    @Test
    fun cryoMovesFasterAndFerriteMovesSlowerThanBasalt() {
        val basalt = AsteroidSystem.baseSpeedFor(RockSize.LARGE, RockMaterial.BASALT)
        val cryo = AsteroidSystem.baseSpeedFor(RockSize.LARGE, RockMaterial.CRYO)
        val ferrite = AsteroidSystem.baseSpeedFor(RockSize.LARGE, RockMaterial.FERRITE)

        assertEquals(48f, basalt, 0.01f)
        assertEquals(60f, cryo, 0.01f)
        assertEquals(40.8f, ferrite, 0.01f)
        assertTrue(cryo > basalt && basalt > ferrite)
    }

    @Test
    fun wavePerimeterSpawnMaintainsMinimum170UnitShipClearance() {
        val rng = SplitMix64(12345L)
        var nextId = 1
        val rocks = AsteroidSystem.spawnWaveAsteroids(
            count = 12,
            shipX = 480f,
            shipY = 242f,
            mode = GameMode.SUPER_BLASTER,
            basaltWeight = 0.5f,
            cryoWeight = 0.25f,
            speedMul = 1f,
            rng = rng,
            nextId = { nextId++ },
        )
        assertEquals(12, rocks.size)
        for (rock in rocks) {
            val d = ToroidalMath.toroidalDist(480f, 242f, rock.x, rock.y)
            assertTrue("Asteroid spawned too close ($d < 170)", d >= AsteroidSystem.MIN_SPAWN_DIST)
        }
    }

    @Test
    fun classicModeSpawnsBasaltExclusively() {
        val rng = SplitMix64(999L)
        var nextId = 1
        val rocks = AsteroidSystem.spawnWaveAsteroids(
            count = 20,
            shipX = 480f,
            shipY = 242f,
            mode = GameMode.CLASSIC_1979,
            basaltWeight = 0.2f,
            cryoWeight = 0.4f,
            speedMul = 1f,
            rng = rng,
            nextId = { nextId++ },
        )
        assertTrue(rocks.all { it.material == RockMaterial.BASALT })
    }

    @Test
    fun largeAndMediumSplitsSeparateCleanlyAndSmallVaporizes() {
        val rng = SplitMix64(42L)
        var nextId = 10
        val parent = AsteroidEntity(
            id = 1, x = 400f, y = 240f, vx = 40f, vy = 10f,
            angleDeg = 0f, spinDegPerSec = 20f,
            size = RockSize.LARGE, material = RockMaterial.CRYO,
            hp = 1, maxHp = 1, radius = 34f,
        )
        val mediumKids = AsteroidSystem.splitAsteroid(parent, hitVx = 560f, hitVy = 0f, speedMul = 1f, rng = rng, nextId = { nextId++ })
        assertEquals(2, mediumKids.size)
        assertTrue(mediumKids.all { it.size == RockSize.MEDIUM && it.material == RockMaterial.CRYO })
        val sepDist = hypot(mediumKids[0].x - mediumKids[1].x, mediumKids[0].y - mediumKids[1].y)
        assertTrue("Child fragments should spawn offset >= 18u apart, was $sepDist", sepDist >= 18f)

        val smallKids = AsteroidSystem.splitAsteroid(mediumKids[0], hitVx = 0f, hitVy = 560f, speedMul = 1f, rng = rng, nextId = { nextId++ })
        assertEquals(2, smallKids.size)
        assertTrue(smallKids.all { it.size == RockSize.SMALL })

        val zeroKids = AsteroidSystem.splitAsteroid(smallKids[0], hitVx = 560f, hitVy = 0f, speedMul = 1f, rng = rng, nextId = { nextId++ })
        assertTrue(zeroKids.isEmpty())
    }

    @Test
    fun ferriteFirstHitEmitsClangAndSurvivesThenSplitsOnSecondHit() {
        val engine = AstroEngine(101L)
        engine.sim.startNewMission(GameMode.SUPER_BLASTER)
        engine.sim.asteroids.clear()
        engine.sim.ship.invulnTimer = 0f
        engine.sim.asteroids.add(
            AsteroidEntity(
                id = 500, x = 620f, y = 242f, vx = 0f, vy = 0f,
                angleDeg = 0f, spinDegPerSec = 0f,
                size = RockSize.LARGE, material = RockMaterial.FERRITE,
                hp = 2, maxHp = 2, radius = 34f,
            ),
        )
        engine.sim.projectiles.add(
            ProjectileEntity(
                id = 501, x = 610f, y = 242f, vx = 560f, vy = 0f, angleDeg = 0f,
                ttl = 0.8f, fromPlayer = true, damage = 1, piercing = false, isPlasma = false,
            ),
        )

        val events = mutableListOf<SimEvent>()
        val input = InputState()
        repeat(5) { engine.stepSingleTick(input) }
        engine.drainEvents(events)

        assertTrue("Hit 1 should emit FerriteClang", events.any { it is SimEvent.FerriteClang })
        assertEquals(1, engine.sim.asteroids.size)
        assertEquals(1, engine.sim.asteroids[0].hp)

        // Second shot destroys & splits into 2 Medium Ferrite rocks.
        engine.sim.projectiles.add(
            ProjectileEntity(
                id = 502, x = 610f, y = 242f, vx = 560f, vy = 0f, angleDeg = 0f,
                ttl = 0.8f, fromPlayer = true, damage = 1, piercing = false, isPlasma = false,
            ),
        )
        repeat(5) { engine.stepSingleTick(input) }
        engine.drainEvents(events)
        assertEquals(2, engine.sim.asteroids.size)
        assertTrue(engine.sim.asteroids.all { it.size == RockSize.MEDIUM && it.material == RockMaterial.FERRITE })
    }

    @Test
    fun cryoAsteroidDestructionEmitsCryoShatterEvent() {
        val engine = AstroEngine(202L)
        engine.sim.startNewMission(GameMode.SUPER_BLASTER)
        engine.sim.asteroids.clear()
        engine.sim.asteroids.add(
            AsteroidEntity(
                id = 600, x = 600f, y = 242f, vx = 0f, vy = 0f,
                angleDeg = 0f, spinDegPerSec = 0f,
                size = RockSize.SMALL, material = RockMaterial.CRYO,
                hp = 1, maxHp = 1, radius = 12f,
            ),
        )
        engine.sim.projectiles.add(
            ProjectileEntity(
                id = 601, x = 595f, y = 242f, vx = 560f, vy = 0f, angleDeg = 0f,
                ttl = 0.8f, fromPlayer = true, damage = 1, piercing = false, isPlasma = false,
            ),
        )
        val events = mutableListOf<SimEvent>()
        repeat(5) { engine.stepSingleTick(InputState()) }
        engine.drainEvents(events)
        assertTrue(events.any { it is SimEvent.CryoShatter })
    }
}
