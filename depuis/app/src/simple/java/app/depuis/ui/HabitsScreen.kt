package app.depuis.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.depuis.R
import app.depuis.Screen
import app.depuis.model.Habit
import app.depuis.model.currentSince
import app.depuis.model.elapsedBetween
import app.depuis.model.milestoneProgress
import app.depuis.model.savedMinutes
import java.time.ZoneId

@Composable
fun HabitsScreen(habits: List<Habit>, now: Long, open: (Screen) -> Unit) {
    if (habits.isEmpty()) {
        EmptyHabits { open(Screen.HabitEdit(null)) }
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(habits, key = { it.id }) { habit ->
            HabitCard(
                habit,
                now,
                onOpen = { open(Screen.HabitDetail(habit.id)) },
                onUrge = { open(Screen.Urge(habit.id)) },
            )
        }
        item {
            TextButton(onClick = { open(Screen.HabitEdit(null)) }) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = null)
                Text("Suivre autre chose", Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
private fun HabitCard(habit: Habit, now: Long, onOpen: () -> Unit, onUrge: () -> Unit) {
    val zone = ZoneId.systemDefault()
    val duration = elapsedBetween(habit.currentSince, now, zone).big()
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(habit.name, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Counter(duration, 52.sp)
            duration.detail?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(16.dp))
            MilestoneBar(milestoneProgress(habit.currentSince, now, zone))
            if (habit.timeMinutes > 0) {
                Spacer(Modifier.height(4.dp))
                Note("Temps économisé : " + formatSaved(habit.savedMinutes(now, zone)))
            }
            Spacer(Modifier.height(16.dp))
            FilledTonalButton(onClick = onUrge, modifier = Modifier.fillMaxWidth()) { Text("J'ai une envie") }
        }
    }
}

@Composable
fun ColumnScope.DetailHeader(habit: Habit, now: Long) {
    val zone = ZoneId.systemDefault()
    val duration = elapsedBetween(habit.currentSince, now, zone).big()
    Counter(duration, 88.sp)
    duration.detail?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
    Note("Depuis ${formatMoment(habit.currentSince, now, zone)}")
    Spacer(Modifier.height(20.dp))
    MilestoneBar(milestoneProgress(habit.currentSince, now, zone))
}

@Composable
private fun EmptyHabits(onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Qu'est-ce que tu arrêtes ?", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "Donne-lui un nom et une date de départ. L'app compte le temps à partir de là.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onAdd) { Text("Commencer un suivi") }
    }
}
