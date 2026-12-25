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
import com.happypuppy.carrierfury.sim.OrdnanceType
import com.happypuppy.carrierfury.ui.ActiveSheet
import com.happypuppy.carrierfury.ui.CarrierTypography
import com.happypuppy.carrierfury.ui.ControlButtonStyle
import com.happypuppy.carrierfury.ui.ControlButtonVisualState
import com.happypuppy.carrierfury.ui.ControlIcons
import com.happypuppy.carrierfury.ui.GameUiPalette
import com.happypuppy.carrierfury.ui.GameUiPrimitives
import com.happypuppy.carrierfury.ui.SortieHudAndModals
import kotlin.math.sqrt

/**
 * Pointer-isolated multi-touch flight stick + FLIP + MG + ORD controls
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
    private val flipRadius = ControlButtonStyle.FLIP_RADIUS

    private val mgRadius = ControlButtonStyle.MG_RADIUS
    private val ordRadius = ControlButtonStyle.ORD_RADIUS

    private val stickRingColor = Color(0.13f, 0.83f, 0.93f, 0.35f)
    private val controlFillColor = Color(0.067f, 0.094f, 0.173f, 0.82f)
    private val depletedFillColor = Color(0.043f, 0.063f, 0.125f, 0.72f)
    private val depletedHaloColor = Color(0.169f, 0.227f, 0.361f, 0.32f)
    private val depletedIconColor = Color(0.580f, 0.639f, 0.722f, 0.55f)
    private val flipHaloColor = Color(0.133f, 0.827f, 0.933f, 0.28f)
    private val mgFillColor = Color(0.96f, 0.62f, 0.04f, 0.34f)
    private val ordFillColor = Color(0.98f, 0.44f, 0.52f, 0.34f)

    // Zero-GC cached counter labels
    private var cachedMgAmmo = -1
    private var cachedMgAmmoText = "0"
    private var cachedOrdCount = -1
    private var cachedOrdCountText = "x0"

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

    fun clearActivePointers() {
        stickPointerId = -1
        flipPointerId = -1
        mgPointerId = -1
        ordPointerId = -1
        stickKnobX = stickCenterX
        stickKnobY = stickCenterY
        stickAxisX = 0f
        stickAxisY = 0f
        controlState.pitchInput = 0f
        controlState.throttleDelta = 0f
        controlState.firingMg = false
        controlState.fireOrdnancePressed = false
        controlState.flipPressed = false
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

        // FLIP button (180-degree turnaround icon)
        val flipState = ControlButtonStyle.resolveState(pressed = flipPointerId >= 0, ammoCount = null)
        drawControlCircle(
            shapes = shapes,
            cx = flipCenterX,
            cy = flipCenterY,
            radius = flipRadius,
            ringInset = 3f,
            fillInset = 5.2f,
            segments = 24,
            state = flipState,
            accentColor = GameUiPalette.ACCENT_PRIMARY,
            idleHaloColor = flipHaloColor,
        )
        val flipPrimaryCol = if (flipState == ControlButtonVisualState.PRESSED) {
            GameUiPalette.TEXT_ON_ACCENT
        } else {
            GameUiPalette.TEXT_PRIMARY
        }
        val flipAccentCol = if (flipState == ControlButtonVisualState.PRESSED) {
            GameUiPalette.TEXT_ON_ACCENT
        } else {
            GameUiPalette.ACCENT_PRIMARY
        }
        ControlIcons.drawFlipIcon(shapes, flipCenterX, flipCenterY, flipPrimaryCol, flipAccentCol, scale = 1.0f)

        // MG button (three-round .50-cal icon + ammo counter)
        val mgx = mgCenterX()
        val mgy = mgCenterY()
        val mgState = ControlButtonStyle.resolveState(pressed = mgPointerId >= 0, ammoCount = hud.mgAmmo)
        drawControlCircle(
            shapes = shapes,
            cx = mgx,
            cy = mgy,
            radius = mgRadius,
            ringInset = 3f,
            fillInset = 5.5f,
            segments = 24,
            state = mgState,
            accentColor = GameUiPalette.ACCENT_WARN,
            idleHaloColor = mgFillColor,
        )
        val mgIconPrimary = iconPrimaryColor(mgState)
        val mgIconAccent = iconAccentColor(mgState, GameUiPalette.ACCENT_WARN)
        ControlIcons.drawMgIcon(shapes, mgx, mgy + 9f, mgIconPrimary, mgIconAccent, scale = 0.96f)

        // ORD button (selected ordnance icon + count)
        val ox = ordCenterX()
        val oy = ordCenterY()
        val ordState = ControlButtonStyle.resolveState(pressed = ordPointerId >= 0, ammoCount = hud.ordnanceCount)
        drawControlCircle(
            shapes = shapes,
            cx = ox,
            cy = oy,
            radius = ordRadius,
            ringInset = 3f,
            fillInset = 5.5f,
            segments = 24,
            state = ordState,
            accentColor = GameUiPalette.ACCENT_DANGER,
            idleHaloColor = ordFillColor,
        )
        val ordIconPrimary = iconPrimaryColor(ordState)
        val ordIconAccent = iconAccentColor(ordState, GameUiPalette.ACCENT_DANGER)
        val ordDetailIdle = when (hud.selectedOrdnance) {
            OrdnanceType.BOMBS -> GameUiPalette.ACCENT_WARN
            OrdnanceType.ROCKETS -> GameUiPalette.ACCENT_WARN
            OrdnanceType.TORPEDO -> GameUiPalette.ACCENT_PRIMARY
        }
        val ordIconDetail = iconAccentColor(ordState, ordDetailIdle)
        ControlIcons.drawOrdnanceIcon(
            shapes = shapes,
            ordnance = hud.selectedOrdnance,
            cx = ox,
            cy = oy + 9f,
            primaryColor = ordIconPrimary,
            accentColor = ordIconAccent,
            detailColor = ordIconDetail,
            scale = 1.0f,
        )

        shapes.end()

        if (cachedMgAmmo != hud.mgAmmo) {
            cachedMgAmmo = hud.mgAmmo
            cachedMgAmmoText = hud.mgAmmo.toString()
        }
        if (cachedOrdCount != hud.ordnanceCount) {
            cachedOrdCount = hud.ordnanceCount
            cachedOrdCountText = "x${hud.ordnanceCount}"
        }

        batch.begin()
        GameUiPrimitives.drawCenteredText(
            batch = batch,
            font = font,
            layout = layout,
            text = cachedMgAmmoText,
            centerX = mgx,
            centerY = mgy - 16f,
            scale = CarrierTypography.CONTROL_MG_AMMO,
            color = counterTextColor(mgState),
        )
        GameUiPrimitives.drawCenteredText(
            batch = batch,
            font = font,
            layout = layout,
            text = cachedOrdCountText,
            centerX = ox,
            centerY = oy - 15f,
            scale = CarrierTypography.CONTROL_ORD_AMMO,
            color = counterTextColor(ordState),
        )
        batch.end()
    }

    private fun drawControlCircle(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        radius: Float,
        ringInset: Float,
        fillInset: Float,
        segments: Int,
        state: ControlButtonVisualState,
        accentColor: Color,
        idleHaloColor: Color,
    ) {
        shapes.color = when (state) {
            ControlButtonVisualState.IDLE -> idleHaloColor
            ControlButtonVisualState.PRESSED -> accentColor
            ControlButtonVisualState.DEPLETED -> depletedHaloColor
            ControlButtonVisualState.DEPLETED_PRESSED -> GameUiPalette.ACCENT_DANGER
        }
        shapes.circle(cx, cy, radius, segments)

        shapes.color = when (state) {
            ControlButtonVisualState.IDLE -> accentColor
            ControlButtonVisualState.PRESSED -> GameUiPalette.TEXT_PRIMARY
            ControlButtonVisualState.DEPLETED -> GameUiPalette.BORDER_SUBTLE
            ControlButtonVisualState.DEPLETED_PRESSED -> GameUiPalette.ACCENT_DANGER
        }
        shapes.circle(cx, cy, radius - ringInset, segments)

        shapes.color = when (state) {
            ControlButtonVisualState.IDLE -> controlFillColor
            ControlButtonVisualState.PRESSED -> accentColor
            ControlButtonVisualState.DEPLETED -> depletedFillColor
            ControlButtonVisualState.DEPLETED_PRESSED -> controlFillColor
        }
        shapes.circle(cx, cy, radius - fillInset, segments)
    }

    private fun iconPrimaryColor(state: ControlButtonVisualState): Color = when (state) {
        ControlButtonVisualState.IDLE -> GameUiPalette.TEXT_PRIMARY
        ControlButtonVisualState.PRESSED -> GameUiPalette.TEXT_ON_ACCENT
        ControlButtonVisualState.DEPLETED,
        ControlButtonVisualState.DEPLETED_PRESSED -> depletedIconColor
    }

    private fun iconAccentColor(state: ControlButtonVisualState, activeAccent: Color): Color = when (state) {
        ControlButtonVisualState.IDLE -> activeAccent
        ControlButtonVisualState.PRESSED -> GameUiPalette.TEXT_ON_ACCENT
        ControlButtonVisualState.DEPLETED -> depletedIconColor
        ControlButtonVisualState.DEPLETED_PRESSED -> GameUiPalette.ACCENT_DANGER
    }

    private fun counterTextColor(state: ControlButtonVisualState): Color = when (state) {
        ControlButtonVisualState.IDLE -> GameUiPalette.TEXT_PRIMARY
        ControlButtonVisualState.PRESSED -> GameUiPalette.TEXT_ON_ACCENT
        ControlButtonVisualState.DEPLETED,
        ControlButtonVisualState.DEPLETED_PRESSED -> GameUiPalette.ACCENT_DANGER
    }

    private fun dist(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x1 - x2
        val dy = y1 - y2
        return sqrt(dx * dx + dy * dy)
    }
}
