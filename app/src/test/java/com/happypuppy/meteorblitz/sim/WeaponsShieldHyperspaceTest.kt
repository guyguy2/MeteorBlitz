package com.happypuppy.meteorblitz.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeaponsShieldHyperspaceTest {

    @Test
    fun classicModeEnforcesStrictFourShotSimultaneousCap() {
        val ship = ShipState()
        val projectiles = mutableListOf<ProjectileEntity>()
        val events = mutableListOf<SimEvent>()
        var id = 1

        repeat(10) {
            ship.fireCooldown = 0f
            WeaponAndUtilitySystem.tryFire(
                ship = ship,
                mode = GameMode.CLASSIC_1979,
                fireHeld = true,
                autoFire = false,
                projectiles = projectiles,
                events = events,
                nextId = { id++ },
            )
        }
        assertEquals(4, projectiles.size)
    }

    @Test
    fun superBlasterAllFourWeaponTiersAndOverdriveBuffBehaveCorrectly() {
        val ship = ShipState()
        val projectiles = mutableListOf<ProjectileEntity>()
        val events = mutableListOf<SimEvent>()
        var id = 1

        // Tier 1: 1 bolt
        ship.weaponTier = 1
        WeaponAndUtilitySystem.tryFire(ship, GameMode.SUPER_BLASTER, fireHeld = true, autoFire = false, projectiles, events) { id++ }
        assertEquals(1, projectiles.size)

        // Tier 2: 2 bolts
        projectiles.clear()
        ship.fireCooldown = 0f
        ship.weaponTier = 2
        WeaponAndUtilitySystem.tryFire(ship, GameMode.SUPER_BLASTER, fireHeld = true, autoFire = false, projectiles, events) { id++ }
        assertEquals(2, projectiles.size)

        // Tier 3: 3 spread bolts
        projectiles.clear()
        ship.fireCooldown = 0f
        ship.weaponTier = 3
        WeaponAndUtilitySystem.tryFire(ship, GameMode.SUPER_BLASTER, fireHeld = true, autoFire = false, projectiles, events) { id++ }
        assertEquals(3, projectiles.size)

        // Tier 4: piercing plasma core (2 dmg) + 2 side bolts
        projectiles.clear()
        ship.fireCooldown = 0f
        ship.weaponTier = 4
        WeaponAndUtilitySystem.tryFire(ship, GameMode.SUPER_BLASTER, fireHeld = true, autoFire = false, projectiles, events) { id++ }
        assertEquals(3, projectiles.size)
        assertTrue(projectiles.any { it.piercing && it.damage == 2 && it.isPlasma })

        // Overdrive cuts cooldown by 40% and raises speed to 640 u/s
        val normalCd = WeaponAndUtilitySystem.fireCooldownFor(GameMode.SUPER_BLASTER, 4, isOverdrive = false)
        val odCd = WeaponAndUtilitySystem.fireCooldownFor(GameMode.SUPER_BLASTER, 4, isOverdrive = true)
        assertEquals(normalCd * 0.60f, odCd, 0.001f)
    }

    @Test
    fun energyShieldDrainsRechargesRespectsLockoutFloorAndBouncesAsteroids() {
        val ship = ShipState(shieldEnergy = 20f)
        val heldInput = InputState(shieldHeld = true)

        // Hold for 0.6s -> depletes to 0 and locks out until >= 15 energy.
        repeat(40) {
            WeaponAndUtilitySystem.stepTimers(ship, GameMode.SUPER_BLASTER, heldInput, 1f / 60f)
        }
        assertEquals(0f, ship.shieldEnergy, 0.01f)
        assertTrue(ship.shieldLockedOut)
        assertFalse(ship.shieldActive)

        // Release and wait 0.8s cooldown + 0.5s recharge (~8 energy) -> still locked out.
        val release = InputState(shieldHeld = false)
        repeat(78) {
            WeaponAndUtilitySystem.stepTimers(ship, GameMode.SUPER_BLASTER, release, 1f / 60f)
        }
        assertTrue(ship.shieldEnergy < 15f)
        WeaponAndUtilitySystem.stepTimers(ship, GameMode.SUPER_BLASTER, heldInput, 1f / 60f)
        assertFalse("Shield must stay locked out below 15 energy", ship.shieldActive)

        // Finish recharging above 15 energy -> shield can re-engage.
        repeat(60) {
            WeaponAndUtilitySystem.stepTimers(ship, GameMode.SUPER_BLASTER, release, 1f / 60f)
        }
        assertTrue(ship.shieldEnergy >= 15f)
        assertFalse(ship.shieldLockedOut)

        // Test asteroid deflection bounce and 18 energy burst cost.
        ship.shieldEnergy = 50f
        ship.shieldActive = true
        val rock = AsteroidEntity(
            id = 7, x = ship.x + 30f, y = ship.y, vx = -40f, vy = 0f,
            angleDeg = 0f, spinDegPerSec = 0f,
            size = RockSize.LARGE, material = RockMaterial.BASALT, hp = 1, maxHp = 1, radius = 34f,
        )
        val events = mutableListOf<SimEvent>()
        val bounced = WeaponAndUtilitySystem.bounceAsteroidWithShield(ship, rock, events)
        assertTrue(bounced)
        assertEquals(32f, ship.shieldEnergy, 0.01f)
        assertTrue("Rock should be bounced outward in +X", rock.vx > 180f)
        assertTrue(events.any { it is SimEvent.ShieldBounce })
    }

    @Test
    fun hyperspaceVanishesRespectsCooldownAndOverloadsNearEightPercent() {
        val ship = ShipState()
        val input = InputState(hyperspacePressed = true)
        val events = mutableListOf<SimEvent>()

        assertTrue(WeaponAndUtilitySystem.tryHyperspace(ship, GameMode.CLASSIC_1979, input, events))
        assertTrue(ship.hyperspaceVanishTimer > 0f)
        assertFalse("Cooldown should block immediate second hyperspace",
            WeaponAndUtilitySystem.tryHyperspace(ship, GameMode.CLASSIC_1979, input, events))

        // Statistical check across 1000 jumps for ~8% overload chance.
        val rng = SplitMix64(777L)
        var overloads = 0
        repeat(1000) {
            val s = ShipState(hyperspaceVanishTimer = 0.01f)
            WeaponAndUtilitySystem.stepHyperspaceReentry(s, rng, 0.02f, mutableListOf()) {
                overloads += 1
            }
            assertTrue(s.x in 80f..880f && s.y in 60f..424f)
        }
        assertTrue("Expected ~80 overloads out of 1000, got $overloads", overloads in 45..120)
    }

    @Test
    fun novaSmartBombClearsEnemyShotsKillsSaucersAndDamagesBoss() {
        val engine = AstroEngine(303L)
        engine.sim.startNewMission(GameMode.SUPER_BLASTER, startSector = 1, startWave = 4)
        engine.sim.ship.invulnTimer = 0f
        engine.sim.ship.novaBombs = 1
        engine.sim.raiders.add(RaiderAiSystem.spawnSaucer(small = true, rng = engine.sim.rng) { 900 })
        engine.sim.projectiles.add(
            ProjectileEntity(
                id = 901, x = 200f, y = 200f, vx = 100f, vy = 0f, angleDeg = 0f,
                ttl = 2f, fromPlayer = false, damage = 1, piercing = false, isPlasma = false,
            ),
        )
        val initialBossHp = engine.sim.boss!!.hp

        engine.stepSingleTick(InputState(novaPressed = true))
        assertEquals(0, engine.sim.ship.novaBombs)
        assertTrue(engine.sim.novaWave.active)
        assertTrue(engine.sim.raiders.isEmpty())
        assertTrue(engine.sim.projectiles.none { !it.fromPlayer })
        assertEquals(initialBossHp - WeaponAndUtilitySystem.NOVA_BOSS_DAMAGE, engine.sim.boss!!.hp)
    }

    @Test
    fun comboMultiplierCapsAtEightAndDowngradesWeaponOnHullHit() {
        val engine = AstroEngine(404L)
        engine.sim.startNewMission(GameMode.SUPER_BLASTER)
        engine.sim.ship.weaponTier = 3
        engine.sim.ship.invulnTimer = 0f
        engine.sim.asteroids.clear()

        repeat(10) {
            WeaponAndUtilitySystem.registerKill(engine.sim.ship, GameMode.SUPER_BLASTER)
        }
        assertEquals(8, engine.sim.ship.comboMultiplier)

        // Collide with asteroid without shield -> loses 1 life, drops weaponTier 3->2, resets combo to 1.
        engine.sim.asteroids.add(
            AsteroidEntity(
                id = 950, x = engine.sim.ship.x, y = engine.sim.ship.y, vx = 0f, vy = 0f,
                angleDeg = 0f, spinDegPerSec = 0f, size = RockSize.SMALL, material = RockMaterial.BASALT,
                hp = 1, maxHp = 1, radius = 12f,
            ),
        )
        engine.stepSingleTick(InputState())
        assertEquals(2, engine.sim.lives)
        assertEquals(2, engine.sim.ship.weaponTier)
        assertEquals(1, engine.sim.ship.comboMultiplier)
    }

    @Test
    fun comboResetsAfterDecayWindowAndOverdriveRaisesProjectileSpeed() {
        val ship = ShipState(overdriveTimer = 5.0f, comboMultiplier = 4, comboTimer = 0.5f)
        val projectiles = mutableListOf<ProjectileEntity>()
        WeaponAndUtilitySystem.tryFire(
            ship = ship,
            mode = GameMode.SUPER_BLASTER,
            fireHeld = true,
            autoFire = false,
            projectiles = projectiles,
            events = mutableListOf(),
            nextId = { 1 },
        )
        assertEquals(1, projectiles.size)
        assertEquals(WeaponAndUtilitySystem.OVERDRIVE_SHOT_SPEED, projectiles[0].vx, 0.1f)

        repeat(36) {
            WeaponAndUtilitySystem.stepTimers(ship, GameMode.SUPER_BLASTER, InputState(), 1f / 60f)
        }
        assertEquals(1, ship.comboMultiplier)
    }

    @Test
    fun shieldAbsorbsEnemyShotAndDropsExpireAfterTenSeconds() {
        val engine = AstroEngine(444L)
        engine.sim.startNewMission(GameMode.SUPER_BLASTER)
        engine.sim.asteroids.clear()
        engine.sim.ship.invulnTimer = 0f
        engine.sim.ship.shieldActive = true
        engine.sim.ship.shieldEnergy = 80f

        engine.sim.projectiles.add(
            ProjectileEntity(
                id = 999, x = engine.sim.ship.x, y = engine.sim.ship.y, vx = 0f, vy = 0f,
                angleDeg = 0f, ttl = 2f, fromPlayer = false, damage = 1, piercing = false, isPlasma = false,
            ),
        )
        engine.sim.drops.add(
            DropEntity(id = 998, type = DropType.SCORE_GEM, x = 100f, y = 100f, vx = 20f, vy = 0f, ttl = 0.05f),
        )
        val events = mutableListOf<SimEvent>()
        repeat(5) { engine.stepSingleTick(InputState(shieldHeld = true)) }
        engine.drainEvents(events)

        assertTrue(engine.sim.ship.alive)
        assertEquals(3, engine.sim.lives)
        assertTrue(engine.sim.projectiles.none { !it.fromPlayer })
        assertTrue(engine.sim.drops.isEmpty())
        assertTrue(events.any { it is SimEvent.ShieldBounce })
    }

    @Test
    fun classicHyperspaceOverloadOnLastLifeAbortsTickBeforePostDeathScoring() {
        // Find a deterministic seed where the very next SplitMix64 hyperspace reentry overloads.
        var overloadSeed = -1L
        for (candidate in 1L..500L) {
            val probe = SplitMix64(candidate)
            // Start mission consumes some RNG; mirror by testing on a fresh engine.
            val probeEngine = AstroEngine(candidate)
            probeEngine.sim.startNewMission(GameMode.CLASSIC_1979)
            probeEngine.sim.lives = 1
            probeEngine.sim.asteroids.clear()
            probeEngine.sim.ship.hyperspaceVanishTimer = 0.005f
            probeEngine.stepSingleTick(InputState())
            if (probeEngine.sim.phase == GamePhase.GAME_OVER) {
                overloadSeed = candidate
                break
            }
        }
        assertTrue("Should find a deterministic hyperspace overload seed", overloadSeed > 0L)

        val engine = AstroEngine(overloadSeed)
        engine.sim.startNewMission(GameMode.CLASSIC_1979)
        engine.sim.lives = 1
        engine.sim.score = 9_950
        engine.sim.nextExtraLifeScore = 10_000
        engine.sim.asteroids.clear()
        // Place a rock and player projectile already overlapping so scoring would fire if tick didn't abort.
        engine.sim.asteroids.add(
            AsteroidEntity(
                id = 5001, x = 200f, y = 200f, vx = 0f, vy = 0f, angleDeg = 0f, spinDegPerSec = 0f,
                size = RockSize.SMALL, material = RockMaterial.BASALT, hp = 1, maxHp = 1, radius = 14f,
            ),
        )
        engine.sim.projectiles.add(
            ProjectileEntity(
                id = 5002, x = 200f, y = 200f, vx = 0f, vy = 0f, angleDeg = 0f,
                ttl = 0.5f, fromPlayer = true, damage = 1, piercing = false, isPlasma = false,
            ),
        )
        engine.sim.ship.hyperspaceVanishTimer = 0.005f

        engine.stepSingleTick(InputState())

        assertEquals(GamePhase.GAME_OVER, engine.sim.phase)
        assertEquals("Post-death scoring must not grant an extra life", 0, engine.sim.lives)
        assertEquals("Post-death projectile collisions must not add score", 9_950, engine.sim.score)
    }
}
