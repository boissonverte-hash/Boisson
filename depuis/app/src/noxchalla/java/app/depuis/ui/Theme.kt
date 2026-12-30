package app.depuis.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.depuis.R
import app.depuis.creed.Lock

/** Fonds sombres, dans la continuité des images : la version n'a pas de thème clair. */
const val ALWAYS_DARK = true

/** Couleurs prises sur les images : nuit, pierre éclairée, neige. */
private val Night = Color(0xFF10151B)
private val Slate = Color(0xFF1A222B)
private val SlateHigh = Color(0xFF232D38)
private val Snow = Color(0xFFEDE9E1)
private val Mist = Color(0xFFAEB6BD)
private val Stone = Color(0xFFE2CFA8)
private val StoneInk = Color(0xFF2B2314)

private val Colors = darkColorScheme(
    primary = Stone,
    onPrimary = StoneInk,
    primaryContainer = Color(0xFF4A3F2A),
    onPrimaryContainer = Color(0xFFF3E6CB),
    secondary = Stone,
    onSecondary = StoneInk,
    secondaryContainer = Color(0xFF34404C),
    onSecondaryContainer = Snow,
    tertiary = Stone,
    onTertiary = StoneInk,
    tertiaryContainer = Color(0xFF4A3F2A),
    onTertiaryContainer = Color(0xFFF3E6CB),
    background = Night,
    onBackground = Snow,
    surface = Night,
    onSurface = Snow,
    surfaceVariant = SlateHigh,
    onSurfaceVariant = Mist,
    surfaceContainerLowest = Slate,
    surfaceContainerLow = Slate,
    surfaceContainer = Color(0xFF151C23),
    surfaceContainerHigh = SlateHigh,
    surfaceContainerHighest = Color(0xFF2C3844),
    outline = Color(0xFF7E8993),
    outlineVariant = Color(0xFF313D49),
    inverseSurface = Snow,
    inverseOnSurface = Color(0xFF1A222B),
    inversePrimary = Color(0xFF6D5A34),
    error = Color(0xFFF0A79A),
    onError = Color(0xFF4A120A),
)

val Lock.color: Color
    get() = when (this) {
        Lock.FAITH -> Color(0xFFA9D3B4)
        Lock.HONOR -> Stone
        Lock.SCIENCE -> Color(0xFF9CCBE8)
    }

val Spectral = FontFamily(Font(R.font.spectral), Font(R.font.spectral_medium, FontWeight.Medium))
val Amiri = FontFamily(Font(R.font.amiri))

/** Chiffres à chasse fixe : le compteur ne bouge pas quand un chiffre change. */
val CounterStyle = TextStyle(
    fontFamily = Spectral,
    fontFeatureSettings = "lnum, tnum",
    letterSpacing = (-0.02).em,
)

/** Vérifiées sur ce fond, y compris pour les daltonismes. */
@Composable
fun chartLook(): ChartLook =
    ChartLook(Color(0xFFB98A3E), Color(0xFF4E8FC7), MaterialTheme.colorScheme.background, square = false)

private val Type = Typography().run {
    copy(
        headlineMedium = headlineMedium.copy(fontFamily = Spectral, fontSize = 30.sp, lineHeight = 36.sp),
        headlineSmall = headlineSmall.copy(fontFamily = Spectral, fontSize = 23.sp, lineHeight = 30.sp),
        titleLarge = titleLarge.copy(fontFamily = Spectral, fontSize = 23.sp),
        titleMedium = titleMedium.copy(fontSize = 17.sp),
    )
}

@Composable
fun DepuisTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = Type) {
        // Les écrans plein cadre posent leur texte directement sur l'image.
        CompositionLocalProvider(LocalContentColor provides Colors.onBackground, content = content)
    }
}
