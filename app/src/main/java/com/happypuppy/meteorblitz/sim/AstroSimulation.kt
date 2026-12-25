package com.happypuppy.meteorblitz.sim

import kotlin.math.roundToInt

class AstroSimulation(seed: Long = 0xA570_B1A5_731L) {
    val rng = SplitMix64(seed)

    var mode: GameMode = GameMode.SUPER_BLASTER
    var phase: GamePhase = GamePhase.READY
    var score: Int = 0
    var superBlasterHighScore: Int = 0
    var classicHighScore: Int = 0
    var highestSector: Int = 1
    var newBestThisRun: Boolean = false
    var lives: Int = 3
    var sector: Int = 1
    var wave: Int = 1
    var loop: Int = 1
    var nextExtraLifeScore: Int = 10_000

    val ship = ShipState()
    val asteroids = mutableListOf<AsteroidEntity>()
    val projectiles = mutableListOf<ProjectileEntity>()
    val raiders = mutableListOf<RaiderEntity>()
    val drops = mutableListOf<DropEntity>()
    var boss: BossEntity? = null
    val warpTunnel = WarpTunnelState()
    val novaWave = NovaWaveState()

    var autoFireEnabled: Boolean = false

    private val heartbeat = HeartbeatController()
    private var nextEntityId = 1
    private var waveInitialUnits = 16
    private var waveElapsed = 0f
    private var saucerSpawnTimer = RaiderAiSystem.LARGE_SAUCER_ENTRY_DELAY
    private var antiLurkTimer = 0f
    private var hunterSpawnTimer = 9.0f
    private var mineLayerSpawnTimer = 11.0f
    private var waveClearDelayTimer = 0f
    private var currentWaveConfig: WaveConfig = SectorCatalog.configFor(GameMode.SUPER_BLASTER, 1, 1, 1)

    fun currentHighScore(): Int =
        if (mode == GameMode.CLASSIC_1979) classicHighScore else superBlasterHighScore

    fun loadSaveData(save: AstroSaveData) {
        superBlasterHighScore = save.superBlasterHighScore.coerceAtLeast(0)
        classicHighScore = save.classicHighScore.coerceAtLeast(0)
        highestSector = save.highestSector.coerceIn(1, 99)
        autoFireEnabled = save.settings.autoFireEnabled
    }

    fun exportSaveData(settings: AstroSettings): AstroSaveData = AstroSaveData(
        superBlasterHighScore = superBlasterHighScore,
        classicHighScore = classicHighScore,
        highestSector = highestSector,
        settings = settings,
    )

    fun resetHighScores() {
        superBlasterHighScore = 0
        classicHighScore = 0
        highestSector = 1
        newBestThisRun = false
    }

    fun startNewMission(selectedMode: GameMode, startSector: Int = 1, startWave: Int = 1, startLoop: Int = 1) {
        mode = selectedMode
        phase = GamePhase.PLAYING
        score = 0
        newBestThisRun = false
        lives = 3
        sector = if (selectedMode == GameMode.CLASSIC_1979) 1 else startSector.coerceIn(1, SectorCatalog.SECTORS_PER_LOOP)
        wave = startWave.coerceAtLeast(1)
        loop = startLoop.coerceAtLeast(1)
        nextExtraLifeScore = 10_000

        ship.x = ShipPhysics.RESPAWN_X
        ship.y = ShipPhysics.RESPAWN_Y
        ship.vx = 0f
        ship.vy = 0f
        ship.angleDeg = 0f
        ship.alive = true
        ship.invulnTimer = ShipPhysics.INVULN_DURATION
        ship.respawnDelayTimer = 0f
        ship.respawnWaitTimer = 0f
        ship.hyperspaceVanishTimer = 0f
        ship.hyperspaceCooldown = 0f
        ship.thrusting = false
        ship.shieldActive = false
        ship.shieldEnergy = WeaponAndUtilitySystem.SHIELD_MAX
        ship.shieldCooldownTimer = 0f
        ship.shieldLockedOut = false
        ship.weaponTier = 1
        ship.overdriveTimer = 0f
        ship.fireCooldown = 0f
        ship.novaBombs = if (selectedMode == GameMode.SUPER_BLASTER) 1 else 0
        ship.comboMultiplier = 1
        ship.comboTimer = 0f
        ship.warpHitFlashTimer = 0f

        warpTunnel.active = false
        warpTunnel.entities.clear()
        novaWave.active = false
        setupWave(sector, wave, loop)
    }

