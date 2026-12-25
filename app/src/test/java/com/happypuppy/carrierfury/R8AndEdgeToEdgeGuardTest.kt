package com.happypuppy.carrierfury

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class R8AndEdgeToEdgeGuardTest {
    private fun resolveAppDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (File(cwd, "proguard-rules.pro").exists()) cwd else File(cwd, "app")
    }

    @Test
    fun proguardRulesAvoidBlanketLibgdxKeepWildcards() {
        val proguardRules = File(resolveAppDir(), "proguard-rules.pro").readText()
        val activeLines = proguardRules.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .joinToString("\n")

        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.backends.android.**",
            !activeLines.contains("com.badlogic.gdx.backends.android.**"),
        )
        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.graphics.**",
            !activeLines.contains("com.badlogic.gdx.graphics.**"),
        )
        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.utils.**",
            !activeLines.contains("com.badlogic.gdx.utils.**"),
        )
        assertTrue(
            "proguard-rules.pro must not suppress all libGDX warnings with -dontwarn com.badlogic.gdx.**",
            !activeLines.contains("-dontwarn com.badlogic.gdx.**"),
        )
        assertTrue(
            "proguard-rules.pro must preserve JNI native methods and descriptors",
            activeLines.contains("-keepclasseswithmembernames,includedescriptorclasses") &&
                activeLines.contains("native <methods>;"),
        )
    }

    @Test
    fun api35StylesOmitDeprecatedBarColorsAndUseAlwaysCutout() {
        val stylesV35File = File(resolveAppDir(), "src/main/res/values-v35/styles.xml")
        assertTrue("values-v35/styles.xml must exist", stylesV35File.exists())
        val stylesV35Xml = stylesV35File.readText()

        assertTrue(
            "values-v35/styles.xml must override CarrierFuryTheme.Base",
            stylesV35Xml.contains("CarrierFuryTheme.Base"),
        )
        assertTrue(
            "values-v35/styles.xml must set windowBackground",
            stylesV35Xml.contains("android:windowBackground"),
        )
        assertTrue(
            "values-v35/styles.xml must set always cutout mode",
            stylesV35Xml.contains("always"),
        )
        assertTrue(
            "values-v35/styles.xml must omit deprecated statusBarColor",
            !stylesV35Xml.contains("android:statusBarColor"),
        )
        assertTrue(
            "values-v35/styles.xml must omit deprecated navigationBarColor",
            !stylesV35Xml.contains("android:navigationBarColor"),
        )
    }

    @Test
    fun androidManifestDeclaresGameCategoryAndLargeScreenConfigChanges() {
        val manifestFile = File(resolveAppDir(), "src/main/AndroidManifest.xml")
        assertTrue("AndroidManifest.xml must exist", manifestFile.exists())
        val manifestXml = manifestFile.readText()

        assertTrue(
            "AndroidManifest.xml <application> must declare android:appCategory=\"game\" for Android 16 large screens",
            manifestXml.contains("android:appCategory=\"game\""),
        )
        assertTrue(
            "AndroidManifest.xml activity configChanges must include smallestScreenSize",
            manifestXml.contains("smallestScreenSize"),
        )
        assertTrue(
            "AndroidManifest.xml activity configChanges must include uiMode",
            manifestXml.contains("uiMode"),
        )
        assertTrue(
            "AndroidManifest.xml activity configChanges must include density",
            manifestXml.contains("density"),
        )
    }

    @Test
    fun frameLoopGuardsPreventPerFrameIpcAndPauseVisualDrift() {
        val appDir = resolveAppDir()
        val launcherSrc = File(appDir, "src/main/java/com/happypuppy/carrierfury/AndroidLauncher.kt").readText()
        val gameSrc = File(appDir, "src/main/java/com/happypuppy/carrierfury/CarrierFuryGdxGame.kt").readText()
        val hudSrc = File(appDir, "src/main/java/com/happypuppy/carrierfury/ui/SortieHudAndModals.kt").readText()
        val inputSrc = File(appDir, "src/main/java/com/happypuppy/carrierfury/input/SortieInputController.kt").readText()

        // F4: Cached reduced motion (zero per-frame Settings.Global IPC)
        assertTrue(
            "AndroidLauncher must cache system reduced motion instead of passing ::readSystemReducedMotion directly",
            !launcherSrc.contains("systemReducedMotionProvider = ::readSystemReducedMotion") &&
                launcherSrc.contains("cachedSystemReducedMotion"),
        )
        assertTrue(
            "SortieHudAndModals must accept resolved reducedMotion instead of re-querying systemReducedMotionProvider",
            !hudSrc.contains("buildInfo.systemReducedMotionProvider()"),
        )

        // F3: touchCancelled override
        assertTrue(
            "SortieInputController must override touchCancelled for Android ACTION_CANCEL",
            inputSrc.contains("override fun touchCancelled("),
        )

        // F7: Splash reveal uses isRevealingUnderlying
        assertTrue(
            "SortieHudAndModals must render Title during splash.isRevealingUnderlying",
            hudSrc.contains("splash.isRevealingUnderlying"),
        )

        // F9: Pause freezes world visuals and zeros camera shake on non-PLAYING phases
        assertTrue(
            "CarrierFuryGdxGame must skip renderer.stepVisuals while PAUSED",
            gameSrc.contains("if (sim.phase != GamePhase.PAUSED)") &&
                gameSrc.contains("sim.phase != GamePhase.PLAYING"),
        )

        // F6: No per-frame String.format in HUD render loop
        assertTrue(
            "SortieHudAndModals must not call String.format per frame",
            !hudSrc.contains("String.format("),
        )
    }
}
