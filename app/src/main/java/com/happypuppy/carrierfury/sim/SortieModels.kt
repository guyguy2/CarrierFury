package com.happypuppy.carrierfury.sim

/**
 * Pure-Kotlin world constants, enumerations, deterministic PRNG, and mutable simulation models.
 * Zero android.* or com.badlogic.gdx.* imports.
 */
object WorldConstants {
    const val VIRTUAL_W = 960f
    const val VIRTUAL_H = 540f
    const val HUD_HEIGHT = 52f
    const val HUD_BOTTOM_Y = VIRTUAL_H - HUD_HEIGHT // 488f
    const val CLOUD_MIN_Y = 430f
    const val CLOUD_MAX_Y = 480f
    const val CARRIER_DECK_Y = 92f
    const val SEA_Y = 58f

    const val CARRIER_HULL_MIN_X = 100f
    const val CARRIER_HULL_MAX_X = 570f
    const val CARRIER_DECK_MIN_X = 140f
    const val CARRIER_DECK_MAX_X = 540f
    const val ARREST_ZONE_MIN_X = 180f
    const val ARREST_ZONE_MAX_X = 360f
    const val CARRIER_ISLAND_MIN_X = 370f
    const val CARRIER_ISLAND_MAX_X = 430f
    const val CARRIER_ISLAND_TOP_Y = 150f
    const val SPAWN_DECK_X = 165f
    const val CARRIER_CENTER_X = 335f

    const val MAX_LIVES = 5
    const val INITIAL_LIVES = 3
    const val PLAYER_MAX_HULL_HP = 3
    const val INITIAL_MG_AMMO = 600
    const val EXTRA_PLANE_FIRST_SCORE = 25_000
    const val EXTRA_PLANE_STEP_SCORE = 50_000

    const val LOOKAHEAD_OFFSET = 165f
}

enum class FlightMode(val displayName: String, val shortTag: String) {
    ARCADE_ASSIST("ARCADE ASSIST", "ASSIST"),
    CLASSIC_AMIGA("CLASSIC AMIGA", "AMIGA"),
}

enum class GamePhase {
    INTRO,
    READY,
    HANGAR,
    PLAYING,
    PAUSED,
    MISSION_COMPLETE,
    GAME_OVER,
}

enum class OrdnanceType(val label: String, val shortCode: String, val capacity: Int) {
    BOMBS("100-lb Bombs", "BOMB", 15),
    ROCKETS("5-inch Rockets", "RCKT", 8),
    TORPEDO("Mark-13 Torpedo", "TORP", 1),
}

enum class MusicMode(val label: String) {
    ARCADE_16BIT("16-Bit Arcade"),
    AMIGA_CLASSIC("Amiga Classic"),
    OFF("Off"),
}

enum class SkyBiome(val assetKey: String, val title: String) {
    DAWN("bg_pacific_dawn", "Pacific Dawn"),
    SUNSET("bg_pacific_sunset", "Golden Sunset"),
    STORM("bg_pacific_storm", "Monsoon Storm"),
    NIGHT("bg_pacific_night", "Night Raid"),
}

enum class NavalRank(val rankIndex: Int, val title: String, val shortTitle: String) {
    MIDSHIPMAN(1, "Midshipman", "MIDN"),
    ENSIGN(2, "Ensign", "ENS"),
    LT_JUNIOR_GRADE(3, "Lt. Junior Grade", "LTJG"),
    LIEUTENANT(4, "Lieutenant", "LT"),
    LT_COMMANDER(5, "Lt. Commander", "LCDR"),
    COMMANDER(6, "Commander", "CDR"),
    CAPTAIN(7, "Captain", "CAPT");

    companion object {
        fun forMissionIndex(missionIndex: Int): NavalRank {
            val idx = ((missionIndex % entries.size) + entries.size) % entries.size
            return entries[idx]
        }
    }
}

enum class StructureKind(
    val maxHp: Int,
    val baseScore: Int,
    val halfWidth: Float,
    val height: Float,
) {
    BARRACKS(90, 250, 32f, 34f),
    CONCRETE_BUNKER(180, 450, 34f, 30f),
    RADAR_FUEL_DEPOT(70, 350, 28f, 38f),
    LIGHT_AA_TURRET(30, 150, 20f, 24f),
    HEAVY_FLAK_BATTERY(80, 300, 24f, 28f),
}

