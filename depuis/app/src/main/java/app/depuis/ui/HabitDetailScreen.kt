package app.depuis.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.depuis.AppViewModel
import app.depuis.Screen
import app.depuis.Wording
import app.depuis.model.Habit
import app.depuis.model.dayCount
import app.depuis.model.longestStreak
import app.depuis.model.savedMinutes
import java.time.ZoneId

/** [header] : le compteur et l'avancement, dessinés par chaque version. */
@Composable
fun HabitDetailScreen(habit: Habit, now: Long, vm: AppViewModel, header: @Composable ColumnScope.() -> Unit) {
    val zone = ZoneId.systemDefault()

    Page(
        title = habit.name,
        onBack = vm::back,
        actions = { TextButton(onClick = { vm.open(Screen.HabitEdit(habit.id)) }) { Text("Modifier") } },
    ) {
        header()

        Spacer(Modifier.height(24.dp))
        PrimaryButton("J'ai une envie", { vm.open(Screen.Urge(habit.id)) }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(4.dp))
        SecondaryButton("Noter un écart", { vm.open(Screen.LogLapse(habit.id)) }, Modifier.fillMaxWidth())

        Facts(habit, now, zone)
        Plan(habit, onEdit = { vm.open(Screen.HabitEdit(habit.id)) })
        Lapses(habit, now, zone, vm)
        Spacer(Modifier.height(24.dp))
    }
}

/** Ce qui reste acquis quoi qu'il arrive. Affiché seulement quand cela ajoute une information. */
@Composable
private fun Facts(habit: Habit, now: Long, zone: ZoneId) {
    if (habit.lapses.isEmpty() && habit.urgesPassed == 0 && habit.timeMinutes == 0) return
    Spacer(Modifier.height(24.dp))
    if (habit.timeMinutes > 0) Fact("Temps économisé", formatSaved(habit.savedMinutes(now, zone)))
    if (habit.lapses.isNotEmpty()) {
        val days = habit.dayCount(now, zone)
        Fact("Jours sans, au total", "${days.without} sur ${days.total}")
        Fact("Plus longue période", habit.longestStreak(now, zone).short())
    }
    if (habit.urgesPassed > 0) Fact(Wording.URGES, habit.urgesPassed.toString())
}

@Composable
private fun Fact(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun Plan(habit: Habit, onEdit: () -> Unit) {
    if (habit.why.isNotBlank()) {
        Spacer(Modifier.height(24.dp))
        SectionTitle("Pourquoi")
        Text(habit.why, style = MaterialTheme.typography.bodyLarge)
    }
    Spacer(Modifier.height(24.dp))
    SectionTitle("Mon plan")
    if (habit.replacement.isBlank()) {
        Text(
            "Décide maintenant de ce que tu feras quand l'envie viendra.",
            style = MaterialTheme.typography.bodyLarge,
        )
        TextButton(onClick = onEdit) { Text("Écrire mon plan") }
    } else {
        PlanText(habit)
    }
}

@Composable
fun PlanText(habit: Habit) {
    if (habit.trigger.isNotBlank()) Text("Quand : ${habit.trigger}", style = MaterialTheme.typography.bodyLarge)
    Text("Alors je : ${habit.replacement}", style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun Lapses(habit: Habit, now: Long, zone: ZoneId, vm: AppViewModel) {
    if (habit.lapses.isEmpty()) return
    Spacer(Modifier.height(24.dp))
    SectionTitle("Écarts")
    habit.lapses.sortedByDescending { it.at }.forEach { lapse ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(formatMoment(lapse.at, now, zone).replaceFirstChar(Char::uppercase))
                if (lapse.note.isNotBlank()) Note(lapse.note)
            }
            TextButton(onClick = { vm.removeLapse(habit.id, lapse) }) { Text("Retirer") }
        }
    }
}
