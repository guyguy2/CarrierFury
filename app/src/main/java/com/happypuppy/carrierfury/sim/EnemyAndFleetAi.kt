package com.happypuppy.carrierfury.sim

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Enemy island defenses, E10+ white-flag garrison rout, naval fleet patrol/AA,
 * Crimson Zero dogfighting, Val bombers, and Kate Torpedo Bomber carrier raids.
 */
object EnemyAndFleetAi {
    const val KATE_DROP_X = WorldConstants.CARRIER_HULL_MAX_X + 950f // ~1520 u
    const val ENEMY_TORPEDO_SPEED = 175f
    const val ISLAND_CLEARED_BONUS = 1500
    const val MAX_INFANTRY_PER_ISLAND = 3

    fun stepIslands(
        islands: MutableList<IslandState>,
        player: PlayerState,
        fireRateScale: Float,
        rng: SplitMix64,
        projectiles: MutableList<ProjectileEntity>,
        nextId: () -> Int,
        events: MutableList<GameEvent>,
        scoreCallback: (Int) -> Unit,
        dt: Float,
    ) {
        val accuracyFactor = if (player.inCloudCover) 2.0f else 1.0f // cloud halves AA precision

        for (island in islands) {
            var anyStructureAlive = false

            for (struct in island.structures) {
                if (struct.destroyed) continue
                anyStructureAlive = true

                // Barracks spawns garrison infantry up to cap
                if (struct.kind == StructureKind.BARRACKS) {
                    struct.spawnTimer -= dt
                    if (struct.spawnTimer <= 0f) {
                        struct.spawnTimer = 8.5f
                        val aliveTroops = island.infantry.count { it.alive && !it.surrendering }
                        if (aliveTroops < MAX_INFANTRY_PER_ISLAND) {
                            island.infantry += InfantryEntity(
                                id = nextId(),
                                islandId = island.id,
                                x = struct.x,
                                minX = island.startX + 40f,
                                maxX = island.endX - 40f,
                                dir = if (rng.nextFloat() < 0.5f) 1 else -1,
                            )
                        }
                    }
                    continue
                }

                if (struct.kind == StructureKind.RADAR_FUEL_DEPOT ||
                    struct.kind == StructureKind.CONCRETE_BUNKER && false
                ) {
                    continue
                }

                val canFire = struct.kind == StructureKind.LIGHT_AA_TURRET ||
                    struct.kind == StructureKind.HEAVY_FLAK_BATTERY ||
                    struct.kind == StructureKind.CONCRETE_BUNKER

                if (!canFire || player.onDeck) continue

                struct.fireTimer -= dt * fireRateScale
                val dist = abs(player.x - struct.x)
                if (struct.fireTimer <= 0f && dist <= 720f && player.y > WorldConstants.CARRIER_DECK_Y) {
                    struct.fireTimer = when (struct.kind) {
                        StructureKind.LIGHT_AA_TURRET -> rng.range(1.1f, 1.8f)
                        StructureKind.HEAVY_FLAK_BATTERY -> rng.range(1.7f, 2.5f)
                        StructureKind.CONCRETE_BUNKER -> rng.range(1.4f, 2.1f)
                        else -> 2.0f
                    }
                    val leadTime = dist / 340f
                    val aimX = player.x + player.vx * leadTime * 0.45f + rng.range(-52f, 52f) * accuracyFactor
                    val aimY = player.y + player.vy * leadTime * 0.35f + rng.range(-36f, 36f) * accuracyFactor
                    val dx = aimX - struct.x
                    val dy = aimY - (struct.y + 18f)
                    val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)

                    if (struct.kind == StructureKind.HEAVY_FLAK_BATTERY) {
                        projectiles += ProjectileEntity(
                            id = nextId(),
                            kind = ProjectileKind.ENEMY_FLAK,
                            x = struct.x,
                            y = struct.y + 20f,
                            vx = (dx / len) * 295f,
                            vy = (dy / len) * 295f,
                            damage = 1,
                            life = 0f,
                            maxLife = (len / 295f).coerceIn(0.35f, 1.45f),
                            radius = 18f,
                        )
                        events += GameEvent.FlakBurst
                    } else {
                        projectiles += ProjectileEntity(
                            id = nextId(),
                            kind = ProjectileKind.ENEMY_TRACER,
                            x = struct.x,
                            y = struct.y + 16f,
                            vx = (dx / len) * 340f,
                            vy = (dy / len) * 340f,
                            damage = 1,
                            life = 0f,
                            maxLife = 2.0f,
                            radius = 6f,
                        )
                    }
                }
            }

            // Garrison infantry patrol & E10+ white-flag surrender check
            for (inf in island.infantry) {
                if (!inf.alive) continue
                if (!anyStructureAlive && !inf.surrendering) {
                    inf.surrendering = true
                    inf.routTimer = 3.2f
                }
                if (inf.surrendering) {
                    inf.x += inf.dir * 38f * dt
                    inf.routTimer -= dt
                    if (inf.routTimer <= 0f) {
                        inf.alive = false
                    }
                    continue
                }
                inf.x += inf.dir * 26f * dt
                if (inf.x < inf.minX) {
                    inf.x = inf.minX
                    inf.dir = 1
                } else if (inf.x > inf.maxX) {
                    inf.x = inf.maxX
                    inf.dir = -1
                }
                if (!player.onDeck && abs(player.x - inf.x) < 360f && player.y < 230f) {
                    inf.fireTimer -= dt * fireRateScale
                    if (inf.fireTimer <= 0f) {
                        inf.fireTimer = rng.range(2.2f, 3.4f)
                        val dx = (player.x + rng.range(-45f, 45f) * accuracyFactor) - inf.x
                        val dy = (player.y + rng.range(-25f, 25f) * accuracyFactor) - (island.groundY + 12f)
                        val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                        projectiles += ProjectileEntity(
                            id = nextId(),
                            kind = ProjectileKind.ENEMY_TRACER,
                            x = inf.x,
                            y = island.groundY + 12f,
                            vx = (dx / len) * 280f,
                            vy = (dy / len) * 280f,
                            damage = 1,
                            life = 0f,
                            maxLife = 1.6f,
                            radius = 5f,
                        )
                    }
                }
            }

            if (!island.cleared && !anyStructureAlive) {
                island.cleared = true
                scoreCallback(ISLAND_CLEARED_BONUS)
                events += GameEvent.IslandCleared(island.centerX, ISLAND_CLEARED_BONUS)
                events += GameEvent.ScorePopup(island.centerX, island.groundY + 75f, "+$ISLAND_CLEARED_BONUS ISLAND CLEARED")
                events += GameEvent.BannerCue("ISLAND NEUTRALIZED! +$ISLAND_CLEARED_BONUS", isWarning = false)
            }
        }
    }

    fun stepShips(
        ships: MutableList<ShipEntity>,
        enemyPlanes: MutableList<EnemyPlaneEntity>,
        player: PlayerState,
        fireRateScale: Float,
        rng: SplitMix64,
        projectiles: MutableList<ProjectileEntity>,
        nextId: () -> Int,
        events: MutableList<GameEvent>,
        dt: Float,
    ) {
        val accuracyFactor = if (player.inCloudCover) 2.0f else 1.0f

        for (ship in ships) {
            if (ship.sunk) continue

            // Patrol along assigned sea lane
            ship.x += ship.dir * ship.kind.cruiseSpeed * dt
            if (ship.x <= ship.patrolMinX) {
                ship.x = ship.patrolMinX
                ship.dir = 1
            } else if (ship.x >= ship.patrolMaxX) {
                ship.x = ship.patrolMaxX
                ship.dir = -1
            }

            // Ship AA batteries
            if (!player.onDeck && abs(player.x - ship.x) <= 760f && player.y > WorldConstants.SEA_Y + 10f) {
                ship.fireTimer -= dt * fireRateScale
                if (ship.fireTimer <= 0f) {
                    val baseCd = (2.4f - ship.kind.turretCount * 0.32f).coerceAtLeast(0.85f)
                    ship.fireTimer = rng.range(baseCd * 0.85f, baseCd * 1.2f)
                    val dx = (player.x + player.vx * 0.35f + rng.range(-48f, 48f) * accuracyFactor) - ship.x
                    val dy = (player.y + rng.range(-32f, 32f) * accuracyFactor) - (WorldConstants.SEA_Y + ship.kind.deckHeight)
                    val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)

                    if (ship.kind.turretCount >= 2) {
                        projectiles += ProjectileEntity(
                            id = nextId(),
                            kind = ProjectileKind.ENEMY_FLAK,
                            x = ship.x,
                            y = WorldConstants.SEA_Y + ship.kind.deckHeight,
                            vx = (dx / len) * 310f,
                            vy = (dy / len) * 310f,
                            damage = 1,
                            life = 0f,
                            maxLife = (len / 310f).coerceIn(0.35f, 1.45f),
                            radius = 19f,
                        )
                        events += GameEvent.FlakBurst
                    } else {
                        projectiles += ProjectileEntity(
                            id = nextId(),
                            kind = ProjectileKind.ENEMY_TRACER,
                            x = ship.x,
                            y = WorldConstants.SEA_Y + ship.kind.deckHeight,
                            vx = (dx / len) * 340f,
                            vy = (dy / len) * 340f,
                            damage = 1,
                            life = 0f,
                            maxLife = 1.9f,
                            radius = 6f,
                        )
                    }
                }
            }

            // Enemy Fleet Carrier launches Zeros until sunk
            if (ship.kind == ShipKind.ENEMY_CARRIER && enemyPlanes.count { it.alive } < 4) {
                ship.airLaunchTimer -= dt
                if (ship.airLaunchTimer <= 0f) {
                    ship.airLaunchTimer = 14.0f
                    enemyPlanes += EnemyPlaneEntity(
                        id = nextId(),
                        kind = EnemyPlaneKind.CRIMSON_ZERO,
                        x = ship.x,
                        y = WorldConstants.SEA_Y + 62f,
                        facingDir = -1,
                    )
                }
            }
        }
    }

    fun stepEnemyPlanes(
        planes: MutableList<EnemyPlaneEntity>,
        player: PlayerState,
        carrier: CarrierState,
        worldWidth: Float,
        fireRateScale: Float,
        rng: SplitMix64,
        projectiles: MutableList<ProjectileEntity>,
        nextId: () -> Int,
        events: MutableList<GameEvent>,
        dt: Float,
    ) {
        val accuracyFactor = if (player.inCloudCover) 2.0f else 1.0f

        for (plane in planes) {
            if (!plane.alive) continue

            if (plane.kind == EnemyPlaneKind.KATE_TORPEDO_BOMBER) {
                stepKateRaider(plane, carrier, worldWidth, projectiles, nextId, events, dt)
                continue
            }

            // Crimson Zero & Val Dive Bomber AI
            if (plane.flipCooldown > 0f) plane.flipCooldown -= dt
            val desiredDir = if (player.x >= plane.x) 1 else -1
            if (plane.kind == EnemyPlaneKind.CRIMSON_ZERO &&
                desiredDir != plane.facingDir &&
                abs(player.x - plane.x) > 130f &&
                plane.flipCooldown <= 0f
            ) {
                plane.facingDir = desiredDir
                plane.flipCooldown = (2.4f / fireRateScale).coerceAtLeast(1.1f)
            }

            val targetY = if (player.inCloudCover) {
                340f
            } else {
                player.y.coerceIn(135f, 410f)
            }
            val dyToTarget = targetY - plane.y
            plane.vx = plane.facingDir * plane.kind.cruiseSpeed
            plane.vy = (dyToTarget * 1.3f).coerceIn(-85f, 85f)
            plane.x += plane.vx * dt
            plane.y = (plane.y + plane.vy * dt).coerceIn(115f, 430f)

            if (plane.x < 680f) {
                plane.facingDir = 1
            } else if (plane.x > worldWidth - 90f) {
                plane.facingDir = -1
            }

            // Fire cannon/MG toward player ahead of nose
            plane.fireTimer -= dt * fireRateScale
            val inFront = (player.x - plane.x) * plane.facingDir > 0f
            if (!player.onDeck && inFront && abs(player.x - plane.x) < 480f &&
                abs(player.y - plane.y) < 120f && plane.fireTimer <= 0f
            ) {
                plane.fireTimer = rng.range(1.2f, 2.0f)
                val angle = atan2(
                    (player.y + rng.range(-25f, 25f) * accuracyFactor) - plane.y,
                    (player.x - plane.x).let { if (abs(it) < 20f) plane.facingDir * 20f else it },
                )
                projectiles += ProjectileEntity(
                    id = nextId(),
                    kind = ProjectileKind.ENEMY_TRACER,
                    x = plane.x + plane.facingDir * 24f,
                    y = plane.y,
                    vx = cos(angle) * 420f,
                    vy = sin(angle) * 420f,
                    damage = 1,
                    life = 0f,
                    maxLife = 1.4f,
                    radius = 5f,
                )
            }
        }
    }

    private fun stepKateRaider(
        plane: EnemyPlaneEntity,
        carrier: CarrierState,
        worldWidth: Float,
        projectiles: MutableList<ProjectileEntity>,
        nextId: () -> Int,
        events: MutableList<GameEvent>,
        dt: Float,
    ) {
        if (!plane.hasDroppedTorpedo) {
            carrier.attackAlertTimer = maxOf(carrier.attackAlertTimer, 0.25f)
            if (carrier.klaxonCooldown <= 0f) {
                carrier.klaxonCooldown = 4.5f
                events += GameEvent.CarrierKlaxon
                events += GameEvent.BannerCue("CARRIER UNDER ATTACK!", isWarning = true)
            }

            // Fly west toward drop point ~950 u east of USS Dauntless
            plane.facingDir = -1
            plane.vx = -plane.kind.cruiseSpeed
            val targetY = 128f
            plane.vy = ((targetY - plane.y) * 1.8f).coerceIn(-70f, 70f)
            plane.x += plane.vx * dt
            plane.y += plane.vy * dt

            if (plane.x <= KATE_DROP_X) {
                plane.hasDroppedTorpedo = true
                plane.facingDir = 1
                projectiles += ProjectileEntity(
                    id = nextId(),
                    kind = ProjectileKind.ENEMY_TORPEDO,
                    x = plane.x - 16f,
                    y = WorldConstants.SEA_Y + 2f,
                    vx = -ENEMY_TORPEDO_SPEED,
                    vy = 0f,
                    damage = 34,
                    life = 0f,
                    maxLife = 10.0f,
                    radius = 10f,
                )
                events += GameEvent.WaterSplash(plane.x - 16f, WorldConstants.SEA_Y)
            }
        } else {
            // Peel away eastbound and exit theater
            plane.facingDir = 1
            plane.vx = plane.kind.cruiseSpeed * 1.1f
            plane.vy = 55f
            plane.x += plane.vx * dt
            plane.y += plane.vy * dt
            if (plane.x > worldWidth + 120f || plane.y > WorldConstants.VIRTUAL_H + 60f) {
                plane.alive = false
            }
        }
    }
}