    fun setupWave(targetSector: Int, targetWave: Int, targetLoop: Int) {
        sector = targetSector
        wave = targetWave
        loop = targetLoop
        if (mode == GameMode.SUPER_BLASTER && sector > highestSector) {
            highestSector = sector
        }
        currentWaveConfig = SectorCatalog.configFor(mode, sector, wave, loop)
        asteroids.clear()
        projectiles.clear()
        raiders.clear()
        drops.clear()
        boss = null
        novaWave.active = false
        waveElapsed = 0f
        antiLurkTimer = 0f
        waveClearDelayTimer = 0f
        saucerSpawnTimer = RaiderAiSystem.LARGE_SAUCER_ENTRY_DELAY
        hunterSpawnTimer = 7.5f
        mineLayerSpawnTimer = 9.5f

        if (currentWaveConfig.isBossWave) {
            boss = BossAndWarpSystem.createBoss(currentWaveConfig.bossKind, currentWaveConfig.bossHpMul)
            waveInitialUnits = 8
        } else {
            asteroids.addAll(
                AsteroidSystem.spawnWaveAsteroids(
                    count = currentWaveConfig.asteroidCount,
                    shipX = ship.x,
                    shipY = ship.y,
                    mode = mode,
                    basaltWeight = currentWaveConfig.basaltWeight,
                    cryoWeight = currentWaveConfig.cryoWeight,
                    speedMul = currentWaveConfig.speedMul,
                    rng = rng,
                    nextId = ::allocId,
                ),
            )
            waveInitialUnits = AsteroidSystem.totalRockUnits(asteroids).coerceAtLeast(4)
        }
        heartbeat.reset(waveInitialUnits)
    }

    fun enterWarpTunnel() {
        phase = GamePhase.WARP_TUNNEL
        asteroids.clear()
        projectiles.clear()
        raiders.clear()
        drops.clear()
        boss = null
        novaWave.active = false
        BossAndWarpSystem.startWarpTunnel(warpTunnel, ship)
    }

    fun continueFromSectorClear() {
        if (phase != GamePhase.SECTOR_CLEAR) return
        enterWarpTunnel()
    }

    fun continueFromWarpSummary() {
        if (phase != GamePhase.WARP_SUMMARY) return
        var nextSec = sector + 1
        var nextLoop = loop
        if (nextSec > SectorCatalog.SECTORS_PER_LOOP) {
            nextSec = 1
            nextLoop += 1
        }
        ship.x = ShipPhysics.RESPAWN_X
        ship.y = ShipPhysics.RESPAWN_Y
        ship.vx = 0f
        ship.vy = 0f
        ship.angleDeg = 0f
        ship.invulnTimer = ShipPhysics.INVULN_DURATION
        phase = GamePhase.PLAYING
        setupWave(nextSec, 1, nextLoop)
    }

    fun pauseGame(): Boolean {
        if (phase == GamePhase.PLAYING || phase == GamePhase.WARP_TUNNEL) {
            phaseBeforePause = phase
            phase = GamePhase.PAUSED
            ship.thrusting = false
            ship.shieldActive = false
            return true
        }
        return false
    }

    fun resumeGame(): Boolean {
        if (phase != GamePhase.PAUSED) return false
        phase = phaseBeforePause
        return true
    }

    fun returnToMenu() {
        phase = GamePhase.READY
        asteroids.clear()
        projectiles.clear()
        raiders.clear()
        drops.clear()
        boss = null
        warpTunnel.active = false
        novaWave.active = false
        ship.thrusting = false
        ship.shieldActive = false
    }

    private var phaseBeforePause: GamePhase = GamePhase.PLAYING

