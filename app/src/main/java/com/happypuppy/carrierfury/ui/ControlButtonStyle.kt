package com.happypuppy.carrierfury.ui

import com.happypuppy.carrierfury.sim.ControlInput
import com.happypuppy.carrierfury.sim.OrdnanceType
import kotlin.math.sqrt

/**
 * Pure-Kotlin safe-area insets in raw screen pixels (from Android WindowInsets).
 */
data class SafeInsetsPx(
    val left: Int = 0,
    val right: Int = 0,
    val top: Int = 0,
    val bottom: Int = 0,
) {
    fun toWorldUnits(
        screenWidthPx: Int,
        screenHeightPx: Int,
        worldW: Float,
        worldH: Float,
    ): SafeAreaInsets {
        if (screenWidthPx <= 0 || screenHeightPx <= 0) return SafeAreaInsets.ZERO
        val scaleX = worldW / screenWidthPx.toFloat()
        val scaleY = worldH / screenHeightPx.toFloat()
        return SafeAreaInsets(
            left = (left * scaleX).coerceAtLeast(0f),
            right = (right * scaleX).coerceAtLeast(0f),
            top = (top * scaleY).coerceAtLeast(0f),
            bottom = (bottom * scaleY).coerceAtLeast(0f),
        )
    }

    companion object {
        val ZERO = SafeInsetsPx()
    }
}

/**
 * Pure-Kotlin safe-area insets in UI viewport virtual world units.
 */
data class SafeAreaInsets(
    val left: Float = 0f,
    val right: Float = 0f,
    val top: Float = 0f,
    val bottom: Float = 0f,
) {
    companion object {
        val ZERO = SafeAreaInsets()
    }
}

/**
 * Pure-Kotlin visual state, glyph selection, and layout contract for on-screen flight controls
 * and the top HUD pause button. Zero android.* or com.badlogic.gdx.* imports so JVM unit tests
 * verify button state transitions, contrast pairings, safe-area insets, disjoint hit circles,
 * and >= 64 unit (~48.7dp on 411dp phones) touch targets deterministically.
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
    /**
     * 64 virtual units at ExtendViewport(960, 540) renders at >= 48.7dp on 411dp-tall landscape
     * phones (Pixel_10), satisfying Material/WCAG >= 48dp touch target requirements.
     */
    const val MIN_TOUCH_TARGET_UNITS = 64f
    const val REFERENCE_PHONE_HEIGHT_DP = 411f
    const val MIN_PHYSICAL_TOUCH_DP = 48f

    const val STICK_MAX_RADIUS = 60f
    const val STICK_HIT_SLOP = 12f
    const val ACTION_HIT_SLOP = 8f

    const val FLIP_RADIUS = 32f
    const val MG_RADIUS = 42f
    const val ORD_RADIUS = 40f

    const val PAUSE_BTN_WIDTH = 64f
    const val PAUSE_BTN_HEIGHT = 48f
    const val PAUSE_BTN_HIT_HEIGHT = 64f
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

    fun pauseButtonLeftX(viewportWorldWidth: Float, safeRight: Float = 0f): Float =
        viewportWorldWidth - safeRight - PAUSE_BTN_WIDTH - PAUSE_BTN_RIGHT_MARGIN

    fun virtualUnitsToDp(units: Float, phoneHeightDp: Float = REFERENCE_PHONE_HEIGHT_DP): Float =
        units * (phoneHeightDp / 540f)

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

/**
 * Pure-Kotlin geometry for the in-flight multi-touch controls (Stick, FLIP, MG, ORD).
 * Keeps circular hit targets strictly disjoint and respects display cutout / gesture safe insets.
 */
class FlightControlGeometry(
    initialWorldWidth: Float = 960f,
    initialSafeInsets: SafeAreaInsets = SafeAreaInsets.ZERO,
) {
    var worldW: Float = initialWorldWidth
        private set
    var safeInsets: SafeAreaInsets = initialSafeInsets
        private set

    var stickCenterX: Float = 0f
        private set
    var stickCenterY: Float = 0f
        private set
    val stickMaxRadius: Float = ControlButtonStyle.STICK_MAX_RADIUS
    val stickHitRadius: Float = ControlButtonStyle.STICK_MAX_RADIUS + ControlButtonStyle.STICK_HIT_SLOP

    var flipCenterX: Float = 0f
        private set
    var flipCenterY: Float = 0f
        private set
    val flipRadius: Float = ControlButtonStyle.FLIP_RADIUS
    val flipHitRadius: Float = ControlButtonStyle.FLIP_RADIUS + ControlButtonStyle.ACTION_HIT_SLOP

    var mgCenterX: Float = 0f
        private set
    var mgCenterY: Float = 0f
        private set
    val mgRadius: Float = ControlButtonStyle.MG_RADIUS
    val mgHitRadius: Float = ControlButtonStyle.MG_RADIUS + ControlButtonStyle.ACTION_HIT_SLOP

    var ordCenterX: Float = 0f
        private set
    var ordCenterY: Float = 0f
        private set
    val ordRadius: Float = ControlButtonStyle.ORD_RADIUS
    val ordHitRadius: Float = ControlButtonStyle.ORD_RADIUS + ControlButtonStyle.ACTION_HIT_SLOP

    var throttleBarX: Float = 0f
        private set
    var throttleBarY: Float = 0f
        private set

    init {
        recompute(initialWorldWidth, initialSafeInsets)
    }

    fun recompute(viewportWorldWidth: Float, insets: SafeAreaInsets = SafeAreaInsets.ZERO) {
        worldW = viewportWorldWidth.coerceAtLeast(960f)
        safeInsets = insets
        val bottomShift = insets.bottom.coerceIn(0f, 32f)

        stickCenterX = 104f + insets.left
        stickCenterY = 110f + bottomShift
        throttleBarX = stickCenterX - stickMaxRadius - 14f
        throttleBarY = stickCenterY - 40f

        // Center distance = hypot(124, -24) = 126.30u >= stickHitRadius(72) + flipHitRadius(40) = 112u
        flipCenterX = stickCenterX + 124f
        flipCenterY = 86f + bottomShift

        mgCenterX = worldW - 68f - insets.right
        mgCenterY = 98f + bottomShift

        // Center distance = hypot(108, 12) = 108.66u >= mgHitRadius(50) + ordHitRadius(48) = 98u
        ordCenterX = mgCenterX - 108f
        ordCenterY = 86f + bottomShift
    }
}

