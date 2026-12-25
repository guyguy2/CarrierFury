package com.happypuppy.carrierfury.ui

import com.happypuppy.carrierfury.sim.FlightMode
import com.happypuppy.carrierfury.sim.MusicMode
import com.happypuppy.carrierfury.sim.NavalRank
import com.happypuppy.carrierfury.sim.OrdnanceType
import com.happypuppy.carrierfury.sim.WorldConstants
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/**
 * Glyph-accurate typography and layout verification against the real `arcade_ui.fnt` atlas.
 * Guards token scale ranges, `<= 1.00` crisp downsampling, non-overlap, card containment,
 * HUD radar clearance, and `>= 48` virtual-unit touch targets across all screens and viewports.
 */
class UiTypographyAndLayoutTest {

    companion object {
        private lateinit var glyphAdvance: Map<Int, Int>

        @JvmStatic
        @BeforeClass
        fun loadArcadeFontMetrics() {
            val candidates = listOf(
                File("src/main/assets/fonts/arcade_ui.fnt"),
                File("app/src/main/assets/fonts/arcade_ui.fnt"),
            )
            val fnt = candidates.firstOrNull { it.exists() }
                ?: error("arcade_ui.fnt not found from ${File(".").absolutePath}")

            val charLine = Regex("""char id=(\d+).*?xadvance=(\d+)""")
            val map = HashMap<Int, Int>(128)
            fnt.forEachLine { line ->
                val m = charLine.find(line)
                if (m != null) {
                    map[m.groupValues[1].toInt()] = m.groupValues[2].toInt()
                }
            }
            assertTrue("Expected 95 ASCII glyphs in arcade_ui.fnt, got ${map.size}", map.size >= 95)
            glyphAdvance = map
        }
    }

    private fun textWidth(text: String, scale: Float): Float {
        if (text.isEmpty()) return 0f
        val atlasPx = text.sumOf { ch -> glyphAdvance[ch.code] ?: 20 } + 4
        return atlasPx * scale
    }

    private fun capHeight(scale: Float): Float = CarrierTypography.ARCADE_FONT_CAP_HEIGHT * scale

    private fun inkTop(centerY: Float, scale: Float): Float = centerY + capHeight(scale) * 0.5f

    private fun inkBottom(centerY: Float, scale: Float): Float =
        centerY - capHeight(scale) * 0.5f - CarrierTypography.ARCADE_FONT_DESCENT * scale

    private fun assertContained(outer: HitRect, inner: HitRect, label: String) {
        assertTrue(
            "$label ($inner) must stay inside container ($outer)",
            inner.x >= outer.x - 0.01f &&
                inner.y >= outer.y - 0.01f &&
                inner.right <= outer.right + 0.01f &&
                inner.top <= outer.top + 0.01f,
        )
    }

    private fun assertDisjoint(rects: List<Pair<String, HitRect>>, screenTag: String) {
        for (i in rects.indices) {
            for (j in i + 1 until rects.size) {
                val (n1, r1) = rects[i]
                val (n2, r2) = rects[j]
                val sepX = r1.right <= r2.x + 0.01f || r2.right <= r1.x + 0.01f
                val sepY = r1.top <= r2.y + 0.01f || r2.top <= r1.y + 0.01f
                assertTrue("$screenTag: $n1 ($r1) overlaps $n2 ($r2)", sepX || sepY)
            }
        }
    }

    private fun assertMinTouchTargets(rects: List<Pair<String, HitRect>>, screenTag: String) {
        for ((name, r) in rects) {
            assertTrue(
                "$screenTag: $name width=${r.w} height=${r.h} must be >= ${CarrierTypography.MIN_TOUCH_TARGET}",
                r.w >= CarrierTypography.MIN_TOUCH_TARGET && r.h >= CarrierTypography.MIN_TOUCH_TARGET,
            )
        }
    }

    private fun assertVerticalOrder(bands: List<Triple<String, Float, Float>>, tag: String, minGap: Float = 2f) {
        for (i in 0 until bands.size - 1) {
            val (upperName, _, upperBot) = bands[i]
            val (lowerName, lowerTop, _) = bands[i + 1]
            val gap = upperBot - lowerTop
            assertTrue(
                "$tag: $upperName bottom ($upperBot) crowds $lowerName top ($lowerTop), gap=$gap < $minGap",
                gap >= minGap,
            )
        }
    }

    private val testViewports = listOf(960f, 1080f, 1200f)

