package com.happypuppy.carrierfury.ui

import com.happypuppy.carrierfury.sim.OrdnanceType

/**
 * Pure-Kotlin visual state, glyph selection, and layout contract for on-screen flight controls
 * and the top HUD pause button. Zero android.* or com.badlogic.gdx.* imports so JVM unit tests
 * verify button state transitions, contrast pairings, and >= 48 unit touch targets deterministically.
 */
enum class ControlButtonVisualState {
    IDLE,
    PRESSED,
    DEPLETED,
    DEPLETED_PRESSED,
}

enum class ControlIconGlyph {
    FLIP_TURNAROUND,
    MACHINE_GUN,
    ORDNANCE_BOMB,
    ORDNANCE_ROCKET,
    ORDNANCE_TORPEDO,
    HUD_PAUSE,
}

data class ControlButtonColors(
    val outerHaloHex: Int,
    val ringHex: Int,
    val fillHex: Int,
    val iconPrimaryHex: Int,
    val iconAccentHex: Int,
    val countTextHex: Int,
)

object ControlButtonStyle {
    const val MIN_TOUCH_TARGET_UNITS = 48f

    const val FLIP_RADIUS = 30f
    const val MG_RADIUS = 42f
    const val ORD_RADIUS = 40f

    const val PAUSE_BTN_WIDTH = 56f
    const val PAUSE_BTN_HEIGHT = 48f
    const val PAUSE_BTN_RIGHT_MARGIN = 8f

    fun resolveState(pressed: Boolean, ammoCount: Int?): ControlButtonVisualState {
        val depleted = ammoCount != null && ammoCount <= 0
        return when {
            depleted && pressed -> ControlButtonVisualState.DEPLETED_PRESSED
            depleted -> ControlButtonVisualState.DEPLETED
            pressed -> ControlButtonVisualState.PRESSED
            else -> ControlButtonVisualState.IDLE
        }
    }

    fun glyphForOrdnance(ordnance: OrdnanceType): ControlIconGlyph = when (ordnance) {
        OrdnanceType.BOMBS -> ControlIconGlyph.ORDNANCE_BOMB
        OrdnanceType.ROCKETS -> ControlIconGlyph.ORDNANCE_ROCKET
        OrdnanceType.TORPEDO -> ControlIconGlyph.ORDNANCE_TORPEDO
    }

    fun pauseButtonLeftX(viewportWorldWidth: Float): Float =
        viewportWorldWidth - PAUSE_BTN_WIDTH - PAUSE_BTN_RIGHT_MARGIN

    fun colorsFor(accentHex: Int, state: ControlButtonVisualState): ControlButtonColors = when (state) {
        ControlButtonVisualState.IDLE -> ControlButtonColors(
            outerHaloHex = accentHex,
            ringHex = accentHex,
            fillHex = CarrierTheme.SURFACE_HUD,
            iconPrimaryHex = CarrierTheme.TEXT_PRIMARY,
            iconAccentHex = accentHex,
            countTextHex = CarrierTheme.TEXT_PRIMARY,
        )
        ControlButtonVisualState.PRESSED -> ControlButtonColors(
            outerHaloHex = accentHex,
            ringHex = CarrierTheme.TEXT_PRIMARY,
            fillHex = accentHex,
            iconPrimaryHex = CarrierTheme.TEXT_ON_ACCENT,
            iconAccentHex = CarrierTheme.TEXT_ON_ACCENT,
            countTextHex = CarrierTheme.TEXT_ON_ACCENT,
        )
        ControlButtonVisualState.DEPLETED -> ControlButtonColors(
            outerHaloHex = CarrierTheme.BORDER_SUBTLE,
            ringHex = CarrierTheme.BORDER_SUBTLE,
            fillHex = CarrierTheme.BG_CANVAS,
            iconPrimaryHex = CarrierTheme.TEXT_SECONDARY,
            iconAccentHex = CarrierTheme.TEXT_SECONDARY,
            countTextHex = CarrierTheme.ACCENT_DANGER,
        )
        ControlButtonVisualState.DEPLETED_PRESSED -> ControlButtonColors(
            outerHaloHex = CarrierTheme.ACCENT_DANGER,
            ringHex = CarrierTheme.ACCENT_DANGER,
            fillHex = CarrierTheme.SURFACE_HUD,
            iconPrimaryHex = CarrierTheme.TEXT_SECONDARY,
            iconAccentHex = CarrierTheme.ACCENT_DANGER,
            countTextHex = CarrierTheme.ACCENT_DANGER,
        )
    }
}
