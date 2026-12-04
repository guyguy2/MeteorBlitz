package com.happypuppy.astroblaster.sim

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

object ToroidalMath {
    const val WORLD_W = 960f
    const val WORLD_H = 540f
    const val HUD_H = 56f
    const val ARENA_W = 960f
    const val ARENA_H = 484f
    const val DEG_TO_RAD = (PI / 180.0).toFloat()
    const val RAD_TO_DEG = (180.0 / PI).toFloat()

    fun wrapX(x: Float): Float {
        var r = x % ARENA_W
        if (r < 0f) r += ARENA_W
        return r
    }

    fun wrapY(y: Float): Float {
        var r = y % ARENA_H
        if (r < 0f) r += ARENA_H
        return r
    }

    fun toroidalDeltaX(fromX: Float, toX: Float): Float {
        var dx = wrapX(toX) - wrapX(fromX)
        val half = ARENA_W * 0.5f
        if (dx > half) dx -= ARENA_W
        if (dx < -half) dx += ARENA_W
        return dx
    }

    fun toroidalDeltaY(fromY: Float, toY: Float): Float {
        var dy = wrapY(toY) - wrapY(fromY)
        val half = ARENA_H * 0.5f
        if (dy > half) dy -= ARENA_H
        if (dy < -half) dy += ARENA_H
        return dy
    }

    fun toroidalDistSq(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = toroidalDeltaX(x1, x2)
        val dy = toroidalDeltaY(y1, y2)
        return dx * dx + dy * dy
    }

    fun toroidalDist(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        return kotlin.math.sqrt(toroidalDistSq(x1, y1, x2, y2))
    }

    fun normalizeAngleDeg(deg: Float): Float {
        var a = deg % 360f
        if (a < 0f) a += 360f
        return a
    }

    fun shortestAngleDeltaDeg(fromDeg: Float, toDeg: Float): Float {
        var d = (toDeg - fromDeg) % 360f
        if (d > 180f) d -= 360f
        if (d < -180f) d += 360f
        return d
    }

    fun cosDeg(deg: Float): Float = cos(deg * DEG_TO_RAD)

    fun sinDeg(deg: Float): Float = sin(deg * DEG_TO_RAD)

    fun angleDeg(dx: Float, dy: Float): Float = normalizeAngleDeg(atan2(dy, dx) * RAD_TO_DEG)
}
