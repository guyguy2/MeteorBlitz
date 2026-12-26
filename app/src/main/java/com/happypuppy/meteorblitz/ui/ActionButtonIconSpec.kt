package com.happypuppy.meteorblitz.ui

import com.happypuppy.meteorblitz.sim.GameMode
import com.happypuppy.meteorblitz.sim.WeaponAndUtilitySystem
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure-Kotlin RGBA tuple for zero-allocation touch-button styling and JVM contrast testing.
 */
data class RgbaColor(
    val r: Float,
    val g: Float,
    val b: Float,
    val a: Float,
)

enum class FireButtonState {
    IDLE,
    PRESSED,
}

enum class ShieldButtonState {
    IDLE,
    ACTIVE,
    LOW_ENERGY,
    LOCKED_OUT,
}

enum class HyperspaceButtonState {
    READY,
    RECHARGING,
}

enum class UtilityButtonGlyph {
    SHIELD_ICON,
    HYPERSPACE_ICON,
}

data class FireButtonVisual(
    val state: FireButtonState,
    val fill: RgbaColor,
    val rim: RgbaColor,
    val icon: RgbaColor,
    val core: RgbaColor,
    val iconScale: Float,
)

data class ShieldButtonVisual(
    val state: ShieldButtonState,
    val fill: RgbaColor,
    val rimTrack: RgbaColor,
    val rimArc: RgbaColor,
    val iconOuter: RgbaColor,
    val iconInner: RgbaColor,
    val iconCore: RgbaColor,
    val slashColor: RgbaColor,
    val iconScale: Float,
    val showLockoutSlash: Boolean,
)

data class HyperspaceButtonVisual(
    val state: HyperspaceButtonState,
    val fill: RgbaColor,
    val rimTrack: RgbaColor,
    val rimArc: RgbaColor,
    val iconOuter: RgbaColor,
    val iconInner: RgbaColor,
    val iconScale: Float,
)

/**
 * Pure-Kotlin geometry and state-styling spec for the circular Fire and Shield action buttons.
 * Zero android.* / com.badlogic.gdx.* imports so unit tests verify alignment, bounds, and contrast on JVM.
 */
object ActionButtonIconSpec {
    const val FIRE_BUTTON_RADIUS = 40f
    const val UTILITY_BUTTON_RADIUS = 32f
    const val SHIELD_LOW_ENERGY_THRESHOLD = 30f
    const val SHIELD_MAX_ENERGY = 100f
    const val HYPERSPACE_MAX_COOLDOWN = WeaponAndUtilitySystem.HYPERSPACE_COOLDOWN

    const val BUTTON_RIM_THICKNESS = 2.2f

    // Fire crosshair / reticle geometry (centered at 0,0 inside radius = 40f).
    const val FIRE_RING_INNER_RADIUS = 12.4f
    const val FIRE_RING_OUTER_RADIUS = 15.6f
    const val FIRE_TICK_INNER_OFFSET = 7.8f
    const val FIRE_TICK_OUTER_OFFSET = 21.6f
    const val FIRE_TICK_THICKNESS = 3.2f
    const val FIRE_CENTER_DOT_RADIUS = 3.4f

    // Shield crest polygon vertices (counter-clockwise, strictly convex, centered at 0,0 inside radius = 32f).
    val SHIELD_OUTER_X = floatArrayOf(0.0f, -14.0f, -13.2f, -8.0f, 0.0f, 8.0f, 13.2f, 14.0f)
    val SHIELD_OUTER_Y = floatArrayOf(17.2f, 12.0f, -0.8f, -11.2f, -17.2f, -11.2f, -0.8f, 12.0f)
    const val SHIELD_INNER_SCALE = 0.68f

    // Center diamond core inside the shield crest.
    val SHIELD_CORE_X = floatArrayOf(0.0f, -4.2f, 0.0f, 4.2f)
    val SHIELD_CORE_Y = floatArrayOf(6.2f, 0.0f, -6.6f, 0.0f)

    // Diagonal slash endpoints for locked-out shield state.
    const val SHIELD_SLASH_HALF_X = 14.2f
    const val SHIELD_SLASH_HALF_Y = 14.2f
    const val SHIELD_SLASH_THICKNESS = 2.8f

    // Precomputed unit circle starting at 12 o'clock (90 deg) sweeping clockwise for zero-alloc rings & arcs.
    const val RING_SEGMENTS = 32
    val UNIT_COS = FloatArray(RING_SEGMENTS + 1) { i ->
        val angle = (PI * 0.5) - (2.0 * PI * i.toDouble() / RING_SEGMENTS.toDouble())
        cos(angle).toFloat()
    }
    val UNIT_SIN = FloatArray(RING_SEGMENTS + 1) { i ->
        val angle = (PI * 0.5) - (2.0 * PI * i.toDouble() / RING_SEGMENTS.toDouble())
        sin(angle).toFloat()
    }

