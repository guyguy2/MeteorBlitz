package com.happypuppy.meteorblitz.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Pure JVM tests verifying Meteor Blasters icon controls against Section 2.4 of
 * games/common_ui/STANDARDS.md.
 */
class UiIconControlsTest {

    @Test
    fun allControlsHaveUniqueIdsAndContentDescriptions() {
        val controls = AstroUiControls.allControls
        assertTrue("Expected at least 18 registered icon controls", controls.size >= 18)
        val ids = controls.map { it.id }
        assertEquals("Control IDs must be unique", ids.size, ids.toSet().size)
        for (c in controls) {
            assertTrue("${c.id} must have a non-blank contentDescription", c.contentDescription.isNotBlank())
        }
    }

    @Test
    fun allControlsMeet48UnitFloorAndNonOverlapWith8UnitGap() {
        for (c in AstroUiControls.allControls) {
            assertTrue("${c.id} width ${c.w} < ${AstroUiControls.MIN_TOUCH}", c.w >= AstroUiControls.MIN_TOUCH)
            assertTrue("${c.id} height ${c.h} < ${AstroUiControls.MIN_TOUCH}", c.h >= AstroUiControls.MIN_TOUCH)
            assertTrue("${c.id} out of world X", c.x >= 0f && c.right <= AstroUiControls.WORLD_W)
            assertTrue("${c.id} out of world Y", c.y >= 0f && c.top <= AstroUiControls.WORLD_H)
        }

        val groups = listOf("hud", "gameplay", "ready", "pause", "game_over", "settings", "how_to_play", "about")
        for (group in groups) {
            val items = AstroUiControls.controlsInGroup(group)
            for (i in items.indices) {
                for (j in i + 1 until items.size) {
                    val a = items[i]
                    val b = items[j]
                    assertFalse("$group: ${a.id} overlaps ${b.id}", a.overlaps(b))
                    val gap = a.minGapTo(b)
                    assertTrue(
                        "$group: gap between ${a.id} and ${b.id} is $gap < ${AstroUiControls.MIN_GAP}",
                        gap >= AstroUiControls.MIN_GAP,
                    )
                }
            }
        }
    }

    @Test
    fun registryIsPureKotlinAndRendererReplacesAsciiClassicPads() {
        val uiDir = findDir("app/src/main/java/com/happypuppy/meteorblitz/ui", "src/main/java/com/happypuppy/meteorblitz/ui")
        val renderDir = findDir("app/src/main/java/com/happypuppy/meteorblitz/render", "src/main/java/com/happypuppy/meteorblitz/render")

        val registrySource = File(uiDir, "AstroUiControls.kt").readText()
        assertFalse("AstroUiControls.kt must not import android.*", registrySource.contains("import android."))
        assertFalse("AstroUiControls.kt must not import com.badlogic.gdx.*", registrySource.contains("import com.badlogic.gdx."))

        val rendererSource = File(renderDir, "AstroRenderer.kt").readText()
        assertFalse("Classic left pad must not render ASCII \"<\"", rendererSource.contains("\"<\", input.rotLeftRect"))
        assertFalse("Classic right pad must not render ASCII \">\"", rendererSource.contains("\">\", input.rotRightRect"))
        assertFalse("Classic thrust pad must not render \"THR\"", rendererSource.contains("\"THR\""))
        assertTrue("Classic left pad must use AstroUiIcons.drawLeftArrowIcon", rendererSource.contains("AstroUiIcons.drawLeftArrowIcon("))
        assertTrue("Classic right pad must use AstroUiIcons.drawRightArrowIcon", rendererSource.contains("AstroUiIcons.drawRightArrowIcon("))
        assertTrue("Classic thrust pad must use AstroUiIcons.drawThrusterIcon", rendererSource.contains("AstroUiIcons.drawThrusterIcon("))
        assertTrue("Nova button must use AstroUiIcons.drawNovaStarburstIcon", rendererSource.contains("AstroUiIcons.drawNovaStarburstIcon("))

        val hudSource = File(uiDir, "AstroHudAndModals.kt").readText()
        assertTrue("Must draw close X icon on modals", hudSource.contains("AstroUiIcons.drawCloseIcon("))
        assertTrue("Must draw speaker icon on Settings", hudSource.contains("AstroUiIcons.drawSpeakerIcon("))
        assertTrue("Must draw music icon on Settings", hudSource.contains("AstroUiIcons.drawMusicNoteIcon("))
        assertTrue("Must draw haptics icon on Settings", hudSource.contains("AstroUiIcons.drawHapticsIcon("))
        assertTrue("Must draw motion icon on Settings", hudSource.contains("AstroUiIcons.drawMotionIcon("))
        assertTrue("Must draw info icon on Settings About", hudSource.contains("AstroUiIcons.drawInfoIcon("))
        assertTrue("Must draw help icon on Title How To Play", hudSource.contains("AstroUiIcons.drawHelpIcon("))
        assertTrue("Must draw gear icon on Title/Pause Settings", hudSource.contains("AstroUiIcons.drawGearIcon("))
        assertTrue("Must draw restart icon on Pause", hudSource.contains("AstroUiIcons.drawRestartIcon("))
        assertTrue("Must draw home icon on Pause/Game Over", hudSource.contains("AstroUiIcons.drawHomeIcon("))
    }

    private fun findDir(vararg candidates: String): File =
        candidates.map { File(it) }.firstOrNull { it.exists() }
            ?: error("Could not locate directory from ${System.getProperty("user.dir")}")
}
