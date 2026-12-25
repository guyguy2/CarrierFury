package com.happypuppy.carrierfury.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UiIconControlsTest {

    private val viewports = listOf(960f, 1080f, 1200f)

    private fun resolveAppDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (File(cwd, "src/main/java").exists()) cwd else File(cwd, "app")
    }

    @Test
    fun registryIsPureKotlinWithNoAndroidOrGdxImports() {
        val src = File(
            resolveAppDir(),
            "src/main/java/com/happypuppy/carrierfury/ui/CarrierUiControls.kt",
        ).readText()
        assertFalse("CarrierUiControls.kt must not import android.*", src.contains("import android."))
        assertFalse("CarrierUiControls.kt must not import com.badlogic.gdx.*", src.contains("import com.badlogic.gdx."))
    }

    @Test
    fun allControlsHaveUniqueIdsAndContentDescriptions() {
        val ids = CarrierUiControls.ALL.map { it.id }
        assertEquals("Control IDs must be unique", ids.size, ids.toSet().size)
        assertTrue("Registry must cover HUD, title, pause, end, settings, brief, about", CarrierUiControls.ALL.size >= 17)

        for (spec in CarrierUiControls.ALL) {
            assertTrue("${spec.id} contentDescription must be non-blank", spec.contentDescription.isNotBlank())
            assertTrue("${spec.id} minWidth >= 48", spec.minWidth >= CarrierUiControls.MIN_TOUCH_TARGET)
            assertTrue("${spec.id} minHeight >= 48", spec.minHeight >= CarrierUiControls.MIN_TOUCH_TARGET)
        }
    }

    @Test
    fun allIconControlsMeetTouchTargetFloorAndMaintainGaps() {
        for (w in viewports) {
            val l = CarrierUiLayout(w)
            val tag = "CarrierControls@$w"

            for (spec in CarrierUiControls.ALL) {
                val r = spec.boundsProvider(l)
                assertTrue("$tag ${spec.id} width=${r.w} >= ${spec.minWidth}", r.w >= spec.minWidth)
                assertTrue("$tag ${spec.id} height=${r.h} >= ${spec.minHeight}", r.h >= spec.minHeight)
                assertTrue("$tag ${spec.id} inside viewport", r.x >= 0f && r.right <= w)
            }

            // Gaps between neighboring controls in the same group
            val titleGap = l.settingsBtnRect.x - l.briefBtnRect.right
            assertTrue("$tag title brief/settings gap=$titleGap >= 8", titleGap >= CarrierUiControls.MIN_GAP)

            val pauseGaps = listOf(
                l.pauseResumeRect.y - l.pauseRestartRect.top,
                l.pauseRestartRect.y - l.pauseSettingsRect.top,
                l.pauseSettingsRect.y - l.pauseMenuRect.top,
            )
            pauseGaps.forEachIndexed { idx, gap ->
                assertTrue("$tag pause gap[$idx]=$gap >= 8", gap >= CarrierUiControls.MIN_GAP)
            }

            // Modal header X buttons have symmetric clearance from centered modal titles/logo
            val setSymClear = (l.setHeaderCloseRect.x - l.settingsCard.centerX)
            assertTrue("$tag settings close X symmetric clearance $setSymClear >= 120", setSymClear >= 120f)
            val briefSymClear = (l.briefHeaderCloseRect.x - l.briefCard.centerX)
            assertTrue("$tag brief close X symmetric clearance $briefSymClear >= 120", briefSymClear >= 120f)
            val aboutSymClear = (l.aboutHeaderCloseRect.x - (l.aboutCard.centerX + CarrierUiLayout.ABOUT_LOGO_SIZE * 0.5f))
            assertTrue("$tag about close X clears logo $aboutSymClear >= 24", aboutSymClear >= 24f)

            // Column gap in Settings >= 8
            val settingsColGap = l.setDefaultModeRect.x - l.setSfxRect.right
            assertTrue("$tag settings col gap=$settingsColGap >= 8", settingsColGap >= CarrierUiControls.MIN_GAP)
        }
    }
}
