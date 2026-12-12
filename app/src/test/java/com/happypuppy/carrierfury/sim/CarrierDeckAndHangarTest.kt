package com.happypuppy.carrierfury.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarrierDeckAndHangarTest {

    @Test
    fun carrierTakeoffAcceleratesAndLiftsOffAtTakeoffSpeed() {
        val sim = SortieSimulation()
        sim.startNewCampaign(FlightMode.ARCADE_ASSIST)
        sim.launchFromHangar(OrdnanceType.BOMBS)

        val input = ControlInput(throttleDelta = 1f, pitchInput = 0.5f)
        repeat(180) {
            if (!sim.player.onDeck) return@repeat
            sim.stepFixed(1f / 60f, input, invertPitch = false)
        }
        assertFalse("Player should be airborne after full-throttle takeoff roll", sim.player.onDeck)
        assertTrue(sim.player.y > WorldConstants.CARRIER_DECK_Y)
        assertTrue(sim.player.speed >= FlightPhysics.V_TAKEOFF - 5f)
    }

    @Test
    fun carrierTakeoffWithDefaultInvertPitchRotatesOnPullDown() {
        val sim = SortieSimulation()
        assertTrue(sim.progress.settings.invertPitch)
        sim.startNewCampaign(FlightMode.ARCADE_ASSIST)
        sim.launchFromHangar(OrdnanceType.BOMBS)

        // Pushing stick up (+0.5f) with invertPitch=true must keep nose level on deck
        val pushUp = ControlInput(throttleDelta = 1f, pitchInput = 0.5f)
        repeat(30) {
            sim.stepFixed(1f / 60f, pushUp, invertPitch = sim.progress.settings.invertPitch)
        }
        assertTrue("Player should still be rolling on deck", sim.player.onDeck)
        assertEquals(0f, sim.player.pitchDeg, 0.001f)

        // Pulling stick down (-0.5f) with invertPitch=true rotates nose up and lifts off
        val pullDown = ControlInput(throttleDelta = 1f, pitchInput = -0.5f)
        repeat(180) {
            if (!sim.player.onDeck) return@repeat
            sim.stepFixed(1f / 60f, pullDown, invertPitch = sim.progress.settings.invertPitch)
        }
        assertFalse("Player should lift off on pull-down with invertPitch=true", sim.player.onDeck)
        assertTrue(sim.player.pitchDeg >= 6f)
        assertTrue(sim.player.y > WorldConstants.CARRIER_DECK_Y)
        assertTrue(sim.player.vy > 0f)
        assertTrue(sim.player.speed >= FlightPhysics.V_TAKEOFF - 5f)
    }

    @Test
    fun arcadeAssistAutoDeploysGearAndShowsLsoGlideCue() {
        val player = PlayerState(
            x = 580f,
            y = 140f,
            speed = 135f,
            pitchDeg = -4f,
            onDeck = false,
            gearDown = false,
        )
        val events = mutableListOf<GameEvent>()
        val lso = CarrierDeckSystem.updateGearAssistAndLso(player, FlightMode.ARCADE_ASSIST, false, events)

        assertTrue("Arcade Assist must extend gear near carrier", player.gearDown)
        assertEquals(LsoGuidance.ON_GLIDE, lso)
    }

    @Test
    fun classicAmigaRequiresManualGearAndStricterLandingEnvelope() {
        val hotApproachArcade = PlayerState(
            x = 400f,
            y = WorldConstants.CARRIER_DECK_Y + 2f,
            vy = -95f,
            speed = 158f,
            pitchDeg = -14f,
            onDeck = false,
            gearDown = true,
        )
        val hotApproachClassic = hotApproachArcade.copy()

        val arcadeEvents = mutableListOf<GameEvent>()
        val classicEvents = mutableListOf<GameEvent>()

        val arcadeOutcome = CarrierDeckSystem.checkDeckInteraction(hotApproachArcade, FlightMode.ARCADE_ASSIST, arcadeEvents)
        val classicOutcome = CarrierDeckSystem.checkDeckInteraction(hotApproachClassic, FlightMode.CLASSIC_AMIGA, classicEvents)

        assertEquals(CarrierDeckSystem.DeckOutcome.TRAPPED, arcadeOutcome)
        assertEquals(CarrierDeckSystem.DeckOutcome.CRASHED, classicOutcome)
    }

    @Test
    fun landingGearUpOnDeckTriggersCrash() {
        val player = PlayerState(
            x = 260f,
            y = WorldConstants.CARRIER_DECK_Y + 1f,
            vy = -40f,
            speed = 120f,
            pitchDeg = 0f,
            onDeck = false,
            gearDown = false,
        )
        val events = mutableListOf<GameEvent>()
        val outcome = CarrierDeckSystem.checkDeckInteraction(player, FlightMode.CLASSIC_AMIGA, events)
        assertEquals(CarrierDeckSystem.DeckOutcome.CRASHED, outcome)
        assertTrue(events.any { it is GameEvent.PlayerCrash })
    }

    @Test
    fun hangarRefillsFuelOilHullMgAndSelectedOrdnance() {
        val player = PlayerState(
            fuel = 12f,
            oilPressure = 18f,
            oilLeakRate = 4.2f,
            engineSeized = true,
            hullHp = 1,
            mgAmmo = 42,
            selectedOrdnance = OrdnanceType.BOMBS,
            ordnanceCount = 0,
        )
        CarrierDeckSystem.refillInHangar(player, OrdnanceType.ROCKETS)

        assertEquals(100f, player.fuel, 0.01f)
        assertEquals(100f, player.oilPressure, 0.01f)
        assertEquals(0f, player.oilLeakRate, 0.01f)
        assertFalse(player.engineSeized)
        assertEquals(WorldConstants.PLAYER_MAX_HULL_HP, player.hullHp)
        assertEquals(WorldConstants.INITIAL_MG_AMMO, player.mgAmmo)
        assertEquals(OrdnanceType.ROCKETS, player.selectedOrdnance)
        assertEquals(8, player.ordnanceCount)
    }

    @Test
    fun collidingWithCarrierTowerCrashesPlane() {
        val player = PlayerState(
            x = 480f,
            y = 135f,
            speed = 150f,
            onDeck = false,
            gearDown = true,
        )
        val events = mutableListOf<GameEvent>()
        val outcome = CarrierDeckSystem.checkDeckInteraction(player, FlightMode.ARCADE_ASSIST, events)
        assertEquals(CarrierDeckSystem.DeckOutcome.CRASHED, outcome)
    }
}
