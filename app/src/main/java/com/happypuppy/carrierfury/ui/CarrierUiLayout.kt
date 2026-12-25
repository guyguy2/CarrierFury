package com.happypuppy.carrierfury.ui

import com.happypuppy.carrierfury.sim.WorldConstants

/**
 * Reusable axis-aligned rectangle in Y-up virtual UI coordinates (zero per-frame allocations).
 */
data class HitRect(
    var x: Float = 0f,
    var y: Float = 0f,
    var w: Float = 0f,
    var h: Float = 0f,
) {
    fun set(nx: Float, ny: Float, nw: Float, nh: Float): HitRect {
        x = nx
        y = ny
        w = nw
        h = nh
        return this
    }

    fun contains(px: Float, py: Float): Boolean =
        px >= x && px <= x + w && py >= y && py <= y + h

    val right: Float get() = x + w
    val top: Float get() = y + h
    val centerX: Float get() = x + w * 0.5f
    val centerY: Float get() = y + h * 0.5f
}

/**
 * Pure-Kotlin geometry contract for the top HUD bar and all modal overlays in Carrier Fury.
 * Recomputed only on viewport resize so `render()` performs zero allocations.
 * Zero `android.*` or `com.badlogic.gdx.*` imports so JVM unit tests verify non-overlap,
 * card containment, glyph fit, and >= 48 unit touch targets deterministically.
 */
