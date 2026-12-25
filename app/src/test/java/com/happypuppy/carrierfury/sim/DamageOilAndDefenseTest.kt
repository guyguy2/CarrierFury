package com.happypuppy.carrierfury.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DamageOilAndDefenseTest {

    @Test
    fun classicAmigaBurnsFuelFasterAndZeroFuelCutsThrust() {
        val arcadePlayer = PlayerState(fuel = 100f, throttle = 1f, onDeck = false)
        val classicPlayer = PlayerState(fuel = 100f, throttle = 1f, onDeck = false)
        val events = mutableListOf<GameEvent>()

        repeat(120) {
            DamageAndResources.stepResources(arcadePlayer, FlightMode.ARCADE_ASSIST, 1f / 60f, events)
            DamageAndResources.stepResources(classicPlayer, FlightMode.CLASSIC_AMIGA, 1f / 60f, events)
        }
        assertTrue("Classic Amiga burns 20% more fuel (${classicPlayer.fuel} vs ${arcadePlayer.fuel})",
            classicPlayer.fuel < arcadePlayer.fuel)

        val arcadeBurned = 100f - arcadePlayer.fuel
        val classicBurned = 100f - classicPlayer.fuel
        assertEquals(DamageAndResources.CLASSIC_FUEL_MULTIPLIER, classicBurned / arcadeBurned, 0.01f)

        val emptyPlayer = PlayerState(fuel = 0f, throttle = 1f, speed = 150f, y = 260f, onDeck = false)
        FlightPhysics.stepFlight(emptyPlayer, ControlInput(throttleDelta = 1f), FlightMode.ARCADE_ASSIST, false, false, 0f, 4800f, 0.1f, events)
        assertEquals(0f, emptyPlayer.throttle, 0.001f)
    }

    @Test
    fun fuelEnduranceSupportsRoundTripPlusCombatAcrossAllSevenMissions() {
        val cruiseThrottle = (FlightPhysics.V_CRUISE - FlightPhysics.V_MIN) / (FlightPhysics.V_MAX - FlightPhysics.V_MIN)
        for (missionIdx in 0 until 7) {
            val spec = MissionCatalog.buildMission(missionIdx)
            val roundTripDist = 2f * (spec.worldWidth - WorldConstants.CARRIER_CENTER_X)
            val cruiseRoundTripSec = roundTripDist / FlightPhysics.V_CRUISE
            val fullThrottleRoundTripSec = roundTripDist / FlightPhysics.V_MAX

            for (mode in FlightMode.entries) {
                val cruiseBurn = DamageAndResources.fuelBurnRatePerSec(cruiseThrottle, mode, spec.worldWidth)
                val fullBurn = DamageAndResources.fuelBurnRatePerSec(1f, mode, spec.worldWidth)

                val cruiseRemaining = 100f - cruiseBurn * cruiseRoundTripSec
                val fullRemaining = 100f - fullBurn * fullThrottleRoundTripSec
                val minReserve = if (mode == FlightMode.ARCADE_ASSIST) 45f else 35f

                assertTrue(
                    "Mission $missionIdx (${spec.worldWidth}u, $mode) must retain >= $minReserve% fuel after cruise round-trip (got $cruiseRemaining%)",
                    cruiseRemaining >= minReserve,
                )
                assertTrue(
                    "Mission $missionIdx (${spec.worldWidth}u, $mode) must retain >= $minReserve% fuel after full-throttle round-trip (got $fullRemaining%)",
                    fullRemaining >= minReserve,
                )

                // Fuel management must stay meaningful: full tank must deplete within realistic loiter (< 210s cruise)
                val totalCruiseEnduranceSec = 100f / cruiseBurn
                assertTrue(
                    "Mission $missionIdx ($mode) cruise endurance should remain bounded (< 210s, got ${totalCruiseEnduranceSec}s)",
                    totalCruiseEnduranceSec < 210f,
                )
            }
        }
    }

    @Test
    fun lowFuelThresholdEmitsBannerChirpAndSetsHudCarrierDirectionCue() {
        val sim = SortieSimulation(seed = 19430604L)
        sim.startNewCampaign(FlightMode.ARCADE_ASSIST, startMissionIndex = 3)
        sim.launchFromHangar(OrdnanceType.BOMBS)

        sim.player.onDeck = false
        sim.player.x = 3200f
        sim.player.y = 260f
        sim.player.speed = 185f
        sim.player.throttle = 0.8f
        sim.player.fuel = 25.4f
        sim.events.clear()

        // Step until fuel crosses <= 25%
        repeat(90) {
            if (sim.player.fuel <= DamageAndResources.LOW_FUEL_WARN_THRESHOLD) return@repeat
            DamageAndResources.stepResources(sim.player, sim.flightMode, 1f / 60f, sim.events, sim.mission.worldWidth)
        }

        assertTrue("Fuel should cross <= 25%", sim.player.fuel <= DamageAndResources.LOW_FUEL_WARN_THRESHOLD)
        assertTrue("Low fuel must emit FuelLowChirp", sim.events.any { it is GameEvent.FuelLowChirp })
        assertTrue(
            "Low fuel must emit clear land-to-refuel banner",
            sim.events.any {
                it is GameEvent.BannerCue &&
                    it.message == DamageAndResources.LOW_FUEL_BANNER_TEXT &&
                    it.isWarning
            },
        )

        val farHud = sim.buildHudSnapshot(camCenterX = 3200f, halfViewportW = 480f)
        assertTrue("HUD lowFuelAlert must be active at <= 25%", farHud.lowFuelAlert)
        assertEquals("Off-screen carrier to the left must report -1", -1, farHud.carrierReturnDir)

        val nearCarrierHud = sim.buildHudSnapshot(camCenterX = 480f, halfViewportW = 480f)
        assertTrue("HUD lowFuelAlert remains active near carrier until trap", nearCarrierHud.lowFuelAlert)
        assertEquals("Visible carrier must report 0 return direction", 0, nearCarrierHud.carrierReturnDir)

        // Draining to 0% must emit empty-fuel glide warning
        sim.events.clear()
        sim.player.fuel = 0.2f
        repeat(60) {
            if (sim.player.fuel <= 0f) return@repeat
            DamageAndResources.stepResources(sim.player, sim.flightMode, 1f / 60f, sim.events, sim.mission.worldWidth)
        }
        assertEquals(0f, sim.player.fuel, 0.001f)
        assertTrue(
            "Empty fuel must emit glide-to-carrier banner",
            sim.events.any {
                it is GameEvent.BannerCue &&
                    it.message == DamageAndResources.EMPTY_FUEL_BANNER_TEXT &&
                    it.isWarning
            },
        )
    }

    @Test
    fun enemyHitsCreateOilLeakLeadingToEngineSeizure() {
        val player = PlayerState(onDeck = false, hullHp = 3, oilPressure = 100f)
        val events = mutableListOf<GameEvent>()

        DamageAndResources.applyPlayerHit(player, FlightMode.ARCADE_ASSIST, events)
        assertEquals(2, player.hullHp)
        assertTrue(player.oilLeakRate > 0f)

        // Drain oil to zero
        repeat(600) {
            if (player.engineSeized) return@repeat
            DamageAndResources.stepResources(player, FlightMode.ARCADE_ASSIST, 0.1f, events)
        }
        assertTrue("Engine must seize when oil reaches 0%", player.engineSeized)
        assertTrue(events.any { it is GameEvent.OilLowAlarm })
    }

    @Test
    fun kateTorpedoBomberTriggersKlaxonAndDropsEnemyTorpedo() {
        val sim = SortieSimulation()
        sim.startNewCampaign(FlightMode.ARCADE_ASSIST, startMissionIndex = 2)
        sim.launchFromHangar(OrdnanceType.BOMBS)

        sim.enemyPlanes += EnemyPlaneEntity(
            id = 999,
            kind = EnemyPlaneKind.KATE_TORPEDO_BOMBER,
            x = EnemyAndFleetAi.KATE_DROP_X + 60f,
            y = 140f,
        )

        repeat(60) {
            sim.player.onDeck = true // keep player safely parked on deck watching radar
            sim.stepFixed(1f / 60f, ControlInput(), invertPitch = false)
        }
        assertTrue("Kate must emit CarrierKlaxon alert", sim.events.any { it is GameEvent.CarrierKlaxon })
        assertTrue("Kate must drop live enemy torpedo into water",
            sim.projectiles.any { it.kind == ProjectileKind.ENEMY_TORPEDO })
    }

    @Test
    fun strafingEnemyTorpedoInWaterSavesCarrier() {
        val sim = SortieSimulation()
        sim.startNewCampaign(FlightMode.ARCADE_ASSIST, startMissionIndex = 2)
        sim.launchFromHangar(OrdnanceType.BOMBS)

        val torp = ProjectileEntity(
            id = 888,
            kind = ProjectileKind.ENEMY_TORPEDO,
            x = 1200f,
            y = WorldConstants.SEA_Y + 2f,
            vx = -EnemyAndFleetAi.ENEMY_TORPEDO_SPEED,
            vy = 0f,
            damage = 34,
            life = 0f,
            maxLife = 10f,
            radius = 10f,
        )
        sim.projectiles += torp
        sim.projectiles += ProjectileEntity(
            id = 889,
            kind = ProjectileKind.PLAYER_MG,
            x = 1196f,
            y = WorldConstants.SEA_Y + 2f,
            vx = 400f,
            vy = 0f,
            damage = 12,
            life = 0f,
            maxLife = 1f,
            radius = 6f,
        )

        sim.stepFixed(1f / 60f, ControlInput(), invertPitch = false)
        assertTrue("Intercepted enemy torpedo should be removed", sim.projectiles.none { it.id == 888 })
        assertEquals(100f, sim.carrier.hullPercent, 0.01f)
    }

    @Test
    fun threeTorpedoHitsSinkUssDauntlessAndTriggerGameOver() {
        val sim = SortieSimulation()
        sim.startNewCampaign(FlightMode.ARCADE_ASSIST, startMissionIndex = 2)
        sim.launchFromHangar(OrdnanceType.BOMBS)

        repeat(3) { idx ->
            sim.projectiles += ProjectileEntity(
                id = 700 + idx,
                kind = ProjectileKind.ENEMY_TORPEDO,
                x = WorldConstants.CARRIER_HULL_MAX_X - 5f,
                y = WorldConstants.SEA_Y + 2f,
                vx = -175f,
                vy = 0f,
                damage = 34,
                life = 0f,
                maxLife = 5f,
            )
        }
        sim.stepFixed(1f / 60f, ControlInput(), invertPitch = false)
        assertTrue(sim.carrier.isSunk)
        assertEquals(GamePhase.GAME_OVER, sim.phase)
    }

    @Test
    fun retreatingKateStopsKlaxonAfterDropAndDespawnsAboveCeiling() {
        val sim = SortieSimulation(seed = 19430604L)
        sim.startNewCampaign(FlightMode.ARCADE_ASSIST, startMissionIndex = 2)
        sim.launchFromHangar(OrdnanceType.BOMBS)

        val kate = EnemyPlaneEntity(
            id = 950,
            kind = EnemyPlaneKind.KATE_TORPEDO_BOMBER,
            x = EnemyAndFleetAi.KATE_DROP_X + 12f,
            y = 130f,
            facingDir = -1,
        )
        sim.enemyPlanes += kate

        // Step until Kate drops torpedo
        repeat(30) {
            sim.player.onDeck = true
            sim.stepFixed(1f / 60f, ControlInput(), invertPitch = false)
        }
        assertTrue("Kate should have dropped torpedo", kate.hasDroppedTorpedo)
        assertTrue("Torpedo should be spawned", sim.projectiles.any { it.kind == ProjectileKind.ENEMY_TORPEDO })

        // Intercept torpedo and clear previous events
        sim.projectiles.clear()
        sim.events.clear()

        // Step 10 seconds (600 ticks): retreating Kate must NOT fire klaxon/alert and must despawn above ceiling
        var klaxonCount = 0
        repeat(600) {
            sim.player.onDeck = true
            sim.stepFixed(1f / 60f, ControlInput(), invertPitch = false)
            klaxonCount += sim.events.count { it is GameEvent.CarrierKlaxon }
            sim.events.clear()
        }

        assertEquals("Retreating Kate must not emit CarrierKlaxon after dropping torpedo", 0, klaxonCount)
        assertTrue("Retreating Kate should despawn once climbing above VIRTUAL_H + 60", sim.enemyPlanes.none { it.id == 950 })
        val hud = sim.buildHudSnapshot(camCenterX = 480f, halfViewportW = 480f)
        assertEquals("carrierUnderAttack must clear once torpedo is gone", false, hud.carrierUnderAttack)
    }
}
