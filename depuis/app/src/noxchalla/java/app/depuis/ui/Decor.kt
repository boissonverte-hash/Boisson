package app.depuis.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import app.depuis.R
import app.depuis.creed.Lock

val Lock.image: Int
    @DrawableRes get() = when (this) {
        Lock.FAITH -> R.drawable.decor_foi
        Lock.HONOR -> R.drawable.decor_honneur
        Lock.SCIENCE -> R.drawable.decor_science
    }

/** La même vallée, à la lumière du moment. */
@DrawableRes
fun valley(hour: Int): Int = when (hour) {
    in 8..16 -> R.drawable.decor_jour
    in 5..7, in 17..20 -> R.drawable.decor_soir
    else -> R.drawable.decor_nuit
}

/**
 * Image en haut de l'écran, fondue dans le fond. [veil] l'assombrit, de 0 à 1,
 * quand un texte long passe devant.
 */
@Composable
fun Backdrop(@DrawableRes image: Int, veil: () -> Float = { 0f }) {
    val night = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxSize().background(night)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1 / 1.3f)) {
            Photo(image)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to night.copy(alpha = 0.35f), 0.2f to Color.Transparent, 0.42f to Color.Transparent, 0.8f to night.copy(alpha = 0.85f), 1f to night)))
            Box(Modifier.fillMaxSize().shade(night, veil))
        }
    }
}

@Composable
fun Photo(@DrawableRes image: Int, modifier: Modifier = Modifier, alignment: Alignment = Alignment.TopCenter) {
    Image(
        painterResource(image),
        contentDescription = null,
        modifier.fillMaxSize(),
        alignment = alignment,
        contentScale = ContentScale.Crop,
    )
}
