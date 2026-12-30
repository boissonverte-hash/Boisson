package app.depuis.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import app.depuis.R
import kotlinx.coroutines.launch

/** Assez long pour lire et décider, assez court pour ne pas lasser. */
private const val HOLD_MS = 1_200

/** Couvre d'une couleur, avec une opacité lue au moment du dessin. */
fun Modifier.shade(color: Color, alpha: () -> Float): Modifier =
    drawWithContent {
        drawContent()
        drawRect(color, alpha = alpha().coerceIn(0f, 1f))
    }

/**
 * Bouton à maintenir : un verrou ne se ferme pas d'un geste distrait. Les lecteurs d'écran,
 * qui ne savent pas maintenir, le déclenchent d'un double appui comme un bouton ordinaire.
 */
@Composable
fun HoldButton(text: String, color: Color, closing: Boolean, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val done by rememberUpdatedState(onDone)
    var tooShort by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .drawBehind { drawRect(color, size = Size(size.width * progress.value, size.height), alpha = 0.45f) }
            .border(1.dp, color.copy(alpha = 0.7f), shape)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = text
                onClick {
                    done()
                    true
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        val hold = scope.launch {
                            progress.animateTo(1f, tween((HOLD_MS * (1 - progress.value)).toInt(), easing = LinearEasing))
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            done()
                        }
                        tryAwaitRelease()
                        if (progress.value < 1f) {
                            hold.cancel()
                            tooShort = true
                            scope.launch { progress.animateTo(0f, tween(250)) }
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val locked = (progress.value >= 1f) == closing
            Icon(
                painterResource(if (locked) R.drawable.ic_lock_closed else R.drawable.ic_lock_open),
                contentDescription = null,
                tint = color,
            )
            Text(if (tooShort) "Garde le doigt appuyé" else text, style = MaterialTheme.typography.titleMedium)
        }
    }
}