    @Test
    fun allTypographyTokensStayCrispAndMeetTargetRanges() {
        for ((name, scale) in CarrierTypography.allScaleTokens) {
            assertTrue("Token $name ($scale) must be <= ${CarrierTypography.MAX_CRISP_SCALE}", scale <= CarrierTypography.MAX_CRISP_SCALE)
            assertTrue("Token $name ($scale) must be >= 0.40", scale >= 0.40f)
        }

        // Settings targets
        assertTrue(CarrierTypography.SETTINGS_ROW in 0.52f..0.55f)
        assertTrue(CarrierTypography.SETTINGS_SECTION_HEADER == 0.44f)
        assertTrue(CarrierTypography.SETTINGS_SECONDARY_BTN == 0.50f)
        assertTrue(CarrierTypography.PRIMARY_CTA in 0.56f..0.60f)

        // About targets
        assertTrue(CarrierTypography.ABOUT_APP_NAME == 0.72f)
        assertTrue(CarrierTypography.ABOUT_VERSION in 0.44f..0.46f)
        assertTrue(CarrierTypography.ABOUT_TRUST in 0.44f..0.46f)
        assertTrue(CarrierTypography.ABOUT_FOOTER in 0.44f..0.46f)
        assertTrue(CarrierTypography.ABOUT_RATE_BTN in 0.50f..0.56f)
        assertTrue(CarrierTypography.ABOUT_CLOSE_BTN in 0.50f..0.56f)

        // Hangar, Flight Brief, HUD targets
        assertTrue(CarrierTypography.HANGAR_ORD_LINE in 0.40f..0.44f)
        assertTrue(CarrierTypography.BRIEF_BODY == 0.44f)
        assertTrue(CarrierTypography.HUD_METER_LABEL in 0.40f..0.44f)
        assertTrue(CarrierTypography.HUD_METER_PERCENT in 0.40f..0.44f)
        assertTrue(CarrierTypography.HUD_CARRIER_STATUS in 0.40f..0.44f)
    }

    @Test
    fun settingsModalGeometryAndGlyphsFitWithoutOverlap() {
        assertTrue("Settings card must be widened to 720", CarrierUiLayout.SETTINGS_CARD_W >= 720f)

        val rows = listOf(
            "Sound Effects" to listOf("ON", "OFF"),
            "Music" to MusicMode.entries.map { it.label },
            "Haptics" to listOf("ON", "OFF"),
            "Default Mode" to FlightMode.entries.map { it.shortTag },
            "Invert Pitch" to listOf("ON", "OFF"),
            "Reduced Motion" to listOf("ON", "OFF"),
        )

        for (w in testViewports) {
            val l = CarrierUiLayout(w)
            val tag = "Settings@$w"
            val screen = HitRect(0f, 0f, w, WorldConstants.VIRTUAL_H)
            assertContained(screen, l.settingsCard, "$tag card")

            val controls = listOf(
                "headerClose" to l.setHeaderCloseRect,
                "sfx" to l.setSfxRect,
                "music" to l.setMusicRect,
                "haptics" to l.setHapticsRect,
                "defaultMode" to l.setDefaultModeRect,
                "invertPitch" to l.setInvertPitchRect,
                "reducedMotion" to l.setReducedMotionRect,
                "resetScores" to l.setResetScoresRect,
                "about" to l.setAboutRect,
                "done" to l.setCloseRect,
            )
            assertMinTouchTargets(controls, tag)
            assertDisjoint(controls, tag)
            controls.forEach { (name, rect) -> assertContained(l.settingsCard, rect, "$tag $name") }

            // Check every row label + value/toggle fits with icon inset and generous center gap
            val colW = l.setSfxRect.w
            val switchReserve = CarrierUiLayout.SETTINGS_ROW_INSET + CarrierUiLayout.SETTINGS_TOGGLE_SWITCH_W
            for ((label, values) in rows) {
                val hasIcon = label != "Default Mode"
                val leftPad = if (hasIcon) CarrierUiLayout.SETTINGS_ICON_TEXT_LEFT else CarrierUiLayout.SETTINGS_ROW_INSET
                val usesSwitch = label in setOf("Sound Effects", "Haptics", "Invert Pitch", "Reduced Motion")
                if (usesSwitch) {
                    val labelW = textWidth(label, CarrierTypography.SETTINGS_ROW)
                    val maxW = colW - leftPad - switchReserve - 10f
                    assertTrue("$tag switch row '$label' w=$labelW exceeds maxW=$maxW", labelW <= maxW)
                } else {
                    val innerW = colW - leftPad - CarrierUiLayout.SETTINGS_ROW_INSET
                    for (value in values) {
                        val combined = textWidth(label, CarrierTypography.SETTINGS_ROW) +
                            textWidth(value, CarrierTypography.SETTINGS_ROW)
                        assertTrue(
                            "$tag row '$label' / '$value' combined=$combined exceeds innerW=$innerW",
                            combined <= innerW - 12f,
                        )
                    }
                }
            }
            assertTrue("$tag row text fits vertically", capHeight(CarrierTypography.SETTINGS_ROW) <= l.setSfxRect.h - 16f)

            // Symmetric clearance between centered title and top-right X close button
            val titleHalfW = textWidth("SETTINGS", CarrierTypography.SETTINGS_TITLE) * 0.5f
            assertTrue(
                "$tag title clears top-right X close button",
                l.settingsCard.centerX + titleHalfW <= l.setHeaderCloseRect.x - 16f,
            )

            // Section headers and action buttons
            assertTrue(textWidth("AUDIO & FEEDBACK", CarrierTypography.SETTINGS_SECTION_HEADER) <= colW)
            assertTrue(textWidth("FLIGHT & ACCESSIBILITY", CarrierTypography.SETTINGS_SECTION_HEADER) <= colW)
            assertTrue(textWidth("RESET HIGH SCORES", CarrierTypography.SETTINGS_SECONDARY_BTN) <= l.setResetScoresRect.w - 24f)
            assertTrue(textWidth("ABOUT CARRIER FURY", CarrierTypography.SETTINGS_SECONDARY_BTN) <= l.setAboutRect.w - 24f)
            assertTrue(textWidth("DONE", CarrierTypography.PRIMARY_CTA) <= l.setCloseRect.w - 24f)

            assertVerticalOrder(
                listOf(
                    Triple("cardTop", l.settingsCard.top, l.settingsCard.top),
                    Triple("title", inkTop(l.settingsTitleY, CarrierTypography.SETTINGS_TITLE), inkBottom(l.settingsTitleY, CarrierTypography.SETTINGS_TITLE)),
                    Triple("headers", inkTop(l.settingsHeaderY, CarrierTypography.SETTINGS_SECTION_HEADER), inkBottom(l.settingsHeaderY, CarrierTypography.SETTINGS_SECTION_HEADER)),
                    Triple("row1", l.setSfxRect.top, l.setSfxRect.y),
                    Triple("row2", l.setMusicRect.top, l.setMusicRect.y),
                    Triple("row3", l.setHapticsRect.top, l.setHapticsRect.y),
                    Triple("secondary", l.setResetScoresRect.top, l.setResetScoresRect.y),
                    Triple("done", l.setCloseRect.top, l.setCloseRect.y),
                    Triple("cardBottom", l.settingsCard.y, l.settingsCard.y),
                ),
                tag,
                minGap = 6f,
            )
        }
    }

