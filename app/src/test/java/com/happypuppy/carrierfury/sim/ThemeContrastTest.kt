package com.happypuppy.carrierfury.sim

import com.happypuppy.carrierfury.ui.CarrierTheme
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {

    @Test
    fun primaryAndSecondaryTextMeetWcagAa45To1OnAllDarkSurfaces() {
        val darkSurfaces = listOf(
            CarrierTheme.BG_CANVAS,
            CarrierTheme.SURFACE_HUD,
            CarrierTheme.SURFACE_CARD_ELEVATED,
        )
        for (bg in darkSurfaces) {
            val primaryRatio = CarrierTheme.contrastRatio(CarrierTheme.TEXT_PRIMARY, bg)
            val secondaryRatio = CarrierTheme.contrastRatio(CarrierTheme.TEXT_SECONDARY, bg)
            assertTrue("TEXT_PRIMARY vs #${bg.toString(16)} ratio=$primaryRatio < 4.5", primaryRatio >= 4.5)
            assertTrue("TEXT_SECONDARY vs #${bg.toString(16)} ratio=$secondaryRatio < 4.5", secondaryRatio >= 4.5)
        }
    }

    @Test
    fun uiAccentsMeetWcag3To1OnDarkSurfaces() {
        val accents = listOf(
            CarrierTheme.ACCENT_PRIMARY,
            CarrierTheme.ACCENT_WARN,
            CarrierTheme.ACCENT_DANGER,
            CarrierTheme.ACCENT_SUCCESS,
        )
        val surfaces = listOf(
            CarrierTheme.BG_CANVAS,
            CarrierTheme.SURFACE_HUD,
            CarrierTheme.SURFACE_CARD_ELEVATED,
        )
        for (bg in surfaces) {
            for (fg in accents) {
                val ratio = CarrierTheme.contrastRatio(fg, bg)
                assertTrue("Accent #${fg.toString(16)} vs #${bg.toString(16)} ratio=$ratio < 3.0", ratio >= 3.0)
            }
        }
    }

    @Test
    fun darkLabelOnFilledAccentCtaMeetsWcag45To1() {
        val accents = listOf(
            CarrierTheme.ACCENT_PRIMARY,
            CarrierTheme.ACCENT_WARN,
            CarrierTheme.ACCENT_DANGER,
            CarrierTheme.ACCENT_SUCCESS,
        )
        for (bg in accents) {
            val ratio = CarrierTheme.contrastRatio(CarrierTheme.TEXT_ON_ACCENT, bg)
            assertTrue("TEXT_ON_ACCENT vs #${bg.toString(16)} ratio=$ratio < 4.5", ratio >= 4.5)
        }
    }

    @Test
    fun textPrimaryMeetsContrastAgainstModalScrimAndHud() {
        val ratioScrim = CarrierTheme.contrastRatio(CarrierTheme.TEXT_PRIMARY, CarrierTheme.SCRIM_MODAL)
        assertTrue("TEXT_PRIMARY vs SCRIM_MODAL ratio=$ratioScrim < 12.0", ratioScrim >= 12.0)
    }
}
