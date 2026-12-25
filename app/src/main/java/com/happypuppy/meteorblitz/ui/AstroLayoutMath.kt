package com.happypuppy.meteorblitz.ui

import com.happypuppy.meteorblitz.sim.ToroidalMath
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Pure-Kotlin safe-area insets in virtual world units (960x540 Y-up landscape space).
 * Zero android.* or com.badlogic.gdx.* imports so layout math is deterministically testable on JVM.
 */
data class SafeAreaInsets(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 0f,
    val bottom: Float = 0f,
)

/**
 * Pure-Kotlin layout, sprite-wrap, text-fitting, and camera-shake math helpers.
 */
object AstroLayoutMath {
    // Pixel_10 landscape height is 411.4dp across 540 virtual units -> 48dp = 63.0u (64u = 48.8dp).
    const val MIN_PHYSICAL_48DP_WORLD_UNITS: Float = 64f

    const val HUD_PAUSE_VISUAL_W: Float = 64f
    const val HUD_PAUSE_VISUAL_H: Float = 48f
    const val HUD_PAUSE_TOUCH_H: Float = 64f

    fun pixelInsetsToWorld(
        leftPx: Int,
        topPx: Int,
        rightPx: Int,
        bottomPx: Int,
        screenW: Int,
        screenH: Int,
        worldW: Float,
        worldH: Float,
    ): SafeAreaInsets {
        if (screenW <= 0 || screenH <= 0 || worldW <= 0f || worldH <= 0f) {
            return SafeAreaInsets()
        }
        val scaleX = worldW / screenW.toFloat()
        val scaleY = worldH / screenH.toFloat()
        val maxH = worldW * 0.22f
        val left = (leftPx.coerceAtLeast(0) * scaleX).coerceAtMost(maxH)
        val right = (rightPx.coerceAtLeast(0) * scaleX).coerceAtMost(maxH)
        val top = (topPx.coerceAtLeast(0) * scaleY).coerceAtMost(40f)
        val bottom = (bottomPx.coerceAtLeast(0) * scaleY).coerceAtMost(64f)
        return SafeAreaInsets(left = left, top = top, right = right, bottom = bottom)
    }

    fun unshakenLeftX(worldW: Float): Float = ToroidalMath.WORLD_W * 0.5f - worldW * 0.5f
    fun unshakenRightX(worldW: Float): Float = ToroidalMath.WORLD_W * 0.5f + worldW * 0.5f
    fun unshakenBottomY(worldH: Float): Float = ToroidalMath.WORLD_H * 0.5f - worldH * 0.5f

    fun hudLeftPadX(leftX: Float, insets: SafeAreaInsets): Float =
        leftX + maxOf(22f, insets.left + 12f)

    fun hudPauseVisualX(
        rightX: Float,
        insets: SafeAreaInsets,
        visualW: Float = HUD_PAUSE_VISUAL_W,
    ): Float = rightX - maxOf(14f, insets.right + 10f) - visualW

    fun hudPauseTouchY(): Float = ToroidalMath.ARENA_H - (HUD_PAUSE_TOUCH_H - ToroidalMath.HUD_H)

    fun hudMeterX(leftX: Float, worldW: Float, insets: SafeAreaInsets): Float =
        maxOf(leftX + worldW * 0.28f, hudLeftPadX(leftX, insets) + 196f)

    fun controlLeftEdge(leftX: Float, insets: SafeAreaInsets): Float =
        leftX + maxOf(24f, insets.left + 12f)

    fun controlRightEdge(rightX: Float, insets: SafeAreaInsets): Float =
        rightX - maxOf(24f, insets.right + 12f)

    fun controlBottomEdge(bottomY: Float, insets: SafeAreaInsets): Float =
        bottomY + maxOf(24f, insets.bottom + 10f)

    fun clampStickAnchorX(
        wx: Float,
        leftX: Float,
        leftSplit: Float,
        stickRadius: Float,
        insets: SafeAreaInsets,
    ): Float {
        val minX = leftX + maxOf(12f, insets.left + 12f) + stickRadius
        val maxX = maxOf(minX, leftSplit - 20f)
        return wx.coerceIn(minX, maxX)
    }

    fun clampStickAnchorY(
        wy: Float,
        bottomY: Float,
        stickRadius: Float,
        insets: SafeAreaInsets,
    ): Float {
        val minY = bottomY + maxOf(12f, insets.bottom + 10f) + stickRadius
        val maxY = maxOf(minY, ToroidalMath.ARENA_H - stickRadius)
        return wy.coerceIn(minY, maxY)
    }

    fun spriteDrawWidth(texWidth: Int, texHeight: Int, targetHeight: Float): Float {
        val aspect = texWidth.toFloat() / texHeight.coerceAtLeast(1).toFloat()
        return targetHeight * aspect
    }

    /**
     * Margin from arena edges at which toroidal wrap-ghosts must be rendered.
     * Uses half the sprite's diagonal (with 4% safety buffer) so wide and rotated sprites
     * never clip at x = 0 / ARENA_W or y = 0 / ARENA_H seams.
     */
    fun toroidalWrapMargin(texWidth: Int, texHeight: Int, targetHeight: Float): Float {
        val drawW = spriteDrawWidth(texWidth, texHeight, targetHeight)
        return hypot(drawW, targetHeight) * 0.52f
    }

    fun fittedTextScale(measuredWidthAtPreferred: Float, preferredScale: Float, maxWidth: Float): Float {
        if (measuredWidthAtPreferred <= maxWidth || measuredWidthAtPreferred <= 0f || maxWidth <= 0f) {
            return preferredScale
        }
        return preferredScale * (maxWidth / measuredWidthAtPreferred)
    }

    fun computeShakeX(trauma: Float, elapsed: Float, reducedMotion: Boolean, frozen: Boolean): Float {
        if (frozen || reducedMotion || trauma <= 0.01f) return 0f
        val mag = trauma * trauma * 8.5f
        return sin(elapsed * 53f) * mag
    }

    fun computeShakeY(trauma: Float, elapsed: Float, reducedMotion: Boolean, frozen: Boolean): Float {
        if (frozen || reducedMotion || trauma <= 0.01f) return 0f
        val mag = trauma * trauma * 8.5f
        return sin(elapsed * 67f + 1.1f) * mag
    }
}
