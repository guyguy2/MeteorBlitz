package com.happypuppy.meteorblitz.ui

import com.happypuppy.meteorblitz.sim.AstroPaletteTokens
import com.happypuppy.meteorblitz.sim.GameMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class ActionButtonIconSpecTest {

    @Test
    fun fireShieldAndHyperspaceAllUseIconsWithoutTextLabels() {
        assertNull(ActionButtonIconSpec.fireTextLabel())
        assertEquals(UtilityButtonGlyph.SHIELD_ICON, ActionButtonIconSpec.utilityGlyphFor(GameMode.SUPER_BLASTER))
        assertNull(ActionButtonIconSpec.utilityTextLabelFor(GameMode.SUPER_BLASTER))

        assertEquals(UtilityButtonGlyph.HYPERSPACE_ICON, ActionButtonIconSpec.utilityGlyphFor(GameMode.CLASSIC_1979))
        assertNull(ActionButtonIconSpec.utilityTextLabelFor(GameMode.CLASSIC_1979))
    }

    @Test
    fun fireReticleGeometryFitsCleanlyInsideFireButton() {
        val innerLimit = ActionButtonIconSpec.FIRE_BUTTON_RADIUS - ActionButtonIconSpec.BUTTON_RIM_THICKNESS
        val maxExtent = ActionButtonIconSpec.FIRE_TICK_OUTER_OFFSET + ActionButtonIconSpec.FIRE_TICK_THICKNESS * 0.5f

        assertTrue("Center dot must stay clear of reticle ticks", ActionButtonIconSpec.FIRE_CENTER_DOT_RADIUS < ActionButtonIconSpec.FIRE_TICK_INNER_OFFSET)
        assertTrue("Ring must have positive stroke width", ActionButtonIconSpec.FIRE_RING_INNER_RADIUS < ActionButtonIconSpec.FIRE_RING_OUTER_RADIUS)
        assertTrue("Ticks must cross the reticle ring", ActionButtonIconSpec.FIRE_TICK_INNER_OFFSET < ActionButtonIconSpec.FIRE_RING_INNER_RADIUS)
        assertTrue("Ticks must extend outside the reticle ring", ActionButtonIconSpec.FIRE_TICK_OUTER_OFFSET > ActionButtonIconSpec.FIRE_RING_OUTER_RADIUS)
        assertTrue("Fire icon extent $maxExtent must fit comfortably inside rim $innerLimit", maxExtent <= innerLimit - 10f)
    }

    @Test
    fun shieldCrestGeometryIsConvexSymmetricCenteredAndFitsInsideUtilityButton() {
        val xs = ActionButtonIconSpec.SHIELD_OUTER_X
        val ys = ActionButtonIconSpec.SHIELD_OUTER_Y
        assertEquals(xs.size, ys.size)
        assertTrue(xs.size >= 6)

        // Check horizontal symmetry and vertical centering.
        val minX = xs.min()
        val maxX = xs.max()
        val minY = ys.min()
        val maxY = ys.max()
        assertEquals("Shield must be horizontally centered", 0f, minX + maxX, 0.01f)
        assertEquals("Shield must be vertically centered", 0f, minY + maxY, 0.01f)

        // Check strict counter-clockwise convexity so triangle fan from (0,0) is exact.
        for (i in xs.indices) {
            val j = (i + 1) % xs.size
            val k = (i + 2) % xs.size
            val e1x = xs[j] - xs[i]
            val e1y = ys[j] - ys[i]
            val e2x = xs[k] - xs[j]
            val e2y = ys[k] - ys[j]
            val cross = e1x * e2y - e1y * e2x
            assertTrue("Shield polygon must be strictly convex at vertex $j (cross=$cross)", cross > 0f)
        }

        // Verify vertices fit well inside utility button rim even at energized active scale.
        val activeScale = ActionButtonIconSpec.resolveShieldVisual(
            shieldActive = true,
            shieldHeld = true,
            shieldEnergy = 100f,
            shieldLockedOut = false,
        ).iconScale
        val innerLimit = ActionButtonIconSpec.UTILITY_BUTTON_RADIUS - ActionButtonIconSpec.BUTTON_RIM_THICKNESS
        for (i in xs.indices) {
            val r = hypot(xs[i] * activeScale, ys[i] * activeScale)
            assertTrue("Shield vertex $i radius $r must stay comfortably inside rim $innerLimit", r <= innerLimit - 8f)
        }

        // Verify lockout slash also stays comfortably inside button rim.
        val slashRadius = hypot(ActionButtonIconSpec.SHIELD_SLASH_HALF_X, ActionButtonIconSpec.SHIELD_SLASH_HALF_Y) +
            ActionButtonIconSpec.SHIELD_SLASH_THICKNESS * 0.5f
        assertTrue("Lockout slash radius $slashRadius must stay inside rim $innerLimit", slashRadius <= innerLimit - 6f)

        // Verify core diamond is strictly inside the inner shield cutout.
        assertEquals(ActionButtonIconSpec.SHIELD_CORE_X.size, ActionButtonIconSpec.SHIELD_CORE_Y.size)
        for (i in ActionButtonIconSpec.SHIELD_CORE_X.indices) {
            val coreR = hypot(ActionButtonIconSpec.SHIELD_CORE_X[i], ActionButtonIconSpec.SHIELD_CORE_Y[i])
            assertTrue("Core diamond vertex $i radius $coreR must remain inside inner shield", coreR < 9f)
        }
    }

    @Test
    fun visualResolversDistinguishAllStatesWithoutPerFrameAllocations() {
        val fireIdle1 = ActionButtonIconSpec.resolveFireVisual(fireHeld = false)
        val fireIdle2 = ActionButtonIconSpec.resolveFireVisual(fireHeld = false)
        val firePressed = ActionButtonIconSpec.resolveFireVisual(fireHeld = true)

        assertSame("Fire idle visual must be pre-allocated", fireIdle1, fireIdle2)
        assertEquals(FireButtonState.IDLE, fireIdle1.state)
        assertEquals(FireButtonState.PRESSED, firePressed.state)
        assertTrue("Pressed fire fill alpha should brighten", firePressed.fill.a > fireIdle1.fill.a)
        assertTrue("Pressed fire icon should subtly tighten", firePressed.iconScale < fireIdle1.iconScale)

        val shieldIdle1 = ActionButtonIconSpec.resolveShieldVisual(false, false, 100f, false)
        val shieldIdle2 = ActionButtonIconSpec.resolveShieldVisual(false, false, 80f, false)
        val shieldActive = ActionButtonIconSpec.resolveShieldVisual(true, true, 65f, false)
        val shieldLow = ActionButtonIconSpec.resolveShieldVisual(false, false, 20f, false)
        val shieldLocked = ActionButtonIconSpec.resolveShieldVisual(false, false, 8f, true)
        val shieldLockedPressed = ActionButtonIconSpec.resolveShieldVisual(false, true, 8f, true)

        assertSame("Shield idle visual must be pre-allocated", shieldIdle1, shieldIdle2)
        assertEquals(ShieldButtonState.IDLE, shieldIdle1.state)
        assertEquals(ShieldButtonState.ACTIVE, shieldActive.state)
        assertEquals(ShieldButtonState.LOW_ENERGY, shieldLow.state)
        assertEquals(ShieldButtonState.LOCKED_OUT, shieldLocked.state)
        assertEquals(ShieldButtonState.LOCKED_OUT, shieldLockedPressed.state)

        assertFalse(shieldIdle1.showLockoutSlash)
        assertFalse(shieldActive.showLockoutSlash)
        assertFalse(shieldLow.showLockoutSlash)
        assertTrue(shieldLocked.showLockoutSlash)
        assertTrue(shieldLockedPressed.showLockoutSlash)

        assertTrue("Active shield fill must brighten over idle", shieldActive.fill.a > shieldIdle1.fill.a)
        assertNotEquals("Low-energy rim must differ from healthy emerald rim", shieldLow.rimArc, shieldIdle1.rimArc)
        assertNotEquals("Locked-out fill must differ from healthy emerald fill", shieldLocked.fill, shieldIdle1.fill)
        assertTrue("Locked-out icon must dim below idle icon", shieldLocked.iconOuter.a < shieldIdle1.iconOuter.a)

        assertEquals(0f, ActionButtonIconSpec.shieldEnergyFraction(-10f), 0.001f)
        assertEquals(0.42f, ActionButtonIconSpec.shieldEnergyFraction(42f), 0.001f)
        assertEquals(1f, ActionButtonIconSpec.shieldEnergyFraction(150f), 0.001f)

        val hypReady1 = ActionButtonIconSpec.resolveHyperspaceVisual(0f)
        val hypReady2 = ActionButtonIconSpec.resolveHyperspaceVisual(-0.2f)
        val hypRecharging = ActionButtonIconSpec.resolveHyperspaceVisual(0.75f)
        assertSame("Hyperspace ready visual must be pre-allocated", hypReady1, hypReady2)
        assertEquals(HyperspaceButtonState.READY, hypReady1.state)
        assertEquals(HyperspaceButtonState.RECHARGING, hypRecharging.state)
        assertTrue("Ready hyperspace fill alpha should exceed recharging fill", hypReady1.fill.a > hypRecharging.fill.a)
        assertTrue("Ready hyperspace icon should be brighter than recharging icon", hypReady1.iconOuter.a > hypRecharging.iconOuter.a)
        assertNotEquals("Recharging arc color must differ from ready arc color", hypReady1.rimArc, hypRecharging.rimArc)
        assertEquals(1f, ActionButtonIconSpec.hyperspaceReadyFraction(0f), 0.001f)
        assertEquals(0.5f, ActionButtonIconSpec.hyperspaceReadyFraction(ActionButtonIconSpec.HYPERSPACE_MAX_COOLDOWN * 0.5f), 0.001f)
        assertEquals(0f, ActionButtonIconSpec.hyperspaceReadyFraction(ActionButtonIconSpec.HYPERSPACE_MAX_COOLDOWN * 2f), 0.001f)
        assertEquals(1f, ActionButtonIconSpec.hyperspaceReadyFraction(-1f), 0.001f)
    }

    @Test
    fun actionButtonIconsMaintainHighContrastOverCanvasBackground() {
        val canvas = parseHex(AstroPaletteTokens.BG_CANVAS)

        val fireIdle = ActionButtonIconSpec.resolveFireVisual(false)
        val firePressed = ActionButtonIconSpec.resolveFireVisual(true)
        assertIconContrastAtLeast(fireIdle.icon, fireIdle.fill, canvas, 3.5, "Fire idle")
        assertIconContrastAtLeast(firePressed.icon, firePressed.fill, canvas, 3.5, "Fire pressed")

        val shieldIdle = ActionButtonIconSpec.resolveShieldVisual(false, false, 100f, false)
        val shieldActive = ActionButtonIconSpec.resolveShieldVisual(true, true, 80f, false)
        val shieldLow = ActionButtonIconSpec.resolveShieldVisual(false, false, 20f, false)
        assertIconContrastAtLeast(shieldIdle.iconOuter, shieldIdle.fill, canvas, 3.5, "Shield idle")
        assertIconContrastAtLeast(shieldActive.iconOuter, shieldActive.fill, canvas, 3.0, "Shield active")
        assertIconContrastAtLeast(shieldLow.iconOuter, shieldLow.fill, canvas, 3.5, "Shield low energy")

        val hypReady = ActionButtonIconSpec.resolveHyperspaceVisual(0f)
        assertIconContrastAtLeast(hypReady.iconOuter, hypReady.fill, canvas, 3.5, "Hyperspace ready")
    }

    @Test
    fun unitCircleTableStartsAtTopAndClosesCleanly() {
        assertEquals(0f, ActionButtonIconSpec.UNIT_COS[0], 0.0001f)
        assertEquals(1f, ActionButtonIconSpec.UNIT_SIN[0], 0.0001f)
        val last = ActionButtonIconSpec.RING_SEGMENTS
        assertEquals(0f, ActionButtonIconSpec.UNIT_COS[last], 0.0001f)
        assertEquals(1f, ActionButtonIconSpec.UNIT_SIN[last], 0.0001f)
        // Quarter turn clockwise -> 3 o'clock (+1, 0).
        val quarter = ActionButtonIconSpec.RING_SEGMENTS / 4
        assertEquals(1f, ActionButtonIconSpec.UNIT_COS[quarter], 0.0001f)
        assertTrue(abs(ActionButtonIconSpec.UNIT_SIN[quarter]) < 0.0001f)
    }

    @Test
    fun astroRendererNoLongerDrawsActionButtonTextLabels() {
        val repoRoot = findRepoRoot()
        val rendererSource = File(
            repoRoot,
            "app/src/main/java/com/happypuppy/meteorblitz/render/AstroRenderer.kt",
        ).readText()
        assertFalse("AstroRenderer should no longer draw \"FIRE\" text label", rendererSource.contains("\"FIRE\""))
        assertFalse("AstroRenderer should no longer draw \"SHD\" text label", rendererSource.contains("\"SHD\""))
        assertFalse("AstroRenderer should no longer draw \"HYP\" text label", rendererSource.contains("\"HYP\""))
        assertFalse("AstroRenderer should no longer draw \"NOVA\" text label", rendererSource.contains("\"NOVA\""))
        assertTrue("AstroRenderer should invoke drawFireReticleIcon", rendererSource.contains("drawFireReticleIcon("))
        assertTrue("AstroRenderer should invoke drawShieldCrestIcon", rendererSource.contains("drawShieldCrestIcon("))
        assertTrue("AstroRenderer should invoke drawHyperspaceIcon", rendererSource.contains("drawHyperspaceIcon("))
    }

    private fun assertIconContrastAtLeast(
        fg: RgbaColor,
        buttonFill: RgbaColor,
        canvas: RgbaColor,
        minRatio: Double,
        label: String,
    ) {
        val bgComposite = compositeOver(buttonFill, canvas)
        val fgComposite = compositeOver(fg, bgComposite)
        val ratio = contrastRatio(fgComposite, bgComposite)
        assertTrue("$label icon contrast $ratio < $minRatio", ratio >= minRatio)
    }

    private fun compositeOver(top: RgbaColor, bottom: RgbaColor): RgbaColor {
        val a = top.a.coerceIn(0f, 1f)
        val inv = 1f - a
        return RgbaColor(
            r = top.r * a + bottom.r * inv,
            g = top.g * a + bottom.g * inv,
            b = top.b * a + bottom.b * inv,
            a = 1f,
        )
    }

    private fun parseHex(hex: String): RgbaColor {
        val clean = hex.removePrefix("#")
        return RgbaColor(
            r = clean.substring(0, 2).toInt(16) / 255f,
            g = clean.substring(2, 4).toInt(16) / 255f,
            b = clean.substring(4, 6).toInt(16) / 255f,
            a = 1f,
        )
    }

    private fun contrastRatio(a: RgbaColor, b: RgbaColor): Double {
        val l1 = relativeLuminance(a)
        val l2 = relativeLuminance(b)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    private fun relativeLuminance(c: RgbaColor): Double =
        0.2126 * linearize(c.r.toDouble()) +
            0.7152 * linearize(c.g.toDouble()) +
            0.0722 * linearize(c.b.toDouble())

    private fun linearize(v: Double): Double =
        if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)

    private fun findRepoRoot(): File {
        var dir: File = File(requireNotNull(System.getProperty("user.dir"))).canonicalFile
        while (dir.parentFile != null && !File(dir, "settings.gradle.kts").exists()) {
            dir = requireNotNull(dir.parentFile)
        }
        return dir
    }
}
