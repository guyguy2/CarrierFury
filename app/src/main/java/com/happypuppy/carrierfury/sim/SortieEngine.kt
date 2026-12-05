package com.happypuppy.carrierfury.sim

/**
 * Fixed-timestep (60 Hz) accumulator wrapper + lookahead flight camera + HUD snapshot sync.
 * Zero android.* or com.badlogic.gdx.* imports.
 */
class SortieEngine(
    val simulation: SortieSimulation = SortieSimulation(),
) {
    private var accumulator: Float = 0f
    var cameraCenterX: Float = WorldConstants.VIRTUAL_W * 0.5f
        private set

    private var lastSnapshot: HudSnapshot = simulation.buildHudSnapshot(cameraCenterX, WorldConstants.VIRTUAL_W * 0.5f)
    private var hudDirty: Boolean = true

    fun update(
        rawDt: Float,
        input: ControlInput,
        invertPitch: Boolean,
        viewportWorldWidth: Float = WorldConstants.VIRTUAL_W,
    ) {
        val dt = rawDt.coerceIn(0f, MAX_RAW_DT)
        if (simulation.phase == GamePhase.PLAYING) {
            accumulator += dt
            var substeps = 0
            while (accumulator >= STEP && substeps < MAX_SUBSTEPS) {
                simulation.stepFixed(STEP, input, invertPitch)
                // Edge-triggered one-shot inputs only apply on the first substep
                input.flipPressed = false
                input.fireOrdnancePressed = false
                input.gearTogglePressed = false
                accumulator -= STEP
                substeps++
            }
            if (substeps == MAX_SUBSTEPS) {
                accumulator = 0f
            }
        } else {
            accumulator = 0f
            input.flipPressed = false
            input.fireOrdnancePressed = false
            input.gearTogglePressed = false
        }

        updateCamera(dt, viewportWorldWidth)
        val candidate = simulation.buildHudSnapshot(cameraCenterX, viewportWorldWidth * 0.5f)
        if (candidate != lastSnapshot) {
            lastSnapshot = candidate
            hudDirty = true
        }
    }

    fun snapCameraToPlayer(viewportWorldWidth: Float = WorldConstants.VIRTUAL_W) {
        val halfW = viewportWorldWidth * 0.5f
        val maxCenter = (simulation.mission.worldWidth - halfW).coerceAtLeast(halfW)
        val target = simulation.player.x + simulation.player.facingDir * WorldConstants.LOOKAHEAD_OFFSET
        cameraCenterX = target.coerceIn(halfW, maxCenter)
    }

    private fun updateCamera(dt: Float, viewportWorldWidth: Float) {
        val halfW = viewportWorldWidth * 0.5f
        val maxCenter = (simulation.mission.worldWidth - halfW).coerceAtLeast(halfW)
        val target = (simulation.player.x + simulation.player.facingDir * WorldConstants.LOOKAHEAD_OFFSET)
            .coerceIn(halfW, maxCenter)
        val alpha = (dt * 7.5f).coerceIn(0f, 1f)
        cameraCenterX += (target - cameraCenterX) * alpha
    }

    fun consumeHudSnapshotIfDirty(): HudSnapshot? {
        if (!hudDirty) return null
        hudDirty = false
        return lastSnapshot
    }

    fun currentHud(): HudSnapshot = lastSnapshot

    fun drainEvents(into: MutableList<GameEvent>) {
        if (simulation.events.isEmpty()) return
        into.addAll(simulation.events)
        simulation.events.clear()
    }

    companion object {
        const val STEP = 1f / 60f
        const val MAX_RAW_DT = 0.05f
        const val MAX_SUBSTEPS = 4
    }
}
