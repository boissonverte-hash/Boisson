package app.depuis.ui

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.depuis.AppViewModel
import app.depuis.Screen
import app.depuis.model.Habit

/** Trois minutes pour laisser passer l'envie : respiration lente, puis sa raison et son plan. */
@Composable
fun UrgeScreen(habit: Habit, vm: AppViewModel) {
    val timer = rememberUrgeTimer()
    Page(
        title = habit.name,
        onBack = vm::back,
        closeIcon = true,
        bottomBar = {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).navigationBarsPadding()) {
                Button(onClick = { vm.urgePassed(habit.id) }, Modifier.fillMaxWidth()) { Text("C'est passé") }
                if (timer.over) {
                    OutlinedButton(
                        onClick = timer::restart,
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
            if (timer.over) "Où en est l'envie ?" else "Observe l'envie monter puis redescendre, sans la suivre.",
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(16.dp))
        BreathingCircle(timer)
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
private fun BreathingCircle(timer: UrgeTimer) {
    val still = rememberStill()
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(232.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant))
        Box(
            Modifier
                .size(232.dp)
                .graphicsLayer {
                    val scale = if (still) 0.8f else timer.scale
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (timer.inhaling) "Inspire" else "Expire",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                timer.timeLeft,
                style = CounterStyle.copy(fontSize = 34.sp),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}
