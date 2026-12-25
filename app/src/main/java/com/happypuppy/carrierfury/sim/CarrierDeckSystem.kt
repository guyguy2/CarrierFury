package com.happypuppy.carrierfury.sim

import kotlin.math.abs

/**
 * USS Dauntless flight deck operations: automatic landing gear (both modes), LSO glide-slope cue,
 * arresting-wire landing envelopes (Arcade Assist vs Classic Amiga), island bridge collision,
 * and Hangar replenishment.
 */
object CarrierDeckSystem {

    const val GEAR_DEPLOY_MAX_DIST = 520f
    const val GEAR_DEPLOY_MAX_Y = 180f
    const val GEAR_RETRACT_MIN_DIST = 620f
    const val GEAR_RETRACT_MIN_Y = 215f
    const val TRAP_REFUEL_BANNER_TEXT = "TRAPPED - REFUELED & REPAIRED!"

    enum class DeckOutcome {
        NONE,
        TRAPPED,
        WAVE_OFF,
        CRASHED,
    }

    fun updateAutoGearAndLso(
        player: PlayerState,
        mode: FlightMode,
        events: MutableList<GameEvent>,
    ): LsoGuidance {
        if (player.onDeck) {
            player.gearDown = true
            return LsoGuidance.NONE
        }

        val distToCarrier = abs(player.x - WorldConstants.CARRIER_CENTER_X)

        if (!player.gearDown) {
            if (distToCarrier <= GEAR_DEPLOY_MAX_DIST && player.y <= GEAR_DEPLOY_MAX_Y) {
                player.gearDown = true
                events += GameEvent.GearToggled
            }
        } else {
            if (distToCarrier >= GEAR_RETRACT_MIN_DIST || player.y >= GEAR_RETRACT_MIN_Y) {
                player.gearDown = false
                events += GameEvent.GearToggled
            }
        }

        val nearApproach = distToCarrier <= GEAR_DEPLOY_MAX_DIST && player.y <= 210f
        if (!nearApproach) return LsoGuidance.NONE

        val maxSpeed = if (mode == FlightMode.ARCADE_ASSIST) 165f else 145f
        val minPitch = if (mode == FlightMode.ARCADE_ASSIST) -18f else -12f
        val maxPitch = if (mode == FlightMode.ARCADE_ASSIST) 15f else 10f

        return when {
            player.speed > maxSpeed -> LsoGuidance.TOO_FAST
            player.pitchDeg < minPitch || player.pitchDeg > maxPitch -> LsoGuidance.NOSE_STEEP
            player.y > 165f -> LsoGuidance.TOO_HIGH
            else -> LsoGuidance.ON_GLIDE
        }
    }

    fun checkDeckInteraction(
        player: PlayerState,
        mode: FlightMode,
        events: MutableList<GameEvent>,
    ): DeckOutcome {
        if (player.onDeck) return DeckOutcome.NONE
        if (player.waveOffCooldown > 0f) return DeckOutcome.NONE

        // Check collision with carrier island superstructure (x = 370..430, y = 100..150)
        if (player.towerClearanceTimer <= 0f &&
            player.x in WorldConstants.CARRIER_ISLAND_MIN_X..WorldConstants.CARRIER_ISLAND_MAX_X &&
            player.y in (WorldConstants.CARRIER_DECK_Y + 8f)..WorldConstants.CARRIER_ISLAND_TOP_Y
        ) {
            events += GameEvent.ExplosionLarge(player.x, player.y)
            events += GameEvent.PlayerCrash
            events += GameEvent.BannerCue("STRUCK CARRIER TOWER!", isWarning = true)
            return DeckOutcome.CRASHED
        }

        // Check touchdown onto flight deck plane
        if (player.x in WorldConstants.CARRIER_DECK_MIN_X..WorldConstants.CARRIER_DECK_MAX_X &&
            player.y <= WorldConstants.CARRIER_DECK_Y + 6f &&
            player.y >= WorldConstants.CARRIER_DECK_Y - 14f &&
            player.vy <= 15f
        ) {
            val maxSpeed = if (mode == FlightMode.ARCADE_ASSIST) 165f else 145f
            val minPitch = if (mode == FlightMode.ARCADE_ASSIST) -18f else -12f
            val maxPitch = if (mode == FlightMode.ARCADE_ASSIST) 15f else 10f
            val minVy = if (mode == FlightMode.ARCADE_ASSIST) -115f else -90f
            val validZone = if (mode == FlightMode.ARCADE_ASSIST) {
                true
            } else {
                player.x in WorldConstants.ARREST_ZONE_MIN_X..WorldConstants.ARREST_ZONE_MAX_X
            }

            val speedOk = player.speed <= maxSpeed
            val pitchOk = player.pitchDeg in minPitch..maxPitch
            val sinkOk = player.vy >= minVy

            if (speedOk && pitchOk && sinkOk && validZone) {
                refillInHangar(player, player.selectedOrdnance)
                events += GameEvent.ArrestorTrapped
                events += GameEvent.BannerCue(TRAP_REFUEL_BANNER_TEXT, isWarning = false)
                return DeckOutcome.TRAPPED
            }

            // Arcade Assist wave-off if slightly hot/high instead of sudden instant loss
            if (mode == FlightMode.ARCADE_ASSIST && player.speed <= 215f && player.vy >= -145f && pitchOk) {
                player.y = WorldConstants.CARRIER_DECK_Y + 14f
                player.vy = 55f
                player.pitchDeg = 12f
                player.waveOffCooldown = 0.65f
                player.towerClearanceTimer = 1.8f
                events += GameEvent.BannerCue("PULL UP - TOO FAST!", isWarning = true)
                return DeckOutcome.WAVE_OFF
            }

            events += GameEvent.ExplosionLarge(player.x, WorldConstants.CARRIER_DECK_Y)
            events += GameEvent.PlayerCrash
            events += GameEvent.BannerCue("HARD DECK CRASH!", isWarning = true)
            return DeckOutcome.CRASHED
        }

        return DeckOutcome.NONE
    }

    fun trapOnDeck(player: PlayerState) {
        player.onDeck = true
        player.x = WorldConstants.SPAWN_DECK_X
        player.y = WorldConstants.CARRIER_DECK_Y
        player.vx = 0f
        player.vy = 0f
        player.speed = 0f
        player.pitchDeg = 0f
        player.facingDir = 1
        player.gearDown = true
        player.isStalling = false
        player.flipTimer = 0f
        player.towerClearanceTimer = 0f
    }

    fun refillInHangar(player: PlayerState, selectedOrdnance: OrdnanceType) {
        trapOnDeck(player)
        player.throttle = 0.30f
        player.fuel = 100f
        player.oilPressure = 100f
        player.oilLeakRate = 0f
        player.engineSeized = false
        player.hullHp = WorldConstants.PLAYER_MAX_HULL_HP
        player.mgAmmo = WorldConstants.INITIAL_MG_AMMO
        player.selectedOrdnance = selectedOrdnance
        player.ordnanceCount = selectedOrdnance.capacity
        player.mgCooldown = 0f
        player.ordCooldown = 0f
        player.invulnTimer = 0f
        player.stallWarnTimer = 0f
        player.fuelWarnTimer = 0f
        player.oilWarnTimer = 0f
    }
}
