package com.happypuppy.meteorblitz.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.meteorblitz.sim.SplitMix64
import com.happypuppy.meteorblitz.sim.ToroidalMath
import com.happypuppy.meteorblitz.sim.WarpTunnelState
import com.happypuppy.meteorblitz.ui.GameUiPrimitives
import kotlin.math.max
import kotlin.math.sin

private class StarSpec(
    val baseX: Float,
    val baseY: Float,
    val depth: Float,
    val size: Float,
    val phase: Float,
    val tint: Color,
)

class StarfieldRenderer {
    private val stars: Array<StarSpec>
    private val tmpColor = Color()
    private var elapsed = 0f

    init {
        val rng = SplitMix64(0x57A2_F131L)
        val palette = arrayOf(
            Color(0.92f, 0.97f, 1.0f, 1f),
            Color(0.55f, 0.88f, 1.0f, 1f),
            Color(1.0f, 0.85f, 0.62f, 1f),
        )
        stars = Array(54) { idx ->
            val layer = idx % 3
            val depth = when (layer) {
                0 -> 0.08f
                1 -> 0.18f
                else -> 0.34f
            }
            StarSpec(
                baseX = rng.nextRange(0f, 1280f),
                baseY = rng.nextRange(0f, ToroidalMath.ARENA_H),
                depth = depth,
                size = 1.1f + layer * 0.65f,
                phase = rng.nextRange(0f, 6.283f),
                tint = palette[idx % palette.size],
            )
        }
    }

    fun update(dt: Float) {
        elapsed += dt
    }

    fun renderBackdrop(
        batch: SpriteBatch,
        tex: Texture,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val scale = max(worldW / tex.width.toFloat(), worldH / tex.height.toFloat())
        val drawW = tex.width * scale
        val drawH = tex.height * scale
        batch.setColor(0.92f, 0.94f, 1.0f, 1f)
        batch.draw(
            tex,
            leftX + (worldW - drawW) * 0.5f,
            bottomY + (worldH - drawH) * 0.5f,
            drawW,
            drawH,
        )
        batch.setColor(Color.WHITE)
    }

    fun renderParallaxStars(
        shapes: ShapeRenderer,
        shipVx: Float,
        shipVy: Float,
        leftX: Float,
        worldW: Float,
        reducedMotion: Boolean,
    ) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        val motionMul = if (reducedMotion) 0f else 1f
        for (i in stars.indices) {
            val s = stars[i]
            val sx = wrapRange(s.baseX - shipVx * s.depth * 0.45f * motionMul, leftX, worldW)
            val sy = ToroidalMath.wrapY(s.baseY - shipVy * s.depth * 0.35f * motionMul)
            val twinkle = if (reducedMotion) {
                0.70f
            } else {
                0.45f + 0.45f * (0.5f + 0.5f * sin(elapsed * (1.8f + s.depth * 5f) + s.phase))
            }
            tmpColor.set(s.tint.r, s.tint.g, s.tint.b, twinkle)
            shapes.color = tmpColor
            shapes.circle(sx, sy, s.size, 8)
        }
        shapes.end()
    }

    fun renderWarpTunnelCorridor(
        shapes: ShapeRenderer,
        warp: WarpTunnelState,
        leftX: Float,
        worldW: Float,
        reducedMotion: Boolean,
    ) {
        GameUiPrimitives.enableAlphaBlend()
        val cx = ToroidalMath.ARENA_W * 0.5f
        val cy = ToroidalMath.ARENA_H * 0.54f
        val maxHalfW = worldW * 0.56f
        val maxHalfH = ToroidalMath.ARENA_H * 0.56f

        shapes.begin(ShapeRenderer.ShapeType.Line)
        // Radial perspective rails.
        val railAngles = 12
        tmpColor.set(0.13f, 0.83f, 0.93f, 0.28f)
        shapes.color = tmpColor
        for (k in 0 until railAngles) {
            val deg = k * (360f / railAngles)
            val rx = ToroidalMath.cosDeg(deg)
            val ry = ToroidalMath.sinDeg(deg)
            shapes.line(cx + rx * 28f, cy + ry * 18f, cx + rx * maxHalfW, cy + ry * maxHalfH)
        }

        // Zooming concentric corridor rings.
        val ringCount = 9
        for (i in 0 until ringCount) {
            val rawT = (i.toFloat() / ringCount.toFloat() + (if (reducedMotion) 0f else warp.ringPhase)) % 1f
            val depth = rawT * rawT
            val rw = 38f + depth * maxHalfW * 1.95f
            val rh = 24f + depth * maxHalfH * 1.95f
            val alpha = (0.15f + 0.65f * depth).coerceIn(0f, 0.85f)
            if (i % 2 == 0) {
                tmpColor.set(0.13f, 0.83f, 0.93f, alpha)
            } else {
                tmpColor.set(0.22f, 0.52f, 0.96f, alpha * 0.8f)
            }
            shapes.color = tmpColor
            shapes.rect(cx - rw * 0.5f, cy - rh * 0.5f, rw, rh)
        }
        shapes.end()
    }

    private fun wrapRange(value: Float, start: Float, span: Float): Float {
        if (span <= 0f) return value
        var r = (value - start) % span
        if (r < 0f) r += span
        return start + r
    }
}
