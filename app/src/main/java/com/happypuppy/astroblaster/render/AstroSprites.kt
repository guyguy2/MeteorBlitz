package com.happypuppy.astroblaster.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.Texture.TextureFilter
import com.badlogic.gdx.utils.Disposable
import com.happypuppy.astroblaster.sim.BossKind
import com.happypuppy.astroblaster.sim.DropType
import com.happypuppy.astroblaster.sim.RaiderKind
import com.happypuppy.astroblaster.sim.RockMaterial
import com.happypuppy.astroblaster.sim.RockSize

class AstroSprites : Disposable {
    private val allTextures = mutableListOf<Texture>()

    val bgKeplerBelt = load("sprites/bg_kepler_belt.png")
    val bgGlacierRift = load("sprites/bg_glacier_rift.png")
    val bgForgeNebula = load("sprites/bg_forge_nebula.png")
    val bgSingularityRim = load("sprites/bg_singularity_rim.png")

    val shipIdle = load("sprites/ship_idle.png")
    val shipThrust1 = load("sprites/ship_thrust_1.png")
    val shipThrust2 = load("sprites/ship_thrust_2.png")
    val shieldHex = load("sprites/shield_hex.png")
    val warpCrystalPod = load("sprites/warp_crystal_pod.png")

    val dropWeapon = load("sprites/drop_weapon.png")
    val dropShield = load("sprites/drop_shield.png")
    val dropNova = load("sprites/drop_nova.png")
    val dropOverdrive = load("sprites/drop_overdrive.png")
    val dropGem = load("sprites/drop_gem.png")

    val rockBasaltL = load("sprites/rock_basalt_l.png")
    val rockBasaltM = load("sprites/rock_basalt_m.png")
    val rockBasaltS = load("sprites/rock_basalt_s.png")
    val rockCryoL = load("sprites/rock_cryo_l.png")
    val rockCryoM = load("sprites/rock_cryo_m.png")
    val rockCryoS = load("sprites/rock_cryo_s.png")
    val rockFerriteL = load("sprites/rock_ferrite_l.png")
    val rockFerriteM = load("sprites/rock_ferrite_m.png")
    val rockFerriteS = load("sprites/rock_ferrite_s.png")

    val saucerLarge = load("sprites/saucer_large.png")
    val saucerSmall = load("sprites/saucer_small.png")
    val hunterCluster = load("sprites/hunter_cluster.png")
    val hunterDrone = load("sprites/hunter_drone.png")
    val mineLayer = load("sprites/mine_layer.png")
    val spaceMine = load("sprites/space_mine.png")

    val bossHarvester = load("sprites/boss_harvester.png")
    val bossCryoPrism = load("sprites/boss_cryo_prism.png")
    val bossDreadnought = load("sprites/boss_dreadnought.png")
    val bossSingularity = load("sprites/boss_singularity.png")

    val shotPulse = load("sprites/shot_pulse.png")
    val shotPlasma = load("sprites/shot_plasma.png")
    val shotEnemy = load("sprites/shot_enemy.png")

    val fxExplosion1 = load("sprites/fx_explosion_1.png")
    val fxExplosion2 = load("sprites/fx_explosion_2.png")
    val fxExplosion3 = load("sprites/fx_explosion_3.png")

    val happyPuppyLogo = load("images/happy_puppy_mascot.png")

    fun backdropForSector(sector: Int): Texture = when (((sector - 1).coerceAtLeast(0)) % 4) {
        0 -> bgKeplerBelt
        1 -> bgGlacierRift
        2 -> bgForgeNebula
        else -> bgSingularityRim
    }

    fun rockTexture(material: RockMaterial, size: RockSize): Texture = when (material) {
        RockMaterial.BASALT -> when (size) {
            RockSize.LARGE -> rockBasaltL
            RockSize.MEDIUM -> rockBasaltM
            RockSize.SMALL -> rockBasaltS
        }
        RockMaterial.CRYO -> when (size) {
            RockSize.LARGE -> rockCryoL
            RockSize.MEDIUM -> rockCryoM
            RockSize.SMALL -> rockCryoS
        }
        RockMaterial.FERRITE -> when (size) {
            RockSize.LARGE -> rockFerriteL
            RockSize.MEDIUM -> rockFerriteM
            RockSize.SMALL -> rockFerriteS
        }
    }

    fun raiderTexture(kind: RaiderKind): Texture = when (kind) {
        RaiderKind.LARGE_SAUCER -> saucerLarge
        RaiderKind.SMALL_SAUCER -> saucerSmall
        RaiderKind.HUNTER_CLUSTER -> hunterCluster
        RaiderKind.HUNTER_DRONE -> hunterDrone
        RaiderKind.MINE_LAYER -> mineLayer
        RaiderKind.SPACE_MINE -> spaceMine
    }

    fun bossTexture(kind: BossKind): Texture = when (kind) {
        BossKind.IRONCLAD_HARVESTER -> bossHarvester
        BossKind.CRYO_PRISM_CORE -> bossCryoPrism
        BossKind.DREADNOUGHT_SAUCER -> bossDreadnought
        BossKind.APEX_GRAVITY_WELL -> bossSingularity
    }

    fun dropTexture(type: DropType): Texture = when (type) {
        DropType.WEAPON_UP -> dropWeapon
        DropType.SHIELD_CELL -> dropShield
        DropType.NOVA_BOMB -> dropNova
        DropType.OVERDRIVE -> dropOverdrive
        DropType.SCORE_GEM -> dropGem
    }

    fun explosionTexture(frameIndex: Int): Texture = when (frameIndex.coerceIn(0, 2)) {
        0 -> fxExplosion1
        1 -> fxExplosion2
        else -> fxExplosion3
    }

    private fun load(path: String): Texture =
        Texture(Gdx.files.internal(path)).apply {
            setFilter(TextureFilter.Linear, TextureFilter.Linear)
            allTextures.add(this)
        }

    override fun dispose() {
        for (i in allTextures.indices) {
            allTextures[i].dispose()
        }
        allTextures.clear()
    }
}
