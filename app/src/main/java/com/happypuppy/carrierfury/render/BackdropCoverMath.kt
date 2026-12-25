package com.happypuppy.carrierfury.render

import kotlin.math.max

/**
 * Pure-Kotlin cover-aspect backdrop scaling with camera-shake and parallax overscan.
 * Zero android.* or com.badlogic.gdx.* imports so JVM unit tests verify zero exposed strips
 * across 16:9, 20:9, 16:10, and 4:3 viewports.
 */
object BackdropCoverMath {
    const val DEFAULT_OVERSCAN = 16f
    const val MIN_SHAKE_MARGIN = 10f

    data class DrawRect(
        var x: Float = 0f,
        var y: Float = 0f,
        var w: Float = 0f,
        var h: Float = 0f,
    ) {
        val right: Float get() = x + w
        val top: Float get() = y + h
    }

    fun computeCoverBackdrop(
        texW: Float,
        texH: Float,
        camLeftX: Float,
        worldW: Float,
        worldH: Float,
        theaterWidth: Float,
        out: DrawRect,
        overscan: Float = DEFAULT_OVERSCAN,
        shakeMargin: Float = MIN_SHAKE_MARGIN,
    ): DrawRect {
        val safeTexW = max(texW, 1f)
        val safeTexH = max(texH, 1f)
        val scale = max(
            (worldW + overscan * 2f) / safeTexW,
            (worldH + overscan * 2f) / safeTexH,
        )
        val drawW = safeTexW * scale
        val drawH = safeTexH * scale
        val rawParallax = (((camLeftX / max(theaterWidth, 1f)) - 0.5f) * 32f) * 0.25f
        val maxShift = ((drawW - worldW) * 0.5f - shakeMargin).coerceAtLeast(0f)
        val clampedParallax = rawParallax.coerceIn(-maxShift, maxShift)

        out.x = camLeftX + (worldW - drawW) * 0.5f - clampedParallax
        out.y = (worldH - drawH) * 0.5f
        out.w = drawW
        out.h = drawH
        return out
    }
}
