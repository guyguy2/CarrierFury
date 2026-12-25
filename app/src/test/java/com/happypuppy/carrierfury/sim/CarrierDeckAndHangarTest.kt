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
    fun gearStaysDownOnCarrierDeckAndLsoIsNone() {
        for (mode in FlightMode.entries) {
            val player = PlayerState(
                x = WorldConstants.SPAWN_DECK_X,
                y = WorldConstants.CARRIER_DECK_Y,
                onDeck = true,
                gearDown = false,
            )
            val events = mutableListOf<GameEvent>()
            val lso = CarrierDeckSystem.updateAutoGearAndLso(player, mode, events)

            assertTrue("Gear must remain down on carrier deck in $mode", player.gearDown)
            assertEquals(LsoGuidance.NONE, lso)
            assertTrue("No GearToggled event expected while resting on deck", events.isEmpty())
        }
    }

    @Test
    fun takeoffAutoRetractsGearOnClimbAltitudeInBothModes() {
        for (mode in FlightMode.entries) {
            val player = PlayerState(
                x = WorldConstants.CARRIER_CENTER_X + 180f,
                y = CarrierDeckSystem.GEAR_RETRACT_MIN_Y,
                speed = 160f,
                pitchDeg = 12f,
                onDeck = false,
                gearDown = true,
            )
            val events = mutableListOf<GameEvent>()
            val lso = CarrierDeckSystem.updateAutoGearAndLso(player, mode, events)

            assertFalse("Gear must auto-retract at climb altitude in $mode", player.gearDown)
            assertEquals(LsoGuidance.NONE, lso)
            assertEquals(1, events.count { it is GameEvent.GearToggled })

            // Subsequent frame at same position must not re-emit GearToggled
            events.clear()
            CarrierDeckSystem.updateAutoGearAndLso(player, mode, events)
            assertFalse(player.gearDown)
            assertEquals(0, events.count { it is GameEvent.GearToggled })
        }
    }

    @Test
    fun takeoffAutoRetractsGearOnLowAltitudeDepartureInBothModes() {
        for (mode in FlightMode.entries) {
            val player = PlayerState(
                x = WorldConstants.CARRIER_CENTER_X + CarrierDeckSystem.GEAR_RETRACT_MIN_DIST,
                y = 130f,
                speed = 175f,
                pitchDeg = 0f,
                onDeck = false,
                gearDown = true,
            )
            val events = mutableListOf<GameEvent>()
            val lso = CarrierDeckSystem.updateAutoGearAndLso(player, mode, events)

            assertFalse("Gear must auto-retract on low-altitude departure in $mode", player.gearDown)
            assertEquals(LsoGuidance.NONE, lso)
            assertEquals(1, events.count { it is GameEvent.GearToggled })

            events.clear()
            CarrierDeckSystem.updateAutoGearAndLso(player, mode, events)
            assertFalse(player.gearDown)
            assertEquals(0, events.count { it is GameEvent.GearToggled })
        }
    }

    @Test
    fun carrierApproachAutoDeploysGearAndReturnsAccurateLsoInBothModes() {
        for (mode in FlightMode.entries) {
            val player = PlayerState(
                x = WorldConstants.CARRIER_CENTER_X + 245f,
                y = 140f,
                speed = 135f,
                pitchDeg = -4f,
                onDeck = false,
                gearDown = false,
            )
            val events = mutableListOf<GameEvent>()
            val lso = CarrierDeckSystem.updateAutoGearAndLso(player, mode, events)

            assertTrue("Gear must auto-deploy on carrier approach in $mode", player.gearDown)
            assertEquals(LsoGuidance.ON_GLIDE, lso)
            assertEquals(1, events.count { it is GameEvent.GearToggled })

            // Subsequent call inside deploy envelope must not re-emit GearToggled
            events.clear()
            assertEquals(LsoGuidance.ON_GLIDE, CarrierDeckSystem.updateAutoGearAndLso(player, mode, events))
            assertEquals(0, events.count { it is GameEvent.GearToggled })

            // Verify TOO_FAST, NOSE_STEEP, and TOO_HIGH LSO cues
            player.speed = 180f
            assertEquals(LsoGuidance.TOO_FAST, CarrierDeckSystem.updateAutoGearAndLso(player, mode, events))

            player.speed = 135f
            player.pitchDeg = -22f
            assertEquals(LsoGuidance.NOSE_STEEP, CarrierDeckSystem.updateAutoGearAndLso(player, mode, events))

            player.pitchDeg = -4f
            player.y = 175f
            assertEquals(LsoGuidance.TOO_HIGH, CarrierDeckSystem.updateAutoGearAndLso(player, mode, events))
        }
    }

    @Test
    fun autoGearHysteresisBandPreventsOscillationInBothModes() {
        for (mode in FlightMode.entries) {
            // 1. Retracted plane hovering in horizontal hysteresis band (521..619) stays retracted
            val retractedHoriz = PlayerState(
                x = WorldConstants.CARRIER_CENTER_X + 570f,
                y = 140f,
                speed = 140f,
                onDeck = false,
                gearDown = false,
            )
            val events = mutableListOf<GameEvent>()
            repeat(5) {
                CarrierDeckSystem.updateAutoGearAndLso(retractedHoriz, mode, events)
            }
            assertFalse("Retracted gear must not deploy in horizontal hysteresis band ($mode)", retractedHoriz.gearDown)
            assertEquals(0, events.count { it is GameEvent.GearToggled })

            // 2. Retracted plane hovering in vertical hysteresis band (181..214) stays retracted
            val retractedVert = PlayerState(
                x = WorldConstants.CARRIER_CENTER_X + 200f,
                y = 198f,
                speed = 140f,
                onDeck = false,
                gearDown = false,
            )
            repeat(5) {
                CarrierDeckSystem.updateAutoGearAndLso(retractedVert, mode, events)
            }
            assertFalse("Retracted gear must not deploy in vertical hysteresis band ($mode)", retractedVert.gearDown)
            assertEquals(0, events.count { it is GameEvent.GearToggled })

            // 3. Deployed plane staying in horizontal hysteresis band (521..619) stays deployed
            val deployedHoriz = PlayerState(
                x = WorldConstants.CARRIER_CENTER_X + 570f,
                y = 140f,
                speed = 140f,
                onDeck = false,
                gearDown = true,
            )
            repeat(5) {
                CarrierDeckSystem.updateAutoGearAndLso(deployedHoriz, mode, events)
            }
            assertTrue("Deployed gear must not retract in horizontal hysteresis band ($mode)", deployedHoriz.gearDown)
            assertEquals(0, events.count { it is GameEvent.GearToggled })

            // 4. Deployed plane staying in vertical hysteresis band (181..214) stays deployed
            val deployedVert = PlayerState(
                x = WorldConstants.CARRIER_CENTER_X + 200f,
                y = 198f,
                speed = 140f,
                onDeck = false,
                gearDown = true,
            )
            repeat(5) {
                CarrierDeckSystem.updateAutoGearAndLso(deployedVert, mode, events)
            }
            assertTrue("Deployed gear must not retract in vertical hysteresis band ($mode)", deployedVert.gearDown)
            assertEquals(0, events.count { it is GameEvent.GearToggled })
        }
    }

    @Test
    fun classicAmigaEnforcesStricterArrestZoneAndLandingEnvelope() {
        val hotApproachArcade = PlayerState(
            x = 400f, // outside Classic arrest zone (180..360) but on deck (140..540)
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
        assertTrue(classicEvents.any { it is GameEvent.PlayerCrash })
    }

    @Test
    fun classicAmigaTrapsCleanlyInsideArrestZoneAndCrashesOutsideIt() {
        val cleanClassic = PlayerState(
            x = 260f,
            y = WorldConstants.CARRIER_DECK_Y + 1f,
            vy = -40f,
            speed = 125f,
            pitchDeg = -2f,
            onDeck = false,
            gearDown = true,
        )
        val trapEvents = mutableListOf<GameEvent>()
        assertEquals(
            CarrierDeckSystem.DeckOutcome.TRAPPED,
            CarrierDeckSystem.checkDeckInteraction(cleanClassic, FlightMode.CLASSIC_AMIGA, trapEvents),
        )
        assertTrue(cleanClassic.onDeck)
        assertTrue(cleanClassic.gearDown)
        assertTrue(trapEvents.any { it is GameEvent.ArrestorTrapped })

        // Same clean speed/pitch/sink but outside Classic arresting-wire zone crashes
        val outsideZone = PlayerState(
            x = 420f,
            y = WorldConstants.CARRIER_DECK_Y + 1f,
            vy = -40f,
            speed = 125f,
            pitchDeg = -2f,
            onDeck = false,
            gearDown = true,
        )
        val crashEvents = mutableListOf<GameEvent>()
        assertEquals(
            CarrierDeckSystem.DeckOutcome.CRASHED,
            CarrierDeckSystem.checkDeckInteraction(outsideZone, FlightMode.CLASSIC_AMIGA, crashEvents),
        )
        assertTrue(crashEvents.any { it is GameEvent.PlayerCrash })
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
    fun wireTrapImmediatelyRefuelsRepairsRearmsAndUpdatesHudSummary() {
        for (mode in FlightMode.entries) {
            val sim = SortieSimulation(seed = 19430604L)
            sim.startNewCampaign(mode, startMissionIndex = 0)
            sim.launchFromHangar(OrdnanceType.ROCKETS)

            sim.player.onDeck = false
            sim.player.x = 260f
            sim.player.y = WorldConstants.CARRIER_DECK_Y + 2f
            sim.player.vy = -35f
            sim.player.speed = 120f
            sim.player.pitchDeg = -2f
            sim.player.gearDown = true
            sim.player.fuel = 14.5f
            sim.player.oilPressure = 28.5f
            sim.player.oilLeakRate = 4.2f
            sim.player.engineSeized = true
            sim.player.hullHp = 1
            sim.player.mgAmmo = 85
            sim.player.ordnanceCount = 0
            sim.events.clear()

            sim.stepFixed(1f / 60f, ControlInput(), invertPitch = false)

            assertEquals("Wire trap must enter HANGAR ($mode)", GamePhase.HANGAR, sim.phase)
            assertTrue("Player must be on deck after trap ($mode)", sim.player.onDeck)
            assertEquals("Fuel must refill immediately on trap ($mode)", 100f, sim.player.fuel, 0.01f)
            assertEquals("Oil must refill immediately on trap ($mode)", 100f, sim.player.oilPressure, 0.01f)
            assertEquals("Oil leak must be repaired immediately on trap ($mode)", 0f, sim.player.oilLeakRate, 0.01f)
            assertFalse("Engine seizure must clear on trap ($mode)", sim.player.engineSeized)
            assertEquals("Hull must repair immediately on trap ($mode)", WorldConstants.PLAYER_MAX_HULL_HP, sim.player.hullHp)
            assertEquals("MG ammo must rearm immediately on trap ($mode)", WorldConstants.INITIAL_MG_AMMO, sim.player.mgAmmo)
            assertEquals("Ordnance must rearm immediately on trap ($mode)", OrdnanceType.ROCKETS.capacity, sim.player.ordnanceCount)
            assertTrue(
                "Trap must emit refueled/repaired banner ($mode)",
                sim.events.any {
                    it is GameEvent.BannerCue &&
                        it.message == CarrierDeckSystem.TRAP_REFUEL_BANNER_TEXT &&
                        !it.isWarning
                },
            )

            val hud = sim.buildHudSnapshot(camCenterX = 480f, halfViewportW = 480f)
            assertEquals(100, hud.fuelPercent)
            assertEquals(100, hud.oilPercent)
            assertFalse("lowFuelAlert must clear immediately on trap ($mode)", hud.lowFuelAlert)
            assertEquals(0, hud.carrierReturnDir)
            val summary = hud.lastTrapSummary
            assertTrue("Trap summary must be populated for Hangar confirmation ($mode)", summary != null)
            assertEquals(14, summary!!.fuelBeforePercent)
            assertEquals(28, summary.oilBeforePercent)
            assertEquals(1, summary.hullBeforeHp)
            assertEquals(85, summary.mgBeforeAmmo)

            // Launching from Hangar clears trap summary and selects requested ordnance
            sim.launchFromHangar(OrdnanceType.TORPEDO)
            assertEquals(GamePhase.PLAYING, sim.phase)
            assertEquals(null, sim.lastTrapSummary)
            assertEquals(OrdnanceType.TORPEDO, sim.player.selectedOrdnance)
            assertEquals(1, sim.player.ordnanceCount)
        }
    }

    @Test
    fun collidingWithCarrierTowerCrashesPlane() {
        val towerMidX = (WorldConstants.CARRIER_ISLAND_MIN_X + WorldConstants.CARRIER_ISLAND_MAX_X) * 0.5f
        val player = PlayerState(
            x = towerMidX,
            y = 135f,
            speed = 150f,
            onDeck = false,
            gearDown = true,
        )
        val events = mutableListOf<GameEvent>()
        val outcome = CarrierDeckSystem.checkDeckInteraction(player, FlightMode.ARCADE_ASSIST, events)
        assertEquals(CarrierDeckSystem.DeckOutcome.CRASHED, outcome)
    }

    @Test
    fun briefedGentleTakeoffClearsCarrierTowerInBothModes() {
        val dt = 1f / 60f
        for (mode in FlightMode.entries) {
            val sim = SortieSimulation(seed = 19430604L)
            sim.startNewCampaign(mode, startMissionIndex = 0)
            sim.launchFromHangar(OrdnanceType.BOMBS)

            // Follow Flight Briefing: push throttle full right and hold gentle +8 deg climb past carrier bow
            var reachedClearAir = false
            for (tick in 1..300) {
                val pitchIn = if (sim.player.onDeck || sim.player.pitchDeg < 8f) 0.5f else 0f
                sim.stepFixed(dt, ControlInput(throttleDelta = 1f, pitchInput = pitchIn), invertPitch = false)
                assertEquals(
                    "Gentle +8 deg takeoff must not crash into carrier tower ($mode, events=${sim.events})",
                    GamePhase.PLAYING,
                    sim.phase,
                )
                assertEquals("No life should be lost on takeoff ($mode)", WorldConstants.INITIAL_LIVES, sim.lives)
                if (sim.player.x > 600f) {
                    reachedClearAir = true
                    break
                }
            }
            assertTrue("Player should clear carrier bow past x=600 ($mode)", reachedClearAir)
        }
    }

    @Test
    fun arcadeWaveOffEastboundClearsCarrierTowerSafely() {
        val dt = 1f / 60f
        val sim = SortieSimulation(seed = 19430604L)
        sim.startNewCampaign(FlightMode.ARCADE_ASSIST, startMissionIndex = 0)
        sim.launchFromHangar(OrdnanceType.BOMBS)

        // Set up hot eastbound approach that triggers Arcade Assist WAVE_OFF before the tower
        sim.player.onDeck = false
        sim.player.x = 280f
        sim.player.y = WorldConstants.CARRIER_DECK_Y + 2f
        sim.player.vy = -40f
        sim.player.speed = 195f
        sim.player.throttle = 0.7f
        sim.player.pitchDeg = -4f
        sim.player.facingDir = 1
        sim.player.gearDown = true
        sim.events.clear()

        // Step first tick to trigger WAVE_OFF, then continue climbing past carrier bow
        sim.stepFixed(dt, ControlInput(throttleDelta = 0.5f, pitchInput = 0f), invertPitch = false)
        assertTrue(
            "Hot eastbound Arcade approach should trigger wave-off banner",
            sim.events.any { it is GameEvent.BannerCue && it.message.contains("TOO FAST") },
        )
        assertEquals(GamePhase.PLAYING, sim.phase)

        var clearedBow = false
        for (tick in 1..240) {
            sim.stepFixed(dt, ControlInput(throttleDelta = 0.5f, pitchInput = 0f), invertPitch = false)
            assertEquals(
                "Wave-off climbout must not crash into carrier tower (x=${sim.player.x}, y=${sim.player.y}, events=${sim.events})",
                GamePhase.PLAYING,
                sim.phase,
            )
            if (sim.player.x > 600f) {
                clearedBow = true
                break
            }
        }
        assertTrue("Wave-off climbout should pass x=600 safely", clearedBow)
    }
}
