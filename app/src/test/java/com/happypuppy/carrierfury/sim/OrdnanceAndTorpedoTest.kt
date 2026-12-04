package com.happypuppy.carrierfury.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OrdnanceAndTorpedoTest {

    @Test
    fun machineGunFiresAlongNoseAndConsumesAmmo() {
        val player = PlayerState(x = 1000f, y = 250f, onDeck = false, facingDir = 1, mgAmmo = 600)
        val projectiles = mutableListOf<ProjectileEntity>()
        val events = mutableListOf<GameEvent>()
        var id = 1

        OrdnanceSystem.fireWeapons(player, ControlInput(firingMg = true), projectiles, { id++ }, events, 0.1f)
        assertEquals(599, player.mgAmmo)
        assertEquals(1, projectiles.size)
        assertEquals(ProjectileKind.PLAYER_MG, projectiles.first().kind)
        assertTrue(projectiles.first().vx > 500f)
    }

    @Test
    fun bombBallisticsMatchArcadeBombSightPipPrediction() {
        val player = PlayerState(x = 1200f, y = 260f, vx = 180f, vy = 0f, onDeck = false)
        val groundY = WorldConstants.SEA_Y + 14f
        val predictedX = OrdnanceSystem.computeBombImpactX(player, groundY)
        assertNotNull(predictedX)

        val sim = SortieSimulation()
        sim.startNewCampaign(FlightMode.ARCADE_ASSIST)
        sim.launchFromHangar(OrdnanceType.BOMBS)
        sim.player.onDeck = false
        sim.player.x = player.x
        sim.player.y = player.y
        sim.player.vx = player.vx
        sim.player.vy = player.vy

        val projectiles = mutableListOf<ProjectileEntity>()
        val events = mutableListOf<GameEvent>()
        OrdnanceSystem.fireWeapons(player, ControlInput(fireOrdnancePressed = true), projectiles, { 1 }, events, 0.016f)
        val bomb = projectiles.first()
        while (bomb.y > groundY) {
            bomb.vy -= OrdnanceSystem.BOMB_GRAVITY * (1f / 120f)
            bomb.x += bomb.vx * (1f / 120f)
            bomb.y += bomb.vy * (1f / 120f)
        }
        assertTrue("Predicted impact (${predictedX!!}) should closely match bomb trajectory (${bomb.x})",
            kotlin.math.abs(bomb.x - predictedX) < 12f)
    }

    @Test
    fun rocketsCrackConcreteBunkerInTwoHitsWhileMgResisted() {
        val mgDmg = OrdnanceSystem.effectiveStructureDamage(StructureKind.CONCRETE_BUNKER, ProjectileKind.PLAYER_MG, OrdnanceSystem.MG_DAMAGE)
        val rocketDmg = OrdnanceSystem.effectiveStructureDamage(StructureKind.CONCRETE_BUNKER, ProjectileKind.PLAYER_ROCKET, OrdnanceSystem.ROCKET_DAMAGE)
        assertEquals(2, mgDmg) // 20% of 12
        assertEquals(100, rocketDmg)
        assertTrue("2 rockets >= 180 HP Concrete Bunker", rocketDmg * 2 >= StructureKind.CONCRETE_BUNKER.maxHp)
    }

    @Test
    fun lowAltitudeTorpedoRunSinksEscortDestroyerInOneHit() {
        val sim = SortieSimulation()
        sim.startNewCampaign(FlightMode.ARCADE_ASSIST, startMissionIndex = 2) // Lt. JG has Escort Destroyers
        sim.launchFromHangar(OrdnanceType.TORPEDO)

        val ship = sim.ships.first { it.kind == ShipKind.ESCORT_DESTROYER }
        sim.player.onDeck = false
        sim.player.x = ship.x - 240f
        sim.player.y = 120f // <= 155 max alt
        sim.player.pitchDeg = -4f
        sim.player.facingDir = 1
        sim.player.speed = 180f

        sim.stepFixed(1f / 60f, ControlInput(fireOrdnancePressed = true), invertPitch = false)
        assertTrue(sim.events.any { it is GameEvent.TorpedoDropped })

        repeat(150) {
            if (ship.sunk) return@repeat
            sim.player.y = 260f // keep player flying safely above sea
            sim.player.pitchDeg = 0f
            sim.stepFixed(1f / 60f, ControlInput(), invertPitch = false)
        }
        assertTrue("Mark-13 Torpedo (220 dmg) must sink 220 HP Escort Destroyer in 1 hit", ship.sunk)
    }

    @Test
    fun highAltitudeTorpedoDropShattersOnWaterImpact() {
        val sim = SortieSimulation()
        sim.startNewCampaign(FlightMode.ARCADE_ASSIST)
        sim.launchFromHangar(OrdnanceType.TORPEDO)

        sim.player.onDeck = false
        sim.player.x = 1200f
        sim.player.y = 290f // > 155 u
        sim.player.pitchDeg = 0f

        sim.stepFixed(1f / 60f, ControlInput(fireOrdnancePressed = true), invertPitch = false)
        repeat(180) {
            sim.player.y = 290f
            sim.stepFixed(1f / 60f, ControlInput(), invertPitch = false)
        }
        assertTrue("High-altitude drop must emit TorpedoShattered", sim.events.any { it is GameEvent.TorpedoShattered })
    }

    @Test
    fun radarFuelDepotExplosionChainsToAdjacentStructures() {
        val sim = SortieSimulation()
        sim.startNewCampaign(FlightMode.ARCADE_ASSIST)
        sim.launchFromHangar(OrdnanceType.BOMBS)

        val island = sim.islands.first()
        val depot = island.structures.first { it.kind == StructureKind.RADAR_FUEL_DEPOT }
        val neighbor = island.structures.first { it.id != depot.id }
        // Move neighbor within chain blast radius (80 u)
        val closeNeighbor = neighbor.copy(x = depot.x + 50f)
        island.structures[island.structures.indexOf(neighbor)] = closeNeighbor

        sim.player.onDeck = false
        sim.player.x = depot.x
        sim.player.y = depot.y + 30f
        sim.player.vx = 0f
        sim.player.vy = -50f
        sim.stepFixed(1f / 60f, ControlInput(fireOrdnancePressed = true), invertPitch = false)

        repeat(45) {
            sim.player.y = 240f
            sim.stepFixed(1f / 60f, ControlInput(), invertPitch = false)
        }
        assertTrue("Depot should be destroyed", depot.destroyed)
        assertTrue("Adjacent structure should suffer chain blast damage", closeNeighbor.hp < closeNeighbor.kind.maxHp)
    }
}
