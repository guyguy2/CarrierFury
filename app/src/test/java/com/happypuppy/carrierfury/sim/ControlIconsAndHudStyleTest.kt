package com.happypuppy.carrierfury.sim

import com.happypuppy.carrierfury.ui.CarrierTheme
import com.happypuppy.carrierfury.ui.CarrierUiLayout
import com.happypuppy.carrierfury.ui.ControlButtonStyle
import com.happypuppy.carrierfury.ui.ControlButtonVisualState
import com.happypuppy.carrierfury.ui.ControlIconGlyph
import com.happypuppy.carrierfury.ui.FlightControlGeometry
import com.happypuppy.carrierfury.ui.FlightTouchState
import com.happypuppy.carrierfury.ui.SafeAreaInsets
import com.happypuppy.carrierfury.ui.SafeInsetsPx
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlIconsAndHudStyleTest {

    @Test
    fun eachOrdnanceTypeMapsToDistinctIconGlyph() {
        val glyphs = OrdnanceType.entries.map { ControlButtonStyle.glyphForOrdnance(it) }
        assertEquals(OrdnanceType.entries.size, glyphs.toSet().size)
        assertEquals(ControlIconGlyph.ORDNANCE_BOMB, ControlButtonStyle.glyphForOrdnance(OrdnanceType.BOMBS))
        assertEquals(ControlIconGlyph.ORDNANCE_ROCKET, ControlButtonStyle.glyphForOrdnance(OrdnanceType.ROCKETS))
        assertEquals(ControlIconGlyph.ORDNANCE_TORPEDO, ControlButtonStyle.glyphForOrdnance(OrdnanceType.TORPEDO))
    }

    @Test
    fun buttonVisualStateCoversIdlePressedAndDepletedStates() {
        // Unlimited control (FLIP)
        assertEquals(ControlButtonVisualState.IDLE, ControlButtonStyle.resolveState(pressed = false, ammoCount = null))
        assertEquals(ControlButtonVisualState.PRESSED, ControlButtonStyle.resolveState(pressed = true, ammoCount = null))

        // Ammo-backed controls (MG, ORD)
        assertEquals(ControlButtonVisualState.IDLE, ControlButtonStyle.resolveState(pressed = false, ammoCount = 15))
        assertEquals(ControlButtonVisualState.PRESSED, ControlButtonStyle.resolveState(pressed = true, ammoCount = 1))
        assertEquals(ControlButtonVisualState.DEPLETED, ControlButtonStyle.resolveState(pressed = false, ammoCount = 0))
        assertEquals(ControlButtonVisualState.DEPLETED_PRESSED, ControlButtonStyle.resolveState(pressed = true, ammoCount = 0))
        assertEquals(ControlButtonVisualState.DEPLETED, ControlButtonStyle.resolveState(pressed = false, ammoCount = -1))
    }

    @Test
    fun allControlAndPauseHitTargetsMeetMinimum64UnitPhysical48DpBar() {
        val minUnits = ControlButtonStyle.MIN_TOUCH_TARGET_UNITS
        assertTrue(
            "MIN_TOUCH_TARGET_UNITS=$minUnits must render >= 48dp on 411dp phones",
            ControlButtonStyle.virtualUnitsToDp(minUnits) >= ControlButtonStyle.MIN_PHYSICAL_TOUCH_DP,
        )
        assertTrue(ControlButtonStyle.FLIP_RADIUS * 2f >= minUnits)
        assertTrue(ControlButtonStyle.MG_RADIUS * 2f >= minUnits)
        assertTrue(ControlButtonStyle.ORD_RADIUS * 2f >= minUnits)
        assertTrue(ControlButtonStyle.PAUSE_BTN_WIDTH >= minUnits)
        assertTrue(ControlButtonStyle.PAUSE_BTN_HIT_HEIGHT >= minUnits)

        for (worldW in listOf(960f, 1080f, 1200f)) {
            val left = ControlButtonStyle.pauseButtonLeftX(worldW)
            val right = left + ControlButtonStyle.PAUSE_BTN_WIDTH
            assertTrue("Pause button left=$left < 0", left > 0f)
            assertTrue("Pause button right=$right exceeds worldW=$worldW", right <= worldW)
        }
    }

    @Test
    fun flightControlHitCirclesAreStrictlyDisjointAcrossViewports() {
        val cases = listOf(
            960f to SafeAreaInsets.ZERO,
            1080f to SafeAreaInsets.ZERO,
            1200f to SafeAreaInsets.ZERO,
            1212f to SafeAreaInsets(left = 64f, right = 32f, top = 0f, bottom = 32f),
        )
        for ((worldW, insets) in cases) {
            val geom = FlightControlGeometry(worldW, insets)
            val stickFlipDist = hypot(geom.flipCenterX - geom.stickCenterX, geom.flipCenterY - geom.stickCenterY)
            assertTrue(
                "Stick & FLIP hit circles overlap at w=$worldW: dist=$stickFlipDist < ${geom.stickHitRadius + geom.flipHitRadius}",
                stickFlipDist >= geom.stickHitRadius + geom.flipHitRadius,
            )
            val mgOrdDist = hypot(geom.mgCenterX - geom.ordCenterX, geom.mgCenterY - geom.ordCenterY)
            assertTrue(
                "MG & ORD hit circles overlap at w=$worldW: dist=$mgOrdDist < ${geom.mgHitRadius + geom.ordHitRadius}",
                mgOrdDist >= geom.mgHitRadius + geom.ordHitRadius,
            )

            // Verify edge tap on left side of FLIP triggers FLIP (not stolen by Stick)
            val touch = FlightTouchState()
            val input = ControlInput()
            val flipLeftEdgeX = geom.flipCenterX - geom.flipRadius + 2f
            assertTrue(touch.onTouchDown(flipLeftEdgeX, geom.flipCenterY, pointer = 0, geom, input))
            assertTrue("Left edge of FLIP must trigger flipPressed", input.flipPressed)
            assertEquals("Stick must not steal FLIP edge tap", -1, touch.stickPointerId)

            // Verify edge tap on right side of ORD triggers ORD (not stolen by MG)
            val ordRightEdgeX = geom.ordCenterX + geom.ordRadius - 2f
            assertTrue(touch.onTouchDown(ordRightEdgeX, geom.ordCenterY, pointer = 1, geom, input))
            assertTrue("Right edge of ORD must trigger fireOrdnancePressed", input.fireOrdnancePressed)
            assertFalse("MG must not steal ORD edge tap", input.firingMg)
        }
    }

    @Test
    fun touchCancelledClearsActiveStickAndMgPointers() {
        val geom = FlightControlGeometry(1200f)
        val touch = FlightTouchState()
        val input = ControlInput()

        // Press stick right/up and hold MG simultaneously
        assertTrue(touch.onTouchDown(geom.stickCenterX + 40f, geom.stickCenterY + 30f, pointer = 0, geom, input))
        assertTrue(touch.onTouchDown(geom.mgCenterX, geom.mgCenterY, pointer = 1, geom, input))
        assertEquals(0, touch.stickPointerId)
        assertEquals(1, touch.mgPointerId)
        assertTrue(touch.stickAxisX > 0.2f)
        assertTrue(touch.stickAxisY > 0.2f)
        assertTrue(input.firingMg)

        // Android ACTION_CANCEL delivers touchCancelled (never touchUp)
        touch.onTouchCancelled(geom, input)

        assertEquals(-1, touch.stickPointerId)
        assertEquals(-1, touch.flipPointerId)
        assertEquals(-1, touch.mgPointerId)
        assertEquals(-1, touch.ordPointerId)
        assertEquals(0f, touch.stickAxisX, 0.0001f)
        assertEquals(0f, touch.stickAxisY, 0.0001f)
        assertEquals(geom.stickCenterX, touch.stickKnobX, 0.0001f)
        assertEquals(geom.stickCenterY, touch.stickKnobY, 0.0001f)
        assertFalse(input.firingMg)
        assertFalse(input.flipPressed)
        assertFalse(input.fireOrdnancePressed)
    }

    @Test
    fun safeAreaInsetsShiftHudAndFlightControlsInward() {
        // Pixel_10 landscape: 2424x1080 -> 1212x540u, camera cutout left=128px (64u), right gesture=64px (32u), bottom=64px (32u)
        val rawPx = SafeInsetsPx(left = 128, right = 64, top = 0, bottom = 64)
        val worldInsets = rawPx.toWorldUnits(screenWidthPx = 2424, screenHeightPx = 1080, worldW = 1212f, worldH = 540f)
        assertEquals(64f, worldInsets.left, 0.01f)
        assertEquals(32f, worldInsets.right, 0.01f)
        assertEquals(32f, worldInsets.bottom, 0.01f)

        val baseHud = CarrierUiLayout(1212f, 540f, SafeAreaInsets.ZERO)
        val insetHud = CarrierUiLayout(1212f, 540f, worldInsets)
        assertEquals(baseHud.hudScoreX + 64f, insetHud.hudScoreX, 0.01f)
        assertEquals(baseHud.pauseBtnRect.x - 32f, insetHud.pauseBtnRect.x, 0.01f)
        assertTrue("Inset HUD pause right must stay clear of right gesture zone", insetHud.pauseBtnRect.right <= 1212f - 32f)

        val baseCtrl = FlightControlGeometry(1212f, SafeAreaInsets.ZERO)
        val insetCtrl = FlightControlGeometry(1212f, worldInsets)
        assertEquals(baseCtrl.stickCenterX + 64f, insetCtrl.stickCenterX, 0.01f)
        assertEquals(baseCtrl.mgCenterX - 32f, insetCtrl.mgCenterX, 0.01f)
        assertEquals(baseCtrl.stickCenterY + 32f, insetCtrl.stickCenterY, 0.01f)
        assertTrue("Throttle bar must stay clear of left cutout", insetCtrl.throttleBarX >= worldInsets.left)
        assertTrue("MG button must stay clear of right gesture zone", insetCtrl.mgCenterX + insetCtrl.mgRadius <= 1212f - worldInsets.right)
    }

    @Test
    fun controlButtonStatesMaintainWcagContrastAcrossAllAccents() {
        val accents = listOf(
            CarrierTheme.ACCENT_PRIMARY,
            CarrierTheme.ACCENT_WARN,
            CarrierTheme.ACCENT_DANGER,
        )
        for (accent in accents) {
            for (state in ControlButtonVisualState.entries) {
                val colors = ControlButtonStyle.colorsFor(accent, state)
                val primaryIconContrast = CarrierTheme.contrastRatio(colors.iconPrimaryHex, colors.fillHex)
                val accentIconContrast = CarrierTheme.contrastRatio(colors.iconAccentHex, colors.fillHex)
                val counterContrast = CarrierTheme.contrastRatio(colors.countTextHex, colors.fillHex)

                assertTrue(
                    "Primary icon contrast failed for accent=#${accent.toString(16)} state=$state ratio=$primaryIconContrast",
                    primaryIconContrast >= 4.5,
                )
                assertTrue(
                    "Accent icon contrast failed for accent=#${accent.toString(16)} state=$state ratio=$accentIconContrast",
                    accentIconContrast >= 3.0,
                )
                assertTrue(
                    "Counter text contrast failed for accent=#${accent.toString(16)} state=$state ratio=$counterContrast",
                    counterContrast >= 4.5,
                )
            }
        }
    }
}
