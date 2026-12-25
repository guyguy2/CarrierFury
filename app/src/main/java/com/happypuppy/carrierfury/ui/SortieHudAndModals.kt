package com.happypuppy.carrierfury.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.carrierfury.render.SortieSprites
import com.happypuppy.carrierfury.sim.FlightMode
import com.happypuppy.carrierfury.sim.GamePhase
import com.happypuppy.carrierfury.sim.HudSnapshot
import com.happypuppy.carrierfury.sim.MusicMode
import com.happypuppy.carrierfury.sim.OrdnanceType
import com.happypuppy.carrierfury.sim.PersistedProgress
import com.happypuppy.carrierfury.sim.SettingsData
import com.happypuppy.carrierfury.sim.SortieSimulation
import com.happypuppy.carrierfury.sim.WorldConstants

data class AppBuildInfo(
    val versionName: String,
    val versionCode: Long,
    val systemReducedMotion: Boolean = false,
    val systemReducedMotionProvider: () -> Boolean = { systemReducedMotion },
)

enum class ActiveSheet {
    NONE,
    FLIGHT_BRIEF,
    SETTINGS,
    ABOUT,
    CONFIRM_RESET_SCORES,
}

/**
 * HappyPuppyApps Option A dark-first Top HUD with integrated Tactical Horizontal Radar Strip,
 * plus Title (ARCADE ASSIST vs CLASSIC AMIGA), Hangar Ordnance Deck, Pause,
 * Rank Promotion, Game Over, Settings, and About modals.
 */