enum class ShipKind(
    val maxHp: Int,
    val baseScore: Int,
    val halfWidth: Float,
    val deckHeight: Float,
    val turretCount: Int,
    val cruiseSpeed: Float,
) {
    PATROL_GUNBOAT(160, 400, 44f, 24f, 1, 24f),
    ESCORT_DESTROYER(220, 750, 72f, 32f, 2, 20f),
    HEAVY_CRUISER(420, 1200, 96f, 40f, 3, 16f),
    DREADNOUGHT_BATTLESHIP(440, 2000, 118f, 48f, 4, 13f),
    ENEMY_CARRIER(640, 3500, 150f, 54f, 4, 12f),
}

enum class EnemyPlaneKind(
    val maxHp: Int,
    val baseScore: Int,
    val cruiseSpeed: Float,
    val halfWidth: Float,
    val halfHeight: Float,
) {
    CRIMSON_ZERO(20, 200, 195f, 26f, 14f),
    VAL_DIVE_BOMBER(45, 350, 165f, 28f, 15f),
    KATE_TORPEDO_BOMBER(55, 500, 150f, 32f, 16f),
}

enum class ProjectileKind {
    PLAYER_MG,
    PLAYER_BOMB,
    PLAYER_ROCKET,
    PLAYER_TORPEDO,
    ENEMY_TRACER,
    ENEMY_FLAK,
    ENEMY_TORPEDO,
}

enum class LsoGuidance(val label: String) {
    NONE(""),
    ON_GLIDE("LSO: ON GLIDE"),
    TOO_FAST("LSO: TOO FAST"),
    TOO_HIGH("LSO: TOO HIGH"),
    NOSE_STEEP("LSO: LEVEL NOSE"),
}

sealed interface GameEvent {
    data object MgFired : GameEvent
    data object BombReleased : GameEvent
    data object RocketLaunched : GameEvent
    data object TorpedoDropped : GameEvent
    data object TorpedoShattered : GameEvent
    data object FlipStarted : GameEvent
    data object GearToggled : GameEvent
    data object ArrestorTrapped : GameEvent
    data object StallWarning : GameEvent
    data object OilLowAlarm : GameEvent
    data object FuelLowChirp : GameEvent
    data object FlakBurst : GameEvent
    data object PlaneHit : GameEvent
    data class ExplosionSmall(val x: Float, val y: Float) : GameEvent
    data class ExplosionLarge(val x: Float, val y: Float) : GameEvent
    data class ShipSunk(val x: Float, val y: Float) : GameEvent
    data class WaterSplash(val x: Float, val y: Float) : GameEvent
    data object CarrierKlaxon : GameEvent
    data class IslandCleared(val x: Float, val bonus: Int) : GameEvent
    data object RankPromotion : GameEvent
    data object ExtraPlane : GameEvent
    data object PlayerCrash : GameEvent
    data class BannerCue(val message: String, val isWarning: Boolean = false) : GameEvent
    data class ScorePopup(val x: Float, val y: Float, val text: String) : GameEvent
}

class SplitMix64(seed: Long) {
    var state: Long = seed
        private set

    fun nextLong(): Long {
        state += -7046029254386353131L // 0x9E3779B97F4A7C15L
        var z = state
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return z xor (z ushr 31)
    }

    fun nextFloat(): Float {
        val bits = (nextLong() ushr 40).toInt()
        return bits / 16777216f
    }

    fun range(min: Float, max: Float): Float = min + (max - min) * nextFloat()

    fun rangeInt(minInclusive: Int, maxExclusive: Int): Int {
        if (maxExclusive <= minInclusive) return minInclusive
        val span = maxExclusive - minInclusive
        return minInclusive + ((nextLong() ushr 33).toInt() % span)
    }
}

