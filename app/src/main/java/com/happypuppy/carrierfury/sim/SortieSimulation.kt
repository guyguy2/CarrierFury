package com.happypuppy.carrierfury.sim

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Core 60 Hz sortie simulation: state machine, world collisions, island neutralization,
 * naval combat, carrier defense, promotions, and scoring. Zero android/gdx imports.
 */
class SortieSimulation(
    seed: Long = 19430604L,
    initialProgress: PersistedProgress = PersistedProgress(),
) {
    private val baseSeed = seed
    var rng = SplitMix64(seed)
        private set

    var phase: GamePhase = GamePhase.INTRO
    var flightMode: FlightMode = initialProgress.settings.defaultFlightMode
    var progress: PersistedProgress = initialProgress

    var missionIndex: Int = 0
    var mission: MissionSpec = MissionCatalog.buildMission(0)
        private set

    var score: Int = 0
    var lives: Int = WorldConstants.INITIAL_LIVES
    var isNewBest: Boolean = false
    var nextExtraLifeScore: Int = WorldConstants.EXTRA_PLANE_FIRST_SCORE
    var lastTrapSummary: DeckRefuelSummary? = null
    var lastMissionClear: MissionClearSummary? = null

    val player = PlayerState()
    val carrier = CarrierState()
    val islands = mutableListOf<IslandState>()
    val ships = mutableListOf<ShipEntity>()
    val enemyPlanes = mutableListOf<EnemyPlaneEntity>()
    val projectiles = mutableListOf<ProjectileEntity>()
    val events = mutableListOf<GameEvent>()

    var lsoGuidance: LsoGuidance = LsoGuidance.NONE
        private set

    private var entityIdCounter = 1
    private var gustTime = 0f
    private var zeroSpawnTimer = 10f
    private var kateSpawnTimer = 28f

    init {
        loadMission(0, flightMode, resetCampaign = true, targetPhase = GamePhase.INTRO)
    }

    private fun nextId(): Int = entityIdCounter++

    fun completeIntro() {
        if (phase == GamePhase.INTRO) {
            phase = GamePhase.READY
        }
    }

    fun selectFlightMode(mode: FlightMode) {
        flightMode = mode
    }

    fun startNewCampaign(mode: FlightMode, startMissionIndex: Int = 0) {
        flightMode = mode
        score = 0
        lives = WorldConstants.INITIAL_LIVES
        isNewBest = false
        nextExtraLifeScore = WorldConstants.EXTRA_PLANE_FIRST_SCORE
        lastTrapSummary = null
        lastMissionClear = null
        loadMission(startMissionIndex, mode, resetCampaign = true, targetPhase = GamePhase.HANGAR)
    }

    fun restartCurrentCampaign() {
        startNewCampaign(flightMode, 0)
    }

    fun returnToReady() {
        phase = GamePhase.READY
    }

    fun pauseGame() {
        if (phase == GamePhase.PLAYING) {
            phase = GamePhase.PAUSED
        }
    }

    fun resumeGame() {
        if (phase == GamePhase.PAUSED) {
            phase = GamePhase.PLAYING
        }
    }

    fun launchFromHangar(ordnance: OrdnanceType) {
        lastTrapSummary = null
        CarrierDeckSystem.refillInHangar(player, ordnance)
        phase = GamePhase.PLAYING
    }

    fun advanceToNextMission() {
        loadMission(missionIndex + 1, flightMode, resetCampaign = false, targetPhase = GamePhase.HANGAR)
    }

    fun loadMission(
        index: Int,
        mode: FlightMode,
        resetCampaign: Boolean,
        targetPhase: GamePhase = GamePhase.HANGAR,
    ) {
        missionIndex = index.coerceAtLeast(0)
        flightMode = mode
        mission = MissionCatalog.buildMission(missionIndex)
        rng = SplitMix64(baseSeed + missionIndex * 7919L + if (mode == FlightMode.CLASSIC_AMIGA) 131L else 0L)
        entityIdCounter = 1
        gustTime = 0f
        zeroSpawnTimer = (mission.zeroIntervalSec * 0.65f).coerceAtLeast(6f)
        kateSpawnTimer = mission.kateIntervalSec

        if (resetCampaign) {
            carrier.hullPercent = 100f
        } else {
            // Partial hull patch between sorties
            carrier.hullPercent = (carrier.hullPercent + 20f).coerceAtMost(100f)
        }
        carrier.attackAlertTimer = 0f
        carrier.klaxonCooldown = 0f

        islands.clear()
        ships.clear()
        enemyPlanes.clear()
        projectiles.clear()
        events.clear()
        lsoGuidance = LsoGuidance.NONE
        lastTrapSummary = null
        lastMissionClear = null

        mission.islands.forEachIndexed { idx, bp ->
            val groundY = WorldConstants.CARRIER_DECK_Y - 12f // 80f beach elevation
            val island = IslandState(
                id = idx + 1,
                startX = bp.startX,
                endX = bp.endX,
                groundY = groundY,
                ridgeVariant = bp.ridgeVariant,
            )
            bp.structures.forEach { (kind, offset) ->
                island.structures += StructureEntity(
                    id = nextId(),
                    islandId = island.id,
                    kind = kind,
                    x = bp.startX + offset,
                    y = groundY,
                    fireTimer = rng.range(1.0f, 2.2f),
                    spawnTimer = rng.range(2.0f, 5.0f),
                )
            }
            // Start each island with 1 patrolling infantry defender
            island.infantry += InfantryEntity(
                id = nextId(),
                islandId = island.id,
                x = (bp.startX + bp.endX) * 0.5f,
                minX = bp.startX + 40f,
                maxX = bp.endX - 40f,
                dir = if (idx % 2 == 0) 1 else -1,
            )
            islands += island
        }

        mission.ships.forEach { sb ->
            ships += ShipEntity(
                id = nextId(),
                kind = sb.kind,
                x = sb.startX,
                patrolMinX = sb.patrolMinX,
                patrolMaxX = sb.patrolMaxX,
                dir = -1,
                fireTimer = rng.range(1.1f, 2.0f),
            )
        }

        // Initial air defender for Rank 2+
        if (missionIndex >= 1) {
            val firstIslandX = islands.firstOrNull()?.centerX ?: (mission.worldWidth * 0.5f)
            enemyPlanes += EnemyPlaneEntity(
                id = nextId(),
                kind = if (missionIndex >= 3) EnemyPlaneKind.VAL_DIVE_BOMBER else EnemyPlaneKind.CRIMSON_ZERO,
                x = firstIslandX,
                y = 265f,
                facingDir = -1,
            )
        }

        CarrierDeckSystem.refillInHangar(player, player.selectedOrdnance)
        phase = targetPhase
    }

    fun stepFixed(dt: Float, input: ControlInput, invertPitch: Boolean) {
        if (phase != GamePhase.PLAYING) return

        gustTime += dt
        if (carrier.attackAlertTimer > 0f) carrier.attackAlertTimer = (carrier.attackAlertTimer - dt).coerceAtLeast(0f)
        if (carrier.klaxonCooldown > 0f) carrier.klaxonCooldown = (carrier.klaxonCooldown - dt).coerceAtLeast(0f)

        // 1. Flight physics & gear/LSO
        FlightPhysics.stepFlight(
            player = player,
            input = input,
            mode = flightMode,
            invertPitch = invertPitch,
            hasStormGusts = mission.hasStormGusts,
            gustTime = gustTime,
            worldWidth = mission.worldWidth,
            dt = dt,
            events = events,
        )

        lsoGuidance = CarrierDeckSystem.updateAutoGearAndLso(
            player = player,
            mode = flightMode,
            events = events,
        )

        // 2. Fuel & oil pressure
        DamageAndResources.stepResources(player, flightMode, dt, events, mission.worldWidth)

        // 3. Carrier deck interaction (landing trap, wave-off, or tower/hard crash)
        val preTrapFuel = player.fuel.toInt().coerceIn(0, 100)
        val preTrapOil = player.oilPressure.toInt().coerceIn(0, 100)
        val preTrapHull = player.hullHp
        val preTrapMg = player.mgAmmo
        when (CarrierDeckSystem.checkDeckInteraction(player, flightMode, events)) {
            CarrierDeckSystem.DeckOutcome.TRAPPED -> {
                lastTrapSummary = DeckRefuelSummary(
                    fuelBeforePercent = preTrapFuel,
                    oilBeforePercent = preTrapOil,
                    hullBeforeHp = preTrapHull,
                    mgBeforeAmmo = preTrapMg,
                )
                if (checkMissionCleared()) {
                    completeMission()
                } else {
                    phase = GamePhase.HANGAR
                }
                return
            }
            CarrierDeckSystem.DeckOutcome.CRASHED -> {
                handlePlayerLostLife()
                return
            }
            CarrierDeckSystem.DeckOutcome.WAVE_OFF,
            CarrierDeckSystem.DeckOutcome.NONE -> Unit
        }

        // 4. Sea crash check
        if (!player.onDeck && player.y <= WorldConstants.SEA_Y + 4f) {
            events += GameEvent.WaterSplash(player.x, WorldConstants.SEA_Y)
            events += GameEvent.PlayerCrash
            events += GameEvent.BannerCue("DITCHED AT SEA!", isWarning = true)
            handlePlayerLostLife()
            return
        }

        // 5. Player weapons
        OrdnanceSystem.fireWeapons(player, input, projectiles, ::nextId, events, dt)

        // 6. Dynamic air raid & interceptor spawning
        stepSpawners(dt)

        // 7. Enemy AI (islands, ships, planes)
        EnemyAndFleetAi.stepIslands(
            islands = islands,
            player = player,
            fireRateScale = mission.fireRateScale,
            rng = rng,
            projectiles = projectiles,
            nextId = ::nextId,
            events = events,
            scoreCallback = ::addScore,
            dt = dt,
        )

        EnemyAndFleetAi.stepShips(
            ships = ships,
            enemyPlanes = enemyPlanes,
            player = player,
            fireRateScale = mission.fireRateScale,
            rng = rng,
            projectiles = projectiles,
            nextId = ::nextId,
            events = events,
            dt = dt,
        )

        EnemyAndFleetAi.stepEnemyPlanes(
            planes = enemyPlanes,
            player = player,
            carrier = carrier,
            worldWidth = mission.worldWidth,
            fireRateScale = mission.fireRateScale,
            rng = rng,
            projectiles = projectiles,
            nextId = ::nextId,
            events = events,
            dt = dt,
        )

        // 8. Projectiles & collisions
        stepProjectiles(dt)

        if (carrier.isSunk) {
            recordBestProgress()
            phase = GamePhase.GAME_OVER
            return
        }

        if (player.hullHp <= 0) {
            events += GameEvent.ExplosionLarge(player.x, player.y)
            events += GameEvent.PlayerCrash
            handlePlayerLostLife()
            return
        }

        // 9. Mission clear check (also awards completion immediately if airborne & all targets cleared)
        if (checkMissionCleared()) {
            completeMission()
        }
    }

    private fun stepSpawners(dt: Float) {
        val activeFighters = enemyPlanes.count { it.alive && it.kind != EnemyPlaneKind.KATE_TORPEDO_BOMBER }
        if (activeFighters < mission.maxActiveZeros) {
            zeroSpawnTimer -= dt
            if (zeroSpawnTimer <= 0f) {
                zeroSpawnTimer = mission.zeroIntervalSec
                val kind = if (missionIndex >= 3 && rng.nextFloat() < 0.35f) {
                    EnemyPlaneKind.VAL_DIVE_BOMBER
                } else {
                    EnemyPlaneKind.CRIMSON_ZERO
                }
                enemyPlanes += EnemyPlaneEntity(
                    id = nextId(),
                    kind = kind,
                    x = mission.worldWidth - 60f,
                    y = rng.range(180f, 360f),
                    facingDir = -1,
                )
            }
        }

        if (mission.kateIntervalSec < 900f) {
            kateSpawnTimer -= dt
            if (kateSpawnTimer <= 0f) {
                kateSpawnTimer = mission.kateIntervalSec
                val hasActiveKate = enemyPlanes.any { it.alive && it.kind == EnemyPlaneKind.KATE_TORPEDO_BOMBER }
                if (!hasActiveKate) {
                    enemyPlanes += EnemyPlaneEntity(
                        id = nextId(),
                        kind = EnemyPlaneKind.KATE_TORPEDO_BOMBER,
                        x = mission.worldWidth - 50f,
                        y = 195f,
                        facingDir = -1,
                    )
                }
            }
        }
    }

    private fun stepProjectiles(dt: Float) {
        for (p in projectiles) {
            if (!p.active) continue
            p.life += dt
            if (p.life >= p.maxLife) {
                if (p.kind == ProjectileKind.ENEMY_FLAK) {
                    checkFlakAirburst(p)
                }
                p.active = false
                continue
            }

            if (p.kind == ProjectileKind.PLAYER_BOMB) {
                p.vy -= OrdnanceSystem.BOMB_GRAVITY * dt
            } else if (p.kind == ProjectileKind.PLAYER_TORPEDO && p.damage > 0) {
                if (p.y > WorldConstants.SEA_Y + 2f) {
                    p.vy -= 220f * dt
                } else {
                    p.y = WorldConstants.SEA_Y + 2f
                    p.vy = 0f
                }
            }

            val prevX = p.x
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.distanceTraveled += abs(p.x - prevX)

            if (p.x < 0f || p.x > mission.worldWidth + 80f || p.y > WorldConstants.VIRTUAL_H) {
                p.active = false
                continue
            }

            when (p.kind) {
                ProjectileKind.PLAYER_MG,
                ProjectileKind.PLAYER_ROCKET -> handlePlayerDirectShot(p)

                ProjectileKind.PLAYER_BOMB -> handleBomb(p)

                ProjectileKind.PLAYER_TORPEDO -> handlePlayerTorpedo(p)

                ProjectileKind.ENEMY_TRACER -> handleEnemyTracer(p)

                ProjectileKind.ENEMY_FLAK -> {
                    val distToPlayer = hypot(p.x - player.x, p.y - player.y)
                    if (distToPlayer <= 24f && !player.onDeck) {
                        checkFlakAirburst(p)
                        p.active = false
                    }
                }

                ProjectileKind.ENEMY_TORPEDO -> handleEnemyTorpedo(p)
            }
        }

        // Prune inactive projectiles without shrinking backing list excessively
        projectiles.removeAll { !it.active }
        enemyPlanes.removeAll { !it.alive }
    }

    private fun handlePlayerDirectShot(p: ProjectileEntity) {
        // 1. Enemy planes
        for (ep in enemyPlanes) {
            if (!ep.alive) continue
            if (abs(p.x - ep.x) <= ep.kind.halfWidth + p.radius &&
                abs(p.y - ep.y) <= ep.kind.halfHeight + p.radius
            ) {
                ep.hp -= p.damage
                p.active = false
                if (ep.hp <= 0) {
                    destroyEnemyPlane(ep)
                } else {
                    events += GameEvent.ExplosionSmall(p.x, p.y)
                }
                return
            }
        }

        // 2. Intercept enemy torpedoes in water
        if (p.kind == ProjectileKind.PLAYER_MG) {
            for (other in projectiles) {
                if (!other.active || other.kind != ProjectileKind.ENEMY_TORPEDO) continue
                if (abs(p.x - other.x) <= 18f && abs(p.y - other.y) <= 16f) {
                    other.active = false
                    p.active = false
                    addScore(250)
                    events += GameEvent.ExplosionSmall(other.x, WorldConstants.SEA_Y + 6f)
                    events += GameEvent.ScorePopup(other.x, WorldConstants.SEA_Y + 26f, "+250 TORP INTERCEPT")
                    return
                }
            }
        }

        // 3. Island structures & infantry
        for (island in islands) {
            if (p.x !in (island.startX - 20f)..(island.endX + 20f)) continue
            for (struct in island.structures) {
                if (struct.destroyed) continue
                if (abs(p.x - struct.x) <= struct.kind.halfWidth + p.radius &&
                    p.y in struct.y..(struct.y + struct.kind.height + p.radius)
                ) {
                    val dmg = OrdnanceSystem.effectiveStructureDamage(struct.kind, p.kind, p.damage)
                    damageStructure(island, struct, dmg)
                    p.active = false
                    return
                }
            }
            for (inf in island.infantry) {
                if (!inf.alive || inf.surrendering) continue
                if (abs(p.x - inf.x) <= 14f && p.y in island.groundY..(island.groundY + 22f)) {
                    inf.alive = false
                    addScore(50)
                    events += GameEvent.ScorePopup(inf.x, island.groundY + 26f, "+50")
                    p.active = false
                    return
                }
            }
            if (p.y <= island.groundY) {
                p.active = false
                return
            }
        }

        // 4. Enemy ships
        for (ship in ships) {
            if (ship.sunk) continue
            if (abs(p.x - ship.x) <= ship.kind.halfWidth + p.radius &&
                p.y in WorldConstants.SEA_Y..(WorldConstants.SEA_Y + ship.kind.deckHeight + p.radius)
            ) {
                damageShip(ship, p.damage)
                p.active = false
                return
            }
        }

        // Sea impact
        if (p.y <= WorldConstants.SEA_Y) {
            events += GameEvent.WaterSplash(p.x, WorldConstants.SEA_Y)
            p.active = false
        }
    }

    private fun handleBomb(p: ProjectileEntity) {
        // Direct hit on enemy torpedo or ship deck or island ground
        for (ship in ships) {
            if (ship.sunk) continue
            if (abs(p.x - ship.x) <= ship.kind.halfWidth &&
                p.y <= WorldConstants.SEA_Y + ship.kind.deckHeight
            ) {
                detonateBomb(p.x, p.y)
                p.active = false
                return
            }
        }

        for (island in islands) {
            if (p.x in island.startX..island.endX && p.y <= island.groundY + 12f) {
                detonateBomb(p.x, island.groundY + 6f)
                p.active = false
                return
            }
        }

        if (p.y <= WorldConstants.SEA_Y) {
            detonateBomb(p.x, WorldConstants.SEA_Y)
            events += GameEvent.WaterSplash(p.x, WorldConstants.SEA_Y)
            p.active = false
        }
    }

    private fun detonateBomb(bx: Float, by: Float) {
        events += GameEvent.ExplosionLarge(bx, by)
        for (island in islands) {
            for (struct in island.structures) {
                if (struct.destroyed) continue
                if (abs(struct.x - bx) <= OrdnanceSystem.BOMB_SPLASH_RADIUS + struct.kind.halfWidth * 0.5f &&
                    abs(struct.y - by) <= OrdnanceSystem.BOMB_SPLASH_RADIUS + 20f
                ) {
                    damageStructure(island, struct, OrdnanceSystem.BOMB_DAMAGE)
                }
            }
            for (inf in island.infantry) {
                if (inf.alive && !inf.surrendering && abs(inf.x - bx) <= OrdnanceSystem.BOMB_SPLASH_RADIUS) {
                    inf.alive = false
                    addScore(50)
                }
            }
        }
        for (ship in ships) {
            if (!ship.sunk && abs(ship.x - bx) <= ship.kind.halfWidth + OrdnanceSystem.BOMB_SPLASH_RADIUS * 0.6f &&
                by <= WorldConstants.SEA_Y + ship.kind.deckHeight + 35f
            ) {
                damageShip(ship, OrdnanceSystem.BOMB_DAMAGE)
            }
        }
        for (other in projectiles) {
            if (other.active && other.kind == ProjectileKind.ENEMY_TORPEDO &&
                abs(other.x - bx) <= OrdnanceSystem.BOMB_SPLASH_RADIUS &&
                abs(other.y - by) <= OrdnanceSystem.BOMB_SPLASH_RADIUS
            ) {
                other.active = false
                addScore(250)
            }
        }
    }

    private fun handlePlayerTorpedo(p: ProjectileEntity) {
        if (p.damage <= 0) {
            // Dropped too high or steep -> shatters on ocean impact
            if (p.y <= WorldConstants.SEA_Y + 2f) {
                p.active = false
                events += GameEvent.WaterSplash(p.x, WorldConstants.SEA_Y)
                events += GameEvent.TorpedoShattered
                events += GameEvent.BannerCue("TOO HIGH - TORPEDO BROKE!", isWarning = true)
            }
            return
        }

        // Valid torpedo hitting an island shoreline breaks harmlessly
        for (island in islands) {
            if (p.x in island.startX..island.endX && p.y <= island.groundY) {
                p.active = false
                events += GameEvent.ExplosionSmall(p.x, WorldConstants.SEA_Y)
                return
            }
        }

        // Range limit
        if (p.distanceTraveled >= OrdnanceSystem.TORPEDO_MAX_RANGE) {
            p.active = false
            return
        }

        // Waterline ship impact
        for (ship in ships) {
            if (ship.sunk) continue
            if (abs(p.x - ship.x) <= ship.kind.halfWidth && p.y <= WorldConstants.SEA_Y + 18f) {
                damageShip(ship, p.damage)
                p.active = false
                return
            }
        }
    }

    private fun handleEnemyTracer(p: ProjectileEntity) {
        if (player.onDeck) return
        if (abs(p.x - player.x) <= 22f && abs(p.y - player.y) <= 13f) {
            p.active = false
            DamageAndResources.applyPlayerHit(player, flightMode, events)
        }
    }

    private fun checkFlakAirburst(p: ProjectileEntity) {
        events += GameEvent.ExplosionSmall(p.x, p.y)
        if (!player.onDeck && hypot(p.x - player.x, p.y - player.y) <= 28f) {
            DamageAndResources.applyPlayerHit(player, flightMode, events)
        }
    }

    private fun handleEnemyTorpedo(p: ProjectileEntity) {
        if (p.x <= WorldConstants.CARRIER_HULL_MAX_X && p.x >= WorldConstants.CARRIER_HULL_MIN_X) {
            p.active = false
            DamageAndResources.applyCarrierTorpedoHit(carrier, p.x, events)
        }
    }

    private fun damageStructure(island: IslandState, struct: StructureEntity, dmg: Int) {
        if (struct.destroyed) return
        struct.hp -= dmg
        events += GameEvent.ExplosionSmall(struct.x, struct.y + 14f)
        if (struct.hp <= 0) {
            struct.destroyed = true
            addScore(struct.kind.baseScore)
            events += GameEvent.ExplosionLarge(struct.x, struct.y + 16f)
            events += GameEvent.ScorePopup(struct.x, struct.y + 42f, "+${scaledScore(struct.kind.baseScore)}")

            if (struct.kind == StructureKind.BARRACKS) {
                // Scattering defenders on barracks collapse
                if (island.infantry.count { it.alive } < EnemyAndFleetAi.MAX_INFANTRY_PER_ISLAND) {
                    island.infantry += InfantryEntity(
                        id = nextId(),
                        islandId = island.id,
                        x = struct.x + 12f,
                        minX = island.startX + 40f,
                        maxX = island.endX - 40f,
                        dir = 1,
                    )
                }
            } else if (struct.kind == StructureKind.RADAR_FUEL_DEPOT) {
                // Secondary chain explosion damages adjacent structures
                for (other in island.structures) {
                    if (!other.destroyed && other.id != struct.id &&
                        abs(other.x - struct.x) <= OrdnanceSystem.DEPOT_CHAIN_RADIUS
                    ) {
                        damageStructure(island, other, OrdnanceSystem.DEPOT_CHAIN_DAMAGE)
                    }
                }
            }
        }
    }

    private fun damageShip(ship: ShipEntity, dmg: Int) {
        if (ship.sunk) return
        ship.hp -= dmg
        events += GameEvent.ExplosionSmall(ship.x, WorldConstants.SEA_Y + ship.kind.deckHeight * 0.7f)
        if (ship.hp <= 0) {
            ship.sunk = true
            addScore(ship.kind.baseScore)
            events += GameEvent.ShipSunk(ship.x, WorldConstants.SEA_Y)
            events += GameEvent.ScorePopup(ship.x, WorldConstants.SEA_Y + 60f, "+${scaledScore(ship.kind.baseScore)}")
        }
    }

    private fun destroyEnemyPlane(ep: EnemyPlaneEntity) {
        ep.alive = false
        addScore(ep.kind.baseScore)
        events += GameEvent.ExplosionLarge(ep.x, ep.y)
        events += GameEvent.ScorePopup(ep.x, ep.y + 24f, "+${scaledScore(ep.kind.baseScore)}")
    }

    private fun scaledScore(base: Int): Int =
        (base * mission.scoreMultiplier).toInt()

    private fun addScore(basePoints: Int) {
        val pts = scaledScore(basePoints)
        score += pts
        while (score >= nextExtraLifeScore) {
            nextExtraLifeScore += WorldConstants.EXTRA_PLANE_STEP_SCORE
            if (lives < WorldConstants.MAX_LIVES) {
                lives += 1
                events += GameEvent.ExtraPlane
                events += GameEvent.BannerCue("EXTRA HELLHAWK AWARDED!", isWarning = false)
            }
        }
        val currentHigh = progress.highScoreFor(flightMode)
        if (score > currentHigh) {
            isNewBest = true
        }
    }

    private fun handlePlayerLostLife() {
        lives = (lives - 1).coerceAtLeast(0)
        if (lives <= 0) {
            recordBestProgress()
            phase = GamePhase.GAME_OVER
        } else {
            lastTrapSummary = null
            CarrierDeckSystem.refillInHangar(player, player.selectedOrdnance)
            phase = GamePhase.HANGAR
        }
    }

    fun checkMissionCleared(): Boolean =
        islands.all { it.cleared } && ships.all { it.sunk }

    private fun completeMission() {
        val rankNum = mission.rank.rankIndex
        val rankBonus = 1500 * rankNum
        val livesBonus = 500 * lives
        val carrierBonus = carrier.hullPercent.toInt() * 20
        val totalBonus = rankBonus + livesBonus + carrierBonus
        score += totalBonus
        while (score >= nextExtraLifeScore) {
            nextExtraLifeScore += WorldConstants.EXTRA_PLANE_STEP_SCORE
            if (lives < WorldConstants.MAX_LIVES) lives += 1
        }
        val grantedLife = lives < WorldConstants.MAX_LIVES
        if (grantedLife) lives += 1

        val nextRank = NavalRank.forMissionIndex(missionIndex + 1)
        lastMissionClear = MissionClearSummary(
            completedRank = mission.rank,
            nextRank = nextRank,
            tour = mission.tour,
            rankBonus = rankBonus,
            livesBonus = livesBonus,
            carrierBonus = carrierBonus,
            totalBonus = totalBonus,
            grantedExtraLife = grantedLife,
        )
        recordBestProgress(completedMissionNumber = missionIndex + 1)
        events += GameEvent.RankPromotion
        phase = GamePhase.MISSION_COMPLETE
    }

    private fun recordBestProgress(completedMissionNumber: Int = missionIndex + 1) {
        val prevHigh = progress.highScoreFor(flightMode)
        if (score > prevHigh) isNewBest = true
        progress = if (flightMode == FlightMode.ARCADE_ASSIST) {
            progress.copy(
                arcadeHighScore = maxOf(progress.arcadeHighScore, score),
                arcadeBestRank = maxOf(progress.arcadeBestRank, completedMissionNumber.coerceAtMost(7)),
            )
        } else {
            progress.copy(
                classicHighScore = maxOf(progress.classicHighScore, score),
                classicBestRank = maxOf(progress.classicBestRank, completedMissionNumber.coerceAtMost(7)),
            )
        }
    }

    fun buildHudSnapshot(camCenterX: Float, halfViewportW: Float): HudSnapshot =
        HudSnapshot().also { updateHudSnapshot(it, camCenterX, halfViewportW) }

    /**
     * Updates [out] in place with zero heap allocations and returns true if any field changed.
     */
    fun updateHudSnapshot(out: HudSnapshot, camCenterX: Float, halfViewportW: Float): Boolean {
        val threatX = findNearestCarrierThreatXOrNaN()
        val hasThreat = !threatX.isNaN()
        val threatDir = when {
            !hasThreat -> 0
            threatX > camCenterX + halfViewportW * 0.75f -> 1
            threatX < camCenterX - halfViewportW * 0.75f -> -1
            else -> 0
        }
        val camLeftX = camCenterX - halfViewportW
        val camRightX = camCenterX + halfViewportW
        val carrierReturnDir = when {
            player.onDeck -> 0
            WorldConstants.CARRIER_HULL_MAX_X < camLeftX -> -1
            WorldConstants.CARRIER_HULL_MIN_X > camRightX -> 1
            else -> 0
        }
        val lowFuelAlert = !player.onDeck && player.fuel <= DamageAndResources.LOW_FUEL_WARN_THRESHOLD

        var islandsRemaining = 0
        var bunkersLeft = 0
        for (i in 0 until islands.size) {
            val isl = islands[i]
            if (!isl.cleared) islandsRemaining++
            val structs = isl.structures
            for (j in 0 until structs.size) {
                val st = structs[j]
                if (!st.destroyed && st.kind == StructureKind.CONCRETE_BUNKER) bunkersLeft++
            }
        }
        var shipsRemaining = 0
        for (i in 0 until ships.size) {
            if (!ships[i].sunk) shipsRemaining++
        }

        val nextRank = mission.rank
        val nextTour = mission.tour
        val nextHighScore = maxOf(score, progress.highScoreFor(flightMode))
        val nextFuel = player.fuel.toInt().coerceIn(0, 100)
        val nextOil = player.oilPressure.toInt().coerceIn(0, 100)
        val nextHull = player.hullHp
        val nextCarrierHull = carrier.hullPercent.toInt().coerceIn(0, 100)
        val nextMgAmmo = player.mgAmmo
        val nextOrd = player.selectedOrdnance
        val nextOrdCount = player.ordnanceCount
        val nextSpeed = player.speed.toInt()
        val nextThrottle = (player.throttle * 100f).toInt().coerceIn(0, 100)
        val nextGear = player.gearDown
        val nextOnDeck = player.onDeck
        val nextStalling = player.isStalling
        val nextSeized = player.engineSeized
        val nextCloud = player.inCloudCover
        val nextUnderAttack = hasThreat || carrier.attackAlertTimer > 0f

        val changed = out.phase != phase ||
            out.flightMode != flightMode ||
            out.rank != nextRank ||
            out.tour != nextTour ||
            out.score != score ||
            out.highScore != nextHighScore ||
            out.lives != lives ||
            out.fuelPercent != nextFuel ||
            out.oilPercent != nextOil ||
            out.hullHp != nextHull ||
            out.carrierHullPercent != nextCarrierHull ||
            out.mgAmmo != nextMgAmmo ||
            out.selectedOrdnance != nextOrd ||
            out.ordnanceCount != nextOrdCount ||
            out.speed != nextSpeed ||
            out.throttlePercent != nextThrottle ||
            out.gearDown != nextGear ||
            out.onDeck != nextOnDeck ||
            out.isStalling != nextStalling ||
            out.engineSeized != nextSeized ||
            out.inCloudCover != nextCloud ||
            out.lowFuelAlert != lowFuelAlert ||
            out.carrierReturnDir != carrierReturnDir ||
            out.lsoGuidance != lsoGuidance ||
            out.carrierUnderAttack != nextUnderAttack ||
            out.incomingThreatDir != threatDir ||
            out.islandsRemaining != islandsRemaining ||
            out.bunkersRemaining != bunkersLeft ||
            out.shipsRemaining != shipsRemaining ||
            out.lastTrapSummary !== lastTrapSummary ||
            out.missionClearSummary !== lastMissionClear ||
            out.isNewBest != isNewBest

        if (changed) {
            out.phase = phase
            out.flightMode = flightMode
            out.rank = nextRank
            out.tour = nextTour
            out.score = score
            out.highScore = nextHighScore
            out.lives = lives
            out.fuelPercent = nextFuel
            out.oilPercent = nextOil
            out.hullHp = nextHull
            out.carrierHullPercent = nextCarrierHull
            out.mgAmmo = nextMgAmmo
            out.selectedOrdnance = nextOrd
            out.ordnanceCount = nextOrdCount
            out.speed = nextSpeed
            out.throttlePercent = nextThrottle
            out.gearDown = nextGear
            out.onDeck = nextOnDeck
            out.isStalling = nextStalling
            out.engineSeized = nextSeized
            out.inCloudCover = nextCloud
            out.lowFuelAlert = lowFuelAlert
            out.carrierReturnDir = carrierReturnDir
            out.lsoGuidance = lsoGuidance
            out.carrierUnderAttack = nextUnderAttack
            out.incomingThreatDir = threatDir
            out.islandsRemaining = islandsRemaining
            out.bunkersRemaining = bunkersLeft
            out.shipsRemaining = shipsRemaining
            out.lastTrapSummary = lastTrapSummary
            out.missionClearSummary = lastMissionClear
            out.isNewBest = isNewBest
        }
        return changed
    }

    private fun findNearestCarrierThreatXOrNaN(): Float {
        var nearest = Float.NaN
        for (i in 0 until projectiles.size) {
            val p = projectiles[i]
            if (p.active && p.kind == ProjectileKind.ENEMY_TORPEDO) {
                if (nearest.isNaN() || p.x < nearest) nearest = p.x
            }
        }
        for (i in 0 until enemyPlanes.size) {
            val ep = enemyPlanes[i]
            if (ep.alive && ep.kind == EnemyPlaneKind.KATE_TORPEDO_BOMBER && !ep.hasDroppedTorpedo) {
                if (nearest.isNaN() || ep.x < nearest) nearest = ep.x
            }
        }
        return nearest
    }

    private fun hypot(dx: Float, dy: Float): Float = sqrt(dx * dx + dy * dy)
}