    @Test
    fun aboutModalGeometryTrustPillAndGlyphsFitWithoutOverlap() {
        assertTrue("About card must be widened to 540", CarrierUiLayout.ABOUT_CARD_W >= 540f)
        assertTrue("Trust pill must be >= 380x34", CarrierUiLayout.ABOUT_TRUST_PILL_W >= 380f && CarrierUiLayout.ABOUT_TRUST_PILL_H >= 34f)

        for (w in testViewports) {
            val l = CarrierUiLayout(w)
            val tag = "About@$w"
            val screen = HitRect(0f, 0f, w, WorldConstants.VIRTUAL_H)
            assertContained(screen, l.aboutCard, "$tag card")

            val controls = listOf(
                "headerClose" to l.aboutHeaderCloseRect,
                "rate" to l.aboutRateRect,
                "close" to l.aboutCloseRect,
            )
            assertMinTouchTargets(controls, tag)
            assertDisjoint(controls, tag)
            controls.forEach { (name, rect) -> assertContained(l.aboutCard, rect, "$tag $name") }
            assertContained(l.aboutCard, l.aboutTrustPillRect, "$tag trustPill")
            assertTrue(
                "$tag logo clears top-right X close",
                l.aboutCard.centerX + CarrierUiLayout.ABOUT_LOGO_SIZE * 0.5f <= l.aboutHeaderCloseRect.x - 16f,
            )

            val maxW = l.aboutCard.w - 32f
            assertTrue(textWidth("CARRIER FURY", CarrierTypography.ABOUT_APP_NAME) <= maxW)
            assertTrue(textWidth("v10.10.10 (10000)", CarrierTypography.ABOUT_VERSION) <= maxW)
            assertTrue(
                "$tag trust text fits pill",
                textWidth("Offline - Ad-free - No data collected", CarrierTypography.ABOUT_TRUST) <= l.aboutTrustPillRect.w - 28f,
            )
            assertTrue(
                "$tag trust text fits pill height",
                capHeight(CarrierTypography.ABOUT_TRUST) <= l.aboutTrustPillRect.h - 10f,
            )
            assertTrue(textWidth("Happy Puppy Apps  |  MIT License", CarrierTypography.ABOUT_FOOTER) <= maxW)
            assertTrue(textWidth("RATE ON PLAY", CarrierTypography.ABOUT_RATE_BTN) <= l.aboutRateRect.w - 20f)
            assertTrue(textWidth("CLOSE", CarrierTypography.ABOUT_CLOSE_BTN) <= l.aboutCloseRect.w - 20f)

            assertVerticalOrder(
                listOf(
                    Triple("cardTop", l.aboutCard.top, l.aboutCard.top),
                    Triple("logo", l.aboutLogoY + CarrierUiLayout.ABOUT_LOGO_SIZE, l.aboutLogoY),
                    Triple("appName", inkTop(l.aboutAppNameY, CarrierTypography.ABOUT_APP_NAME), inkBottom(l.aboutAppNameY, CarrierTypography.ABOUT_APP_NAME)),
                    Triple("version", inkTop(l.aboutVersionY, CarrierTypography.ABOUT_VERSION), inkBottom(l.aboutVersionY, CarrierTypography.ABOUT_VERSION)),
                    Triple("trustPill", l.aboutTrustPillRect.top, l.aboutTrustPillRect.y),
                    Triple("footer", inkTop(l.aboutFooterY, CarrierTypography.ABOUT_FOOTER), inkBottom(l.aboutFooterY, CarrierTypography.ABOUT_FOOTER)),
                    Triple("buttons", l.aboutRateRect.top, l.aboutRateRect.y),
                    Triple("cardBottom", l.aboutCard.y, l.aboutCard.y),
                ),
                tag,
                minGap = 6f,
            )
        }
    }

