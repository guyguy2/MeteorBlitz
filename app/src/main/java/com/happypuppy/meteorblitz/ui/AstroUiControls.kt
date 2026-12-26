package com.happypuppy.meteorblitz.ui

import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin presentation tier for icon-first UI controls per Section 2.4 of
 * games/common_ui/STANDARDS.md. Zero android.* or com.badlogic.gdx.* imports.
 */
enum class ControlTier {
    ICON_ONLY,
    ICON_AND_LABEL,
}

enum class AstroIconGlyph {
    PAUSE,
    FIRE_RETICLE,
    SHIELD_CREST,
    HYPERSPACE_PORTAL,
    ARROW_LEFT,
    ARROW_RIGHT,
    THRUSTER,
    NOVA_STARBURST,
    HELP,
    GEAR,
    INFO,
    RESTART,
    HOME,
    CLOSE,
    SPEAKER,
    MUSIC,
    HAPTICS,
    GAMEPAD,
    RAPID_BOLT,
    MOTION,
}

data class AstroUiControlSpec(
    val id: String,
    val contentDescription: String,
    val tier: ControlTier,
    val glyph: AstroIconGlyph,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val screenGroup: String,
) {
    val right: Float get() = x + w
    val top: Float get() = y + h

    fun overlaps(other: AstroUiControlSpec): Boolean =
        x < other.right && right > other.x && y < other.top && top > other.y

    fun minGapTo(other: AstroUiControlSpec): Float {
        val dx = max(0f, max(other.x - right, x - other.right))
        val dy = max(0f, max(other.y - top, y - other.top))
        return if (dx > 0f && dy > 0f) min(dx, dy) else max(dx, dy)
    }
}

/**
 * Canonical registry of Meteor Blasters Tier 1 (icon-only) and Tier 2 (icon + label)
 * controls in 960x540 Y-up landscape virtual space.
 */
object AstroUiControls {
    const val WORLD_W: Float = 960f
    const val WORLD_H: Float = 540f
    // 64u guarantees >= 48.8dp physical touch targets on Pixel_10 (411.4dp height / 540u).
    const val MIN_TOUCH: Float = 64f
    const val MIN_GAP: Float = 8f
    const val ICON_LABEL_GAP: Float = 7f
    const val SETTINGS_ICON_OFFSET_X: Float = 22f
    const val SETTINGS_LABEL_OFFSET_X: Float = 42f
    const val SETTINGS_VALUE_RIGHT_INSET: Float = 14f
    const val MODAL_CLOSE_SIZE: Float = 64f
    const val MODAL_CLOSE_INSET: Float = 10f
    const val SETTINGS_CARD_W: Float = 740f
    const val SETTINGS_CARD_H: Float = 460f
    const val SETTINGS_COL_W: Float = 334f

