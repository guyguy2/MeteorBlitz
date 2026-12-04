package com.happypuppy.astroblaster.sim

enum class GameMode {
    SUPER_BLASTER,
    CLASSIC_1979,
}

enum class GamePhase {
    READY,
    PLAYING,
    PAUSED,
    SECTOR_CLEAR,
    WARP_TUNNEL,
    WARP_SUMMARY,
    GAME_OVER,
}

enum class RockMaterial {
    BASALT,
    CRYO,
    FERRITE,
}

enum class RockSize {
    LARGE,
    MEDIUM,
    SMALL,
}

enum class DropType {
    WEAPON_UP,
    SHIELD_CELL,
    NOVA_BOMB,
    OVERDRIVE,
    SCORE_GEM,
}

enum class RaiderKind {
    LARGE_SAUCER,
    SMALL_SAUCER,
    HUNTER_CLUSTER,
    HUNTER_DRONE,
    MINE_LAYER,
    SPACE_MINE,
}

enum class BossKind {
    IRONCLAD_HARVESTER,
    CRYO_PRISM_CORE,
    DREADNOUGHT_SAUCER,
    APEX_GRAVITY_WELL,
}

enum class AudioMode {
    AMIGA_16BIT,
    ARCADE_HEARTBEAT,
    MUSIC_OFF,
}

enum class ControlScheme {
    TWIN_THRUST,
    CLASSIC_BUTTONS,
}

enum class WarpEntityKind {
    BARRIER_GATE,
    CRYSTAL_POD,
    BONUS_CORE,
}

/**
 * Deterministic SplitMix64 PRNG in pure Kotlin.
 */
class SplitMix64(seed: Long = 0x5A17_A570_0B1A_5731L) {
    private var state: Long = seed

    fun nextLong(): Long {
        state += -7046029254386353131L // 0x9E3779B97F4A7C15
        var z = state
        z = (z xor (z ushr 30)) * -4658895280553007687L // 0xBF58476D1CE4E5B9
        z = (z xor (z ushr 27)) * -7723592293110705685L // 0x94D049BB133111EB
        return z xor (z ushr 31)
    }

    fun nextFloat(): Float {
        val bits = (nextLong() ushr 40).toInt()
        return bits / 16777216f
    }

    fun nextRange(minInclusive: Float, maxExclusive: Float): Float {
        return minInclusive + (maxExclusive - minInclusive) * nextFloat()
    }

    fun nextInt(bound: Int): Int {
        if (bound <= 1) return 0
        val r = (nextLong() ushr 1) % bound.toLong()
        return r.toInt()
    }

    fun nextBool(probability: Float): Boolean = nextFloat() < probability
}

data class InputState(
    var stickX: Float = 0f,
    var stickY: Float = 0f,
    var stickActive: Boolean = false,
    var rotateLeft: Boolean = false,
    var rotateRight: Boolean = false,
    var thrustHeld: Boolean = false,
    var fireHeld: Boolean = false,
    var shieldHeld: Boolean = false,
    var hyperspacePressed: Boolean = false,
    var novaPressed: Boolean = false,
) {
    fun clearOneShots() {
        hyperspacePressed = false
        novaPressed = false
    }

    fun reset() {
        stickX = 0f
        stickY = 0f
        stickActive = false
        rotateLeft = false
        rotateRight = false
        thrustHeld = false
        fireHeld = false
        shieldHeld = false
        hyperspacePressed = false
        novaPressed = false
    }
}