    private val FIRE_IDLE = FireButtonVisual(
        state = FireButtonState.IDLE,
        fill = RgbaColor(0.13f, 0.83f, 0.93f, 0.30f),
        rim = RgbaColor(0.13f, 0.83f, 0.93f, 0.72f),
        icon = RgbaColor(0.97f, 0.98f, 0.99f, 0.94f),
        core = RgbaColor(0.97f, 0.98f, 0.99f, 0.96f),
        iconScale = 1.0f,
    )

    private val FIRE_PRESSED = FireButtonVisual(
        state = FireButtonState.PRESSED,
        fill = RgbaColor(0.13f, 0.83f, 0.93f, 0.54f),
        rim = RgbaColor(0.76f, 0.97f, 1.00f, 0.98f),
        icon = RgbaColor(1.00f, 1.00f, 1.00f, 1.00f),
        core = RgbaColor(1.00f, 0.95f, 0.78f, 1.00f),
        iconScale = 0.93f,
    )

    private val SHIELD_IDLE = ShieldButtonVisual(
        state = ShieldButtonState.IDLE,
        fill = RgbaColor(0.20f, 0.83f, 0.60f, 0.30f),
        rimTrack = RgbaColor(0.11f, 0.22f, 0.26f, 0.55f),
        rimArc = RgbaColor(0.20f, 0.83f, 0.60f, 0.78f),
        iconOuter = RgbaColor(0.97f, 0.98f, 0.99f, 0.94f),
        iconInner = RgbaColor(0.07f, 0.21f, 0.22f, 0.68f),
        iconCore = RgbaColor(0.45f, 0.95f, 0.78f, 0.92f),
        slashColor = RgbaColor(0.98f, 0.44f, 0.52f, 0.0f),
        iconScale = 1.0f,
        showLockoutSlash = false,
    )

    private val SHIELD_ACTIVE = ShieldButtonVisual(
        state = ShieldButtonState.ACTIVE,
        fill = RgbaColor(0.20f, 0.83f, 0.60f, 0.56f),
        rimTrack = RgbaColor(0.12f, 0.34f, 0.30f, 0.65f),
        rimArc = RgbaColor(0.75f, 1.00f, 0.90f, 0.98f),
        iconOuter = RgbaColor(1.00f, 1.00f, 1.00f, 1.00f),
        iconInner = RgbaColor(0.16f, 0.68f, 0.56f, 0.88f),
        iconCore = RgbaColor(1.00f, 1.00f, 1.00f, 1.00f),
        slashColor = RgbaColor(0.98f, 0.44f, 0.52f, 0.0f),
        iconScale = 1.04f,
        showLockoutSlash = false,
    )

    private val SHIELD_LOW_ENERGY = ShieldButtonVisual(
        state = ShieldButtonState.LOW_ENERGY,
        fill = RgbaColor(0.96f, 0.62f, 0.04f, 0.28f),
        rimTrack = RgbaColor(0.26f, 0.18f, 0.08f, 0.58f),
        rimArc = RgbaColor(0.96f, 0.62f, 0.04f, 0.92f),
        iconOuter = RgbaColor(0.99f, 0.96f, 0.88f, 0.92f),
        iconInner = RgbaColor(0.26f, 0.17f, 0.06f, 0.70f),
        iconCore = RgbaColor(0.98f, 0.74f, 0.22f, 0.94f),
        slashColor = RgbaColor(0.98f, 0.44f, 0.52f, 0.0f),
        iconScale = 0.98f,
        showLockoutSlash = false,
    )

    private val SHIELD_LOW_ENERGY_PRESSED = ShieldButtonVisual(
        state = ShieldButtonState.LOW_ENERGY,
        fill = RgbaColor(0.96f, 0.62f, 0.04f, 0.44f),
        rimTrack = RgbaColor(0.32f, 0.22f, 0.08f, 0.65f),
        rimArc = RgbaColor(1.00f, 0.82f, 0.36f, 0.98f),
        iconOuter = RgbaColor(1.00f, 0.98f, 0.92f, 0.98f),
        iconInner = RgbaColor(0.32f, 0.20f, 0.06f, 0.72f),
        iconCore = RgbaColor(1.00f, 0.86f, 0.40f, 0.98f),
        slashColor = RgbaColor(0.98f, 0.44f, 0.52f, 0.0f),
        iconScale = 0.95f,
        showLockoutSlash = false,
    )