    fun stepFixed(input: InputState, dt: Float, events: MutableList<SimEvent>) {
        if (phase == GamePhase.WARP_TUNNEL) {
            val finished = BossAndWarpSystem.stepWarpTunnel(
                warp = warpTunnel,
                ship = ship,
                input = input,
                autoFire = autoFireEnabled,
                projectiles = projectiles,
                rng = rng,
                dt = dt,
                events = events,
                onAwardScore = { pts, px, py, txt, col ->
                    awardRawPoints(pts, events)
                    events.add(SimEvent.ScorePopup(px, py, txt, col))
                },
                nextId = ::allocId,
            )
            if (finished) {
                phase = GamePhase.WARP_SUMMARY
                ship.thrusting = false
            }
            return
        }

        if (phase != GamePhase.PLAYING) return

        waveElapsed += dt

        // 1. Ship motion, respawn, hyperspace, weapons, shield, and Nova trigger.
        if (ship.alive) {
            ShipPhysics.stepShipMotion(ship, input, mode, dt)
            WeaponAndUtilitySystem.stepTimers(ship, mode, input, dt)
            WeaponAndUtilitySystem.tryHyperspace(ship, mode, input, events)
            WeaponAndUtilitySystem.stepHyperspaceReentry(
                ship = ship,
                rng = rng,
                dt = dt,
                events = events,
                onOverloadDeath = { killPlayer(events) },
            )
            if (phase != GamePhase.PLAYING) return
            WeaponAndUtilitySystem.tryFire(
                ship = ship,
                mode = mode,
                fireHeld = input.fireHeld,
                autoFire = autoFireEnabled,
                projectiles = projectiles,
                events = events,
                nextId = ::allocId,
            )
            if (WeaponAndUtilitySystem.tryTriggerNova(ship, mode, input, novaWave, events)) {
                applyNovaInitialBurst(events)
            }
        } else {
            ShipPhysics.updateRespawn(ship, asteroids, raiders, projectiles, dt)
        }

        // 2. Step Nova EMP visual expansion.
        if (novaWave.active) {
            novaWave.elapsed += dt
            val t = (novaWave.elapsed / novaWave.duration).coerceIn(0f, 1f)
            novaWave.radius = novaWave.maxRadius * t
            if (novaWave.elapsed >= novaWave.duration) {
                novaWave.active = false
            }
        }

        // 3. Step asteroids, projectiles, drops, raiders, and active Boss.
        AsteroidSystem.stepAsteroids(asteroids, dt)
        stepProjectiles(dt)
        stepDrops(dt)
        stepRaiderSpawns(dt)
        RaiderAiSystem.stepRaiders(
            raiders = raiders,
            projectiles = projectiles,
            ship = ship,
            score = score,
            rng = rng,
            dt = dt,
            events = events,
            nextId = ::allocId,
        )
        boss?.let { b ->
            BossAndWarpSystem.stepBoss(
                boss = b,
                ship = ship,
                asteroids = asteroids,
                raiders = raiders,
                projectiles = projectiles,
                speedMul = currentWaveConfig.speedMul,
                rng = rng,
                dt = dt,
                events = events,
                nextId = ::allocId,
            )
        }

        // 4. Adaptive Heartbeat tick.
        val rockUnits = AsteroidSystem.totalRockUnits(asteroids)
        val heartbeatUnits = if (boss != null && rockUnits == 0) 3 else rockUnits
        heartbeat.step(
            remainingUnits = heartbeatUnits,
            waveInitialUnits = waveInitialUnits,
            active = ship.alive && (asteroids.isNotEmpty() || boss != null),
            dt = dt,
            events = events,
        )

        // 5. Resolve collisions.
        resolveProjectileCollisions(events)
        resolveAsteroidVsRaiderCollisions(events)
        resolveShipCollisions(events)
        if (phase != GamePhase.PLAYING) return
        resolveDropPickups(events)

        // 6. Check wave / sector completion.
        checkWaveProgress(dt, events)
    }

    private fun applyNovaInitialBurst(events: MutableList<SimEvent>) {
        // Vaporize all enemy projectiles and space mines.
        projectiles.removeAll { !it.fromPlayer }

        val rIter = raiders.iterator()
        while (rIter.hasNext()) {
            val r = rIter.next()
            val pts = RaiderAiSystem.pointsFor(r.kind)
            awardKillPoints(pts, r.x, r.y, events)
            events.add(SimEvent.SaucerDestroyed(r.kind, r.x, r.y))
            rIter.remove()
        }

        val spawnedChildren = mutableListOf<AsteroidEntity>()
        val aIter = asteroids.iterator()
        while (aIter.hasNext()) {
            val a = aIter.next()
            a.hp -= WeaponAndUtilitySystem.NOVA_ASTEROID_DAMAGE
            if (a.hp <= 0) {
                val pts = AsteroidSystem.pointsFor(a.size, a.material)
                awardKillPoints(pts, a.x, a.y, events)
                events.add(SimEvent.AsteroidSplit(a.size, a.material, a.x, a.y))
                val children = AsteroidSystem.splitAsteroid(
                    parent = a,
                    hitVx = a.x - ship.x,
                    hitVy = a.y - ship.y,
                    speedMul = currentWaveConfig.speedMul,
                    rng = rng,
                    nextId = ::allocId,
                )
                spawnedChildren.addAll(children)
                aIter.remove()
            } else {
                a.hitFlashTimer = 0.14f
            }
        }
        asteroids.addAll(spawnedChildren)

        boss?.let { b ->
            damageBossCore(b, WeaponAndUtilitySystem.NOVA_BOSS_DAMAGE, events)
        }
    }

