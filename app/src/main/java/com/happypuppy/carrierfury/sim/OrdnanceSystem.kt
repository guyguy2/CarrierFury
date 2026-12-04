package com.happypuppy.carrierfury.sim

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Player weapons & ballistics:
 * - Wing Machine Guns (600 rds, 680 u/s, 10 rds/s)
 * - 100-lb Bombs (15 cap, gravity 380 u/s^2, 54 u splash, ballistic sight pip)
 * - 5-inch Rockets (8 cap, 560 u/s AP straight along nose)
 * - Mark-13 Torpedo (1 cap, valid drop alt <= 155 u and pitch -25..+15 deg; else shatters)
 */
object OrdnanceSystem {
    const val MG_SPEED = 680f
    const val MG_FIRE_INTERVAL = 0.10f
    const val MG_DAMAGE = 12

    const val BOMB_GRAVITY = 380f
    const val BOMB_SPLASH_RADIUS = 54f
    const val BOMB_DAMAGE = 90

    const val ROCKET_SPEED = 560f
    const val ROCKET_DAMAGE = 100

    const val TORPEDO_MAX_ALT = 155f
    const val TORPEDO_MIN_PITCH = -25f
    const val TORPEDO_MAX_PITCH = 15f
    const val TORPEDO_WATER_SPEED = 220f
    const val TORPEDO_MAX_RANGE = 780f
    const val TORPEDO_DAMAGE = 220

    const val DEPOT_CHAIN_RADIUS = 80f
    const val DEPOT_CHAIN_DAMAGE = 95

    fun fireWeapons(
        player: PlayerState,
        input: ControlInput,
        projectiles: MutableList<ProjectileEntity>,
        nextId: () -> Int,
        events: MutableList<GameEvent>,
        dt: Float,
    ) {
        if (player.mgCooldown > 0f) player.mgCooldown = (player.mgCooldown - dt).coerceAtLeast(0f)
        if (player.ordCooldown > 0f) player.ordCooldown = (player.ordCooldown - dt).coerceAtLeast(0f)

        if (player.onDeck) return

        val rad = (player.pitchDeg * PI / 180.0).toFloat()
        val dirX = player.facingDir * cos(rad)
        val dirY = sin(rad)
        val noseX = player.x + dirX * 26f
        val noseY = player.y + dirY * 18f

        // Wing Machine Guns
        if (input.firingMg && player.mgAmmo > 0 && player.mgCooldown <= 0f) {
            player.mgAmmo -= 1
            player.mgCooldown = MG_FIRE_INTERVAL
            projectiles += ProjectileEntity(
                id = nextId(),
                kind = ProjectileKind.PLAYER_MG,
                x = noseX,
                y = noseY,
                vx = dirX * MG_SPEED + player.vx * 0.25f,
                vy = dirY * MG_SPEED + player.vy * 0.25f,
                damage = MG_DAMAGE,
                life = 0f,
                maxLife = 1.25f,
                radius = 5f,
            )
            events += GameEvent.MgFired
        }

        // Heavy Ordnance
        if (input.fireOrdnancePressed && player.ordnanceCount > 0 && player.ordCooldown <= 0f) {
            player.ordnanceCount -= 1
            player.ordCooldown = 0.24f
            when (player.selectedOrdnance) {
                OrdnanceType.BOMBS -> {
                    projectiles += ProjectileEntity(
                        id = nextId(),
                        kind = ProjectileKind.PLAYER_BOMB,
                        x = player.x,
                        y = player.y - 10f,
                        vx = player.vx,
                        vy = player.vy - 25f,
                        damage = BOMB_DAMAGE,
                        life = 0f,
                        maxLife = 4.5f,
                        radius = 7f,
                    )
                    events += GameEvent.BombReleased
                }

                OrdnanceType.ROCKETS -> {
                    projectiles += ProjectileEntity(
                        id = nextId(),
                        kind = ProjectileKind.PLAYER_ROCKET,
                        x = noseX,
                        y = noseY,
                        vx = dirX * ROCKET_SPEED,
                        vy = dirY * ROCKET_SPEED,
                        damage = ROCKET_DAMAGE,
                        life = 0f,
                        maxLife = 1.8f,
                        radius = 7f,
                    )
                    events += GameEvent.RocketLaunched
                }

                OrdnanceType.TORPEDO -> {
                    val dropValid = player.y <= TORPEDO_MAX_ALT &&
                        player.pitchDeg in TORPEDO_MIN_PITCH..TORPEDO_MAX_PITCH
                    if (!dropValid) {
                        // Spawn a falling dummy torpedo that shatters immediately upon sea contact
                        projectiles += ProjectileEntity(
                            id = nextId(),
                            kind = ProjectileKind.PLAYER_TORPEDO,
                            x = player.x,
                            y = player.y - 12f,
                            vx = player.vx * 0.8f,
                            vy = -180f,
                            damage = 0, // 0 damage signals high-altitude shatter on sea impact
                            life = 0f,
                            maxLife = 3.0f,
                            radius = 8f,
                        )
                        events += GameEvent.BombReleased
                    } else {
                        projectiles += ProjectileEntity(
                            id = nextId(),
                            kind = ProjectileKind.PLAYER_TORPEDO,
                            x = player.x + player.facingDir * 14f,
                            y = (player.y - 10f).coerceAtLeast(WorldConstants.SEA_Y),
                            vx = player.facingDir * TORPEDO_WATER_SPEED,
                            vy = if (player.y > WorldConstants.SEA_Y + 2f) -140f else 0f,
                            damage = TORPEDO_DAMAGE,
                            life = 0f,
                            maxLife = TORPEDO_MAX_RANGE / TORPEDO_WATER_SPEED + 1.0f,
                            radius = 9f,
                        )
                        events += GameEvent.TorpedoDropped
                    }
                }
            }
        }
    }

    /**
     * Predicts bomb impact X at sea/ground level (y = CARRIER_DECK_Y - 12f = 80f) for Arcade Assist bomb-sight pip.
     */
    fun computeBombImpactX(player: PlayerState, groundY: Float = WorldConstants.SEA_Y + 14f): Float? {
        if (player.onDeck || player.y <= groundY) return null
        val vy0 = player.vy - 25f
        val dy = player.y - 10f - groundY
        if (dy <= 0f) return player.x
        // Solve 0.5 * g * t^2 - vy0 * t - dy = 0 -> t = (vy0 + sqrt(vy0^2 + 2*g*dy)) / g
        val disc = vy0 * vy0 + 2f * BOMB_GRAVITY * dy
        if (disc < 0f) return null
        val t = (vy0 + sqrt(disc)) / BOMB_GRAVITY
        return player.x + player.vx * t
    }

    fun effectiveStructureDamage(kind: StructureKind, projectileKind: ProjectileKind, rawDamage: Int): Int {
        if (kind == StructureKind.CONCRETE_BUNKER && projectileKind == ProjectileKind.PLAYER_MG) {
            return (rawDamage * 0.20f).toInt().coerceAtLeast(1)
        }
        return rawDamage
    }
}