data class ControlInput(
    var pitchInput: Float = 0f,     // -1f (nose down) .. +1f (nose up)
    var throttleDelta: Float = 0f,  // -1f (brake) .. +1f (boost)
    var firingMg: Boolean = false,
    var fireOrdnancePressed: Boolean = false,
    var flipPressed: Boolean = false,
)

data class PlayerState(
    var x: Float = WorldConstants.SPAWN_DECK_X,
    var y: Float = WorldConstants.CARRIER_DECK_Y,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var speed: Float = 0f,
    var throttle: Float = 0.25f,
    var pitchDeg: Float = 0f,
    var facingDir: Int = 1, // +1 right, -1 left
    var onDeck: Boolean = true,
    var gearDown: Boolean = true,
    var isStalling: Boolean = false,
    var flipTimer: Float = 0f,
    var flipDuration: Float = 0.38f,
    var fuel: Float = 100f,
    var oilPressure: Float = 100f,
    var oilLeakRate: Float = 0f,
    var engineSeized: Boolean = false,
    var hullHp: Int = WorldConstants.PLAYER_MAX_HULL_HP,
    var mgAmmo: Int = WorldConstants.INITIAL_MG_AMMO,
    var selectedOrdnance: OrdnanceType = OrdnanceType.BOMBS,
    var ordnanceCount: Int = OrdnanceType.BOMBS.capacity,
    var mgCooldown: Float = 0f,
    var ordCooldown: Float = 0f,
    var invulnTimer: Float = 0f,
    var stallWarnTimer: Float = 0f,
    var fuelWarnTimer: Float = 0f,
    var oilWarnTimer: Float = 0f,
    var waveOffCooldown: Float = 0f,
    var towerClearanceTimer: Float = 0f,
    var inCloudCover: Boolean = false,
) {
    val isFlipping: Boolean get() = flipTimer > 0f
}

data class CarrierState(
    var hullPercent: Float = 100f,
    var attackAlertTimer: Float = 0f,
    var klaxonCooldown: Float = 0f,
) {
    val isSunk: Boolean get() = hullPercent <= 0f
}

data class StructureEntity(
    val id: Int,
    val islandId: Int,
    val kind: StructureKind,
    val x: Float,
    val y: Float,
    var hp: Int = kind.maxHp,
    var destroyed: Boolean = false,
    var fireTimer: Float = 1.2f,
    var spawnTimer: Float = 6.0f,
)

data class InfantryEntity(
    val id: Int,
    val islandId: Int,
    var x: Float,
    val minX: Float,
    val maxX: Float,
    var dir: Int = 1,
    var hp: Int = 1,
    var alive: Boolean = true,
    var surrendering: Boolean = false,
    var routTimer: Float = 0f,
    var fireTimer: Float = 2.0f,
)

data class IslandState(
    val id: Int,
    val startX: Float,
    val endX: Float,
    val groundY: Float,
    val ridgeVariant: Int,
    val structures: MutableList<StructureEntity> = mutableListOf(),
    val infantry: MutableList<InfantryEntity> = mutableListOf(),
    var cleared: Boolean = false,
) {
    val centerX: Float get() = (startX + endX) * 0.5f
}

data class ShipEntity(
    val id: Int,
    val kind: ShipKind,
    var x: Float,
    val patrolMinX: Float,
    val patrolMaxX: Float,
    var dir: Int = -1,
    var hp: Int = kind.maxHp,
    var sunk: Boolean = false,
    var fireTimer: Float = 1.6f,
    var airLaunchTimer: Float = 9.0f,
)

data class EnemyPlaneEntity(
    val id: Int,
    val kind: EnemyPlaneKind,
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var facingDir: Int = -1,
    var hp: Int = kind.maxHp,
    var alive: Boolean = true,
    var fireTimer: Float = 1.4f,
    var flipCooldown: Float = 2.2f,
    var hasDroppedTorpedo: Boolean = false,
)

data class ProjectileEntity(
    val id: Int,
    val kind: ProjectileKind,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var damage: Int,
    var life: Float,
    var maxLife: Float,
    var distanceTraveled: Float = 0f,
    var active: Boolean = true,
    var radius: Float = 6f,
)

