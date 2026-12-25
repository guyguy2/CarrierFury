package com.happypuppy.carrierfury

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.happypuppy.carrierfury.audio.SortieAudioController
import com.happypuppy.carrierfury.data.GameRepository
import com.happypuppy.carrierfury.input.SortieInputController
import com.happypuppy.carrierfury.render.SortieRenderer
import com.happypuppy.carrierfury.render.SortieSprites
import com.happypuppy.carrierfury.sim.GameEvent
import com.happypuppy.carrierfury.sim.GamePhase
import com.happypuppy.carrierfury.sim.SortieEngine
import com.happypuppy.carrierfury.sim.SortieSimulation
import com.happypuppy.carrierfury.sim.WorldConstants
import com.happypuppy.carrierfury.ui.ActiveSheet
import com.happypuppy.carrierfury.ui.AppBuildInfo
import com.happypuppy.carrierfury.ui.SafeInsetsPx
import com.happypuppy.carrierfury.ui.SortieHudAndModals
import com.happypuppy.carrierfury.ui.StartupSplashController
import kotlin.math.sin

/**
 * Thin libGDX ApplicationAdapter coordinating ExtendViewport(960, 540),
 * fixed-timestep simulation, world & HUD renderers, audio, input, and lifecycle.
 */
class CarrierFuryGdxGame(
    private val buildInfo: AppBuildInfo,
    private val onRateApp: () -> Unit = {},
    private val onFirstFrameRendered: () -> Unit = {},
    private val safeInsetsPxProvider: () -> SafeInsetsPx = { SafeInsetsPx.ZERO },
) : ApplicationAdapter() {

    private lateinit var worldCam: OrthographicCamera
    private lateinit var worldViewport: ExtendViewport
    private lateinit var uiCam: OrthographicCamera
    private lateinit var uiViewport: ExtendViewport

    private lateinit var batch: SpriteBatch
    private lateinit var shapes: ShapeRenderer

    private lateinit var repository: GameRepository
    private lateinit var sprites: SortieSprites
    private lateinit var renderer: SortieRenderer
    private lateinit var audio: SortieAudioController
    private lateinit var engine: SortieEngine
    private lateinit var hudAndModals: SortieHudAndModals
    private lateinit var inputController: SortieInputController

    private val splashController = StartupSplashController()
    private val frameEvents = ArrayList<GameEvent>(16)

    private var firstFrameNotified = false
    private var shakeTime = 0f

    private var lastScreenWidthPx = 0
    private var lastScreenHeightPx = 0
    private var lastInsetLeftPx = -1
    private var lastInsetRightPx = -1
    private var lastInsetTopPx = -1
    private var lastInsetBottomPx = -1

    override fun create() {
        worldCam = OrthographicCamera()
        worldViewport = ExtendViewport(WorldConstants.VIRTUAL_W, WorldConstants.VIRTUAL_H, worldCam)
        uiCam = OrthographicCamera()
        uiViewport = ExtendViewport(WorldConstants.VIRTUAL_W, WorldConstants.VIRTUAL_H, uiCam)

        batch = SpriteBatch()
        shapes = ShapeRenderer()

        repository = GameRepository()
        val initialProgress = repository.loadProgress()

        sprites = SortieSprites()
        renderer = SortieRenderer(sprites)
        audio = SortieAudioController()

        val sim = SortieSimulation(initialProgress = initialProgress)
        engine = SortieEngine(sim)

        hudAndModals = SortieHudAndModals(
            sprites = sprites,
            buildInfo = buildInfo,
            simProvider = { engine.simulation },
            onStartCampaign = { mode ->
                renderer.resetPools()
                audio.resetTrauma()
                engine.simulation.startNewCampaign(mode, startMissionIndex = 0)
                engine.snapCameraToPlayer(worldViewport.worldWidth)
            },
            onLaunchFromHangar = { ord ->
                audio.resetTrauma()
                engine.simulation.launchFromHangar(ord)
                engine.snapCameraToPlayer(worldViewport.worldWidth)
            },
            onPauseGame = {
                engine.simulation.pauseGame()
                audio.resetTrauma()
                audio.stopAllLoopsAndMusic()
            },
            onResumeGame = {
                engine.simulation.resumeGame()
            },
            onRestartMission = {
                renderer.resetPools()
                audio.resetTrauma()
                engine.simulation.restartCurrentCampaign()
                engine.snapCameraToPlayer(worldViewport.worldWidth)
            },
            onAdvanceMission = {
                renderer.resetPools()
                audio.resetTrauma()
                engine.simulation.advanceToNextMission()
                engine.snapCameraToPlayer(worldViewport.worldWidth)
            },
            onReturnToTitle = {
                renderer.resetPools()
                audio.resetTrauma()
                audio.stopAllLoopsAndMusic()
                engine.simulation.returnToReady()
            },
            onUpdateSettings = { newSettings ->
                val updated = repository.saveSettings(engine.simulation.progress, newSettings)
                engine.simulation.progress = updated
            },
            onResetHighScores = {
                val updated = repository.resetScores(engine.simulation.progress)
                engine.simulation.progress = updated
            },
            onSkipSplash = {
                splashController.skip()
                engine.simulation.completeIntro()
            },
            onUiClick = {
                audio.playUiClick(engine.simulation.progress.settings)
            },
            onRateApp = onRateApp,
        )
        hudAndModals.pendingFlightMode = initialProgress.settings.defaultFlightMode

        inputController = SortieInputController(
            uiViewport = uiViewport,
            hudAndModals = hudAndModals,
            onPauseToggle = {
                val s = engine.simulation
                when (s.phase) {
                    GamePhase.PLAYING -> {
                        s.pauseGame()
                        audio.resetTrauma()
                        audio.stopAllLoopsAndMusic()
                    }
                    GamePhase.PAUSED -> if (hudAndModals.activeSheet == ActiveSheet.NONE) {
                        s.resumeGame()
                    } else {
                        hudAndModals.closeSheet()
                    }
                    else -> Unit
                }
            },
            onQuickBack = {
                val s = engine.simulation
                when {
                    hudAndModals.activeSheet != ActiveSheet.NONE -> hudAndModals.closeSheet()
                    s.phase == GamePhase.PLAYING -> {
                        s.pauseGame()
                        audio.resetTrauma()
                        audio.stopAllLoopsAndMusic()
                    }
                    s.phase == GamePhase.PAUSED -> s.resumeGame()
                    else -> Unit
                }
            },
        )

        Gdx.input.inputProcessor = inputController
        Gdx.input.setCatchKey(Input.Keys.BACK, true)
    }

    override fun resize(width: Int, height: Int) {
        lastScreenWidthPx = width
        lastScreenHeightPx = height
        worldViewport.update(width, height, false)
        uiViewport.update(width, height, true)
        applyResponsiveLayout(force = true)
        engine.snapCameraToPlayer(worldViewport.worldWidth)
    }

    private fun applyResponsiveLayout(force: Boolean) {
        val raw = safeInsetsPxProvider()
        if (!force &&
            raw.left == lastInsetLeftPx &&
            raw.right == lastInsetRightPx &&
            raw.top == lastInsetTopPx &&
            raw.bottom == lastInsetBottomPx
        ) {
            return
        }
        lastInsetLeftPx = raw.left
        lastInsetRightPx = raw.right
        lastInsetTopPx = raw.top
        lastInsetBottomPx = raw.bottom

        val safeWorld = raw.toWorldUnits(
            screenWidthPx = lastScreenWidthPx,
            screenHeightPx = lastScreenHeightPx,
            worldW = uiViewport.worldWidth,
            worldH = uiViewport.worldHeight,
        )
        hudAndModals.updateLayout(uiViewport.worldWidth, uiViewport.worldHeight, safeWorld)
        inputController.updateLayout(uiViewport.worldWidth, safeWorld)
    }

    override fun render() {
        applyResponsiveLayout(force = false)

        val rawDt = Gdx.graphics.deltaTime.coerceIn(0f, 0.05f)
        val sim = engine.simulation
        val settings = sim.progress.settings
        val reducedMotion = settings.reducedMotion || buildInfo.systemReducedMotionProvider()

        if (sim.phase == GamePhase.INTRO) {
            splashController.step(rawDt, reducedMotion)
            if (!splashController.isActive) {
                sim.completeIntro()
            }
        }

        val prevPhase = sim.phase
        val input = inputController.buildFrameInput(sim.phase)
        engine.update(
            rawDt = rawDt,
            input = input,
            invertPitch = settings.invertPitch,
            viewportWorldWidth = worldViewport.worldWidth,
        )

        if (sim.phase != prevPhase && (sim.phase == GamePhase.MISSION_COMPLETE || sim.phase == GamePhase.GAME_OVER)) {
            repository.saveProgress(sim.progress)
        }

        frameEvents.clear()
        engine.drainEvents(frameEvents)
        renderer.consumeEvents(frameEvents)
        if (sim.phase != GamePhase.PAUSED) {
            renderer.stepVisuals(rawDt, sim)
        }
        hudAndModals.stepAnimation(rawDt)

        val engineRunning = sim.player.fuel > 0f && !sim.player.engineSeized
        val speedRatio = (sim.player.speed / 310f).coerceIn(0f, 1f)
        audio.handleEvents(frameEvents, settings, reducedMotion)
        audio.stepJuice(
            dt = rawDt,
            phase = sim.phase,
            throttle = sim.player.throttle,
            speedRatio = speedRatio,
            engineRunning = engineRunning,
            settings = settings,
            effectiveReducedMotion = reducedMotion,
        )

        val hud = engine.currentHud()

        // Screen shake offset (frozen/zeroed while paused or showing any non-PLAYING modal)
        if (sim.phase == GamePhase.PLAYING) {
            shakeTime += rawDt * 42f
        }
        val shakeMag = if (reducedMotion || sim.phase != GamePhase.PLAYING) 0f else audio.trauma * audio.trauma * 9f
        val shakeX = if (shakeMag > 0.01f) sin(shakeTime.toDouble()).toFloat() * shakeMag else 0f
        val shakeY = if (shakeMag > 0.01f) sin((shakeTime * 1.37f).toDouble()).toFloat() * shakeMag else 0f

        Gdx.gl.glClearColor(0.043f, 0.063f, 0.125f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        // 1. World space pass
        val worldW = worldViewport.worldWidth
        val worldH = worldViewport.worldHeight
        worldCam.position.set(engine.cameraCenterX + shakeX, worldH * 0.5f + shakeY, 0f)
        worldCam.update()
        batch.projectionMatrix = worldCam.combined
        shapes.projectionMatrix = worldCam.combined

        val camLeftX = engine.cameraCenterX - worldW * 0.5f
        renderer.renderWorld(
            batch = batch,
            shapes = shapes,
            sim = sim,
            hud = hud,
            camLeftX = camLeftX,
            worldW = worldW,
            worldH = worldH,
            reducedMotion = reducedMotion,
        )

        // 2. UI / Touch controls / HUD / Modal overlay pass
        uiCam.position.set(uiViewport.worldWidth * 0.5f, uiViewport.worldHeight * 0.5f, 0f)
        uiCam.update()
        batch.projectionMatrix = uiCam.combined
        shapes.projectionMatrix = uiCam.combined

        inputController.renderControls(shapes, batch, sprites.font, hud)
        hudAndModals.renderHudAndOverlays(
            batch = batch,
            shapes = shapes,
            hud = hud,
            splash = splashController,
            progress = sim.progress,
            reducedMotion = reducedMotion,
        )

        if (!firstFrameNotified) {
            firstFrameNotified = true
            onFirstFrameRendered()
        }
    }

    override fun pause() {
        inputController.clearActivePointers()
        engine.simulation.pauseGame()
        audio.resetTrauma()
        audio.stopAllLoopsAndMusic()
        repository.saveProgress(engine.simulation.progress)
    }

    override fun dispose() {
        repository.saveProgress(engine.simulation.progress)
        audio.dispose()
        sprites.dispose()
        batch.dispose()
        shapes.dispose()
    }
}
