package com.happypuppy.carrierfury.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.carrierfury.sim.EnemyPlaneKind
import com.happypuppy.carrierfury.sim.FlightMode
import com.happypuppy.carrierfury.sim.GameEvent
import com.happypuppy.carrierfury.sim.GamePhase
import com.happypuppy.carrierfury.sim.HudSnapshot
import com.happypuppy.carrierfury.sim.LsoGuidance
import com.happypuppy.carrierfury.sim.OrdnanceSystem
import com.happypuppy.carrierfury.sim.OrdnanceType
import com.happypuppy.carrierfury.sim.ProjectileKind
import com.happypuppy.carrierfury.sim.SortieSimulation
import com.happypuppy.carrierfury.sim.WorldConstants
import com.happypuppy.carrierfury.ui.CarrierTypography
import com.happypuppy.carrierfury.ui.GameUiPalette
import com.happypuppy.carrierfury.ui.GameUiPrimitives
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Allocation-free 16-bit world renderer with strict painter's order,
 * pooled VFX/smoke/popups, LSO glide chevrons, Arcade bomb-sight pip,
 * and GL_BLEND hygiene.
 */
class SortieRenderer(private val sprites: SortieSprites) {
    private val oceanSky = OceanAndSkyRenderer(sprites)
    private val layout = GlyphLayout()
    private val scratchColor = Color()

    private class VfxBurst(
        var active: Boolean = false,
        var isSplash: Boolean = false,
        var isLarge: Boolean = false,
        var x: Float = 0f,
        var y: Float = 0f,
        var age: Float = 0f,
        var maxAge: Float = 0.45f,
    )

    private class SmokePuff(
        var active: Boolean = false,
        var x: Float = 0f,
        var y: Float = 0f,
        var vx: Float = 0f,
        var vy: Float = 0f,
        var radius: Float = 4f,
        var dark: Boolean = false,
        var age: Float = 0f,
        var maxAge: Float = 0.7f,
    )

    private class FloatingPopup(
        var active: Boolean = false,
        var x: Float = 0f,
        var y: Float = 0f,
        var text: String = "",
        var age: Float = 0f,
        var maxAge: Float = 1.25f,
    )

    private val burstPool = Array(48) { VfxBurst() }
    private val smokePool = Array(64) { SmokePuff() }
    private val popupPool = Array(20) { FloatingPopup() }

    private var animTime = 0f
    private var smokeSpawnTimer = 0f
    private var bannerMessage: String = ""
    private var bannerIsWarning: Boolean = false
    private var bannerTimer: Float = 0f

    fun resetPools() {
        for (b in burstPool) b.active = false
        for (s in smokePool) s.active = false
        for (p in popupPool) p.active = false
        bannerTimer = 0f
        bannerMessage = ""
    }

    fun consumeEvents(events: List<GameEvent>) {
        for (i in 0 until events.size) {
            when (val ev = events[i]) {
                is GameEvent.ExplosionSmall -> spawnBurst(ev.x, ev.y, isSplash = false, isLarge = false, maxAge = 0.36f)
                is GameEvent.ExplosionLarge -> spawnBurst(ev.x, ev.y, isSplash = false, isLarge = true, maxAge = 0.54f)
                is GameEvent.ShipSunk -> spawnBurst(ev.x, ev.y + 18f, isSplash = false, isLarge = true, maxAge = 0.75f)
                is GameEvent.WaterSplash -> spawnBurst(ev.x, ev.y + 10f, isSplash = true, isLarge = false, maxAge = 0.42f)
                is GameEvent.ScorePopup -> spawnPopup(ev.x, ev.y, ev.text)
                is GameEvent.BannerCue -> {
                    bannerMessage = ev.message
                    bannerIsWarning = ev.isWarning
                    bannerTimer = 2.4f
                }
                else -> Unit
            }
        }
    }

