package app.depuis.ui

import android.os.SystemClock
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView

private const val SESSION_MS = 3 * 60_000L
private const val INHALE_MS = 4_000L
private const val BREATH_MS = 10_000L

/** Trois minutes de respiration lente. La même mesure pour toutes les versions. */
class UrgeTimer(private val start: MutableLongState) {
    private var now by mutableLongStateOf(SystemClock.elapsedRealtime())
    private val elapsed get() = (now - start.longValue).coerceAtLeast(0)
    private val breath get() = elapsed % BREATH_MS

    val secondsLeft by derivedStateOf { ((SESSION_MS - elapsed).coerceAtLeast(0) + 999) / 1000 }
    val over by derivedStateOf { secondsLeft == 0L }
    val inhaling by derivedStateOf { breath < INHALE_MS }
    val timeLeft: String get() = "%d:%02d".format(secondsLeft / 60, secondsLeft % 60)

    /** À lire au moment du dessin : change à chaque image. */
    val scale: Float get() = breathScale(breath)

    /** Part du temps restant, de 1 à 0. */
    val fractionLeft: Float get() = secondsLeft * 1000f / SESSION_MS

    fun tick() {
        now = SystemClock.elapsedRealtime()
    }

    fun restart() {
        tick()
        start.longValue = now
    }
}

@Composable
fun rememberUrgeTimer(): UrgeTimer {
    val start = rememberSaveable { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val timer = remember(start) { UrgeTimer(start) }
    LaunchedEffect(timer) { while (true) withInfiniteAnimationFrameMillis { timer.tick() } }
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    return timer
}

/** Vrai si les animations sont coupées dans les réglages du téléphone. */
@Composable
fun rememberStill(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/** 4 secondes d'inspiration, 6 d'expiration : environ six respirations par minute. */
internal fun breathScale(breathMs: Long): Float {
    val filled = if (breathMs < INHALE_MS) {
        breathMs / INHALE_MS.toFloat()
    } else {
        1f - (breathMs - INHALE_MS) / (BREATH_MS - INHALE_MS).toFloat()
    }
    return 0.6f + 0.4f * FastOutSlowInEasing.transform(filled)
}
