package com.happypuppy.astroblaster.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RaiderAiAndHeartbeatTest {

    @Test
    fun smallSaucerAimErrorTightensWithScore() {
        val lowSpread = RaiderAiSystem.smallSaucerSpreadDeg(0)
        val midSpread = RaiderAiSystem.smallSaucerSpreadDeg(17_500)
        val highSpread = RaiderAiSystem.smallSaucerSpreadDeg(35_000)
        val cappedSpread = RaiderAiSystem.smallSaucerSpreadDeg(90_000)

        assertEquals(14f, lowSpread, 0.01f)
        assertEquals(8.25f, midSpread, 0.01f)
        assertEquals(2.5f, highSpread, 0.01f)
        assertEquals(2.5f, cappedSpread, 0.01f)
    }

    @Test
    fun antiLurkSpawnsSmallSaucerWhenTwoOrFewerRocksRemainPast14Seconds() {
        val engine = AstroEngine(505L)
        engine.sim.startNewMission(GameMode.CLASSIC_1979)
        engine.sim.asteroids.clear()
        engine.sim.asteroids.add(
            AsteroidEntity(
                id = 10, x = 100f, y = 100f, vx = 10f, vy = 0f, angleDeg = 0f, spinDegPerSec = 0f,
                size = RockSize.SMALL, material = RockMaterial.BASALT, hp = 1, maxHp = 1, radius = 12f,
            ),
        )
        engine.sim.ship.invulnTimer = 0f

        // Step 14.5 seconds without shooting the last rock.
        val input = InputState()
        repeat(14 * 60 + 30) {
            engine.stepSingleTick(input)
        }
        assertTrue(
            "Anti-lurk should have spawned a SMALL_SAUCER",
            engine.sim.raiders.any { it.kind == RaiderKind.SMALL_SAUCER },
        )
    }

    @Test
    fun hunterClusterSplitsIntoThreeTurningHunterDrones() {
        val engine = AstroEngine(606L)
        engine.sim.startNewMission(GameMode.SUPER_BLASTER)
        engine.sim.asteroids.clear()
        engine.sim.raiders.add(
            RaiderEntity(
                id = 700, kind = RaiderKind.HUNTER_CLUSTER,
                x = 620f, y = 242f, vx = 0f, vy = 0f, angleDeg = 0f,
                radius = 18f, hp = 1, fireTimer = 99f,
            ),
        )
        engine.sim.projectiles.add(
            ProjectileEntity(
                id = 701, x = 610f, y = 242f, vx = 560f, vy = 0f, angleDeg = 0f,
                ttl = 0.8f, fromPlayer = true, damage = 1, piercing = false, isPlasma = false,
            ),
        )

        repeat(4) { engine.stepSingleTick(InputState()) }
        val drones = engine.sim.raiders.filter { it.kind == RaiderKind.HUNTER_DRONE }
        assertEquals(3, drones.size)

        // Verify drones steer toward player smoothly across 0.5s.
        val beforeAngles = drones.map { it.angleDeg }
        repeat(30) { engine.stepSingleTick(InputState()) }
        val afterAngles = engine.sim.raiders.filter { it.kind == RaiderKind.HUNTER_DRONE }.map { it.angleDeg }
        assertTrue(beforeAngles != afterAngles)
    }

    @Test
    fun mineLayerDropsSpaceMinesThatArmAfterDelay() {
        val raiders = mutableListOf(
            RaiderEntity(
                id = 800, kind = RaiderKind.MINE_LAYER,
                x = 200f, y = 242f, vx = 85f, vy = 0f, angleDeg = 0f,
                radius = 18f, hp = 2, fireTimer = 0.05f, minesRemaining = 3,
            ),
        )
        val projectiles = mutableListOf<ProjectileEntity>()
        val events = mutableListOf<SimEvent>()
        val ship = ShipState()
        val rng = SplitMix64(111L)
        var nextId = 801

        // Step 0.1s -> drops first unarmed mine.
        repeat(6) {
            RaiderAiSystem.stepRaiders(raiders, projectiles, ship, 0, rng, 1f / 60f, events) { nextId++ }
        }
        val mine = raiders.firstOrNull { it.kind == RaiderKind.SPACE_MINE }
        assertTrue("Mine should be spawned", mine != null)
        assertFalse("Mine should initially be unarmed", mine!!.armed)

        // Step 1.3s -> mine arms cleanly.
        repeat(80) {
            RaiderAiSystem.stepRaiders(raiders, projectiles, ship, 0, rng, 1f / 60f, events) { nextId++ }
        }
        assertTrue("Mine should arm after 1.2s delay", mine.armed)
    }

    @Test
    fun asteroidCollidingWithSaucerDestroysSaucer() {
        val engine = AstroEngine(707L)
        engine.sim.startNewMission(GameMode.CLASSIC_1979)
        engine.sim.asteroids.clear()
        engine.sim.raiders.clear()

        engine.sim.asteroids.add(
            AsteroidEntity(
                id = 910, x = 200f, y = 120f, vx = 0f, vy = 0f, angleDeg = 0f, spinDegPerSec = 0f,
                size = RockSize.LARGE, material = RockMaterial.BASALT, hp = 1, maxHp = 1, radius = 34f,
            ),
        )
        engine.sim.raiders.add(
            RaiderEntity(
                id = 911, kind = RaiderKind.LARGE_SAUCER,
                x = 200f, y = 120f, vx = 115f, vy = 0f, angleDeg = 0f,
                radius = 18f, hp = 1, fireTimer = 2f,
            ),
        )
        val events = mutableListOf<SimEvent>()
        engine.stepSingleTick(InputState())
        engine.drainEvents(events)

        assertTrue("Saucer should be destroyed by colliding asteroid", engine.sim.raiders.isEmpty())
        assertTrue(events.any { it is SimEvent.SaucerDestroyed })
    }
}