data class MissionSpec(
    val missionIndex: Int, // 0-based; >= 7 enters Tour 2+
    val rank: NavalRank,
    val tour: Int,
    val biome: SkyBiome,
    val worldWidth: Float,
    val scoreMultiplier: Float,
    val fireRateScale: Float,
    val hasStormGusts: Boolean,
    val kateIntervalSec: Float,
    val zeroIntervalSec: Float,
    val maxActiveZeros: Int,
    val islands: List<IslandBlueprint>,
    val ships: List<ShipBlueprint>,
)

data class IslandBlueprint(
    val startX: Float,
    val endX: Float,
    val ridgeVariant: Int,
    val structures: List<Pair<StructureKind, Float>>, // kind to relative offset from startX
)

data class ShipBlueprint(
    val kind: ShipKind,
    val startX: Float,
    val patrolMinX: Float,
    val patrolMaxX: Float,
)

data class SettingsData(
    val soundEnabled: Boolean = true,
    val musicMode: MusicMode = MusicMode.ARCADE_16BIT,
    val hapticsEnabled: Boolean = true,
    val defaultFlightMode: FlightMode = FlightMode.ARCADE_ASSIST,
    val invertPitch: Boolean = true,
    val reducedMotion: Boolean = false,
)

data class PersistedProgress(
    val arcadeHighScore: Int = 0,
    val arcadeBestRank: Int = 1,
    val classicHighScore: Int = 0,
    val classicBestRank: Int = 1,
    val settings: SettingsData = SettingsData(),
) {
    fun highScoreFor(mode: FlightMode): Int =
        if (mode == FlightMode.ARCADE_ASSIST) arcadeHighScore else classicHighScore

    fun bestRankFor(mode: FlightMode): NavalRank =
        NavalRank.forMissionIndex((if (mode == FlightMode.ARCADE_ASSIST) arcadeBestRank else classicBestRank) - 1)
}

data class MissionClearSummary(
    val completedRank: NavalRank,
    val nextRank: NavalRank,
    val tour: Int,
    val rankBonus: Int,
    val livesBonus: Int,
    val carrierBonus: Int,
    val totalBonus: Int,
    val grantedExtraLife: Boolean,
)

data class DeckRefuelSummary(
    val fuelBeforePercent: Int,
    val oilBeforePercent: Int,
    val hullBeforeHp: Int,
    val mgBeforeAmmo: Int,
)

data class HudSnapshot(
    var phase: GamePhase = GamePhase.INTRO,
    var flightMode: FlightMode = FlightMode.ARCADE_ASSIST,
    var rank: NavalRank = NavalRank.MIDSHIPMAN,
    var tour: Int = 1,
    var score: Int = 0,
    var highScore: Int = 0,
    var lives: Int = WorldConstants.INITIAL_LIVES,
    var fuelPercent: Int = 100,
    var oilPercent: Int = 100,
    var hullHp: Int = WorldConstants.PLAYER_MAX_HULL_HP,
    var carrierHullPercent: Int = 100,
    var mgAmmo: Int = WorldConstants.INITIAL_MG_AMMO,
    var selectedOrdnance: OrdnanceType = OrdnanceType.BOMBS,
    var ordnanceCount: Int = OrdnanceType.BOMBS.capacity,
    var speed: Int = 0,
    var throttlePercent: Int = 25,
    var gearDown: Boolean = true,
    var onDeck: Boolean = true,
    var isStalling: Boolean = false,
    var engineSeized: Boolean = false,
    var inCloudCover: Boolean = false,
    var lowFuelAlert: Boolean = false,
    var carrierReturnDir: Int = 0, // -1 carrier left of screen, +1 right, 0 on-screen or on deck
    var lsoGuidance: LsoGuidance = LsoGuidance.NONE,
    var carrierUnderAttack: Boolean = false,
    var incomingThreatDir: Int = 0, // +1 right of camera, -1 left, 0 none
    var islandsRemaining: Int = 0,
    var bunkersRemaining: Int = 0,
    var shipsRemaining: Int = 0,
    var lastTrapSummary: DeckRefuelSummary? = null,
    var missionClearSummary: MissionClearSummary? = null,
    var isNewBest: Boolean = false,
)
