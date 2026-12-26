package com.happypuppy.meteorblitz.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Zero-allocation ShapeRenderer vector iconography for Meteor Blitz / Meteor Blasters.
 * Precomputes radial unit vectors once so render() never allocates or calls trig in loops.
 *
 * Caller must have an active ShapeRenderer.begin(ShapeType.Filled) pass
 * (with GameUiPrimitives.enableAlphaBlend() already called).
 */
object AstroUiIcons {
    private const val DEG_TO_RAD = (PI / 180.0).toFloat()

    // Precomputed 8-tooth gear unit vectors
    private val GEAR_COS = FloatArray(8) { i -> cos(i * 45.0 * PI / 180.0).toFloat() }
    private val GEAR_SIN = FloatArray(8) { i -> sin(i * 45.0 * PI / 180.0).toFloat() }

    // Precomputed 8-point EMP starburst unit vectors (16 alternating outer/inner vertices)
    private val BURST_COS = FloatArray(16) { i -> cos((90.0 + i * 22.5) * PI / 180.0).toFloat() }
    private val BURST_SIN = FloatArray(16) { i -> sin((90.0 + i * 22.5) * PI / 180.0).toFloat() }

    // Precomputed Hyperspace portal opposing arc unit vectors (zero-trig in render())
    private const val PORTAL_ARC_SEGMENTS = 12
    private val PORTAL_TOP_COS = FloatArray(PORTAL_ARC_SEGMENTS + 1) { i ->
        cos((38.0 + (104.0 * i) / PORTAL_ARC_SEGMENTS) * PI / 180.0).toFloat()
    }
    private val PORTAL_TOP_SIN = FloatArray(PORTAL_ARC_SEGMENTS + 1) { i ->
        sin((38.0 + (104.0 * i) / PORTAL_ARC_SEGMENTS) * PI / 180.0).toFloat()
    }
    private val PORTAL_BOT_COS = FloatArray(PORTAL_ARC_SEGMENTS + 1) { i ->
        cos((218.0 + (104.0 * i) / PORTAL_ARC_SEGMENTS) * PI / 180.0).toFloat()
    }
    private val PORTAL_BOT_SIN = FloatArray(PORTAL_ARC_SEGMENTS + 1) { i ->
        sin((218.0 + (104.0 * i) / PORTAL_ARC_SEGMENTS) * PI / 180.0).toFloat()
    }

