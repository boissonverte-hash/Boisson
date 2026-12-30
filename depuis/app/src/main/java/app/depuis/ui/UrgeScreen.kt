package app.depuis.ui

import android.os.SystemClock
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.depuis.AppViewModel
import app.depuis.Screen
import app.depuis.model.Habit

private const val SESSION_MS = 3 * 60_000L
private const val INHALE_MS = 4_000L
private const val BREATH_MS = 10_000L

/** Trois minutes pour laisser passer l'envie : respiration lente, puis sa raison et son plan. */
@Composable
fun UrgeScreen(habit: Habit, vm: AppViewModel) {
    var startedAt by rememberSaveable { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(Unit) {
        while (true) withInfiniteAnimationFrameMillis { now = SystemClock.elapsedRealtime() }
    }
    val secondsLeft by remember {
        derivedStateOf { ((SESSION_MS - (now - startedAt)).coerceAtLeast(0) + 999) / 1000 }
    }
    val over by remember { derivedStateOf { secondsLeft == 0L } }

    KeepScreenOn()
    Page(
        title = habit.name,
        onBack = vm::back,
        closeIcon = true,
        bottomBar = {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).navigationBarsPadding()) {
                Button(onClick = { vm.urgePassed(habit.id) }, Modifier.fillMaxWidth()) { Text("C'est passé") }
                if (over) {
                    OutlinedButton(
                        onClick = {
                            now = SystemClock.elapsedRealtime()
                            startedAt = now
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Encore trois minutes") }
                }
                TextButton(onClick = { vm.open(Screen.LogLapse(habit.id)) }, Modifier.fillMaxWidth()) {
                    Text("J'ai craqué")
                }
            }
        },
    ) {
        Text(
            if (over) "Où en est l'envie ?" else "Observe l'envie monter puis redescendre, sans la suivre.",
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(16.dp))
        BreathingCircle(
            breathMs = { (now - startedAt) % BREATH_MS },
            timeLeft = "%d:%02d".format(secondsLeft / 60, secondsLeft % 60),
        )
        Spacer(Modifier.height(16.dp))
        if (habit.replacement.isNotBlank()) {
            SectionTitle("Mon plan")
            PlanText(habit)
            Spacer(Modifier.height(16.dp))
        }
        if (habit.why.isNotBlank()) {
            SectionTitle("Pourquoi")
            Text(habit.why, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun BreathingCircle(breathMs: () -> Long, timeLeft: String) {
    val inhaling by remember { derivedStateOf { breathMs() < INHALE_MS } }
    val resolver = LocalContext.current.contentResolver
    val still = remember {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(232.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant))
        Box(
            Modifier
                .size(232.dp)
                .graphicsLayer {
                    val scale = if (still) 0.8f else breathScale(breathMs())
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (inhaling) "Inspire" else "Expire",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                timeLeft,
                style = CounterStyle.copy(fontSize = 34.sp),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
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

@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}
