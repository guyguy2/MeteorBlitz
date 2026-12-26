package com.happypuppy.meteorblitz.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.viewport.Viewport
import com.happypuppy.meteorblitz.render.AstroSprites
import com.happypuppy.meteorblitz.sim.AstroSettings
import com.happypuppy.meteorblitz.sim.AudioMode
import com.happypuppy.meteorblitz.sim.ControlScheme
import com.happypuppy.meteorblitz.sim.GameMode
import com.happypuppy.meteorblitz.sim.GamePhase
import com.happypuppy.meteorblitz.sim.HudSnapshot
import com.happypuppy.meteorblitz.sim.ToroidalMath

data class AppBuildInfo(
    val versionName: String = "1.0.1",
    val versionCode: Long = 2L,
    val systemReducedMotion: Boolean = false,
    val systemReducedMotionProvider: () -> Boolean = { systemReducedMotion },
)

enum class OverlaySubScreen {
    NONE,
    HOW_TO_PLAY,
    SETTINGS,
    CONFIRM_RESET,
    ABOUT,
}

interface UiActionListener {
    fun onSelectMode(mode: GameMode)
    fun onLaunchMission()
    fun onPauseClicked()
    fun onResumeClicked()
    fun onRestartMission()
    fun onContinueSectorClear()
    fun onContinueWarpSummary()
    fun onReturnToMenu()
    fun onToggleSound()
    fun onCycleAudioMode()
    fun onToggleHaptics()
    fun onToggleControlScheme()
    fun onToggleAutoFire()
    fun onToggleReducedMotion()
    fun onConfirmResetScores()
    fun onRateApp() {}
}