class CarrierUiLayout(
    initialWorldWidth: Float = WorldConstants.VIRTUAL_W,
    initialWorldHeight: Float = WorldConstants.VIRTUAL_H,
    initialSafeInsets: SafeAreaInsets = SafeAreaInsets.ZERO,
) {
    var worldW: Float = initialWorldWidth
        private set
    var worldH: Float = initialWorldHeight
        private set
    var hudBottomY: Float = initialWorldHeight - WorldConstants.HUD_HEIGHT
        private set
    var safeInsets: SafeAreaInsets = initialSafeInsets
        private set

    // Top HUD bar geometry
    val pauseBtnRect = HitRect()
    val pauseBtnHitRect = HitRect()
    val hudRadarRect = HitRect()
    val hudFuelBarRect = HitRect()
    val hudFuelAlertRect = HitRect()
    val hudOilBarRect = HitRect()
    var hudScoreX: Float = 0f
        private set
    var hudMeterLabelX: Float = 0f
        private set
    var hudMeterPercentX: Float = 0f
        private set
    var hudTopRowY: Float = 0f
        private set
    var hudBottomRowY: Float = 0f
        private set
    var hudCarrierStatusY: Float = 0f
        private set
    var hudLivesStartX: Float = 0f
        private set
    var hudLivesY: Float = 0f
        private set

    // Title overlay geometry
    val titleCard = HitRect()
    val arcadeCardRect = HitRect()
    val classicCardRect = HitRect()
    val launchBtnRect = HitRect()
    val launchBtnHitRect = HitRect()
    val briefBtnRect = HitRect()
    val briefBtnHitRect = HitRect()
    val settingsBtnRect = HitRect()
    val settingsBtnHitRect = HitRect()
    var titleLogoY: Float = 0f
        private set
    var titleSubtitleY: Float = 0f
        private set

    // Hangar ordnance deck geometry
    val hangarCard = HitRect()
    val bombCardRect = HitRect()
    val rocketCardRect = HitRect()
    val torpedoCardRect = HitRect()
    val takeoffBtnRect = HitRect()
    var hangarHeaderY: Float = 0f
        private set
    var hangarStatusY: Float = 0f
        private set
    var hangarTargetsY: Float = 0f
        private set

    // Pause modal geometry
    val pauseCard = HitRect()
    val pauseResumeRect = HitRect()
    val pauseResumeHitRect = HitRect()
    val pauseRestartRect = HitRect()
    val pauseRestartHitRect = HitRect()
    val pauseSettingsRect = HitRect()
    val pauseSettingsHitRect = HitRect()
    val pauseMenuRect = HitRect()
    val pauseMenuHitRect = HitRect()
    var pauseTitleY: Float = 0f
        private set
    var pauseSubtitleY: Float = 0f
        private set

    // Mission complete modal geometry
    val missionCard = HitRect()
    val missionNextRect = HitRect()
    val missionNextHitRect = HitRect()
    val missionMenuRect = HitRect()
    val missionMenuHitRect = HitRect()
    var missionTitleY: Float = 0f
        private set
    var missionSubtitleY: Float = 0f
        private set
    var missionRankBonusY: Float = 0f
        private set
    var missionDetailBonusY: Float = 0f
        private set
    var missionFooterY: Float = 0f
        private set

    // Game over modal geometry
    val gameOverCard = HitRect()
    val gameOverPlayAgainRect = HitRect()
    val gameOverPlayAgainHitRect = HitRect()
    val gameOverMenuRect = HitRect()
    val gameOverMenuHitRect = HitRect()
    var gameOverTitleY: Float = 0f
        private set
    var gameOverSubtitleY: Float = 0f
        private set
    var gameOverScoreY: Float = 0f
        private set
    var gameOverStatusY: Float = 0f
        private set

    // Settings sheet geometry (widened 640 -> 720)
    val settingsCard = HitRect()
    val setHeaderCloseRect = HitRect()
    val setHeaderCloseHitRect = HitRect()
    val setSfxRect = HitRect()
    val setSfxHitRect = HitRect()
    val setMusicRect = HitRect()
    val setMusicHitRect = HitRect()
    val setHapticsRect = HitRect()
    val setHapticsHitRect = HitRect()
    val setDefaultModeRect = HitRect()
    val setDefaultModeHitRect = HitRect()
    val setInvertPitchRect = HitRect()
    val setInvertPitchHitRect = HitRect()
    val setReducedMotionRect = HitRect()
    val setReducedMotionHitRect = HitRect()
    val setResetScoresRect = HitRect()
    val setResetScoresHitRect = HitRect()
    val setAboutRect = HitRect()
    val setAboutHitRect = HitRect()
    val setCloseRect = HitRect()
    val setCloseHitRect = HitRect()
    val settingsNeutralRects: List<HitRect> = listOf(
        setSfxRect,
        setMusicRect,
        setHapticsRect,
        setDefaultModeRect,
        setInvertPitchRect,
        setReducedMotionRect,
        setAboutRect,
    )
    var settingsTitleY: Float = 0f
        private set
    var settingsHeaderY: Float = 0f
        private set
    var settingsCol1X: Float = 0f
        private set
    var settingsCol2X: Float = 0f
        private set

    // Confirm reset scores sheet geometry
    val confirmCard = HitRect()
    val confirmCancelRect = HitRect()
    val confirmResetRect = HitRect()
    var confirmTitleY: Float = 0f
        private set
    var confirmBodyY: Float = 0f
        private set

    // Flight brief sheet geometry
    val briefCard = HitRect()
    val briefHeaderCloseRect = HitRect()
    val briefHeaderCloseHitRect = HitRect()
    val briefCloseRect = HitRect()
    var briefTitleY: Float = 0f
        private set
    var briefTextX: Float = 0f
        private set
    val briefLineYs = FloatArray(7)

    // About sheet geometry (widened 480 -> 540, trust pill 296x26 -> 380x34)
    val aboutCard = HitRect()
    val aboutHeaderCloseRect = HitRect()
    val aboutHeaderCloseHitRect = HitRect()
    val aboutTrustPillRect = HitRect()
    val aboutRateRect = HitRect()
    val aboutCloseRect = HitRect()
    var aboutLogoY: Float = 0f
        private set
    var aboutAppNameY: Float = 0f
        private set
    var aboutVersionY: Float = 0f
        private set
    var aboutFooterY: Float = 0f
        private set

    init {
        recompute(initialWorldWidth, initialWorldHeight, initialSafeInsets)
    }

    private fun expandToMinTouch(src: HitRect, out: HitRect, minSize: Float = ControlButtonStyle.MIN_TOUCH_TARGET_UNITS) {
        val extraW = (minSize - src.w).coerceAtLeast(0f) * 0.5f
        val extraH = (minSize - src.h).coerceAtLeast(0f) * 0.5f
        out.set(src.x - extraW, src.y - extraH, src.w + extraW * 2f, src.h + extraH * 2f)
    }

    fun recompute(
        viewportWorldWidth: Float,
        viewportWorldHeight: Float = WorldConstants.VIRTUAL_H,
        insets: SafeAreaInsets = SafeAreaInsets.ZERO,
    ) {
        worldW = viewportWorldWidth.coerceAtLeast(WorldConstants.VIRTUAL_W)
        worldH = viewportWorldHeight.coerceAtLeast(WorldConstants.VIRTUAL_H)
        safeInsets = insets
        val barY = worldH - WorldConstants.HUD_HEIGHT - insets.top
        hudBottomY = barY

        // Top HUD bar (content inset away from display cutouts / edge gesture zones)
        val safeLeft = insets.left
        val safeRight = insets.right
        pauseBtnRect.set(
            ControlButtonStyle.pauseButtonLeftX(worldW, safeRight),
            barY + 2f,
            ControlButtonStyle.PAUSE_BTN_WIDTH,
            ControlButtonStyle.PAUSE_BTN_HEIGHT,
        )
        pauseBtnHitRect.set(
            pauseBtnRect.x,
            barY + WorldConstants.HUD_HEIGHT - ControlButtonStyle.PAUSE_BTN_HIT_HEIGHT,
            ControlButtonStyle.PAUSE_BTN_WIDTH,
            ControlButtonStyle.PAUSE_BTN_HIT_HEIGHT,
        )
        hudScoreX = 12f + safeLeft
        hudMeterLabelX = 96f + safeLeft
        hudTopRowY = barY + 38f
        hudBottomRowY = barY + 15.5f
        hudFuelBarRect.set(144f + safeLeft, barY + 33f, 82f, 10f)
        hudFuelAlertRect.set(142f + safeLeft, barY + 31f, 86f, 14f)
        hudOilBarRect.set(144f + safeLeft, barY + 10.5f, 82f, 10f)
        hudMeterPercentX = 234f + safeLeft

        val radarW = 240f
        val radarH = 26f
        val minRadarX = hudMeterPercentX + 58f
        val maxRadarX = (pauseBtnRect.x - 118f - radarW).coerceAtLeast(minRadarX)
        val radarX = ((worldW - radarW) * 0.5f).coerceIn(minRadarX, maxRadarX)
        hudRadarRect.set(radarX, barY + 6f, radarW, radarH)
        hudCarrierStatusY = barY + 42.5f
        hudLivesStartX = hudRadarRect.right + 18f
        hudLivesY = barY + 26f

        // Title overlay (centered in full worldH)
        val titleW = TITLE_CARD_W
        val titleH = TITLE_CARD_H
        val titleX = (worldW - titleW) * 0.5f
        val titleY = (worldH - titleH) * 0.5f
        titleCard.set(titleX, titleY, titleW, titleH)
        val titleColW = (titleW - CARD_PAD * 2f - COL_GAP) * 0.5f
        arcadeCardRect.set(titleX + CARD_PAD, titleY + 154f, titleColW, 180f)
        classicCardRect.set(titleX + CARD_PAD + titleColW + COL_GAP, titleY + 154f, titleColW, 180f)
        launchBtnRect.set(titleX + CARD_PAD, titleY + 84f, titleW - CARD_PAD * 2f, 56f)
        briefBtnRect.set(titleX + CARD_PAD, titleY + 18f, titleColW, 56f)
        settingsBtnRect.set(titleX + CARD_PAD + titleColW + COL_GAP, titleY + 18f, titleColW, 56f)
        expandToMinTouch(launchBtnRect, launchBtnHitRect)
        expandToMinTouch(briefBtnRect, briefBtnHitRect)
        expandToMinTouch(settingsBtnRect, settingsBtnHitRect)
        titleLogoY = titleCard.top - 38f
        titleSubtitleY = titleCard.top - 78f

        // Hangar ordnance deck (centered below HUD)
        val hangarW = HANGAR_CARD_W
        val hangarH = HANGAR_CARD_H
        val hangarX = (worldW - hangarW) * 0.5f
        val hangarY = (hudBottomY - hangarH) * 0.5f
        hangarCard.set(hangarX, hangarY, hangarW, hangarH)
        val ordPad = 25f
        val ordGap = 16f
        val ordW = (hangarW - ordPad * 2f - ordGap * 2f) / 3f
        bombCardRect.set(hangarX + ordPad, hangarY + 98f, ordW, 194f)
        rocketCardRect.set(bombCardRect.right + ordGap, hangarY + 98f, ordW, 194f)
        torpedoCardRect.set(rocketCardRect.right + ordGap, hangarY + 98f, ordW, 194f)
        takeoffBtnRect.set(hangarX + ordPad, hangarY + 18f, hangarW - ordPad * 2f, 64f)
        hangarHeaderY = hangarCard.top - 32f
        hangarStatusY = hangarCard.top - 70f
        hangarTargetsY = hangarCard.top - 106f

        // Pause overlay (centered below HUD)
        val pauseW = PAUSE_CARD_W
        val pauseH = PAUSE_CARD_H
        val pauseX = (worldW - pauseW) * 0.5f
        val pauseY = (hudBottomY - pauseH) * 0.5f
        pauseCard.set(pauseX, pauseY, pauseW, pauseH)
        val pauseBtnW = pauseW - CARD_PAD * 2f
        pauseResumeRect.set(pauseX + CARD_PAD, pauseY + 218f, pauseBtnW, 56f)
        pauseRestartRect.set(pauseX + CARD_PAD, pauseY + 152f, pauseBtnW, 56f)
        pauseSettingsRect.set(pauseX + CARD_PAD, pauseY + 86f, pauseBtnW, 56f)
        pauseMenuRect.set(pauseX + CARD_PAD, pauseY + 20f, pauseBtnW, 56f)
        expandToMinTouch(pauseResumeRect, pauseResumeHitRect)
        expandToMinTouch(pauseRestartRect, pauseRestartHitRect)
        expandToMinTouch(pauseSettingsRect, pauseSettingsHitRect)
        expandToMinTouch(pauseMenuRect, pauseMenuHitRect)
        pauseTitleY = pauseCard.top - 38f
        pauseSubtitleY = pauseCard.top - 78f

        // Mission complete overlay (centered below HUD)
        val mcW = MODAL_CARD_W
        val mcH = MISSION_CARD_H
        val mcX = (worldW - mcW) * 0.5f
        val mcY = (hudBottomY - mcH) * 0.5f
        missionCard.set(mcX, mcY, mcW, mcH)
        val mcBtnW = mcW - CARD_PAD * 2f
        missionNextRect.set(mcX + CARD_PAD, mcY + 88f, mcBtnW, 56f)
        missionMenuRect.set(mcX + CARD_PAD, mcY + 20f, mcBtnW, 56f)
        expandToMinTouch(missionNextRect, missionNextHitRect)
        expandToMinTouch(missionMenuRect, missionMenuHitRect)
        missionTitleY = missionCard.top - 38f
        missionSubtitleY = missionCard.top - 80f
        missionRankBonusY = missionCard.top - 124f
        missionDetailBonusY = missionCard.top - 156f
        missionFooterY = missionCard.top - 194f

        // Game over overlay (centered below HUD)
        val goW = MODAL_CARD_W
        val goH = GAME_OVER_CARD_H
        val goX = (worldW - goW) * 0.5f
        val goY = (hudBottomY - goH) * 0.5f
        gameOverCard.set(goX, goY, goW, goH)
        val goBtnW = goW - CARD_PAD * 2f
        gameOverPlayAgainRect.set(goX + CARD_PAD, goY + 88f, goBtnW, 56f)
        gameOverMenuRect.set(goX + CARD_PAD, goY + 20f, goBtnW, 56f)
        expandToMinTouch(gameOverPlayAgainRect, gameOverPlayAgainHitRect)
        expandToMinTouch(gameOverMenuRect, gameOverMenuHitRect)
        gameOverTitleY = gameOverCard.top - 38f
        gameOverSubtitleY = gameOverCard.top - 80f
        gameOverScoreY = gameOverCard.top - 124f
        gameOverStatusY = gameOverCard.top - 164f

        // Settings sheet (widened 640 -> 720, rows 56u visual / 64u disjoint touch targets)
        val setW = SETTINGS_CARD_W
        val setH = SETTINGS_CARD_H
        val setX = (worldW - setW) * 0.5f
        val setY = (worldH - setH) * 0.5f
        settingsCard.set(setX, setY, setW, setH)
        val setColW = (setW - CARD_PAD * 2f - COL_GAP) * 0.5f
        settingsCol1X = setX + CARD_PAD
        settingsCol2X = setX + CARD_PAD + setColW + COL_GAP
        val rowH = 56f
        setSfxRect.set(settingsCol1X, setY + 288f, setColW, rowH)
        setMusicRect.set(settingsCol1X, setY + 222f, setColW, rowH)
        setHapticsRect.set(settingsCol1X, setY + 156f, setColW, rowH)
        setDefaultModeRect.set(settingsCol2X, setY + 288f, setColW, rowH)
        setInvertPitchRect.set(settingsCol2X, setY + 222f, setColW, rowH)
        setReducedMotionRect.set(settingsCol2X, setY + 156f, setColW, rowH)
        setResetScoresRect.set(settingsCol1X, setY + 84f, setColW, rowH)
        setAboutRect.set(settingsCol2X, setY + 84f, setColW, rowH)
        setCloseRect.set(setX + CARD_PAD, setY + 18f, setW - CARD_PAD * 2f, rowH)
        setHeaderCloseRect.set(
            settingsCard.right - HEADER_CLOSE_INSET - HEADER_CLOSE_SIZE,
            settingsCard.top - HEADER_CLOSE_INSET - HEADER_CLOSE_SIZE,
            HEADER_CLOSE_SIZE,
            HEADER_CLOSE_SIZE,
        )
        expandToMinTouch(setSfxRect, setSfxHitRect)
        expandToMinTouch(setMusicRect, setMusicHitRect)
        expandToMinTouch(setHapticsRect, setHapticsHitRect)
        expandToMinTouch(setDefaultModeRect, setDefaultModeHitRect)
        expandToMinTouch(setInvertPitchRect, setInvertPitchHitRect)
        expandToMinTouch(setReducedMotionRect, setReducedMotionHitRect)
        expandToMinTouch(setResetScoresRect, setResetScoresHitRect)
        expandToMinTouch(setAboutRect, setAboutHitRect)
        expandToMinTouch(setCloseRect, setCloseHitRect)
        expandToMinTouch(setHeaderCloseRect, setHeaderCloseHitRect)
        settingsTitleY = settingsCard.top - 40f
        settingsHeaderY = setY + 370f

        // Confirm reset scores sheet
        val cfgW = MODAL_CARD_W
        val cfgH = CONFIRM_CARD_H
        val cfgX = (worldW - cfgW) * 0.5f
        val cfgY = (worldH - cfgH) * 0.5f
        confirmCard.set(cfgX, cfgY, cfgW, cfgH)
        val cfgBtnW = (cfgW - CARD_PAD * 2f - COL_GAP) * 0.5f
        confirmCancelRect.set(cfgX + CARD_PAD, cfgY + 22f, cfgBtnW, 64f)
        confirmResetRect.set(cfgX + CARD_PAD + cfgBtnW + COL_GAP, cfgY + 22f, cfgBtnW, 64f)
        confirmTitleY = confirmCard.top - 42f
        confirmBodyY = confirmCard.top - 98f

        // Flight brief sheet
        val brW = BRIEF_CARD_W
        val brH = BRIEF_CARD_H
        val brX = (worldW - brW) * 0.5f
        val brY = (worldH - brH) * 0.5f
        briefCard.set(brX, brY, brW, brH)
        briefHeaderCloseRect.set(
            briefCard.right - HEADER_CLOSE_INSET - HEADER_CLOSE_SIZE,
            briefCard.top - HEADER_CLOSE_INSET - HEADER_CLOSE_SIZE,
            HEADER_CLOSE_SIZE,
            HEADER_CLOSE_SIZE,
        )
        expandToMinTouch(briefHeaderCloseRect, briefHeaderCloseHitRect)
        briefCloseRect.set(brX + CARD_PAD, brY + 20f, brW - CARD_PAD * 2f, 64f)
        briefTitleY = briefCard.top - 36f
        briefTextX = brX + 28f
        briefLineYs[0] = briefCard.top - 84f
        briefLineYs[1] = briefCard.top - 120f
        briefLineYs[2] = briefCard.top - 156f
        briefLineYs[3] = briefCard.top - 186f
        briefLineYs[4] = briefCard.top - 222f
        briefLineYs[5] = briefCard.top - 252f
        briefLineYs[6] = briefCard.top - 288f

        // About sheet (widened 480 -> 540, trust pill 296x26 -> 380x34)
        val abW = ABOUT_CARD_W
        val abH = ABOUT_CARD_H
        val abX = (worldW - abW) * 0.5f
        val abY = (worldH - abH) * 0.5f
        aboutCard.set(abX, abY, abW, abH)
        aboutHeaderCloseRect.set(
            aboutCard.right - HEADER_CLOSE_INSET - HEADER_CLOSE_SIZE,
            aboutCard.top - HEADER_CLOSE_INSET - HEADER_CLOSE_SIZE,
            HEADER_CLOSE_SIZE,
            HEADER_CLOSE_SIZE,
        )
        expandToMinTouch(aboutHeaderCloseRect, aboutHeaderCloseHitRect)
        val abBtnW = (abW - CARD_PAD * 2f - COL_GAP) * 0.5f
        aboutRateRect.set(abX + CARD_PAD, abY + 20f, abBtnW, 64f)
        aboutCloseRect.set(abX + CARD_PAD + abBtnW + COL_GAP, abY + 20f, abBtnW, 64f)
        aboutLogoY = aboutCard.top - 104f
        aboutAppNameY = aboutCard.top - 128f
        aboutVersionY = aboutCard.top - 162f
        aboutTrustPillRect.set(
            aboutCard.centerX - ABOUT_TRUST_PILL_W * 0.5f,
            aboutCard.top - 221f,
            ABOUT_TRUST_PILL_W,
            ABOUT_TRUST_PILL_H,
        )
        aboutFooterY = aboutCard.top - 250f
    }

    companion object {
        const val CARD_PAD = 24f
        const val COL_GAP = 16f

        const val TITLE_CARD_W = 700f
        const val TITLE_CARD_H = 456f

        const val HANGAR_CARD_W = 700f
        const val HANGAR_CARD_H = 434f

        const val PAUSE_CARD_W = 460f
        const val PAUSE_CARD_H = 408f

        const val MODAL_CARD_W = 460f
        const val MISSION_CARD_H = 398f
        const val GAME_OVER_CARD_H = 370f
        const val CONFIRM_CARD_H = 252f

        const val SETTINGS_CARD_W = 720f
        const val SETTINGS_CARD_H = 492f
        const val SETTINGS_ROW_INSET = 14f
        const val SETTINGS_ICON_CENTER_OFFSET = 24f
        const val SETTINGS_ICON_TEXT_LEFT = 42f
        const val SETTINGS_TOGGLE_SWITCH_W = 44f
        const val HEADER_CLOSE_SIZE = 52f
        const val HEADER_CLOSE_INSET = 12f

        const val BRIEF_CARD_W = 660f
        const val BRIEF_CARD_H = 412f

        const val ABOUT_CARD_W = 540f
        const val ABOUT_CARD_H = 380f
        const val ABOUT_LOGO_SIZE = 84f
        const val ABOUT_TRUST_PILL_W = 380f
        const val ABOUT_TRUST_PILL_H = 34f

        // Ordnance card internal Y offsets relative to card.y (card height = 194)
        const val ORD_BADGE_OFFSET_Y = 158f
        const val ORD_BADGE_RADIUS = 22f
        const val ORD_TITLE_OFFSET_Y = 114f
        const val ORD_LINE1_OFFSET_Y = 84f
        const val ORD_LINE2_OFFSET_Y = 54f
        const val ORD_LINE3_OFFSET_Y = 24f

        // Title mode card internal Y offsets relative to card.y (card height = 180)
        const val MODE_HEADER_OFFSET_Y = 150f
        const val MODE_TAG_OFFSET_Y = 120f
        const val MODE_FEATURE1_OFFSET_Y = 90f
        const val MODE_FEATURE2_OFFSET_Y = 62f
        const val MODE_BEST_OFFSET_Y = 26f
    }
}
