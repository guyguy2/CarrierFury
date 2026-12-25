package com.happypuppy.carrierfury.sim

import com.happypuppy.carrierfury.render.BackdropCoverMath
import com.happypuppy.carrierfury.ui.StartupSplashController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SortieSimulationTest {

    @Test
    fun fixedTimestepSimulationIsDeterministicWithSameSeed() {
        val simA = SortieSimulation(seed = 424242L)
        val simB = SortieSimulation(seed = 424242L)
        simA.startNewCampaign(FlightMode.ARCADE_ASSIST, startMissionIndex = 1)
        simB.startNewCampaign(FlightMode.ARCADE_ASSIST, startMissionIndex = 1)
        simA.launchFromHangar(OrdnanceType.ROCKETS)
        simB.launchFromHangar(OrdnanceType.ROCKETS)

        val input = ControlInput(throttleDelta = 1f, pitchInput = 0.4f, firingMg = true)
        repeat(240) {
            simA.stepFixed(1f / 60f, input.copy(), invertPitch = false)
            simB.stepFixed(1f / 60f, input.copy(), invertPitch = false)
        }
        assertEquals(simA.player.x, simB.player.x, 0.0001f)
        assertEquals(simA.player.y, simB.player.y, 0.0001f)
        assertEquals(simA.player.fuel, simB.player.fuel, 0.0001f)
        assertEquals(simA.rng.state, simB.rng.state)
    }

    @Test
    fun clearingAllIslandsAndShipsPromotesRankAndGrantsExtraPlane() {
        val sim = SortieSimulation()
        sim.startNewCampaign(FlightMode.ARCADE_ASSIST, startMissionIndex = 0)
        sim.launchFromHangar(OrdnanceType.TORPEDO)

        // Destroy all island structures & sink ship
        sim.islands.forEach { isl -> isl.structures.forEach { it.destroyed = true } }
        sim.ships.forEach { it.sunk = true }

        sim.stepFixed(1f / 60f, ControlInput(), invertPitch = false)
        assertEquals(GamePhase.MISSION_COMPLETE, sim.phase)
        val summary = sim.lastMissionClear!!
        assertEquals(NavalRank.MIDSHIPMAN, summary.completedRank)
        assertEquals(NavalRank.ENSIGN, summary.nextRank)
        assertTrue(summary.grantedExtraLife)
        assertEquals(4, sim.lives)
        assertTrue(sim.events.any { it is GameEvent.RankPromotion })

        sim.advanceToNextMission()
        assertEquals(NavalRank.ENSIGN, sim.mission.rank)
        assertEquals(GamePhase.HANGAR, sim.phase)
    }

    @Test
    fun extraHellhawkAwardedAt25000PointsUpToCapOfFive() {
        val sim = SortieSimulation()
        sim.startNewCampaign(FlightMode.ARCADE_ASSIST, startMissionIndex = 6)
        sim.launchFromHangar(OrdnanceType.TORPEDO)
        sim.score = 24_800
        sim.lives = 3

        val carrier = sim.ships.first { it.kind == ShipKind.ENEMY_CARRIER }
        carrier.hp = 100
        sim.projectiles += ProjectileEntity(
            id = 555,
            kind = ProjectileKind.PLAYER_TORPEDO,
            x = carrier.x,
            y = WorldConstants.SEA_Y + 2f,
            vx = 220f,
            vy = 0f,
            damage = 220,
            life = 0f,
            maxLife = 4f,
        )
        sim.stepFixed(1f / 60f, ControlInput(), invertPitch = false)
        assertTrue(sim.score >= 25_000)
        assertEquals(4, sim.lives)
        assertTrue(sim.events.any { it is GameEvent.ExtraPlane })
    }

    @Test
    fun pauseFreezesSimulationAndLookaheadCameraTracksAhead() {
        val engine = SortieEngine()
        engine.simulation.startNewCampaign(FlightMode.ARCADE_ASSIST)
        engine.simulation.launchFromHangar(OrdnanceType.BOMBS)
        engine.simulation.player.onDeck = false
        engine.simulation.player.x = 1200f
        engine.simulation.player.facingDir = 1
        engine.snapCameraToPlayer()
        assertEquals(1200f + WorldConstants.LOOKAHEAD_OFFSET, engine.cameraCenterX, 1f)

        engine.simulation.pauseGame()
        val xBefore = engine.simulation.player.x
        engine.update(0.05f, ControlInput(throttleDelta = 1f), invertPitch = false)
        assertEquals(xBefore, engine.simulation.player.x, 0.0001f)
    }

    @Test
    fun saveCodecRoundTripsAndRecoversSafelyFromCorruptData() {
        assertTrue(SettingsData().invertPitch)
        assertTrue(PersistedProgress().settings.invertPitch)

        val original = PersistedProgress(
            arcadeHighScore = 42_500,
            arcadeBestRank = 5,
            classicHighScore = 19_200,
            classicBestRank = 3,
            settings = SettingsData(
                soundEnabled = false,
                musicMode = MusicMode.AMIGA_CLASSIC,
                hapticsEnabled = false,
                defaultFlightMode = FlightMode.CLASSIC_AMIGA,
                invertPitch = false,
                reducedMotion = true,
            ),
        )
        val encoded = SortieSaveCodec.encode(original)
        val decoded = SortieSaveCodec.decode(encoded)
        assertEquals(original, decoded)
        assertFalse(decoded.settings.invertPitch)

        val withInvertOn = original.copy(settings = original.settings.copy(invertPitch = true))
        assertEquals(withInvertOn, SortieSaveCodec.decode(SortieSaveCodec.encode(withInvertOn)))

        val missingInvertKey = SortieSaveCodec.decode("CF_SAVE_V1\narcadeHighScore=1000\n")
        assertTrue(missingInvertKey.settings.invertPitch)
        assertEquals(1000, missingInvertKey.arcadeHighScore)

        val corruptInvertValue = SortieSaveCodec.decode("CF_SAVE_V1\ninvertPitch=invalid\n")
        assertTrue(corruptInvertValue.settings.invertPitch)

        val emptyFallback = SortieSaveCodec.decode("")
        assertTrue(emptyFallback.settings.invertPitch)

        val fallback = SortieSaveCodec.decode("CORRUPTED_GARBAGE\narcadeHighScore=NaN")
        assertEquals(PersistedProgress(), fallback)
        assertTrue(fallback.settings.invertPitch)
    }

    @Test
    fun startupSplashControllerHonorsSkipAndReducedMotion() {
        val splash = StartupSplashController()
        assertTrue(splash.isActive)
        repeat(10) { splash.step(0.05f, reducedMotion = false) }
        assertEquals(1f, splash.contentAlpha, 0.01f)
        assertTrue(splash.skip())
        assertFalse(splash.isActive)

        val rmSplash = StartupSplashController()
        rmSplash.step(0.05f, reducedMotion = true)
        assertEquals(1f, rmSplash.contentScale, 0.001f)
        assertEquals(1f, rmSplash.contentAlpha, 0.001f)

        // Two-stage exit: during second half of fade-out, contentAlpha hits 0 while isRevealingUnderlying
        // becomes true and backdropAlpha smoothly fades toward 0 while splash is still active.
        val revealSplash = StartupSplashController()
        var sawRevealFrame = false
        repeat(40) {
            revealSplash.step(0.05f, reducedMotion = false)
            if (revealSplash.isActive && revealSplash.isRevealingUnderlying) {
                assertEquals(0f, revealSplash.contentAlpha, 0.001f)
                assertTrue("backdropAlpha should be in (0, 1] during reveal", revealSplash.backdropAlpha in 0f..1f)
                sawRevealFrame = true
            }
        }
        assertTrue("Expected splash to enter isRevealingUnderlying before finishing", sawRevealFrame)
        assertFalse("Splash should finish after totalDuration", revealSplash.isActive)
    }

    @Test
    fun autoGearFullSortieTakeoffClimboutApproachAndDeckTrapInBothModes() {
        val dt = 1f / 60f
        for (mode in FlightMode.entries) {
            val sim = SortieSimulation(seed = 19430604L)
            sim.startNewCampaign(mode, startMissionIndex = 0)
            sim.launchFromHangar(OrdnanceType.BOMBS)

            assertTrue("Should start on deck with gear down ($mode)", sim.player.onDeck && sim.player.gearDown)

            // 1. Takeoff and climbout until gear auto-retracts
            var retractedTick = -1
            for (tick in 1..420) {
                val pitchIn = if (sim.player.onDeck || sim.player.pitchDeg < 22f) 0.7f else 0f
                sim.stepFixed(dt, ControlInput(throttleDelta = 1f, pitchInput = pitchIn), invertPitch = false)
                assertEquals("Should stay in PLAYING during climbout ($mode)", GamePhase.PLAYING, sim.phase)
                if (!sim.player.onDeck && !sim.player.gearDown) {
                    retractedTick = tick
                    break
                }
            }
            assertTrue("Gear should auto-retract during climbout ($mode)", retractedTick > 0)
            assertFalse("Gear must be up after climbout ($mode)", sim.player.gearDown)
            assertEquals(
                "Exactly one GearToggled event expected on retraction ($mode)",
                1,
                sim.events.count { it is GameEvent.GearToggled },
            )

            // 2. Continue clear of carrier and establish inbound return approach
            sim.events.clear()
            for (tick in 1..180) {
                if (sim.player.x >= 1050f) break
                val pitchIn = when {
                    sim.player.pitchDeg > 2f -> -0.5f
                    sim.player.pitchDeg < -2f -> 0.5f
                    else -> 0f
                }
                sim.stepFixed(dt, ControlInput(throttleDelta = 0.2f, pitchInput = pitchIn), invertPitch = false)
            }
            assertFalse("Gear must stay up away from carrier ($mode)", sim.player.gearDown)

            // Flip westbound and descend smoothly into carrier approach envelope (above island tower)
            sim.stepFixed(dt, ControlInput(flipPressed = true), invertPitch = false)
            var deployedTick = -1
            for (tick in 1..600) {
                val targetY = 172f
                val targetPitch = ((targetY - sim.player.y) * 0.25f).coerceIn(-10f, 10f)
                val pitchIn = ((targetPitch - sim.player.pitchDeg) * 0.15f).coerceIn(-1f, 1f)
                val throttleIn = ((0.23f - sim.player.throttle) * 4f).coerceIn(-1f, 1f)
                sim.stepFixed(dt, ControlInput(throttleDelta = throttleIn, pitchInput = pitchIn), invertPitch = false)
                assertEquals("Should remain PLAYING on approach ($mode)", GamePhase.PLAYING, sim.phase)
                if (sim.player.gearDown) {
                    deployedTick = tick
                    break
                }
            }
            assertTrue("Gear should auto-deploy on carrier approach ($mode)", deployedTick > 0)
            assertTrue("Gear must be down on approach ($mode)", sim.player.gearDown)
            assertEquals(
                "Exactly one GearToggled event expected on approach deployment ($mode)",
                1,
                sim.events.count { it is GameEvent.GearToggled },
            )

            // 3. Fly overhead past carrier island, turn eastbound at stern, and trap in arresting-wire zone
            sim.events.clear()
            // Continue westbound until west of carrier stern (x < 95) while staying above island tower
            for (tick in 1..600) {
                if (sim.player.x <= 95f) break
                val targetY = if (sim.player.x > 420f) 172f else 112f
                val targetPitch = ((targetY - sim.player.y) * 0.22f).coerceIn(-8f, 8f)
                val pitchIn = ((targetPitch - sim.player.pitchDeg) * 0.15f).coerceIn(-1f, 1f)
                val throttleIn = ((0.23f - sim.player.throttle) * 4f).coerceIn(-1f, 1f)
                sim.stepFixed(dt, ControlInput(throttleDelta = throttleIn, pitchInput = pitchIn), invertPitch = false)
                assertEquals("Should remain PLAYING during downwind ($mode)", GamePhase.PLAYING, sim.phase)
                assertTrue("Gear must stay down near carrier ($mode)", sim.player.gearDown)
            }

            // Flip eastbound toward arresting wires (180..360) and descend gently onto deck
            if (sim.player.facingDir < 0) {
                sim.stepFixed(dt, ControlInput(flipPressed = true), invertPitch = false)
            }
            for (tick in 1..480) {
                if (sim.phase != GamePhase.PLAYING) break
                val targetPitch = if (sim.player.x < WorldConstants.ARREST_ZONE_MIN_X + 5f) {
                    val holdY = WorldConstants.CARRIER_DECK_Y + 10f
                    ((holdY - sim.player.y) * 0.25f).coerceIn(-6f, 6f)
                } else {
                    -8f
                }
                val pitchIn = ((targetPitch - sim.player.pitchDeg) * 0.25f).coerceIn(-1f, 1f)
                val throttleIn = ((0.22f - sim.player.throttle) * 4f).coerceIn(-1f, 1f)
                sim.stepFixed(dt, ControlInput(throttleDelta = throttleIn, pitchInput = pitchIn), invertPitch = false)
            }

            assertEquals("Clean approach must trap into HANGAR ($mode): events=${sim.events}", GamePhase.HANGAR, sim.phase)
            assertEquals("No lives should be lost on clean trap ($mode): events=${sim.events}", WorldConstants.INITIAL_LIVES, sim.lives)
            assertTrue("Player must be on deck after trap ($mode)", sim.player.onDeck)
            assertTrue("Gear must remain down after trap ($mode)", sim.player.gearDown)
            assertEquals("Fuel must be refilled to 100% immediately on trap ($mode)", 100f, sim.player.fuel, 0.01f)
            assertTrue("Trap refuel summary should be captured ($mode)", sim.lastTrapSummary != null)
            assertTrue(
                "ArrestorTrapped event must fire on trap ($mode)",
                sim.events.any { it is GameEvent.ArrestorTrapped },
            )
            assertEquals(
                "No spurious GearToggled events during final approach/trap ($mode)",
                0,
                sim.events.count { it is GameEvent.GearToggled },
            )
        }
    }

    @Test
    fun sortieEngineReusesHudSnapshotInstanceWithoutPerFrameAllocation() {
        val engine = SortieEngine()
        engine.simulation.startNewCampaign(FlightMode.ARCADE_ASSIST, startMissionIndex = 0)
        engine.simulation.launchFromHangar(OrdnanceType.BOMBS)

        val initialRef = engine.currentHud()
        repeat(60) {
            engine.update(1f / 60f, ControlInput(throttleDelta = 1f, pitchInput = 0.5f), invertPitch = false)
            assertSame("SortieEngine must reuse HudSnapshot in place across frames", initialRef, engine.currentHud())
        }
        assertTrue("Updated in-place HUD snapshot must reflect active playing phase", engine.currentHud().phase == GamePhase.PLAYING)
        assertTrue("Updated in-place HUD snapshot must reflect throttle increase", engine.currentHud().throttlePercent > 25)
    }

    @Test
    fun backdropCoverOverscanPreventsExposedStripsAcrossAspectRatios() {
        val out = BackdropCoverMath.DrawRect()
        val viewports = listOf(
            960f to 540f,   // 16:9
            1200f to 540f,  // 20:9
            960f to 600f,   // 16:10 tablet
            960f to 720f,   // 4:3 tablet
        )
        val theaterW = 4800f
        for ((worldW, worldH) in viewports) {
            for (camLeftX in listOf(0f, theaterW * 0.5f, theaterW - worldW)) {
                BackdropCoverMath.computeCoverBackdrop(
                    texW = 1024f,
                    texH = 576f,
                    camLeftX = camLeftX,
                    worldW = worldW,
                    worldH = worldH,
                    theaterWidth = theaterW,
                    out = out,
                )
                assertTrue(
                    "Left overscan violated at ${worldW}x${worldH} camLeftX=$camLeftX: out.x=${out.x}",
                    out.x <= camLeftX - 10f + 0.001f,
                )
                assertTrue(
                    "Right overscan violated at ${worldW}x${worldH} camLeftX=$camLeftX: out.right=${out.right}",
                    out.right >= camLeftX + worldW + 10f - 0.001f,
                )
                assertTrue(
                    "Bottom overscan violated at ${worldW}x${worldH}: out.y=${out.y}",
                    out.y <= -10f + 0.001f,
                )
                assertTrue(
                    "Top overscan violated at ${worldW}x${worldH}: out.top=${out.top}",
                    out.top >= worldH + 10f - 0.001f,
                )
            }
        }
    }
}
