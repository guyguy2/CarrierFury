package com.happypuppy.carrierfury

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import com.happypuppy.carrierfury.ui.AppBuildInfo
import com.happypuppy.carrierfury.ui.SafeInsetsPx

class AndroidLauncher : AndroidApplication() {
    @Volatile
    private var firstFrameRendered: Boolean = false

    @Volatile
    private var cachedSystemReducedMotion: Boolean = false

    @Volatile
    private var cachedSafeInsetsPx: SafeInsetsPx = SafeInsetsPx.ZERO

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        val splashStartMs = SystemClock.uptimeMillis()
        splashScreen.setKeepOnScreenCondition {
            !firstFrameRendered && (SystemClock.uptimeMillis() - splashStartMs) < SPLASH_MAX_HOLD_MS
        }
        super.onCreate(savedInstanceState)
        cachedSystemReducedMotion = readSystemReducedMotion()
        configureEdgeToEdgeSystemBars()
        val config = AndroidApplicationConfiguration().apply {
            useAccelerometer = false
            useCompass = false
            useImmersiveMode = true
        }
        initialize(
            CarrierFuryGdxGame(
                buildInfo = readBuildInfo(),
                onRateApp = { openPlayStore() },
                onFirstFrameRendered = { firstFrameRendered = true },
                safeInsetsPxProvider = { cachedSafeInsetsPx },
            ),
            config,
        )
        installSafeAreaInsetsListener()
    }

    override fun onResume() {
        super.onResume()
        cachedSystemReducedMotion = readSystemReducedMotion()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            cachedSystemReducedMotion = readSystemReducedMotion()
            configureEdgeToEdgeSystemBars()
            window.decorView.requestApplyInsets()
        }
    }

    private fun installSafeAreaInsetsListener() {
        val decor = window.decorView
        decor.setOnApplyWindowInsetsListener { view, insets ->
            cachedSafeInsetsPx = extractSafeInsetsPx(insets)
            view.onApplyWindowInsets(insets)
        }
        decor.rootWindowInsets?.let { existing ->
            cachedSafeInsetsPx = extractSafeInsetsPx(existing)
        }
        decor.requestApplyInsets()
    }

    private fun extractSafeInsetsPx(insets: WindowInsets): SafeInsetsPx {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val cutout = insets.getInsets(WindowInsets.Type.displayCutout())
            val gestures = insets.getInsets(WindowInsets.Type.systemGestures())
            SafeInsetsPx(
                left = maxOf(cutout.left, gestures.left),
                right = maxOf(cutout.right, gestures.right),
                top = cutout.top,
                bottom = maxOf(cutout.bottom, gestures.bottom),
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val cutout = insets.displayCutout
            if (cutout != null) {
                SafeInsetsPx(
                    left = cutout.safeInsetLeft,
                    right = cutout.safeInsetRight,
                    top = cutout.safeInsetTop,
                    bottom = cutout.safeInsetBottom,
                )
            } else {
                SafeInsetsPx.ZERO
            }
        } else {
            SafeInsetsPx.ZERO
        }
    }

    private fun configureEdgeToEdgeSystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.apply {
                setSystemBarsAppearance(
                    0,
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                        WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                )
                systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                )
        }
    }

    private fun openPlayStore() {
        runOnUiThread {
            val marketIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("market://details?id=$packageName"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                startActivity(marketIntent)
            } catch (_: ActivityNotFoundException) {
                val webIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/details?id=$packageName"),
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    startActivity(webIntent)
                } catch (_: ActivityNotFoundException) {
                    // No Play Store or browser installed; ignore safely.
                }
            }
        }
    }

    private fun readBuildInfo(): AppBuildInfo {
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0)
        }
        val vName = pkgInfo.versionName ?: "1.0.0"
        val vCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.versionCode.toLong()
        }
        return AppBuildInfo(
            versionName = vName,
            versionCode = vCode,
            systemReducedMotion = cachedSystemReducedMotion,
            systemReducedMotionProvider = { cachedSystemReducedMotion },
        )
    }

    private fun readSystemReducedMotion(): Boolean {
        val animScale = try {
            Settings.Global.getFloat(
                contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f,
            )
        } catch (_: Exception) {
            1.0f
        }
        return animScale == 0f
    }

    companion object {
        private const val SPLASH_MAX_HOLD_MS = 1_200L
    }
}