/**
 * Pure-Kotlin multi-touch pointer tracker for flight controls (zero Gdx/Android imports).
 * Handles touchDown, touchDragged, touchUp, and touchCancelled (Android ACTION_CANCEL) deterministically.
 */
class FlightTouchState(
    private val deadzone: Float = 0.12f,
) {
    var stickPointerId: Int = -1
        private set
    var flipPointerId: Int = -1
        private set
    var mgPointerId: Int = -1
        private set
    var ordPointerId: Int = -1
        private set

    var stickKnobX: Float = 0f
        private set
    var stickKnobY: Float = 0f
        private set
    var stickAxisX: Float = 0f
        private set
    var stickAxisY: Float = 0f
        private set

    fun syncIdleStickKnob(geometry: FlightControlGeometry) {
        if (stickPointerId < 0) {
            stickKnobX = geometry.stickCenterX
            stickKnobY = geometry.stickCenterY
        }
    }

    fun clearAll(geometry: FlightControlGeometry, controlState: ControlInput) {
        stickPointerId = -1
        flipPointerId = -1
        mgPointerId = -1
        ordPointerId = -1
        stickKnobX = geometry.stickCenterX
        stickKnobY = geometry.stickCenterY
        stickAxisX = 0f
        stickAxisY = 0f
        controlState.pitchInput = 0f
        controlState.throttleDelta = 0f
        controlState.firingMg = false
        controlState.fireOrdnancePressed = false
        controlState.flipPressed = false
    }

    fun onTouchDown(wx: Float, wy: Float, pointer: Int, geometry: FlightControlGeometry, controlState: ControlInput): Boolean {
        if (stickPointerId < 0 && dist(wx, wy, geometry.stickCenterX, geometry.stickCenterY) <= geometry.stickHitRadius) {
            stickPointerId = pointer
            updateStickFrom(wx, wy, geometry)
            return true
        }
        if (flipPointerId < 0 && dist(wx, wy, geometry.flipCenterX, geometry.flipCenterY) <= geometry.flipHitRadius) {
            flipPointerId = pointer
            controlState.flipPressed = true
            return true
        }
        if (mgPointerId < 0 && dist(wx, wy, geometry.mgCenterX, geometry.mgCenterY) <= geometry.mgHitRadius) {
            mgPointerId = pointer
            controlState.firingMg = true
            return true
        }
        if (ordPointerId < 0 && dist(wx, wy, geometry.ordCenterX, geometry.ordCenterY) <= geometry.ordHitRadius) {
            ordPointerId = pointer
            controlState.fireOrdnancePressed = true
            return true
        }
        return false
    }

    fun onTouchDragged(wx: Float, wy: Float, pointer: Int, geometry: FlightControlGeometry) {
        if (pointer == stickPointerId) {
            updateStickFrom(wx, wy, geometry)
        }
    }

    fun onTouchUp(pointer: Int, geometry: FlightControlGeometry, controlState: ControlInput) {
        when (pointer) {
            stickPointerId -> {
                stickPointerId = -1
                stickKnobX = geometry.stickCenterX
                stickKnobY = geometry.stickCenterY
                stickAxisX = 0f
                stickAxisY = 0f
            }
            flipPointerId -> flipPointerId = -1
            mgPointerId -> {
                mgPointerId = -1
                controlState.firingMg = false
            }
            ordPointerId -> ordPointerId = -1
        }
    }

    fun onTouchCancelled(geometry: FlightControlGeometry, controlState: ControlInput) {
        clearAll(geometry, controlState)
    }

    private fun updateStickFrom(wx: Float, wy: Float, geometry: FlightControlGeometry) {
        val dx = wx - geometry.stickCenterX
        val dy = wy - geometry.stickCenterY
        val len = sqrt(dx * dx + dy * dy)
        val clamped = len.coerceAtMost(geometry.stickMaxRadius)
        val nx = if (len > 1e-4f) dx / len else 0f
        val ny = if (len > 1e-4f) dy / len else 0f
        stickKnobX = geometry.stickCenterX + nx * clamped
        stickKnobY = geometry.stickCenterY + ny * clamped

        val magNorm = (clamped / geometry.stickMaxRadius).coerceIn(0f, 1f)
        if (magNorm < deadzone) {
            stickAxisX = 0f
            stickAxisY = 0f
        } else {
            val scaled = (magNorm - deadzone) / (1f - deadzone)
            stickAxisX = nx * scaled
            stickAxisY = ny * scaled
        }
    }

    private fun dist(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x1 - x2
        val dy = y1 - y2
        return sqrt(dx * dx + dy * dy)
    }
}