    @Test
    fun topHudBarClearsRadarStripAndKeepsTwoRowsReadable() {
        for (w in testViewports) {
            val l = CarrierUiLayout(w)
            val tag = "HUD@$w"
            val hudRect = HitRect(0f, WorldConstants.HUD_BOTTOM_Y, w, WorldConstants.HUD_HEIGHT)

            assertContained(hudRect, l.pauseBtnRect, "$tag pauseBtn")
            assertContained(hudRect, l.hudRadarRect, "$tag radar")
            assertContained(hudRect, l.hudFuelBarRect, "$tag fuelBar")
            assertContained(hudRect, l.hudFuelAlertRect, "$tag fuelAlert")
            assertContained(hudRect, l.hudOilBarRect, "$tag oilBar")
            assertMinTouchTargets(listOf("pauseBtn" to l.pauseBtnRect), tag)

            // Horizontal non-overlap across left score -> FUEL/OIL -> bars -> pct -> radar -> lives -> pause
            val scoreRight = l.hudScoreX + maxOf(
                textWidth("999999", CarrierTypography.HUD_SCORE),
                textWidth("LCDR T9", CarrierTypography.HUD_RANK),
            )
            assertTrue("$tag scoreRight ($scoreRight) must clear meterLabelX (${l.hudMeterLabelX})", scoreRight <= l.hudMeterLabelX - 8f)

            val labelRight = l.hudMeterLabelX + textWidth("FUEL", CarrierTypography.HUD_METER_LABEL)
            assertTrue("$tag FUEL labelRight ($labelRight) must clear fuelAlert.x (${l.hudFuelAlertRect.x})", labelRight <= l.hudFuelAlertRect.x - 4f)

            assertTrue("$tag fuelAlert.right (${l.hudFuelAlertRect.right}) must clear meterPercentX (${l.hudMeterPercentX})", l.hudFuelAlertRect.right <= l.hudMeterPercentX - 4f)

            val pctRight = l.hudMeterPercentX + textWidth("100%", CarrierTypography.HUD_METER_PERCENT)
            assertTrue(
                "$tag pctRight ($pctRight) must clear radar.x (${l.hudRadarRect.x})",
                pctRight <= l.hudRadarRect.x - 16f,
            )

            // Lives icons right of radar must clear pause button
            val livesRight = l.hudLivesStartX + (WorldConstants.MAX_LIVES - 1) * 20f + 14f
            assertTrue("$tag livesRight ($livesRight) must clear pauseBtn.x (${l.pauseBtnRect.x})", livesRight <= l.pauseBtnRect.x - 12f)

            // Vertical separation: top HUD row vs bottom HUD row, and CV-9 label above radar
            assertVerticalOrder(
                listOf(
                    Triple("hudTop", hudRect.top, hudRect.top),
                    Triple("scoreRow", inkTop(l.hudTopRowY, CarrierTypography.HUD_SCORE), minOf(inkBottom(l.hudTopRowY, CarrierTypography.HUD_SCORE), l.hudFuelAlertRect.y)),
                    Triple("rankRow", maxOf(inkTop(l.hudBottomRowY, CarrierTypography.HUD_RANK), l.hudOilBarRect.top), inkBottom(l.hudBottomRowY, CarrierTypography.HUD_RANK)),
                    Triple("hudBottomBorder", hudRect.y + 2f, hudRect.y),
                ),
                "$tag-left",
                minGap = 4f,
            )

            val cv9Top = inkTop(l.hudCarrierStatusY, CarrierTypography.HUD_CARRIER_STATUS)
            val cv9Bot = inkBottom(l.hudCarrierStatusY, CarrierTypography.HUD_CARRIER_STATUS)
            assertTrue("$tag CV-9 top ($cv9Top) must stay inside HUD top (${hudRect.top})", cv9Top <= hudRect.top - 2f)
            assertTrue("$tag CV-9 bottom ($cv9Bot) must clear radar top (${l.hudRadarRect.top})", cv9Bot >= l.hudRadarRect.top + 1.5f)
            for (status in listOf("CV-9 100% | ASSIST", "CV-9 100% | AMIGA", "CV-9 UNDER ATTACK!")) {
                assertTrue(
                    "$tag status '$status' must fit over radar width (${l.hudRadarRect.w})",
                    textWidth(status, CarrierTypography.HUD_CARRIER_STATUS) <= l.hudRadarRect.w,
                )
            }
        }
    }

