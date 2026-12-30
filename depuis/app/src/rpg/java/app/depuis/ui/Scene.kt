package app.depuis.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.depuis.game.Monster
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.sin

/** Un paysage : trois bandes de ciel, deux rangées de relief, le sol. */
class Biome(
    val sky: List<Int>,
    val far: Int,
    val near: Int,
    val ground: Int,
    val groundDark: Int,
    val stars: Boolean = false,
    /** Relief : haut et doux pour des collines, petit pas pour des ruines ou des pics. */
    val jag: Int = 1,
)

val meadow = Biome(listOf(0x4F8FC4, 0x7DB4D8, 0xB8DCE0), 0x6FA88C, 0x3F7D5E, 0x5A9A4A, 0x3D7440)

val Monster.biome: Biome
    get() = when (this) {
        Monster.SLIME -> meadow
        Monster.GHOST -> Biome(listOf(0x1E2350, 0x343A72, 0x5A5A96), 0x3A3F6E, 0x262A50, 0x3E4A5E, 0x2B3447, stars = true)
        Monster.DRAGON -> Biome(listOf(0x4A2140, 0x8A3448, 0xD0683F), 0x6A2A3E, 0x3E1C30, 0x5A3A3E, 0x40272F, jag = 3)
        Monster.SKULL -> Biome(listOf(0xC98A55, 0xDDAA6E, 0xF0CE94), 0xB9824F, 0x966340, 0xD0A262, 0xAE8049, jag = 2)
        Monster.MIMIC -> Biome(listOf(0x2A2E3C, 0x343A4B, 0x424A5E), 0x353B4C, 0x272B39, 0x5A5F70, 0x444959, jag = 4)
        Monster.EYE -> Biome(listOf(0x2B1D4A, 0x4C2F6E, 0x7C4A8C), 0x44306A, 0x2C2048, 0x3F5A56, 0x2C4242, stars = true, jag = 2)
    }

/** Dessine le paysage derrière le contenu, en gros pixels. */
fun Modifier.landscape(biome: Biome, pixel: Dp = 3.dp): Modifier = drawWithCache {
    val scale = pixel.roundToPx().coerceAtLeast(1)
    val columns = ceil(size.width / scale).toInt().coerceAtLeast(1)
    val rows = ceil(size.height / scale).toInt().coerceAtLeast(1)
    val image = Bitmap.createBitmap(paintLandscape(biome, columns, rows), columns, rows, Bitmap.Config.ARGB_8888).asImageBitmap()
    onDrawBehind {
        drawImage(
            image,
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(columns * scale, rows * scale),
            filterQuality = FilterQuality.None,
        )
    }
}

internal fun paintLandscape(biome: Biome, columns: Int, rows: Int): IntArray {
    val pixels = IntArray(columns * rows)
    val groundTop = (rows * 0.72f).toInt()
    val band = (groundTop / 3).coerceAtLeast(1)
    for (x in 0 until columns) {
        val farTop = groundTop - ridge(x, rows * 0.30f, biome.jag, 0f)
        val nearTop = groundTop - ridge(x, rows * 0.15f, biome.jag, 2.1f)
        for (y in 0 until rows) {
            val color = when {
                y >= groundTop -> ground(biome, x, y - groundTop)
                y >= nearTop -> biome.near
                y >= farTop -> biome.far
                biome.stars && noise(x, y) % 97 == 0 && y < band * 2 -> 0xFFF6DC
                else -> {
                    val step = (y / band).coerceAtMost(2)
                    // Une rangée en damier adoucit le passage d'une bande à l'autre.
                    val blend = y % band == band - 1 && step < 2 && (x + y) % 2 == 0
                    biome.sky[if (blend) step + 1 else step]
                }
            }
            pixels[y * columns + x] = 0xFF000000.toInt() or color
        }
    }
    return pixels
}

private fun ridge(x: Int, height: Float, jag: Int, phase: Float): Int {
    val at = (x / jag) * jag
    val wave = sin(at * 2 * PI / 41 + phase) * 0.5 + sin(at * 2 * PI / 17 + phase * 3) * 0.25
    return (height * (0.7 + wave * 0.6)).toInt().coerceAtLeast(1)
}

private fun ground(biome: Biome, x: Int, depth: Int): Int = when {
    depth == 0 -> biome.groundDark
    noise(x, depth) % 11 == 0 -> biome.groundDark
    else -> biome.ground
}

/** Pseudo-hasard fixe : le décor est le même à chaque ouverture. */
private fun noise(x: Int, y: Int): Int {
    val mixed = x * 374_761_393 + y * 668_265_263
    return ((mixed xor (mixed ushr 13)) * 1_274_126_177 ushr 8) and 0xFFFF
}

/**
 * Le personnage monte et descend d'un pixel, comme s'il respirait. Deux dessins toutes les 1,2 seconde
 * plutôt qu'une animation continue : l'écran n'est pas redessiné soixante fois par seconde pour rien.
 */
@Composable
fun Modifier.idle(pixel: Dp, phase: Long = 0): Modifier {
    if (rememberStill()) return this
    val owner = LocalLifecycleOwner.current
    val low by produceState(false, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            delay(phase)
            while (true) {
                delay(600)
                value = !value
            }
        }
    }
    return offset { IntOffset(0, if (low) pixel.roundToPx() else 0) }
}
