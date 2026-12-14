package com.happypuppy.carrierfury.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.carrierfury.sim.OrdnanceType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Zero-allocation ShapeRenderer vector iconography for in-flight touch controls,
 * Hangar loadout cards, and the top HUD pause button.
 *
 * Caller must have an active ShapeRenderer.begin(ShapeType.Filled) pass.
 */
object ControlIcons {
    private const val DEG_TO_RAD = (PI / 180.0).toFloat()

    // Precomputed trig constants for fixed icon orientations (zero per-frame trig)
    private val BOMB_COS = cos(-42.0 * PI / 180.0).toFloat()
    private val BOMB_SIN = sin(-42.0 * PI / 180.0).toFloat()
    private val ROCKET_COS = cos(36.0 * PI / 180.0).toFloat()
    private val ROCKET_SIN = sin(36.0 * PI / 180.0).toFloat()

    fun drawPauseIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        scale: Float = 1f,
    ) {
        val barW = 5.5f * scale
        val barH = 20f * scale
        val gap = 7f * scale
        val corner = 2f * scale
        val leftX = cx - gap * 0.5f - barW
        val rightX = cx + gap * 0.5f
        val bottomY = cy - barH * 0.5f
        GameUiPrimitives.drawRoundedRectFilled(shapes, leftX, bottomY, barW, barH, corner, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, rightX, bottomY, barW, barH, corner, color)
    }

    fun drawFlipIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        primaryColor: Color,
        accentColor: Color,
        scale: Float = 1f,
    ) {
        val rMid = 12.2f * scale
        val halfThick = 1.9f * scale
        val rIn = rMid - halfThick
        val rOut = rMid + halfThick
        val tipLen = 6.2f * scale
        val backLen = 1.4f * scale
        val barbHalfW = 5.4f * scale

        // Top clockwise turnaround arc (left -> right)
        shapes.color = primaryColor
        drawArcStroke(shapes, cx, cy, rIn, rOut, startDeg = 162f, endDeg = 26f, segments = 12)
        drawClockwiseArrowhead(shapes, cx, cy, rMid, angleDeg = 26f, tipLen, backLen, barbHalfW)

        // Bottom clockwise turnaround arc (right -> left)
        shapes.color = accentColor
        drawArcStroke(shapes, cx, cy, rIn, rOut, startDeg = 342f, endDeg = 206f, segments = 12)
        drawClockwiseArrowhead(shapes, cx, cy, rMid, angleDeg = 206f, tipLen, backLen, barbHalfW)
    }

    fun drawMgIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        primaryColor: Color,
        accentColor: Color,
        scale: Float = 1f,
    ) {
        val spacing = 9.4f * scale
        drawBulletCartridge(shapes, cx - spacing, cy - 0.8f * scale, primaryColor, accentColor, scale)
        drawBulletCartridge(shapes, cx, cy + 1.2f * scale, primaryColor, accentColor, scale)
        drawBulletCartridge(shapes, cx + spacing, cy - 0.8f * scale, primaryColor, accentColor, scale)
    }

    fun drawOrdnanceIcon(
        shapes: ShapeRenderer,
        ordnance: OrdnanceType,
        cx: Float,
        cy: Float,
        primaryColor: Color,
        accentColor: Color,
        detailColor: Color,
        scale: Float = 1f,
    ) {
        when (ordnance) {
            OrdnanceType.BOMBS -> drawBombIcon(shapes, cx, cy, primaryColor, accentColor, detailColor, scale)
            OrdnanceType.ROCKETS -> drawRocketIcon(shapes, cx, cy, primaryColor, accentColor, detailColor, scale)
            OrdnanceType.TORPEDO -> drawTorpedoIcon(shapes, cx, cy, primaryColor, accentColor, detailColor, scale)
        }
    }

    private fun drawBulletCartridge(
        shapes: ShapeRenderer,
        bx: Float,
        by: Float,
        primaryColor: Color,
        accentColor: Color,
        s: Float,
    ) {
        // Brass extraction rim + casing body
        shapes.color = accentColor
        shapes.rect(bx - 3.0f * s, by - 10.4f * s, 6.0f * s, 2.3f * s)
        shapes.rect(bx - 2.8f * s, by - 6.8f * s, 5.6f * s, 9.0f * s)

        // Tapered casing shoulder
        drawQuad(
            shapes,
            bx - 2.8f * s, by + 2.2f * s,
            bx + 2.8f * s, by + 2.2f * s,
            bx + 2.1f * s, by + 4.2f * s,
            bx - 2.1f * s, by + 4.2f * s,
        )

        // High-contrast pointed warhead tip
        shapes.color = primaryColor
        shapes.rect(bx - 2.1f * s, by + 4.2f * s, 4.2f * s, 2.5f * s)
        shapes.triangle(
            bx - 2.1f * s, by + 6.7f * s,
            bx + 2.1f * s, by + 6.7f * s,
            bx, by + 11.8f * s,
        )
    }

    private fun drawBombIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        primaryColor: Color,
        accentColor: Color,
        detailColor: Color,
        s: Float,
    ) {
        val c = BOMB_COS
        val sn = BOMB_SIN

        // Flared tail stabilizer fins (box fin silhouette)
        shapes.color = primaryColor
        drawRotQuad(shapes, cx, cy, c, sn, s, -14.8f, -6.2f, -9.6f, -3.6f, -9.6f, 3.6f, -14.8f, 6.2f)
        // Rear fin end-plate highlight
        shapes.color = accentColor
        drawRotQuad(shapes, cx, cy, c, sn, s, -15.4f, -6.2f, -13.6f, -6.2f, -13.6f, 6.2f, -15.4f, 6.2f)

        // Tail collar + tapered rear fuselage
        shapes.color = primaryColor
        drawRotQuad(shapes, cx, cy, c, sn, s, -10.0f, -2.5f, -6.5f, -3.2f, -6.5f, 3.2f, -10.0f, 2.5f)
        drawRotQuad(shapes, cx, cy, c, sn, s, -6.5f, -3.2f, -1.0f, -6.0f, -1.0f, 6.0f, -6.5f, 3.2f)
        // Plump main body + rounded hemispherical nose
        drawRotQuad(shapes, cx, cy, c, sn, s, -1.0f, -6.0f, 5.2f, -6.0f, 5.2f, 6.0f, -1.0f, 6.0f)
        val noseCx = cx + (5.2f * c) * s
        val noseCy = cy + (5.2f * sn) * s
        shapes.circle(noseCx, noseCy, 6.0f * s, 16)

        // Warhead band stripe + nose fuse cap
        shapes.color = detailColor
        drawRotQuad(shapes, cx, cy, c, sn, s, 2.2f, -6.0f, 5.2f, -6.0f, 5.2f, 6.0f, 2.2f, 6.0f)
        shapes.color = accentColor
        drawRotTriangle(shapes, cx, cy, c, sn, s, 10.6f, -2.0f, 10.6f, 2.0f, 13.6f, 0f)
    }

    private fun drawRocketIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        primaryColor: Color,
        accentColor: Color,
        detailColor: Color,
        s: Float,
    ) {
        val c = ROCKET_COS
        val sn = ROCKET_SIN

        // Outer exhaust flame cone
        shapes.color = detailColor
        drawRotTriangle(shapes, cx, cy, c, sn, s, -9.2f, -3.2f, -9.2f, 3.2f, -17.6f, 0f)
        shapes.color = primaryColor
        drawRotTriangle(shapes, cx, cy, c, sn, s, -9.2f, -1.6f, -9.2f, 1.6f, -13.8f, 0f)

        // Swept-back delta tail fins
        shapes.color = accentColor
        drawRotTriangle(shapes, cx, cy, c, sn, s, -9.8f, 3.0f, -2.4f, 3.0f, -10.8f, 8.2f)
        drawRotTriangle(shapes, cx, cy, c, sn, s, -9.8f, -3.0f, -2.4f, -3.0f, -10.8f, -8.2f)

        // Sleek cylindrical rocket tube
        shapes.color = primaryColor
        drawRotQuad(shapes, cx, cy, c, sn, s, -9.4f, -3.2f, 6.4f, -3.2f, 6.4f, 3.2f, -9.4f, 3.2f)

        // Pointed warhead collar + sharp nose cone
        shapes.color = accentColor
        drawRotQuad(shapes, cx, cy, c, sn, s, 3.8f, -3.2f, 6.4f, -3.2f, 6.4f, 3.2f, 3.8f, 3.2f)
        drawRotTriangle(shapes, cx, cy, c, sn, s, 6.4f, -3.3f, 6.4f, 3.3f, 16.0f, 0f)
    }

    private fun drawTorpedoIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        primaryColor: Color,
        accentColor: Color,
        detailColor: Color,
        s: Float,
    ) {
        val ty = cy + 3.0f * s

        // Rear propeller blades + tail stabilizer fins
        shapes.color = detailColor
        shapes.rect(cx - 16.8f * s, ty - 5.4f * s, 2.4f * s, 10.8f * s)
        shapes.color = primaryColor
        drawQuad(
            shapes,
            cx - 14.4f * s, ty - 4.8f * s,
            cx - 10.2f * s, ty - 3.6f * s,
            cx - 10.2f * s, ty + 3.6f * s,
            cx - 14.4f * s, ty + 4.8f * s,
        )

        // Tapered tail cone + streamlined horizontal hull
        drawQuad(
            shapes,
            cx - 14.8f * s, ty - 1.8f * s,
            cx - 9.2f * s, ty - 3.9f * s,
            cx - 9.2f * s, ty + 3.9f * s,
            cx - 14.8f * s, ty + 1.8f * s,
        )
        shapes.rect(cx - 9.2f * s, ty - 3.9f * s, 15.2f * s, 7.8f * s)

        // Contrasting naval warhead band + blunt hemispherical nose
        shapes.color = accentColor
        shapes.rect(cx + 5.8f * s, ty - 3.9f * s, 4.6f * s, 7.8f * s)
        shapes.circle(cx + 10.4f * s, ty, 3.9f * s, 16)

        // Stylized horizontal water-wake dashes underneath
        shapes.color = detailColor
        shapes.rect(cx - 13.0f * s, cy - 6.2f * s, 10.5f * s, 2.0f * s)
        shapes.rect(cx + 0.5f * s, cy - 6.2f * s, 10.5f * s, 2.0f * s)
        shapes.rect(cx - 7.5f * s, cy - 9.8f * s, 13.5f * s, 1.8f * s)
    }

    private fun drawArcStroke(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        rIn: Float,
        rOut: Float,
        startDeg: Float,
        endDeg: Float,
        segments: Int,
    ) {
        val step = (endDeg - startDeg) / segments
        var a0 = startDeg * DEG_TO_RAD
        var cos0 = cos(a0)
        var sin0 = sin(a0)
        for (i in 1..segments) {
            val a1 = (startDeg + step * i) * DEG_TO_RAD
            val cos1 = cos(a1)
            val sin1 = sin(a1)
            val ix0 = cx + rIn * cos0
            val iy0 = cy + rIn * sin0
            val ox0 = cx + rOut * cos0
            val oy0 = cy + rOut * sin0
            val ix1 = cx + rIn * cos1
            val iy1 = cy + rIn * sin1
            val ox1 = cx + rOut * cos1
            val oy1 = cy + rOut * sin1
            shapes.triangle(ix0, iy0, ox0, oy0, ox1, oy1)
            shapes.triangle(ix0, iy0, ox1, oy1, ix1, iy1)
            cos0 = cos1
            sin0 = sin1
        }
    }

    private fun drawClockwiseArrowhead(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        rMid: Float,
        angleDeg: Float,
        tipLen: Float,
        backLen: Float,
        barbHalfW: Float,
    ) {
        val rad = angleDeg * DEG_TO_RAD
        val rx = cos(rad)
        val ry = sin(rad)
        // Clockwise unit tangent at angle rad
        val tx = ry
        val ty = -rx

        val px = cx + rMid * rx
        val py = cy + rMid * ry
        val tipX = px + tx * tipLen
        val tipY = py + ty * tipLen
        val baseX = px - tx * backLen
        val baseY = py - ty * backLen

        shapes.triangle(
            tipX, tipY,
            baseX + rx * barbHalfW, baseY + ry * barbHalfW,
            baseX - rx * barbHalfW, baseY - ry * barbHalfW,
        )
    }

    private fun drawQuad(
        shapes: ShapeRenderer,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        x3: Float,
        y3: Float,
    ) {
        shapes.triangle(x0, y0, x1, y1, x2, y2)
        shapes.triangle(x0, y0, x2, y2, x3, y3)
    }

    private fun drawRotQuad(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        c: Float,
        sn: Float,
        s: Float,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        x3: Float,
        y3: Float,
    ) {
        val wx0 = cx + (x0 * c - y0 * sn) * s
        val wy0 = cy + (x0 * sn + y0 * c) * s
        val wx1 = cx + (x1 * c - y1 * sn) * s
        val wy1 = cy + (x1 * sn + y1 * c) * s
        val wx2 = cx + (x2 * c - y2 * sn) * s
        val wy2 = cy + (x2 * sn + y2 * c) * s
        val wx3 = cx + (x3 * c - y3 * sn) * s
        val wy3 = cy + (x3 * sn + y3 * c) * s
        drawQuad(shapes, wx0, wy0, wx1, wy1, wx2, wy2, wx3, wy3)
    }

    private fun drawRotTriangle(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        c: Float,
        sn: Float,
        s: Float,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
    ) {
        shapes.triangle(
            cx + (x0 * c - y0 * sn) * s,
            cy + (x0 * sn + y0 * c) * s,
            cx + (x1 * c - y1 * sn) * s,
            cy + (x1 * sn + y1 * c) * s,
            cx + (x2 * c - y2 * sn) * s,
            cy + (x2 * sn + y2 * c) * s,
        )
    }
}