    private val SHIELD_LOCKED_OUT = ShieldButtonVisual(
        state = ShieldButtonState.LOCKED_OUT,
        fill = RgbaColor(0.98f, 0.44f, 0.52f, 0.20f),
        rimTrack = RgbaColor(0.28f, 0.12f, 0.16f, 0.62f),
        rimArc = RgbaColor(0.98f, 0.44f, 0.52f, 0.86f),
        iconOuter = RgbaColor(0.96f, 0.86f, 0.88f, 0.58f),
        iconInner = RgbaColor(0.20f, 0.09f, 0.14f, 0.72f),
        iconCore = RgbaColor(0.98f, 0.44f, 0.52f, 0.42f),
        slashColor = RgbaColor(0.98f, 0.44f, 0.52f, 0.96f),
        iconScale = 0.94f,
        showLockoutSlash = true,
    )

    private val SHIELD_LOCKED_OUT_PRESSED = ShieldButtonVisual(
        state = ShieldButtonState.LOCKED_OUT,
        fill = RgbaColor(0.98f, 0.44f, 0.52f, 0.30f),
        rimTrack = RgbaColor(0.34f, 0.14f, 0.18f, 0.70f),
        rimArc = RgbaColor(1.00f, 0.56f, 0.64f, 0.94f),
        iconOuter = RgbaColor(0.98f, 0.90f, 0.92f, 0.68f),
        iconInner = RgbaColor(0.24f, 0.10f, 0.16f, 0.76f),
        iconCore = RgbaColor(0.98f, 0.52f, 0.60f, 0.52f),
        slashColor = RgbaColor(1.00f, 0.52f, 0.60f, 1.00f),
        iconScale = 0.92f,
        showLockoutSlash = true,
    )

    private val HYPERSPACE_READY = HyperspaceButtonVisual(
        state = HyperspaceButtonState.READY,
        fill = RgbaColor(0.20f, 0.83f, 0.60f, 0.30f),
        rimTrack = RgbaColor(0.11f, 0.22f, 0.26f, 0.55f),
        rimArc = RgbaColor(0.20f, 0.83f, 0.60f, 0.88f),
        iconOuter = RgbaColor(0.97f, 0.98f, 0.99f, 0.94f),
        iconInner = RgbaColor(0.45f, 0.95f, 0.78f, 0.92f),
        iconScale = 1.0f,
    )

    private val HYPERSPACE_RECHARGING = HyperspaceButtonVisual(
        state = HyperspaceButtonState.RECHARGING,
        fill = RgbaColor(0.20f, 0.83f, 0.60f, 0.16f),
        rimTrack = RgbaColor(0.11f, 0.22f, 0.26f, 0.58f),
        rimArc = RgbaColor(0.96f, 0.62f, 0.04f, 0.90f),
        iconOuter = RgbaColor(0.92f, 0.96f, 0.98f, 0.66f),
        iconInner = RgbaColor(0.20f, 0.83f, 0.60f, 0.54f),
        iconScale = 0.94f,
    )

    fun resolveFireVisual(fireHeld: Boolean): FireButtonVisual =
        if (fireHeld) FIRE_PRESSED else FIRE_IDLE

    fun resolveShieldVisual(
        shieldActive: Boolean,
        shieldHeld: Boolean,
        shieldEnergy: Float,
        shieldLockedOut: Boolean,
    ): ShieldButtonVisual = when {
        shieldLockedOut -> if (shieldHeld) SHIELD_LOCKED_OUT_PRESSED else SHIELD_LOCKED_OUT
        shieldActive -> SHIELD_ACTIVE
        shieldEnergy < SHIELD_LOW_ENERGY_THRESHOLD -> if (shieldHeld) SHIELD_LOW_ENERGY_PRESSED else SHIELD_LOW_ENERGY
        else -> SHIELD_IDLE
    }

    fun shieldEnergyFraction(shieldEnergy: Float): Float =
        (shieldEnergy / SHIELD_MAX_ENERGY).coerceIn(0f, 1f)

    fun resolveHyperspaceVisual(hyperspaceCooldown: Float): HyperspaceButtonVisual =
        if (hyperspaceCooldown <= 0f) HYPERSPACE_READY else HYPERSPACE_RECHARGING

    fun hyperspaceReadyFraction(hyperspaceCooldown: Float): Float =
        (1f - (hyperspaceCooldown / HYPERSPACE_MAX_COOLDOWN)).coerceIn(0f, 1f)

    fun utilityGlyphFor(mode: GameMode): UtilityButtonGlyph =
        if (mode == GameMode.CLASSIC_1979) UtilityButtonGlyph.HYPERSPACE_ICON else UtilityButtonGlyph.SHIELD_ICON

    fun utilityTextLabelFor(mode: GameMode): String? = null

    fun fireTextLabel(): String? = null
}
