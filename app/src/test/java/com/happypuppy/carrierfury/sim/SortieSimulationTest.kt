package com.happypuppy.carrierfury.sim

import com.happypuppy.carrierfury.ui.StartupSplashController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    }
}