    @Test
    fun titleHangarFlightBriefPauseConfirmAndResultModalsFitWithoutOverlap() {
        val briefLines = listOf(
            "1. TAKEOFF: Push throttle right & pitch nose up (+6 deg).",
            "2. FLIP: Tap FLIP anytime for a 0.38s dogfight turnaround.",
            "3. ORDNANCE: Bombs flatten bases; Rockets crack Bunkers;",
            "   Torpedo must drop low (<= 155 alt) to sink warships.",
            "4. CLOUDS & DEFENSE: Fly high clouds (430-480) to dodge",
            "   flak; intercept Kate bombers before torpedoes hit CV-9!",
            "5. REFUEL & REARM: Land on CV-9 to refill fuel, oil & hull.",
        )

        val ordCardsCopy = listOf(
            Triple("15x BOMBS", "100-lb Gravity", listOf("Barracks / Decks", "Arcade Sight Pip")),
            Triple("8x ROCKETS", "5-inch AP", listOf("Cracks Bunkers", "Fast AA Kill")),
            Triple("1x TORPEDO", "Mark-13 Naval", listOf("Drop Alt <= 155", "Sinks Warships")),
        )

        for (w in testViewports) {
            val l = CarrierUiLayout(w)
            val fullScreen = HitRect(0f, 0f, w, WorldConstants.VIRTUAL_H)
            val belowHud = HitRect(0f, 0f, w, WorldConstants.HUD_BOTTOM_Y)

            // Title screen
            assertContained(fullScreen, l.titleCard, "Title@$w card")
            val titleControls = listOf(
                "arcade" to l.arcadeCardRect,
                "classic" to l.classicCardRect,
                "launch" to l.launchBtnRect,
                "brief" to l.briefBtnRect,
                "settings" to l.settingsBtnRect,
            )
            assertMinTouchTargets(titleControls, "Title@$w")
            assertDisjoint(titleControls, "Title@$w")
            titleControls.forEach { (n, r) -> assertContained(l.titleCard, r, "Title@$w $n") }
            for (line in listOf(
                "Recommended Default",
                "Wide Arrest + LSO Glide Cue",
                "Bomb-Sight Pip + Stall Help",
                "1990 Hardcore Envelope",
                "Strict Arrest + No Bomb Pip",
                "Sharp Stall + +20% Fuel Burn",
            )) {
                assertTrue("Title@$w '$line' fits mode card", textWidth(line, CarrierTypography.TITLE_MODE_BODY) <= l.arcadeCardRect.w - 20f)
            }
            assertTrue(textWidth("BEST: 999999 (LCDR)", CarrierTypography.TITLE_MODE_BEST) <= l.arcadeCardRect.w - 20f)
            assertTrue(textWidth("LAUNCH SORTIE (ASSIST)", CarrierTypography.PRIMARY_CTA) <= l.launchBtnRect.w - 24f)
            assertTrue(textWidth("FLIGHT BRIEF", CarrierTypography.SECONDARY_BTN) <= l.briefBtnRect.w - 24f)
            assertTrue(textWidth("SETTINGS", CarrierTypography.SECONDARY_BTN) <= l.settingsBtnRect.w - 24f)

            // Hangar screen
            assertContained(belowHud, l.hangarCard, "Hangar@$w card")
            val hangarControls = listOf(
                "bombs" to l.bombCardRect,
                "rockets" to l.rocketCardRect,
                "torpedo" to l.torpedoCardRect,
                "takeoff" to l.takeoffBtnRect,
            )
            assertMinTouchTargets(hangarControls, "Hangar@$w")
            assertDisjoint(hangarControls, "Hangar@$w")
            hangarControls.forEach { (n, r) -> assertContained(l.hangarCard, r, "Hangar@$w $n") }
            for (rank in NavalRank.entries) {
                val hdr = "HANGAR DECK - ${rank.title.uppercase()} (TOUR 2)"
                assertTrue("Hangar@$w header '$hdr' fits", textWidth(hdr, CarrierTypography.HANGAR_HEADER) <= l.hangarCard.w - 32f)
            }
            assertTrue(textWidth("WIRE TRAPPED - REFUELED & REPAIRED", CarrierTypography.HANGAR_HEADER) <= l.hangarCard.w - 32f)
            assertTrue(textWidth("FUEL 100%->100%  |  OIL 100%->100%  |  HULL 100%  |  MG 600", CarrierTypography.HANGAR_STATUS) <= l.hangarCard.w - 32f)
            assertTrue(textWidth("TARGETS: 4 ISLANDS  -  8 BUNKERS  -  6 SHIPS", CarrierTypography.HANGAR_TARGETS) <= l.hangarCard.w - 32f)
            for ((title, l1, rest) in ordCardsCopy) {
                assertTrue(textWidth(title, CarrierTypography.HANGAR_ORD_TITLE) <= l.bombCardRect.w - 16f)
                assertTrue(textWidth(l1, CarrierTypography.HANGAR_ORD_LINE) <= l.bombCardRect.w - 16f)
                for (ln in rest) {
                    assertTrue("Hangar@$w '$ln' fits ord card", textWidth(ln, CarrierTypography.HANGAR_ORD_LINE) <= l.bombCardRect.w - 16f)
                }
            }
            for (ord in OrdnanceType.entries) {
                assertTrue(textWidth("TAKE OFF (${ord.label.uppercase()})", CarrierTypography.PRIMARY_CTA) <= l.takeoffBtnRect.w - 24f)
            }
            assertVerticalOrder(
                listOf(
                    Triple("ordTop", l.bombCardRect.top, l.bombCardRect.top),
                    Triple("badge", l.bombCardRect.y + CarrierUiLayout.ORD_BADGE_OFFSET_Y + CarrierUiLayout.ORD_BADGE_RADIUS, l.bombCardRect.y + CarrierUiLayout.ORD_BADGE_OFFSET_Y - CarrierUiLayout.ORD_BADGE_RADIUS),
                    Triple("title", inkTop(l.bombCardRect.y + CarrierUiLayout.ORD_TITLE_OFFSET_Y, CarrierTypography.HANGAR_ORD_TITLE), inkBottom(l.bombCardRect.y + CarrierUiLayout.ORD_TITLE_OFFSET_Y, CarrierTypography.HANGAR_ORD_TITLE)),
                    Triple("l1", inkTop(l.bombCardRect.y + CarrierUiLayout.ORD_LINE1_OFFSET_Y, CarrierTypography.HANGAR_ORD_LINE), inkBottom(l.bombCardRect.y + CarrierUiLayout.ORD_LINE1_OFFSET_Y, CarrierTypography.HANGAR_ORD_LINE)),
                    Triple("l2", inkTop(l.bombCardRect.y + CarrierUiLayout.ORD_LINE2_OFFSET_Y, CarrierTypography.HANGAR_ORD_LINE), inkBottom(l.bombCardRect.y + CarrierUiLayout.ORD_LINE2_OFFSET_Y, CarrierTypography.HANGAR_ORD_LINE)),
                    Triple("l3", inkTop(l.bombCardRect.y + CarrierUiLayout.ORD_LINE3_OFFSET_Y, CarrierTypography.HANGAR_ORD_LINE), inkBottom(l.bombCardRect.y + CarrierUiLayout.ORD_LINE3_OFFSET_Y, CarrierTypography.HANGAR_ORD_LINE)),
                    Triple("ordBottom", l.bombCardRect.y, l.bombCardRect.y),
                ),
                "HangarOrdCard@$w",
                minGap = 6f,
            )

            // Flight Brief
            assertContained(fullScreen, l.briefCard, "Brief@$w card")
            val briefControls = listOf("headerClose" to l.briefHeaderCloseRect, "gotIt" to l.briefCloseRect)
            assertMinTouchTargets(briefControls, "Brief@$w")
            assertDisjoint(briefControls, "Brief@$w")
            briefControls.forEach { (n, r) -> assertContained(l.briefCard, r, "Brief@$w $n") }
            val briefTitleHalfW = textWidth("FLIGHT BRIEFING", CarrierTypography.BRIEF_TITLE) * 0.5f
            assertTrue(
                "Brief@$w title clears top-right X close button",
                l.briefCard.centerX + briefTitleHalfW <= l.briefHeaderCloseRect.x - 16f,
            )
            val briefMaxW = l.briefCard.right - 24f - l.briefTextX
            for (line in briefLines) {
                assertTrue("Brief@$w '$line' fits card", textWidth(line, CarrierTypography.BRIEF_BODY) <= briefMaxW)
            }
            val briefBands = mutableListOf(
                Triple("cardTop", l.briefCard.top, l.briefCard.top),
                Triple("title", inkTop(l.briefTitleY, CarrierTypography.BRIEF_TITLE), inkBottom(l.briefTitleY, CarrierTypography.BRIEF_TITLE)),
            )
            for (i in l.briefLineYs.indices) {
                briefBands += Triple("line$i", inkTop(l.briefLineYs[i], CarrierTypography.BRIEF_BODY), inkBottom(l.briefLineYs[i], CarrierTypography.BRIEF_BODY))
            }
            briefBands += Triple("closeBtn", l.briefCloseRect.top, l.briefCloseRect.y)
            briefBands += Triple("cardBottom", l.briefCard.y, l.briefCard.y)
            assertVerticalOrder(briefBands, "Brief@$w", minGap = 8f)

            // Pause
            assertContained(belowHud, l.pauseCard, "Pause@$w card")
            val pauseControls = listOf(
                "resume" to l.pauseResumeRect,
                "restart" to l.pauseRestartRect,
                "settings" to l.pauseSettingsRect,
                "menu" to l.pauseMenuRect,
            )
            assertMinTouchTargets(pauseControls, "Pause@$w")
            assertDisjoint(pauseControls, "Pause@$w")
            pauseControls.forEach { (n, r) -> assertContained(l.pauseCard, r, "Pause@$w $n") }
            assertTrue(textWidth("RESTART CAMPAIGN", CarrierTypography.SECONDARY_BTN) <= l.pauseRestartRect.w - 24f)
            assertTrue(textWidth("Lt. Junior Grade  |  SCORE 999999", CarrierTypography.MODAL_BODY) <= l.pauseCard.w - 32f)

            // Confirm Reset
            assertContained(fullScreen, l.confirmCard, "Confirm@$w card")
            val confirmControls = listOf("cancel" to l.confirmCancelRect, "reset" to l.confirmResetRect)
            assertMinTouchTargets(confirmControls, "Confirm@$w")
            assertDisjoint(confirmControls, "Confirm@$w")
            confirmControls.forEach { (n, r) -> assertContained(l.confirmCard, r, "Confirm@$w $n") }
            assertTrue(textWidth("RESET HIGH SCORES?", CarrierTypography.CONFIRM_TITLE) <= l.confirmCard.w - 32f)
            assertTrue(textWidth("Clears Arcade & Classic records.", CarrierTypography.MODAL_BODY) <= l.confirmCard.w - 32f)

            // Mission Complete & Game Over
            assertContained(belowHud, l.missionCard, "Mission@$w card")
            val mcControls = listOf("next" to l.missionNextRect, "menu" to l.missionMenuRect)
            assertMinTouchTargets(mcControls, "Mission@$w")
            assertDisjoint(mcControls, "Mission@$w")
            mcControls.forEach { (n, r) -> assertContained(l.missionCard, r, "Mission@$w $n") }
            assertTrue(textWidth("PROMOTED TO LT. JUNIOR GRADE", CarrierTypography.MODAL_SUBTITLE) <= l.missionCard.w - 32f)
            assertTrue(textWidth("+1 RESERVE HELLHAWK AWARDED!", CarrierTypography.MODAL_BODY) <= l.missionCard.w - 32f)

            assertContained(belowHud, l.gameOverCard, "GameOver@$w card")
            val goControls = listOf("playAgain" to l.gameOverPlayAgainRect, "menu" to l.gameOverMenuRect)
            assertMinTouchTargets(goControls, "GameOver@$w")
            assertDisjoint(goControls, "GameOver@$w")
            goControls.forEach { (n, r) -> assertContained(l.gameOverCard, r, "GameOver@$w $n") }
            assertTrue(textWidth("SCORE: 999999   BEST: 999999", CarrierTypography.MODAL_SUBTITLE) <= l.gameOverCard.w - 32f)
        }
    }

