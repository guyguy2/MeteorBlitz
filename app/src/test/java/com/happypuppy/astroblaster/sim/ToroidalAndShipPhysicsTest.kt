package com.happypuppy.astroblaster.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class ToroidalAndShipPhysicsTest {

    @Test
    fun wrapXAndWrapYKeepCoordinatesInsideArena() {
        assertEquals(0f, ToroidalMath.wrapX(960f), 0.001f)
        assertEquals(950f, ToroidalMath.wrapX(-10f), 0.001f)
        assertEquals(0f, ToroidalMath.wrapY(484f), 0.001f)
        assertEquals(474f, ToroidalMath.wrapY(-10f), 0.001f)
    }

    @Test
    fun shortestToroidalDeltaCrossesSeamCorrectly() {
        assertEquals(20f, ToroidalMath.toroidalDeltaX(950f, 10f), 0.001f)
        assertEquals(-20f, ToroidalMath.toroidalDeltaX(10f, 950f), 0.001f)
        assertEquals(14f, ToroidalMath.toroidalDeltaY(478f, 8f), 0.001f)
        assertEquals(20f, ToroidalMath.toroidalDist(950f, 242f, 10f, 242f), 0.001f)
    }

    @Test
    fun classicModePreservesMomentumFarLongerThanSuperBlaster() {
        val classicShip = ShipState(vx = 200f, vy = 0f)
        val deluxeShip = ShipState(vx = 200f, vy = 0f)
        val idleInput = InputState()

        repeat(60) {
            ShipPhysics.stepShipMotion(classicShip, idleInput, GameMode.CLASSIC_1979, 1f / 60f)
            ShipPhysics.stepShipMotion(deluxeShip, idleInput, GameMode.SUPER_BLASTER, 1f / 60f)
        }

        assertTrue("Classic 1979 should retain > 98% speed after 1s", classicShip.vx > 196f)
        assertTrue("Super Blaster should retain ~86% speed after 1s", deluxeShip.vx in 168f..176f)
        assertTrue(classicShip.vx > deluxeShip.vx)
    }

    @Test
    fun shipThrustRespectsSpeedCapAndWrapsAcrossBoundary() {
        val ship = ShipState(x = 955f, y = 242f, angleDeg = 0f)
        val thrust = InputState(thrustHeld = true)
        repeat(180) {
            ShipPhysics.stepShipMotion(ship, thrust, GameMode.SUPER_BLASTER, 1f / 60f)
        }
        val speed = hypot(ship.vx, ship.vy)
        assertTrue("Speed $speed should not exceed ${ShipPhysics.MAX_SPEED}", speed <= ShipPhysics.MAX_SPEED + 0.01f)
        assertTrue("Wrapped X ${ship.x} should stay in [0..960)", ship.x >= 0f && ship.x < ToroidalMath.ARENA_W)
    }

    @Test
    fun twinThrustStickRotatesTowardStickAngleAndAppliesThrust() {
        val ship = ShipState(angleDeg = 0f)
        val stickUp = InputState(stickActive = true, stickX = 0f, stickY = 1f)
        repeat(30) {
            ShipPhysics.stepShipMotion(ship, stickUp, GameMode.SUPER_BLASTER, 1f / 60f)
        }
        assertTrue("Ship should rotate toward 90 deg, was ${ship.angleDeg}", ship.angleDeg in 80f..100f)
        assertTrue("Ship should gain +Y velocity", ship.vy > 40f)
    }

    @Test
    fun safeCenterRespawnWaitsWhileCenterBlockedThenSpawnsWithInvulnerability() {
        val ship = ShipState(alive = false, respawnDelayTimer = 0.2f)
        val blockingRock = AsteroidEntity(
            id = 1, x = 480f, y = 242f, vx = 0f, vy = 0f, angleDeg = 0f,
            spinDegPerSec = 0f, size = RockSize.LARGE, material = RockMaterial.BASALT,
            hp = 1, maxHp = 1, radius = 34f,
        )
        val rocks = mutableListOf(blockingRock)

        // Advance 0.5s: delay finishes, but center is still blocked.
        repeat(30) {
            ShipPhysics.updateRespawn(ship, rocks, emptyList(), emptyList(), 1f / 60f)
        }
        assertFalse("Ship must wait while asteroid occupies center", ship.alive)

        // Move rock out of center -> ship spawns cleanly with invulnerability.
        blockingRock.x = 120f
        val spawned = ShipPhysics.updateRespawn(ship, rocks, emptyList(), emptyList(), 1f / 60f)
        assertTrue(spawned)
        assertTrue(ship.alive)
        assertEquals(ShipPhysics.INVULN_DURATION, ship.invulnTimer, 0.001f)
    }

    @Test
    fun safeCenterRespawnNudgesRocksOutAfterMaxWaitCap() {
        val ship = ShipState(alive = false, respawnDelayTimer = 0f)
        val rock = AsteroidEntity(
            id = 1, x = 490f, y = 242f, vx = 0f, vy = 0f, angleDeg = 0f,
            spinDegPerSec = 0f, size = RockSize.MEDIUM, material = RockMaterial.BASALT,
            hp = 1, maxHp = 1, radius = 21f,
        )
        val rocks = listOf(rock)

        var spawned = false
        repeat(220) {
            if (ShipPhysics.updateRespawn(ship, rocks, emptyList(), emptyList(), 1f / 60f)) {
                spawned = true
            }
        }
        assertTrue("Ship should respawn after max wait cap", spawned)
        assertTrue("Rock should be nudged outside safe center radius",
            ToroidalMath.toroidalDist(ShipPhysics.RESPAWN_X, ShipPhysics.RESPAWN_Y, rock.x, rock.y) >= ShipPhysics.RESPAWN_SAFE_RADIUS)
    }

    @Test
    fun heartbeatTempoAcceleratesAsRocksClearAndAlternatesPitch() {
        val hb = HeartbeatController()
        val fullInterval = hb.computeInterval(remainingUnits = 16, waveInitialUnits = 16)
        val midInterval = hb.computeInterval(remainingUnits = 8, waveInitialUnits = 16)
        val endInterval = hb.computeInterval(remainingUnits = 1, waveInitialUnits = 16)

        assertEquals(HeartbeatController.MAX_INTERVAL, fullInterval, 0.001f)
        assertEquals(HeartbeatController.MIN_INTERVAL, endInterval, 0.001f)
        assertTrue(fullInterval > midInterval && midInterval > endInterval)

        hb.reset(16)
        val events = mutableListOf<SimEvent>()
        repeat(150) {
            hb.step(remainingUnits = 1, waveInitialUnits = 16, active = true, dt = 1f / 60f, events = events)
        }
        val ticks = events.filterIsInstance<SimEvent.HeartbeatTick>()
        assertTrue("Expected multiple heartbeat ticks", ticks.size >= 8)
        assertFalse(ticks[0].highPitch)
        assertTrue(ticks[1].highPitch)
        assertFalse(ticks[2].highPitch)
    }

    @Test
    fun stickDeadzoneIgnoresJitterAndClassicRotationTurnsBothDirections() {
        val ship = ShipState(angleDeg = 0f)
        val tinyStick = InputState(stickActive = true, stickX = 0.05f, stickY = 0.05f)
        ShipPhysics.stepShipMotion(ship, tinyStick, GameMode.SUPER_BLASTER, 0.25f)
        assertEquals(0f, ship.angleDeg, 0.001f)
        assertFalse(ship.thrusting)

        ShipPhysics.stepShipMotion(ship, InputState(rotateLeft = true), GameMode.CLASSIC_1979, 0.5f)
        assertEquals(122.5f, ship.angleDeg, 0.05f)

        ShipPhysics.stepShipMotion(ship, InputState(rotateRight = true), GameMode.CLASSIC_1979, 0.5f)
        assertEquals(0f, ship.angleDeg, 0.05f)
    }
}
