package com.happypuppy.carrierfury.sim

/**
 * Fuel management, oil pressure leaks & engine seizure, hull integrity, and carrier damage.
 */
object DamageAndResources {
    const val BASE_FUEL_BURN_LOW = 1.0f    // % per second at low throttle
    const val BASE_FUEL_BURN_HIGH = 1.6f   // % per second at full throttle
    const val CLASSIC_FUEL_MULTIPLIER = 1.2f

    const val LIGHT_OIL_LEAK_PER_SEC = 1.8f
    const val HEAVY_OIL_LEAK_PER_SEC = 4.2f
    const val CARRIER_TORPEDO_DAMAGE = 34f

    fun stepResources(
        player: PlayerState,
        mode: FlightMode,
        dt: Float,
        events: MutableList<GameEvent>,
    ) {
        if (player.invulnTimer > 0f) {
            player.invulnTimer = (player.invulnTimer - dt).coerceAtLeast(0f)
        }
        if (player.waveOffCooldown > 0f) {
            player.waveOffCooldown = (player.waveOffCooldown - dt).coerceAtLeast(0f)
        }
        if (player.fuelWarnTimer > 0f) {
            player.fuelWarnTimer = (player.fuelWarnTimer - dt).coerceAtLeast(0f)
        }
        if (player.oilWarnTimer > 0f) {
            player.oilWarnTimer = (player.oilWarnTimer - dt).coerceAtLeast(0f)
        }

        if (player.onDeck) return

        // Continuous fuel burn
        if (player.fuel > 0f) {
            val modeScale = if (mode == FlightMode.CLASSIC_AMIGA) CLASSIC_FUEL_MULTIPLIER else 1.0f
            val burnRate = (BASE_FUEL_BURN_LOW + (BASE_FUEL_BURN_HIGH - BASE_FUEL_BURN_LOW) * player.throttle) * modeScale
            val prevFuel = player.fuel
            player.fuel = (player.fuel - burnRate * dt).coerceAtLeast(0f)
            if (prevFuel > 0f && player.fuel <= 0f) {
                events += GameEvent.FuelLowChirp
                events += GameEvent.BannerCue("FUEL EMPTY - GLIDE TO CARRIER!", isWarning = true)
            } else if (player.fuel in 0.1f..20f && player.fuelWarnTimer <= 0f) {
                player.fuelWarnTimer = 3.0f
                events += GameEvent.FuelLowChirp
            }
        }

        // Oil leak & engine seizure
        if (player.oilLeakRate > 0f && player.oilPressure > 0f) {
            val prevOil = player.oilPressure
            player.oilPressure = (player.oilPressure - player.oilLeakRate * dt).coerceAtLeast(0f)
            if (prevOil > 0f && player.oilPressure <= 0f) {
                player.engineSeized = true
                events += GameEvent.OilLowAlarm
                events += GameEvent.BannerCue("ENGINE SEIZED - GLIDE HOME!", isWarning = true)
            } else if (player.oilPressure in 0.1f..35f && player.oilWarnTimer <= 0f) {
                player.oilWarnTimer = 2.8f
                events += GameEvent.OilLowAlarm
            }
        }
    }

    fun applyPlayerHit(
        player: PlayerState,
        mode: FlightMode,
        events: MutableList<GameEvent>,
    ): Boolean {
        if (player.invulnTimer > 0f || player.onDeck) return false
        player.hullHp = (player.hullHp - 1).coerceAtLeast(0)
        player.invulnTimer = 0.65f

        val leakBoost = if (mode == FlightMode.CLASSIC_AMIGA) 1.25f else 1.0f
        player.oilLeakRate = if (player.oilLeakRate <= 0f) {
            LIGHT_OIL_LEAK_PER_SEC * leakBoost
        } else {
            HEAVY_OIL_LEAK_PER_SEC * leakBoost
        }
        events += GameEvent.PlaneHit
        if (player.hullHp > 0) {
            events += GameEvent.OilLowAlarm
            events += GameEvent.BannerCue("OIL LEAK DETECTED!", isWarning = true)
        }
        return player.hullHp <= 0
    }

    fun applyCarrierTorpedoHit(
        carrier: CarrierState,
        hitX: Float,
        events: MutableList<GameEvent>,
    ): Boolean {
        carrier.hullPercent = (carrier.hullPercent - CARRIER_TORPEDO_DAMAGE).coerceAtLeast(0f)
        events += GameEvent.ExplosionLarge(hitX, WorldConstants.SEA_Y + 14f)
        events += GameEvent.CarrierKlaxon
        if (carrier.isSunk) {
            events += GameEvent.ShipSunk(WorldConstants.CARRIER_CENTER_X, WorldConstants.SEA_Y)
            events += GameEvent.BannerCue("USS DAUNTLESS SUNK!", isWarning = true)
            return true
        }
        events += GameEvent.BannerCue("CARRIER HIT! ${carrier.hullPercent.toInt()}% HULL", isWarning = true)
        return false
    }
}