    @Test
    fun tabletAndFoldableViewportHeightsAlignHudAndModalLayouts() {
        val heights = listOf(540f, 600f, 720f, 995f)
        for (h in heights) {
            val l = CarrierUiLayout(960f, h)
            val tag = "Tablet@960x$h"
            assertTrue("$tag worldH should equal $h", l.worldH == h)
            assertTrue("$tag hudBottomY should anchor to worldH - HUD_HEIGHT", l.hudBottomY == h - WorldConstants.HUD_HEIGHT)

            val fullScreen = HitRect(0f, 0f, 960f, h)
            val hudRect = HitRect(0f, l.hudBottomY, 960f, WorldConstants.HUD_HEIGHT)
            val belowHud = HitRect(0f, 0f, 960f, l.hudBottomY)

            assertContained(hudRect, l.pauseBtnRect, "$tag pauseBtn")
            assertContained(hudRect, l.hudRadarRect, "$tag radar")
            assertContained(fullScreen, l.titleCard, "$tag titleCard")
            assertContained(fullScreen, l.settingsCard, "$tag settingsCard")
            assertContained(fullScreen, l.confirmCard, "$tag confirmCard")
            assertContained(fullScreen, l.briefCard, "$tag briefCard")
            assertContained(fullScreen, l.aboutCard, "$tag aboutCard")
            assertContained(belowHud, l.hangarCard, "$tag hangarCard")
            assertContained(belowHud, l.pauseCard, "$tag pauseCard")
            assertContained(belowHud, l.missionCard, "$tag missionCard")
            assertContained(belowHud, l.gameOverCard, "$tag gameOverCard")

            // Cards must vertically center in their respective regions (full worldH vs hudBottomY)
            assertTrue("$tag titleCard centered in worldH", kotlin.math.abs(l.titleCard.centerY - h * 0.5f) < 0.01f)
            assertTrue("$tag hangarCard centered below HUD", kotlin.math.abs(l.hangarCard.centerY - l.hudBottomY * 0.5f) < 0.01f)
        }
    }