    fun drawLeftArrowIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        // Bold left chevron arrow with solid tail
        shapes.triangle(
            cx - 11.5f * scale, cy,
            cx + 2.5f * scale, cy + 10.5f * scale,
            cx + 2.5f * scale, cy - 10.5f * scale,
        )
        shapes.rect(cx + 1.5f * scale, cy - 4.0f * scale, 10.0f * scale, 8.0f * scale)
    }

    fun drawRightArrowIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.triangle(
            cx + 11.5f * scale, cy,
            cx - 2.5f * scale, cy + 10.5f * scale,
            cx - 2.5f * scale, cy - 10.5f * scale,
        )
        shapes.rect(cx - 11.5f * scale, cy - 4.0f * scale, 10.0f * scale, 8.0f * scale)
    }

    /**
     * Thruster flame + upward thrust chevron icon for classic thrust pad.
     */
    fun drawThrusterIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        outerColor: Color,
        coreColor: Color,
        scale: Float = 1f,
    ) {
        // Outer thrust chevron pointing up
        shapes.color = outerColor
        val thick = 3.2f * scale
        drawThickLine(shapes, cx - 10.5f * scale, cy + 1.0f * scale, cx, cy + 11.2f * scale, thick)
        drawThickLine(shapes, cx + 10.5f * scale, cy + 1.0f * scale, cx, cy + 11.2f * scale, thick)
        shapes.circle(cx, cy + 11.2f * scale, thick * 0.5f, 8)
        shapes.circle(cx - 10.5f * scale, cy + 1.0f * scale, thick * 0.5f, 8)
        shapes.circle(cx + 10.5f * scale, cy + 1.0f * scale, thick * 0.5f, 8)

        // Downward flame plume cone
        shapes.triangle(
            cx - 7.8f * scale, cy - 0.8f * scale,
            cx + 7.8f * scale, cy - 0.8f * scale,
            cx, cy - 13.6f * scale,
        )
        shapes.color = coreColor
        shapes.triangle(
            cx - 4.2f * scale, cy - 1.2f * scale,
            cx + 4.2f * scale, cy - 1.2f * scale,
            cx, cy - 9.0f * scale,
        )
    }

    /**
     * 8-point EMP starburst icon for Nova bomb button.
     */
    fun drawNovaStarburstIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        outerColor: Color,
        coreColor: Color,
        scale: Float = 1f,
    ) {
        shapes.color = outerColor
        val rOut = 13.4f * scale
        val rIn = 5.4f * scale
        for (i in 0 until 16) {
            val next = (i + 1) % 16
            val r1 = if (i % 2 == 0) rOut else rIn
            val r2 = if (next % 2 == 0) rOut else rIn
            shapes.triangle(
                cx, cy,
                cx + BURST_COS[i] * r1, cy + BURST_SIN[i] * r1,
                cx + BURST_COS[next] * r2, cy + BURST_SIN[next] * r2,
            )
        }
        shapes.color = coreColor
        shapes.circle(cx, cy, 4.0f * scale, 12)
    }

    /**
     * Hyperspace warp portal glyph: opposing vortex portal arcs pierced by a jump streak arrow.
     * Precomputed tables keep render() strictly allocation-free and trig-free.
     */
    fun drawHyperspaceIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        outerColor: Color,
        coreColor: Color,
        scale: Float = 1f,
    ) {
        val rIn = 11.2f * scale
        val rOut = 14.0f * scale
        shapes.color = coreColor
        drawPrecomputedArc(shapes, cx, cy, rIn, rOut, PORTAL_TOP_COS, PORTAL_TOP_SIN)
        drawPrecomputedArc(shapes, cx, cy, rIn, rOut, PORTAL_BOT_COS, PORTAL_BOT_SIN)

        // Rounded portal arc caps
        val capR = (rOut - rIn) * 0.5f
        val rMid = (rIn + rOut) * 0.5f
        shapes.circle(cx + PORTAL_TOP_COS[0] * rMid, cy + PORTAL_TOP_SIN[0] * rMid, capR, 8)
        shapes.circle(cx + PORTAL_TOP_COS[PORTAL_ARC_SEGMENTS] * rMid, cy + PORTAL_TOP_SIN[PORTAL_ARC_SEGMENTS] * rMid, capR, 8)
        shapes.circle(cx + PORTAL_BOT_COS[0] * rMid, cy + PORTAL_BOT_SIN[0] * rMid, capR, 8)
        shapes.circle(cx + PORTAL_BOT_COS[PORTAL_ARC_SEGMENTS] * rMid, cy + PORTAL_BOT_SIN[PORTAL_ARC_SEGMENTS] * rMid, capR, 8)

        // Speed streaks flanking central jump shaft
        shapes.color = coreColor
        drawThickLine(shapes, cx - 10.6f * scale, cy + 4.4f * scale, cx - 1.2f * scale, cy + 4.4f * scale, 2.0f * scale)
        shapes.circle(cx - 10.6f * scale, cy + 4.4f * scale, 1.0f * scale, 6)
        shapes.circle(cx - 1.2f * scale, cy + 4.4f * scale, 1.0f * scale, 6)
        drawThickLine(shapes, cx - 8.6f * scale, cy - 4.4f * scale, cx - 1.6f * scale, cy - 4.4f * scale, 2.0f * scale)
        shapes.circle(cx - 8.6f * scale, cy - 4.4f * scale, 1.0f * scale, 6)
        shapes.circle(cx - 1.6f * scale, cy - 4.4f * scale, 1.0f * scale, 6)

        // Primary warp jump arrow shooting through the portal
        shapes.color = outerColor
        drawThickLine(shapes, cx - 12.6f * scale, cy, cx + 4.4f * scale, cy, 2.9f * scale)
        shapes.circle(cx - 12.6f * scale, cy, 1.45f * scale, 8)
        shapes.triangle(
            cx + 12.8f * scale, cy,
            cx + 2.8f * scale, cy + 6.8f * scale,
            cx + 2.8f * scale, cy - 6.8f * scale,
        )
    }

    /**
     * Minimalist gamepad icon for control-scheme settings row.
     */
    fun drawGamepadIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        bgCutout: Color,
        scale: Float = 1f,
    ) {
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 10.6f * scale,
            cy - 6.0f * scale,
            21.2f * scale,
            12.0f * scale,
            4.2f * scale,
            color,
        )
        // Lower grip lobes
        shapes.color = color
        shapes.circle(cx - 7.4f * scale, cy - 4.6f * scale, 3.8f * scale, 12)
        shapes.circle(cx + 7.4f * scale, cy - 4.6f * scale, 3.8f * scale, 12)
        // D-pad cutout on left
        shapes.color = bgCutout
        shapes.rect(cx - 7.8f * scale, cy - 1.0f * scale, 6.4f * scale, 2.2f * scale)
        shapes.rect(cx - 5.7f * scale, cy - 3.1f * scale, 2.2f * scale, 6.4f * scale)
        // Two action button cutouts on right
        shapes.circle(cx + 4.0f * scale, cy - 1.2f * scale, 1.55f * scale, 8)
        shapes.circle(cx + 7.2f * scale, cy + 1.4f * scale, 1.55f * scale, 8)
    }

    /**
     * Rapid-fire lightning bolt icon with speed ticks for auto-fire settings row.
     */
    fun drawRapidBoltIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        secondaryColor: Color,
        scale: Float = 1f,
    ) {
        shapes.color = secondaryColor
        shapes.rect(cx - 10.4f * scale, cy + 2.8f * scale, 5.4f * scale, 1.9f * scale)
        shapes.rect(cx - 9.0f * scale, cy - 1.2f * scale, 4.6f * scale, 1.9f * scale)
        shapes.rect(cx - 10.4f * scale, cy - 5.2f * scale, 5.0f * scale, 1.9f * scale)

        shapes.color = color
        // Upper lightning wedge
        shapes.triangle(
            cx + 4.8f * scale, cy + 9.2f * scale,
            cx - 3.2f * scale, cy - 0.6f * scale,
            cx + 2.2f * scale, cy - 0.6f * scale,
        )
        // Lower lightning wedge
        shapes.triangle(
            cx - 1.2f * scale, cy + 0.8f * scale,
            cx + 6.4f * scale, cy + 0.8f * scale,
            cx - 2.2f * scale, cy - 9.4f * scale,
        )
    }

    fun drawCloseIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val d = 8.0f * scale
        val thick = 3.2f * scale
        drawThickLine(shapes, cx - d, cy - d, cx + d, cy + d, thick)
        drawThickLine(shapes, cx - d, cy + d, cx + d, cy - d, thick)
        shapes.circle(cx - d, cy - d, thick * 0.5f, 8)
        shapes.circle(cx + d, cy + d, thick * 0.5f, 8)
        shapes.circle(cx - d, cy + d, thick * 0.5f, 8)
        shapes.circle(cx + d, cy - d, thick * 0.5f, 8)
    }

    fun drawGearIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        val innerR = 7.4f * scale
        val outerR = 12.6f * scale
        val halfW = 2.4f * scale
        for (i in 0 until 8) {
            val ux = GEAR_COS[i]
            val uy = GEAR_SIN[i]
            val px = -uy * halfW
            val py = ux * halfW
            val x1 = cx + ux * innerR
            val y1 = cy + uy * innerR
            val x2 = cx + ux * outerR
            val y2 = cy + uy * outerR
            drawQuad(
                shapes,
                x1 - px, y1 - py,
                x1 + px, y1 + py,
                x2 + px * 0.82f, y2 + py * 0.82f,
                x2 - px * 0.82f, y2 - py * 0.82f,
            )
        }
        shapes.circle(cx, cy, 9.2f * scale, 22)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 4.3f * scale, 16)
    }

    fun drawHelpIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.circle(cx, cy, 12.2f * scale, 24)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 9.6f * scale, 22)

        shapes.color = color
        drawArcStroke(shapes, cx, cy + 2.8f * scale, 2.3f * scale, 4.9f * scale, startDeg = 175f, endDeg = -45f, segments = 14)
        drawThickLine(shapes, cx + 2.5f * scale, cy + 0.3f * scale, cx, cy - 1.7f * scale, 2.5f * scale)
        shapes.rect(cx - 1.35f * scale, cy - 4.4f * scale, 2.7f * scale, 3.0f * scale)
        shapes.circle(cx, cy - 6.8f * scale, 1.55f * scale, 12)
    }

    fun drawInfoIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.circle(cx, cy, 12.2f * scale, 24)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 9.6f * scale, 22)

        shapes.color = color
        shapes.circle(cx, cy + 5.1f * scale, 1.85f * scale, 12)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 1.65f * scale,
            cy - 6.6f * scale,
            3.3f * scale,
            8.8f * scale,
            1.4f * scale,
            color,
        )
    }

    fun drawRestartIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        val rMid = 10.0f * scale
        val halfThick = 2.1f * scale
        shapes.color = color
        drawArcStroke(shapes, cx, cy, rMid - halfThick, rMid + halfThick, startDeg = -20f, endDeg = -310f, segments = 22)
        drawClockwiseArrowhead(
            shapes = shapes,
            cx = cx,
            cy = cy,
            rMid = rMid,
            angleDeg = 50f,
            tipLen = 6.8f * scale,
            backLen = 1.6f * scale,
            barbHalfW = 5.6f * scale,
        )
    }

    fun drawHomeIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.triangle(
            cx - 13.0f * scale, cy + 0.5f * scale,
            cx + 13.0f * scale, cy + 0.5f * scale,
            cx, cy + 11.8f * scale,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 9.2f * scale,
            cy - 10.8f * scale,
            18.4f * scale,
            12.4f * scale,
            2.0f * scale,
            color,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 3.0f * scale,
            cy - 11.0f * scale,
            6.0f * scale,
            7.6f * scale,
            1.3f * scale,
            bgCutout,
        )
    }

    fun drawSpeakerIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        slashColor: Color,
        muted: Boolean,
        scale: Float = 1f,
    ) {
        shapes.color = color
        shapes.rect(cx - 8.5f * scale, cy - 3.6f * scale, 4.2f * scale, 7.2f * scale)
        drawQuad(
            shapes,
            cx - 4.6f * scale, cy - 3.6f * scale,
            cx + 1.0f * scale, cy - 8.2f * scale,
            cx + 1.0f * scale, cy + 8.2f * scale,
            cx - 4.6f * scale, cy + 3.6f * scale,
        )
        if (!muted) {
            drawArcStroke(shapes, cx + 1.6f * scale, cy, 3.2f * scale, 5.0f * scale, startDeg = 48f, endDeg = -48f, segments = 8)
            drawArcStroke(shapes, cx + 1.6f * scale, cy, 6.8f * scale, 8.6f * scale, startDeg = 52f, endDeg = -52f, segments = 10)
        } else {
            shapes.color = slashColor
            drawThickLine(shapes, cx - 9.0f * scale, cy - 8.4f * scale, cx + 9.2f * scale, cy + 8.4f * scale, 2.5f * scale)
        }
    }

    fun drawMusicNoteIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        slashColor: Color,
        muted: Boolean,
        scale: Float = 1f,
    ) {
        shapes.color = color
        shapes.circle(cx - 5.2f * scale, cy - 5.2f * scale, 3.0f * scale, 12)
        shapes.circle(cx + 4.4f * scale, cy - 3.8f * scale, 3.0f * scale, 12)
        shapes.rect(cx - 3.2f * scale, cy - 5.2f * scale, 2.2f * scale, 12.2f * scale)
        shapes.rect(cx + 6.4f * scale, cy - 3.8f * scale, 2.2f * scale, 12.6f * scale)
        drawQuad(
            shapes,
            cx - 3.2f * scale, cy + 7.0f * scale,
            cx + 8.6f * scale, cy + 9.2f * scale,
            cx + 8.6f * scale, cy + 6.4f * scale,
            cx - 3.2f * scale, cy + 4.2f * scale,
        )
        if (muted) {
            shapes.color = slashColor
            drawThickLine(shapes, cx - 9.0f * scale, cy - 8.2f * scale, cx + 9.2f * scale, cy + 8.4f * scale, 2.5f * scale)
        }
    }

    fun drawHapticsIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        bgCutout: Color,
        slashColor: Color,
        muted: Boolean,
        scale: Float = 1f,
    ) {
        shapes.color = color
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 4.6f * scale, cy - 8.2f * scale, 9.2f * scale, 16.4f * scale, 2.0f * scale, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 3.0f * scale, cy - 5.4f * scale, 6.0f * scale, 10.8f * scale, 1.0f * scale, bgCutout)
        if (!muted) {
            shapes.color = color
            shapes.rect(cx - 7.8f * scale, cy - 5.2f * scale, 1.8f * scale, 10.4f * scale)
            shapes.rect(cx + 6.0f * scale, cy - 5.2f * scale, 1.8f * scale, 10.4f * scale)
            shapes.rect(cx - 10.6f * scale, cy - 2.8f * scale, 1.6f * scale, 5.6f * scale)
            shapes.rect(cx + 9.0f * scale, cy - 2.8f * scale, 1.6f * scale, 5.6f * scale)
        } else {
            shapes.color = slashColor
            drawThickLine(shapes, cx - 9.0f * scale, cy - 8.2f * scale, cx + 9.2f * scale, cy + 8.4f * scale, 2.5f * scale)
        }
    }

    fun drawMotionIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        reduced: Boolean,
        scale: Float = 1f,
    ) {
        shapes.color = color
        val r = 5.4f * scale
        shapes.triangle(cx + 3.0f * scale, cy + r, cx + 3.0f * scale + r, cy, cx + 3.0f * scale, cy - r)
        shapes.triangle(cx + 3.0f * scale, cy + r, cx + 3.0f * scale - r, cy, cx + 3.0f * scale, cy - r)
        if (!reduced) {
            shapes.rect(cx - 9.4f * scale, cy + 3.2f * scale, 6.6f * scale, 2.0f * scale)
            shapes.rect(cx - 10.8f * scale, cy - 1.0f * scale, 7.6f * scale, 2.0f * scale)
            shapes.rect(cx - 8.4f * scale, cy - 5.2f * scale, 5.6f * scale, 2.0f * scale)
        } else {
            shapes.rect(cx - 9.2f * scale, cy - 1.0f * scale, 5.8f * scale, 2.0f * scale)
            drawThickLine(shapes, cx - 8.8f * scale, cy - 7.8f * scale, cx + 8.8f * scale, cy + 7.8f * scale, 2.2f * scale)
        }
    }

    private fun drawPrecomputedArc(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        rIn: Float,
        rOut: Float,
        cosTable: FloatArray,
        sinTable: FloatArray,
    ) {
        for (i in 0 until cosTable.size - 1) {
            val c0 = cosTable[i]
            val s0 = sinTable[i]
            val c1 = cosTable[i + 1]
            val s1 = sinTable[i + 1]
            drawQuad(
                shapes,
                cx + c0 * rIn, cy + s0 * rIn,
                cx + c0 * rOut, cy + s0 * rOut,
                cx + c1 * rOut, cy + s1 * rOut,
                cx + c1 * rIn, cy + s1 * rIn,
            )
        }
    }

    private fun drawArcStroke(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        rIn: Float,
        rOut: Float,
        startDeg: Float,
        endDeg: Float,
        segments: Int,
    ) {
        val step = (endDeg - startDeg) / segments
        var prevRad = startDeg * DEG_TO_RAD
        var prevCos = cos(prevRad)
        var prevSin = sin(prevRad)
        for (i in 1..segments) {
            val nextRad = (startDeg + step * i) * DEG_TO_RAD
            val nextCos = cos(nextRad)
            val nextSin = sin(nextRad)
            drawQuad(
                shapes,
                cx + prevCos * rIn, cy + prevSin * rIn,
                cx + prevCos * rOut, cy + prevSin * rOut,
                cx + nextCos * rOut, cy + nextSin * rOut,
                cx + nextCos * rIn, cy + nextSin * rIn,
            )
            prevCos = nextCos
            prevSin = nextSin
        }
    }

    private fun drawClockwiseArrowhead(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        rMid: Float,
        angleDeg: Float,
        tipLen: Float,
        backLen: Float,
        barbHalfW: Float,
    ) {
        val rad = angleDeg * DEG_TO_RAD
        val ux = cos(rad)
        val uy = sin(rad)
        val tx = uy
        val ty = -ux
        val ax = cx + ux * rMid
        val ay = cy + uy * rMid
        shapes.triangle(
            ax + tx * tipLen, ay + ty * tipLen,
            ax - tx * backLen + ux * barbHalfW, ay - ty * backLen + uy * barbHalfW,
            ax - tx * backLen - ux * barbHalfW, ay - ty * backLen - uy * barbHalfW,
        )
    }

    private fun drawThickLine(shapes: ShapeRenderer, x1: Float, y1: Float, x2: Float, y2: Float, thickness: Float) {
        val dx = x2 - x1
        val dy = y2 - y1
        val len = sqrt(dx * dx + dy * dy)
        if (len < 1e-4f) return
        val nx = -dy / len * (thickness * 0.5f)
        val ny = dx / len * (thickness * 0.5f)
        drawQuad(
            shapes,
            x1 - nx, y1 - ny,
            x1 + nx, y1 + ny,
            x2 + nx, y2 + ny,
            x2 - nx, y2 - ny,
        )
    }

    private fun drawQuad(
        shapes: ShapeRenderer,
        x1: Float, y1: Float,
        x2: Float, y2: Float,
        x3: Float, y3: Float,
        x4: Float, y4: Float,
    ) {
        shapes.triangle(x1, y1, x2, y2, x3, y3)
        shapes.triangle(x1, y1, x3, y3, x4, y4)
    }
}
