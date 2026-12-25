package com.happypuppy.carrierfury.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.carrierfury.sim.SkyBiome
import com.happypuppy.carrierfury.sim.WorldConstants
import com.happypuppy.carrierfury.ui.GameUiPrimitives
import kotlin.math.sin

/**
 * Renders cover-aspect horizon sky backdrops (eliminating pillarboxes on wide screens),
 * parallax cloud concealment bands (y = 430..480), and animated Pacific ocean swell (y = 0..58).
 */
class OceanAndSkyRenderer(private val sprites: SortieSprites) {
    private val deepOcean = Color(0.05f, 0.14f, 0.28f, 1f)
    private val midOcean = Color(0.08f, 0.25f, 0.44f, 1f)
    private val crestHighlight = Color(0.36f, 0.72f, 0.88f, 0.55f)
    private val nightCrest = Color(0.22f, 0.42f, 0.68f, 0.45f)
    private val backdropRect = BackdropCoverMath.DrawRect()

    fun renderBackdropAndClouds(
        batch: SpriteBatch,
        biome: SkyBiome,
        camLeftX: Float,
        worldW: Float,
        worldH: Float,
        theaterWidth: Float,
        animTime: Float,
    ) {
        val tex = sprites.backdropFor(biome)
        BackdropCoverMath.computeCoverBackdrop(
            texW = tex.width.toFloat(),
            texH = tex.height.toFloat(),
            camLeftX = camLeftX,
            worldW = worldW,
            worldH = worldH,
            theaterWidth = theaterWidth,
            out = backdropRect,
        )
        batch.setColor(0.96f, 0.96f, 0.98f, 1f)
        batch.draw(
            tex,
            backdropRect.x,
            backdropRect.y,
            backdropRect.w,
            backdropRect.h,
        )

        // Parallax clouds in the concealment band (y = 430..480)
        batch.setColor(1f, 1f, 1f, if (biome == SkyBiome.NIGHT) 0.42f else 0.78f)
        val cloudSpan = 420f
        val drift = (animTime * 10f) % cloudSpan
        val firstIdx = ((camLeftX - 240f) / cloudSpan).toInt()
        val lastIdx = ((camLeftX + worldW + 240f) / cloudSpan).toInt()
        for (i in firstIdx..lastIdx) {
            val cloudTex = if ((i and 1) == 0) sprites.cloudBank1 else sprites.cloudBank2
            val cx = i * cloudSpan - drift + (i % 3) * 28f
            val cy = WorldConstants.CLOUD_MIN_Y + ((i * 19) and 31)
            val cloudH = 180f * (cloudTex.height.toFloat() / cloudTex.width.toFloat()).coerceIn(0.22f, 0.55f)
            batch.draw(cloudTex, cx, cy, 180f, cloudH)
        }
        batch.setColor(1f, 1f, 1f, 1f)
    }

    fun renderOcean(
        shapes: ShapeRenderer,
        biome: SkyBiome,
        camLeftX: Float,
        worldW: Float,
        animTime: Float,
    ) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Base sea layer (y = 0..SEA_Y)
        when (biome) {
            SkyBiome.NIGHT -> {
                deepOcean.set(0.03f, 0.08f, 0.18f, 1f)
                midOcean.set(0.06f, 0.15f, 0.30f, 1f)
            }
            SkyBiome.STORM -> {
                deepOcean.set(0.06f, 0.12f, 0.20f, 1f)
                midOcean.set(0.11f, 0.21f, 0.32f, 1f)
            }
            SkyBiome.SUNSET -> {
                deepOcean.set(0.09f, 0.12f, 0.26f, 1f)
                midOcean.set(0.16f, 0.22f, 0.38f, 1f)
            }
            SkyBiome.DAWN -> {
                deepOcean.set(0.05f, 0.16f, 0.30f, 1f)
                midOcean.set(0.09f, 0.29f, 0.48f, 1f)
            }
        }

        shapes.color = deepOcean
        shapes.rect(camLeftX - 24f, -16f, worldW + 48f, WorldConstants.SEA_Y - 12f + 16f)
        shapes.color = midOcean
        shapes.rect(camLeftX - 24f, WorldConstants.SEA_Y - 12f, worldW + 48f, 12f)

        // Animated scrolling wave crests along surface
        val crestColor = if (biome == SkyBiome.NIGHT) nightCrest else crestHighlight
        shapes.color = crestColor
        val waveStep = 48f
        val waveDrift = (animTime * 36f) % waveStep
        val startX = ((camLeftX / waveStep).toInt() - 1) * waveStep - waveDrift
        val endX = camLeftX + worldW + waveStep
        var wx = startX
        while (wx < endX) {
            val bob = sin((wx * 0.04f + animTime * 3.0f).toDouble()).toFloat() * 1.8f
            shapes.rect(wx, WorldConstants.SEA_Y - 3f + bob, 24f, 3f)
            shapes.rect(wx + 18f, WorldConstants.SEA_Y - 18f - bob * 0.6f, 14f, 2f)
            wx += waveStep
        }

        shapes.end()
    }
}
