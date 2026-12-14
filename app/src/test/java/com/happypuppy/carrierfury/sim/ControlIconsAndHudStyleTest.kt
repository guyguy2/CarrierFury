package com.happypuppy.carrierfury.sim

import com.happypuppy.carrierfury.ui.CarrierTheme
import com.happypuppy.carrierfury.ui.ControlButtonStyle
import com.happypuppy.carrierfury.ui.ControlButtonVisualState
import com.happypuppy.carrierfury.ui.ControlIconGlyph
import org.junit.Assert.assertEquals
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
    fun allControlAndPauseHitTargetsMeetMinimum48UnitBar() {
        assertTrue(ControlButtonStyle.FLIP_RADIUS * 2f >= ControlButtonStyle.MIN_TOUCH_TARGET_UNITS)
        assertTrue(ControlButtonStyle.MG_RADIUS * 2f >= ControlButtonStyle.MIN_TOUCH_TARGET_UNITS)
        assertTrue(ControlButtonStyle.ORD_RADIUS * 2f >= ControlButtonStyle.MIN_TOUCH_TARGET_UNITS)
        assertTrue(ControlButtonStyle.PAUSE_BTN_WIDTH >= ControlButtonStyle.MIN_TOUCH_TARGET_UNITS)
        assertTrue(ControlButtonStyle.PAUSE_BTN_HEIGHT >= ControlButtonStyle.MIN_TOUCH_TARGET_UNITS)

        for (worldW in listOf(960f, 1080f, 1200f)) {
            val left = ControlButtonStyle.pauseButtonLeftX(worldW)
            val right = left + ControlButtonStyle.PAUSE_BTN_WIDTH
            assertTrue("Pause button left=$left < 0", left > 0f)
            assertTrue("Pause button right=$right exceeds worldW=$worldW", right <= worldW)
        }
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