    fun stepVisuals(dt: Float, sim: SortieSimulation) {
        animTime += dt
        if (sim.phase == GamePhase.HANGAR) {
            bannerTimer = 0f
            bannerMessage = ""
        } else if (bannerTimer > 0f) {
            bannerTimer = (bannerTimer - dt).coerceAtLeast(0f)
        }

        for (b in burstPool) {
            if (!b.active) continue
            b.age += dt
            if (b.age >= b.maxAge) b.active = false
        }
        for (s in smokePool) {
            if (!s.active) continue
            s.age += dt
            s.x += s.vx * dt
            s.y += s.vy * dt
            if (s.age >= s.maxAge) s.active = false
        }
        for (p in popupPool) {
            if (!p.active) continue
            p.age += dt
            p.y += 28f * dt
            if (p.age >= p.maxAge) p.active = false
        }

        // Oil leak smoke trail behind player Hellhawk
        if (sim.phase == GamePhase.PLAYING && !sim.player.onDeck && sim.player.oilPressure < 70f) {
            smokeSpawnTimer -= dt
            if (smokeSpawnTimer <= 0f) {
                smokeSpawnTimer = if (sim.player.oilPressure < 35f) 0.04f else 0.09f
                spawnSmoke(
                    x = sim.player.x - sim.player.facingDir * 22f,
                    y = sim.player.y - 2f,
                    vx = -sim.player.facingDir * 28f,
                    vy = 14f,
                    radius = if (sim.player.oilPressure < 35f) 7.5f else 5f,
                    dark = sim.player.oilPressure < 35f,
                )
            }
        }
    }