class AstroHudAndModals(
    private val sprites: AstroSprites,
    private val font: BitmapFont,
    private val buildInfo: AppBuildInfo,
) {
    private val layout = GlyphLayout()
    private val tmpColor = Color()
    private val tmpCard = HitRect()
    var subScreen: OverlaySubScreen = OverlaySubScreen.NONE
        private set

    private val pauseHit = HitRect()
    private val pauseTouchHit = HitRect()
    private val modeSuperHit = HitRect()
    private val modeClassicHit = HitRect()
    private val primaryHit = HitRect()
    private val secondaryLeftHit = HitRect()
    private val secondaryRightHit = HitRect()
    private val tertiaryHit = HitRect()

    // Settings / Confirm / About hit rects (mutated in place to keep render() allocation-free).
    private val setSoundHit = HitRect()
    private val setAudioModeHit = HitRect()
    private val setHapticsHit = HitRect()
    private val setControlHit = HitRect()
    private val setAutoFireHit = HitRect()
    private val setReducedMotionHit = HitRect()
    private val setResetScoresHit = HitRect()
    private val setAboutHit = HitRect()
    private val aboutRateHit = HitRect()
    private val setCloseHit = HitRect()
    private val modalCloseIconHit = HitRect()
    private val confirmCancelHit = HitRect()
    private val confirmDoResetHit = HitRect()

    private val settingsStandardButtons = arrayOf(
        setSoundHit,
        setAudioModeHit,
        setHapticsHit,
        setControlHit,
        setAutoFireHit,
        setReducedMotionHit,
        setAboutHit,
    )

    // Cached HUD strings to eliminate per-frame string allocations.
    private var cachedScoreVal = Int.MIN_VALUE
    private var cachedScoreText = "SCORE 000000"
    private var cachedHiVal = Int.MIN_VALUE
    private var cachedHiText = "HI 000000"
    private var cachedStagePhase: GamePhase? = null
    private var cachedStageMode: GameMode? = null
    private var cachedStageSector = -1
    private var cachedStageWave = -1
    private var cachedStageLoop = -1
    private var cachedStageWarpSec = -1
    private var cachedStageSectorName = ""
    private var cachedStageText = ""
    private var cachedLivesVal = Int.MIN_VALUE
    private var cachedLivesText = "SHIPS 3"
    private var cachedBadgeCombo = -1
    private var cachedBadgeWeapon = -1
    private var cachedBadgeText = "W1"
    private val aboutVersionText = "v${buildInfo.versionName} (${buildInfo.versionCode})  -  Happy Puppy Apps"

    fun isPauseHit(wx: Float, wy: Float): Boolean = pauseTouchHit.contains(wx, wy)

    fun isModalOpen(phase: GamePhase): Boolean =
        subScreen != OverlaySubScreen.NONE || (phase != GamePhase.PLAYING && phase != GamePhase.WARP_TUNNEL)

    fun closeSubScreen() {
        subScreen = OverlaySubScreen.NONE
    }

    fun handleTap(
        wx: Float,
        wy: Float,
        hud: HudSnapshot,
        splash: StartupSplashController,
        listener: UiActionListener,
    ): Boolean {
        if (splash.isActive) {
            splash.skip()
            return true
        }

        if (subScreen == OverlaySubScreen.HOW_TO_PLAY) {
            if (setCloseHit.contains(wx, wy) || modalCloseIconHit.contains(wx, wy)) {
                subScreen = OverlaySubScreen.NONE
                return true
            }
            return true
        }

        if (subScreen == OverlaySubScreen.ABOUT) {
            if (aboutRateHit.contains(wx, wy)) {
                listener.onRateApp()
                return true
            }
            if (setCloseHit.contains(wx, wy) || modalCloseIconHit.contains(wx, wy)) {
                subScreen = OverlaySubScreen.SETTINGS
                return true
            }
            return true
        }

        if (subScreen == OverlaySubScreen.CONFIRM_RESET) {
            if (confirmCancelHit.contains(wx, wy)) {
                subScreen = OverlaySubScreen.SETTINGS
                return true
            }
            if (confirmDoResetHit.contains(wx, wy)) {
                listener.onConfirmResetScores()
                subScreen = OverlaySubScreen.SETTINGS
                return true
            }
            return true
        }

        if (subScreen == OverlaySubScreen.SETTINGS) {
            when {
                setSoundHit.contains(wx, wy) -> listener.onToggleSound()
                setAudioModeHit.contains(wx, wy) -> listener.onCycleAudioMode()
                setHapticsHit.contains(wx, wy) -> listener.onToggleHaptics()
                setControlHit.contains(wx, wy) -> listener.onToggleControlScheme()
                setAutoFireHit.contains(wx, wy) -> listener.onToggleAutoFire()
                setReducedMotionHit.contains(wx, wy) -> listener.onToggleReducedMotion()
                setResetScoresHit.contains(wx, wy) -> subScreen = OverlaySubScreen.CONFIRM_RESET
                setAboutHit.contains(wx, wy) -> subScreen = OverlaySubScreen.ABOUT
                setCloseHit.contains(wx, wy) || modalCloseIconHit.contains(wx, wy) -> subScreen = OverlaySubScreen.NONE
            }
            return true
        }

        if ((hud.phase == GamePhase.PLAYING || hud.phase == GamePhase.WARP_TUNNEL) && pauseTouchHit.contains(wx, wy)) {
            listener.onPauseClicked()
            return true
        }

        when (hud.phase) {
            GamePhase.READY -> {
                when {
                    modeSuperHit.contains(wx, wy) -> listener.onSelectMode(GameMode.SUPER_BLASTER)
                    modeClassicHit.contains(wx, wy) -> listener.onSelectMode(GameMode.CLASSIC_1979)
                    primaryHit.contains(wx, wy) -> listener.onLaunchMission()
                    secondaryLeftHit.contains(wx, wy) -> subScreen = OverlaySubScreen.HOW_TO_PLAY
                    secondaryRightHit.contains(wx, wy) -> subScreen = OverlaySubScreen.SETTINGS
                }
                return true
            }
            GamePhase.PAUSED -> {
                when {
                    primaryHit.contains(wx, wy) -> listener.onResumeClicked()
                    secondaryLeftHit.contains(wx, wy) -> listener.onRestartMission()
                    secondaryRightHit.contains(wx, wy) -> subScreen = OverlaySubScreen.SETTINGS
                    tertiaryHit.contains(wx, wy) -> listener.onReturnToMenu()
                }
                return true
            }
            GamePhase.SECTOR_CLEAR -> {
                if (primaryHit.contains(wx, wy)) listener.onContinueSectorClear()
                return true
            }
            GamePhase.WARP_SUMMARY -> {
                if (primaryHit.contains(wx, wy)) listener.onContinueWarpSummary()
                return true
            }
            GamePhase.GAME_OVER -> {
                when {
                    primaryHit.contains(wx, wy) -> listener.onLaunchMission()
                    secondaryLeftHit.contains(wx, wy) -> listener.onReturnToMenu()
                }
                return true
            }
            else -> return false
        }
    }

    fun render(
        viewport: Viewport,
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        hud: HudSnapshot,
        settings: AstroSettings,
        splash: StartupSplashController,
        reducedMotion: Boolean,
        safeInsets: SafeAreaInsets = SafeAreaInsets(),
    ) {
        val leftX = viewport.camera.position.x - viewport.worldWidth * 0.5f
        val bottomY = viewport.camera.position.y - viewport.worldHeight * 0.5f
        val worldW = viewport.worldWidth
        val worldH = viewport.worldHeight
        val centerX = viewport.camera.position.x
        val centerY = viewport.camera.position.y

        shapes.projectionMatrix = viewport.camera.combined
        batch.projectionMatrix = viewport.camera.combined

        // 1. Always render Top HUD Bar during non-intro gameplay/modals.
        if (!splash.isActive || splash.isRevealingUnderlying) {
            renderTopHudBar(batch, shapes, hud, leftX, worldW, safeInsets)
        }

        // 2. Render active modal / title / settings / about card.
        if (!splash.isActive || splash.isRevealingUnderlying) {
            when {
                subScreen == OverlaySubScreen.HOW_TO_PLAY ->
                    renderHowToPlayModal(batch, shapes, leftX, bottomY, worldW, worldH, centerX, centerY)
                subScreen == OverlaySubScreen.SETTINGS ->
                    renderSettingsModal(batch, shapes, settings, leftX, bottomY, worldW, worldH, centerX, centerY)
                subScreen == OverlaySubScreen.CONFIRM_RESET ->
                    renderConfirmResetModal(batch, shapes, leftX, bottomY, worldW, worldH, centerX, centerY)
                subScreen == OverlaySubScreen.ABOUT ->
                    renderAboutModal(batch, shapes, leftX, bottomY, worldW, worldH, centerX, centerY)
                hud.phase == GamePhase.READY ->
                    renderReadyTitleModal(batch, shapes, hud, leftX, bottomY, worldW, worldH, centerX, centerY)
                hud.phase == GamePhase.PAUSED ->
                    renderPausedModal(batch, shapes, hud, leftX, bottomY, worldW, worldH, centerX, centerY)
                hud.phase == GamePhase.SECTOR_CLEAR ->
                    renderSectorClearModal(batch, shapes, hud, leftX, bottomY, worldW, worldH, centerX, centerY)
                hud.phase == GamePhase.WARP_SUMMARY ->
                    renderWarpSummaryModal(batch, shapes, hud, leftX, bottomY, worldW, worldH, centerX, centerY)
                hud.phase == GamePhase.GAME_OVER ->
                    renderGameOverModal(batch, shapes, hud, leftX, bottomY, worldW, worldH, centerX, centerY)
            }
        }

        // 3. Studio Intro Splash overlay on top until dismissed.
        if (splash.isActive) {
            renderIntroSplash(batch, shapes, splash, leftX, bottomY, worldW, worldH, centerX, centerY, reducedMotion)
        }
    }

    private fun renderTopHudBar(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        hud: HudSnapshot,
        leftX: Float,
        worldW: Float,
        safeInsets: SafeAreaInsets,
    ) {
        val barY = ToroidalMath.ARENA_H
        val barH = ToroidalMath.HUD_H
        val rightX = leftX + worldW
        val pauseVisualX = AstroLayoutMath.hudPauseVisualX(rightX, safeInsets)
        pauseHit.set(pauseVisualX, barY + 4f, AstroLayoutMath.HUD_PAUSE_VISUAL_W, AstroLayoutMath.HUD_PAUSE_VISUAL_H)
        pauseTouchHit.set(pauseVisualX, AstroLayoutMath.hudPauseTouchY(), AstroLayoutMath.HUD_PAUSE_VISUAL_W, AstroLayoutMath.HUD_PAUSE_TOUCH_H)

        val meterX = AstroLayoutMath.hudMeterX(leftX, worldW, safeInsets)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SURFACE_HUD
        shapes.rect(leftX, barY, worldW, barH)
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.rect(leftX, barY, worldW, 2f)

        // Shield energy bar in Super Blitz, or Hyperspace readiness bar in Classic.
        if (hud.phase != GamePhase.READY) {
            val meterY = barY + 10f
            val meterW = 124f
            val meterH = 11f
            GameUiPrimitives.drawRoundedRectFilled(shapes, meterX, meterY, meterW, meterH, 5f, GameUiPalette.SURFACE_ELEVATED)
            if (hud.mode == GameMode.SUPER_BLASTER) {
                val frac = (hud.shieldEnergy / 100f).coerceIn(0f, 1f)
                val fillColor = when {
                    hud.shieldLockedOut -> GameUiPalette.ACCENT_DANGER
                    hud.shieldEnergy < 30f -> GameUiPalette.ACCENT_WARN
                    else -> GameUiPalette.ACCENT_SUCCESS
                }
                GameUiPrimitives.drawRoundedRectFilled(shapes, meterX + 1f, meterY + 1f, (meterW - 2f) * frac, meterH - 2f, 4f, fillColor)
            } else {
                val readyFrac = (1f - (hud.hyperspaceCooldown / 1.5f)).coerceIn(0f, 1f)
                GameUiPrimitives.drawRoundedRectFilled(
                    shapes,
                    meterX + 1f,
                    meterY + 1f,
                    (meterW - 2f) * readyFrac,
                    meterH - 2f,
                    4f,
                    if (readyFrac >= 0.99f) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.ACCENT_WARN,
                )
            }

            // Nova pips in Super Blitz (row 2 alongside meter).
            if (hud.mode == GameMode.SUPER_BLASTER) {
                for (i in 0 until 3) {
                    val px = meterX + meterW + 48f + i * 16f
                    val py = barY + 15.5f
                    shapes.color = if (i < hud.novaBombs) GameUiPalette.ACCENT_WARN else GameUiPalette.SURFACE_ELEVATED
                    shapes.circle(px, py, 5.5f, 12)
                }
            }
        }

        // Pause button (visual 64x48 in HUD bar, 64x64 touch target >= 48dp physical).
        GameUiPrimitives.drawButtonFilled(shapes, pauseHit, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 8f)
        // Pause icon bars centered in 64x48 visual rect.
        shapes.color = GameUiPalette.TEXT_PRIMARY
        shapes.rect(pauseHit.x + 24f, pauseHit.y + 15f, 5f, 18f)
        shapes.rect(pauseHit.x + 35f, pauseHit.y + 15f, 5f, 18f)
        shapes.end()

        batch.begin()
        val padL = AstroLayoutMath.hudLeftPadX(leftX, safeInsets)
        if (hud.score != cachedScoreVal) {
            cachedScoreVal = hud.score
            cachedScoreText = "SCORE " + hud.score.toString().padStart(6, '0')
        }
        if (hud.highScore != cachedHiVal) {
            cachedHiVal = hud.highScore
            cachedHiText = "HI " + hud.highScore.toString().padStart(6, '0')
        }
        GameUiPrimitives.drawLeftText(batch, font, layout, cachedScoreText, padL, barY + 40f, 0.64f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, cachedHiText, padL, barY + 17f, 0.50f, GameUiPalette.TEXT_SECONDARY)

        val warpSec = hud.warpTimeRemaining.toInt()
        if (hud.phase != cachedStagePhase ||
            hud.mode != cachedStageMode ||
            hud.sector != cachedStageSector ||
            hud.wave != cachedStageWave ||
            hud.loop != cachedStageLoop ||
            warpSec != cachedStageWarpSec ||
            hud.sectorName != cachedStageSectorName
        ) {
            cachedStagePhase = hud.phase
            cachedStageMode = hud.mode
            cachedStageSector = hud.sector
            cachedStageWave = hud.wave
            cachedStageLoop = hud.loop
            cachedStageWarpSec = warpSec
            cachedStageSectorName = hud.sectorName
            cachedStageText = when {
                hud.phase == GamePhase.WARP_TUNNEL -> "WARP TUNNEL  ${warpSec}S"
                hud.mode == GameMode.CLASSIC_1979 -> "CLASSIC  W${hud.wave}"
                else -> {
                    val loopTag = if (hud.loop > 1) " L${hud.loop}" else ""
                    "S${hud.sector}-${hud.wave}$loopTag  ${hud.sectorName}"
                }
            }
        }
        GameUiPrimitives.drawLeftText(batch, font, layout, cachedStageText, meterX, barY + 40f, 0.56f, GameUiPalette.ACCENT_PRIMARY)

        if (hud.phase != GamePhase.READY) {
            if (hud.mode == GameMode.SUPER_BLASTER) {
                if (hud.comboMultiplier != cachedBadgeCombo || hud.weaponTier != cachedBadgeWeapon) {
                    cachedBadgeCombo = hud.comboMultiplier
                    cachedBadgeWeapon = hud.weaponTier
                    cachedBadgeText = if (hud.comboMultiplier > 1) "${hud.comboMultiplier}X" else "W${hud.weaponTier}"
                }
                val badgeCol = if (hud.overdriveSeconds > 0f || hud.comboMultiplier >= 4) GameUiPalette.ACCENT_WARN else GameUiPalette.TEXT_PRIMARY
                GameUiPrimitives.drawLeftText(batch, font, layout, cachedBadgeText, meterX + 132f, barY + 16f, 0.52f, badgeCol)
            }
            // Lives count & mini ship icons cleanly separated vertically.
            val livesRight = pauseHit.x - 16f
            if (hud.lives != cachedLivesVal) {
                cachedLivesVal = hud.lives
                cachedLivesText = "SHIPS ${hud.lives}"
            }
            GameUiPrimitives.drawRightText(batch, font, layout, cachedLivesText, livesRight, barY + 41f, 0.54f, GameUiPalette.TEXT_PRIMARY)
            for (i in 0 until hud.lives.coerceAtMost(5)) {
                val sx = livesRight - 10f - i * 20f
                batch.draw(sprites.shipIdle, sx - 9f, barY + 6f, 18f, 14f)
            }
        }
        batch.end()
    }

    private fun renderReadyTitleModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        hud: HudSnapshot,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        centerX: Float,
        centerY: Float,
    ) {
        val cardW = 520f
        val cardH = 436f
        val card = tmpCard.set(centerX - cardW * 0.5f, centerY - cardH * 0.5f - 22f, cardW, cardH)

        modeSuperHit.set(card.x + 24f, card.y + 206f, 226f, 66f)
        modeClassicHit.set(card.x + cardW - 250f, card.y + 206f, 226f, 66f)
        primaryHit.set(card.x + 24f, card.y + 98f, cardW - 48f, 64f)
        secondaryLeftHit.set(card.x + 24f, card.y + 20f, 226f, 64f)
        secondaryRightHit.set(card.x + cardW - 250f, card.y + 20f, 226f, 64f)

        val iconD = 18f
        val iconGap = AstroUiControls.ICON_LABEL_GAP
        val helpStartX = (secondaryLeftHit.x + secondaryLeftHit.w * 0.5f) - (iconD + iconGap + measureTextWidth("HOW TO PLAY", 0.62f)) * 0.5f
        val settingsStartX = (secondaryRightHit.x + secondaryRightHit.w * 0.5f) - (iconD + iconGap + measureTextWidth("SETTINGS", 0.62f)) * 0.5f

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, card, GameUiPalette.ACCENT_PRIMARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        val isSuper = hud.mode == GameMode.SUPER_BLASTER
        GameUiPrimitives.drawButtonFilled(
            shapes,
            modeSuperHit,
            if (isSuper) GameUiPalette.SURFACE_ELEVATED else GameUiPalette.BG_CANVAS,
            if (isSuper) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.BORDER_SUBTLE,
            12f,
        )
        GameUiPrimitives.drawButtonFilled(
            shapes,
            modeClassicHit,
            if (!isSuper) GameUiPalette.SURFACE_ELEVATED else GameUiPalette.BG_CANVAS,
            if (!isSuper) GameUiPalette.ACCENT_WARN else GameUiPalette.BORDER_SUBTLE,
            12f,
        )
        GameUiPrimitives.drawButtonFilled(shapes, primaryHit, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, secondaryLeftHit, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, secondaryRightHit, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        AstroUiIcons.drawHelpIcon(
            shapes = shapes,
            cx = helpStartX + iconD * 0.5f,
            cy = secondaryLeftHit.y + secondaryLeftHit.h * 0.5f,
            color = GameUiPalette.TEXT_PRIMARY,
            bgCutout = GameUiPalette.SURFACE_ELEVATED,
            scale = 0.74f,
        )
        AstroUiIcons.drawGearIcon(
            shapes = shapes,
            cx = settingsStartX + iconD * 0.5f,
            cy = secondaryRightHit.y + secondaryRightHit.h * 0.5f,
            color = GameUiPalette.TEXT_PRIMARY,
            bgCutout = GameUiPalette.SURFACE_ELEVATED,
            scale = 0.74f,
        )
        shapes.end()

        batch.begin()
        batch.draw(sprites.shipThrust1, centerX - 24f, card.y + cardH - 48f, 48f, 34f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "METEOR BLASTERS", centerX, card.y + cardH - 72f, 1.08f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "16-BIT ZERO-G TOROIDAL SHOOTER", centerX, card.y + cardH - 104f, 0.50f, GameUiPalette.TEXT_SECONDARY)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "SUPER BLITZ", modeSuperHit.x + modeSuperHit.w * 0.5f, modeSuperHit.y + 44f, 0.64f, if (isSuper) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "HI ${hud.superBlasterHighScore}", modeSuperHit.x + modeSuperHit.w * 0.5f, modeSuperHit.y + 19f, 0.52f, GameUiPalette.TEXT_SECONDARY)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "CLASSIC 1979", modeClassicHit.x + modeClassicHit.w * 0.5f, modeClassicHit.y + 44f, 0.64f, if (!isSuper) GameUiPalette.ACCENT_WARN else GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "HI ${hud.classicHighScore}", modeClassicHit.x + modeClassicHit.w * 0.5f, modeClassicHit.y + 19f, 0.52f, GameUiPalette.TEXT_SECONDARY)

        val modeHint = if (isSuper) {
            "4 SECTORS  -  SHIELDS & NOVA  -  WARP TUNNELS"
        } else {
            "4-SHOT CAP  -  VACUUM DRIFT  -  HYPERSPACE"
        }
        GameUiPrimitives.drawFittedCenteredText(batch, font, layout, modeHint, centerX, card.y + 184f, 0.48f, cardW - 48f, GameUiPalette.TEXT_SECONDARY)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "LAUNCH MISSION", primaryHit.x + primaryHit.w * 0.5f, primaryHit.y + primaryHit.h * 0.5f, 0.82f, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawLeftText(batch, font, layout, "HOW TO PLAY", helpStartX + iconD + iconGap, secondaryLeftHit.y + secondaryLeftHit.h * 0.5f, 0.62f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, "SETTINGS", settingsStartX + iconD + iconGap, secondaryRightHit.y + secondaryRightHit.h * 0.5f, 0.62f, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun renderHowToPlayModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        centerX: Float,
        centerY: Float,
    ) {
        val cardW = 680f
        val cardH = 388f
        val card = tmpCard.set(centerX - cardW * 0.5f, centerY - cardH * 0.5f - 24f, cardW, cardH)
        setCloseHit.set(centerX - 110f, card.y + 20f, 220f, 64f)
        modalCloseIconHit.set(
            card.x + cardW - AstroUiControls.MODAL_CLOSE_INSET - AstroUiControls.MODAL_CLOSE_SIZE,
            card.y + cardH - AstroUiControls.MODAL_CLOSE_INSET - AstroUiControls.MODAL_CLOSE_SIZE,
            AstroUiControls.MODAL_CLOSE_SIZE,
            AstroUiControls.MODAL_CLOSE_SIZE,
        )

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, card, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, modalCloseIconHit, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        AstroUiIcons.drawCloseIcon(
            shapes = shapes,
            cx = modalCloseIconHit.x + modalCloseIconHit.w * 0.5f,
            cy = modalCloseIconHit.y + modalCloseIconHit.h * 0.5f,
            color = GameUiPalette.TEXT_PRIMARY,
            scale = 0.92f,
        )
        GameUiPrimitives.drawButtonFilled(shapes, setCloseHit, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "HOW TO PLAY", centerX, modalCloseIconHit.y + modalCloseIconHit.h * 0.5f, 0.92f, GameUiPalette.ACCENT_PRIMARY)
        val innerMaxW = cardW - 52f
        for (i in HOW_TO_PLAY_LINES.indices) {
            GameUiPrimitives.drawFittedLeftText(
                batch,
                font,
                layout,
                HOW_TO_PLAY_LINES[i],
                card.x + 26f,
                card.y + cardH - 96f - i * 38f,
                HOW_TO_PLAY_LINE_SCALE,
                innerMaxW,
                GameUiPalette.TEXT_PRIMARY,
            )
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "BACK", setCloseHit.x + setCloseHit.w * 0.5f, setCloseHit.y + setCloseHit.h * 0.5f, 0.76f, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderPausedModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        hud: HudSnapshot,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        centerX: Float,
        centerY: Float,
    ) {
        val cardW = 440f
        val cardH = 360f
        val card = tmpCard.set(centerX - cardW * 0.5f, centerY - cardH * 0.5f - 24f, cardW, cardH)
        primaryHit.set(card.x + 24f, card.y + 174f, cardW - 48f, 64f)
        secondaryLeftHit.set(card.x + 24f, card.y + 98f, 188f, 64f)
        secondaryRightHit.set(card.x + cardW - 212f, card.y + 98f, 188f, 64f)
        tertiaryHit.set(card.x + 24f, card.y + 22f, cardW - 48f, 64f)

        val iconD = 18f
        val iconGap = AstroUiControls.ICON_LABEL_GAP
        val restartStartX = (secondaryLeftHit.x + secondaryLeftHit.w * 0.5f) - (iconD + iconGap + measureTextWidth("RESTART", 0.64f)) * 0.5f
        val settingsStartX = (secondaryRightHit.x + secondaryRightHit.w * 0.5f) - (iconD + iconGap + measureTextWidth("SETTINGS", 0.64f)) * 0.5f
        val menuStartX = (tertiaryHit.x + tertiaryHit.w * 0.5f) - (iconD + iconGap + measureTextWidth("MAIN MENU", 0.64f)) * 0.5f

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, card, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, primaryHit, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, secondaryLeftHit, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, secondaryRightHit, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, tertiaryHit, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_DANGER, 12f)
        AstroUiIcons.drawRestartIcon(shapes, restartStartX + iconD * 0.5f, secondaryLeftHit.y + secondaryLeftHit.h * 0.5f, GameUiPalette.TEXT_PRIMARY, scale = 0.74f)
        AstroUiIcons.drawGearIcon(shapes, settingsStartX + iconD * 0.5f, secondaryRightHit.y + secondaryRightHit.h * 0.5f, GameUiPalette.TEXT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, scale = 0.74f)
        AstroUiIcons.drawHomeIcon(shapes, menuStartX + iconD * 0.5f, tertiaryHit.y + tertiaryHit.h * 0.5f, GameUiPalette.ACCENT_DANGER, GameUiPalette.SURFACE_ELEVATED, scale = 0.74f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MISSION PAUSED", centerX, card.y + cardH - 40f, 0.95f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SCORE ${hud.score}   -   HIGH ${hud.highScore}", centerX, card.y + cardH - 76f, 0.62f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESUME", primaryHit.x + primaryHit.w * 0.5f, primaryHit.y + primaryHit.h * 0.5f, 0.82f, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawLeftText(batch, font, layout, "RESTART", restartStartX + iconD + iconGap, secondaryLeftHit.y + secondaryLeftHit.h * 0.5f, 0.64f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, "SETTINGS", settingsStartX + iconD + iconGap, secondaryRightHit.y + secondaryRightHit.h * 0.5f, 0.64f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, "MAIN MENU", menuStartX + iconD + iconGap, tertiaryHit.y + tertiaryHit.h * 0.5f, 0.64f, GameUiPalette.ACCENT_DANGER)
        batch.end()
    }

    private fun renderSectorClearModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        hud: HudSnapshot,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        centerX: Float,
        centerY: Float,
    ) {
        val cardW = SECTOR_CLEAR_CARD_W
        val cardH = 264f
        val card = tmpCard.set(centerX - cardW * 0.5f, centerY - cardH * 0.5f - 20f, cardW, cardH)
        primaryHit.set(card.x + 28f, card.y + 24f, cardW - 56f, 64f)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, card, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, primaryHit, GameUiPalette.ACCENT_SUCCESS, null, 12f)
        shapes.end()

        batch.begin()
        val innerMaxW = cardW - 48f
        GameUiPrimitives.drawFittedCenteredText(batch, font, layout, "SECTOR ${hud.sector} CLEARED!", centerX, card.y + cardH - 44f, 0.92f, innerMaxW, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawFittedCenteredText(batch, font, layout, "${hud.sectorName} BOSS DESTROYED", centerX, card.y + cardH - 86f, SECTOR_CLEAR_SUB_SCALE, innerMaxW, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawFittedCenteredText(batch, font, layout, "SCORE ${hud.score}   -   SHIPS ${hud.lives}", centerX, card.y + cardH - 124f, 0.60f, innerMaxW, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ENTER WARP TUNNEL", primaryHit.x + primaryHit.w * 0.5f, primaryHit.y + primaryHit.h * 0.5f, 0.80f, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderWarpSummaryModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        hud: HudSnapshot,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        centerX: Float,
        centerY: Float,
    ) {
        val cardW = WARP_SUMMARY_CARD_W
        val cardH = 294f
        val card = tmpCard.set(centerX - cardW * 0.5f, centerY - cardH * 0.5f - 20f, cardW, cardH)
        primaryHit.set(card.x + 28f, card.y + 24f, cardW - 56f, 64f)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, card, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, primaryHit, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        shapes.end()

        batch.begin()
        val innerMaxW = cardW - 48f
        GameUiPrimitives.drawFittedCenteredText(batch, font, layout, "WARP TUNNEL COMPLETE", centerX, card.y + cardH - 44f, WARP_SUMMARY_TITLE_SCALE, innerMaxW, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawFittedCenteredText(batch, font, layout, "CORES ${hud.warpCoresCollected}  -  PODS ${hud.warpCrystalsDestroyed}", centerX, card.y + cardH - 88f, 0.64f, innerMaxW, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawFittedCenteredText(batch, font, layout, "BONUS +${hud.warpBonusScore}", centerX, card.y + cardH - 124f, 0.68f, innerMaxW, GameUiPalette.ACCENT_WARN)
        if (hud.warpNovaAwarded) {
            GameUiPrimitives.drawFittedCenteredText(batch, font, layout, "+1 NOVA BOMB AWARDED!", centerX, card.y + cardH - 158f, 0.62f, innerMaxW, GameUiPalette.ACCENT_SUCCESS)
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "NEXT SECTOR", primaryHit.x + primaryHit.w * 0.5f, primaryHit.y + primaryHit.h * 0.5f, 0.82f, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderGameOverModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        hud: HudSnapshot,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        centerX: Float,
        centerY: Float,
    ) {
        val cardW = 440f
        val cardH = 328f
        val card = tmpCard.set(centerX - cardW * 0.5f, centerY - cardH * 0.5f - 24f, cardW, cardH)
        primaryHit.set(card.x + 28f, card.y + 100f, cardW - 56f, 64f)
        secondaryLeftHit.set(card.x + 28f, card.y + 22f, cardW - 56f, 64f)

        val iconD = 18f
        val iconGap = AstroUiControls.ICON_LABEL_GAP
        val menuStartX = (secondaryLeftHit.x + secondaryLeftHit.w * 0.5f) - (iconD + iconGap + measureTextWidth("MAIN MENU", 0.68f)) * 0.5f

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, card, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, primaryHit, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, secondaryLeftHit, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        AstroUiIcons.drawHomeIcon(shapes, menuStartX + iconD * 0.5f, secondaryLeftHit.y + secondaryLeftHit.h * 0.5f, GameUiPalette.TEXT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, scale = 0.74f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "GAME OVER", centerX, card.y + cardH - 42f, 1.0f, GameUiPalette.ACCENT_DANGER)
        if (hud.newBest) {
            GameUiPrimitives.drawCenteredText(batch, font, layout, "NEW HIGH SCORE!", centerX, card.y + cardH - 76f, 0.72f, GameUiPalette.ACCENT_SUCCESS)
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "FINAL SCORE  ${hud.score}", centerX, card.y + cardH - 110f, 0.70f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "HIGH SCORE  ${hud.highScore}", centerX, card.y + cardH - 140f, 0.60f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "PLAY AGAIN", primaryHit.x + primaryHit.w * 0.5f, primaryHit.y + primaryHit.h * 0.5f, 0.82f, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawLeftText(batch, font, layout, "MAIN MENU", menuStartX + iconD + iconGap, secondaryLeftHit.y + secondaryLeftHit.h * 0.5f, 0.68f, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun renderSettingsModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        settings: AstroSettings,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        centerX: Float,
        centerY: Float,
    ) {
        val cardW = AstroUiControls.SETTINGS_CARD_W
        val cardH = AstroUiControls.SETTINGS_CARD_H
        val card = tmpCard.set(centerX - cardW * 0.5f, centerY - cardH * 0.5f - 22f, cardW, cardH)
        val colW = AstroUiControls.SETTINGS_COL_W
        val leftColX = card.x + 24f
        val rightColX = card.x + cardW - 24f - colW

        modalCloseIconHit.set(
            card.x + cardW - AstroUiControls.MODAL_CLOSE_INSET - AstroUiControls.MODAL_CLOSE_SIZE,
            card.y + cardH - AstroUiControls.MODAL_CLOSE_INSET - AstroUiControls.MODAL_CLOSE_SIZE,
            AstroUiControls.MODAL_CLOSE_SIZE,
            AstroUiControls.MODAL_CLOSE_SIZE,
        )

        setSoundHit.set(leftColX, card.y + 308f, colW, 64f)
        setAudioModeHit.set(leftColX, card.y + 236f, colW, 64f)
        setHapticsHit.set(leftColX, card.y + 164f, colW, 64f)

        setControlHit.set(rightColX, card.y + 308f, colW, 64f)
        setAutoFireHit.set(rightColX, card.y + 236f, colW, 64f)
        setReducedMotionHit.set(rightColX, card.y + 164f, colW, 64f)

        setResetScoresHit.set(leftColX, card.y + 92f, colW, 64f)
        setAboutHit.set(rightColX, card.y + 92f, colW, 64f)
        setCloseHit.set(centerX - 110f, card.y + 16f, 220f, 64f)

        val aboutIconD = 18f
        val aboutIconGap = AstroUiControls.ICON_LABEL_GAP
        val aboutStartX = (setAboutHit.x + setAboutHit.w * 0.5f) - (aboutIconD + aboutIconGap + measureTextWidth("ABOUT METEOR BLASTERS", 0.50f)) * 0.5f

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, card, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, modalCloseIconHit, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        AstroUiIcons.drawCloseIcon(
            shapes = shapes,
            cx = modalCloseIconHit.x + modalCloseIconHit.w * 0.5f,
            cy = modalCloseIconHit.y + modalCloseIconHit.h * 0.5f,
            color = GameUiPalette.TEXT_PRIMARY,
            scale = 0.92f,
        )
        for (i in settingsStandardButtons.indices) {
            GameUiPrimitives.drawButtonFilled(shapes, settingsStandardButtons[i], GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        }
        GameUiPrimitives.drawButtonFilled(shapes, setResetScoresHit, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_DANGER, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, setCloseHit, GameUiPalette.ACCENT_PRIMARY, null, 12f)

        // Leading category icons with crisp muted/off states
        val iconOx = AstroUiControls.SETTINGS_ICON_OFFSET_X
        val bgCut = GameUiPalette.SURFACE_ELEVATED
        AstroUiIcons.drawSpeakerIcon(
            shapes = shapes,
            cx = setSoundHit.x + iconOx,
            cy = setSoundHit.y + setSoundHit.h * 0.5f,
            color = if (settings.soundEnabled) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY,
            slashColor = GameUiPalette.ACCENT_DANGER,
            muted = !settings.soundEnabled,
            scale = 0.78f,
        )
        val musicOn = settings.audioMode != AudioMode.MUSIC_OFF
        AstroUiIcons.drawMusicNoteIcon(
            shapes = shapes,
            cx = setAudioModeHit.x + iconOx,
            cy = setAudioModeHit.y + setAudioModeHit.h * 0.5f,
            color = if (musicOn) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY,
            slashColor = GameUiPalette.ACCENT_DANGER,
            muted = !musicOn,
            scale = 0.78f,
        )
        AstroUiIcons.drawHapticsIcon(
            shapes = shapes,
            cx = setHapticsHit.x + iconOx,
            cy = setHapticsHit.y + setHapticsHit.h * 0.5f,
            color = if (settings.hapticsEnabled) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY,
            bgCutout = bgCut,
            slashColor = GameUiPalette.ACCENT_DANGER,
            muted = !settings.hapticsEnabled,
            scale = 0.80f,
        )
        AstroUiIcons.drawGamepadIcon(
            shapes = shapes,
            cx = setControlHit.x + iconOx,
            cy = setControlHit.y + setControlHit.h * 0.5f,
            color = GameUiPalette.ACCENT_PRIMARY,
            bgCutout = bgCut,
            scale = 0.82f,
        )
        AstroUiIcons.drawRapidBoltIcon(
            shapes = shapes,
            cx = setAutoFireHit.x + iconOx,
            cy = setAutoFireHit.y + setAutoFireHit.h * 0.5f,
            color = if (settings.autoFireEnabled) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY,
            secondaryColor = if (settings.autoFireEnabled) GameUiPalette.ACCENT_WARN else GameUiPalette.BORDER_SUBTLE,
            scale = 0.80f,
        )
        AstroUiIcons.drawMotionIcon(
            shapes = shapes,
            cx = setReducedMotionHit.x + iconOx,
            cy = setReducedMotionHit.y + setReducedMotionHit.h * 0.5f,
            color = if (settings.reducedMotion) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY,
            reduced = settings.reducedMotion,
            scale = 0.80f,
        )
        AstroUiIcons.drawInfoIcon(
            shapes = shapes,
            cx = aboutStartX + aboutIconD * 0.5f,
            cy = setAboutHit.y + setAboutHit.h * 0.5f,
            color = GameUiPalette.ACCENT_PRIMARY,
            bgCutout = bgCut,
            scale = 0.74f,
        )
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", centerX, modalCloseIconHit.y + modalCloseIconHit.h * 0.5f + 6f, 0.94f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, "AUDIO & FEEDBACK", leftColX, card.y + 390f, 0.52f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, "CONTROLS & ACCESSIBILITY", rightColX, card.y + 390f, 0.52f, GameUiPalette.TEXT_SECONDARY)

        drawSettingRow(batch, setSoundHit, "SOUND FX", if (settings.soundEnabled) "ON" else "OFF", settings.soundEnabled, hasLeadingIcon = true)
        val audioLabel = when (settings.audioMode) {
            AudioMode.AMIGA_16BIT -> "16-BIT AMIGA"
            AudioMode.ARCADE_HEARTBEAT -> "HEARTBEAT"
            AudioMode.MUSIC_OFF -> "MUSIC OFF"
        }
        drawSettingRow(batch, setAudioModeHit, "AUDIO", audioLabel, musicOn, hasLeadingIcon = true)
        drawSettingRow(batch, setHapticsHit, "HAPTICS", if (settings.hapticsEnabled) "ON" else "OFF", settings.hapticsEnabled, hasLeadingIcon = true)

        val ctrlLabel = if (settings.controlScheme == ControlScheme.TWIN_THRUST) "TWIN-THRUST" else "CLASSIC PADS"
        drawSettingRow(batch, setControlHit, "SCHEME", ctrlLabel, true, hasLeadingIcon = true)
        drawSettingRow(batch, setAutoFireHit, "AUTO-FIRE", if (settings.autoFireEnabled) "ON" else "OFF", settings.autoFireEnabled, hasLeadingIcon = true)
        drawSettingRow(batch, setReducedMotionHit, "REDUCED MOTION", if (settings.reducedMotion) "ON" else "OFF", settings.reducedMotion, hasLeadingIcon = true)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESET HIGH SCORES", setResetScoresHit.x + setResetScoresHit.w * 0.5f, setResetScoresHit.y + setResetScoresHit.h * 0.5f, 0.56f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawLeftText(batch, font, layout, "ABOUT METEOR BLASTERS", aboutStartX + aboutIconD + aboutIconGap, setAboutHit.y + setAboutHit.h * 0.5f, 0.50f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "DONE", setCloseHit.x + setCloseHit.w * 0.5f, setCloseHit.y + setCloseHit.h * 0.5f, 0.78f, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun drawSettingRow(
        batch: SpriteBatch,
        rect: HitRect,
        label: String,
        value: String,
        active: Boolean,
        hasLeadingIcon: Boolean,
    ) {
        val labelOffsetX = if (hasLeadingIcon) AstroUiControls.SETTINGS_LABEL_OFFSET_X else 14f
        GameUiPrimitives.drawLeftText(batch, font, layout, label, rect.x + labelOffsetX, rect.y + rect.h * 0.5f, 0.50f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawRightText(
            batch,
            font,
            layout,
            value,
            rect.x + rect.w - AstroUiControls.SETTINGS_VALUE_RIGHT_INSET,
            rect.y + rect.h * 0.5f,
            0.50f,
            if (active) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY,
        )
    }

    private fun measureTextWidth(text: String, scale: Float): Float {
        font.data.setScale(scale)
        layout.setText(font, text)
        return layout.width
    }

    private fun renderConfirmResetModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        centerX: Float,
        centerY: Float,
    ) {
        val cardW = 420f
        val cardH = 240f
        val card = tmpCard.set(centerX - cardW * 0.5f, centerY - cardH * 0.5f - 20f, cardW, cardH)
        confirmCancelHit.set(card.x + 24f, card.y + 24f, 178f, 64f)
        confirmDoResetHit.set(card.x + cardW - 202f, card.y + 24f, 178f, 64f)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, card, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, confirmCancelHit, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, confirmDoResetHit, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_DANGER, 12f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESET HIGH SCORES?", centerX, card.y + cardH - 48f, 0.84f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Clears Super Blitz & Classic records.", centerX, card.y + cardH - 94f, 0.56f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CANCEL", confirmCancelHit.x + confirmCancelHit.w * 0.5f, confirmCancelHit.y + confirmCancelHit.h * 0.5f, 0.72f, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESET", confirmDoResetHit.x + confirmDoResetHit.w * 0.5f, confirmDoResetHit.y + confirmDoResetHit.h * 0.5f, 0.72f, GameUiPalette.ACCENT_DANGER)
        batch.end()
    }

    private fun renderAboutModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        centerX: Float,
        centerY: Float,
    ) {
        val cardW = 480f
        val cardH = 386f
        val card = tmpCard.set(centerX - cardW * 0.5f, centerY - cardH * 0.5f - 25f, cardW, cardH)
        aboutRateHit.set(card.x + 24f, card.y + 22f, 210f, 64f)
        setCloseHit.set(card.x + 24f + 210f + 12f, card.y + 22f, 210f, 64f)
        modalCloseIconHit.set(
            card.x + cardW - AstroUiControls.MODAL_CLOSE_INSET - AstroUiControls.MODAL_CLOSE_SIZE,
            card.y + cardH - AstroUiControls.MODAL_CLOSE_INSET - AstroUiControls.MODAL_CLOSE_SIZE,
            AstroUiControls.MODAL_CLOSE_SIZE,
            AstroUiControls.MODAL_CLOSE_SIZE,
        )

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, card, GameUiPalette.ACCENT_PRIMARY)
        val trustPillW = cardW - 56f
        val trustPillH = 30f
        val trustPillY = card.y + 154f - trustPillH * 0.5f
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, modalCloseIconHit, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        AstroUiIcons.drawCloseIcon(
            shapes = shapes,
            cx = modalCloseIconHit.x + modalCloseIconHit.w * 0.5f,
            cy = modalCloseIconHit.y + modalCloseIconHit.h * 0.5f,
            color = GameUiPalette.TEXT_PRIMARY,
            scale = 0.92f,
        )
        GameUiPrimitives.drawRoundedRectFilled(shapes, centerX - trustPillW * 0.5f, trustPillY, trustPillW, trustPillH, 15f, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, aboutRateHit, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, setCloseHit, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        shapes.end()

        batch.begin()
        val logoW = 108f
        val logoH = logoW * (sprites.happyPuppyLogo.height.toFloat() / sprites.happyPuppyLogo.width.toFloat().coerceAtLeast(1f))
        batch.draw(sprites.happyPuppyLogo, centerX - logoW * 0.5f, card.y + cardH - 18f - logoH, logoW, logoH)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "METEOR BLASTERS", centerX, card.y + 224f, 0.88f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawFittedCenteredText(batch, font, layout, aboutVersionText, centerX, card.y + 188f, 0.52f, cardW - 48f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawFittedCenteredText(batch, font, layout, "OFFLINE - AD-FREE - NO DATA COLLECTED", centerX, card.y + 154f, 0.48f, trustPillW - 24f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MIT LICENSE  -  16-BIT ARCADE TRIBUTE", centerX, card.y + 118f, 0.48f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RATE ON PLAY", aboutRateHit.x + aboutRateHit.w * 0.5f, aboutRateHit.y + aboutRateHit.h * 0.5f, 0.66f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CLOSE", setCloseHit.x + setCloseHit.w * 0.5f, setCloseHit.y + setCloseHit.h * 0.5f, 0.76f, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderIntroSplash(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        splash: StartupSplashController,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        centerX: Float,
        centerY: Float,
        reducedMotion: Boolean,
    ) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        tmpColor.set(0.043f, 0.063f, 0.125f, splash.backdropAlpha)
        shapes.color = tmpColor
        shapes.rect(leftX, bottomY, worldW, worldH)
        shapes.end()

        val ca = splash.contentAlpha
        if (ca > 0.01f) {
            val scale = splash.contentScale
            batch.begin()
            batch.setColor(1f, 1f, 1f, ca)
            val logoW = 190f * scale
            val logoH = logoW * (sprites.happyPuppyLogo.height.toFloat() / sprites.happyPuppyLogo.width.toFloat().coerceAtLeast(1f))
            batch.draw(sprites.happyPuppyLogo, centerX - logoW * 0.5f, centerY + 34f, logoW, logoH)
            batch.setColor(Color.WHITE)

            tmpColor.set(GameUiPalette.TEXT_SECONDARY.r, GameUiPalette.TEXT_SECONDARY.g, GameUiPalette.TEXT_SECONDARY.b, ca)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "HAPPY PUPPY APPS PRESENTS", centerX, centerY + 8f, 0.62f * scale, tmpColor)
            tmpColor.set(GameUiPalette.ACCENT_PRIMARY.r, GameUiPalette.ACCENT_PRIMARY.g, GameUiPalette.ACCENT_PRIMARY.b, ca)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "METEOR BLASTERS", centerX, centerY - 34f, 1.25f * scale, tmpColor)
            tmpColor.set(GameUiPalette.TEXT_PRIMARY.r, GameUiPalette.TEXT_PRIMARY.g, GameUiPalette.TEXT_PRIMARY.b, ca)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "TAP TO SKIP", centerX, bottomY + 46f, 0.54f, tmpColor)
            batch.end()

            GameUiPrimitives.enableAlphaBlend()
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            val barW = 220f
            val bx = centerX - barW * 0.5f
            val by = bottomY + 72f
            tmpColor.set(0.16f, 0.22f, 0.36f, ca)
            GameUiPrimitives.drawRoundedRectFilled(shapes, bx, by, barW, 6f, 3f, tmpColor)
            val prog = if (reducedMotion) 1f else splash.progress
            tmpColor.set(0.13f, 0.83f, 0.93f, ca)
            GameUiPrimitives.drawRoundedRectFilled(shapes, bx, by, barW * prog, 6f, 3f, tmpColor)
            shapes.end()
        }
    }

    companion object {
        const val HOW_TO_PLAY_LINE_SCALE: Float = 0.43f
        const val SECTOR_CLEAR_CARD_W: Float = 460f
        const val SECTOR_CLEAR_SUB_SCALE: Float = 0.58f
        const val WARP_SUMMARY_CARD_W: Float = 460f
        const val WARP_SUMMARY_TITLE_SCALE: Float = 0.78f

        private val HOW_TO_PLAY_LINES = arrayOf(
            "INERTIA & WRAP: Ship coasts in zero-G and wraps all screen edges.",
            "ASTEROIDS: Basalt (balanced), Cryo (fast, shield/gems), Ferrite (2 HP, weapons).",
            "SUPER BLITZ: Hold SHIELD to bounce rocks; tap NOVA for EMP blast.",
            "CLASSIC 1979: Strict 4-shot cap, vacuum drift, and panic HYPERSPACE jump.",
            "WARP TUNNELS: Clear Sector Bosses for 18s bonus flight (8+ cores = +1 Nova).",
        )
    }
}
