package com.happypuppy.meteorblitz.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SectorBossAndWarpTest {

    @Test
    fun allFourSectorBossesInitializeWithDistinctMechanics() {
        val b1 = BossAndWarpSystem.createBoss(BossKind.IRONCLAD_HARVESTER, 1f)
        assertEquals(42, b1.maxHp)
        assertEquals(2, b1.turrets.size)

        val b2 = BossAndWarpSystem.createBoss(BossKind.CRYO_PRISM_CORE, 1f)
        assertEquals(56, b2.maxHp)

        val b3 = BossAndWarpSystem.createBoss(BossKind.DREADNOUGHT_SAUCER, 1f)
        assertEquals(72, b3.maxHp)

        val b4 = BossAndWarpSystem.createBoss(BossKind.APEX_GRAVITY_WELL, 1f)
        assertEquals(92, b4.maxHp)
        assertEquals(3, b4.pylons.size)
        assertTrue(BossAndWarpSystem.hasActivePylons(b4))
    }

    @Test
    fun apexGravityWellCoreIsProtectedUntilAllThreePylonsAreDestroyed() {
        val engine = AstroEngine(808L)
        engine.sim.startNewMission(GameMode.SUPER_BLASTER, startSector = 4, startWave = 4)
        val boss = engine.sim.boss!!
        assertEquals(BossKind.APEX_GRAVITY_WELL, boss.kind)

        // Direct shot on core while pylons exist should clang without hurting core HP.
        engine.sim.projectiles.add(
            ProjectileEntity(
                id = 1200, x = boss.x, y = boss.y - 10f, vx = 0f, vy = 560f, angleDeg = 90f,
                ttl = 0.5f, fromPlayer = true, damage = 5, piercing = false, isPlasma = false,
            ),
        )
        val events = mutableListOf<SimEvent>()
        repeat(3) { engine.stepSingleTick(InputState()) }
        engine.drainEvents(events)
        assertEquals(boss.maxHp, boss.hp)
        assertTrue(events.any { it is SimEvent.FerriteClang })

        // Destroy all 3 pylons -> core becomes vulnerable.
        boss.pylons.forEach { it.hp = 0 }
        assertFalse(BossAndWarpSystem.hasActivePylons(boss))
        engine.sim.projectiles.add(
            ProjectileEntity(
                id = 1201, x = boss.x, y = boss.y - 10f, vx = 0f, vy = 560f, angleDeg = 90f,
                ttl = 0.5f, fromPlayer = true, damage = 5, piercing = false, isPlasma = false,
            ),
        )
        repeat(3) { engine.stepSingleTick(InputState()) }
        assertEquals(boss.maxHp - 5, boss.hp)
    }

    @Test
    fun ironcladHarvesterEjectsMediumBasaltAndTransitionsToSectorClearWhenDefeated() {
        val engine = AstroEngine(809L)
        engine.sim.startNewMission(GameMode.SUPER_BLASTER, startSector = 1, startWave = 4)
        val boss = engine.sim.boss!!
        boss.secondaryTimer = 0.02f
        repeat(3) { engine.stepSingleTick(InputState()) }
        assertTrue("Harvester should eject a medium Basalt rock",
            engine.sim.asteroids.any { it.size == RockSize.MEDIUM && it.material == RockMaterial.BASALT })

        // Defeat boss and clear remaining rock.
        engine.sim.asteroids.clear()
        boss.hp = 1
        engine.sim.projectiles.add(
            ProjectileEntity(
                id = 1300, x = boss.x, y = boss.y - 10f, vx = 0f, vy = 560f, angleDeg = 90f,
                ttl = 0.5f, fromPlayer = true, damage = 2, piercing = false, isPlasma = false,
            ),
        )
        repeat(60) { engine.stepSingleTick(InputState()) }
        assertEquals(GamePhase.SECTOR_CLEAR, engine.sim.phase)
    }

    @Test
    fun warpTunnelHasZeroLifeLossOnGateHitAndAwardsNovaAtEightCores() {
        val engine = AstroEngine(810L)
        engine.sim.startNewMission(GameMode.SUPER_BLASTER, startSector = 1, startWave = 4)
        engine.sim.phase = GamePhase.SECTOR_CLEAR
        engine.sim.continueFromSectorClear()
        assertEquals(GamePhase.WARP_TUNNEL, engine.sim.phase)
        assertEquals(18.0f, engine.sim.warpTunnel.timeRemaining, 0.01f)

        val initialLives = engine.sim.lives
        // Spawn a barrier gate directly onto the ship -> zero life loss.
        engine.sim.warpTunnel.entities.add(
            WarpEntity(
                id = 1400, kind = WarpEntityKind.BARRIER_GATE,
                x = engine.sim.ship.x, y = engine.sim.ship.y,
                zDepth = 0.5f, speedZ = 0f, radius = 34f, width = 96f, height = 24f,
            ),
        )
        engine.stepSingleTick(InputState())
        assertEquals(initialLives, engine.sim.lives)
        assertFalse(engine.sim.warpTunnel.streakActive)

        // Collect 8 Bonus Cores -> awards +1 Nova Bomb and +4,000 pts.
        repeat(8) { idx ->
            engine.sim.warpTunnel.entities.add(
                WarpEntity(
                    id = 1500 + idx, kind = WarpEntityKind.BONUS_CORE,
                    x = engine.sim.ship.x, y = engine.sim.ship.y,
                    zDepth = 0.5f, speedZ = 0f, radius = 22f,
                ),
            )
            engine.stepSingleTick(InputState())
        }
        assertEquals(8, engine.sim.warpTunnel.coresCollected)
        assertTrue(engine.sim.warpTunnel.novaAwarded)
        assertEquals(2, engine.sim.ship.novaBombs)
        assertEquals(4000, engine.sim.warpTunnel.bonusScoreEarned)
    }

    @Test
    fun warpTunnelEndsAtEighteenSecondsAndAdvancesToNextSectorOrLoopTwo() {
        val engine = AstroEngine(811L)
        engine.sim.startNewMission(GameMode.SUPER_BLASTER, startSector = 4, startWave = 4, startLoop = 1)
        engine.sim.enterWarpTunnel()

        // Run full 18 seconds of warp tunnel.
        repeat(18 * 60 + 5) {
            engine.stepSingleTick(InputState())
        }
        assertEquals(GamePhase.WARP_SUMMARY, engine.sim.phase)

        engine.sim.continueFromWarpSummary()
        assertEquals(GamePhase.PLAYING, engine.sim.phase)
        assertEquals(1, engine.sim.sector)
        assertEquals(1, engine.sim.wave)
        assertEquals(2, engine.sim.loop)

        // Verify Loop 2+ boss HP & asteroid speed scaling.
        val loop1Wave = SectorCatalog.configFor(GameMode.SUPER_BLASTER, sector = 2, wave = 4, loop = 1)
        val loop2Wave = SectorCatalog.configFor(GameMode.SUPER_BLASTER, sector = 2, wave = 4, loop = 2)
        assertEquals(1.0f, loop1Wave.speedMul, 0.001f)
        assertEquals(1.15f, loop2Wave.speedMul, 0.001f)
        assertEquals(1.20f, loop2Wave.bossHpMul, 0.001f)
    }

    @Test
    fun extraLivesAwardAtThresholdAndCapAtFive() {
        val engine = AstroEngine(812L)
        engine.sim.startNewMission(GameMode.CLASSIC_1979)
        assertEquals(3, engine.sim.lives)

        // Simulate scoring 50,000 points via Warp Tunnel core pickups or wave destruction.
        engine.sim.enterWarpTunnel()
        repeat(100) { idx ->
            engine.sim.warpTunnel.entities.add(
                WarpEntity(
                    id = 2000 + idx, kind = WarpEntityKind.BONUS_CORE,
                    x = engine.sim.ship.x, y = engine.sim.ship.y,
                    zDepth = 0.5f, speedZ = 0f, radius = 22f,
                ),
            )
            engine.stepSingleTick(InputState())
        }
        assertEquals(50_000, engine.sim.score)
        assertEquals(5, engine.sim.lives)
    }

    @Test
    fun cryoPrismCyclesCrystalShieldAndDreadnoughtLaunchesDrones() {
        val engine = AstroEngine(813L)
        engine.sim.startNewMission(GameMode.SUPER_BLASTER, startSector = 2, startWave = 4)
        val prism = engine.sim.boss!!
        assertEquals(BossKind.CRYO_PRISM_CORE, prism.kind)
        prism.shieldWindowTimer = 4.5f
        engine.stepSingleTick(InputState())
        assertTrue("Cryo Prism should activate cycling crystal shield", prism.shieldActive)

        engine.sim.startNewMission(GameMode.SUPER_BLASTER, startSector = 3, startWave = 4)
        val dreadnought = engine.sim.boss!!
        assertEquals(BossKind.DREADNOUGHT_SAUCER, dreadnought.kind)
        dreadnought.secondaryTimer = 0.02f
        repeat(3) { engine.stepSingleTick(InputState()) }
        assertTrue(
            "Dreadnought should launch Hunter micro-drones",
            engine.sim.raiders.any { it.kind == RaiderKind.HUNTER_DRONE },
        )
    }

    @Test
    fun warpCrystalPodAwards250PointsAndArmedSpaceMineExplodesOnShipContact() {
        val engine = AstroEngine(814L)
        engine.sim.startNewMission(GameMode.SUPER_BLASTER)
        engine.sim.enterWarpTunnel()
        engine.sim.warpTunnel.entities.add(
            WarpEntity(
                id = 3001, kind = WarpEntityKind.CRYSTAL_POD,
                x = engine.sim.ship.x, y = engine.sim.ship.y + 80f,
                zDepth = 0.5f, speedZ = 0f, radius = 22f,
            ),
        )
        repeat(15) {
            engine.stepSingleTick(InputState(fireHeld = true))
        }
        assertEquals(1, engine.sim.warpTunnel.crystalsDestroyed)
        assertEquals(BossAndWarpSystem.WARP_CRYSTAL_POD_PTS, engine.sim.warpTunnel.bonusScoreEarned)

        // Armed Space Mine triggers MineExplode and kills unshielded ship.
        engine.sim.startNewMission(GameMode.SUPER_BLASTER, startSector = 2, startWave = 1)
        engine.sim.asteroids.clear()
        engine.sim.ship.invulnTimer = 0f
        engine.sim.raiders.add(
            RaiderEntity(
                id = 3002, kind = RaiderKind.SPACE_MINE,
                x = engine.sim.ship.x + 30f, y = engine.sim.ship.y,
                vx = 0f, vy = 0f, angleDeg = 0f, radius = 11f, hp = 1,
                fireTimer = 99f, armTimer = 0f, armed = true,
            ),
        )
        val events = mutableListOf<SimEvent>()
        engine.stepSingleTick(InputState())
        engine.drainEvents(events)
        assertFalse(engine.sim.ship.alive)
        assertTrue(events.any { it is SimEvent.MineExplode })
    }

    @Test
    fun defeatingBossWhileEnemyProjectilesAreActiveDoesNotThrowAndClearsHazards() {
        val engine = AstroEngine(815L)
        engine.sim.startNewMission(GameMode.SUPER_BLASTER, startSector = 1, startWave = 4)
        val boss = engine.sim.boss!!
        boss.hp = 1

        // Add active enemy projectiles in flight (reproduces F1 ConcurrentModificationException).
        engine.sim.projectiles.add(
            ProjectileEntity(
                id = 4001, x = 120f, y = 120f, vx = 80f, vy = 0f, angleDeg = 0f,
                ttl = 2.0f, fromPlayer = false, damage = 1, piercing = false, isPlasma = false,
            ),
        )
        engine.sim.projectiles.add(
            ProjectileEntity(
                id = 4002, x = 220f, y = 220f, vx = -60f, vy = 40f, angleDeg = 140f,
                ttl = 2.0f, fromPlayer = false, damage = 1, piercing = false, isPlasma = false,
            ),
        )
        // Also place an asteroid hit earlier in the same tick to verify split rocks do not leak after boss defeat.
        engine.sim.asteroids.add(
            AsteroidEntity(
                id = 4003, x = 260f, y = 260f, vx = 0f, vy = 0f, angleDeg = 0f, spinDegPerSec = 0f,
                size = RockSize.LARGE, material = RockMaterial.BASALT, hp = 1, maxHp = 1, radius = 34f,
            ),
        )
        engine.sim.projectiles.add(
            ProjectileEntity(
                id = 4004, x = 260f, y = 260f, vx = 0f, vy = 560f, angleDeg = 90f,
                ttl = 0.5f, fromPlayer = true, damage = 1, piercing = false, isPlasma = false,
            ),
        )
        // Killing player shot onto boss core.
        engine.sim.projectiles.add(
            ProjectileEntity(
                id = 4005, x = boss.x, y = boss.y, vx = 0f, vy = 560f, angleDeg = 90f,
                ttl = 0.5f, fromPlayer = true, damage = 2, piercing = false, isPlasma = false,
            ),
        )

        engine.stepSingleTick(InputState())
        assertEquals("Boss must be null after killing blow", null, engine.sim.boss)
        assertTrue("All enemy projectiles must be cleared on boss defeat", engine.sim.projectiles.none { !it.fromPlayer })
        assertTrue("No stray split asteroids may survive boss defeat", engine.sim.asteroids.isEmpty())
        assertTrue("No raiders may survive boss defeat", engine.sim.raiders.isEmpty())

        repeat(60) { engine.stepSingleTick(InputState()) }
        assertEquals(GamePhase.SECTOR_CLEAR, engine.sim.phase)
    }

    @Test
    fun dyingOnLastLifeDuringWaveClearWindowEndsInGameOverNotSectorClear() {
        val engine = AstroEngine(816L)
        engine.sim.startNewMission(GameMode.SUPER_BLASTER, startSector = 1, startWave = 4)
        engine.sim.lives = 1
        engine.sim.boss = null
        engine.sim.asteroids.clear()
        engine.sim.raiders.clear()
        engine.sim.ship.invulnTimer = 0f

        // Advance waveClearDelayTimer to 45/60s (~0.74999994f), one tick shy of crossing >= 0.75f.
        repeat(45) { engine.stepSingleTick(InputState()) }
        assertEquals(GamePhase.PLAYING, engine.sim.phase)

        // Place an armed space mine directly on the ship; on the next tick both death and wave clear threshold occur.
        engine.sim.raiders.add(
            RaiderEntity(
                id = 4100, kind = RaiderKind.SPACE_MINE,
                x = engine.sim.ship.x, y = engine.sim.ship.y,
                vx = 0f, vy = 0f, angleDeg = 0f, radius = 11f, hp = 1,
                fireTimer = 99f, armTimer = 0f, armed = true,
            ),
        )
        engine.stepSingleTick(InputState())

        assertEquals(0, engine.sim.lives)
        assertEquals(GamePhase.GAME_OVER, engine.sim.phase)
    }
}
