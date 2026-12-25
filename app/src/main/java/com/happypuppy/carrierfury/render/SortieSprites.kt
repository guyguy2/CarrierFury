package com.happypuppy.carrierfury.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.happypuppy.carrierfury.sim.EnemyPlaneKind
import com.happypuppy.carrierfury.sim.ShipKind
import com.happypuppy.carrierfury.sim.SkyBiome
import com.happypuppy.carrierfury.sim.StructureKind

/**
 * Centralized sprite/backdrop/font asset loader with guaranteed dispose().
 */
class SortieSprites {
    private val disposableTextures = mutableListOf<Texture>()

    val font: BitmapFont = BitmapFont(Gdx.files.internal("fonts/arcade_ui.fnt")).apply {
        region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        setUseIntegerPositions(false)
    }

    val happyPuppyLogo: Texture = loadLinear("images/happy_puppy_logo.png")

    // 4 Sky Horizon Backdrops
    val bgDawn: Texture = loadLinear("sprites/bg_pacific_dawn.png")
    val bgSunset: Texture = loadLinear("sprites/bg_pacific_sunset.png")
    val bgStorm: Texture = loadLinear("sprites/bg_pacific_storm.png")
    val bgNight: Texture = loadLinear("sprites/bg_pacific_night.png")

    // Player & Carrier
    val hellhawk1: Texture = loadPixel("sprites/plane_hellhawk_1.png")
    val hellhawk2: Texture = loadPixel("sprites/plane_hellhawk_2.png")
    val hellhawkGear: Texture = loadPixel("sprites/plane_hellhawk_gear.png")
    val carrierDauntless: Texture = loadPixel("sprites/carrier_dauntless.png")

    // Enemy Aircraft
    val enemyZero1: Texture = loadPixel("sprites/enemy_zero_1.png")
    val enemyZero2: Texture = loadPixel("sprites/enemy_zero_2.png")
    val enemyVal: Texture = loadPixel("sprites/enemy_val.png")
    val enemyKate: Texture = loadPixel("sprites/enemy_kate.png")

    // Islands, Structures & Garrison
    val islandPalmRidge: Texture = loadPixel("sprites/island_palm_ridge.png")
    val islandCliffAtoll: Texture = loadPixel("sprites/island_cliff_atoll.png")
    val structBarracks: Texture = loadPixel("sprites/struct_barracks.png")
    val structBarracksRuin: Texture = loadPixel("sprites/struct_barracks_ruin.png")
    val structBunker: Texture = loadPixel("sprites/struct_bunker.png")
    val structBunkerRuin: Texture = loadPixel("sprites/struct_bunker_ruin.png")
    val structRadarDepot: Texture = loadPixel("sprites/struct_radar_depot.png")
    val turretLightAa: Texture = loadPixel("sprites/turret_light_aa.png")
    val turretHeavyFlak: Texture = loadPixel("sprites/turret_heavy_flak.png")
    val infantryPatrol: Texture = loadPixel("sprites/infantry_patrol.png")
    val infantrySurrender: Texture = loadPixel("sprites/infantry_surrender.png")

    // Enemy Naval Fleet
    val shipGunboat: Texture = loadPixel("sprites/ship_gunboat.png")
    val shipDestroyer: Texture = loadPixel("sprites/ship_destroyer.png")
    val shipCruiser: Texture = loadPixel("sprites/ship_cruiser.png")
    val shipBattleship: Texture = loadPixel("sprites/ship_battleship.png")
    val shipEnemyCarrier: Texture = loadPixel("sprites/ship_enemy_carrier.png")

    // Ordnance, Clouds & VFX
    val ordBomb: Texture = loadPixel("sprites/ord_bomb.png")
    val ordRocket: Texture = loadPixel("sprites/ord_rocket.png")
    val ordTorpedo: Texture = loadPixel("sprites/ord_torpedo.png")
    val cloudBank1: Texture = loadPixel("sprites/cloud_bank_1.png")
    val cloudBank2: Texture = loadPixel("sprites/cloud_bank_2.png")
    val fxFlak1: Texture = loadPixel("sprites/fx_flak_1.png")
    val fxFlak2: Texture = loadPixel("sprites/fx_flak_2.png")
    val fxExplosion1: Texture = loadPixel("sprites/fx_explosion_1.png")
    val fxExplosion2: Texture = loadPixel("sprites/fx_explosion_2.png")
    val fxExplosion3: Texture = loadPixel("sprites/fx_explosion_3.png")
    val fxWaterSplash1: Texture = loadPixel("sprites/fx_water_splash_1.png")
    val fxWaterSplash2: Texture = loadPixel("sprites/fx_water_splash_2.png")

    fun backdropFor(biome: SkyBiome): Texture = when (biome) {
        SkyBiome.DAWN -> bgDawn
        SkyBiome.SUNSET -> bgSunset
        SkyBiome.STORM -> bgStorm
        SkyBiome.NIGHT -> bgNight
    }

    fun structureTexture(kind: StructureKind, destroyed: Boolean): Texture = when (kind) {
        StructureKind.BARRACKS -> if (destroyed) structBarracksRuin else structBarracks
        StructureKind.CONCRETE_BUNKER -> if (destroyed) structBunkerRuin else structBunker
        StructureKind.RADAR_FUEL_DEPOT -> if (destroyed) structBarracksRuin else structRadarDepot
        StructureKind.LIGHT_AA_TURRET -> if (destroyed) structBunkerRuin else turretLightAa
        StructureKind.HEAVY_FLAK_BATTERY -> if (destroyed) structBunkerRuin else turretHeavyFlak
    }

    fun shipTexture(kind: ShipKind): Texture = when (kind) {
        ShipKind.PATROL_GUNBOAT -> shipGunboat
        ShipKind.ESCORT_DESTROYER -> shipDestroyer
        ShipKind.HEAVY_CRUISER -> shipCruiser
        ShipKind.DREADNOUGHT_BATTLESHIP -> shipBattleship
        ShipKind.ENEMY_CARRIER -> shipEnemyCarrier
    }

    fun enemyPlaneTexture(kind: EnemyPlaneKind, frameAlt: Boolean): Texture = when (kind) {
        EnemyPlaneKind.CRIMSON_ZERO -> if (frameAlt) enemyZero2 else enemyZero1
        EnemyPlaneKind.VAL_DIVE_BOMBER -> enemyVal
        EnemyPlaneKind.KATE_TORPEDO_BOMBER -> enemyKate
    }

    private fun loadLinear(path: String): Texture =
        Texture(Gdx.files.internal(path)).apply {
            setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
            disposableTextures += this
        }

    private fun loadPixel(path: String): Texture =
        Texture(Gdx.files.internal(path)).apply {
            setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
            disposableTextures += this
        }

    fun dispose() {
        font.dispose()
        disposableTextures.forEach { it.dispose() }
        disposableTextures.clear()
    }
}
