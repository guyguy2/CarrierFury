package com.happypuppy.carrierfury.sim

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Aero-arcade flight physics: throttle/speed coupling, climb drag, dive acceleration,
 * stall behavior, 0.38 s mid-air FLIP turnaround, and high-altitude cloud concealment.
 */
object FlightPhysics {
    const val V_MIN = 70f
    const val V_CRUISE = 185f
    const val V_MAX = 310f
    const val V_STALL = 95f
    const val V_STALL_RECOVERY = 110f
    const val V_TAKEOFF = 145f
    const val FLIP_DURATION = 0.38f
    const val FLIP_SEA_CUSHION = 18f
    const val PITCH_MIN = -85f
    const val PITCH_MAX = 85f
    const val PITCH_RATE_DEG_PER_SEC = 105f
    const val THROTTLE_RATE_PER_SEC = 0.85f

    fun isInCloudCover(y: Float): Boolean =
        y in WorldConstants.CLOUD_MIN_Y..WorldConstants.CLOUD_MAX_Y

    fun stepFlight(
        player: PlayerState,
        input: ControlInput,
        mode: FlightMode,
        invertPitch: Boolean,
        hasStormGusts: Boolean,
        gustTime: Float,
        worldWidth: Float,
        dt: Float,
        events: MutableList<GameEvent>,
    ) {
        // Handle mid-air flip initiation
        if (input.flipPressed && !player.onDeck && !player.isFlipping) {
            player.flipTimer = FLIP_DURATION
            player.flipDuration = FLIP_DURATION
            events += GameEvent.FlipStarted
        }

        // Advance active flip timer (reverses facingDir at midpoint for crisp half-roll feel)
        if (player.isFlipping) {
            val prev = player.flipTimer
            player.flipTimer = (player.flipTimer - dt).coerceAtLeast(0f)
            val mid = player.flipDuration * 0.5f
            if (prev > mid && player.flipTimer <= mid) {
                player.facingDir = -player.facingDir
            }
        }

        val engineActive = player.fuel > 0f && !player.engineSeized

        // Throttle adjustment
        if (engineActive) {
            if (input.throttleDelta != 0f) {
                player.throttle = (player.throttle + input.throttleDelta * THROTTLE_RATE_PER_SEC * dt)
                    .coerceIn(0f, 1f)
            }
        } else {
            player.throttle = 0f
        }

        if (player.onDeck) {
            stepOnDeck(player, input, invertPitch, engineActive, dt)
            return
        }

        // Airborne pitch control
        val pitchSign = if (invertPitch) -1f else 1f
        val effectivePitchStick = input.pitchInput * pitchSign

        // Stall check & recovery behavior
        val wasStalling = player.isStalling
        if (player.speed < V_STALL) {
            player.isStalling = true
        } else if (player.speed >= V_STALL_RECOVERY) {
            player.isStalling = false
        }

        if (player.isStalling && !wasStalling && player.stallWarnTimer <= 0f) {
            player.stallWarnTimer = 0.8f
            events += GameEvent.StallWarning
            events += GameEvent.BannerCue("STALL - NOSE DOWN!", isWarning = true)
        }
        if (player.stallWarnTimer > 0f) {
            player.stallWarnTimer = (player.stallWarnTimer - dt).coerceAtLeast(0f)
        }

        if (player.isStalling) {
            if (mode == FlightMode.ARCADE_ASSIST) {
                // Gently guide nose toward -15 deg to regain airflow
                val targetPitch = -15f
                if (effectivePitchStick != 0f) {
                    player.pitchDeg = (player.pitchDeg + effectivePitchStick * PITCH_RATE_DEG_PER_SEC * 0.65f * dt)
                        .coerceIn(PITCH_MIN, PITCH_MAX)
                } else {
                    val diff = targetPitch - player.pitchDeg
                    player.pitchDeg += diff.coerceIn(-35f * dt, 35f * dt)
                }
            } else {
                // Classic Amiga: sharp nose-drop (-45 deg/s) until speed > 110 u/s
                player.pitchDeg = (player.pitchDeg - 45f * dt).coerceIn(PITCH_MIN, PITCH_MAX)
            }
        } else if (effectivePitchStick != 0f) {
            player.pitchDeg = (player.pitchDeg + effectivePitchStick * PITCH_RATE_DEG_PER_SEC * dt)
                .coerceIn(PITCH_MIN, PITCH_MAX)
        } else if (!engineActive) {
            // Dead-stick glide gently settles nose down -10 deg
            val diff = -10f - player.pitchDeg
            player.pitchDeg += diff.coerceIn(-20f * dt, 20f * dt)
        }

        val pitchRad = (player.pitchDeg * PI / 180.0).toFloat()
        val sinPitch = sin(pitchRad)
        val cosPitch = cos(pitchRad)

        // Thrust target speed + gravity climb/dive energy coupling
        val targetThrustSpeed = if (engineActive) {
            V_MIN + player.throttle * (V_MAX - V_MIN)
        } else {
            V_MIN * 0.9f
        }
        val thrustAccel = if (engineActive) {
            (targetThrustSpeed - player.speed) * 1.45f
        } else {
            // Dead-stick aerodynamic drag toward gentle glide speed
            (85f - player.speed) * 0.35f
        }

        // Climbing bleeds speed (-95 * sin(pitch)), diving accelerates (+130 * sin(-pitch))
        val gravityAccel = if (sinPitch >= 0f) {
            -95f * sinPitch
        } else {
            130f * (-sinPitch)
        }

        val minAirSpeed = if (engineActive) 55f else 50f
        player.speed = (player.speed + (thrustAccel + gravityAccel) * dt)
            .coerceIn(minAirSpeed, V_MAX)

        // Velocity vector
        var vx = player.facingDir * player.speed * cosPitch
        var vy = player.speed * sinPitch

        // Stall sink & dead-stick sink
        if (player.isStalling) {
            val sinkPenalty = if (mode == FlightMode.CLASSIC_AMIGA) 55f else 28f
            vy -= sinkPenalty
        } else if (!engineActive) {
            vy -= 26f
        }

        // Storm wind gusts on Missions 5 & 6
        if (hasStormGusts) {
            vy += sin(gustTime * 2.1f) * 18f
            vx += cos(gustTime * 1.3f) * 12f
        }

        player.vx = vx
        player.vy = vy
        player.x += vx * dt
        player.y += vy * dt

        // Arcade Assist flip sea cushion prevents unfair ocean clipping during low turns
        if (mode == FlightMode.ARCADE_ASSIST && player.isFlipping) {
            val minFlipY = WorldConstants.SEA_Y + FLIP_SEA_CUSHION
            if (player.y < minFlipY) {
                player.y = minFlipY
                if (player.vy < 0f) player.vy = 0f
            }
        }

        // World horizontal bounds (bounce gently inward at theater edges)
        if (player.x < 32f) {
            player.x = 32f
            if (player.facingDir < 0) player.facingDir = 1
        } else if (player.x > worldWidth - 32f) {
            player.x = worldWidth - 32f
            if (player.facingDir > 0) player.facingDir = -1
        }

        // Ceiling cap just below HUD bar
        val maxAlt = WorldConstants.HUD_BOTTOM_Y - 12f
        if (player.y > maxAlt) {
            player.y = maxAlt
            if (player.pitchDeg > 0f) {
                player.pitchDeg = (player.pitchDeg - 60f * dt).coerceAtLeast(0f)
            }
        }

        player.inCloudCover = isInCloudCover(player.y)
    }

