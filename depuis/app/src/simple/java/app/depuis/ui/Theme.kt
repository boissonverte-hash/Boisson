package app.depuis.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Cette version suit le thème clair ou sombre du téléphone. */
const val ALWAYS_DARK = false

private val Light = lightColorScheme(
    primary = Color(0xFF1E5E52),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFE6DF),
    onPrimaryContainer = Color(0xFF0B332B),
    secondary = Color(0xFF1E5E52),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3E4DE),
    onSecondaryContainer = Color(0xFF1C322C),
    tertiary = Color(0xFF1E5E52),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCFE6DF),
    onTertiaryContainer = Color(0xFF0B332B),
    background = Color(0xFFF3F6F5),
    onBackground = Color(0xFF15201D),
    surface = Color(0xFFF3F6F5),
    onSurface = Color(0xFF15201D),
    surfaceVariant = Color(0xFFE1E9E6),
    onSurfaceVariant = Color(0xFF4F5F5A),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBFCFC),
    surfaceContainer = Color(0xFFEAF0EE),
    surfaceContainerHigh = Color(0xFFFBFCFC),
    surfaceContainerHighest = Color(0xFFE1E9E6),
    outline = Color(0xFF74847F),
    outlineVariant = Color(0xFFCAD6D2),
    inverseSurface = Color(0xFF26332F),
    inverseOnSurface = Color(0xFFEAF0EE),
    inversePrimary = Color(0xFF8CD0BF),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF8CD0BF),
    onPrimary = Color(0xFF06372D),
    primaryContainer = Color(0xFF1F4A41),
    onPrimaryContainer = Color(0xFFCFE6DF),
    secondary = Color(0xFF8CD0BF),
    onSecondary = Color(0xFF06372D),
    secondaryContainer = Color(0xFF263B35),
    onSecondaryContainer = Color(0xFFD3E2DD),
    tertiary = Color(0xFF8CD0BF),
    onTertiary = Color(0xFF06372D),
    tertiaryContainer = Color(0xFF1F4A41),
    onTertiaryContainer = Color(0xFFCFE6DF),
    background = Color(0xFF0E1413),
    onBackground = Color(0xFFE1E8E5),
    surface = Color(0xFF0E1413),
    onSurface = Color(0xFFE1E8E5),
    surfaceVariant = Color(0xFF2A3633),
    onSurfaceVariant = Color(0xFFA9B8B3),
    surfaceContainerLowest = Color(0xFF18211F),
    surfaceContainerLow = Color(0xFF18211F),
    surfaceContainer = Color(0xFF141C1A),
    surfaceContainerHigh = Color(0xFF1E2826),
    surfaceContainerHighest = Color(0xFF2A3633),
    outline = Color(0xFF7D8E88),
    outlineVariant = Color(0xFF32403C),
    inverseSurface = Color(0xFFE1E8E5),
    inverseOnSurface = Color(0xFF1C2623),
    inversePrimary = Color(0xFF1E5E52),
)

/** Chiffres à chasse fixe : le compteur ne bouge pas quand un chiffre change. */
val CounterStyle = TextStyle(
    fontWeight = FontWeight.Light,
    fontFeatureSettings = "tnum",
    letterSpacing = (-0.03).em,
)

/** Vérifiées sur chaque fond, y compris pour les daltonismes. */
@Composable
fun chartLook(): ChartLook = if (isSystemInDarkTheme()) {
    ChartLook(Color(0xFF1C9A78), Color(0xFFC97236), MaterialTheme.colorScheme.background, square = false)
} else {
    ChartLook(Color(0xFF0F8A6A), Color(0xFFB8501F), MaterialTheme.colorScheme.background, square = false)
}

private val Type = Typography().run {
    copy(
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.Medium, fontSize = 22.sp),
        titleMedium = titleMedium.copy(fontSize = 17.sp),
    )
}

@Composable
fun DepuisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = Type,
        content = content,
    )
}
