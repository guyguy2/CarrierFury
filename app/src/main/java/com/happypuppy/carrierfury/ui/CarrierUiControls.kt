package com.happypuppy.carrierfury.ui

/**
 * Pure-Kotlin registry of Carrier Fury icon controls per common_ui/STANDARDS.md Section 2.4.
 * Zero android.* or com.badlogic.gdx.* imports so JVM tests verify touch targets, gaps,
 * title clearance, non-overlap, and contentDescriptions deterministically.
 */
enum class CarrierControlTier {
    ICON_ONLY,
    ICON_AND_LABEL,
}

enum class CarrierControlGroup {
    HUD,
    TITLE,
    PAUSE,
    MISSION_COMPLETE,
    GAME_OVER,
    SETTINGS,
    FLIGHT_BRIEF,
    ABOUT,
}

data class CarrierIconControlSpec(
    val id: String,
    val contentDescription: String,
    val tier: CarrierControlTier,
    val group: CarrierControlGroup,
    val minWidth: Float = CarrierTypography.MIN_TOUCH_TARGET,
    val minHeight: Float = CarrierTypography.MIN_TOUCH_TARGET,
    val boundsProvider: (CarrierUiLayout) -> HitRect,
)

object CarrierUiControls {
    const val MIN_TOUCH_TARGET = 48f
    const val MIN_GAP = 8f

    val ALL: List<CarrierIconControlSpec> = listOf(
        CarrierIconControlSpec(
            id = "hud_pause",
            contentDescription = "Pause sortie",
            tier = CarrierControlTier.ICON_ONLY,
            group = CarrierControlGroup.HUD,
            boundsProvider = { it.pauseBtnRect },
        ),
        CarrierIconControlSpec(
            id = "title_brief",
            contentDescription = "Open flight briefing",
            tier = CarrierControlTier.ICON_AND_LABEL,
            group = CarrierControlGroup.TITLE,
            boundsProvider = { it.briefBtnRect },
        ),
        CarrierIconControlSpec(
            id = "title_settings",
            contentDescription = "Open settings",
            tier = CarrierControlTier.ICON_AND_LABEL,
            group = CarrierControlGroup.TITLE,
            boundsProvider = { it.settingsBtnRect },
        ),
        CarrierIconControlSpec(
            id = "pause_restart",
            contentDescription = "Restart campaign",
            tier = CarrierControlTier.ICON_AND_LABEL,
            group = CarrierControlGroup.PAUSE,
            boundsProvider = { it.pauseRestartRect },
        ),
        CarrierIconControlSpec(
            id = "pause_settings",
            contentDescription = "Open settings",
            tier = CarrierControlTier.ICON_AND_LABEL,
            group = CarrierControlGroup.PAUSE,
            boundsProvider = { it.pauseSettingsRect },
        ),
        CarrierIconControlSpec(
            id = "pause_main_menu",
            contentDescription = "Main menu",
            tier = CarrierControlTier.ICON_AND_LABEL,
            group = CarrierControlGroup.PAUSE,
            boundsProvider = { it.pauseMenuRect },
        ),
        CarrierIconControlSpec(
            id = "mission_main_menu",
            contentDescription = "Main menu",
            tier = CarrierControlTier.ICON_AND_LABEL,
            group = CarrierControlGroup.MISSION_COMPLETE,
            boundsProvider = { it.missionMenuRect },
        ),
        CarrierIconControlSpec(
            id = "game_over_main_menu",
            contentDescription = "Main menu",
            tier = CarrierControlTier.ICON_AND_LABEL,
            group = CarrierControlGroup.GAME_OVER,
            boundsProvider = { it.gameOverMenuRect },
        ),
        CarrierIconControlSpec(
            id = "settings_close_x",
            contentDescription = "Close settings",
            tier = CarrierControlTier.ICON_ONLY,
            group = CarrierControlGroup.SETTINGS,
            boundsProvider = { it.setHeaderCloseRect },
        ),
        CarrierIconControlSpec(
            id = "settings_sfx",
            contentDescription = "Toggle sound effects",
            tier = CarrierControlTier.ICON_AND_LABEL,
            group = CarrierControlGroup.SETTINGS,
            boundsProvider = { it.setSfxRect },
        ),
        CarrierIconControlSpec(
            id = "settings_music",
            contentDescription = "Cycle music mode",
            tier = CarrierControlTier.ICON_AND_LABEL,
            group = CarrierControlGroup.SETTINGS,
            boundsProvider = { it.setMusicRect },
        ),
        CarrierIconControlSpec(
            id = "settings_haptics",
            contentDescription = "Toggle haptics",
            tier = CarrierControlTier.ICON_AND_LABEL,
            group = CarrierControlGroup.SETTINGS,
            boundsProvider = { it.setHapticsRect },
        ),
        CarrierIconControlSpec(
            id = "settings_invert_pitch",
            contentDescription = "Toggle invert pitch",
            tier = CarrierControlTier.ICON_AND_LABEL,
            group = CarrierControlGroup.SETTINGS,
            boundsProvider = { it.setInvertPitchRect },
        ),
        CarrierIconControlSpec(
            id = "settings_reduced_motion",
            contentDescription = "Toggle reduced motion",
            tier = CarrierControlTier.ICON_AND_LABEL,
            group = CarrierControlGroup.SETTINGS,
            boundsProvider = { it.setReducedMotionRect },
        ),
        CarrierIconControlSpec(
            id = "settings_about",
            contentDescription = "About Carrier Fury",
            tier = CarrierControlTier.ICON_AND_LABEL,
            group = CarrierControlGroup.SETTINGS,
            boundsProvider = { it.setAboutRect },
        ),
        CarrierIconControlSpec(
            id = "brief_close_x",
            contentDescription = "Close flight briefing",
            tier = CarrierControlTier.ICON_ONLY,
            group = CarrierControlGroup.FLIGHT_BRIEF,
            boundsProvider = { it.briefHeaderCloseRect },
        ),
        CarrierIconControlSpec(
            id = "about_close_x",
            contentDescription = "Close about",
            tier = CarrierControlTier.ICON_ONLY,
            group = CarrierControlGroup.ABOUT,
            boundsProvider = { it.aboutHeaderCloseRect },
        ),
    )

    fun controlsIn(group: CarrierControlGroup): List<CarrierIconControlSpec> =
        ALL.filter { it.group == group }
}
