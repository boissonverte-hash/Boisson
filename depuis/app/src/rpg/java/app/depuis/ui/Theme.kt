package app.depuis.ui

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.depuis.R

/** Un seul décor, de nuit, quel que soit le thème du téléphone. */
const val ALWAYS_DARK = true

val Night = Color(0xFF141A30)
val Panel = Color(0xFF232A47)
val PanelEdge = Color(0xFF5B689C)
val Parchment = Color(0xFFFFF6DC)
val Gold = Color(0xFFF2B84B)
val GoldShade = Color(0xFFB0732A)
val Blood = Color(0xFFD9534A)
val BloodTrack = Color(0xFF4A2436)
private val Ink = Color(0xFF1A1423)
private val Muted = Color(0xFFB4BDDB)

private val Colors = darkColorScheme(
    primary = Gold,
    onPrimary = Ink,
    primaryContainer = Color(0xFF4A3B22),
    onPrimaryContainer = Color(0xFFFFE28A),
    secondary = Gold,
    onSecondary = Ink,
    secondaryContainer = Color(0xFF4A3B22),
    onSecondaryContainer = Color(0xFFFFE28A),
    tertiary = Gold,
    onTertiary = Ink,
    tertiaryContainer = Color(0xFF4A3B22),
    onTertiaryContainer = Color(0xFFFFE28A),
    background = Night,
    onBackground = Parchment,
    surface = Night,
    onSurface = Parchment,
    surfaceVariant = Color(0xFF323B60),
    onSurfaceVariant = Muted,
    surfaceContainerLowest = Panel,
    surfaceContainerLow = Panel,
    surfaceContainer = Panel,
    surfaceContainerHigh = Panel,
    surfaceContainerHighest = Color(0xFF323B60),
    outline = Color(0xFF8490BD),
    outlineVariant = Color(0xFF3D4770),
    error = Color(0xFFFF9C8E),
    onError = Ink,
    inverseSurface = Parchment,
    inverseOnSurface = Ink,
    inversePrimary = Color(0xFF8A5210),
)

/** Un rectangle dont les coins sont entaillés d'une marche : la fenêtre des vieux jeux. */
class PixelShape(private val step: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val s = with(density) { step.toPx() }.coerceAtMost(minOf(size.width, size.height) / 4)
        val (w, h) = size
        return Outline.Generic(
            Path().apply {
                moveTo(s, 0f)
                lineTo(w - s, 0f)
                lineTo(w - s, s)
                lineTo(w, s)
                lineTo(w, h - s)
                lineTo(w - s, h - s)
                lineTo(w - s, h)
                lineTo(s, h)
                lineTo(s, h - s)
                lineTo(0f, h - s)
                lineTo(0f, s)
                lineTo(s, s)
                close()
            },
        )
    }
}

private val Notched = Shapes().run {
    // Les formes de Material attendent des coins : on ne remplace que ce qui se dessine à l'écran (voir Components).
    copy(
        extraSmall = CutCornerShape(0.dp),
        small = CutCornerShape(4.dp),
        medium = CutCornerShape(4.dp),
        large = CutCornerShape(6.dp),
        extraLarge = CutCornerShape(6.dp),
    )
}

/** Titres, chiffres et boutons. */
val Display = FontFamily(Font(R.font.jersey10))

/** Texte courant : plus fine, donc plus lisible sur plusieurs lignes. */
private val Body = FontFamily(Font(R.font.vt323))

val CounterStyle = TextStyle(fontFamily = Display)

private fun display(size: Int) = TextStyle(fontFamily = Display, fontSize = size.sp, lineHeight = (size + 2).sp)
private fun body(size: Int) = TextStyle(fontFamily = Body, fontSize = size.sp, lineHeight = (size + 2).sp)

private val Type = Typography().copy(
    displayLarge = display(64),
    displayMedium = display(52),
    displaySmall = display(44),
    headlineLarge = display(40),
    headlineMedium = display(34),
    headlineSmall = display(28),
    titleLarge = display(28),
    titleMedium = display(24),
    titleSmall = display(24),
    bodyLarge = body(22),
    bodyMedium = body(20),
    bodySmall = body(19),
    labelLarge = display(22),
    labelMedium = display(20),
    labelSmall = body(17),
)

@Composable
fun DepuisTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = Type, shapes = Notched, content = content)
}

/** Vérifiées sur le fond de nuit, y compris pour les daltonismes. */
@Composable
fun chartLook(): ChartLook = ChartLook(Color(0xFFC98A1E), Color(0xFF4B8FE0), Night, square = true)
