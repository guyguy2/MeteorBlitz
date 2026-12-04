package com.happypuppy.astroblaster.sim

data class SectorDef(
    val number: Int,
    val name: String,
    val bossKind: BossKind,
    val bossName: String,
    val basaltWeight: Float,
    val cryoWeight: Float,
    val ferriteWeight: Float,
    val hunterWaveStart: Int,
    val mineLayerWaveStart: Int,
)

data class WaveConfig(
    val sector: Int,
    val sectorName: String,
    val wave: Int,
    val loop: Int,
    val asteroidCount: Int,
    val basaltWeight: Float,
    val cryoWeight: Float,
    val ferriteWeight: Float,
    val speedMul: Float,
    val bossHpMul: Float,
    val isBossWave: Boolean,
    val bossKind: BossKind,
    val bossName: String,
    val spawnHunters: Boolean,
    val spawnMineLayers: Boolean,
)

object SectorCatalog {
    const val SECTORS_PER_LOOP = 4
    const val WAVES_PER_SECTOR = 4

    val SECTORS: List<SectorDef> = listOf(
        SectorDef(
            number = 1,
            name = "KEPLER BELT",
            bossKind = BossKind.IRONCLAD_HARVESTER,
            bossName = "IRONCLAD HARVESTER",
            basaltWeight = 0.75f,
            cryoWeight = 0.0f,
            ferriteWeight = 0.25f,
            hunterWaveStart = 3,
            mineLayerWaveStart = 99,
        ),
        SectorDef(
            number = 2,
            name = "GLACIER RIFT",
            bossKind = BossKind.CRYO_PRISM_CORE,
            bossName = "CRYO PRISM CORE",
            basaltWeight = 0.40f,
            cryoWeight = 0.40f,
            ferriteWeight = 0.20f,
            hunterWaveStart = 2,
            mineLayerWaveStart = 1,
        ),
        SectorDef(
            number = 3,
            name = "FORGE NEBULA",
            bossKind = BossKind.DREADNOUGHT_SAUCER,
            bossName = "DREADNOUGHT SAUCER",
            basaltWeight = 0.25f,
            cryoWeight = 0.30f,
            ferriteWeight = 0.45f,
            hunterWaveStart = 1,
            mineLayerWaveStart = 2,
        ),
        SectorDef(
            number = 4,
            name = "SINGULARITY RIM",
            bossKind = BossKind.APEX_GRAVITY_WELL,
            bossName = "APEX GRAVITY WELL",
            basaltWeight = 0.25f,
            cryoWeight = 0.35f,
            ferriteWeight = 0.40f,
            hunterWaveStart = 1,
            mineLayerWaveStart = 1,
        ),
    )

    fun sectorFor(sectorNumber: Int): SectorDef {
        val idx = ((sectorNumber - 1).coerceAtLeast(0)) % SECTORS.size
        return SECTORS[idx]
    }

    fun configFor(mode: GameMode, sector: Int, wave: Int, loop: Int): WaveConfig {
        val safeLoop = loop.coerceAtLeast(1)
        val speedMul = 1f + 0.15f * (safeLoop - 1)
        val bossHpMul = 1f + 0.20f * (safeLoop - 1)

        if (mode == GameMode.CLASSIC_1979) {
            val classicRocks = (4 + (wave - 1)).coerceAtMost(10)
            return WaveConfig(
                sector = 1,
                sectorName = "CLASSIC SECTOR",
                wave = wave,
                loop = safeLoop,
                asteroidCount = classicRocks,
                basaltWeight = 1f,
                cryoWeight = 0f,
                ferriteWeight = 0f,
                speedMul = 1f + 0.06f * ((wave - 1).coerceAtMost(8)),
                bossHpMul = 1f,
                isBossWave = false,
                bossKind = BossKind.IRONCLAD_HARVESTER,
                bossName = "",
                spawnHunters = false,
                spawnMineLayers = false,
            )
        }

        val def = sectorFor(sector)
        val isBoss = wave >= WAVES_PER_SECTOR
        val baseRocks = if (isBoss) 0 else (3 + sector + (wave - 1) / 2).coerceAtMost(8)
        val loopDelta = (safeLoop - 1) * 0.05f
        val basalt = (def.basaltWeight - loopDelta * 2f).coerceAtLeast(0.10f)
        val cryo = def.cryoWeight + loopDelta
        val ferrite = (1f - basalt - cryo).coerceAtLeast(0.10f)
        val sum = basalt + cryo + ferrite

        return WaveConfig(
            sector = sector,
            sectorName = def.name,
            wave = wave,
            loop = safeLoop,
            asteroidCount = baseRocks,
            basaltWeight = basalt / sum,
            cryoWeight = cryo / sum,
            ferriteWeight = ferrite / sum,
            speedMul = speedMul,
            bossHpMul = bossHpMul,
            isBossWave = isBoss,
            bossKind = def.bossKind,
            bossName = def.bossName,
            spawnHunters = !isBoss && wave >= def.hunterWaveStart,
            spawnMineLayers = !isBoss && wave >= def.mineLayerWaveStart,
        )
    }
}