data class ShipState(
    var x: Float = ToroidalMath.ARENA_W * 0.5f,
    var y: Float = ToroidalMath.ARENA_H * 0.5f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var angleDeg: Float = 0f,
    var alive: Boolean = true,
    var invulnTimer: Float = 0f,
    var respawnDelayTimer: Float = 0f,
    var respawnWaitTimer: Float = 0f,
    var hyperspaceVanishTimer: Float = 0f,
    var hyperspaceCooldown: Float = 0f,
    var thrusting: Boolean = false,
    var shieldActive: Boolean = false,
    var shieldEnergy: Float = 100f,
    var shieldCooldownTimer: Float = 0f,
    var shieldLockedOut: Boolean = false,
    var weaponTier: Int = 1,
    var overdriveTimer: Float = 0f,
    var fireCooldown: Float = 0f,
    var novaBombs: Int = 1,
    var comboMultiplier: Int = 1,
    var comboTimer: Float = 0f,
    var warpHitFlashTimer: Float = 0f,
)

data class AsteroidEntity(
    val id: Int,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var angleDeg: Float,
    var spinDegPerSec: Float,
    val size: RockSize,
    val material: RockMaterial,
    var hp: Int,
    val maxHp: Int,
    val radius: Float,
    var hitFlashTimer: Float = 0f,
)

data class ProjectileEntity(
    val id: Int,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var angleDeg: Float,
    var ttl: Float,
    val fromPlayer: Boolean,
    val damage: Int,
    val piercing: Boolean,
    val isPlasma: Boolean,
    var radius: Float = 5f,
    var lastHitId: Int = -1,
)

data class RaiderEntity(
    val id: Int,
    val kind: RaiderKind,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var angleDeg: Float,
    var radius: Float,
    var hp: Int,
    var fireTimer: Float,
    var aiTimer: Float = 0f,
    var armTimer: Float = 0f,
    var armed: Boolean = false,
    var minesRemaining: Int = 0,
    var hitFlashTimer: Float = 0f,
)

data class DropEntity(
    val id: Int,
    val type: DropType,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var ttl: Float = 10.0f,
    val radius: Float = 16f,
)

data class BossTurret(
    val offsetX: Float,
    val offsetY: Float,
    var hp: Int,
    val maxHp: Int,
    val radius: Float = 16f,
    var hitFlashTimer: Float = 0f,
)

data class BossPylon(
    var orbitAngleDeg: Float,
    val orbitRadius: Float,
    var hp: Int,
    val maxHp: Int,
    val radius: Float = 15f,
    var hitFlashTimer: Float = 0f,
)

data class BossEntity(
    val kind: BossKind,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var angleDeg: Float,
    var hp: Int,
    val maxHp: Int,
    val radius: Float,
    var phase: Int = 1,
    var attackTimer: Float = 1.6f,
    var secondaryTimer: Float = 3.2f,
    var shieldWindowTimer: Float = 0f,
    var shieldActive: Boolean = false,
    var hitFlashTimer: Float = 0f,
    val turrets: MutableList<BossTurret> = mutableListOf(),
    val pylons: MutableList<BossPylon> = mutableListOf(),
)

data class WarpEntity(
    val id: Int,
    val kind: WarpEntityKind,
    var x: Float,
    var y: Float,
    var zDepth: Float,
    var speedZ: Float,
    var radius: Float,
    var width: Float = 72f,
    var height: Float = 26f,
)

data class WarpTunnelState(
    var active: Boolean = false,
    var timeRemaining: Float = 18.0f,
    var totalDuration: Float = 18.0f,
    var ringPhase: Float = 0f,
    var spawnTimer: Float = 0.5f,
    var coresCollected: Int = 0,
    var crystalsDestroyed: Int = 0,
    var bonusScoreEarned: Int = 0,
    var novaAwarded: Boolean = false,
    var streakActive: Boolean = true,
    val entities: MutableList<WarpEntity> = mutableListOf(),
)

data class NovaWaveState(
    var active: Boolean = false,
    var x: Float = 0f,
    var y: Float = 0f,
    var radius: Float = 0f,
    val maxRadius: Float = 380f,
    var elapsed: Float = 0f,
    val duration: Float = 0.45f,
)

