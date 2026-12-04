package com.happypuppy.astroblaster.input

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.Viewport
import com.happypuppy.astroblaster.sim.ControlScheme
import com.happypuppy.astroblaster.sim.GameMode
import com.happypuppy.astroblaster.sim.GamePhase
import com.happypuppy.astroblaster.sim.InputState
import com.happypuppy.astroblaster.sim.ToroidalMath
import com.happypuppy.astroblaster.ui.HitRect
import kotlin.math.hypot

data class CircleControl(
    var cx: Float = 0f,
    var cy: Float = 0f,
    var radius: Float = 32f,
) {
    fun contains(px: Float, py: Float): Boolean {
        val dx = px - cx
        val dy = py - cy
        return dx * dx + dy * dy <= radius * radius
    }
}

class AstroInputController(
    private val viewport: Viewport,
    private val onPauseOrBack: () -> Unit,
    private val onTapWhileOverlay: (Float, Float) -> Unit,
) : InputAdapter() {

    val simInput = InputState()

    var currentScheme: ControlScheme = ControlScheme.TWIN_THRUST
    var currentMode: GameMode = GameMode.SUPER_BLASTER
    var currentPhase: GamePhase = GamePhase.READY
    var splashBlocking: Boolean = true
    var modalOpen: Boolean = false
    var novaVisible: Boolean = false

    val stickRadius = 64f
    var stickAnchorX = 116f
    var stickAnchorY = 104f
    var stickKnobX = 116f
    var stickKnobY = 104f
    var stickPointerId = -1

    val fireBtn = CircleControl(radius = 40f)
    val utilityBtn = CircleControl(radius = 32f) // Shield or Hyperspace
    val novaBtn = CircleControl(radius = 28f)
    val classicThrustBtn = CircleControl(radius = 34f)
    var rotLeftRect = HitRect()
    var rotRightRect = HitRect()

    private val activeButtonPointers = HashMap<Int, String>()
    private val scratchVec = Vector2()

    private var keyLeft = false
    private var keyRight = false
    private var keyThrust = false
    private var keyFire = false
    private var keyUtility = false

    fun updateLayoutBounds() {
        val leftX = viewport.camera.position.x - viewport.worldWidth * 0.5f
        val rightX = viewport.camera.position.x + viewport.worldWidth * 0.5f
        val bottomY = viewport.camera.position.y - viewport.worldHeight * 0.5f

        val margin = 24f
        if (stickPointerId == -1) {
            stickAnchorX = leftX + margin + stickRadius + 16f
            stickAnchorY = bottomY + margin + stickRadius + 10f
            stickKnobX = stickAnchorX
            stickKnobY = stickAnchorY
        }

        rotLeftRect = HitRect(leftX + margin, bottomY + margin + 12f, 68f, 62f)
        rotRightRect = HitRect(leftX + margin + 68f + 14f, bottomY + margin + 12f, 68f, 62f)

        fireBtn.cx = rightX - margin - fireBtn.radius
        fireBtn.cy = bottomY + margin + fireBtn.radius + 8f

        utilityBtn.cx = fireBtn.cx - fireBtn.radius - 16f - utilityBtn.radius
        utilityBtn.cy = bottomY + margin + utilityBtn.radius + 10f

        novaBtn.cx = fireBtn.cx - 8f
        novaBtn.cy = fireBtn.cy + fireBtn.radius + 16f + novaBtn.radius

        classicThrustBtn.cx = utilityBtn.cx - utilityBtn.radius - 16f - classicThrustBtn.radius
        classicThrustBtn.cy = bottomY + margin + classicThrustBtn.radius + 10f
    }

    fun clearAllPointers() {
        stickPointerId = -1
        activeButtonPointers.clear()
        simInput.reset()
        stickKnobX = stickAnchorX
        stickKnobY = stickAnchorY
    }

    fun syncKeyboardState() {
        if (splashBlocking || modalOpen || (currentPhase != GamePhase.PLAYING && currentPhase != GamePhase.WARP_TUNNEL)) {
            return
        }
        val stickActive = stickPointerId != -1
        if (!stickActive) {
            simInput.stickActive = false
            simInput.rotateLeft = keyLeft || activeButtonPointers.containsValue("ROT_L")
            simInput.rotateRight = keyRight || activeButtonPointers.containsValue("ROT_R")
            simInput.thrustHeld = keyThrust || activeButtonPointers.containsValue("THRUST")
        } else {
            simInput.rotateLeft = false
            simInput.rotateRight = false
            simInput.thrustHeld = keyThrust
        }
        simInput.fireHeld = keyFire || activeButtonPointers.containsValue("FIRE")
        simInput.shieldHeld = keyUtility || activeButtonPointers.containsValue("UTILITY")
    }

    override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        unproject(screenX, screenY)
        val wx = scratchVec.x
        val wy = scratchVec.y

        if (splashBlocking || modalOpen || (currentPhase != GamePhase.PLAYING && currentPhase != GamePhase.WARP_TUNNEL)) {
            onTapWhileOverlay(wx, wy)
            return true
        }

        // Top HUD bar area belongs to HUD (e.g. PAUSE button).
        if (wy >= ToroidalMath.ARENA_H) {
            onTapWhileOverlay(wx, wy)
            return true
        }

        updateLayoutBounds()

        // Right-side action buttons first (with generous touch tolerances).
        if (fireBtn.contains(wx, wy)) {
            activeButtonPointers[pointer] = "FIRE"
            syncKeyboardState()
            return true
        }
        if (utilityBtn.contains(wx, wy)) {
            activeButtonPointers[pointer] = "UTILITY"
            if (currentMode == GameMode.CLASSIC_1979) {
                simInput.hyperspacePressed = true
            }
            syncKeyboardState()
            return true
        }
        if (novaVisible && currentMode == GameMode.SUPER_BLASTER && novaBtn.contains(wx, wy)) {
            activeButtonPointers[pointer] = "NOVA"
            simInput.novaPressed = true
            syncKeyboardState()
            return true
        }

        if (currentScheme == ControlScheme.CLASSIC_BUTTONS) {
            if (classicThrustBtn.contains(wx, wy)) {
                activeButtonPointers[pointer] = "THRUST"
                syncKeyboardState()
                return true
            }
            if (rotLeftRect.contains(wx, wy)) {
                activeButtonPointers[pointer] = "ROT_L"
                syncKeyboardState()
                return true
            }
            if (rotRightRect.contains(wx, wy)) {
                activeButtonPointers[pointer] = "ROT_R"
                syncKeyboardState()
                return true
            }
        } else {
            val leftSplit = viewport.camera.position.x - viewport.worldWidth * 0.05f
            if (wx < leftSplit && stickPointerId == -1) {
                stickPointerId = pointer
                val leftX = viewport.camera.position.x - viewport.worldWidth * 0.5f
                val bottomY = viewport.camera.position.y - viewport.worldHeight * 0.5f
                stickAnchorX = wx.coerceIn(leftX + stickRadius + 12f, leftSplit - 20f)
                stickAnchorY = wy.coerceIn(bottomY + stickRadius + 12f, ToroidalMath.ARENA_H - stickRadius)
                updateStickKnob(wx, wy)
                return true
            }
        }

        return true
    }

    override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
        if (pointer != stickPointerId) return false
        unproject(screenX, screenY)
        updateStickKnob(scratchVec.x, scratchVec.y)
        return true
    }

    override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        if (pointer == stickPointerId) {
            stickPointerId = -1
            simInput.stickActive = false
            simInput.stickX = 0f
            simInput.stickY = 0f
            updateLayoutBounds()
            syncKeyboardState()
            return true
        }
        if (activeButtonPointers.remove(pointer) != null) {
            syncKeyboardState()
            return true
        }
        return false
    }

    override fun touchCancelled(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        return touchUp(screenX, screenY, pointer, button)
    }

    override fun keyDown(keycode: Int): Boolean {
        when (keycode) {
            Input.Keys.BACK, Input.Keys.ESCAPE, Input.Keys.P -> {
                onPauseOrBack()
                return true
            }
            Input.Keys.A, Input.Keys.LEFT -> keyLeft = true
            Input.Keys.D, Input.Keys.RIGHT -> keyRight = true
            Input.Keys.W, Input.Keys.UP -> keyThrust = true
            Input.Keys.SPACE, Input.Keys.Z -> keyFire = true
            Input.Keys.SHIFT_LEFT, Input.Keys.SHIFT_RIGHT, Input.Keys.S, Input.Keys.DOWN -> {
                keyUtility = true
                if (currentMode == GameMode.CLASSIC_1979) {
                    simInput.hyperspacePressed = true
                }
            }
            Input.Keys.X, Input.Keys.E -> {
                if (currentMode == GameMode.SUPER_BLASTER) {
                    simInput.novaPressed = true
                }
            }
        }
        syncKeyboardState()
        return true
    }

    override fun keyUp(keycode: Int): Boolean {
        when (keycode) {
            Input.Keys.A, Input.Keys.LEFT -> keyLeft = false
            Input.Keys.D, Input.Keys.RIGHT -> keyRight = false
            Input.Keys.W, Input.Keys.UP -> keyThrust = false
            Input.Keys.SPACE, Input.Keys.Z -> keyFire = false
            Input.Keys.SHIFT_LEFT, Input.Keys.SHIFT_RIGHT, Input.Keys.S, Input.Keys.DOWN -> keyUtility = false
        }
        syncKeyboardState()
        return true
    }

    private fun updateStickKnob(wx: Float, wy: Float) {
        val dx = wx - stickAnchorX
        val dy = wy - stickAnchorY
        val dist = hypot(dx, dy)
        val clamped = dist.coerceAtMost(stickRadius)
        val scale = if (dist > 1e-4f) clamped / dist else 0f
        stickKnobX = stickAnchorX + dx * scale
        stickKnobY = stickAnchorY + dy * scale

        simInput.stickActive = true
        simInput.stickX = (dx * scale) / stickRadius
        simInput.stickY = (dy * scale) / stickRadius
    }

    private fun unproject(screenX: Int, screenY: Int) {
        scratchVec.set(screenX.toFloat(), screenY.toFloat())
        viewport.unproject(scratchVec)
    }
}
