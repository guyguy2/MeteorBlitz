package com.happypuppy.meteorblitz

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.happypuppy.meteorblitz.audio.AstroAudioController
import com.happypuppy.meteorblitz.data.GameRepository
import com.happypuppy.meteorblitz.input.AstroInputController
import com.happypuppy.meteorblitz.render.AstroRenderer
import com.happypuppy.meteorblitz.render.AstroSprites
import com.happypuppy.meteorblitz.render.StarfieldRenderer
import com.happypuppy.meteorblitz.sim.AstroEngine
import com.happypuppy.meteorblitz.sim.AstroSettings
import com.happypuppy.meteorblitz.sim.AudioMode
import com.happypuppy.meteorblitz.sim.ControlScheme
import com.happypuppy.meteorblitz.sim.GameMode
import com.happypuppy.meteorblitz.sim.GamePhase
import com.happypuppy.meteorblitz.sim.RaiderKind
import com.happypuppy.meteorblitz.sim.SimEvent
import com.happypuppy.meteorblitz.sim.ToroidalMath
import com.happypuppy.meteorblitz.ui.AppBuildInfo
import com.happypuppy.meteorblitz.ui.AstroHudAndModals
import com.happypuppy.meteorblitz.ui.AstroLayoutMath
import com.happypuppy.meteorblitz.ui.OverlaySubScreen
import com.happypuppy.meteorblitz.ui.SafeAreaInsets
import com.happypuppy.meteorblitz.ui.StartupSplashController
import com.happypuppy.meteorblitz.ui.UiActionListener