    @Test
    fun allModalAndHudHitTargetsMeet64UnitPhysical48DpFloorAndStayDisjoint() {
        val minHit = ControlButtonStyle.MIN_TOUCH_TARGET_UNITS
        for (w in testViewports) {
            val l = CarrierUiLayout(w)
            val groups = mapOf(
                "HUD@$w" to listOf("pauseHit" to l.pauseBtnHitRect),
                "Title@$w" to listOf(
                    "arcade" to l.arcadeCardRect,
                    "classic" to l.classicCardRect,
                    "launch" to l.launchBtnHitRect,
                    "brief" to l.briefBtnHitRect,
                    "settings" to l.settingsBtnHitRect,
                ),
                "Hangar@$w" to listOf(
                    "bombs" to l.bombCardRect,
                    "rockets" to l.rocketCardRect,
                    "torpedo" to l.torpedoCardRect,
                    "takeoff" to l.takeoffBtnRect,
                ),
                "Pause@$w" to listOf(
                    "resume" to l.pauseResumeHitRect,
                    "restart" to l.pauseRestartHitRect,
                    "settings" to l.pauseSettingsHitRect,
                    "menu" to l.pauseMenuHitRect,
                ),
                "Mission@$w" to listOf(
                    "next" to l.missionNextHitRect,
                    "menu" to l.missionMenuHitRect,
                ),
                "GameOver@$w" to listOf(
                    "playAgain" to l.gameOverPlayAgainHitRect,
                    "menu" to l.gameOverMenuHitRect,
                ),
                "Settings@$w" to listOf(
                    "headerClose" to l.setHeaderCloseHitRect,
                    "sfx" to l.setSfxHitRect,
                    "music" to l.setMusicHitRect,
                    "haptics" to l.setHapticsHitRect,
                    "defaultMode" to l.setDefaultModeHitRect,
                    "invertPitch" to l.setInvertPitchHitRect,
                    "reducedMotion" to l.setReducedMotionHitRect,
                    "resetScores" to l.setResetScoresHitRect,
                    "about" to l.setAboutHitRect,
                    "done" to l.setCloseHitRect,
                ),
                "Confirm@$w" to listOf(
                    "cancel" to l.confirmCancelRect,
                    "reset" to l.confirmResetRect,
                ),
                "Brief@$w" to listOf(
                    "headerClose" to l.briefHeaderCloseHitRect,
                    "gotIt" to l.briefCloseRect,
                ),
                "About@$w" to listOf(
                    "headerClose" to l.aboutHeaderCloseHitRect,
                    "rate" to l.aboutRateRect,
                    "close" to l.aboutCloseRect,
                ),
            )
            for ((groupTag, targets) in groups) {
                for ((name, r) in targets) {
                    assertTrue(
                        "$groupTag $name hit=${r.w}x${r.h} must be >= ${minHit}u (>= 48dp on 411dp phone)",
                        r.w >= minHit && r.h >= minHit,
                    )
                }
                assertDisjoint(targets, "$groupTag-hit")
            }
        }
    }
}
