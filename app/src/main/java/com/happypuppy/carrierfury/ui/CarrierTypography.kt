package com.happypuppy.carrierfury.ui

/**
 * Pure-Kotlin typography scale tokens for `arcade_ui.fnt` (`size=36`, ExtendViewport 960x540).
 * Every scale stays `<= 1.00f` so bitmap glyphs always downsample crisply with Linear filtering
 * and sub-pixel positioning (`setUseIntegerPositions(false)`).
 * Zero `android.*` or `com.badlogic.gdx.*` imports so JVM unit tests verify scales and glyph fit.
 */
object CarrierTypography {
    const val ARCADE_FONT_EM_SIZE = 36f
    const val ARCADE_FONT_CAP_HEIGHT = 27f
    const val ARCADE_FONT_DESCENT = 8f
    const val MAX_CRISP_SCALE = 1.00f
    const val MIN_TOUCH_TARGET = 48f

    // Top HUD bar
    const val HUD_SCORE = 0.50f
    const val HUD_RANK = 0.42f
    const val HUD_METER_LABEL = 0.42f
    const val HUD_METER_PERCENT = 0.40f
    const val HUD_CARRIER_STATUS = 0.40f

    // Title overlay
    const val TITLE_LOGO = 0.86f
    const val TITLE_SUBTITLE = 0.44f
    const val TITLE_MODE_HEADER = 0.54f
    const val TITLE_MODE_BODY = 0.42f
    const val TITLE_MODE_BEST = 0.44f

    // Hangar ordnance deck
    const val HANGAR_HEADER = 0.60f
    const val HANGAR_STATUS = 0.42f
    const val HANGAR_TARGETS = 0.42f
    const val HANGAR_ORD_TITLE = 0.48f
    const val HANGAR_ORD_LINE = 0.42f

    // Settings modal
    const val SETTINGS_TITLE = 0.72f
    const val SETTINGS_SECTION_HEADER = 0.44f
    const val SETTINGS_ROW = 0.54f
    const val SETTINGS_SECONDARY_BTN = 0.50f

    // About modal
    const val ABOUT_APP_NAME = 0.72f
    const val ABOUT_VERSION = 0.46f
    const val ABOUT_TRUST = 0.46f
    const val ABOUT_FOOTER = 0.44f
    const val ABOUT_RATE_BTN = 0.50f
    const val ABOUT_CLOSE_BTN = 0.56f

    // Flight brief modal
    const val BRIEF_TITLE = 0.70f
    const val BRIEF_BODY = 0.44f

    // Shared modal headers, body, and buttons (Pause, Confirm, Mission Complete, Game Over)
    const val MODAL_TITLE = 0.72f
    const val CONFIRM_TITLE = 0.64f
    const val MODAL_SUBTITLE = 0.48f
    const val MODAL_BODY = 0.44f
    const val PRIMARY_CTA = 0.58f
    const val SECONDARY_BTN = 0.50f
    const val CONFIRM_BTN = 0.52f

    // Intro splash
    const val SPLASH_PRESENTS = 0.46f
    const val SPLASH_TITLE = 0.88f
    const val SPLASH_SKIP = 0.42f

    // In-flight touch controls & world banners
    const val CONTROL_MG_AMMO = 0.42f
    const val CONTROL_ORD_AMMO = 0.44f
    const val WORLD_POPUP = 0.46f
    const val WORLD_CARRIER_CUE = 0.42f
    const val WORLD_BANNER = 0.56f
    const val WORLD_LSO = 0.52f

    val allScaleTokens: Map<String, Float> = mapOf(
        "HUD_SCORE" to HUD_SCORE,
        "HUD_RANK" to HUD_RANK,
        "HUD_METER_LABEL" to HUD_METER_LABEL,
        "HUD_METER_PERCENT" to HUD_METER_PERCENT,
        "HUD_CARRIER_STATUS" to HUD_CARRIER_STATUS,
        "TITLE_LOGO" to TITLE_LOGO,
        "TITLE_SUBTITLE" to TITLE_SUBTITLE,
        "TITLE_MODE_HEADER" to TITLE_MODE_HEADER,
        "TITLE_MODE_BODY" to TITLE_MODE_BODY,
        "TITLE_MODE_BEST" to TITLE_MODE_BEST,
        "HANGAR_HEADER" to HANGAR_HEADER,
        "HANGAR_STATUS" to HANGAR_STATUS,
        "HANGAR_TARGETS" to HANGAR_TARGETS,
        "HANGAR_ORD_TITLE" to HANGAR_ORD_TITLE,
        "HANGAR_ORD_LINE" to HANGAR_ORD_LINE,
        "SETTINGS_TITLE" to SETTINGS_TITLE,
        "SETTINGS_SECTION_HEADER" to SETTINGS_SECTION_HEADER,
        "SETTINGS_ROW" to SETTINGS_ROW,
        "SETTINGS_SECONDARY_BTN" to SETTINGS_SECONDARY_BTN,
        "ABOUT_APP_NAME" to ABOUT_APP_NAME,
        "ABOUT_VERSION" to ABOUT_VERSION,
        "ABOUT_TRUST" to ABOUT_TRUST,
        "ABOUT_FOOTER" to ABOUT_FOOTER,
        "ABOUT_RATE_BTN" to ABOUT_RATE_BTN,
        "ABOUT_CLOSE_BTN" to ABOUT_CLOSE_BTN,
        "BRIEF_TITLE" to BRIEF_TITLE,
        "BRIEF_BODY" to BRIEF_BODY,
        "MODAL_TITLE" to MODAL_TITLE,
        "CONFIRM_TITLE" to CONFIRM_TITLE,
        "MODAL_SUBTITLE" to MODAL_SUBTITLE,
        "MODAL_BODY" to MODAL_BODY,
        "PRIMARY_CTA" to PRIMARY_CTA,
        "SECONDARY_BTN" to SECONDARY_BTN,
        "CONFIRM_BTN" to CONFIRM_BTN,
        "SPLASH_PRESENTS" to SPLASH_PRESENTS,
        "SPLASH_TITLE" to SPLASH_TITLE,
        "SPLASH_SKIP" to SPLASH_SKIP,
        "CONTROL_MG_AMMO" to CONTROL_MG_AMMO,
        "CONTROL_ORD_AMMO" to CONTROL_ORD_AMMO,
        "WORLD_POPUP" to WORLD_POPUP,
        "WORLD_CARRIER_CUE" to WORLD_CARRIER_CUE,
        "WORLD_BANNER" to WORLD_BANNER,
        "WORLD_LSO" to WORLD_LSO,
    )
}