class SortieHudAndModals(
    private val sprites: SortieSprites,
    private val buildInfo: AppBuildInfo,
    private val simProvider: () -> SortieSimulation,
    private val onStartCampaign: (FlightMode) -> Unit,
    private val onLaunchFromHangar: (OrdnanceType) -> Unit,
    private val onPauseGame: () -> Unit,
    private val onResumeGame: () -> Unit,
    private val onRestartMission: () -> Unit,
    private val onAdvanceMission: () -> Unit,
    private val onReturnToTitle: () -> Unit,
    private val onUpdateSettings: (SettingsData) -> Unit,
    private val onResetHighScores: () -> Unit,
    private val onSkipSplash: () -> Unit,
    private val onUiClick: () -> Unit,
    private val onRateApp: () -> Unit = {},
) {
    var activeSheet: ActiveSheet = ActiveSheet.NONE
        private set

    var pendingFlightMode: FlightMode = FlightMode.ARCADE_ASSIST
    var selectedOrdnance: OrdnanceType = OrdnanceType.BOMBS

    private val uiLayout = CarrierUiLayout()
    private val layout = GlyphLayout()
    private val scratchColor = Color()
    private val percentLabels = Array(101) { "$it%" }
    private var uiTime = 0f

    // Zero-GC cached HUD strings (rebuilt only on value changes, ASCII locale-independent)
    private var cachedScore: Int = -1
    private var cachedScoreText: String = "000000"
    private val scoreDigits = CharArray(6)
    private var cachedRank: com.happypuppy.carrierfury.sim.NavalRank? = null
    private var cachedTour: Int = -1
    private var cachedRankTag: String = ""
    private var cachedCarrierUnderAttack: Boolean = false
    private var cachedCarrierHull: Int = -1
    private var cachedFlightMode: FlightMode? = null
    private var cachedCarrierLabel: String = ""

    fun updateLayout(
        viewportWorldWidth: Float,
        viewportWorldHeight: Float = WorldConstants.VIRTUAL_H,
        safeInsets: SafeAreaInsets = SafeAreaInsets.ZERO,
    ) {
        uiLayout.recompute(viewportWorldWidth, viewportWorldHeight, safeInsets)
    }

    private fun formatScoreSixDigits(score: Int): String {
        val clamped = score.coerceAtLeast(0)
        if (clamped == cachedScore) return cachedScoreText
        cachedScore = clamped
        if (clamped >= 1_000_000) {
            cachedScoreText = clamped.toString()
            return cachedScoreText
        }
        var n = clamped
        for (i in 5 downTo 0) {
            scoreDigits[i] = ('0'.code + (n % 10)).toChar()
            n /= 10
        }
        cachedScoreText = String(scoreDigits)
        return cachedScoreText
    }

    private fun formatRankTag(rank: com.happypuppy.carrierfury.sim.NavalRank, tour: Int): String {
        if (rank == cachedRank && tour == cachedTour) return cachedRankTag
        cachedRank = rank
        cachedTour = tour
        cachedRankTag = if (tour > 1) "${rank.shortTitle} T$tour" else rank.shortTitle
        return cachedRankTag
    }

    private fun formatCarrierLabel(underAttack: Boolean, hullPercent: Int, mode: FlightMode): String {
        if (underAttack == cachedCarrierUnderAttack && hullPercent == cachedCarrierHull && mode == cachedFlightMode) {
            return cachedCarrierLabel
        }
        cachedCarrierUnderAttack = underAttack
        cachedCarrierHull = hullPercent
        cachedFlightMode = mode
        cachedCarrierLabel = if (underAttack) {
            "CV-9 UNDER ATTACK!"
        } else {
            "CV-9 $hullPercent% | ${mode.shortTag}"
        }
        return cachedCarrierLabel
    }

    fun openSettings() {
        activeSheet = ActiveSheet.SETTINGS
    }

    fun closeSheet() {
        activeSheet = ActiveSheet.NONE
    }

    fun isOverlayBlocking(): Boolean =
        activeSheet != ActiveSheet.NONE || simProvider().phase != GamePhase.PLAYING

    fun stepAnimation(dt: Float) {
        uiTime += dt
    }

    fun handleHudTap(wx: Float, wy: Float): Boolean {
        val sim = simProvider()
        if (sim.phase == GamePhase.PLAYING && uiLayout.pauseBtnHitRect.contains(wx, wy)) {
            onUiClick()
            onPauseGame()
            return true
        }
        return false
    }

    fun handleOverlayTap(wx: Float, wy: Float) {
        val sim = simProvider()
        if (sim.phase == GamePhase.INTRO) {
            onUiClick()
            onSkipSplash()
            return
        }

        when (activeSheet) {
            ActiveSheet.FLIGHT_BRIEF -> {
                if (uiLayout.briefHeaderCloseHitRect.contains(wx, wy) ||
                    uiLayout.briefCloseRect.contains(wx, wy) ||
                    !uiLayout.briefCard.contains(wx, wy)
                ) {
                    onUiClick()
                    activeSheet = ActiveSheet.NONE
                }
                return
            }

            ActiveSheet.ABOUT -> {
                if (uiLayout.aboutRateRect.contains(wx, wy)) {
                    onUiClick()
                    onRateApp()
                } else if (uiLayout.aboutHeaderCloseHitRect.contains(wx, wy) ||
                    uiLayout.aboutCloseRect.contains(wx, wy) ||
                    !uiLayout.aboutCard.contains(wx, wy)
                ) {
                    onUiClick()
                    activeSheet = ActiveSheet.NONE
                }
                return
            }

            ActiveSheet.CONFIRM_RESET_SCORES -> {
                if (uiLayout.confirmCancelRect.contains(wx, wy)) {
                    onUiClick()
                    activeSheet = ActiveSheet.SETTINGS
                } else if (uiLayout.confirmResetRect.contains(wx, wy)) {
                    onUiClick()
                    onResetHighScores()
                    activeSheet = ActiveSheet.SETTINGS
                }
                return
            }

            ActiveSheet.SETTINGS -> {
                val cur = sim.progress.settings
                when {
                    uiLayout.setSfxHitRect.contains(wx, wy) -> {
                        onUiClick()
                        onUpdateSettings(cur.copy(soundEnabled = !cur.soundEnabled))
                    }
                    uiLayout.setMusicHitRect.contains(wx, wy) -> {
                        onUiClick()
                        val modes = MusicMode.entries
                        val next = modes[(cur.musicMode.ordinal + 1) % modes.size]
                        onUpdateSettings(cur.copy(musicMode = next))
                    }
                    uiLayout.setHapticsHitRect.contains(wx, wy) -> {
                        onUiClick()
                        onUpdateSettings(cur.copy(hapticsEnabled = !cur.hapticsEnabled))
                    }
                    uiLayout.setDefaultModeHitRect.contains(wx, wy) -> {
                        onUiClick()
                        val nextMode = if (cur.defaultFlightMode == FlightMode.ARCADE_ASSIST) {
                            FlightMode.CLASSIC_AMIGA
                        } else {
                            FlightMode.ARCADE_ASSIST
                        }
                        pendingFlightMode = nextMode
                        onUpdateSettings(cur.copy(defaultFlightMode = nextMode))
                    }
                    uiLayout.setInvertPitchHitRect.contains(wx, wy) -> {
                        onUiClick()
                        onUpdateSettings(cur.copy(invertPitch = !cur.invertPitch))
                    }
                    uiLayout.setReducedMotionHitRect.contains(wx, wy) -> {
                        onUiClick()
                        onUpdateSettings(cur.copy(reducedMotion = !cur.reducedMotion))
                    }
                    uiLayout.setResetScoresHitRect.contains(wx, wy) -> {
                        onUiClick()
                        activeSheet = ActiveSheet.CONFIRM_RESET_SCORES
                    }
                    uiLayout.setAboutHitRect.contains(wx, wy) -> {
                        onUiClick()
                        activeSheet = ActiveSheet.ABOUT
                    }
                    uiLayout.setHeaderCloseHitRect.contains(wx, wy) ||
                        uiLayout.setCloseHitRect.contains(wx, wy) -> {
                        onUiClick()
                        activeSheet = ActiveSheet.NONE
                    }
                }
                return
            }

            ActiveSheet.NONE -> Unit
        }

        when (sim.phase) {
            GamePhase.READY -> when {
                uiLayout.arcadeCardRect.contains(wx, wy) -> {
                    onUiClick()
                    pendingFlightMode = FlightMode.ARCADE_ASSIST
                }
                uiLayout.classicCardRect.contains(wx, wy) -> {
                    onUiClick()
                    pendingFlightMode = FlightMode.CLASSIC_AMIGA
                }
                uiLayout.launchBtnHitRect.contains(wx, wy) -> {
                    onUiClick()
                    onStartCampaign(pendingFlightMode)
                }
                uiLayout.briefBtnHitRect.contains(wx, wy) -> {
                    onUiClick()
                    activeSheet = ActiveSheet.FLIGHT_BRIEF
                }
                uiLayout.settingsBtnHitRect.contains(wx, wy) -> {
                    onUiClick()
                    activeSheet = ActiveSheet.SETTINGS
                }
            }

            GamePhase.HANGAR -> when {
                uiLayout.bombCardRect.contains(wx, wy) -> {
                    onUiClick()
                    selectedOrdnance = OrdnanceType.BOMBS
                }
                uiLayout.rocketCardRect.contains(wx, wy) -> {
                    onUiClick()
                    selectedOrdnance = OrdnanceType.ROCKETS
                }
                uiLayout.torpedoCardRect.contains(wx, wy) -> {
                    onUiClick()
                    selectedOrdnance = OrdnanceType.TORPEDO
                }
                uiLayout.takeoffBtnRect.contains(wx, wy) -> {
                    onUiClick()
                    onLaunchFromHangar(selectedOrdnance)
                }
            }

            GamePhase.PAUSED -> when {
                uiLayout.pauseResumeHitRect.contains(wx, wy) -> {
                    onUiClick()
                    onResumeGame()
                }
                uiLayout.pauseRestartHitRect.contains(wx, wy) -> {
                    onUiClick()
                    onRestartMission()
                }
                uiLayout.pauseSettingsHitRect.contains(wx, wy) -> {
                    onUiClick()
                    activeSheet = ActiveSheet.SETTINGS
                }
                uiLayout.pauseMenuHitRect.contains(wx, wy) -> {
                    onUiClick()
                    onReturnToTitle()
                }
            }

            GamePhase.MISSION_COMPLETE -> when {
                uiLayout.missionNextHitRect.contains(wx, wy) -> {
                    onUiClick()
                    onAdvanceMission()
                }
                uiLayout.missionMenuHitRect.contains(wx, wy) -> {
                    onUiClick()
                    onReturnToTitle()
                }
            }

            GamePhase.GAME_OVER -> when {
                uiLayout.gameOverPlayAgainHitRect.contains(wx, wy) -> {
                    onUiClick()
                    onStartCampaign(sim.flightMode)
                }
                uiLayout.gameOverMenuHitRect.contains(wx, wy) -> {
                    onUiClick()
                    onReturnToTitle()
                }
            }

            else -> Unit
        }
    }

    fun renderHudAndOverlays(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        hud: HudSnapshot,
        splash: StartupSplashController,
        progress: PersistedProgress,
        reducedMotion: Boolean = false,
    ) {
        val sim = simProvider()

        if (sim.phase != GamePhase.INTRO && sim.phase != GamePhase.READY) {
            renderTopHudBar(batch, shapes, sim, hud, reducedMotion)
        }

        when (activeSheet) {
            ActiveSheet.FLIGHT_BRIEF -> {
                renderFlightBriefSheet(batch, shapes)
                return
            }
            ActiveSheet.ABOUT -> {
                renderAboutSheet(batch, shapes)
                return
            }
            ActiveSheet.CONFIRM_RESET_SCORES -> {
                renderConfirmResetSheet(batch, shapes)
                return
            }
            ActiveSheet.SETTINGS -> {
                renderSettingsSheet(batch, shapes, progress.settings)
                return
            }
            ActiveSheet.NONE -> Unit
        }

        when {
            sim.phase == GamePhase.READY || (sim.phase == GamePhase.INTRO && splash.isRevealingUnderlying) ->
                renderTitleOverlay(batch, shapes, progress)
            sim.phase == GamePhase.HANGAR -> renderHangarOverlay(batch, shapes, sim, hud)
            sim.phase == GamePhase.PAUSED -> renderPauseOverlay(batch, shapes, hud)
            sim.phase == GamePhase.MISSION_COMPLETE -> renderMissionCompleteOverlay(batch, shapes, hud)
            sim.phase == GamePhase.GAME_OVER -> renderGameOverOverlay(batch, shapes, hud)
        }

        if (sim.phase == GamePhase.INTRO && splash.isActive) {
            renderIntroSplash(batch, shapes, splash)
        }
    }

    private fun renderTopHudBar(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        sim: SortieSimulation,
        hud: HudSnapshot,
        reducedMotion: Boolean,
    ) {
        val worldW = uiLayout.worldW
        val worldH = uiLayout.worldH
        val barY = uiLayout.hudBottomY
        val barH = worldH - barY
        val radar = uiLayout.hudRadarRect
        val fuelBar = uiLayout.hudFuelBarRect
        val fuelAlert = uiLayout.hudFuelAlertRect
        val oilBar = uiLayout.hudOilBarRect
        val pauseBtn = uiLayout.pauseBtnRect

        val lowFuelBlink = hud.lowFuelAlert && (reducedMotion || ((uiTime * 6f).toInt() and 1) == 0)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SURFACE_HUD
        shapes.rect(0f, barY, worldW, barH)
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.rect(0f, barY, worldW, 2f)

        // Fuel & Oil segmented bars (left side, clear of center radar strip)
        if (hud.lowFuelAlert) {
            shapes.color = if (hud.fuelPercent <= 10 || lowFuelBlink) {
                GameUiPalette.ACCENT_DANGER
            } else {
                GameUiPalette.ACCENT_WARN
            }
            shapes.rect(fuelAlert.x, fuelAlert.y, fuelAlert.w, fuelAlert.h)
        }
        drawMeterBar(shapes, fuelBar.x, fuelBar.y, fuelBar.w, fuelBar.h, hud.fuelPercent / 100f, GameUiPalette.ACCENT_PRIMARY)
        drawMeterBar(shapes, oilBar.x, oilBar.y, oilBar.w, oilBar.h, hud.oilPercent / 100f, GameUiPalette.ACCENT_SUCCESS)

        // Tactical Horizontal Radar Strip (center)
        shapes.color = GameUiPalette.BG_CANVAS
        shapes.rect(radar.x, radar.y, radar.w, radar.h)
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.rect(radar.x, radar.y, radar.w, 1.5f)
        shapes.rect(radar.x, radar.top - 1.5f, radar.w, 1.5f)

        val ww = sim.mission.worldWidth.coerceAtLeast(1f)
        // Carrier marker (cyan; flashes danger under attack or amber beacon on low fuel)
        val carrierRx = radar.x + (WorldConstants.CARRIER_CENTER_X / ww) * radar.w
        shapes.color = when {
            hud.carrierUnderAttack && (reducedMotion || ((uiTime * 8f).toInt() and 1) == 0) -> GameUiPalette.ACCENT_DANGER
            hud.lowFuelAlert && lowFuelBlink -> GameUiPalette.ACCENT_WARN
            else -> GameUiPalette.ACCENT_PRIMARY
        }
        val carrierBeaconH = if (hud.lowFuelAlert && !hud.carrierUnderAttack) 10f else 7f
        shapes.rect(carrierRx - 5f, radar.y + 4f, 10f, carrierBeaconH)

        // Islands (amber intact / emerald cleared)
        val islands = sim.islands
        for (i in 0 until islands.size) {
            val isl = islands[i]
            val ix0 = radar.x + (isl.startX / ww) * radar.w
            val iw = (((isl.endX - isl.startX) / ww) * radar.w).coerceAtLeast(5f)
            shapes.color = if (isl.cleared) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.ACCENT_WARN
            shapes.rect(ix0, radar.y + 4f, iw, 6f)
        }

        // Ships (red pips)
        val ships = sim.ships
        for (i in 0 until ships.size) {
            val ship = ships[i]
            if (ship.sunk) continue
            val sx = radar.x + (ship.x / ww) * radar.w
            shapes.color = GameUiPalette.ACCENT_DANGER
            shapes.rect(sx - 3f, radar.y + 4f, 6f, 5f)
        }

        // Enemy aircraft / Kate raiders
        val enemyPlanes = sim.enemyPlanes
        for (i in 0 until enemyPlanes.size) {
            val ep = enemyPlanes[i]
            if (!ep.alive) continue
            val ex = radar.x + (ep.x / ww) * radar.w
            val ey = radar.y + 12f + (ep.y / WorldConstants.VIRTUAL_H).coerceIn(0f, 1f) * 10f
            shapes.color = GameUiPalette.ACCENT_DANGER
            shapes.circle(ex, ey, if (ep.kind == com.happypuppy.carrierfury.sim.EnemyPlaneKind.KATE_TORPEDO_BOMBER) 3.5f else 2.2f, 8)
        }

        // Player Hellhawk (crisp white pip)
        val px = radar.x + (sim.player.x / ww) * radar.w
        val py = radar.y + 11f + (sim.player.y / WorldConstants.VIRTUAL_H).coerceIn(0f, 1f) * 11f
        shapes.color = GameUiPalette.TEXT_PRIMARY
        shapes.circle(px, py, 3.2f, 8)

        // Hellhawk life icons (right of radar)
        val livesStartX = uiLayout.hudLivesStartX
        val ly = uiLayout.hudLivesY
        for (i in 0 until hud.lives.coerceAtMost(WorldConstants.MAX_LIVES)) {
            val lx = livesStartX + i * 20f
            shapes.color = GameUiPalette.ACCENT_PRIMARY
            shapes.triangle(lx, ly - 4f, lx + 14f, ly, lx, ly + 4f)
        }

        // Pause button (>= 64u hit target) with crisp two-bar pause glyph
        GameUiPrimitives.drawButtonFilled(shapes, pauseBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        ControlIcons.drawPauseIcon(
            shapes = shapes,
            cx = pauseBtn.centerX,
            cy = pauseBtn.centerY,
            color = GameUiPalette.TEXT_PRIMARY,
            scale = 1.0f,
        )
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawLeftText(
            batch, sprites.font, layout,
            formatScoreSixDigits(hud.score),
            uiLayout.hudScoreX, uiLayout.hudTopRowY,
            CarrierTypography.HUD_SCORE, GameUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, sprites.font, layout,
            formatRankTag(hud.rank, hud.tour),
            uiLayout.hudScoreX, uiLayout.hudBottomRowY,
            CarrierTypography.HUD_RANK, GameUiPalette.ACCENT_PRIMARY,
        )

        val fuelLabelCol = when {
            hud.lowFuelAlert && (hud.fuelPercent <= 10 || lowFuelBlink) -> GameUiPalette.ACCENT_DANGER
            hud.lowFuelAlert -> GameUiPalette.ACCENT_WARN
            else -> GameUiPalette.TEXT_SECONDARY
        }
        val fuelPctCol = when {
            hud.fuelPercent <= 12 -> GameUiPalette.ACCENT_DANGER
            hud.fuelPercent <= 25 -> GameUiPalette.ACCENT_WARN
            else -> GameUiPalette.TEXT_PRIMARY
        }
        val oilPctCol = when {
            hud.oilPercent <= 15 -> GameUiPalette.ACCENT_DANGER
            hud.oilPercent <= 35 -> GameUiPalette.ACCENT_WARN
            else -> GameUiPalette.TEXT_SECONDARY
        }
        GameUiPrimitives.drawLeftText(
            batch, sprites.font, layout, "FUEL",
            uiLayout.hudMeterLabelX, uiLayout.hudTopRowY,
            CarrierTypography.HUD_METER_LABEL, fuelLabelCol,
        )
        GameUiPrimitives.drawLeftText(
            batch, sprites.font, layout, "OIL",
            uiLayout.hudMeterLabelX, uiLayout.hudBottomRowY,
            CarrierTypography.HUD_METER_LABEL, GameUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, sprites.font, layout, percentLabels[hud.fuelPercent.coerceIn(0, 100)],
            uiLayout.hudMeterPercentX, uiLayout.hudTopRowY,
            CarrierTypography.HUD_METER_PERCENT, fuelPctCol,
        )
        GameUiPrimitives.drawLeftText(
            batch, sprites.font, layout, percentLabels[hud.oilPercent.coerceIn(0, 100)],
            uiLayout.hudMeterPercentX, uiLayout.hudBottomRowY,
            CarrierTypography.HUD_METER_PERCENT, oilPctCol,
        )

        val carrierCol = if (hud.carrierUnderAttack) GameUiPalette.ACCENT_DANGER else GameUiPalette.TEXT_SECONDARY
        GameUiPrimitives.drawCenteredText(
            batch, sprites.font, layout, formatCarrierLabel(hud.carrierUnderAttack, hud.carrierHullPercent, hud.flightMode),
            radar.centerX, uiLayout.hudCarrierStatusY,
            CarrierTypography.HUD_CARRIER_STATUS, carrierCol,
        )
        batch.end()
    }

    private fun drawMeterBar(shapes: ShapeRenderer, x: Float, y: Float, w: Float, h: Float, ratio: Float, normalCol: Color) {
        val clamped = ratio.coerceIn(0f, 1f)
        shapes.color = GameUiPalette.BG_CANVAS
        shapes.rect(x, y, w, h)
        shapes.color = when {
            clamped <= 0.12f -> GameUiPalette.ACCENT_DANGER
            clamped <= 0.25f -> GameUiPalette.ACCENT_WARN
            else -> normalCol
        }
        shapes.rect(x + 1f, y + 1f, (w - 2f) * clamped, h - 2f)
    }

    private fun renderTitleOverlay(batch: SpriteBatch, shapes: ShapeRenderer, progress: PersistedProgress) {
        val card = uiLayout.titleCard
        val arcadeCard = uiLayout.arcadeCardRect
        val classicCard = uiLayout.classicCardRect
        val launchBtn = uiLayout.launchBtnRect
        val briefBtn = uiLayout.briefBtnRect
        val settingsBtn = uiLayout.settingsBtnRect

        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, uiLayout.worldW, uiLayout.worldH, card, GameUiPalette.ACCENT_PRIMARY)

        val briefIconSize = 18f
        val briefIconGap = 8f
        val briefLeft = briefBtn.x + (briefBtn.w - (briefIconSize + briefIconGap + measureTextWidth("FLIGHT BRIEF", CarrierTypography.SECONDARY_BTN))) * 0.5f
        val settingsLeft = settingsBtn.x + (settingsBtn.w - (briefIconSize + briefIconGap + measureTextWidth("SETTINGS", CarrierTypography.SECONDARY_BTN))) * 0.5f

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        val arcSelected = pendingFlightMode == FlightMode.ARCADE_ASSIST
        GameUiPrimitives.drawButtonFilled(
            shapes, arcadeCard, GameUiPalette.SURFACE_ELEVATED,
            if (arcSelected) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.BORDER_SUBTLE, 12f,
        )
        GameUiPrimitives.drawButtonFilled(
            shapes, classicCard, GameUiPalette.SURFACE_ELEVATED,
            if (!arcSelected) GameUiPalette.ACCENT_WARN else GameUiPalette.BORDER_SUBTLE, 12f,
        )
        GameUiPrimitives.drawButtonFilled(shapes, launchBtn, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, briefBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        ControlIcons.drawHelpIcon(
            shapes, briefLeft + briefIconSize * 0.5f, briefBtn.centerY,
            GameUiPalette.ACCENT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, scale = 0.72f,
        )
        GameUiPrimitives.drawButtonFilled(shapes, settingsBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        ControlIcons.drawSettingsGearIcon(
            shapes, settingsLeft + briefIconSize * 0.5f, settingsBtn.centerY,
            GameUiPalette.ACCENT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, scale = 0.72f,
        )
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch, sprites.font, layout, "CARRIER FURY",
            card.centerX, uiLayout.titleLogoY,
            CarrierTypography.TITLE_LOGO, GameUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch, sprites.font, layout, "F6F HELLHAWK OPS - CV-9 USS DAUNTLESS",
            card.centerX, uiLayout.titleSubtitleY,
            CarrierTypography.TITLE_SUBTITLE, GameUiPalette.ACCENT_PRIMARY,
        )

        // Arcade Assist Card
        val ax = arcadeCard.centerX
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "ARCADE ASSIST", ax, arcadeCard.y + CarrierUiLayout.MODE_HEADER_OFFSET_Y, CarrierTypography.TITLE_MODE_HEADER, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Recommended Default", ax, arcadeCard.y + CarrierUiLayout.MODE_TAG_OFFSET_Y, CarrierTypography.TITLE_MODE_BODY, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Wide Arrest + LSO Glide Cue", ax, arcadeCard.y + CarrierUiLayout.MODE_FEATURE1_OFFSET_Y, CarrierTypography.TITLE_MODE_BODY, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Bomb-Sight Pip + Stall Help", ax, arcadeCard.y + CarrierUiLayout.MODE_FEATURE2_OFFSET_Y, CarrierTypography.TITLE_MODE_BODY, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "BEST: ${progress.arcadeHighScore} (${progress.bestRankFor(FlightMode.ARCADE_ASSIST).shortTitle})", ax, arcadeCard.y + CarrierUiLayout.MODE_BEST_OFFSET_Y, CarrierTypography.TITLE_MODE_BEST, GameUiPalette.TEXT_PRIMARY)

        // Classic Amiga Card
        val kx = classicCard.centerX
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CLASSIC AMIGA", kx, classicCard.y + CarrierUiLayout.MODE_HEADER_OFFSET_Y, CarrierTypography.TITLE_MODE_HEADER, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "1990 Hardcore Envelope", kx, classicCard.y + CarrierUiLayout.MODE_TAG_OFFSET_Y, CarrierTypography.TITLE_MODE_BODY, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Strict Arrest + No Bomb Pip", kx, classicCard.y + CarrierUiLayout.MODE_FEATURE1_OFFSET_Y, CarrierTypography.TITLE_MODE_BODY, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Sharp Stall + +20% Fuel Burn", kx, classicCard.y + CarrierUiLayout.MODE_FEATURE2_OFFSET_Y, CarrierTypography.TITLE_MODE_BODY, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "BEST: ${progress.classicHighScore} (${progress.bestRankFor(FlightMode.CLASSIC_AMIGA).shortTitle})", kx, classicCard.y + CarrierUiLayout.MODE_BEST_OFFSET_Y, CarrierTypography.TITLE_MODE_BEST, GameUiPalette.TEXT_PRIMARY)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "LAUNCH SORTIE (${pendingFlightMode.shortTag})", launchBtn.centerX, launchBtn.centerY, CarrierTypography.PRIMARY_CTA, GameUiPalette.TEXT_ON_ACCENT)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "FLIGHT BRIEF", briefLeft + briefIconSize + briefIconGap, briefBtn.centerY, CarrierTypography.SECONDARY_BTN, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "SETTINGS", settingsLeft + briefIconSize + briefIconGap, settingsBtn.centerY, CarrierTypography.SECONDARY_BTN, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun renderHangarOverlay(batch: SpriteBatch, shapes: ShapeRenderer, sim: SortieSimulation, hud: HudSnapshot) {
        val card = uiLayout.hangarCard
        val bombCard = uiLayout.bombCardRect
        val rocketCard = uiLayout.rocketCardRect
        val torpedoCard = uiLayout.torpedoCardRect
        val takeoffBtn = uiLayout.takeoffBtnRect

        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, uiLayout.worldW, uiLayout.hudBottomY, card, GameUiPalette.ACCENT_PRIMARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        drawOrdnanceCard(shapes, bombCard, OrdnanceType.BOMBS, selectedOrdnance == OrdnanceType.BOMBS)
        drawOrdnanceCard(shapes, rocketCard, OrdnanceType.ROCKETS, selectedOrdnance == OrdnanceType.ROCKETS)
        drawOrdnanceCard(shapes, torpedoCard, OrdnanceType.TORPEDO, selectedOrdnance == OrdnanceType.TORPEDO)
        GameUiPrimitives.drawButtonFilled(shapes, takeoffBtn, GameUiPalette.ACCENT_SUCCESS, null, 12f)
        shapes.end()

        batch.begin()
        val trap = hud.lastTrapSummary
        if (trap != null) {
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "WIRE TRAPPED - REFUELED & REPAIRED", card.centerX, uiLayout.hangarHeaderY, CarrierTypography.HANGAR_HEADER, GameUiPalette.ACCENT_SUCCESS)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FUEL ${trap.fuelBeforePercent}%->100%  |  OIL ${trap.oilBeforePercent}%->100%  |  HULL 100%  |  MG 600", card.centerX, uiLayout.hangarStatusY, CarrierTypography.HANGAR_STATUS, GameUiPalette.ACCENT_PRIMARY)
        } else {
            val tourStr = if (sim.mission.tour > 1) " (TOUR ${sim.mission.tour})" else ""
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HANGAR DECK - ${hud.rank.title.uppercase()}$tourStr", card.centerX, uiLayout.hangarHeaderY, CarrierTypography.HANGAR_HEADER, GameUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FUEL 100%  |  OIL 100%  |  HULL 100%  |  MG 600 RDS", card.centerX, uiLayout.hangarStatusY, CarrierTypography.HANGAR_STATUS, GameUiPalette.ACCENT_SUCCESS)
        }
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "TARGETS: ${hud.islandsRemaining} ISLANDS  -  ${hud.bunkersRemaining} BUNKERS  -  ${hud.shipsRemaining} SHIPS", card.centerX, uiLayout.hangarTargetsY, CarrierTypography.HANGAR_TARGETS, GameUiPalette.ACCENT_WARN)

        drawOrdnanceLabels(batch, bombCard, "15x BOMBS", "100-lb Gravity", "Barracks / Decks", "Arcade Sight Pip")
        drawOrdnanceLabels(batch, rocketCard, "8x ROCKETS", "5-inch AP", "Cracks Bunkers", "Fast AA Kill")
        drawOrdnanceLabels(batch, torpedoCard, "1x TORPEDO", "Mark-13 Naval", "Drop Alt <= 155", "Sinks Warships")

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "TAKE OFF (${selectedOrdnance.label.uppercase()})", takeoffBtn.centerX, takeoffBtn.centerY, CarrierTypography.PRIMARY_CTA, GameUiPalette.TEXT_ON_ACCENT)
        batch.end()
    }

    private fun drawOrdnanceCard(shapes: ShapeRenderer, rect: HitRect, ordnance: OrdnanceType, selected: Boolean) {
        GameUiPrimitives.drawButtonFilled(
            shapes, rect, GameUiPalette.SURFACE_ELEVATED,
            if (selected) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.BORDER_SUBTLE, 12f,
        )
        // Circular icon badge matching the in-flight ORD control button
        val badgeCx = rect.centerX
        val badgeCy = rect.y + CarrierUiLayout.ORD_BADGE_OFFSET_Y
        val badgeR = CarrierUiLayout.ORD_BADGE_RADIUS
        shapes.color = if (selected) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.ACCENT_DANGER
        shapes.circle(badgeCx, badgeCy, badgeR, 24)
        shapes.color = GameUiPalette.BG_CANVAS
        shapes.circle(badgeCx, badgeCy, badgeR - 2.2f, 24)

        val detailCol = when (ordnance) {
            OrdnanceType.BOMBS,
            OrdnanceType.ROCKETS -> GameUiPalette.ACCENT_WARN
            OrdnanceType.TORPEDO -> GameUiPalette.ACCENT_PRIMARY
        }
        ControlIcons.drawOrdnanceIcon(
            shapes = shapes,
            ordnance = ordnance,
            cx = badgeCx,
            cy = badgeCy,
            primaryColor = GameUiPalette.TEXT_PRIMARY,
            accentColor = if (selected) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.ACCENT_DANGER,
            detailColor = detailCol,
            scale = 0.88f,
        )
    }

    private fun drawOrdnanceLabels(batch: SpriteBatch, r: HitRect, title: String, l1: String, l2: String, l3: String) {
        val mx = r.centerX
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, title, mx, r.y + CarrierUiLayout.ORD_TITLE_OFFSET_Y, CarrierTypography.HANGAR_ORD_TITLE, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, l1, mx, r.y + CarrierUiLayout.ORD_LINE1_OFFSET_Y, CarrierTypography.HANGAR_ORD_LINE, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, l2, mx, r.y + CarrierUiLayout.ORD_LINE2_OFFSET_Y, CarrierTypography.HANGAR_ORD_LINE, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, l3, mx, r.y + CarrierUiLayout.ORD_LINE3_OFFSET_Y, CarrierTypography.HANGAR_ORD_LINE, GameUiPalette.ACCENT_WARN)
    }

    private fun renderPauseOverlay(batch: SpriteBatch, shapes: ShapeRenderer, hud: HudSnapshot) {
        val card = uiLayout.pauseCard
        val btn1 = uiLayout.pauseResumeRect
        val btn2 = uiLayout.pauseRestartRect
        val btn3 = uiLayout.pauseSettingsRect
        val btn4 = uiLayout.pauseMenuRect

        val iconSize = 18f
        val iconGap = 8f
        val rstLeft = btn2.x + (btn2.w - (iconSize + iconGap + measureTextWidth("RESTART CAMPAIGN", CarrierTypography.SECONDARY_BTN))) * 0.5f
        val setLeft = btn3.x + (btn3.w - (iconSize + iconGap + measureTextWidth("SETTINGS", CarrierTypography.SECONDARY_BTN))) * 0.5f
        val menuLeft = btn4.x + (btn4.w - (iconSize + iconGap + measureTextWidth("MAIN MENU", CarrierTypography.SECONDARY_BTN))) * 0.5f

        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, uiLayout.worldW, uiLayout.hudBottomY, card, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, btn1, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, btn2, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        ControlIcons.drawRestartIcon(shapes, rstLeft + iconSize * 0.5f, btn2.centerY, GameUiPalette.TEXT_PRIMARY, scale = 0.72f)
        GameUiPrimitives.drawButtonFilled(shapes, btn3, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        ControlIcons.drawSettingsGearIcon(shapes, setLeft + iconSize * 0.5f, btn3.centerY, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, scale = 0.72f)
        GameUiPrimitives.drawButtonFilled(shapes, btn4, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        ControlIcons.drawHomeIcon(shapes, menuLeft + iconSize * 0.5f, btn4.centerY, GameUiPalette.TEXT_SECONDARY, GameUiPalette.SURFACE_ELEVATED, scale = 0.70f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SORTIE PAUSED", card.centerX, uiLayout.pauseTitleY, CarrierTypography.MODAL_TITLE, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "${hud.rank.title}  |  SCORE ${hud.score}", card.centerX, uiLayout.pauseSubtitleY, CarrierTypography.MODAL_BODY, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESUME", btn1.centerX, btn1.centerY, CarrierTypography.PRIMARY_CTA, GameUiPalette.TEXT_ON_ACCENT)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "RESTART CAMPAIGN", rstLeft + iconSize + iconGap, btn2.centerY, CarrierTypography.SECONDARY_BTN, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "SETTINGS", setLeft + iconSize + iconGap, btn3.centerY, CarrierTypography.SECONDARY_BTN, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "MAIN MENU", menuLeft + iconSize + iconGap, btn4.centerY, CarrierTypography.SECONDARY_BTN, GameUiPalette.TEXT_SECONDARY)
        batch.end()
    }

    private fun renderMissionCompleteOverlay(batch: SpriteBatch, shapes: ShapeRenderer, hud: HudSnapshot) {
        val summary = hud.missionClearSummary
        val card = uiLayout.missionCard
        val nextBtn = uiLayout.missionNextRect
        val menuBtn = uiLayout.missionMenuRect

        val menuIconSize = 18f
        val menuIconGap = 8f
        val menuLeft = menuBtn.x + (menuBtn.w - (menuIconSize + menuIconGap + measureTextWidth("MAIN MENU", CarrierTypography.SECONDARY_BTN))) * 0.5f

        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, uiLayout.worldW, uiLayout.hudBottomY, card, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, nextBtn, GameUiPalette.ACCENT_SUCCESS, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, menuBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        ControlIcons.drawHomeIcon(shapes, menuLeft + menuIconSize * 0.5f, menuBtn.centerY, GameUiPalette.TEXT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, scale = 0.70f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RANK PROMOTION!", card.centerX, uiLayout.missionTitleY, CarrierTypography.MODAL_TITLE, GameUiPalette.ACCENT_SUCCESS)
        if (summary != null) {
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PROMOTED TO ${summary.nextRank.title.uppercase()}", card.centerX, uiLayout.missionSubtitleY, CarrierTypography.MODAL_SUBTITLE, GameUiPalette.ACCENT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RANK BONUS: +${summary.rankBonus}", card.centerX, uiLayout.missionRankBonusY, CarrierTypography.MODAL_BODY, GameUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PLANES: +${summary.livesBonus}  |  CV-9: +${summary.carrierBonus}", card.centerX, uiLayout.missionDetailBonusY, CarrierTypography.MODAL_BODY, GameUiPalette.TEXT_SECONDARY)
            val lifeTxt = if (summary.grantedExtraLife) "+1 RESERVE HELLHAWK AWARDED!" else "TOTAL SCORE: ${hud.score}"
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, lifeTxt, card.centerX, uiLayout.missionFooterY, CarrierTypography.MODAL_BODY, GameUiPalette.ACCENT_WARN)
        }
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "NEXT SORTIE", nextBtn.centerX, nextBtn.centerY, CarrierTypography.PRIMARY_CTA, GameUiPalette.TEXT_ON_ACCENT)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "MAIN MENU", menuLeft + menuIconSize + menuIconGap, menuBtn.centerY, CarrierTypography.SECONDARY_BTN, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun renderGameOverOverlay(batch: SpriteBatch, shapes: ShapeRenderer, hud: HudSnapshot) {
        val card = uiLayout.gameOverCard
        val playAgainBtn = uiLayout.gameOverPlayAgainRect
        val menuBtn = uiLayout.gameOverMenuRect

        val menuIconSize = 18f
        val menuIconGap = 8f
        val menuLeft = menuBtn.x + (menuBtn.w - (menuIconSize + menuIconGap + measureTextWidth("MAIN MENU", CarrierTypography.SECONDARY_BTN))) * 0.5f

        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, uiLayout.worldW, uiLayout.hudBottomY, card, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, playAgainBtn, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, menuBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        ControlIcons.drawHomeIcon(shapes, menuLeft + menuIconSize * 0.5f, menuBtn.centerY, GameUiPalette.TEXT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, scale = 0.70f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SORTIE ENDED", card.centerX, uiLayout.gameOverTitleY, CarrierTypography.MODAL_TITLE, GameUiPalette.ACCENT_DANGER)
        val sub = if (hud.carrierHullPercent <= 0) "USS DAUNTLESS LOST AT SEA" else "ALL F6F HELLHAWKS LOST"
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, sub, card.centerX, uiLayout.gameOverSubtitleY, CarrierTypography.MODAL_BODY, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SCORE: ${hud.score}   BEST: ${hud.highScore}", card.centerX, uiLayout.gameOverScoreY, CarrierTypography.MODAL_SUBTITLE, GameUiPalette.TEXT_PRIMARY)
        if (hud.isNewBest) {
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "NEW BEST!", card.centerX, uiLayout.gameOverStatusY, CarrierTypography.MODAL_SUBTITLE, GameUiPalette.ACCENT_SUCCESS)
        } else {
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "${hud.rank.title} (${hud.flightMode.shortTag})", card.centerX, uiLayout.gameOverStatusY, CarrierTypography.MODAL_BODY, GameUiPalette.ACCENT_WARN)
        }
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PLAY AGAIN", playAgainBtn.centerX, playAgainBtn.centerY, CarrierTypography.PRIMARY_CTA, GameUiPalette.TEXT_ON_ACCENT)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "MAIN MENU", menuLeft + menuIconSize + menuIconGap, menuBtn.centerY, CarrierTypography.SECONDARY_BTN, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun renderSettingsSheet(batch: SpriteBatch, shapes: ShapeRenderer, s: SettingsData) {
        val card = uiLayout.settingsCard
        val headerClose = uiLayout.setHeaderCloseRect
        val resetBtn = uiLayout.setResetScoresRect
        val aboutBtn = uiLayout.setAboutRect
        val closeBtn = uiLayout.setCloseRect
        val neutralRects = uiLayout.settingsNeutralRects
        val iconOff = CarrierUiLayout.SETTINGS_ICON_CENTER_OFFSET
        val inset = CarrierUiLayout.SETTINGS_ROW_INSET
        val aboutIconSize = 18f
        val aboutIconGap = 8f
        val aboutPairLeft = aboutBtn.x + (aboutBtn.w - (aboutIconSize + aboutIconGap + measureTextWidth("ABOUT CARRIER FURY", CarrierTypography.SETTINGS_SECONDARY_BTN))) * 0.5f

        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, uiLayout.worldW, uiLayout.worldH, card, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (i in neutralRects.indices) {
            GameUiPrimitives.drawButtonFilled(shapes, neutralRects[i], GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        }
        GameUiPrimitives.drawButtonFilled(shapes, resetBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_DANGER, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, closeBtn, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        // Top-right X close icon button
        GameUiPrimitives.drawButtonFilled(shapes, headerClose, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        ControlIcons.drawCloseIcon(shapes, headerClose.centerX, headerClose.centerY, GameUiPalette.TEXT_PRIMARY, scale = 0.90f)

        // Leading category icons (with muted slash when OFF)
        ControlIcons.drawSpeakerIcon(
            shapes, uiLayout.setSfxRect.x + iconOff, uiLayout.setSfxRect.centerY,
            if (s.soundEnabled) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.ACCENT_DANGER,
            muted = !s.soundEnabled, scale = 0.85f,
        )
        val musicOn = s.musicMode != MusicMode.OFF
        ControlIcons.drawMusicNoteIcon(
            shapes, uiLayout.setMusicRect.x + iconOff, uiLayout.setMusicRect.centerY,
            if (musicOn) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.ACCENT_DANGER,
            muted = !musicOn, scale = 0.85f,
        )
        ControlIcons.drawHapticsIcon(
            shapes, uiLayout.setHapticsRect.x + iconOff, uiLayout.setHapticsRect.centerY,
            if (s.hapticsEnabled) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.ACCENT_DANGER,
            GameUiPalette.SURFACE_ELEVATED,
            muted = !s.hapticsEnabled, scale = 0.85f,
        )
        ControlIcons.drawPitchInvertIcon(
            shapes, uiLayout.setInvertPitchRect.x + iconOff, uiLayout.setInvertPitchRect.centerY,
            if (s.invertPitch) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY,
            inverted = s.invertPitch, scale = 0.88f,
        )
        ControlIcons.drawMotionIcon(
            shapes, uiLayout.setReducedMotionRect.x + iconOff, uiLayout.setReducedMotionRect.centerY,
            if (s.reducedMotion) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY,
            reduced = s.reducedMotion, scale = 0.85f,
        )
        ControlIcons.drawInfoIcon(
            shapes, aboutPairLeft + aboutIconSize * 0.5f, aboutBtn.centerY,
            GameUiPalette.ACCENT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, scale = 0.72f,
        )

        // Pill toggle switches on the 4 boolean rows
        ControlIcons.drawToggleSwitch(shapes, uiLayout.setSfxRect.right - inset, uiLayout.setSfxRect.centerY, s.soundEnabled)
        ControlIcons.drawToggleSwitch(shapes, uiLayout.setHapticsRect.right - inset, uiLayout.setHapticsRect.centerY, s.hapticsEnabled)
        ControlIcons.drawToggleSwitch(shapes, uiLayout.setInvertPitchRect.right - inset, uiLayout.setInvertPitchRect.centerY, s.invertPitch)
        ControlIcons.drawToggleSwitch(shapes, uiLayout.setReducedMotionRect.right - inset, uiLayout.setReducedMotionRect.centerY, s.reducedMotion)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SETTINGS", card.centerX, uiLayout.settingsTitleY, CarrierTypography.SETTINGS_TITLE, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "AUDIO & FEEDBACK", uiLayout.settingsCol1X, uiLayout.settingsHeaderY, CarrierTypography.SETTINGS_SECTION_HEADER, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "FLIGHT & ACCESSIBILITY", uiLayout.settingsCol2X, uiLayout.settingsHeaderY, CarrierTypography.SETTINGS_SECTION_HEADER, GameUiPalette.ACCENT_PRIMARY)

        val iconTextLeft = CarrierUiLayout.SETTINGS_ICON_TEXT_LEFT
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "Sound Effects", uiLayout.setSfxRect.x + iconTextLeft, uiLayout.setSfxRect.centerY, CarrierTypography.SETTINGS_ROW, GameUiPalette.TEXT_PRIMARY)
        drawToggleRow(batch, uiLayout.setMusicRect, "Music", s.musicMode.label, musicOn, leftInset = iconTextLeft)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "Haptics", uiLayout.setHapticsRect.x + iconTextLeft, uiLayout.setHapticsRect.centerY, CarrierTypography.SETTINGS_ROW, GameUiPalette.TEXT_PRIMARY)
        drawToggleRow(batch, uiLayout.setDefaultModeRect, "Default Mode", s.defaultFlightMode.shortTag, true)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "Invert Pitch", uiLayout.setInvertPitchRect.x + iconTextLeft, uiLayout.setInvertPitchRect.centerY, CarrierTypography.SETTINGS_ROW, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "Reduced Motion", uiLayout.setReducedMotionRect.x + iconTextLeft, uiLayout.setReducedMotionRect.centerY, CarrierTypography.SETTINGS_ROW, GameUiPalette.TEXT_PRIMARY)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET HIGH SCORES", resetBtn.centerX, resetBtn.centerY, CarrierTypography.SETTINGS_SECONDARY_BTN, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "ABOUT CARRIER FURY", aboutPairLeft + aboutIconSize + aboutIconGap, aboutBtn.centerY, CarrierTypography.SETTINGS_SECONDARY_BTN, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "DONE", closeBtn.centerX, closeBtn.centerY, CarrierTypography.PRIMARY_CTA, GameUiPalette.TEXT_ON_ACCENT)
        batch.end()
    }

    private fun measureTextWidth(text: String, scale: Float): Float {
        sprites.font.data.setScale(scale)
        layout.setText(sprites.font, text)
        return layout.width
    }

    private fun drawToggleRow(
        batch: SpriteBatch,
        r: HitRect,
        label: String,
        value: String,
        active: Boolean,
        leftInset: Float = CarrierUiLayout.SETTINGS_ROW_INSET,
    ) {
        val inset = CarrierUiLayout.SETTINGS_ROW_INSET
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, label, r.x + leftInset, r.centerY, CarrierTypography.SETTINGS_ROW, GameUiPalette.TEXT_PRIMARY)
        val col = if (active) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY
        GameUiPrimitives.drawRightText(batch, sprites.font, layout, value, r.right - inset, r.centerY, CarrierTypography.SETTINGS_ROW, col)
    }

    private fun renderConfirmResetSheet(batch: SpriteBatch, shapes: ShapeRenderer) {
        val card = uiLayout.confirmCard
        val cancelBtn = uiLayout.confirmCancelRect
        val resetBtn = uiLayout.confirmResetRect

        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, uiLayout.worldW, uiLayout.worldH, card, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, cancelBtn, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, resetBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_DANGER, 12f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET HIGH SCORES?", card.centerX, uiLayout.confirmTitleY, CarrierTypography.CONFIRM_TITLE, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Clears Arcade & Classic records.", card.centerX, uiLayout.confirmBodyY, CarrierTypography.MODAL_BODY, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CANCEL", cancelBtn.centerX, cancelBtn.centerY, CarrierTypography.CONFIRM_BTN, GameUiPalette.TEXT_ON_ACCENT)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET", resetBtn.centerX, resetBtn.centerY, CarrierTypography.CONFIRM_BTN, GameUiPalette.ACCENT_DANGER)
        batch.end()
    }

    private fun renderFlightBriefSheet(batch: SpriteBatch, shapes: ShapeRenderer) {
        val card = uiLayout.briefCard
        val headerClose = uiLayout.briefHeaderCloseRect
        val closeBtn = uiLayout.briefCloseRect
        val tx = uiLayout.briefTextX
        val lineYs = uiLayout.briefLineYs

        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, uiLayout.worldW, uiLayout.worldH, card, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, headerClose, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        ControlIcons.drawCloseIcon(shapes, headerClose.centerX, headerClose.centerY, GameUiPalette.TEXT_PRIMARY, scale = 0.90f)
        GameUiPrimitives.drawButtonFilled(shapes, closeBtn, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FLIGHT BRIEFING", card.centerX, uiLayout.briefTitleY, CarrierTypography.BRIEF_TITLE, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "1. TAKEOFF: Push throttle right & pitch nose up (+6 deg).", tx, lineYs[0], CarrierTypography.BRIEF_BODY, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "2. FLIP: Tap FLIP anytime for a 0.38s dogfight turnaround.", tx, lineYs[1], CarrierTypography.BRIEF_BODY, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "3. ORDNANCE: Bombs flatten bases; Rockets crack Bunkers;", tx, lineYs[2], CarrierTypography.BRIEF_BODY, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "   Torpedo must drop low (<= 155 alt) to sink warships.", tx, lineYs[3], CarrierTypography.BRIEF_BODY, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "4. CLOUDS & DEFENSE: Fly high clouds (430-480) to dodge", tx, lineYs[4], CarrierTypography.BRIEF_BODY, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "   flak; intercept Kate bombers before torpedoes hit CV-9!", tx, lineYs[5], CarrierTypography.BRIEF_BODY, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "5. REFUEL & REARM: Land on CV-9 to refill fuel, oil & hull.", tx, lineYs[6], CarrierTypography.BRIEF_BODY, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "GOT IT", closeBtn.centerX, closeBtn.centerY, CarrierTypography.PRIMARY_CTA, GameUiPalette.TEXT_ON_ACCENT)
        batch.end()
    }

    private fun renderAboutSheet(batch: SpriteBatch, shapes: ShapeRenderer) {
        val card = uiLayout.aboutCard
        val headerClose = uiLayout.aboutHeaderCloseRect
        val trustPill = uiLayout.aboutTrustPillRect
        val rateBtn = uiLayout.aboutRateRect
        val closeBtn = uiLayout.aboutCloseRect

        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, uiLayout.worldW, uiLayout.worldH, card, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, headerClose, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        ControlIcons.drawCloseIcon(shapes, headerClose.centerX, headerClose.centerY, GameUiPalette.TEXT_PRIMARY, scale = 0.90f)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            trustPill.x, trustPill.y, trustPill.w, trustPill.h,
            trustPill.h * 0.5f,
            GameUiPalette.SURFACE_ELEVATED,
        )
        GameUiPrimitives.drawButtonFilled(shapes, rateBtn, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, closeBtn, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        shapes.end()

        batch.begin()
        val logoSize = CarrierUiLayout.ABOUT_LOGO_SIZE
        batch.draw(sprites.happyPuppyLogo, card.centerX - logoSize * 0.5f, uiLayout.aboutLogoY, logoSize, logoSize)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CARRIER FURY", card.centerX, uiLayout.aboutAppNameY, CarrierTypography.ABOUT_APP_NAME, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "v${buildInfo.versionName} (${buildInfo.versionCode})", card.centerX, uiLayout.aboutVersionY, CarrierTypography.ABOUT_VERSION, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Offline - Ad-free - No data collected", trustPill.centerX, trustPill.centerY, CarrierTypography.ABOUT_TRUST, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Happy Puppy Apps  |  MIT License", card.centerX, uiLayout.aboutFooterY, CarrierTypography.ABOUT_FOOTER, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RATE ON PLAY", rateBtn.centerX, rateBtn.centerY, CarrierTypography.ABOUT_RATE_BTN, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CLOSE", closeBtn.centerX, closeBtn.centerY, CarrierTypography.ABOUT_CLOSE_BTN, GameUiPalette.TEXT_ON_ACCENT)
        batch.end()
    }

    private fun renderIntroSplash(batch: SpriteBatch, shapes: ShapeRenderer, splash: StartupSplashController) {
        val worldW = uiLayout.worldW
        val worldH = uiLayout.worldH
        val yOff = (worldH - WorldConstants.VIRTUAL_H) * 0.5f
        val bgAlpha = splash.backdropAlpha
        val fgAlpha = splash.contentAlpha
        val scale = splash.contentScale

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.setColor(GameUiPalette.BG_CANVAS.r, GameUiPalette.BG_CANVAS.g, GameUiPalette.BG_CANVAS.b, bgAlpha)
        shapes.rect(0f, 0f, worldW, worldH)

        if (fgAlpha > 0.01f) {
            val barW = 240f
            val barH = 6f
            val bx = (worldW - barW) * 0.5f
            val by = 104f + yOff
            shapes.setColor(GameUiPalette.SURFACE_ELEVATED.r, GameUiPalette.SURFACE_ELEVATED.g, GameUiPalette.SURFACE_ELEVATED.b, fgAlpha)
            shapes.rect(bx, by, barW, barH)
            shapes.setColor(GameUiPalette.ACCENT_PRIMARY.r, GameUiPalette.ACCENT_PRIMARY.g, GameUiPalette.ACCENT_PRIMARY.b, fgAlpha)
            shapes.rect(bx, by, barW * splash.progress, barH)
        }
        shapes.end()

        if (fgAlpha > 0.01f) {
            batch.begin()
            batch.setColor(1f, 1f, 1f, fgAlpha)
            val logoSz = 140f * scale
            batch.draw(sprites.happyPuppyLogo, (worldW - logoSz) * 0.5f, 250f + yOff, logoSz, logoSz)
            batch.setColor(1f, 1f, 1f, 1f)

            scratchColor.set(GameUiPalette.ACCENT_PRIMARY).apply { a = fgAlpha }
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HAPPY PUPPY APPS PRESENTS", worldW * 0.5f, 218f + yOff, CarrierTypography.SPLASH_PRESENTS, scratchColor)
            scratchColor.set(GameUiPalette.TEXT_PRIMARY).apply { a = fgAlpha }
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CARRIER FURY", worldW * 0.5f, 168f + yOff, CarrierTypography.SPLASH_TITLE * scale, scratchColor)
            scratchColor.set(GameUiPalette.TEXT_SECONDARY).apply { a = fgAlpha }
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "TAP TO SKIP", worldW * 0.5f, 76f + yOff, CarrierTypography.SPLASH_SKIP, scratchColor)
            batch.end()
        }
    }
}
