package com.happypuppy.meteorblitz.sim

import com.happypuppy.meteorblitz.ui.AppBuildInfo
import com.happypuppy.meteorblitz.ui.StartupSplashController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class SaveCodecAndContrastTest {

    @Test
    fun saveCodecRoundTripsValidDataAndSeparatesModeHighScores() {
        val original = AstroSaveData(
            superBlasterHighScore = 48_250,
            classicHighScore = 19_400,
            highestSector = 4,
            settings = AstroSettings(
                soundEnabled = false,
                audioMode = AudioMode.ARCADE_HEARTBEAT,
                hapticsEnabled = false,
                controlScheme = ControlScheme.CLASSIC_BUTTONS,
                autoFireEnabled = true,
                reducedMotion = true,
            ),
        )
        val encoded = AstroSaveCodec.encode(original)
        val decoded = AstroSaveCodec.decode(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun saveCodecFallsBackSafelyOnCorruptOrOutOfBoundsInput() {
        val empty = AstroSaveCodec.decode(null)
        assertEquals(AstroSaveData(), empty)

        val corrupt = AstroSaveCodec.decode(
            "super_hi=-500\nclassic_hi=notanumber\nhighest_sector=999\naudio_mode=GARBAGE\ncontrol=BROKEN\n",
        )
        assertEquals(0, corrupt.superBlasterHighScore)
        assertEquals(0, corrupt.classicHighScore)
        assertEquals(99, corrupt.highestSector)
        assertEquals(AudioMode.AMIGA_16BIT, corrupt.settings.audioMode)
        assertEquals(ControlScheme.TWIN_THRUST, corrupt.settings.controlScheme)
        assertTrue(corrupt.settings.soundEnabled)
    }

    @Test
    fun startupSplashControllerHonorsReducedMotionAndTapToSkip() {
        val splash = StartupSplashController()
        assertTrue(splash.isActive)
        // Cold-start spike dt=5.0f must be clamped so splash does not jump past end.
        splash.step(5.0f, reducedMotion = false)
        assertTrue(splash.isActive)
        assertTrue(splash.skip())
        assertFalse(splash.isActive)

        val reduced = StartupSplashController()
        reduced.step(0.10f, reducedMotion = true)
        assertEquals(1f, reduced.contentAlpha, 0.001f)
        assertEquals(1f, reduced.contentScale, 0.001f)
    }

    @Test
    fun appBuildInfoReducedMotionProviderReadsCachedFlagWithoutLivePolling() {
        var cachedFlag = false
        val info = AppBuildInfo(
            versionName = "1.0.2",
            versionCode = 3L,
            systemReducedMotion = false,
            systemReducedMotionProvider = { cachedFlag },
        )
        assertFalse(info.systemReducedMotionProvider())
        cachedFlag = true
        assertTrue(info.systemReducedMotionProvider())
    }

    @Test
    fun optionAPaletteMeetsWcagContrastStandards() {
        val surfaces = listOf(
            AstroPaletteTokens.BG_CANVAS,
            AstroPaletteTokens.SURFACE_HUD,
            AstroPaletteTokens.SURFACE_CARD_ELEVATED,
        )

        for (bg in surfaces) {
            val primaryContrast = contrastRatio(AstroPaletteTokens.TEXT_PRIMARY, bg)
            val secondaryContrast = contrastRatio(AstroPaletteTokens.TEXT_SECONDARY, bg)
            assertTrue("TEXT_PRIMARY on $bg contrast $primaryContrast < 4.5", primaryContrast >= 4.5)
            assertTrue("TEXT_SECONDARY on $bg contrast $secondaryContrast < 4.5", secondaryContrast >= 4.5)

            for (accent in listOf(
                AstroPaletteTokens.ACCENT_PRIMARY,
                AstroPaletteTokens.ACCENT_WARN,
                AstroPaletteTokens.ACCENT_DANGER,
                AstroPaletteTokens.ACCENT_SUCCESS,
            )) {
                val accentContrast = contrastRatio(accent, bg)
                assertTrue("Accent $accent on $bg contrast $accentContrast < 3.0", accentContrast >= 3.0)
            }
        }
    }

    private fun contrastRatio(hexA: String, hexB: String): Double {
        val l1 = relativeLuminance(hexA)
        val l2 = relativeLuminance(hexB)
        val hi = max(l1, l2)
        val lo = min(l1, l2)
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun relativeLuminance(hex: String): Double {
        val clean = hex.removePrefix("#")
        val r = linearize(clean.substring(0, 2).toInt(16) / 255.0)
        val g = linearize(clean.substring(2, 4).toInt(16) / 255.0)
        val b = linearize(clean.substring(4, 6).toInt(16) / 255.0)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun linearize(c: Double): Double =
        if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
}