    fun renderWorld(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        sim: SortieSimulation,
        hud: HudSnapshot,
        camLeftX: Float,
        worldW: Float,
        worldH: Float,
        reducedMotion: Boolean = false,
    ) {
        val camRightX = camLeftX + worldW

        // 1. Sky backdrop & parallax clouds
        batch.begin()
        oceanSky.renderBackdropAndClouds(
            batch = batch,
            biome = sim.mission.biome,
            camLeftX = camLeftX,
            worldW = worldW,
            worldH = worldH,
            theaterWidth = sim.mission.worldWidth,
            animTime = animTime,
        )

        // 2. Home carrier USS Dauntless (deck top aligns at CARRIER_DECK_Y = 92f)
        if (WorldConstants.CARRIER_HULL_MAX_X >= camLeftX - 100f && WorldConstants.CARRIER_HULL_MIN_X <= camRightX + 100f) {
            val carrierTex = sprites.carrierDauntless
            val carrierW = 470f
            val carrierH = 104f
            // Align sprite's flight deck (~46.4% up from bottom) with CARRIER_DECK_Y = 92f
            batch.draw(carrierTex, 100f, WorldConstants.SEA_Y - 11f, carrierW, carrierH)
        }

        // 3. Islands, structures, and garrison infantry
        val islands = sim.islands
        for (i in 0 until islands.size) {
            val island = islands[i]
            if (island.endX < camLeftX - 80f || island.startX > camRightX + 80f) continue
            val islandTex = if (island.ridgeVariant == 0) sprites.islandPalmRidge else sprites.islandCliffAtoll
            val islandW = island.endX - island.startX
            val islandH = if (island.ridgeVariant == 0) 114f else 120f
            batch.draw(islandTex, island.startX, WorldConstants.SEA_Y - 11f, islandW, islandH)

            val structures = island.structures
            for (j in 0 until structures.size) {
                val struct = structures[j]
                val tex = sprites.structureTexture(struct.kind, struct.destroyed)
                val drawW = struct.kind.halfWidth * 2.1f
                val drawH = drawW * (tex.height.toFloat() / tex.width.toFloat())
                batch.draw(tex, struct.x - drawW * 0.5f, struct.y - 2f, drawW, drawH)
            }

            val infantry = island.infantry
            for (j in 0 until infantry.size) {
                val inf = infantry[j]
                if (!inf.alive) continue
                val tex = if (inf.surrendering) sprites.infantrySurrender else sprites.infantryPatrol
                val drawW = 22f
                val drawH = drawW * (tex.height.toFloat() / tex.width.toFloat())
                val flipX = inf.dir < 0 && !inf.surrendering
                batch.draw(
                    tex,
                    inf.x - drawW * 0.5f,
                    island.groundY - 2f,
                    drawW * 0.5f,
                    drawH * 0.5f,
                    drawW,
                    drawH,
                    if (flipX) -1f else 1f,
                    1f,
                    0f,
                    0,
                    0,
                    tex.width,
                    tex.height,
                    false,
                    false,
                )
            }
        }

        // 4. Enemy Naval Fleet
        val ships = sim.ships
        for (i in 0 until ships.size) {
            val ship = ships[i]
            if (ship.sunk) continue
            if (ship.x + ship.kind.halfWidth < camLeftX - 60f || ship.x - ship.kind.halfWidth > camRightX + 60f) continue
            val tex = sprites.shipTexture(ship.kind)
            val drawW = ship.kind.halfWidth * 2.15f
            val drawH = drawW * (tex.height.toFloat() / tex.width.toFloat())
            // Ship sprites face LEFT by default (dir == -1)
            val scaleX = if (ship.dir > 0) -1f else 1f
            batch.draw(
                tex,
                ship.x - drawW * 0.5f,
                WorldConstants.SEA_Y - 10f,
                drawW * 0.5f,
                drawH * 0.5f,
                drawW,
                drawH,
                scaleX,
                1f,
                0f,
                0,
                0,
                tex.width,
                tex.height,
                false,
                false,
            )
        }

        // 5. Enemy Aircraft
        val propAlt = ((animTime * 18f).toInt() and 1) == 1
        val enemyPlanes = sim.enemyPlanes
        for (i in 0 until enemyPlanes.size) {
            val ep = enemyPlanes[i]
            if (!ep.alive) continue
            if (ep.x < camLeftX - 80f || ep.x > camRightX + 80f) continue
            val tex = sprites.enemyPlaneTexture(ep.kind, propAlt)
            val drawW = ep.kind.halfWidth * 2.2f
            val drawH = drawW * (tex.height.toFloat() / tex.width.toFloat())
            // Enemy sprites face LEFT by default (facingDir == -1)
            val scaleX = if (ep.facingDir > 0) -1f else 1f
            batch.draw(
                tex,
                ep.x - drawW * 0.5f,
                ep.y - drawH * 0.5f,
                drawW * 0.5f,
                drawH * 0.5f,
                drawW,
                drawH,
                scaleX,
                1f,
                0f,
                0,
                0,
                tex.width,
                tex.height,
                false,
                false,
            )
        }

        // 6. Player F6F Hellhawk
        val p = sim.player
        val hellTex = when {
            p.gearDown -> sprites.hellhawkGear
            propAlt -> sprites.hellhawk2
            else -> sprites.hellhawk1
        }
        val pw = 76f
        val ph = pw * (hellTex.height.toFloat() / hellTex.width.toFloat())
        val flipRollScale = if (p.isFlipping) {
            val u = 1f - (p.flipTimer / p.flipDuration)
            abs(cos(u * PI)).toFloat().coerceAtLeast(0.18f)
        } else {
            1f
        }
        val drawScaleX = p.facingDir.toFloat() * flipRollScale
        val rotDeg = p.facingDir * p.pitchDeg
        if (p.invulnTimer > 0f && ((animTime * 20f).toInt() and 1) == 0) {
            batch.setColor(1f, 0.55f, 0.55f, 0.78f)
        } else {
            batch.setColor(1f, 1f, 1f, 1f)
        }
        val drawYOffset = if (p.gearDown) ph * 0.16f else ph * 0.35f
        batch.draw(
            hellTex,
            p.x - pw * 0.5f,
            p.y - drawYOffset,
            pw * 0.5f,
            ph * 0.5f,
            pw,
            ph,
            drawScaleX,
            1f,
            rotDeg,
            0,
            0,
            hellTex.width,
            hellTex.height,
            false,
            false,
        )
        batch.setColor(1f, 1f, 1f, 1f)

        // 7. Sprite Projectiles (bombs, rockets, torpedoes, flak puffs)
        val projectiles = sim.projectiles
        for (i in 0 until projectiles.size) {
            val proj = projectiles[i]
            if (!proj.active) continue
            if (proj.x < camLeftX - 40f || proj.x > camRightX + 40f) continue
            when (proj.kind) {
                ProjectileKind.PLAYER_BOMB -> {
                    val tex = sprites.ordBomb
                    val drawH = 20f
                    val drawW = drawH * (tex.width.toFloat() / tex.height.toFloat())
                    batch.draw(tex, proj.x - drawW * 0.5f, proj.y - drawH * 0.5f, drawW, drawH)
                }
                ProjectileKind.PLAYER_ROCKET -> {
                    val tex = sprites.ordRocket
                    val drawW = 28f
                    val drawH = drawW * (tex.height.toFloat() / tex.width.toFloat())
                    val sx = if (proj.vx < 0f) -1f else 1f
                    batch.draw(
                        tex, proj.x - drawW * 0.5f, proj.y - drawH * 0.5f, drawW * 0.5f, drawH * 0.5f, drawW, drawH,
                        sx, 1f, 0f, 0, 0, tex.width, tex.height, false, false,
                    )
                }
                ProjectileKind.PLAYER_TORPEDO -> {
                    val tex = sprites.ordTorpedo
                    val drawW = 32f
                    val drawH = drawW * (tex.height.toFloat() / tex.width.toFloat())
                    val sx = if (proj.vx < 0f) -1f else 1f
                    batch.draw(
                        tex, proj.x - drawW * 0.5f, proj.y - drawH * 0.5f, drawW * 0.5f, drawH * 0.5f, drawW, drawH,
                        sx, 1f, 0f, 0, 0, tex.width, tex.height, false, false,
                    )
                }
                ProjectileKind.ENEMY_TORPEDO -> {
                    val tex = sprites.ordTorpedo
                    val drawW = 32f
                    val drawH = drawW * (tex.height.toFloat() / tex.width.toFloat())
                    batch.setColor(1f, 0.65f, 0.65f, 1f)
                    batch.draw(
                        tex, proj.x - drawW * 0.5f, proj.y - drawH * 0.5f, drawW * 0.5f, drawH * 0.5f, drawW, drawH,
                        -1f, 1f, 0f, 0, 0, tex.width, tex.height, false, false,
                    )
                    batch.setColor(1f, 1f, 1f, 1f)
                }
                ProjectileKind.ENEMY_FLAK -> {
                    val fTex = if (((animTime * 10f).toInt() and 1) == 0) sprites.fxFlak1 else sprites.fxFlak2
                    val drawW = 32f
                    val drawH = drawW * (fTex.height.toFloat() / fTex.width.toFloat())
                    batch.draw(fTex, proj.x - drawW * 0.5f, proj.y - drawH * 0.5f, drawW, drawH)
                }
                else -> Unit
            }
        }

        // 8. VFX bursts (explosions & water splashes)
        for (b in burstPool) {
            if (!b.active) continue
            val u = (b.age / b.maxAge).coerceIn(0f, 1f)
            if (b.isSplash) {
                val tex = if (u < 0.5f) sprites.fxWaterSplash1 else sprites.fxWaterSplash2
                val drawW = 44f
                val drawH = drawW * (tex.height.toFloat() / tex.width.toFloat())
                batch.draw(tex, b.x - drawW * 0.5f, b.y - 4f, drawW, drawH)
            } else {
                val tex = when {
                    u < 0.33f -> sprites.fxExplosion1
                    u < 0.66f -> sprites.fxExplosion2
                    else -> sprites.fxExplosion3
                }
                val drawW = if (b.isLarge) 64f else 42f
                val drawH = drawW * (tex.height.toFloat() / tex.width.toFloat())
                batch.setColor(1f, 1f, 1f, (1f - u * 0.45f))
                batch.draw(tex, b.x - drawW * 0.5f, b.y - drawH * 0.5f, drawW, drawH)
                batch.setColor(1f, 1f, 1f, 1f)
            }
        }
        batch.end()

        // 9. Ocean water surface & crests
        oceanSky.renderOcean(shapes, sim.mission.biome, camLeftX, worldW, animTime)

        // 10. Vector Tactical Overlays (tracers, smoke, HP bars, bomb-sight pip, LSO chevrons, threat arrow)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Smoke puffs
        for (s in smokePool) {
            if (!s.active) continue
            val u = (s.age / s.maxAge).coerceIn(0f, 1f)
            val shade = if (s.dark) 0.14f else 0.58f
            shapes.setColor(shade, shade, shade + 0.04f, (1f - u) * 0.65f)
            shapes.circle(s.x, s.y, s.radius * (1f + u * 0.7f), 10)
        }

        // Tracers & torpedo wakes
        for (i in 0 until projectiles.size) {
            val proj = projectiles[i]
            if (!proj.active) continue
            when (proj.kind) {
                ProjectileKind.PLAYER_MG -> {
                    shapes.color = GameUiPalette.ACCENT_WARN
                    shapes.rect(proj.x - 6f, proj.y - 1.5f, 12f, 3f)
                }
                ProjectileKind.ENEMY_TRACER -> {
                    shapes.color = GameUiPalette.ACCENT_DANGER
                    shapes.circle(proj.x, proj.y, 3.2f, 8)
                }
                ProjectileKind.PLAYER_TORPEDO,
                ProjectileKind.ENEMY_TORPEDO -> {
                    shapes.setColor(0.85f, 0.96f, 1f, 0.65f)
                    val wakeDir = if (proj.vx < 0f) 1f else -1f
                    shapes.rect(proj.x + wakeDir * 14f, WorldConstants.SEA_Y - 1f, wakeDir * 24f, 3f)
                }
                else -> Unit
            }
        }

        // Damaged structure / ship health bars
        for (i in 0 until islands.size) {
            val structures = islands[i].structures
            for (j in 0 until structures.size) {
                val st = structures[j]
                if (!st.destroyed && st.hp < st.kind.maxHp) {
                    drawMiniHpBar(shapes, st.x, st.y + st.kind.height + 8f, 36f, st.hp / st.kind.maxHp.toFloat())
                }
            }
        }
        for (i in 0 until ships.size) {
            val ship = ships[i]
            if (!ship.sunk && ship.hp < ship.kind.maxHp) {
                drawMiniHpBar(
                    shapes,
                    ship.x,
                    WorldConstants.SEA_Y + ship.kind.deckHeight + 12f,
                    56f,
                    ship.hp / ship.kind.maxHp.toFloat(),
                )
            }
        }

        // Arcade Assist ballistic bomb-sight pip
        if (sim.phase == GamePhase.PLAYING &&
            sim.flightMode == FlightMode.ARCADE_ASSIST &&
            !p.onDeck &&
            p.selectedOrdnance == OrdnanceType.BOMBS &&
            p.ordnanceCount > 0
        ) {
            val impactX = OrdnanceSystem.computeBombImpactX(p)
            if (impactX != null && impactX in camLeftX..camRightX) {
                var overIsland = false
                for (i in 0 until islands.size) {
                    val isl = islands[i]
                    if (impactX >= isl.startX && impactX <= isl.endX) {
                        overIsland = true
                        break
                    }
                }
                val targetY = if (overIsland) {
                    WorldConstants.CARRIER_DECK_Y - 10f
                } else {
                    WorldConstants.SEA_Y + 4f
                }
                // Dotted trajectory markers + ground reticle
                for (step in 1..4) {
                    val u = step / 5f
                    val dotX = p.x + (impactX - p.x) * u
                    val dotY = p.y - (p.y - targetY) * (u * u)
                    shapes.setColor(0.13f, 0.83f, 0.93f, 0.55f)
                    shapes.circle(dotX, dotY, 2.5f, 8)
                }
                shapes.color = GameUiPalette.ACCENT_PRIMARY
                shapes.circle(impactX, targetY, 6f, 12)
                shapes.color = GameUiPalette.BG_CANVAS
                shapes.circle(impactX, targetY, 3f, 10)
            }
        }

        // Arcade Assist LSO glide-slope chevrons on carrier approach
        if (sim.phase == GamePhase.PLAYING && hud.lsoGuidance != LsoGuidance.NONE) {
            val lsoColor = when (hud.lsoGuidance) {
                LsoGuidance.ON_GLIDE -> GameUiPalette.ACCENT_SUCCESS
                else -> GameUiPalette.ACCENT_WARN
            }
            shapes.color = lsoColor
            val gx = WorldConstants.ARREST_ZONE_MAX_X + 60f
            for (i in 0 until 3) {
                val cx = gx + i * 38f
                val cy = WorldConstants.CARRIER_DECK_Y + 14f + i * 16f
                shapes.triangle(cx - 10f, cy, cx, cy + 8f, cx, cy + 3f)
                shapes.triangle(cx - 10f, cy, cx, cy + 3f, cx - 10f, cy - 5f)
            }
        }

        val worldHudBottomY = worldH - WorldConstants.HUD_HEIGHT

        // Kate / Enemy torpedo edge directional threat arrow
        if (hud.carrierUnderAttack && hud.incomingThreatDir != 0) {
            val pulse = if (reducedMotion) 0.92f else 0.55f + 0.45f * sin((animTime * 9f).toDouble()).toFloat()
            shapes.setColor(0.98f, 0.44f, 0.52f, pulse)
            val arrowX = if (hud.incomingThreatDir > 0) camRightX - 38f else camLeftX + 38f
            val arrowY = worldHudBottomY - 58f
            if (hud.incomingThreatDir > 0) {
                shapes.triangle(arrowX - 14f, arrowY + 12f, arrowX + 12f, arrowY, arrowX - 14f, arrowY - 12f)
            } else {
                shapes.triangle(arrowX + 14f, arrowY + 12f, arrowX - 12f, arrowY, arrowX + 14f, arrowY - 12f)
            }
        }

        // Off-screen carrier direction cue when low/empty fuel or engine seized
        val showCarrierCue = sim.phase == GamePhase.PLAYING &&
            (hud.lowFuelAlert || hud.engineSeized) &&
            hud.carrierReturnDir != 0
        val cuePillW = 164f
        val cuePillH = 30f
        val cueCenterY = worldHudBottomY - 96f
        val cuePillX = if (hud.carrierReturnDir < 0) camLeftX + 14f else camRightX - 14f - cuePillW
        val cuePillY = cueCenterY - cuePillH * 0.5f
        val cueCritical = hud.fuelPercent <= 0 || hud.engineSeized
        if (showCarrierCue) {
            val pulse = if (reducedMotion) 0.95f else 0.65f + 0.35f * sin((animTime * 8f).toDouble()).toFloat()
            if (cueCritical) {
                shapes.setColor(0.98f, 0.44f, 0.52f, pulse)
            } else {
                shapes.setColor(0.96f, 0.62f, 0.04f, pulse)
            }
            shapes.rect(cuePillX, cuePillY, cuePillW, cuePillH)
            shapes.color = GameUiPalette.SURFACE_HUD
            shapes.rect(cuePillX + 2f, cuePillY + 2f, cuePillW - 4f, cuePillH - 4f)
            if (cueCritical) {
                shapes.setColor(0.98f, 0.44f, 0.52f, pulse)
            } else {
                shapes.setColor(0.96f, 0.62f, 0.04f, pulse)
            }
            if (hud.carrierReturnDir < 0) {
                val ax = cuePillX + 18f
                shapes.triangle(ax + 7f, cueCenterY + 7f, ax - 7f, cueCenterY, ax + 7f, cueCenterY - 7f)
            } else {
                val ax = cuePillX + cuePillW - 18f
                shapes.triangle(ax - 7f, cueCenterY + 7f, ax + 7f, cueCenterY, ax - 7f, cueCenterY - 7f)
            }
        }

        shapes.end()

        // 11. World floating score popups + LSO/Warning banner
        batch.begin()
        for (pop in popupPool) {
            if (!pop.active) continue
            val u = (pop.age / pop.maxAge).coerceIn(0f, 1f)
            scratchColor.set(GameUiPalette.ACCENT_WARN).apply { a = 1f - u }
            GameUiPrimitives.drawCenteredText(
                batch,
                sprites.font,
                layout,
                pop.text,
                pop.x,
                pop.y,
                scale = CarrierTypography.WORLD_POPUP,
                color = scratchColor,
            )
        }

        if (showCarrierCue) {
            val cueText = if (cueCritical) "GLIDE CV-9" else "CV-9 REFUEL"
            val cueColor = if (cueCritical) GameUiPalette.ACCENT_DANGER else GameUiPalette.ACCENT_WARN
            val textCenterX = if (hud.carrierReturnDir < 0) {
                cuePillX + 26f + (cuePillW - 30f) * 0.5f
            } else {
                cuePillX + (cuePillW - 30f) * 0.5f
            }
            GameUiPrimitives.drawCenteredText(
                batch,
                sprites.font,
                layout,
                cueText,
                textCenterX,
                cueCenterY,
                scale = CarrierTypography.WORLD_CARRIER_CUE,
                color = cueColor,
            )
        }

        if (sim.phase == GamePhase.PLAYING && bannerTimer > 0f && bannerMessage.isNotEmpty()) {
            val col = if (bannerIsWarning) GameUiPalette.ACCENT_DANGER else GameUiPalette.ACCENT_SUCCESS
            GameUiPrimitives.drawCenteredText(
                batch,
                sprites.font,
                layout,
                bannerMessage,
                camLeftX + worldW * 0.5f,
                worldHudBottomY - 26f,
                scale = CarrierTypography.WORLD_BANNER,
                color = col,
            )
        } else if (hud.lsoGuidance != LsoGuidance.NONE && sim.phase == GamePhase.PLAYING) {
            val col = when (hud.lsoGuidance) {
                LsoGuidance.ON_GLIDE -> GameUiPalette.ACCENT_SUCCESS
                else -> GameUiPalette.ACCENT_WARN
            }
            GameUiPrimitives.drawCenteredText(
                batch,
                sprites.font,
                layout,
                hud.lsoGuidance.label,
                camLeftX + worldW * 0.5f,
                worldHudBottomY - 26f,
                scale = CarrierTypography.WORLD_LSO,
                color = col,
            )
        }
        batch.end()
    }

