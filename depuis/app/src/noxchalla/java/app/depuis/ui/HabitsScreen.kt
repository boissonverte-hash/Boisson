package app.depuis.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.depuis.R
import app.depuis.Screen
import app.depuis.creed.daily
import app.depuis.model.Habit
import app.depuis.model.atZone
import app.depuis.model.currentSince
import app.depuis.model.elapsedBetween
import app.depuis.model.milestoneProgress
import app.depuis.model.savedMinutes
import java.time.LocalDate
import java.time.ZoneId

/** Le même verset toute la journée. */
fun verseOf(day: LocalDate): String = daily[Math.floorMod(day.toEpochDay(), daily.size)]

@Composable
fun HabitsScreen(habits: List<Habit>, now: Long, open: (Screen) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item(key = "verset") { VerseHeader(now, onAbout = { open(Screen.About) }) }
        if (habits.isEmpty()) {
            item(key = "vide") { EmptyHabits { open(Screen.HabitEdit(null)) } }
        } else {
            items(habits, key = { it.id }) { habit ->
                HabitCard(habit, now) { open(Screen.HabitDetail(habit.id)) }
            }
            item(key = "ajout") {
                TextButton(onClick = { open(Screen.HabitEdit(null)) }, Modifier.padding(horizontal = 8.dp)) {
                    Icon(painterResource(R.drawable.ic_add), contentDescription = null)
                    Text("Suivre autre chose", Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

/** Le paysage de l'heure et le verset du jour. */
@Composable
private fun VerseHeader(now: Long, onAbout: () -> Unit) {
    val time = now.atZone(ZoneId.systemDefault())
    val night = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxWidth()) {
        Box(Modifier.matchParentSize()) {
            // Cadré sur la montagne et la tour plutôt que sur le ciel.
            Photo(valley(time.hour), alignment = BiasAlignment(0f, -0.1f))
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to night.copy(alpha = 0.45f),
                        0.22f to night.copy(alpha = 0.05f),
                        0.42f to night.copy(alpha = 0.2f),
                        0.68f to night.copy(alpha = 0.78f),
                        1f to night,
                    ),
                ),
            )
        }
        Column(Modifier.statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Noxchalla", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onAbout) {
                    Icon(painterResource(R.drawable.ic_info), "Sauvegarde, sécurité et études")
                }
            }
            // Moins de paysage sur un petit écran, pour que le premier compteur se voie sans défiler.
            val screen = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
            Spacer(Modifier.height((screen - 660.dp).coerceIn(24.dp, 140.dp)))
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
                ScriptureText(rememberScriptures()[verseOf(time.toLocalDate())], big = false)
            }
        }
    }
}

@Composable
private fun HabitCard(habit: Habit, now: Long, onOpen: () -> Unit) {
    val zone = ZoneId.systemDefault()
    val duration = elapsedBetween(habit.currentSince, now, zone).big()
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(habit.name, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Counter(duration, 56.sp)
            duration.detail?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(16.dp))
            MilestoneBar(milestoneProgress(habit.currentSince, now, zone))
            if (habit.timeMinutes > 0) {
                Spacer(Modifier.height(4.dp))
                Note("Temps économisé : " + formatSaved(habit.savedMinutes(now, zone)))
            }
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
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Qu'est-ce que tu arrêtes ?", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Donne-lui un nom et une date de départ. Quand l'envie viendra, trois verrous se mettront entre elle et toi : " +
                "ta foi, le noxchalla et la science.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PrimaryButton("Commencer un suivi", onAdd, Modifier.padding(top = 12.dp))
    }
}