data class HudSnapshot(
    val mode: GameMode = GameMode.SUPER_BLASTER,
    val phase: GamePhase = GamePhase.READY,
    val score: Int = 0,
    val highScore: Int = 0,
    val superBlasterHighScore: Int = 0,
    val classicHighScore: Int = 0,
    val newBest: Boolean = false,
    val lives: Int = 3,
    val sector: Int = 1,
    val sectorName: String = "KEPLER BELT",
    val wave: Int = 1,
    val loop: Int = 1,
    val weaponTier: Int = 1,
    val overdriveSeconds: Float = 0f,
    val shieldEnergy: Float = 100f,
    val shieldLockedOut: Boolean = false,
    val hyperspaceCooldown: Float = 0f,
    val novaBombs: Int = 1,
    val comboMultiplier: Int = 1,
    val bossActive: Boolean = false,
    val bossName: String = "",
    val bossHp: Int = 0,
    val bossMaxHp: Int = 0,
    val warpTimeRemaining: Float = 0f,
    val warpCoresCollected: Int = 0,
    val warpCrystalsDestroyed: Int = 0,
    val warpBonusScore: Int = 0,
    val warpNovaAwarded: Boolean = false,
    val highestSector: Int = 1,
)

data class AstroSettings(
    val soundEnabled: Boolean = true,
    val audioMode: AudioMode = AudioMode.AMIGA_16BIT,
    val hapticsEnabled: Boolean = true,
    val controlScheme: ControlScheme = ControlScheme.TWIN_THRUST,
    val autoFireEnabled: Boolean = false,
    val reducedMotion: Boolean = false,
)

data class AstroSaveData(
    val superBlasterHighScore: Int = 0,
    val classicHighScore: Int = 0,
    val highestSector: Int = 1,
    val settings: AstroSettings = AstroSettings(),
)

object AstroPaletteTokens {
    const val BG_CANVAS = "#0B1020"
    const val SURFACE_HUD = "#11182C"
    const val SURFACE_CARD_ELEVATED = "#18223D"
    const val BORDER_SUBTLE = "#2B3A5C"
    const val TEXT_PRIMARY = "#F8FAFC"
    const val TEXT_SECONDARY = "#94A3B8"
    const val ACCENT_PRIMARY = "#22D3EE"
    const val ACCENT_WARN = "#F59E0B"
    const val ACCENT_DANGER = "#FB7185"
    const val ACCENT_SUCCESS = "#34D399"
}

sealed class SimEvent {
    data class FireWeapon(val tier: Int, val isOverdrive: Boolean) : SimEvent()
    data object EnemyShot : SimEvent()
    data class AsteroidSplit(
        val size: RockSize,
        val material: RockMaterial,
        val x: Float,
        val y: Float,
    ) : SimEvent()
    data class FerriteClang(val x: Float, val y: Float) : SimEvent()
    data class CryoShatter(val x: Float, val y: Float) : SimEvent()
    data class HeartbeatTick(val highPitch: Boolean) : SimEvent()
    data class HyperspaceJump(val x: Float, val y: Float, val overloaded: Boolean) : SimEvent()
    data class ShieldBounce(val x: Float, val y: Float) : SimEvent()
    data class NovaDetonate(val x: Float, val y: Float) : SimEvent()
    data class MineBeep(val x: Float, val y: Float) : SimEvent()
    data class MineExplode(val x: Float, val y: Float) : SimEvent()
    data class SaucerDestroyed(val kind: RaiderKind, val x: Float, val y: Float) : SimEvent()
    data class PickupCollected(val type: DropType, val x: Float, val y: Float, val points: Int) : SimEvent()
    data object ExtraLife : SimEvent()
    data class BossHit(val x: Float, val y: Float) : SimEvent()
    data class BossExplode(val x: Float, val y: Float) : SimEvent()
    data class PlayerDied(val x: Float, val y: Float) : SimEvent()
    data class ScorePopup(val x: Float, val y: Float, val text: String, val colorHex: String) : SimEvent()
    data class WaveCleared(val sector: Int, val wave: Int) : SimEvent()
    data class WarpCoreCollected(val x: Float, val y: Float) : SimEvent()
}