class MeteorBlitzGdxGame(
    private val buildInfo: AppBuildInfo = AppBuildInfo(),
    private val onOpenRateApp: () -> Unit = {},
    private val onFirstFrameRendered: () -> Unit = {},
) : ApplicationAdapter(), UiActionListener {

    private lateinit var viewport: ExtendViewport
    private lateinit var batch: SpriteBatch
    private lateinit var shapes: ShapeRenderer
    private lateinit var font: BitmapFont
    private lateinit var sprites: AstroSprites
    private lateinit var starfield: StarfieldRenderer
    private lateinit var renderer: AstroRenderer
    private lateinit var audio: AstroAudioController
    private lateinit var repository: GameRepository
    private lateinit var inputController: AstroInputController
    private lateinit var hudAndModals: AstroHudAndModals

    private val engine = AstroEngine()
    private val splashController = StartupSplashController()
    private val frameEvents = mutableListOf<SimEvent>()

    private var settings = AstroSettings()
    private var firstFrameNotified = false
    private var lastSavedSuperHi = 0
    private var lastSavedClassicHi = 0
    private var lastSavedSector = 1

    @Volatile
    private var rawInsetLeftPx = 0
    @Volatile
    private var rawInsetTopPx = 0
    @Volatile
    private var rawInsetRightPx = 0
    @Volatile
    private var rawInsetBottomPx = 0
    @Volatile
    private var insetsDirty = true
    private var safeInsets = SafeAreaInsets()

    fun updateSafeAreaInsetsPx(left: Int, top: Int, right: Int, bottom: Int) {
        if (left == rawInsetLeftPx && top == rawInsetTopPx && right == rawInsetRightPx && bottom == rawInsetBottomPx) {
            return
        }
        rawInsetLeftPx = left
        rawInsetTopPx = top
        rawInsetRightPx = right
        rawInsetBottomPx = bottom
        insetsDirty = true
    }

    override fun create() {
        Gdx.input.setCatchKey(Input.Keys.BACK, true)

        viewport = ExtendViewport(ToroidalMath.WORLD_W, ToroidalMath.WORLD_H)
        batch = SpriteBatch()
        shapes = ShapeRenderer()
        font = BitmapFont(Gdx.files.internal("fonts/arcade_ui.fnt"))
        sprites = AstroSprites()
        starfield = StarfieldRenderer()
        renderer = AstroRenderer(sprites, starfield, font)
        audio = AstroAudioController()
        repository = GameRepository()
        hudAndModals = AstroHudAndModals(sprites, font, buildInfo)

        val save = repository.load()
        settings = save.settings
        engine.sim.loadSaveData(save)
        engine.refreshHudSnapshot()
        lastSavedSuperHi = save.superBlasterHighScore
        lastSavedClassicHi = save.classicHighScore
        lastSavedSector = save.highestSector

        inputController = AstroInputController(
            viewport = viewport,
            onPauseOrBack = ::handlePauseOrBack,
            onTapWhileOverlay = { wx, wy ->
                val hud = engine.hudSnapshot()
                if (hudAndModals.handleTap(wx, wy, hud, splashController, this)) {
                    audio.playUiClick(settings)
                }
            },
            isHudPauseHit = { wx, wy -> hudAndModals.isPauseHit(wx, wy) },
        )
        inputController.currentScheme = settings.controlScheme
        Gdx.input.inputProcessor = inputController
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width, height, true)
        insetsDirty = true
        refreshSafeAreaInsetsIfDirty()
    }

    private fun refreshSafeAreaInsetsIfDirty() {
        if (!insetsDirty) return
        insetsDirty = false
        safeInsets = AstroLayoutMath.pixelInsetsToWorld(
            leftPx = rawInsetLeftPx,
            topPx = rawInsetTopPx,
            rightPx = rawInsetRightPx,
            bottomPx = rawInsetBottomPx,
            screenW = viewport.screenWidth,
            screenH = viewport.screenHeight,
            worldW = viewport.worldWidth,
            worldH = viewport.worldHeight,
        )
        inputController.safeInsets = safeInsets
        inputController.updateLayoutBounds()
    }

    override fun render() {
        refreshSafeAreaInsetsIfDirty()
        val rawDt = Gdx.graphics.deltaTime
        val reducedMotion = effectiveReducedMotion()

        if (splashController.isActive) {
            splashController.step(rawDt, reducedMotion)
        }

        val hudBefore = engine.hudSnapshot()
        inputController.splashBlocking = splashController.isActive
        inputController.modalOpen = hudAndModals.isModalOpen(hudBefore.phase)
        inputController.currentPhase = hudBefore.phase
        inputController.currentMode = hudBefore.mode
        inputController.currentScheme = settings.controlScheme
        inputController.novaVisible = hudBefore.novaBombs > 0
        inputController.syncKeyboardState()

        if (!splashController.isActive && hudAndModals.subScreen == OverlaySubScreen.NONE) {
            engine.update(rawDt, inputController.simInput)
            engine.drainEvents(frameEvents)
            if (frameEvents.isNotEmpty()) {
                renderer.consumeSimEvents(frameEvents, reducedMotion)
                audio.handleEvents(frameEvents, settings)
                frameEvents.clear()
            }
        }

        val hud = engine.hudSnapshot()
        val fxFrozen = splashController.isActive ||
            hudAndModals.subScreen != OverlaySubScreen.NONE ||
            hud.phase == GamePhase.PAUSED
        if (!fxFrozen) {
            renderer.updateFx(rawDt.coerceIn(0f, 0.05f), engine.sim)
        }
        persistProgressIfChanged(hud.superBlasterHighScore, hud.classicHighScore, hud.highestSector)

        var hasLargeSaucer = false
        var hasSmallSaucer = false
        val raiders = engine.sim.raiders
        for (i in raiders.indices) {
            when (raiders[i].kind) {
                RaiderKind.LARGE_SAUCER -> hasLargeSaucer = true
                RaiderKind.SMALL_SAUCER -> hasSmallSaucer = true
                else -> Unit
            }
        }

        audio.updateLoopsAndMusic(
            splashActive = splashController.isActive,
            phase = hud.phase,
            mode = hud.mode,
            bossActive = hud.bossActive,
            thrusting = engine.sim.ship.thrusting && engine.sim.ship.alive,
            hasLargeSaucer = hasLargeSaucer,
            hasSmallSaucer = hasSmallSaucer,
            settings = settings,
        )

        Gdx.gl.glClearColor(0.043f, 0.063f, 0.125f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        renderer.updateCameraShake(reducedMotion = reducedMotion, frozen = fxFrozen)
        val baseCamX = ToroidalMath.WORLD_W * 0.5f
        val baseCamY = ToroidalMath.WORLD_H * 0.5f
        viewport.camera.position.set(baseCamX + renderer.shakeOffsetX, baseCamY + renderer.shakeOffsetY, 0f)
        viewport.camera.update()

        renderer.renderWorld(
            viewport = viewport,
            batch = batch,
            shapes = shapes,
            sim = engine.sim,
            reducedMotion = reducedMotion,
        )

        // Draw touch controls, HUD, and modal cards un-shaken so controls stay rock-steady and text stays tack-sharp.
        viewport.camera.position.set(baseCamX, baseCamY, 0f)
        viewport.camera.update()
        val showControls = !splashController.isActive &&
            hudAndModals.subScreen == OverlaySubScreen.NONE &&
            (hud.phase == GamePhase.PLAYING || hud.phase == GamePhase.WARP_TUNNEL)
        if (showControls) {
            shapes.projectionMatrix = viewport.camera.combined
            batch.projectionMatrix = viewport.camera.combined
            renderer.renderTouchControls(batch, shapes, inputController, engine.sim)
        }
        hudAndModals.render(
            viewport = viewport,
            batch = batch,
            shapes = shapes,
            hud = hud,
            settings = settings,
            splash = splashController,
            reducedMotion = reducedMotion,
            safeInsets = safeInsets,
        )

        if (!firstFrameNotified) {
            firstFrameNotified = true
            onFirstFrameRendered()
        }
    }

    override fun pause() {
        audio.stopAllLoopsAndPauseMusic()
        inputController.clearAllPointers()
        if (engine.sim.pauseGame()) {
            engine.refreshHudSnapshot()
        }
        saveNow()
    }

    override fun resume() {
        audio.resumeMusicIfNeeded()
    }

    override fun dispose() {
        saveNow()
        audio.dispose()
        sprites.dispose()
        font.dispose()
        batch.dispose()
        shapes.dispose()
    }

    private fun handlePauseOrBack() {
        if (splashController.isActive) {
            splashController.skip()
            return
        }
        if (hudAndModals.subScreen != OverlaySubScreen.NONE) {
            hudAndModals.closeSubScreen()
            audio.playUiClick(settings)
            return
        }
        when (engine.sim.phase) {
            GamePhase.PLAYING, GamePhase.WARP_TUNNEL -> {
                if (engine.sim.pauseGame()) {
                    audio.stopAllLoopsAndPauseMusic()
                    inputController.clearAllPointers()
                    engine.refreshHudSnapshot()
                    audio.playUiClick(settings)
                }
            }
            GamePhase.PAUSED -> {
                if (engine.sim.resumeGame()) {
                    audio.resumeMusicIfNeeded()
                    engine.refreshHudSnapshot()
                    audio.playUiClick(settings)
                }
            }
            else -> Unit
        }
    }

    override fun onSelectMode(mode: GameMode) {
        engine.sim.mode = mode
        engine.refreshHudSnapshot()
    }

    override fun onLaunchMission() {
        inputController.clearAllPointers()
        renderer.clearFx()
        engine.sim.startNewMission(engine.sim.mode)
        engine.refreshHudSnapshot()
    }

    override fun onPauseClicked() {
        if (engine.sim.pauseGame()) {
            audio.stopAllLoopsAndPauseMusic()
            inputController.clearAllPointers()
            engine.refreshHudSnapshot()
        }
    }

    override fun onResumeClicked() {
        if (engine.sim.resumeGame()) {
            audio.resumeMusicIfNeeded()
            engine.refreshHudSnapshot()
        }
    }

    override fun onRestartMission() {
        inputController.clearAllPointers()
        renderer.clearFx()
        engine.sim.startNewMission(engine.sim.mode)
        engine.refreshHudSnapshot()
    }

    override fun onContinueSectorClear() {
        inputController.clearAllPointers()
        renderer.clearFx()
        engine.sim.continueFromSectorClear()
        engine.refreshHudSnapshot()
    }

    override fun onContinueWarpSummary() {
        inputController.clearAllPointers()
        renderer.clearFx()
        engine.sim.continueFromWarpSummary()
        engine.refreshHudSnapshot()
    }

    override fun onReturnToMenu() {
        inputController.clearAllPointers()
        renderer.clearFx()
        engine.sim.returnToMenu()
        engine.refreshHudSnapshot()
    }

    override fun onRateApp() {
        onOpenRateApp()
    }

    override fun onToggleSound() {
        settings = settings.copy(soundEnabled = !settings.soundEnabled)
        saveNow()
    }

    override fun onCycleAudioMode() {
        val next = when (settings.audioMode) {
            AudioMode.AMIGA_16BIT -> AudioMode.ARCADE_HEARTBEAT
            AudioMode.ARCADE_HEARTBEAT -> AudioMode.MUSIC_OFF
            AudioMode.MUSIC_OFF -> AudioMode.AMIGA_16BIT
        }
        settings = settings.copy(audioMode = next)
        saveNow()
    }

    override fun onToggleHaptics() {
        settings = settings.copy(hapticsEnabled = !settings.hapticsEnabled)
        saveNow()
    }

    override fun onToggleControlScheme() {
        val next = if (settings.controlScheme == ControlScheme.TWIN_THRUST) {
            ControlScheme.CLASSIC_BUTTONS
        } else {
            ControlScheme.TWIN_THRUST
        }
        settings = settings.copy(controlScheme = next)
        inputController.currentScheme = next
        saveNow()
    }

    override fun onToggleAutoFire() {
        settings = settings.copy(autoFireEnabled = !settings.autoFireEnabled)
        engine.sim.autoFireEnabled = settings.autoFireEnabled
        saveNow()
    }

    override fun onToggleReducedMotion() {
        settings = settings.copy(reducedMotion = !settings.reducedMotion)
        saveNow()
    }

    override fun onConfirmResetScores() {
        engine.sim.resetHighScores()
        engine.refreshHudSnapshot()
        lastSavedSuperHi = 0
        lastSavedClassicHi = 0
        lastSavedSector = 1
        saveNow()
    }

    private fun effectiveReducedMotion(): Boolean =
        settings.reducedMotion || buildInfo.systemReducedMotionProvider()

    private fun persistProgressIfChanged(superHi: Int, classicHi: Int, sector: Int) {
        if (superHi != lastSavedSuperHi || classicHi != lastSavedClassicHi || sector != lastSavedSector) {
            lastSavedSuperHi = superHi
            lastSavedClassicHi = classicHi
            lastSavedSector = sector
            saveNow()
        }
    }

    private fun saveNow() {
        repository.save(engine.sim.exportSaveData(settings))
    }
}
