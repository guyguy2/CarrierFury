package com.happypuppy.carrierfury.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MissionAndRankCatalogTest {

    @Test
    fun allSevenNavalRanksHaveDistinctBiomesAndGrowingTheaterSpan() {
        val specs = (0 until 7).map { MissionCatalog.buildMission(it) }
        assertEquals(NavalRank.entries, specs.map { it.rank })
        assertEquals(4800f, specs[0].worldWidth, 0.1f)
        assertEquals(9600f, specs[6].worldWidth, 0.1f)
        assertEquals(SkyBiome.DAWN, specs[0].biome)
        assertEquals(SkyBiome.SUNSET, specs[2].biome)
        assertEquals(SkyBiome.STORM, specs[4].biome)
        assertEquals(SkyBiome.NIGHT, specs[6].biome)
        assertTrue(specs[6].ships.any { it.kind == ShipKind.ENEMY_CARRIER })
    }

    @Test
    fun destroyingIslandStructuresTriggersWhiteFlagSurrenderAndClearBonus() {
        val sim = SortieSimulation()
        sim.startNewCampaign(FlightMode.ARCADE_ASSIST, startMissionIndex = 0)
        sim.launchFromHangar(OrdnanceType.BOMBS)

        val island = sim.islands.first()
        island.structures.forEach { it.destroyed = true }
        val soldier = island.infantry.first()
        val beforeScore = sim.score

        sim.stepFixed(1f / 60f, ControlInput(), invertPitch = false)
        assertTrue("Garrison infantry must raise white flag upon structure destruction", soldier.surrendering)
        assertTrue("Island must be marked cleared", island.cleared)
        assertEquals(beforeScore + EnemyAndFleetAi.ISLAND_CLEARED_BONUS, sim.score)
        assertTrue(sim.events.any { it is GameEvent.IslandCleared })
    }

    @Test
    fun tourTwoVeteranLoopScalesScoreMultiplierAndFireRate() {
        val tour1Captain = MissionCatalog.buildMission(6)
        val tour2Midshipman = MissionCatalog.buildMission(7)

        assertEquals(1, tour1Captain.tour)
        assertEquals(2, tour2Midshipman.tour)
        assertEquals(NavalRank.MIDSHIPMAN, tour2Midshipman.rank)
        assertEquals(1.5f, tour2Midshipman.scoreMultiplier, 0.01f)
        assertEquals(1.2f, tour2Midshipman.fireRateScale, 0.01f)
    }

    @Test
    fun stormMissionsEnableWindGusts() {
        assertTrue(MissionCatalog.buildMission(4).hasStormGusts)
        assertTrue(MissionCatalog.buildMission(5).hasStormGusts)
    }

    @Test
    fun persistedProgressTracksIndependentHighScoresPerFlightMode() {
        val progress = PersistedProgress(
            arcadeHighScore = 18_000,
            arcadeBestRank = 4,
            classicHighScore = 9_500,
            classicBestRank = 2,
        )
        assertEquals(18_000, progress.highScoreFor(FlightMode.ARCADE_ASSIST))
        assertEquals(9_500, progress.highScoreFor(FlightMode.CLASSIC_AMIGA))
        assertEquals(NavalRank.LIEUTENANT, progress.bestRankFor(FlightMode.ARCADE_ASSIST))
        assertEquals(NavalRank.ENSIGN, progress.bestRankFor(FlightMode.CLASSIC_AMIGA))
    }
}
