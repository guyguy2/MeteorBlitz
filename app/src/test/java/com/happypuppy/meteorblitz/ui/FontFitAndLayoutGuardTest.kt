package com.happypuppy.meteorblitz.ui

import com.happypuppy.meteorblitz.sim.AstroEngine
import com.happypuppy.meteorblitz.sim.GameMode
import com.happypuppy.meteorblitz.sim.InputState
import com.happypuppy.meteorblitz.sim.ToroidalMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.hypot

/**
 * Pure-Kotlin JVM guard tests covering:
 * - F5: Safe-area inset conversion & HUD/touch-control clearance
 * - F6: Real glyph advance measurements from arcade_ui.fnt against modal & NOVA container widths
 * - F7: Physical >= 48dp touch target floor on Pixel_10 (64u = 48.8dp)
 * - F8: Zero-allocation render guards & HudSnapshot instance reuse when unchanged
 * - F9: Un-shaken control layout bounds & render order
 * - F10: Aspect-aware toroidal sprite wrap margin verified against actual sprite PNG dimensions
 * - F11: FX clear & pause-frozen camera shake math
 */
class FontFitAndLayoutGuardTest {

    private fun resolveAppDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (File(cwd, "src/main/assets/fonts/arcade_ui.fnt").exists()) cwd else File(cwd, "app")
    }

    private fun loadGlyphAdvances(): Map<Int, Int> {
        val fntFile = File(resolveAppDir(), "src/main/assets/fonts/arcade_ui.fnt")
        assertTrue("arcade_ui.fnt must exist", fntFile.exists())
        val advances = HashMap<Int, Int>()
        val idRegex = Regex("""id=(\d+)""")
        val advRegex = Regex("""xadvance=(-?\d+)""")
        for (line in fntFile.readLines()) {
            if (!line.startsWith("char ")) continue
            val id = idRegex.find(line)?.groupValues?.get(1)?.toInt() ?: continue
            val adv = advRegex.find(line)?.groupValues?.get(1)?.toInt() ?: continue
            advances[id] = adv
        }
        return advances
    }

    private fun measureText(advances: Map<Int, Int>, text: String, scale: Float): Float {
        var total = 0
        for (ch in text) {
            total += advances[ch.code] ?: 20
        }
        return total * scale
    }

    @Test
    fun allModalAndNovaTextsFitInsideContainerWidths() {
        val advances = loadGlyphAdvances()
        val hudSource = File(resolveAppDir(), "src/main/java/com/happypuppy/meteorblitz/ui/AstroHudAndModals.kt").readText()
        val rendererSource = File(resolveAppDir(), "src/main/java/com/happypuppy/meteorblitz/render/AstroRenderer.kt").readText()

        // How To Play lines must not exceed inner width of the 680u card (680 - 52 = 628u).
        val htpLines = listOf(
            "INERTIA & WRAP: Ship coasts in zero-G and wraps all screen edges.",
            "ASTEROIDS: Basalt (balanced), Cryo (fast, shield/gems), Ferrite (2 HP, weapons).",
            "SUPER BLITZ: Hold SHIELD to bounce rocks; tap NOVA for EMP blast.",
            "CLASSIC 1979: Strict 4-shot cap, vacuum drift, and panic HYPERSPACE jump.",
            "WARP TUNNELS: Clear Sector Bosses for 18s bonus flight (8+ cores = +1 Nova).",
        )
        val htpScaleMatch = Regex("""HOW_TO_PLAY_LINE_SCALE:\s*Float\s*=\s*([0-9.]+)f""").find(hudSource)
        val htpScale = htpScaleMatch?.groupValues?.get(1)?.toFloat() ?: 0.49f
        for (line in htpLines) {
            val w = measureText(advances, line, htpScale)
            assertTrue("How To Play line overflows inner card width (628u): '$line' = ${w}u at scale $htpScale", w <= 628f)
        }

        // Sector Clear longest sector subtitle must fit inside card inner width (cardW - 48u).
        val sectorClearCardW = Regex("""SECTOR_CLEAR_CARD_W:\s*Float\s*=\s*([0-9.]+)f""").find(hudSource)?.groupValues?.get(1)?.toFloat() ?: 420f
        val sectorClearSubScale = Regex("""SECTOR_CLEAR_SUB_SCALE:\s*Float\s*=\s*([0-9.]+)f""").find(hudSource)?.groupValues?.get(1)?.toFloat() ?: 0.64f
        val longestSectorSub = "SINGULARITY RIM BOSS DESTROYED"
        val sectorSubW = measureText(advances, longestSectorSub, sectorClearSubScale)
        assertTrue(
            "Sector Clear subtitle '$longestSectorSub' = ${sectorSubW}u exceeds inner card width ${sectorClearCardW - 48f}u",
            sectorSubW <= sectorClearCardW - 48f,
        )

        // Warp Summary title must fit inside card inner width (cardW - 48u).
        val warpSummaryCardW = Regex("""WARP_SUMMARY_CARD_W:\s*Float\s*=\s*([0-9.]+)f""").find(hudSource)?.groupValues?.get(1)?.toFloat() ?: 420f
        val warpTitleScale = Regex("""WARP_SUMMARY_TITLE_SCALE:\s*Float\s*=\s*([0-9.]+)f""").find(hudSource)?.groupValues?.get(1)?.toFloat() ?: 0.88f
        val warpTitleW = measureText(advances, "WARP TUNNEL COMPLETE", warpTitleScale)
        assertTrue(
            "Warp Summary title = ${warpTitleW}u exceeds inner card width ${warpSummaryCardW - 48f}u",
            warpTitleW <= warpSummaryCardW - 48f,
        )

        // Nova charge count badge digit must fit cleanly inside inner badge circle (diameter = 18.4u).
        val badgeScaleMatch = Regex("""cachedNovaCountText,\s*novaBadgeX,\s*novaBadgeY,\s*([0-9.]+)f""").find(rendererSource)
        val badgeScale = badgeScaleMatch?.groupValues?.get(1)?.toFloat() ?: 0.44f
        for (digit in listOf("1", "2", "3", "9")) {
            val digitW = measureText(advances, digit, badgeScale)
            assertTrue("Nova badge digit '$digit' = ${digitW}u must fit cleanly inside badge (<= 14u)", digitW <= 14f)
        }

        // Settings rows with leading icons must keep label + value comfortably separated inside column width.
        val settingsAvailW = AstroUiControls.SETTINGS_COL_W - AstroUiControls.SETTINGS_LABEL_OFFSET_X - AstroUiControls.SETTINGS_VALUE_RIGHT_INSET
        val settingsPairs = listOf(
            "SCHEME" to "TWIN-THRUST",
            "SCHEME" to "CLASSIC PADS",
            "AUTO-FIRE" to "OFF",
        )
        for ((lbl, value) in settingsPairs) {
            val combined = measureText(advances, lbl, 0.50f) + measureText(advances, value, 0.50f)
            assertTrue(
                "Settings row '$lbl / $value' width ${combined}u exceeds available width ${settingsAvailW}u",
                combined + 16f <= settingsAvailW,
            )
        }
    }

    @Test
    fun registeredControlsMeetPhysical48DpTouchFloorOnPixel10() {
        val minPhysical48DpWorldUnits = AstroLayoutMath.MIN_PHYSICAL_48DP_WORLD_UNITS
        for (c in AstroUiControls.allControls) {
            assertTrue(
                "${c.id} width ${c.w}u < ${minPhysical48DpWorldUnits}u (48dp physical floor on Pixel_10)",
                c.w >= minPhysical48DpWorldUnits,
            )
            assertTrue(
                "${c.id} height ${c.h}u < ${minPhysical48DpWorldUnits}u (48dp physical floor on Pixel_10)",
                c.h >= minPhysical48DpWorldUnits,
            )
        }
    }

    @Test
    fun safeAreaInsetsPushHudAndControlsClearOfDisplayCutouts() {
        // Pixel_10 landscape: 2424x1080px, worldW=1212u, worldH=540u (1u = 2px).
        val worldW = 1212f
        val worldH = 540f
        val leftX = AstroLayoutMath.unshakenLeftX(worldW)
        val rightX = AstroLayoutMath.unshakenRightX(worldW)
        val bottomY = AstroLayoutMath.unshakenBottomY(worldH)

        // Left camera punch-hole of 136px (68u) and bottom gesture pill of 64px (32u).
        val insets = AstroLayoutMath.pixelInsetsToWorld(
            leftPx = 136,
            topPx = 0,
            rightPx = 0,
            bottomPx = 64,
            screenW = 2424,
            screenH = 1080,
            worldW = worldW,
            worldH = worldH,
        )
        assertEquals(68f, insets.left, 0.01f)
        assertEquals(32f, insets.bottom, 0.01f)

        val hudLeft = AstroLayoutMath.hudLeftPadX(leftX, insets)
        assertTrue("HUD score must sit clear of left cutout", hudLeft >= leftX + insets.left + 12f)

        val meterX = AstroLayoutMath.hudMeterX(leftX, worldW, insets)
        assertTrue("HUD stage text must not collide with score text", meterX >= hudLeft + 196f)

        val ctrlLeft = AstroLayoutMath.controlLeftEdge(leftX, insets)
        assertTrue("Left touch controls must sit clear of left cutout", ctrlLeft >= leftX + insets.left + 12f)

        val ctrlBottom = AstroLayoutMath.controlBottomEdge(bottomY, insets)
        assertTrue("Bottom touch controls must sit clear of bottom gesture bar", ctrlBottom >= bottomY + insets.bottom + 10f)

        val clampedStickX = AstroLayoutMath.clampStickAnchorX(
            wx = leftX + 10f,
            leftX = leftX,
            leftSplit = ToroidalMath.WORLD_W * 0.5f - worldW * 0.05f,
            stickRadius = 64f,
            insets = insets,
        )
        assertTrue("Dynamic joystick must stay clear of left cutout", clampedStickX - 64f >= leftX + insets.left + 12f)

        // Rotated 180 degrees: cutout on the right edge (136px = 68u).
        val rightInsets = AstroLayoutMath.pixelInsetsToWorld(
            leftPx = 0, topPx = 0, rightPx = 136, bottomPx = 0,
            screenW = 2424, screenH = 1080, worldW = worldW, worldH = worldH,
        )
        val pauseX = AstroLayoutMath.hudPauseVisualX(rightX, rightInsets)
        val pauseRight = pauseX + AstroLayoutMath.HUD_PAUSE_VISUAL_W
        assertTrue("Pause button must sit clear of right cutout", pauseRight <= rightX - rightInsets.right - 10f)

        val ctrlRight = AstroLayoutMath.controlRightEdge(rightX, rightInsets)
        assertTrue("Right action buttons must sit clear of right cutout", ctrlRight <= rightX - rightInsets.right - 12f)
    }

    @Test
    fun toroidalWrapMarginCoversWideAndRotatedSpritesAtSeams() {
        val spritesDir = File(resolveAppDir(), "src/main/assets/sprites")
        val spriteCases = listOf(
            Triple("shot_plasma.png", 24f, 36.4f),
            Triple("shot_pulse.png", 14f, 19.0f),
            Triple("mine_layer.png", 48f, 43.0f),
            Triple("saucer_large.png", 48f, 38.0f),
            Triple("ship_idle.png", 48f, 34.1f),
        )
        for ((filename, targetH, expectedMinHalfW) in spriteCases) {
            val file = File(spritesDir, filename)
            assertTrue("Sprite $filename must exist", file.exists())
            val img = ImageIO.read(file)
            val drawW = AstroLayoutMath.spriteDrawWidth(img.width, img.height, targetH)
            val halfDiag = hypot(drawW, targetH) * 0.5f
            val margin = AstroLayoutMath.toroidalWrapMargin(img.width, img.height, targetH)
            assertTrue("$filename drawW*0.5 (${drawW * 0.5f}) >= $expectedMinHalfW", drawW * 0.5f >= expectedMinHalfW)
            assertTrue("$filename wrap margin $margin must cover half-width ${drawW * 0.5f}", margin >= drawW * 0.5f)
            assertTrue("$filename wrap margin $margin must cover rotated half-diagonal $halfDiag", margin >= halfDiag)
        }
    }

    @Test
    fun cameraShakeZeroesWhenFrozenOrReducedMotionAndEngineReusesUnchangedHudSnapshot() {
        // F11: frozen or reducedMotion must yield exact 0f shake offset even with max trauma.
        assertEquals(0f, AstroLayoutMath.computeShakeX(1.0f, 1.23f, reducedMotion = false, frozen = true), 0f)
        assertEquals(0f, AstroLayoutMath.computeShakeY(1.0f, 1.23f, reducedMotion = false, frozen = true), 0f)
        assertEquals(0f, AstroLayoutMath.computeShakeX(1.0f, 1.23f, reducedMotion = true, frozen = false), 0f)
        assertEquals(0f, AstroLayoutMath.computeShakeY(1.0f, 1.23f, reducedMotion = true, frozen = false), 0f)
        assertTrue(
            "Active un-frozen trauma should produce non-zero shake",
            AstroLayoutMath.computeShakeX(1.0f, 0.5f, reducedMotion = false, frozen = false) != 0f ||
                AstroLayoutMath.computeShakeY(1.0f, 0.5f, reducedMotion = false, frozen = false) != 0f,
        )

        // F8: AstroEngine must reuse the exact same HudSnapshot reference when no HUD field changed.
        val engine = AstroEngine(909L)
        engine.sim.startNewMission(GameMode.SUPER_BLASTER)
        engine.refreshHudSnapshot()
        val firstSnap = engine.hudSnapshot()
        // Zero-dt update produces 0 steps and must not allocate a new HudSnapshot.
        engine.update(0f, InputState())
        assertSame("Unchanged frame must reuse HudSnapshot instance", firstSnap, engine.hudSnapshot())

        // Ready phase step (no sim mutation) must also reuse the same HudSnapshot instance.
        engine.sim.returnToMenu()
        engine.refreshHudSnapshot()
        val readySnap = engine.hudSnapshot()
        engine.update(1f / 60f, InputState())
        assertSame("Idle READY tick must reuse HudSnapshot instance", readySnap, engine.hudSnapshot())
    }

    @Test
    fun renderLoopSourceGuardsAvoidPerFrameAllocationsAndShakenControls() {
        val rendererSrc = File(resolveAppDir(), "src/main/java/com/happypuppy/meteorblitz/render/AstroRenderer.kt").readText()
        val starfieldSrc = File(resolveAppDir(), "src/main/java/com/happypuppy/meteorblitz/render/StarfieldRenderer.kt").readText()
        val gameSrc = File(resolveAppDir(), "src/main/java/com/happypuppy/meteorblitz/MeteorBlitzGdxGame.kt").readText()
        val inputSrc = File(resolveAppDir(), "src/main/java/com/happypuppy/meteorblitz/input/AstroInputController.kt").readText()

        // F8 guards: no floatArrayOf in drawToroidalSprite, no Pair return for shake, no Color( in warp corridor.
        assertFalse("drawToroidalSprite must not allocate FloatArrays", rendererSrc.contains("floatArrayOf("))
        assertFalse("AstroRenderer must not allocate Pair for camera shake", rendererSrc.contains("Pair<Float, Float>"))
        assertFalse("StarfieldRenderer corridor must not allocate Color(", starfieldSrc.contains("shapes.color = Color("))
        assertFalse("MeteorBlitzGdxGame must not use raiders.any iterator in render()", gameSrc.contains("raiders.any {"))

        // F9 guards: renderTouchControls called after camera reset, not inside renderWorld; no updateLayoutBounds inside renderTouchControls.
        val renderTouchIdx = gameSrc.indexOf("renderer.renderTouchControls(")
        val resetCamIdx = gameSrc.indexOf("viewport.camera.position.set(baseCamX, baseCamY, 0f)")
        assertTrue("MeteorBlitzGdxGame must invoke renderer.renderTouchControls", renderTouchIdx > 0)
        assertTrue("Camera must be reset to un-shaken base coords BEFORE renderTouchControls", resetCamIdx in 1 until renderTouchIdx)
        assertFalse("AstroInputController.updateLayoutBounds must use un-shaken bounds, not camera.position", inputSrc.contains("viewport.camera.position"))

        // F11 guards: clearFx() exists and is called on transitions.
        assertTrue("AstroRenderer must define clearFx()", rendererSrc.contains("fun clearFx()"))
        assertTrue("MeteorBlitzGdxGame must call renderer.clearFx()", gameSrc.contains("renderer.clearFx()"))
    }
}
