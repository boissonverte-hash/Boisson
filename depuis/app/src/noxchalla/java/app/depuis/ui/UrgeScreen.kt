package app.depuis.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.depuis.AppViewModel
import app.depuis.R
import app.depuis.Screen
import app.depuis.countTurn
import app.depuis.creed.Lineage
import app.depuis.creed.Lock
import app.depuis.creed.Message
import app.depuis.creed.Own
import app.depuis.creed.Pool
import app.depuis.creed.habitTheme
import app.depuis.creed.rotate
import app.depuis.creed.urgePool
import app.depuis.model.Creed
import app.depuis.model.Habit
import app.depuis.turnKey

/** Les textes de l'utilisateur pour un verrou : sa lignée, puis ses phrases. */
fun Creed.ownFor(lock: Lock): List<Message> =
    (if (lock == Lock.HONOR && ancestors.isNotEmpty()) listOf(Lineage(ancestors)) else emptyList()) +
        own.filter { it.lock == lock.name }.map { Own(it.text, it.source) }

/** Les trois textes de ce passage. Le passage est compté une fois, à l'ouverture. */
@Composable
fun rememberMessages(vm: AppViewModel, creed: Creed, key: String, pool: (Lock) -> Pool): List<Message> {
    val turn = rememberSaveable { creed.turns[key] ?: 0 }
    var counted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!counted) vm.countTurn(key)
        counted = true
    }
    return Lock.entries.map { lock -> pool(lock).let { rotate(turn, creed.ownFor(lock), it.themed, it.general) } }
}

/** Devant une envie : trois verrous à fermer, puis trois minutes pour la laisser passer. */
@Composable
fun UrgeScreen(habit: Habit, creed: Creed, vm: AppViewModel) {
    val theme = habit.habitTheme
    val messages = rememberMessages(vm, creed, theme.turnKey) { urgePool(it, theme) }
    var step by rememberSaveable { mutableIntStateOf(0) }

    if (step < Lock.entries.size) {
        LockSequence(step, closing = true, messages, onClose = vm::back, onHeld = { step++ })
    } else {
        Hold(habit, vm)
    }
}

@Composable
private fun Hold(habit: Habit, vm: AppViewModel) {
    val timer = rememberUrgeTimer()
    FullScreen(
        image = R.drawable.decor_soir,
        top = {
            IconButton(onClick = vm::back) { Icon(painterResource(R.drawable.ic_close), "Fermer") }
            Spacer(Modifier.weight(1f))
            LocksRow(R.drawable.ic_lock_closed, Modifier.padding(end = 12.dp))
        },
        bottom = {
            PrimaryButton("C'est passé", { vm.urgePassed(habit.id) }, Modifier.fillMaxWidth())
            if (timer.over) {
                Spacer(Modifier.height(4.dp))
                SecondaryButton("Encore trois minutes", timer::restart, Modifier.fillMaxWidth())
            }
            TextButton(onClick = { vm.open(Screen.LogLapse(habit.id)) }, Modifier.fillMaxWidth()) {
                Text("J'ai craqué")
            }
        },
    ) {
        Text("Les trois verrous sont fermés.", style = MaterialTheme.typography.headlineMedium)
        Text(
            if (timer.over) "Où en est l'envie ?" else "Laisse l'envie passer, sans la suivre.",
            Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(20.dp))
        Breathing(timer)
        if (habit.replacement.isNotBlank()) {
            Spacer(Modifier.height(20.dp))
            SectionTitle("Mon plan")
            PlanText(habit)
        }
        if (habit.why.isNotBlank()) {
            Spacer(Modifier.height(16.dp))
            SectionTitle("Pourquoi")
            Text(habit.why, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
fun LocksRow(icon: Int, modifier: Modifier = Modifier) {
    Row(modifier.clearAndSetSemantics {}) {
        Lock.entries.forEach { Icon(painterResource(icon), null, Modifier.padding(start = 6.dp).size(22.dp), tint = it.color) }
    }
}

/** Un anneau qui s'ouvre et se referme au rythme du souffle, le temps restant sur son bord. */
@Composable
private fun Breathing(timer: UrgeTimer) {
    val still = rememberStill()
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(104.dp)) {
            val line = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
            val radius = size.minDimension / 2 - line.width
            drawCircle(color, radius * (if (still) 0.8f else timer.scale) * 0.86f, alpha = 0.32f)
            drawRing(track, 1f, line)
            drawRing(color, timer.fractionLeft, line)
        }
        Column(Modifier.padding(start = 20.dp)) {
            Text(if (timer.inhaling) "Inspire" else "Expire", style = MaterialTheme.typography.titleLarge)
            Text(timer.timeLeft, style = CounterStyle.copy(fontSize = 30.sp))
        }
    }
}

fun DrawScope.drawRing(color: Color, fraction: Float, line: Stroke) {
    val inset = line.width
    drawArc(
        color,
        startAngle = -90f,
        sweepAngle = 360f * fraction.coerceIn(0f, 1f),
        useCenter = false,
        topLeft = Offset(inset, inset),
        size = Size(size.width - 2 * inset, size.height - 2 * inset),
        style = line,
    )
}

/** Avec plusieurs suivis : quelle envie ? */
@Composable
fun PickUrgeScreen(habits: List<Habit>, vm: AppViewModel) {
    Page(title = "Quelle envie ?", onBack = vm::back, closeIcon = true) {
        habits.forEach { habit ->
            SecondaryButton(
                habit.name,
                {
                    vm.back()
                    vm.open(Screen.Urge(habit.id))
                },
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
            )
        }
    }
}
