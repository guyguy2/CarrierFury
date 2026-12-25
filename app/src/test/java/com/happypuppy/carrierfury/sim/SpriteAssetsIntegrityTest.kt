package com.happypuppy.carrierfury.sim

import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM integrity check ensuring all 40 sprite & backdrop PNGs exist in assets/sprites/,
 * meet dimension/alpha contracts, and contain zero unmasked #FF00FF chroma-key pixels.
 */
class SpriteAssetsIntegrityTest {

    private fun resolveSpritesDir(): File {
        val candidates = listOf(
            File("src/main/assets/sprites"),
            File("app/src/main/assets/sprites"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate assets/sprites directory from ${File(".").absolutePath}")
    }

    @Test
    fun allFourBackdropsExistAt1024x576() {
        val dir = resolveSpritesDir()
        val backdrops = listOf(
            "bg_pacific_dawn",
            "bg_pacific_sunset",
            "bg_pacific_storm",
            "bg_pacific_night",
        )
        for (name in backdrops) {
            val file = File(dir, "$name.png")
            assertTrue("Missing backdrop ${file.path}", file.isFile)
            val img: BufferedImage = ImageIO.read(file)
            assertEquals("$name width", 1024, img.width)
            assertEquals("$name height", 576, img.height)

            // Verify non-blank image variance across sampled pixels
            var minLum = 255
            var maxLum = 0
            for (y in 0 until img.height step 16) {
                for (x in 0 until img.width step 16) {
                    val rgb = img.getRGB(x, y)
                    val lum = ((rgb ushr 16) and 0xFF) + ((rgb ushr 8) and 0xFF) + (rgb and 0xFF)
                    val avg = lum / 3
                    if (avg < minLum) minLum = avg
                    if (avg > maxLum) maxLum = avg
                }
            }
            assertTrue("$name appears blank (lum range $minLum..$maxLum)", maxLum - minLum >= 12)
        }
    }

    @Test
    fun allThirtySixSpritesHaveCleanAlphaCutAndZeroUnmaskedMagenta() {
        val dir = resolveSpritesDir()
        val sprites = listOf(
            "plane_hellhawk_1",
            "plane_hellhawk_2",
            "plane_hellhawk_gear",
            "carrier_dauntless",
            "enemy_zero_1",
            "enemy_zero_2",
            "enemy_val",
            "enemy_kate",
            "island_palm_ridge",
            "island_cliff_atoll",
            "struct_barracks",
            "struct_barracks_ruin",
            "struct_bunker",
            "struct_bunker_ruin",
            "struct_radar_depot",
            "turret_light_aa",
            "turret_heavy_flak",
            "infantry_patrol",
            "infantry_surrender",
            "ship_gunboat",
            "ship_destroyer",
            "ship_cruiser",
            "ship_battleship",
            "ship_enemy_carrier",
            "ord_bomb",
            "ord_rocket",
            "ord_torpedo",
            "cloud_bank_1",
            "cloud_bank_2",
            "fx_flak_1",
            "fx_flak_2",
            "fx_explosion_1",
            "fx_explosion_2",
            "fx_explosion_3",
            "fx_water_splash_1",
            "fx_water_splash_2",
        )

        for (name in sprites) {
            val file = File(dir, "$name.png")
            assertTrue("Missing sprite ${file.path}", file.isFile)
            val img: BufferedImage = ImageIO.read(file)
            assertTrue("$name width=${img.width} < 32", img.width >= 32)
            assertTrue("$name height=${img.height} < 12", img.height >= 12)
            assertTrue("$name missing alpha channel", img.colorModel.hasAlpha())

            val corners = listOf(
                img.getRGB(0, 0),
                img.getRGB(img.width - 1, 0),
                img.getRGB(0, img.height - 1),
                img.getRGB(img.width - 1, img.height - 1),
            )
            val transparentCorners = corners.count { ((it ushr 24) and 0xFF) <= 16 }
            assertTrue("$name expected >= 2 transparent corners, got $transparentCorners", transparentCorners >= 2)

            var opaqueCount = 0
            var magentaLeakCount = 0
            val total = img.width * img.height
            for (y in 0 until img.height) {
                for (x in 0 until img.width) {
                    val argb = img.getRGB(x, y)
                    val a = (argb ushr 24) and 0xFF
                    val r = (argb ushr 16) and 0xFF
                    val g = (argb ushr 8) and 0xFF
                    val b = argb and 0xFF
                    if (a > 24) opaqueCount++
                    if (r > 235 && g < 25 && b > 235 && a > 200) {
                        magentaLeakCount++
                    }
                }
            }
            val opaquePct = 100.0 * opaqueCount / total.toDouble()
            assertTrue("$name opaque coverage ${"%.1f".format(opaquePct)}% < 8%", opaquePct >= 8.0)
            assertEquals("$name has $magentaLeakCount unmasked pure magenta pixels", 0, magentaLeakCount)
        }
    }

    @Test
    fun carrierIslandHitboxAlignsWithRenderedDauntlessSuperstructure() {
        val file = File(resolveSpritesDir(), "carrier_dauntless.png")
        assertTrue("Missing carrier_dauntless.png", file.isFile)
        val img: BufferedImage = ImageIO.read(file)

        // SortieRenderer draws carrier_dauntless at x=100, y=SEA_Y-11 (47), w=470, h=104 (Y-up)
        val drawX = 100f
        val drawY = WorldConstants.SEA_Y - 11f
        val drawW = 470f
        val drawH = 104f
        val towerFloorY = WorldConstants.CARRIER_DECK_Y + 8f

        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var topY = Float.NEGATIVE_INFINITY
        for (py in 0 until img.height) {
            val wy = drawY + ((img.height - 1 - py) / img.height.toFloat()) * drawH
            if (wy <= towerFloorY) continue
            for (px in 0 until img.width) {
                val alpha = (img.getRGB(px, py) ushr 24) and 0xFF
                if (alpha > 24) {
                    val wx = drawX + (px / img.width.toFloat()) * drawW
                    if (wx < minX) minX = wx
                    if (wx > maxX) maxX = wx
                    if (wy > topY) topY = wy
                }
            }
        }

        assertTrue("Expected opaque carrier superstructure pixels above y=$towerFloorY", minX < maxX)
        assertTrue(
            "CARRIER_ISLAND_MIN_X=${WorldConstants.CARRIER_ISLAND_MIN_X} must align within 10u of sprite minX=$minX",
            kotlin.math.abs(WorldConstants.CARRIER_ISLAND_MIN_X - minX) <= 10f,
        )
        assertTrue(
            "CARRIER_ISLAND_MAX_X=${WorldConstants.CARRIER_ISLAND_MAX_X} must align within 10u of sprite maxX=$maxX",
            kotlin.math.abs(WorldConstants.CARRIER_ISLAND_MAX_X - maxX) <= 10f,
        )
        assertTrue(
            "CARRIER_ISLAND_TOP_Y=${WorldConstants.CARRIER_ISLAND_TOP_Y} must align within 10u of sprite topY=$topY",
            kotlin.math.abs(WorldConstants.CARRIER_ISLAND_TOP_Y - topY) <= 10f,
        )
    }
}