    val allControls: List<AstroUiControlSpec> = listOf(
        // Top HUD (visual 64x48 inside 56u HUD bar, expanded 64x64 touch target y=476..540)
        AstroUiControlSpec("hud_pause", "Pause game", ControlTier.ICON_ONLY, AstroIconGlyph.PAUSE, 882f, 476f, 64f, 64f, "hud"),

        // Gameplay touch pads (classic & action buttons)
        AstroUiControlSpec("pad_rotate_left", "Rotate ship left", ControlTier.ICON_ONLY, AstroIconGlyph.ARROW_LEFT, 24f, 36f, 68f, 64f, "gameplay"),
        AstroUiControlSpec("pad_rotate_right", "Rotate ship right", ControlTier.ICON_ONLY, AstroIconGlyph.ARROW_RIGHT, 106f, 36f, 68f, 64f, "gameplay"),
        AstroUiControlSpec("pad_thrust", "Thrust forward", ControlTier.ICON_ONLY, AstroIconGlyph.THRUSTER, 692f, 34f, 68f, 68f, "gameplay"),
        AstroUiControlSpec("pad_shield", "Activate shield", ControlTier.ICON_ONLY, AstroIconGlyph.SHIELD_CREST, 776f, 34f, 64f, 64f, "gameplay_super"),
        AstroUiControlSpec("pad_hyperspace", "Activate hyperspace jump", ControlTier.ICON_ONLY, AstroIconGlyph.HYPERSPACE_PORTAL, 776f, 34f, 64f, 64f, "gameplay_classic"),
        AstroUiControlSpec("pad_fire", "Fire weapon", ControlTier.ICON_ONLY, AstroIconGlyph.FIRE_RETICLE, 856f, 32f, 80f, 80f, "gameplay"),
        AstroUiControlSpec("pad_nova", "Detonate Nova EMP", ControlTier.ICON_ONLY, AstroIconGlyph.NOVA_STARBURST, 856f, 128f, 64f, 64f, "gameplay"),

        // Ready / Title modal (card 520x436 centered at 480, 248 -> x=220, y=30)
        AstroUiControlSpec("ready_how_to_play", "How to play", ControlTier.ICON_AND_LABEL, AstroIconGlyph.HELP, 244f, 50f, 226f, 64f, "ready"),
        AstroUiControlSpec("ready_settings", "Open settings", ControlTier.ICON_AND_LABEL, AstroIconGlyph.GEAR, 490f, 50f, 226f, 64f, "ready"),

        // Pause modal (card 440x360 centered at 480, 246 -> x=260, y=66)
        AstroUiControlSpec("pause_restart", "Restart mission", ControlTier.ICON_AND_LABEL, AstroIconGlyph.RESTART, 284f, 164f, 188f, 64f, "pause"),
        AstroUiControlSpec("pause_settings", "Open settings", ControlTier.ICON_AND_LABEL, AstroIconGlyph.GEAR, 488f, 164f, 188f, 64f, "pause"),
        AstroUiControlSpec("pause_main_menu", "Return to main menu", ControlTier.ICON_AND_LABEL, AstroIconGlyph.HOME, 284f, 88f, 392f, 64f, "pause"),

        // Game Over modal (card 440x328 centered at 480, 246 -> x=260, y=82)
        AstroUiControlSpec("game_over_main_menu", "Return to main menu", ControlTier.ICON_AND_LABEL, AstroIconGlyph.HOME, 288f, 104f, 384f, 64f, "game_over"),

        // Settings modal (card 740x460 centered at 480, 248 -> x=110, y=18)
        AstroUiControlSpec("settings_close_x", "Close settings", ControlTier.ICON_ONLY, AstroIconGlyph.CLOSE, 776f, 404f, 64f, 64f, "settings"),
        AstroUiControlSpec("settings_sound", "Toggle sound effects", ControlTier.ICON_AND_LABEL, AstroIconGlyph.SPEAKER, 134f, 326f, 334f, 64f, "settings"),
        AstroUiControlSpec("settings_audio", "Cycle music audio mode", ControlTier.ICON_AND_LABEL, AstroIconGlyph.MUSIC, 134f, 254f, 334f, 64f, "settings"),
        AstroUiControlSpec("settings_haptics", "Toggle haptic feedback", ControlTier.ICON_AND_LABEL, AstroIconGlyph.HAPTICS, 134f, 182f, 334f, 64f, "settings"),
        AstroUiControlSpec("settings_control", "Toggle control scheme", ControlTier.ICON_AND_LABEL, AstroIconGlyph.GAMEPAD, 492f, 326f, 334f, 64f, "settings"),
        AstroUiControlSpec("settings_autofire", "Toggle auto-fire", ControlTier.ICON_AND_LABEL, AstroIconGlyph.RAPID_BOLT, 492f, 254f, 334f, 64f, "settings"),
        AstroUiControlSpec("settings_motion", "Toggle reduced motion", ControlTier.ICON_AND_LABEL, AstroIconGlyph.MOTION, 492f, 182f, 334f, 64f, "settings"),
        AstroUiControlSpec("settings_about", "About Meteor Blasters", ControlTier.ICON_AND_LABEL, AstroIconGlyph.INFO, 492f, 110f, 334f, 64f, "settings"),

        // How To Play modal (card 680x388 centered at 480, 246 -> x=140, y=52)
        AstroUiControlSpec("how_to_play_close_x", "Close how to play", ControlTier.ICON_ONLY, AstroIconGlyph.CLOSE, 746f, 366f, 64f, 64f, "how_to_play"),

        // About modal (card 480x386 centered at 480, 245 -> x=240, y=52)
        AstroUiControlSpec("about_close_x", "Close about dialog", ControlTier.ICON_ONLY, AstroIconGlyph.CLOSE, 646f, 364f, 64f, 64f, "about"),
    )

    fun controlsInGroup(group: String): List<AstroUiControlSpec> =
        allControls.filter { it.screenGroup == group }
}