    private fun drawMiniHpBar(shapes: ShapeRenderer, cx: Float, y: Float, w: Float, ratio: Float) {
        val x0 = cx - w * 0.5f
        shapes.color = GameUiPalette.BG_CANVAS
        shapes.rect(x0 - 1f, y - 1f, w + 2f, 6f)
        shapes.color = if (ratio > 0.4f) GameUiPalette.ACCENT_WARN else GameUiPalette.ACCENT_DANGER
        shapes.rect(x0, y, w * ratio.coerceIn(0f, 1f), 4f)
    }

    private fun spawnBurst(x: Float, y: Float, isSplash: Boolean, isLarge: Boolean, maxAge: Float) {
        for (b in burstPool) {
            if (!b.active) {
                b.active = true
                b.x = x
                b.y = y
                b.isSplash = isSplash
                b.isLarge = isLarge
                b.age = 0f
                b.maxAge = maxAge
                return
            }
        }
    }

    private fun spawnSmoke(x: Float, y: Float, vx: Float, vy: Float, radius: Float, dark: Boolean) {
        for (s in smokePool) {
            if (!s.active) {
                s.active = true
                s.x = x
                s.y = y
                s.vx = vx
                s.vy = vy
                s.radius = radius
                s.dark = dark
                s.age = 0f
                s.maxAge = 0.75f
                return
            }
        }
    }

    private fun spawnPopup(x: Float, y: Float, text: String) {
        for (p in popupPool) {
            if (!p.active) {
                p.active = true
                p.x = x
                p.y = y
                p.text = text
                p.age = 0f
                p.maxAge = 1.25f
                return
            }
        }
    }
}
