package com.happypuppy.carrierfury.sim

/**
 * Defines all 7 classic naval ranks (Midshipman to Captain) and Tour 2+ Veteran Campaign scaling.
 */
object MissionCatalog {

    fun buildMission(missionIndex: Int): MissionSpec {
        val safeIdx = missionIndex.coerceAtLeast(0)
        val rankIndex = safeIdx % NavalRank.entries.size
        val tour = 1 + (safeIdx / NavalRank.entries.size)
        val rank = NavalRank.entries[rankIndex]
        val extraTours = (tour - 1).coerceAtLeast(0)
        val fireRateScale = 1.0f + extraTours * 0.20f
        val scoreMultiplier = 1.0f + extraTours * 0.50f

        return when (rankIndex) {
            0 -> MissionSpec(
                missionIndex = safeIdx,
                rank = rank,
                tour = tour,
                biome = SkyBiome.DAWN,
                worldWidth = 4800f,
                scoreMultiplier = scoreMultiplier,
                fireRateScale = fireRateScale,
                hasStormGusts = false,
                kateIntervalSec = 999f, // No Kate raids in Rank 1
                zeroIntervalSec = 32f,
                maxActiveZeros = 1,
                islands = listOf(
                    IslandBlueprint(
                        startX = 1650f,
                        endX = 2350f,
                        ridgeVariant = 0,
                        structures = listOf(
                            StructureKind.BARRACKS to 150f,
                            StructureKind.LIGHT_AA_TURRET to 330f,
                            StructureKind.RADAR_FUEL_DEPOT to 510f,
                        ),
                    ),
                ),
                ships = listOf(
                    ShipBlueprint(ShipKind.PATROL_GUNBOAT, 3400f, 2900f, 4100f),
                ),
            )

            1 -> MissionSpec(
                missionIndex = safeIdx,
                rank = rank,
                tour = tour,
                biome = SkyBiome.DAWN,
                worldWidth = 5600f,
                scoreMultiplier = scoreMultiplier,
                fireRateScale = fireRateScale,
                hasStormGusts = false,
                kateIntervalSec = 999f,
                zeroIntervalSec = 24f,
                maxActiveZeros = 1,
                islands = listOf(
                    IslandBlueprint(
                        startX = 1450f,
                        endX = 2150f,
                        ridgeVariant = 0,
                        structures = listOf(
                            StructureKind.BARRACKS to 140f,
                            StructureKind.LIGHT_AA_TURRET to 320f,
                            StructureKind.HEAVY_FLAK_BATTERY to 510f,
                        ),
                    ),
                    IslandBlueprint(
                        startX = 2950f,
                        endX = 3700f,
                        ridgeVariant = 1,
                        structures = listOf(
                            StructureKind.CONCRETE_BUNKER to 160f,
                            StructureKind.RADAR_FUEL_DEPOT to 380f,
                            StructureKind.LIGHT_AA_TURRET to 560f,
                        ),
                    ),
                ),
                ships = listOf(
                    ShipBlueprint(ShipKind.ESCORT_DESTROYER, 4550f, 4050f, 5200f),
                ),
            )

            2 -> MissionSpec(
                missionIndex = safeIdx,
                rank = rank,
                tour = tour,
                biome = SkyBiome.SUNSET,
                worldWidth = 6400f,
                scoreMultiplier = scoreMultiplier,
                fireRateScale = fireRateScale,
                hasStormGusts = false,
                kateIntervalSec = 36f,
                zeroIntervalSec = 20f,
                maxActiveZeros = 2,
                islands = listOf(
                    IslandBlueprint(
                        startX = 1400f,
                        endX = 2180f,
                        ridgeVariant = 1,
                        structures = listOf(
                            StructureKind.LIGHT_AA_TURRET to 120f,
                            StructureKind.BARRACKS to 300f,
                            StructureKind.CONCRETE_BUNKER to 500f,
                            StructureKind.RADAR_FUEL_DEPOT to 660f,
                        ),
                    ),
                    IslandBlueprint(
                        startX = 3350f,
                        endX = 4150f,
                        ridgeVariant = 0,
                        structures = listOf(
                            StructureKind.HEAVY_FLAK_BATTERY to 150f,
                            StructureKind.CONCRETE_BUNKER to 360f,
                            StructureKind.BARRACKS to 570f,
                        ),
                    ),
                ),
                ships = listOf(
                    ShipBlueprint(ShipKind.ESCORT_DESTROYER, 2750f, 2400f, 3150f),
                    ShipBlueprint(ShipKind.ESCORT_DESTROYER, 5350f, 4700f, 5950f),
                ),
            )

            3 -> MissionSpec(
                missionIndex = safeIdx,
                rank = rank,
                tour = tour,
                biome = SkyBiome.SUNSET,
                worldWidth = 7200f,
                scoreMultiplier = scoreMultiplier,
                fireRateScale = fireRateScale,
                hasStormGusts = false,
                kateIntervalSec = 30f,
                zeroIntervalSec = 17f,
                maxActiveZeros = 2,
                islands = listOf(
                    IslandBlueprint(
                        startX = 1350f,
                        endX = 2050f,
                        ridgeVariant = 0,
                        structures = listOf(
                            StructureKind.LIGHT_AA_TURRET to 120f,
                            StructureKind.BARRACKS to 300f,
                            StructureKind.HEAVY_FLAK_BATTERY to 500f,
                        ),
                    ),
                    IslandBlueprint(
                        startX = 2900f,
                        endX = 3680f,
                        ridgeVariant = 1,
                        structures = listOf(
                            StructureKind.CONCRETE_BUNKER to 150f,
                            StructureKind.RADAR_FUEL_DEPOT to 360f,
                            StructureKind.HEAVY_FLAK_BATTERY to 560f,
                        ),
                    ),
                    IslandBlueprint(
                        startX = 4600f,
                        endX = 5380f,
                        ridgeVariant = 0,
                        structures = listOf(
                            StructureKind.BARRACKS to 140f,
                            StructureKind.CONCRETE_BUNKER to 350f,
                            StructureKind.LIGHT_AA_TURRET to 560f,
                        ),
                    ),
                ),
                ships = listOf(
                    ShipBlueprint(ShipKind.PATROL_GUNBOAT, 2450f, 2180f, 2780f),
                    ShipBlueprint(ShipKind.HEAVY_CRUISER, 6150f, 5650f, 6750f),
                ),
            )

            4 -> MissionSpec(
                missionIndex = safeIdx,
                rank = rank,
                tour = tour,
                biome = SkyBiome.STORM,
                worldWidth = 8000f,
                scoreMultiplier = scoreMultiplier,
                fireRateScale = fireRateScale,
                hasStormGusts = true,
                kateIntervalSec = 26f,
                zeroIntervalSec = 15f,
                maxActiveZeros = 2,
                islands = listOf(
                    IslandBlueprint(
                        startX = 1350f,
                        endX = 2120f,
                        ridgeVariant = 1,
                        structures = listOf(
                            StructureKind.CONCRETE_BUNKER to 130f,
                            StructureKind.HEAVY_FLAK_BATTERY to 340f,
                            StructureKind.BARRACKS to 540f,
                        ),
                    ),
                    IslandBlueprint(
                        startX = 3100f,
                        endX = 3900f,
                        ridgeVariant = 0,
                        structures = listOf(
                            StructureKind.LIGHT_AA_TURRET to 120f,
                            StructureKind.CONCRETE_BUNKER to 330f,
                            StructureKind.RADAR_FUEL_DEPOT to 530f,
                            StructureKind.HEAVY_FLAK_BATTERY to 680f,
                        ),
                    ),
                    IslandBlueprint(
                        startX = 4900f,
                        endX = 5700f,
                        ridgeVariant = 1,
                        structures = listOf(
                            StructureKind.CONCRETE_BUNKER to 150f,
                            StructureKind.BARRACKS to 360f,
                            StructureKind.HEAVY_FLAK_BATTERY to 580f,
                        ),
                    ),
                ),
                ships = listOf(
                    ShipBlueprint(ShipKind.ESCORT_DESTROYER, 2550f, 2250f, 2950f),
                    ShipBlueprint(ShipKind.DREADNOUGHT_BATTLESHIP, 6850f, 6100f, 7500f),
                ),
            )

            5 -> MissionSpec(
                missionIndex = safeIdx,
                rank = rank,
                tour = tour,
                biome = SkyBiome.STORM,
                worldWidth = 8800f,
                scoreMultiplier = scoreMultiplier,
                fireRateScale = fireRateScale,
                hasStormGusts = true,
                kateIntervalSec = 23f,
                zeroIntervalSec = 13f,
                maxActiveZeros = 3,
                islands = listOf(
                    IslandBlueprint(
                        startX = 1350f,
                        endX = 2150f,
                        ridgeVariant = 0,
                        structures = listOf(
                            StructureKind.CONCRETE_BUNKER to 140f,
                            StructureKind.HEAVY_FLAK_BATTERY to 350f,
                            StructureKind.RADAR_FUEL_DEPOT to 550f,
                        ),
                    ),
                    IslandBlueprint(
                        startX = 3200f,
                        endX = 4020f,
                        ridgeVariant = 1,
                        structures = listOf(
                            StructureKind.LIGHT_AA_TURRET to 120f,
                            StructureKind.BARRACKS to 300f,
                            StructureKind.CONCRETE_BUNKER to 510f,
                            StructureKind.HEAVY_FLAK_BATTERY to 680f,
                        ),
                    ),
                    IslandBlueprint(
                        startX = 5150f,
                        endX = 5950f,
                        ridgeVariant = 0,
                        structures = listOf(
                            StructureKind.CONCRETE_BUNKER to 150f,
                            StructureKind.HEAVY_FLAK_BATTERY to 370f,
                            StructureKind.BARRACKS to 580f,
                        ),
                    ),
                ),
                ships = listOf(
                    ShipBlueprint(ShipKind.HEAVY_CRUISER, 4550f, 4200f, 4980f),
                    ShipBlueprint(ShipKind.DREADNOUGHT_BATTLESHIP, 7550f, 6600f, 8300f),
                ),
            )

            else -> MissionSpec(
                missionIndex = safeIdx,
                rank = rank,
                tour = tour,
                biome = SkyBiome.NIGHT,
                worldWidth = 9600f,
                scoreMultiplier = scoreMultiplier,
                fireRateScale = fireRateScale,
                hasStormGusts = false,
                kateIntervalSec = 20f,
                zeroIntervalSec = 12f,
                maxActiveZeros = 3,
                islands = listOf(
                    IslandBlueprint(
                        startX = 1300f,
                        endX = 2060f,
                        ridgeVariant = 1,
                        structures = listOf(
                            StructureKind.CONCRETE_BUNKER to 130f,
                            StructureKind.HEAVY_FLAK_BATTERY to 340f,
                            StructureKind.BARRACKS to 540f,
                        ),
                    ),
                    IslandBlueprint(
                        startX = 2800f,
                        endX = 3580f,
                        ridgeVariant = 0,
                        structures = listOf(
                            StructureKind.LIGHT_AA_TURRET to 120f,
                            StructureKind.RADAR_FUEL_DEPOT to 320f,
                            StructureKind.CONCRETE_BUNKER to 530f,
                        ),
                    ),
                    IslandBlueprint(
                        startX = 4350f,
                        endX = 5150f,
                        ridgeVariant = 1,
                        structures = listOf(
                            StructureKind.CONCRETE_BUNKER to 140f,
                            StructureKind.HEAVY_FLAK_BATTERY to 350f,
                            StructureKind.BARRACKS to 560f,
                        ),
                    ),
                    IslandBlueprint(
                        startX = 5900f,
                        endX = 6700f,
                        ridgeVariant = 0,
                        structures = listOf(
                            StructureKind.HEAVY_FLAK_BATTERY to 140f,
                            StructureKind.CONCRETE_BUNKER to 350f,
                            StructureKind.RADAR_FUEL_DEPOT to 560f,
                        ),
                    ),
                ),
                ships = listOf(
                    ShipBlueprint(ShipKind.DREADNOUGHT_BATTLESHIP, 7450f, 6950f, 7950f),
                    ShipBlueprint(ShipKind.ENEMY_CARRIER, 8750f, 8250f, 9250f),
                ),
            )
        }
    }
}
