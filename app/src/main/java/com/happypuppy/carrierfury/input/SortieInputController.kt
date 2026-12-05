package com.happypuppy.carrierfury.input

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.Viewport
import com.happypuppy.carrierfury.sim.ControlInput
import com.happypuppy.carrierfury.sim.GamePhase
import com.happypuppy.carrierfury.sim.HudSnapshot
import com.happypuppy.carrierfury.sim.LsoGuidance
import com.happypuppy.carrierfury.ui.ActiveSheet
import com.happypuppy.carrierfury.ui.GameUiPalette
import com.happypuppy.carrierfury.ui.GameUiPrimitives
import com.happypuppy.carrierfury.ui.SortieHudAndModals
import kotlin.math.sqrt

/**
 * Pointer-isolated multi-touch flight stick + FLIP + MG + ORD + GEAR controls
 * plus hardware keyboard bindings and strict modal input consumption.
 */
class SortieInputController(
    private val uiViewport: Viewport,
    private val hudAndModals: SortieHudAndModals,
    private val onPauseToggle: () -> Unit,
    private val onQuickBack: () -> Unit,
) : InputAdapter() {

    private val scratchVec = Vector2()
    private val layout = GlyphLayout()

    private val controlState = ControlInput()

    // Active pointer IDs (-1 = inactive)
    private var stickPointerId = -1
    private var flipPointerId = -1
    private var mgPointerId = -1
    private var ordPointerId = -1
    private var gearPointerId = -1

    private var stickKnobX = 0f
    private var stickKnobY = 0f
    private var stickAxisX = 0f
    private var stickAxisY = 0f

    // Virtual button geometry in UI viewport coordinates (0..worldW, 0..540)
    private var worldW = 960f
    private val stickCenterX = 112f
    private val stickCenterY = 110f
    private val stickMaxRadius = 60f
    private val stickDeadzone = 0.12f

    private val flipCenterX = 212f
    private val flipCenterY = 86f
    private val flipRadius = 30f

    private val mgRadius = 42f
    private val ordRadius = 40f
    private val gearRadius = 32f

    private val stickRingColor = Color(0.13f, 0.83f, 0.93f, 0.35f)
    private val controlFillColor = Color(0.067f, 0.094f, 0.173f, 0.72f)
    private val controlPressedColor = Color(0.13f, 0.83f, 0.93f, 0.45f)
    private val mgFillColor = Color(0.96f, 0.62f, 0.04f, 0.34f)
    private val ordFillColor = Color(0.98f, 0.44f, 0.52f, 0.34f)

    fun updateLayout(viewportWorldWidth: Float) {
        worldW = viewportWorldWidth
        if (stickPointerId < 0) {
            stickKnobX = stickCenterX
            stickKnobY = stickCenterY
        }
    }

    private fun mgCenterX(): Float = worldW - 68f
    private fun mgCenterY(): Float = 98f
    private fun ordCenterX(): Float = worldW - 160f
    private fun ordCenterY(): Float = 86f
    private fun gearCenterX(): Float = worldW - 74f
    private fun gearCenterY(): Float = 186f

    fun clearActivePointers() {
        stickPointerId = -1
        flipPointerId = -1
        mgPointerId = -1
        ordPointerId = -1
        gearPointerId = -1
        stickKnobX = stickCenterX
        stickKnobY = stickCenterY
        stickAxisX = 0f
        stickAxisY = 0f
        controlState.pitchInput = 0f
        controlState.throttleDelta = 0f
        controlState.firingMg = false
        controlState.fireOrdnancePressed = false
        controlState.flipPressed = false
        controlState.gearTogglePressed = false
    }

    fun buildFrameInput(phase: GamePhase): ControlInput {
        if (phase != GamePhase.PLAYING || hudAndModals.activeSheet != ActiveSheet.NONE) {
            controlState.pitchInput = 0f
            controlState.throttleDelta = 0f
            controlState.firingMg = false
            return controlState
        }

        // Combine keyboard + touch cleanly
        var kbPitch = 0f
        if (Gdx.input.isKeyPressed(Input.Keys.W) || Gdx.input.isKeyPressed(Input.Keys.UP)) kbPitch += 1f
        if (Gdx.input.isKeyPressed(Input.Keys.S) || Gdx.input.isKeyPressed(Input.Keys.DOWN)) kbPitch -= 1f

        var kbThrottle = 0f
        if (Gdx.input.isKeyPressed(Input.Keys.D) || Gdx.input.isKeyPressed(Input.Keys.RIGHT)) kbThrottle += 1f
        if (Gdx.input.isKeyPressed(Input.Keys.A) || Gdx.input.isKeyPressed(Input.Keys.LEFT)) kbThrottle -= 1f

        val kbMg = Gdx.input.isKeyPressed(Input.Keys.SPACE) || Gdx.input.isKeyPressed(Input.Keys.Z)

        controlState.pitchInput = if (stickPointerId >= 0) stickAxisY else kbPitch
        controlState.throttleDelta = if (stickPointerId >= 0) stickAxisX else kbThrottle
        controlState.firingMg = (mgPointerId >= 0) || kbMg
        return controlState
    }

    override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        uiViewport.unproject(scratchVec.set(screenX.toFloat(), screenY.toFloat()))
        val wx = scratchVec.x
        val wy = scratchVec.y

        // Modal overlays consume 100% of pointer events
        if (hudAndModals.isOverlayBlocking()) {
            clearActivePointers()
            hudAndModals.handleOverlayTap(wx, wy)
            return true
        }

        // Top HUD pause button check
        if (hudAndModals.handleHudTap(wx, wy)) {
            clearActivePointers()
            return true
        }

        // Left Flight Stick
        if (stickPointerId < 0 && dist(wx, wy, stickCenterX, stickCenterY) <= stickMaxRadius + 24f) {
            stickPointerId = pointer
            updateStickFrom(wx, wy)
            return true
        }

        // FLIP button
        if (flipPointerId < 0 && dist(wx, wy, flipCenterX, flipCenterY) <= flipRadius + 10f) {
            flipPointerId = pointer
            controlState.flipPressed = true
            return true
        }

        // MG hold button
        if (mgPointerId < 0 && dist(wx, wy, mgCenterX(), mgCenterY()) <= mgRadius + 10f) {
            mgPointerId = pointer
            controlState.firingMg = true
            return true
        }

        // ORD release button
        if (ordPointerId < 0 && dist(wx, wy, ordCenterX(), ordCenterY()) <= ordRadius + 10f) {
            ordPointerId = pointer
            controlState.fireOrdnancePressed = true
            return true
        }

        // GEAR toggle button
        if (gearPointerId < 0 && dist(wx, wy, gearCenterX(), gearCenterY()) <= gearRadius + 10f) {
            gearPointerId = pointer
            controlState.gearTogglePressed = true
            return true
        }

        return true
    }

    override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
        if (hudAndModals.isOverlayBlocking()) return true
        uiViewport.unproject(scratchVec.set(screenX.toFloat(), screenY.toFloat()))
        if (pointer == stickPointerId) {
            updateStickFrom(scratchVec.x, scratchVec.y)
        }
        return true
    }

    override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        when (pointer) {
            stickPointerId -> {
                stickPointerId = -1
                stickKnobX = stickCenterX
                stickKnobY = stickCenterY
                stickAxisX = 0f
                stickAxisY = 0f
            }
            flipPointerId -> flipPointerId = -1
            mgPointerId -> {
                mgPointerId = -1
                controlState.firingMg = false
            }
            ordPointerId -> ordPointerId = -1
            gearPointerId -> gearPointerId = -1
        }
        return true
    }

    override fun keyDown(keycode: Int): Boolean {
        when (keycode) {
            Input.Keys.P,
            Input.Keys.ESCAPE -> {
                onPauseToggle()
                return true
            }
            Input.Keys.BACK -> {
                onQuickBack()
                return true
            }
            Input.Keys.F,
            Input.Keys.SHIFT_LEFT,
            Input.Keys.SHIFT_RIGHT -> {
                controlState.flipPressed = true
                return true
            }
            Input.Keys.X,
            Input.Keys.ENTER -> {
                controlState.fireOrdnancePressed = true
                return true
            }
            Input.Keys.G -> {
                controlState.gearTogglePressed = true
                return true
            }
        }
        return false
    }

    private fun updateStickFrom(wx: Float, wy: Float) {
        val dx = wx - stickCenterX
        val dy = wy - stickCenterY
        val len = sqrt(dx * dx + dy * dy)
        val clamped = len.coerceAtMost(stickMaxRadius)
        val nx = if (len > 1e-4f) dx / len else 0f
        val ny = if (len > 1e-4f) dy / len else 0f
        stickKnobX = stickCenterX + nx * clamped
        stickKnobY = stickCenterY + ny * clamped

        val magNorm = (clamped / stickMaxRadius).coerceIn(0f, 1f)
        if (magNorm < stickDeadzone) {
            stickAxisX = 0f
            stickAxisY = 0f
        } else {
            val scaled = (magNorm - stickDeadzone) / (1f - stickDeadzone)
            stickAxisX = nx * scaled
            stickAxisY = ny * scaled
        }
    }

    fun renderControls(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        hud: HudSnapshot,
    ) {
        if (hud.phase != GamePhase.PLAYING || hudAndModals.activeSheet != ActiveSheet.NONE) return

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Left Flight Stick base & throttle meter arc
        shapes.color = controlFillColor
        shapes.circle(stickCenterX, stickCenterY, stickMaxRadius, 28)
        shapes.color = stickRingColor
        shapes.circle(stickCenterX, stickCenterY, stickMaxRadius - 4f, 24)
        shapes.color = GameUiPalette.SURFACE_HUD
        shapes.circle(stickCenterX, stickCenterY, stickMaxRadius - 7f, 24)

        // Vertical throttle bar beside left edge of stick
        val thrBarX = stickCenterX - stickMaxRadius - 14f
        val thrBarY = stickCenterY - 40f
        shapes.color = GameUiPalette.SURFACE_HUD
        shapes.rect(thrBarX, thrBarY, 8f, 80f)
        shapes.color = GameUiPalette.ACCENT_PRIMARY
        shapes.rect(thrBarX + 1f, thrBarY + 1f, 6f, 78f * (hud.throttlePercent / 100f))

        // Stick knob
        shapes.color = if (stickPointerId >= 0) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_PRIMARY
        shapes.circle(stickKnobX, stickKnobY, 22f, 20)

        // FLIP button
        shapes.color = if (flipPointerId >= 0) controlPressedColor else controlFillColor
        shapes.circle(flipCenterX, flipCenterY, flipRadius, 22)
        shapes.color = GameUiPalette.ACCENT_PRIMARY
        shapes.circle(flipCenterX, flipCenterY, flipRadius - 3f, 22)
        shapes.color = controlFillColor
        shapes.circle(flipCenterX, flipCenterY, flipRadius - 5f, 22)

        // MG button
        val mgx = mgCenterX()
        val mgy = mgCenterY()
        shapes.color = if (mgPointerId >= 0) GameUiPalette.ACCENT_WARN else mgFillColor
        shapes.circle(mgx, mgy, mgRadius, 24)
        shapes.color = GameUiPalette.ACCENT_WARN
        shapes.circle(mgx, mgy, mgRadius - 3f, 24)
        shapes.color = if (mgPointerId >= 0) controlPressedColor else controlFillColor
        shapes.circle(mgx, mgy, mgRadius - 5.5f, 24)

        // ORD button
        val ox = ordCenterX()
        val oy = ordCenterY()
        shapes.color = if (ordPointerId >= 0) GameUiPalette.ACCENT_DANGER else ordFillColor
        shapes.circle(ox, oy, ordRadius, 24)
        shapes.color = GameUiPalette.ACCENT_DANGER
        shapes.circle(ox, oy, ordRadius - 3f, 24)
        shapes.color = if (ordPointerId >= 0) controlPressedColor else controlFillColor
        shapes.circle(ox, oy, ordRadius - 5.5f, 24)

        // GEAR toggle button (highlighted cyan near carrier)
        val gx = gearCenterX()
        val gy = gearCenterY()
        val gearHighlight = hud.lsoGuidance != LsoGuidance.NONE || hud.gearDown
        shapes.color = if (gearHighlight) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.BORDER_SUBTLE
        shapes.circle(gx, gy, gearRadius, 20)
        shapes.color = if (gearPointerId >= 0) controlPressedColor else controlFillColor
        shapes.circle(gx, gy, gearRadius - 3f, 20)

        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "FLIP", flipCenterX, flipCenterY, 0.42f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MG", mgx, mgy + 8f, 0.48f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "${hud.mgAmmo}", mgx, mgy - 12f, 0.36f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, hud.selectedOrdnance.shortCode, ox, oy + 9f, 0.42f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "x${hud.ordnanceCount}", ox, oy - 12f, 0.42f, GameUiPalette.TEXT_PRIMARY)
        val gearColor = if (hud.gearDown) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY
        GameUiPrimitives.drawCenteredText(batch, font, layout, "GEAR", gx, gy + 8f, 0.34f, gearColor)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, if (hud.gearDown) "DN" else "UP", gx, gy - 9f, 0.38f, gearColor,
        )
        batch.end()
    }

    private fun dist(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x1 - x2
        val dy = y1 - y2
        return sqrt(dx * dx + dy * dy)
    }
}
