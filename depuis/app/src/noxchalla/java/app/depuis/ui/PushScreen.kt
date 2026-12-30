package app.depuis.ui

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.depuis.AppViewModel
import app.depuis.R
import app.depuis.TASK_TURNS
import app.depuis.creed.Lock
import app.depuis.creed.taskPool
import app.depuis.model.Creed
import app.depuis.model.Task
import kotlinx.coroutines.delay

private const val START_MS = 5 * 60_000L

/** Devant une tâche qu'on repousse : trois verrous à ouvrir, puis cinq minutes pour commencer. */
@Composable
fun PushScreen(task: Task, creed: Creed, vm: AppViewModel) {
    val messages = rememberMessages(vm, creed, TASK_TURNS, ::taskPool)
    var step by rememberSaveable { mutableIntStateOf(0) }

    if (step < Lock.entries.size) {
        LockSequence(step, closing = false, messages, onClose = vm::back, onHeld = { step++ })
    } else {
        Begin(task, vm)
    }
}

@Composable
private fun Begin(task: Task, vm: AppViewModel) {
    var start by rememberSaveable { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val left = (START_MS - (now - start)).coerceIn(0, START_MS)
    LaunchedEffect(start) {
        while (now - start < START_MS) {
            now = SystemClock.elapsedRealtime()
            delay(250)
        }
    }
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    FullScreen(
        image = R.drawable.decor_jour,
        top = {
            IconButton(onClick = vm::back) { Icon(painterResource(R.drawable.ic_close), "Fermer") }
            Spacer(Modifier.weight(1f))
            LocksRow(R.drawable.ic_lock_open, Modifier.padding(end = 12.dp))
        },
        bottom = {
            PrimaryButton(
                "C'est fait",
                {
                    vm.setDone(task.id, true)
                    vm.back()
                },
                Modifier.fillMaxWidth(),
            )
            TextButton(
                onClick = {
                    now = SystemClock.elapsedRealtime()
                    start = now
                },
                Modifier.fillMaxWidth(),
            ) { Text("Encore cinq minutes") }
        },
    ) {
        Text(
            if (left == 0L) "Tu as commencé. Continue si tu peux." else "Bismillah. Cinq minutes, pas plus.",
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(task.title, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
        if (task.whenWhere.isNotBlank()) Note(task.whenWhere)
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val color = MaterialTheme.colorScheme.primary
            val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
            Canvas(Modifier.size(72.dp)) {
                val line = Stroke(4.dp.toPx(), cap = StrokeCap.Round)
                drawRing(track, 1f, line)
                drawRing(color, left / START_MS.toFloat(), line)
            }
            val seconds = (left + 999) / 1000
            Text(
                "%d:%02d".format(seconds / 60, seconds % 60),
                Modifier.padding(start = 20.dp),
                style = CounterStyle.copy(fontSize = 40.sp),
            )
        }
    }
}
