package app.depuis.ui

import android.content.res.Resources
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.depuis.R
import app.depuis.game.Gear
import app.depuis.model.Hero

/** Couleurs fixes des dessins, par lettre. */
private val palette: Map<Char, Int> = mapOf(
    'k' to 0x1A1423, 'w' to 0xFFF6DC,
    '1' to 0x3B4252, '2' to 0x6C7A92, '3' to 0xA9B7CC, '4' to 0xE3EBF5,
    'r' to 0xC8433F, 'R' to 0x8C2B3A, 'q' to 0xF07A5A,
    'y' to 0xF2B84B, 'Y' to 0xC07F2A, 'z' to 0xFFE28A,
    'g' to 0x5FAF4A, 'G' to 0x356F3F, 'j' to 0xA5DB72,
    'b' to 0x4B82D6, 'B' to 0x2C4B94, 'v' to 0x8FC4F5,
    'u' to 0x8A5BC7, 'U' to 0x53367F, 'i' to 0xC59BEB,
    'n' to 0x8C5A3C, 'N' to 0x573527, 'm' to 0xBE8A5A, 'p' to 0xE8877A,
)

/** Un choix de couleur : la teinte et son ombre. */
class Tint(val name: String, val main: Int, val shade: Int)

val skins = listOf(
    Tint("Très claire", 0xF6D3B5, 0xD9A583),
    Tint("Claire", 0xE8B48C, 0xC48A68),
    Tint("Mate", 0xC98F62, 0xA06C47),
    Tint("Brune", 0x8A5A3C, 0x6B4430),
    Tint("Noire", 0x5C3A2B, 0x44291F),
)
val hairColors = listOf(
    Tint("Brun", 0x7A4A2B, 0x4E2E1E),
    Tint("Noir", 0x3A3046, 0x261E30),
    Tint("Blond", 0xE8D28A, 0xB89A4E),
    Tint("Roux", 0xD0672F, 0x93421F),
    Tint("Gris", 0xC9CEDA, 0x8E95A8),
    Tint("Violet", 0x9A6BD0, 0x63418F),
)
val outfits = listOf(
    Tint("Vert", 0x3F8F6B, 0x2A6350),
    Tint("Rouge", 0xB5484A, 0x7E2F3C),
    Tint("Bleu", 0x4B74C4, 0x2F4B8A),
    Tint("Prune", 0x8A3F6B, 0x5E2A4E),
    Tint("Ocre", 0xC68A34, 0x8C5D22),
)
val hairStyles = listOf(
    "Court" to "cheveux_courts",
    "Long" to "cheveux_longs",
    "Bouclé" to "cheveux_boucles",
    "Capuche" to "cheveux_capuche",
)

private const val HERO_SIZE = 22

/** Les dessins de res/raw/sprites.txt, transformés en images à la demande. */
class SpriteBook(resources: Resources) {
    private val drawings: Map<String, List<String>> = buildMap {
        var name = ""
        var mirrored = false
        val rows = mutableListOf<String>()
        fun close() {
            if (name.isNotEmpty()) put(name, rows.map { if (mirrored) it + it.reversed() else it })
            rows.clear()
        }
        resources.openRawResource(R.raw.sprites).bufferedReader().forEachLine { line ->
            when {
                line.startsWith("#") || line.isBlank() -> Unit
                line.startsWith("[") -> {
                    close()
                    name = line.substringAfter('[').substringBefore(']')
                    mirrored = line.endsWith("miroir")
                }
                else -> rows += line
            }
        }
        close()
    }
    private val images = mutableMapOf<String, ImageBitmap>()

    operator fun get(name: String): ImageBitmap = images.getOrPut(name) {
        val rows = drawings.getValue(name)
        paint(rows[0].length, rows.size, listOf(name), palette)
    }

    /** Sans les bords vides : les pièces d'équipement sont dessinées à leur place sur le héros. */
    fun cropped(name: String): ImageBitmap = images.getOrPut("$name rogné") {
        val rows = drawings.getValue(name)
        val top = rows.indexOfFirst { row -> row.any { it != '.' } }
        val bottom = rows.indexOfLast { row -> row.any { it != '.' } }
        val left = rows.minOf { row -> row.indexOfFirst { it != '.' }.takeIf { it >= 0 } ?: row.length }
        val right = rows.maxOf { row -> row.indexOfLast { it != '.' } }
        val full = this[name].asAndroidBitmap()
        Bitmap.createBitmap(full, left, top, right - left + 1, bottom - top + 1).asImageBitmap()
    }

    fun hero(hero: Hero, gear: Set<Gear>): ImageBitmap {
        fun List<Tint>.pick(index: Int) = this[index.coerceIn(indices)]
        val skin = skins.pick(hero.skin)
        val hair = hairColors.pick(hero.hairColor)
        val outfit = outfits.pick(hero.outfit)
        val colors = palette + mapOf(
            's' to skin.main, 'S' to skin.shade,
            'h' to hair.main, 'H' to hair.shade,
            'c' to outfit.main, 'C' to outfit.shade,
        )
        val worn = gear.map { it.sprite }.toSet()
        // De l'arrière vers l'avant.
        val layers = listOf("cape", "corps", "plastron", hairStyles[hero.hair.coerceIn(hairStyles.indices)].second) +
            listOf("couronne", "bouclier", "bouclier_acier", "baton", "epee", "epee_aube")
        val always = Gear.entries.map { it.sprite }.toSet()
        return paint(HERO_SIZE, HERO_SIZE, layers.filter { it !in always || it in worn }, colors)
    }

    private fun paint(width: Int, height: Int, layers: List<String>, colors: Map<Char, Int>): ImageBitmap {
        val pixels = IntArray(width * height)
        for (layer in layers) {
            drawings.getValue(layer).forEachIndexed { y, row ->
                row.forEachIndexed { x, letter ->
                    colors[letter]?.let { pixels[y * width + x] = 0xFF000000.toInt() or it }
                }
            }
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
}

val LocalSprites = staticCompositionLocalOf<SpriteBook> { error("SpriteBook manquant") }

/** Un dessin dont chaque pixel fait un nombre entier de points d'écran, pour rester net. */
@Composable
fun PixelImage(image: ImageBitmap, pixel: Dp, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val scale = remember(pixel, density) { with(density) { pixel.roundToPx().coerceAtLeast(1) } }
    val width = image.width * scale
    val height = image.height * scale
    Canvas(with(density) { modifier.size(width.toDp(), height.toDp()) }) {
        drawImage(
            image,
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(width, height),
            filterQuality = FilterQuality.None,
        )
    }
}

@Composable
fun PixelIcon(name: String, pixel: Dp, modifier: Modifier = Modifier) =
    PixelImage(LocalSprites.current[name], pixel, modifier)
