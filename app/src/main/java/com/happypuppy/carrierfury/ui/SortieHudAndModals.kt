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
import kotlin.math.sin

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

    private var worldW = WorldConstants.VIRTUAL_W
    private val layout = GlyphLayout()
    private val scratchColor = Color()
    private val percentLabels = Array(101) { "$it%" }
    private var uiTime = 0f

    // Reusable hit rects (zero per-frame allocations)
    private val cardRect = HitRect()
    private val pauseBtnRect = HitRect()

    // Title screen hit rects
    private val arcadeCardRect = HitRect()
    private val classicCardRect = HitRect()
    private val launchBtnRect = HitRect()
    private val briefBtnRect = HitRect()
    private val settingsBtnRect = HitRect()

    // Hangar hit rects
    private val bombCardRect = HitRect()
    private val rocketCardRect = HitRect()
    private val torpedoCardRect = HitRect()
    private val takeoffBtnRect = HitRect()

    // Pause / Mission Complete / Game Over primary + secondary rects
    private val modalBtn1 = HitRect()
    private val modalBtn2 = HitRect()
    private val modalBtn3 = HitRect()
    private val modalBtn4 = HitRect()

    // Settings hit rects
    private val setSfxRect = HitRect()
    private val setMusicRect = HitRect()
    private val setHapticsRect = HitRect()
    private val setDefaultModeRect = HitRect()
    private val setInvertPitchRect = HitRect()
    private val setReducedMotionRect = HitRect()
    private val setResetScoresRect = HitRect()
    private val setAboutRect = HitRect()
    private val setCloseRect = HitRect()

    // Confirm / About / Flight Brief rects
    private val confirmCancelRect = HitRect()
    private val confirmResetRect = HitRect()
    private val aboutRateRect = HitRect()
    private val sheetCloseRect = HitRect()

    fun updateLayout(viewportWorldWidth: Float) {
        worldW = viewportWorldWidth
        pauseBtnRect.set(
            ControlButtonStyle.pauseButtonLeftX(worldW),
            WorldConstants.HUD_BOTTOM_Y + 2f,
            ControlButtonStyle.PAUSE_BTN_WIDTH,
            ControlButtonStyle.PAUSE_BTN_HEIGHT,
        )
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
        if (sim.phase == GamePhase.PLAYING && pauseBtnRect.contains(wx, wy)) {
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
                if (sheetCloseRect.contains(wx, wy) || !cardRect.contains(wx, wy)) {
                    onUiClick()
                    activeSheet = ActiveSheet.NONE
                }
                return
            }

            ActiveSheet.ABOUT -> {
                if (aboutRateRect.contains(wx, wy)) {
                    onUiClick()
                    onRateApp()
                } else if (sheetCloseRect.contains(wx, wy) || !cardRect.contains(wx, wy)) {
                    onUiClick()
                    activeSheet = ActiveSheet.NONE
                }
                return
            }

            ActiveSheet.CONFIRM_RESET_SCORES -> {
                if (confirmCancelRect.contains(wx, wy)) {
                    onUiClick()
                    activeSheet = ActiveSheet.SETTINGS
                } else if (confirmResetRect.contains(wx, wy)) {
                    onUiClick()
                    onResetHighScores()
                    activeSheet = ActiveSheet.SETTINGS
                }
                return
            }

            ActiveSheet.SETTINGS -> {
                val cur = sim.progress.settings
                when {
                    setSfxRect.contains(wx, wy) -> {
                        onUiClick()
                        onUpdateSettings(cur.copy(soundEnabled = !cur.soundEnabled))
                    }
                    setMusicRect.contains(wx, wy) -> {
                        onUiClick()
                        val modes = MusicMode.entries
                        val next = modes[(cur.musicMode.ordinal + 1) % modes.size]
                        onUpdateSettings(cur.copy(musicMode = next))
                    }
                    setHapticsRect.contains(wx, wy) -> {
                        onUiClick()
                        onUpdateSettings(cur.copy(hapticsEnabled = !cur.hapticsEnabled))
                    }
                    setDefaultModeRect.contains(wx, wy) -> {
                        onUiClick()
                        val nextMode = if (cur.defaultFlightMode == FlightMode.ARCADE_ASSIST) {
                            FlightMode.CLASSIC_AMIGA
                        } else {
                            FlightMode.ARCADE_ASSIST
                        }
                        pendingFlightMode = nextMode
                        onUpdateSettings(cur.copy(defaultFlightMode = nextMode))
                    }
                    setInvertPitchRect.contains(wx, wy) -> {
                        onUiClick()
                        onUpdateSettings(cur.copy(invertPitch = !cur.invertPitch))
                    }
                    setReducedMotionRect.contains(wx, wy) -> {
                        onUiClick()
                        onUpdateSettings(cur.copy(reducedMotion = !cur.reducedMotion))
                    }
                    setResetScoresRect.contains(wx, wy) -> {
                        onUiClick()
                        activeSheet = ActiveSheet.CONFIRM_RESET_SCORES
                    }
                    setAboutRect.contains(wx, wy) -> {
                        onUiClick()
                        activeSheet = ActiveSheet.ABOUT
                    }
                    setCloseRect.contains(wx, wy) -> {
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
                arcadeCardRect.contains(wx, wy) -> {
                    onUiClick()
                    pendingFlightMode = FlightMode.ARCADE_ASSIST
                }
                classicCardRect.contains(wx, wy) -> {
                    onUiClick()
                    pendingFlightMode = FlightMode.CLASSIC_AMIGA
                }
                launchBtnRect.contains(wx, wy) -> {
                    onUiClick()
                    onStartCampaign(pendingFlightMode)
                }
                briefBtnRect.contains(wx, wy) -> {
                    onUiClick()
                    activeSheet = ActiveSheet.FLIGHT_BRIEF
                }
                settingsBtnRect.contains(wx, wy) -> {
                    onUiClick()
                    activeSheet = ActiveSheet.SETTINGS
                }
            }

            GamePhase.HANGAR -> when {
                bombCardRect.contains(wx, wy) -> {
                    onUiClick()
                    selectedOrdnance = OrdnanceType.BOMBS
                }
                rocketCardRect.contains(wx, wy) -> {
                    onUiClick()
                    selectedOrdnance = OrdnanceType.ROCKETS
                }
                torpedoCardRect.contains(wx, wy) -> {
                    onUiClick()
                    selectedOrdnance = OrdnanceType.TORPEDO
                }
                takeoffBtnRect.contains(wx, wy) -> {
                    onUiClick()
                    onLaunchFromHangar(selectedOrdnance)
                }
            }

            GamePhase.PAUSED -> when {
                modalBtn1.contains(wx, wy) -> {
                    onUiClick()
                    onResumeGame()
                }
                modalBtn2.contains(wx, wy) -> {
                    onUiClick()
                    onRestartMission()
                }
                modalBtn3.contains(wx, wy) -> {
                    onUiClick()
                    activeSheet = ActiveSheet.SETTINGS
                }
                modalBtn4.contains(wx, wy) -> {
                    onUiClick()
                    onReturnToTitle()
                }
            }

            GamePhase.MISSION_COMPLETE -> when {
                modalBtn1.contains(wx, wy) -> {
                    onUiClick()
                    onAdvanceMission()
                }
                modalBtn2.contains(wx, wy) -> {
                    onUiClick()
                    onReturnToTitle()
                }
            }

            GamePhase.GAME_OVER -> when {
                modalBtn1.contains(wx, wy) -> {
                    onUiClick()
                    onStartCampaign(sim.flightMode)
                }
                modalBtn2.contains(wx, wy) -> {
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
    ) {
        val sim = simProvider()

        if (sim.phase != GamePhase.INTRO && sim.phase != GamePhase.READY) {
            renderTopHudBar(batch, shapes, sim, hud)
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

        when (sim.phase) {
            GamePhase.READY -> renderTitleOverlay(batch, shapes, progress)
            GamePhase.HANGAR -> renderHangarOverlay(batch, shapes, sim, hud)
            GamePhase.PAUSED -> renderPauseOverlay(batch, shapes, hud)
            GamePhase.MISSION_COMPLETE -> renderMissionCompleteOverlay(batch, shapes, hud)
            GamePhase.GAME_OVER -> renderGameOverOverlay(batch, shapes, hud)
            else -> Unit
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
    ) {
        val barY = WorldConstants.HUD_BOTTOM_Y
        val barH = WorldConstants.HUD_HEIGHT
        val radarW = 240f
        val radarH = 26f
        val radarX = (worldW - radarW) * 0.5f
        val radarY = barY + 13f

        val reducedMotion = sim.progress.settings.reducedMotion || buildInfo.systemReducedMotionProvider()
        val lowFuelBlink = hud.lowFuelAlert && (reducedMotion || ((uiTime * 6f).toInt() and 1) == 0)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SURFACE_HUD
        shapes.rect(0f, barY, worldW, barH)
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.rect(0f, barY, worldW, 2f)

        // Fuel & Oil segmented bars (left side)
        if (hud.lowFuelAlert) {
            shapes.color = if (hud.fuelPercent <= 10 || lowFuelBlink) {
                GameUiPalette.ACCENT_DANGER
            } else {
                GameUiPalette.ACCENT_WARN
            }
            shapes.rect(176f, barY + 28f, 88f, 14f)
        }
        drawMeterBar(shapes, 178f, barY + 30f, 84f, 10f, hud.fuelPercent / 100f, GameUiPalette.ACCENT_PRIMARY)
        drawMeterBar(shapes, 178f, barY + 11f, 84f, 10f, hud.oilPercent / 100f, GameUiPalette.ACCENT_SUCCESS)

        // Tactical Horizontal Radar Strip (center)
        shapes.color = GameUiPalette.BG_CANVAS
        shapes.rect(radarX, radarY, radarW, radarH)
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.rect(radarX, radarY, radarW, 1.5f)
        shapes.rect(radarX, radarY + radarH - 1.5f, radarW, 1.5f)

        val ww = sim.mission.worldWidth.coerceAtLeast(1f)
        // Carrier marker (cyan; flashes danger under attack or amber beacon on low fuel)
        val carrierRx = radarX + (WorldConstants.CARRIER_CENTER_X / ww) * radarW
        shapes.color = when {
            hud.carrierUnderAttack && (reducedMotion || ((uiTime * 8f).toInt() and 1) == 0) -> GameUiPalette.ACCENT_DANGER
            hud.lowFuelAlert && lowFuelBlink -> GameUiPalette.ACCENT_WARN
            else -> GameUiPalette.ACCENT_PRIMARY
        }
        val carrierBeaconH = if (hud.lowFuelAlert && !hud.carrierUnderAttack) 10f else 7f
        shapes.rect(carrierRx - 5f, radarY + 4f, 10f, carrierBeaconH)

        // Islands (amber intact / emerald cleared)
        for (isl in sim.islands) {
            val ix0 = radarX + (isl.startX / ww) * radarW
            val iw = (((isl.endX - isl.startX) / ww) * radarW).coerceAtLeast(5f)
            shapes.color = if (isl.cleared) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.ACCENT_WARN
            shapes.rect(ix0, radarY + 4f, iw, 6f)
        }

        // Ships (red pips)
        for (ship in sim.ships) {
            if (ship.sunk) continue
            val sx = radarX + (ship.x / ww) * radarW
            shapes.color = GameUiPalette.ACCENT_DANGER
            shapes.rect(sx - 3f, radarY + 4f, 6f, 5f)
        }

        // Enemy aircraft / Kate raiders
        for (ep in sim.enemyPlanes) {
            if (!ep.alive) continue
            val ex = radarX + (ep.x / ww) * radarW
            val ey = radarY + 12f + (ep.y / WorldConstants.VIRTUAL_H) * 10f
            shapes.color = GameUiPalette.ACCENT_DANGER
            shapes.circle(ex, ey, if (ep.kind.name.startsWith("KATE")) 3.5f else 2.2f, 8)
        }

        // Player Hellhawk (crisp white pip)
        val px = radarX + (sim.player.x / ww) * radarW
        val py = radarY + 11f + (sim.player.y / WorldConstants.VIRTUAL_H) * 11f
        shapes.color = GameUiPalette.TEXT_PRIMARY
        shapes.circle(px, py, 3.2f, 8)

        // Hellhawk life icons (right of radar)
        val livesStartX = radarX + radarW + 18f
        for (i in 0 until hud.lives.coerceAtMost(WorldConstants.MAX_LIVES)) {
            val lx = livesStartX + i * 20f
            val ly = barY + 26f
            shapes.color = GameUiPalette.ACCENT_PRIMARY
            shapes.triangle(lx, ly - 4f, lx + 14f, ly, lx, ly + 4f)
        }

        // Pause button (>= 48 u target) with crisp two-bar pause glyph
        GameUiPrimitives.drawButtonFilled(shapes, pauseBtnRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 10f)
        ControlIcons.drawPauseIcon(
            shapes = shapes,
            cx = pauseBtnRect.x + pauseBtnRect.w * 0.5f,
            cy = pauseBtnRect.y + pauseBtnRect.h * 0.5f,
            color = GameUiPalette.TEXT_PRIMARY,
            scale = 1.0f,
        )
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, String.format("%06d", hud.score), 14f, barY + 35f, 0.46f, GameUiPalette.TEXT_PRIMARY)
        val rankTag = "${hud.rank.shortTitle}${if (hud.tour > 1) " T${hud.tour}" else ""}"
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, rankTag, 14f, barY + 15f, 0.36f, GameUiPalette.ACCENT_PRIMARY)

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
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "FUEL", 132f, barY + 35f, 0.34f, fuelLabelCol)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "OIL", 132f, barY + 15f, 0.34f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, percentLabels[hud.fuelPercent.coerceIn(0, 100)], 268f, barY + 35f, 0.32f, fuelPctCol)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, percentLabels[hud.oilPercent.coerceIn(0, 100)], 268f, barY + 15f, 0.32f, oilPctCol)

        val carrierCol = if (hud.carrierUnderAttack) GameUiPalette.ACCENT_DANGER else GameUiPalette.TEXT_SECONDARY
        val carrierLabel = if (hud.carrierUnderAttack) "CV-9 UNDER ATTACK!" else "CV-9 ${hud.carrierHullPercent}% | ${hud.flightMode.shortTag}"
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, carrierLabel, worldW * 0.5f, barY + 44f, 0.30f, carrierCol)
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
        val cw = 640f
        val ch = 416f
        val cx = (worldW - cw) * 0.5f
        val cy = (WorldConstants.VIRTUAL_H - ch) * 0.5f
        cardRect.set(cx, cy, cw, ch)

        arcadeCardRect.set(cx + 24f, cy + 128f, 286f, 168f)
        classicCardRect.set(cx + cw - 310f, cy + 128f, 286f, 168f)
        launchBtnRect.set(cx + 24f, cy + 68f, cw - 48f, 48f)
        briefBtnRect.set(cx + 24f, cy + 14f, 286f, 48f)
        settingsBtnRect.set(cx + cw - 310f, cy + 14f, 286f, 48f)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, WorldConstants.VIRTUAL_H, cardRect, GameUiPalette.ACCENT_PRIMARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        val arcSelected = pendingFlightMode == FlightMode.ARCADE_ASSIST
        GameUiPrimitives.drawButtonFilled(
            shapes, arcadeCardRect, GameUiPalette.SURFACE_ELEVATED,
            if (arcSelected) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.BORDER_SUBTLE, 12f,
        )
        GameUiPrimitives.drawButtonFilled(
            shapes, classicCardRect, GameUiPalette.SURFACE_ELEVATED,
            if (!arcSelected) GameUiPalette.ACCENT_WARN else GameUiPalette.BORDER_SUBTLE, 12f,
        )
        GameUiPrimitives.drawButtonFilled(shapes, launchBtnRect, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, briefBtnRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, settingsBtnRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CARRIER FURY", cx + cw * 0.5f, cy + ch - 34f, 0.86f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "F6F HELLHAWK OPS - CV-9 USS DAUNTLESS", cx + cw * 0.5f, cy + ch - 70f, 0.38f, GameUiPalette.ACCENT_PRIMARY)

        // Arcade Assist Card
        val ax = arcadeCardRect.x + arcadeCardRect.w * 0.5f
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "ARCADE ASSIST", ax, arcadeCardRect.y + 140f, 0.50f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Recommended Default", ax, arcadeCardRect.y + 114f, 0.34f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Wide Arrest + LSO Glide Cue", ax, arcadeCardRect.y + 88f, 0.34f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Bomb-Sight Pip + Stall Help", ax, arcadeCardRect.y + 66f, 0.34f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "BEST: ${progress.arcadeHighScore} (${progress.bestRankFor(FlightMode.ARCADE_ASSIST).shortTitle})", ax, arcadeCardRect.y + 26f, 0.36f, GameUiPalette.TEXT_PRIMARY)

        // Classic Amiga Card
        val kx = classicCardRect.x + classicCardRect.w * 0.5f
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CLASSIC AMIGA", kx, classicCardRect.y + 140f, 0.50f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "1990 Hardcore Envelope", kx, classicCardRect.y + 114f, 0.34f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Strict Arrest + No Bomb Pip", kx, classicCardRect.y + 88f, 0.34f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Sharp Stall + +20% Fuel Burn", kx, classicCardRect.y + 66f, 0.34f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "BEST: ${progress.classicHighScore} (${progress.bestRankFor(FlightMode.CLASSIC_AMIGA).shortTitle})", kx, classicCardRect.y + 26f, 0.36f, GameUiPalette.TEXT_PRIMARY)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "LAUNCH SORTIE (${pendingFlightMode.shortTag})", cx + cw * 0.5f, launchBtnRect.y + 24f, 0.52f, GameUiPalette.TEXT_ON_ACCENT)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FLIGHT BRIEF", briefBtnRect.x + briefBtnRect.w * 0.5f, briefBtnRect.y + 24f, 0.44f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SETTINGS", settingsBtnRect.x + settingsBtnRect.w * 0.5f, settingsBtnRect.y + 24f, 0.44f, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun renderHangarOverlay(batch: SpriteBatch, shapes: ShapeRenderer, sim: SortieSimulation, hud: HudSnapshot) {
        val cw = 640f
        val ch = 400f
        val cx = (worldW - cw) * 0.5f
        val cy = (WorldConstants.HUD_BOTTOM_Y - ch) * 0.5f
        cardRect.set(cx, cy, cw, ch)

        val cardW = 186f
        bombCardRect.set(cx + 24f, cy + 92f, cardW, 180f)
        rocketCardRect.set(cx + 227f, cy + 92f, cardW, 180f)
        torpedoCardRect.set(cx + 430f, cy + 92f, cardW, 180f)
        takeoffBtnRect.set(cx + 24f, cy + 20f, cw - 48f, 52f)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, WorldConstants.HUD_BOTTOM_Y, cardRect, GameUiPalette.ACCENT_PRIMARY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        drawOrdnanceCard(shapes, bombCardRect, OrdnanceType.BOMBS, selectedOrdnance == OrdnanceType.BOMBS)
        drawOrdnanceCard(shapes, rocketCardRect, OrdnanceType.ROCKETS, selectedOrdnance == OrdnanceType.ROCKETS)
        drawOrdnanceCard(shapes, torpedoCardRect, OrdnanceType.TORPEDO, selectedOrdnance == OrdnanceType.TORPEDO)
        GameUiPrimitives.drawButtonFilled(shapes, takeoffBtnRect, GameUiPalette.ACCENT_SUCCESS, null, 12f)
        shapes.end()

        batch.begin()
        val trap = hud.lastTrapSummary
        if (trap != null) {
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "WIRE TRAPPED - REFUELED & REPAIRED", cx + cw * 0.5f, cy + ch - 30f, 0.54f, GameUiPalette.ACCENT_SUCCESS)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FUEL ${trap.fuelBeforePercent}%->100%  |  OIL ${trap.oilBeforePercent}%->100%  |  HULL 100%  |  MG 600", cx + cw * 0.5f, cy + ch - 62f, 0.34f, GameUiPalette.ACCENT_PRIMARY)
        } else {
            val tourStr = if (sim.mission.tour > 1) " (TOUR ${sim.mission.tour})" else ""
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HANGAR DECK - ${hud.rank.title.uppercase()}$tourStr", cx + cw * 0.5f, cy + ch - 30f, 0.62f, GameUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FUEL 100%  |  OIL 100%  |  HULL 100%  |  MG 600 RDS", cx + cw * 0.5f, cy + ch - 62f, 0.36f, GameUiPalette.ACCENT_SUCCESS)
        }
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "TARGETS: ${hud.islandsRemaining} ISLANDS  -  ${hud.bunkersRemaining} BUNKERS  -  ${hud.shipsRemaining} SHIPS", cx + cw * 0.5f, cy + ch - 88f, 0.36f, GameUiPalette.ACCENT_WARN)

        drawOrdnanceLabels(batch, bombCardRect, "15x BOMBS", "100-lb Gravity", "Barracks / Decks", "Arcade Sight Pip")
        drawOrdnanceLabels(batch, rocketCardRect, "8x ROCKETS", "5-inch AP", "Cracks Bunkers", "Fast AA Kill")
        drawOrdnanceLabels(batch, torpedoCardRect, "1x TORPEDO", "Mark-13 Naval", "Drop Alt <= 155", "Sinks Warships")

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "TAKE OFF (${selectedOrdnance.label.uppercase()})", cx + cw * 0.5f, takeoffBtnRect.y + 26f, 0.50f, GameUiPalette.TEXT_ON_ACCENT)
        batch.end()
    }

    private fun drawOrdnanceCard(shapes: ShapeRenderer, rect: HitRect, ordnance: OrdnanceType, selected: Boolean) {
        GameUiPrimitives.drawButtonFilled(
            shapes, rect, GameUiPalette.SURFACE_ELEVATED,
            if (selected) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.BORDER_SUBTLE, 12f,
        )
        // Circular icon badge matching the in-flight ORD control button
        val badgeCx = rect.x + rect.w * 0.5f
        val badgeCy = rect.y + 145f
        val badgeR = 23f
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
        val mx = r.x + r.w * 0.5f
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, title, mx, r.y + 104f, 0.42f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, l1, mx, r.y + 76f, 0.34f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, l2, mx, r.y + 50f, 0.33f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, l3, mx, r.y + 24f, 0.31f, GameUiPalette.ACCENT_WARN)
    }

    private fun renderPauseOverlay(batch: SpriteBatch, shapes: ShapeRenderer, hud: HudSnapshot) {
        val cw = 420f
        val ch = 360f
        val cx = (worldW - cw) * 0.5f
        val cy = (WorldConstants.HUD_BOTTOM_Y - ch) * 0.5f
        cardRect.set(cx, cy, cw, ch)

        modalBtn1.set(cx + 24f, cy + 206f, cw - 48f, 48f)
        modalBtn2.set(cx + 24f, cy + 146f, cw - 48f, 48f)
        modalBtn3.set(cx + 24f, cy + 86f, cw - 48f, 48f)
        modalBtn4.set(cx + 24f, cy + 26f, cw - 48f, 48f)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, WorldConstants.HUD_BOTTOM_Y, cardRect, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn1, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn2, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn3, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn4, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SORTIE PAUSED", cx + cw * 0.5f, cy + ch - 38f, 0.70f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "${hud.rank.title}  |  SCORE ${hud.score}", cx + cw * 0.5f, cy + ch - 76f, 0.40f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESUME", cx + cw * 0.5f, modalBtn1.y + 24f, 0.48f, GameUiPalette.TEXT_ON_ACCENT)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESTART CAMPAIGN", cx + cw * 0.5f, modalBtn2.y + 24f, 0.44f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SETTINGS", cx + cw * 0.5f, modalBtn3.y + 24f, 0.44f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "MAIN MENU", cx + cw * 0.5f, modalBtn4.y + 24f, 0.44f, GameUiPalette.TEXT_SECONDARY)
        batch.end()
    }

    private fun renderMissionCompleteOverlay(batch: SpriteBatch, shapes: ShapeRenderer, hud: HudSnapshot) {
        val summary = hud.missionClearSummary
        val cw = 420f
        val ch = 356f
        val cx = (worldW - cw) * 0.5f
        val cy = (WorldConstants.HUD_BOTTOM_Y - ch) * 0.5f
        cardRect.set(cx, cy, cw, ch)
        modalBtn1.set(cx + 24f, cy + 84f, cw - 48f, 50f)
        modalBtn2.set(cx + 24f, cy + 24f, cw - 48f, 48f)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, WorldConstants.HUD_BOTTOM_Y, cardRect, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn1, GameUiPalette.ACCENT_SUCCESS, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn2, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RANK PROMOTION!", cx + cw * 0.5f, cy + ch - 36f, 0.72f, GameUiPalette.ACCENT_SUCCESS)
        if (summary != null) {
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PROMOTED TO ${summary.nextRank.title.uppercase()}", cx + cw * 0.5f, cy + ch - 76f, 0.46f, GameUiPalette.ACCENT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RANK BONUS: +${summary.rankBonus}", cx + cw * 0.5f, cy + ch - 118f, 0.38f, GameUiPalette.TEXT_PRIMARY)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PLANES: +${summary.livesBonus}  |  CV-9: +${summary.carrierBonus}", cx + cw * 0.5f, cy + ch - 146f, 0.36f, GameUiPalette.TEXT_SECONDARY)
            val lifeTxt = if (summary.grantedExtraLife) "+1 RESERVE HELLHAWK AWARDED!" else "TOTAL SCORE: ${hud.score}"
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, lifeTxt, cx + cw * 0.5f, cy + ch - 180f, 0.38f, GameUiPalette.ACCENT_WARN)
        }
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "NEXT SORTIE", cx + cw * 0.5f, modalBtn1.y + 25f, 0.50f, GameUiPalette.TEXT_ON_ACCENT)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "MAIN MENU", cx + cw * 0.5f, modalBtn2.y + 24f, 0.44f, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun renderGameOverOverlay(batch: SpriteBatch, shapes: ShapeRenderer, hud: HudSnapshot) {
        val cw = 420f
        val ch = 326f
        val cx = (worldW - cw) * 0.5f
        val cy = (WorldConstants.HUD_BOTTOM_Y - ch) * 0.5f
        cardRect.set(cx, cy, cw, ch)
        modalBtn1.set(cx + 24f, cy + 84f, cw - 48f, 50f)
        modalBtn2.set(cx + 24f, cy + 24f, cw - 48f, 48f)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, WorldConstants.HUD_BOTTOM_Y, cardRect, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn1, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, modalBtn2, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SORTIE ENDED", cx + cw * 0.5f, cy + ch - 38f, 0.72f, GameUiPalette.ACCENT_DANGER)
        val sub = if (hud.carrierHullPercent <= 0) "USS DAUNTLESS LOST AT SEA" else "ALL F6F HELLHAWKS LOST"
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, sub, cx + cw * 0.5f, cy + ch - 76f, 0.38f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SCORE: ${hud.score}   BEST: ${hud.highScore}", cx + cw * 0.5f, cy + ch - 118f, 0.44f, GameUiPalette.TEXT_PRIMARY)
        if (hud.isNewBest) {
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "NEW BEST!", cx + cw * 0.5f, cy + ch - 152f, 0.48f, GameUiPalette.ACCENT_SUCCESS)
        } else {
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "${hud.rank.title} (${hud.flightMode.shortTag})", cx + cw * 0.5f, cy + ch - 152f, 0.38f, GameUiPalette.ACCENT_WARN)
        }
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PLAY AGAIN", cx + cw * 0.5f, modalBtn1.y + 25f, 0.50f, GameUiPalette.TEXT_ON_ACCENT)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "MAIN MENU", cx + cw * 0.5f, modalBtn2.y + 24f, 0.44f, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun renderSettingsSheet(batch: SpriteBatch, shapes: ShapeRenderer, s: SettingsData) {
        val cw = 640f
        val ch = 432f
        val cx = (worldW - cw) * 0.5f
        val cy = (WorldConstants.VIRTUAL_H - ch) * 0.5f
        cardRect.set(cx, cy, cw, ch)

        val colW = 286f
        val col1X = cx + 24f
        val col2X = cx + cw - 24f - colW
        val rowH = 50f

        setSfxRect.set(col1X, cy + 286f, colW, rowH)
        setMusicRect.set(col1X, cy + 226f, colW, rowH)
        setHapticsRect.set(col1X, cy + 166f, colW, rowH)
        setDefaultModeRect.set(col2X, cy + 286f, colW, rowH)
        setInvertPitchRect.set(col2X, cy + 226f, colW, rowH)
        setReducedMotionRect.set(col2X, cy + 166f, colW, rowH)

        setResetScoresRect.set(col1X, cy + 88f, colW, rowH)
        setAboutRect.set(col2X, cy + 88f, colW, rowH)
        setCloseRect.set(cx + 24f, cy + 20f, cw - 48f, 50f)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, WorldConstants.VIRTUAL_H, cardRect, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (r in listOf(setSfxRect, setMusicRect, setHapticsRect, setDefaultModeRect, setInvertPitchRect, setReducedMotionRect, setAboutRect)) {
            GameUiPrimitives.drawButtonFilled(shapes, r, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 12f)
        }
        GameUiPrimitives.drawButtonFilled(shapes, setResetScoresRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_DANGER, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, setCloseRect, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SETTINGS", cx + cw * 0.5f, cy + ch - 30f, 0.72f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "AUDIO & FEEDBACK", col1X, cy + 354f, 0.36f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "FLIGHT & ACCESSIBILITY", col2X, cy + 354f, 0.36f, GameUiPalette.ACCENT_PRIMARY)

        drawToggleRow(batch, setSfxRect, "Sound Effects", if (s.soundEnabled) "ON" else "OFF", s.soundEnabled)
        drawToggleRow(batch, setMusicRect, "Music", s.musicMode.label, s.musicMode != MusicMode.OFF)
        drawToggleRow(batch, setHapticsRect, "Haptics", if (s.hapticsEnabled) "ON" else "OFF", s.hapticsEnabled)
        drawToggleRow(batch, setDefaultModeRect, "Default Mode", s.defaultFlightMode.shortTag, true)
        drawToggleRow(batch, setInvertPitchRect, "Invert Pitch", if (s.invertPitch) "ON" else "OFF", s.invertPitch)
        drawToggleRow(batch, setReducedMotionRect, "Reduced Motion", if (s.reducedMotion) "ON" else "OFF", s.reducedMotion)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET HIGH SCORES", setResetScoresRect.x + setResetScoresRect.w * 0.5f, setResetScoresRect.y + 25f, 0.40f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "ABOUT CARRIER FURY", setAboutRect.x + setAboutRect.w * 0.5f, setAboutRect.y + 25f, 0.40f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "DONE", cx + cw * 0.5f, setCloseRect.y + 25f, 0.50f, GameUiPalette.TEXT_ON_ACCENT)
        batch.end()
    }

    private fun drawToggleRow(batch: SpriteBatch, r: HitRect, label: String, value: String, active: Boolean) {
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, label, r.x + 14f, r.y + r.h * 0.5f, 0.38f, GameUiPalette.TEXT_PRIMARY)
        val col = if (active) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY
        GameUiPrimitives.drawRightText(batch, sprites.font, layout, value, r.x + r.w - 14f, r.y + r.h * 0.5f, 0.38f, col)
    }

    private fun renderConfirmResetSheet(batch: SpriteBatch, shapes: ShapeRenderer) {
        val cw = 420f
        val ch = 220f
        val cx = (worldW - cw) * 0.5f
        val cy = (WorldConstants.VIRTUAL_H - ch) * 0.5f
        cardRect.set(cx, cy, cw, ch)
        confirmCancelRect.set(cx + 24f, cy + 24f, 178f, 50f)
        confirmResetRect.set(cx + cw - 202f, cy + 24f, 178f, 50f)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, WorldConstants.VIRTUAL_H, cardRect, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, confirmCancelRect, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, confirmResetRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_DANGER, 12f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET HIGH SCORES?", cx + cw * 0.5f, cy + ch - 42f, 0.58f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Clears Arcade & Classic records.", cx + cw * 0.5f, cy + ch - 94f, 0.40f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CANCEL", confirmCancelRect.x + 89f, confirmCancelRect.y + 25f, 0.46f, GameUiPalette.TEXT_ON_ACCENT)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET", confirmResetRect.x + 89f, confirmResetRect.y + 25f, 0.46f, GameUiPalette.ACCENT_DANGER)
        batch.end()
    }

    private fun renderFlightBriefSheet(batch: SpriteBatch, shapes: ShapeRenderer) {
        val cw = 600f
        val ch = 382f
        val cx = (worldW - cw) * 0.5f
        val cy = (WorldConstants.VIRTUAL_H - ch) * 0.5f
        cardRect.set(cx, cy, cw, ch)
        sheetCloseRect.set(cx + 24f, cy + 22f, cw - 48f, 48f)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, WorldConstants.VIRTUAL_H, cardRect, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, sheetCloseRect, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FLIGHT BRIEFING", cx + cw * 0.5f, cy + ch - 34f, 0.66f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "1. TAKEOFF: Push throttle right & pitch nose up (+6 deg).", cx + 28f, cy + ch - 84f, 0.36f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "2. FLIP: Tap FLIP anytime for a 0.38s dogfight turnaround.", cx + 28f, cy + ch - 118f, 0.36f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "3. ORDNANCE: Bombs flatten bases; Rockets crack Bunkers;", cx + 28f, cy + ch - 152f, 0.36f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "   Torpedo must drop low (<= 155 alt) to sink warships.", cx + 28f, cy + ch - 180f, 0.36f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "4. CLOUDS & DEFENSE: Fly high clouds (430-480) to dodge", cx + 28f, cy + ch - 214f, 0.36f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "   flak; intercept Kate bombers before torpedoes hit CV-9!", cx + 28f, cy + ch - 242f, 0.36f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "5. REFUEL & REARM: Land on CV-9 to refill fuel, oil & hull.", cx + 28f, cy + ch - 276f, 0.36f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "GOT IT", cx + cw * 0.5f, sheetCloseRect.y + 24f, 0.48f, GameUiPalette.TEXT_ON_ACCENT)
        batch.end()
    }

    private fun renderAboutSheet(batch: SpriteBatch, shapes: ShapeRenderer) {
        val cw = 480f
        val ch = 360f
        val cx = (worldW - cw) * 0.5f
        val cy = (WorldConstants.VIRTUAL_H - ch) * 0.5f
        cardRect.set(cx, cy, cw, ch)
        aboutRateRect.set(cx + 24f, cy + 22f, 210f, 48f)
        sheetCloseRect.set(cx + 24f + 210f + 12f, cy + 22f, 210f, 48f)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, 0f, 0f, worldW, WorldConstants.VIRTUAL_H, cardRect, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx + cw * 0.5f - 148f, cy + ch - 223f, 296f, 26f, 13f, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, aboutRateRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, sheetCloseRect, GameUiPalette.ACCENT_PRIMARY, null, 12f)
        shapes.end()

        batch.begin()
        val logoSize = 96f
        batch.draw(sprites.happyPuppyLogo, cx + cw * 0.5f - logoSize * 0.5f, cy + ch - 122f, logoSize, logoSize)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CARRIER FURY", cx + cw * 0.5f, cy + ch - 146f, 0.62f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "v${buildInfo.versionName} (${buildInfo.versionCode})", cx + cw * 0.5f, cy + ch - 178f, 0.38f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Offline - Ad-free - No data collected", cx + cw * 0.5f, cy + ch - 210f, 0.38f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Happy Puppy Apps  |  MIT License", cx + cw * 0.5f, cy + ch - 242f, 0.36f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RATE ON PLAY", aboutRateRect.x + 105f, aboutRateRect.y + 24f, 0.42f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CLOSE", sheetCloseRect.x + 105f, sheetCloseRect.y + 24f, 0.48f, GameUiPalette.TEXT_ON_ACCENT)
        batch.end()
    }

    private fun renderIntroSplash(batch: SpriteBatch, shapes: ShapeRenderer, splash: StartupSplashController) {
        val bgAlpha = splash.backdropAlpha
        val fgAlpha = splash.contentAlpha
        val scale = splash.contentScale

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.setColor(GameUiPalette.BG_CANVAS.r, GameUiPalette.BG_CANVAS.g, GameUiPalette.BG_CANVAS.b, bgAlpha)
        shapes.rect(0f, 0f, worldW, WorldConstants.VIRTUAL_H)

        if (fgAlpha > 0.01f) {
            val barW = 240f
            val barH = 6f
            val bx = (worldW - barW) * 0.5f
            val by = 104f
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
            batch.draw(sprites.happyPuppyLogo, (worldW - logoSz) * 0.5f, 250f, logoSz, logoSz)
            batch.setColor(1f, 1f, 1f, 1f)

            scratchColor.set(GameUiPalette.ACCENT_PRIMARY).apply { a = fgAlpha }
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HAPPY PUPPY APPS PRESENTS", worldW * 0.5f, 218f, 0.44f, scratchColor)
            scratchColor.set(GameUiPalette.TEXT_PRIMARY).apply { a = fgAlpha }
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CARRIER FURY", worldW * 0.5f, 168f, 0.88f * scale, scratchColor)
            scratchColor.set(GameUiPalette.TEXT_SECONDARY).apply { a = fgAlpha }
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "TAP TO SKIP", worldW * 0.5f, 76f, 0.36f, scratchColor)
            batch.end()
        }
    }
}
