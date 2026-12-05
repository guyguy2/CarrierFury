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

        val emptyPlayer = PlayerState(fuel = 0f, throttle = 1f, speed = 150f, y = 260f, onDeck = false)
        FlightPhysics.stepFlight(emptyPlayer, ControlInput(throttleDelta = 1f), FlightMode.ARCADE_ASSIST, false, false, 0f, 4800f, 0.1f, events)
        assertEquals(0f, emptyPlayer.throttle, 0.001f)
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
}