    private fun stepOnDeck(
        player: PlayerState,
        input: ControlInput,
        invertPitch: Boolean,
        engineActive: Boolean,
        dt: Float,
    ) {
        player.inCloudCover = false
        player.isStalling = false
        player.y = WorldConstants.CARRIER_DECK_Y
        player.vy = 0f

        val pitchSign = if (invertPitch) -1f else 1f
        val requestedPitch = input.pitchInput * pitchSign

        if (engineActive && player.throttle > 0.05f) {
            val maxDeckSpeed = V_CRUISE + player.throttle * (V_MAX - V_CRUISE) * 0.45f
            player.speed = (player.speed + (60f + 190f * player.throttle) * dt)
                .coerceAtMost(maxDeckSpeed)
        } else {
            player.speed = (player.speed - 95f * dt).coerceAtLeast(0f)
        }

        // Keep plane on deck until liftoff speed & nose up >= 6 deg
        if (requestedPitch > 0.1f) {
            player.pitchDeg = (player.pitchDeg + requestedPitch * 75f * dt).coerceIn(0f, 22f)
        } else {
            player.pitchDeg = (player.pitchDeg - 40f * dt).coerceAtLeast(0f)
        }

        player.vx = player.facingDir * player.speed
        player.x = (player.x + player.vx * dt).coerceAtLeast(WorldConstants.CARRIER_DECK_MIN_X + 12f)

        // Liftoff check
        if (player.speed >= V_TAKEOFF && player.pitchDeg >= 6f) {
            player.onDeck = false
            player.towerClearanceTimer = 1.8f
            player.vy = player.speed * sin((player.pitchDeg * PI / 180.0).toFloat())
            player.y = WorldConstants.CARRIER_DECK_Y + 2f
            return
        }

        // Running off the bow of the carrier deck
        if (player.x > WorldConstants.CARRIER_DECK_MAX_X) {
            player.onDeck = false
            if (player.speed >= V_TAKEOFF * 0.9f) {
                player.pitchDeg = player.pitchDeg.coerceAtLeast(4f)
            } else {
                // Dropped off bow under takeoff speed; slight nose dip unless Arcade recovers
                player.pitchDeg = -8f
            }
        }
    }
}