    private fun stepProjectiles(dt: Float) {
        val iter = projectiles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.x = ToroidalMath.wrapX(p.x + p.vx * dt)
            p.y = ToroidalMath.wrapY(p.y + p.vy * dt)
            p.ttl -= dt
            if (p.ttl <= 0f) {
                iter.remove()
            }
        }
    }

    private fun stepDrops(dt: Float) {
        val iter = drops.iterator()
        while (iter.hasNext()) {
            val d = iter.next()
            d.x = ToroidalMath.wrapX(d.x + d.vx * dt)
            d.y = ToroidalMath.wrapY(d.y + d.vy * dt)
            d.ttl -= dt
            if (d.ttl <= 0f) {
                iter.remove()
            }
        }
    }

    private fun stepRaiderSpawns(dt: Float) {
        if (boss != null) return
        val hasSaucer = raiders.any { it.kind == RaiderKind.LARGE_SAUCER || it.kind == RaiderKind.SMALL_SAUCER }

        // Anti-lurk rule: <= 2 rocks remaining for > 14s triggers Small Saucer immediately.
        if (asteroids.size in 1..2) {
            antiLurkTimer += dt
            if (antiLurkTimer >= RaiderAiSystem.ANTI_LURK_THRESHOLD_SEC && !hasSaucer) {
                raiders.add(RaiderAiSystem.spawnSaucer(small = true, rng = rng, nextId = ::allocId))
                antiLurkTimer = 0f
                saucerSpawnTimer = 14f
            }
        } else {
            antiLurkTimer = 0f
        }

        if (!hasSaucer && asteroids.isNotEmpty()) {
            saucerSpawnTimer -= dt
            if (saucerSpawnTimer <= 0f) {
                val smallChance = RaiderAiSystem.smallSaucerSpawnWeight(score)
                val spawnSmall = rng.nextBool(smallChance)
                raiders.add(RaiderAiSystem.spawnSaucer(small = spawnSmall, rng = rng, nextId = ::allocId))
                saucerSpawnTimer = rng.nextRange(13f, 19f)
            }
        }

        if (mode == GameMode.SUPER_BLASTER && currentWaveConfig.spawnHunters) {
            hunterSpawnTimer -= dt
            if (hunterSpawnTimer <= 0f) {
                hunterSpawnTimer = rng.nextRange(12f, 18f)
                if (raiders.count { it.kind == RaiderKind.HUNTER_CLUSTER || it.kind == RaiderKind.HUNTER_DRONE } < 3) {
                    raiders.add(RaiderAiSystem.spawnHunterCluster(rng, ::allocId))
                }
            }
        }

        if (mode == GameMode.SUPER_BLASTER && currentWaveConfig.spawnMineLayers) {
            mineLayerSpawnTimer -= dt
            if (mineLayerSpawnTimer <= 0f) {
                mineLayerSpawnTimer = rng.nextRange(14f, 21f)
                if (raiders.none { it.kind == RaiderKind.MINE_LAYER }) {
                    raiders.add(RaiderAiSystem.spawnMineLayer(rng, ::allocId))
                }
            }
        }
    }

    private fun resolveProjectileCollisions(events: MutableList<SimEvent>) {
        val spawnedRocks = mutableListOf<AsteroidEntity>()
        val spawnedRaiders = mutableListOf<RaiderEntity>()
        var bossDefeated = false
        val pIter = projectiles.iterator()

        while (pIter.hasNext()) {
            val p = pIter.next()
            if (!p.fromPlayer) continue
            var consumed = false

            // Check asteroids.
            val aIter = asteroids.iterator()
            while (aIter.hasNext()) {
                val a = aIter.next()
                if (p.lastHitId == a.id) continue
                val hitR = a.radius + p.radius
                if (ToroidalMath.toroidalDistSq(p.x, p.y, a.x, a.y) <= hitR * hitR) {
                    a.hp -= p.damage
                    p.lastHitId = a.id
                    if (!p.piercing) {
                        consumed = true
                    }
                    if (a.hp <= 0) {
                        destroyAsteroid(a, p.vx, p.vy, spawnedRocks, events)
                        aIter.remove()
                    } else {
                        a.hitFlashTimer = 0.14f
                        if (a.material == RockMaterial.FERRITE) {
                            events.add(SimEvent.FerriteClang(a.x, a.y))
                        }
                    }
                    if (consumed) break
                }
            }
            if (consumed) {
                pIter.remove()
                continue
            }

            // Check raiders.
            val rIter = raiders.iterator()
            while (rIter.hasNext()) {
                val r = rIter.next()
                val hitR = r.radius + p.radius
                if (ToroidalMath.toroidalDistSq(p.x, p.y, r.x, r.y) <= hitR * hitR) {
                    r.hp -= p.damage
                    if (!p.piercing) consumed = true
                    if (r.hp <= 0) {
                        destroyRaider(r, spawnedRaiders, events)
                        rIter.remove()
                    } else {
                        r.hitFlashTimer = 0.12f
                    }
                    if (consumed) break
                }
            }
            if (consumed) {
                pIter.remove()
                continue
            }

            // Check active boss.
            val activeBoss = boss
            if (activeBoss != null) {
                var hitBossPart = false
                // Check turrets (Sector 1 Harvester).
                for (t in activeBoss.turrets) {
                    if (t.hp <= 0) continue
                    val tx = activeBoss.x + t.offsetX
                    val ty = activeBoss.y + t.offsetY
                    val hitR = t.radius + p.radius
                    if (ToroidalMath.toroidalDistSq(p.x, p.y, tx, ty) <= hitR * hitR) {
                        t.hp = (t.hp - p.damage).coerceAtLeast(0)
                        t.hitFlashTimer = 0.12f
                        events.add(SimEvent.BossHit(tx, ty))
                        if (t.hp == 0) {
                            awardKillPoints(350, tx, ty, events)
                        }
                        hitBossPart = true
                        consumed = true
                        break
                    }
                }

                // Check orbiting pylons (Sector 4 Apex Gravity Well).
                if (!hitBossPart) {
                    for (pylon in activeBoss.pylons) {
                        if (pylon.hp <= 0) continue
                        val px = activeBoss.x + ToroidalMath.cosDeg(pylon.orbitAngleDeg) * pylon.orbitRadius
                        val py = activeBoss.y + ToroidalMath.sinDeg(pylon.orbitAngleDeg) * pylon.orbitRadius
                        val hitR = pylon.radius + p.radius
                        if (ToroidalMath.toroidalDistSq(p.x, p.y, px, py) <= hitR * hitR) {
                            pylon.hp = (pylon.hp - p.damage).coerceAtLeast(0)
                            pylon.hitFlashTimer = 0.12f
                            events.add(SimEvent.BossHit(px, py))
                            if (pylon.hp == 0) {
                                awardKillPoints(400, px, py, events)
                            }
                            hitBossPart = true
                            consumed = true
                            break
                        }
                    }
                }

                // Check boss core.
                if (!hitBossPart) {
                    val coreHitR = activeBoss.radius + p.radius
                    if (ToroidalMath.toroidalDistSq(p.x, p.y, activeBoss.x, activeBoss.y) <= coreHitR * coreHitR) {
                        val shielded = activeBoss.shieldActive || BossAndWarpSystem.hasActivePylons(activeBoss)
                        if (shielded) {
                            events.add(SimEvent.FerriteClang(p.x, p.y))
                        } else if (damageBossCore(activeBoss, p.damage, events, clearEnemyProjectiles = false)) {
                            bossDefeated = true
                        }
                        consumed = true
                    }
                }

                if (consumed) {
                    pIter.remove()
                    if (bossDefeated) break
                    continue
                }
            }
        }

        if (bossDefeated) {
            projectiles.removeAll { !it.fromPlayer }
        } else {
            if (spawnedRocks.isNotEmpty()) asteroids.addAll(spawnedRocks)
            if (spawnedRaiders.isNotEmpty()) raiders.addAll(spawnedRaiders)
        }
    }

    private fun destroyAsteroid(
        a: AsteroidEntity,
        hitVx: Float,
        hitVy: Float,
        spawnedRocks: MutableList<AsteroidEntity>,
        events: MutableList<SimEvent>,
    ) {
        val pts = AsteroidSystem.pointsFor(a.size, a.material)
        awardKillPoints(pts, a.x, a.y, events)
        events.add(SimEvent.AsteroidSplit(a.size, a.material, a.x, a.y))
        if (a.material == RockMaterial.CRYO) {
            events.add(SimEvent.CryoShatter(a.x, a.y))
        }
        val children = AsteroidSystem.splitAsteroid(
            parent = a,
            hitVx = hitVx,
            hitVy = hitVy,
            speedMul = currentWaveConfig.speedMul,
            rng = rng,
            nextId = ::allocId,
        )
        spawnedRocks.addAll(children)
        maybeSpawnDropFromAsteroid(a)
    }

    private fun destroyRaider(
        r: RaiderEntity,
        spawnedRaiders: MutableList<RaiderEntity>,
        events: MutableList<SimEvent>,
    ) {
        val pts = RaiderAiSystem.pointsFor(r.kind)
        awardKillPoints(pts, r.x, r.y, events)
        events.add(SimEvent.SaucerDestroyed(r.kind, r.x, r.y))
        if (r.kind == RaiderKind.HUNTER_CLUSTER) {
            spawnedRaiders.addAll(
                RaiderAiSystem.spawnHunterDronesFromCluster(r, ship.x, ship.y, ::allocId),
            )
        } else if (r.kind == RaiderKind.SPACE_MINE) {
            events.add(SimEvent.MineExplode(r.x, r.y))
        } else if (r.kind == RaiderKind.LARGE_SAUCER && mode == GameMode.SUPER_BLASTER) {
            spawnDrop(r.x, r.y, rollDropType(RockMaterial.FERRITE))
        }
    }

    private fun damageBossCore(
        b: BossEntity,
        dmg: Int,
        events: MutableList<SimEvent>,
        clearEnemyProjectiles: Boolean = true,
    ): Boolean {
        if (b.hp <= 0) return false
        b.hp = (b.hp - dmg).coerceAtLeast(0)
        b.hitFlashTimer = 0.14f
        events.add(SimEvent.BossHit(b.x, b.y))
        if (b.hp == 0) {
            val bonus = 2500 * loop
            awardKillPoints(bonus, b.x, b.y, events)
            events.add(SimEvent.BossExplode(b.x, b.y))
            boss = null
            asteroids.clear()
            raiders.clear()
            if (clearEnemyProjectiles) {
                projectiles.removeAll { !it.fromPlayer }
            }
            return true
        }
        return false
    }

    private fun resolveAsteroidVsRaiderCollisions(events: MutableList<SimEvent>) {
        val rIter = raiders.iterator()
        while (rIter.hasNext()) {
            val r = rIter.next()
            if (r.kind != RaiderKind.LARGE_SAUCER && r.kind != RaiderKind.SMALL_SAUCER) continue
            var smashed = false
            for (i in asteroids.indices) {
                val a = asteroids[i]
                val hitR = a.radius + r.radius
                if (ToroidalMath.toroidalDistSq(a.x, a.y, r.x, r.y) <= hitR * hitR) {
                    smashed = true
                    break
                }
            }
            if (smashed) {
                events.add(SimEvent.SaucerDestroyed(r.kind, r.x, r.y))
                rIter.remove()
            }
        }
    }

    private fun resolveShipCollisions(events: MutableList<SimEvent>) {
        if (!ship.alive || ship.hyperspaceVanishTimer > 0f) return

        // Enemy bullets vs ship (shield absorbs; otherwise fatal if not invulnerable).
        val pIter = projectiles.iterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            if (p.fromPlayer) continue
            val hitRadius = if (ship.shieldActive) WeaponAndUtilitySystem.SHIELD_RADIUS + p.radius else ShipPhysics.HITBOX_RADIUS + p.radius
            if (ToroidalMath.toroidalDistSq(ship.x, ship.y, p.x, p.y) <= hitRadius * hitRadius) {
                pIter.remove()
                if (ship.shieldActive) {
                    events.add(SimEvent.ShieldBounce(p.x, p.y))
                } else if (ship.invulnTimer <= 0f) {
                    killPlayer(events)
                    return
                }
            }
        }

        // Asteroids vs ship.
        for (i in asteroids.indices) {
            val a = asteroids[i]
            val hitRadius = if (ship.shieldActive) WeaponAndUtilitySystem.SHIELD_RADIUS + a.radius else ShipPhysics.HITBOX_RADIUS + a.radius
            if (ToroidalMath.toroidalDistSq(ship.x, ship.y, a.x, a.y) <= hitRadius * hitRadius) {
                if (ship.shieldActive) {
                    WeaponAndUtilitySystem.bounceAsteroidWithShield(ship, a, events)
                } else if (ship.invulnTimer <= 0f) {
                    killPlayer(events)
                    return
                }
            }
        }

        // Raiders & mines vs ship.
        val rIter = raiders.iterator()
        while (rIter.hasNext()) {
            val r = rIter.next()
            val effectiveR = if (r.kind == RaiderKind.SPACE_MINE && r.armed) {
                RaiderAiSystem.MINE_BLAST_RADIUS
            } else {
                r.radius
            }
            val hitRadius = if (ship.shieldActive) WeaponAndUtilitySystem.SHIELD_RADIUS + effectiveR else ShipPhysics.HITBOX_RADIUS + effectiveR
            if (ToroidalMath.toroidalDistSq(ship.x, ship.y, r.x, r.y) <= hitRadius * hitRadius) {
                if (ship.shieldActive) {
                    if (r.kind == RaiderKind.SPACE_MINE) {
                        rIter.remove()
                        events.add(SimEvent.ShieldBounce(r.x, r.y))
                    } else {
                        WeaponAndUtilitySystem.bounceRaiderWithShield(ship, r, events)
                    }
                } else if (ship.invulnTimer <= 0f) {
                    if (r.kind == RaiderKind.SPACE_MINE) {
                        rIter.remove()
                        events.add(SimEvent.MineExplode(r.x, r.y))
                    }
                    killPlayer(events)
                    return
                }
            }
        }

        // Boss hull vs ship.
        boss?.let { b ->
            val hitRadius = if (ship.shieldActive) WeaponAndUtilitySystem.SHIELD_RADIUS + b.radius else ShipPhysics.HITBOX_RADIUS + b.radius
            if (ToroidalMath.toroidalDistSq(ship.x, ship.y, b.x, b.y) <= hitRadius * hitRadius) {
                if (!ship.shieldActive && ship.invulnTimer <= 0f) {
                    killPlayer(events)
                }
            }
        }
    }

    private fun resolveDropPickups(events: MutableList<SimEvent>) {
        if (!ship.alive || ship.hyperspaceVanishTimer > 0f || mode != GameMode.SUPER_BLASTER) return
        val iter = drops.iterator()
        while (iter.hasNext()) {
            val d = iter.next()
            val hitR = d.radius + 20f
            if (ToroidalMath.toroidalDistSq(ship.x, ship.y, d.x, d.y) <= hitR * hitR) {
                var pts = 0
                when (d.type) {
                    DropType.WEAPON_UP -> {
                        if (ship.weaponTier < 4) {
                            ship.weaponTier += 1
                        } else {
                            pts = 500
                        }
                    }
                    DropType.SHIELD_CELL -> {
                        ship.shieldEnergy = (ship.shieldEnergy + 60f).coerceAtMost(WeaponAndUtilitySystem.SHIELD_MAX)
                        ship.shieldLockedOut = false
                    }
                    DropType.NOVA_BOMB -> {
                        if (ship.novaBombs < WeaponAndUtilitySystem.NOVA_MAX_CHARGES) {
                            ship.novaBombs += 1
                        } else {
                            pts = 500
                        }
                    }
                    DropType.OVERDRIVE -> {
                        ship.overdriveTimer = WeaponAndUtilitySystem.OVERDRIVE_DURATION
                    }
                    DropType.SCORE_GEM -> {
                        pts = 500 * ship.comboMultiplier
                    }
                }
                if (pts > 0) {
                    awardRawPoints(pts, events)
                }
                val label = when (d.type) {
                    DropType.WEAPON_UP -> if (pts > 0) "+$pts" else "WEAPON UP!"
                    DropType.SHIELD_CELL -> "SHIELD +60%"
                    DropType.NOVA_BOMB -> if (pts > 0) "+$pts" else "NOVA +1"
                    DropType.OVERDRIVE -> "OVERDRIVE!"
                    DropType.SCORE_GEM -> "+$pts"
                }
                events.add(SimEvent.PickupCollected(d.type, d.x, d.y, pts))
                events.add(SimEvent.ScorePopup(d.x, d.y, label, AstroPaletteTokens.ACCENT_PRIMARY))
                iter.remove()
            }
        }
    }

    private fun checkWaveProgress(dt: Float, events: MutableList<SimEvent>) {
        if (phase != GamePhase.PLAYING) return
        val noBoss = boss == null
        val noHostiles = asteroids.isEmpty() && raiders.none {
            it.kind == RaiderKind.HUNTER_CLUSTER || it.kind == RaiderKind.HUNTER_DRONE ||
                it.kind == RaiderKind.LARGE_SAUCER || it.kind == RaiderKind.SMALL_SAUCER
        }
        if (noBoss && noHostiles) {
            waveClearDelayTimer += dt
            if (waveClearDelayTimer >= 0.75f) {
                events.add(SimEvent.WaveCleared(sector, wave))
                if (mode == GameMode.CLASSIC_1979) {
                    setupWave(1, wave + 1, loop)
                } else if (wave >= SectorCatalog.WAVES_PER_SECTOR) {
                    phase = GamePhase.SECTOR_CLEAR
                    ship.thrusting = false
                    ship.shieldActive = false
                } else {
                    setupWave(sector, wave + 1, loop)
                }
            }
        } else {
            waveClearDelayTimer = 0f
        }
    }

    private fun killPlayer(events: MutableList<SimEvent>) {
        if (!ship.alive) return
        ship.alive = false
        ship.thrusting = false
        ship.shieldActive = false
        ship.hyperspaceVanishTimer = 0f
        ship.overdriveTimer = 0f
        ship.comboMultiplier = 1
        ship.comboTimer = 0f
        if (mode == GameMode.SUPER_BLASTER && ship.weaponTier > 1) {
            ship.weaponTier -= 1
        }
        events.add(SimEvent.PlayerDied(ship.x, ship.y))

        lives -= 1
        if (lives <= 0) {
            lives = 0
            phase = GamePhase.GAME_OVER
        } else {
            ship.respawnDelayTimer = ShipPhysics.DEATH_DELAY
            ship.respawnWaitTimer = 0f
        }
    }

    private fun maybeSpawnDropFromAsteroid(a: AsteroidEntity) {
        if (mode != GameMode.SUPER_BLASTER) return
        val chance = when (a.material) {
            RockMaterial.BASALT -> 0.14f
            RockMaterial.CRYO -> 0.24f
            RockMaterial.FERRITE -> 0.30f
        }
        if (!rng.nextBool(chance)) return
        spawnDrop(a.x, a.y, rollDropType(a.material))
    }

    private fun rollDropType(material: RockMaterial): DropType {
        val r = rng.nextFloat()
        return when (material) {
            RockMaterial.CRYO -> when {
                r < 0.36f -> DropType.SHIELD_CELL
                r < 0.72f -> DropType.SCORE_GEM
                r < 0.86f -> DropType.WEAPON_UP
                r < 0.94f -> DropType.OVERDRIVE
                else -> DropType.NOVA_BOMB
            }
            RockMaterial.FERRITE -> when {
                r < 0.38f -> DropType.WEAPON_UP
                r < 0.68f -> DropType.OVERDRIVE
                r < 0.84f -> DropType.SHIELD_CELL
                r < 0.94f -> DropType.NOVA_BOMB
                else -> DropType.SCORE_GEM
            }
            RockMaterial.BASALT -> when {
                r < 0.26f -> DropType.WEAPON_UP
                r < 0.52f -> DropType.SHIELD_CELL
                r < 0.76f -> DropType.SCORE_GEM
                r < 0.90f -> DropType.OVERDRIVE
                else -> DropType.NOVA_BOMB
            }
        }
    }

    private fun spawnDrop(x: Float, y: Float, type: DropType) {
        if (drops.size >= 6) return
        val ang = rng.nextRange(0f, 360f)
        drops.add(
            DropEntity(
                id = allocId(),
                type = type,
                x = x,
                y = y,
                vx = ToroidalMath.cosDeg(ang) * 35f,
                vy = ToroidalMath.sinDeg(ang) * 35f,
                ttl = 10.0f,
            ),
        )
    }

    private fun awardKillPoints(basePoints: Int, x: Float, y: Float, events: MutableList<SimEvent>) {
        val mult = if (mode == GameMode.SUPER_BLASTER) ship.comboMultiplier else 1
        val total = basePoints * mult
        awardRawPoints(total, events)
        WeaponAndUtilitySystem.registerKill(ship, mode)
        val color = if (mult >= 3) AstroPaletteTokens.ACCENT_WARN else AstroPaletteTokens.TEXT_PRIMARY
        events.add(SimEvent.ScorePopup(x, y, "+$total", color))
    }

    private fun awardRawPoints(points: Int, events: MutableList<SimEvent>) {
        if (points <= 0) return
        score += points
        if (mode == GameMode.CLASSIC_1979) {
            if (score > classicHighScore) {
                classicHighScore = score
                newBestThisRun = true
            }
        } else {
            if (score > superBlasterHighScore) {
                superBlasterHighScore = score
                newBestThisRun = true
            }
        }

        while (score >= nextExtraLifeScore) {
            if (lives < 5) {
                lives += 1
                events.add(SimEvent.ExtraLife)
            }
            nextExtraLifeScore += if (mode == GameMode.CLASSIC_1979) 10_000 else 15_000
        }
    }

    fun matchesHudSnapshot(s: HudSnapshot): Boolean =
        s.mode == mode &&
            s.phase == phase &&
            s.score == score &&
            s.highScore == currentHighScore() &&
            s.superBlasterHighScore == superBlasterHighScore &&
            s.classicHighScore == classicHighScore &&
            s.newBest == newBestThisRun &&
            s.lives == lives &&
            s.sector == sector &&
            s.sectorName == currentWaveConfig.sectorName &&
            s.wave == wave &&
            s.loop == loop &&
            s.weaponTier == ship.weaponTier &&
            s.overdriveSeconds == ship.overdriveTimer &&
            s.shieldEnergy == ship.shieldEnergy &&
            s.shieldLockedOut == ship.shieldLockedOut &&
            s.hyperspaceCooldown == ship.hyperspaceCooldown &&
            s.novaBombs == ship.novaBombs &&
            s.comboMultiplier == ship.comboMultiplier &&
            s.bossActive == (boss != null) &&
            s.bossName == currentWaveConfig.bossName &&
            s.bossHp == (boss?.hp ?: 0) &&
            s.bossMaxHp == (boss?.maxHp ?: 0) &&
            s.warpTimeRemaining == warpTunnel.timeRemaining &&
            s.warpCoresCollected == warpTunnel.coresCollected &&
            s.warpCrystalsDestroyed == warpTunnel.crystalsDestroyed &&
            s.warpBonusScore == warpTunnel.bonusScoreEarned &&
            s.warpNovaAwarded == warpTunnel.novaAwarded &&
            s.highestSector == highestSector

    fun buildHudSnapshot(): HudSnapshot = HudSnapshot(
        mode = mode,
        phase = phase,
        score = score,
        highScore = currentHighScore(),
        superBlasterHighScore = superBlasterHighScore,
        classicHighScore = classicHighScore,
        newBest = newBestThisRun,
        lives = lives,
        sector = sector,
        sectorName = currentWaveConfig.sectorName,
        wave = wave,
        loop = loop,
        weaponTier = ship.weaponTier,
        overdriveSeconds = ship.overdriveTimer,
        shieldEnergy = ship.shieldEnergy,
        shieldLockedOut = ship.shieldLockedOut,
        hyperspaceCooldown = ship.hyperspaceCooldown,
        novaBombs = ship.novaBombs,
        comboMultiplier = ship.comboMultiplier,
        bossActive = boss != null,
        bossName = currentWaveConfig.bossName,
        bossHp = boss?.hp ?: 0,
        bossMaxHp = boss?.maxHp ?: 0,
        warpTimeRemaining = warpTunnel.timeRemaining,
        warpCoresCollected = warpTunnel.coresCollected,
        warpCrystalsDestroyed = warpTunnel.crystalsDestroyed,
        warpBonusScore = warpTunnel.bonusScoreEarned,
        warpNovaAwarded = warpTunnel.novaAwarded,
        highestSector = highestSector,
    )

    private fun allocId(): Int {
        val id = nextEntityId
        nextEntityId += 1
        return id
    }
}
