package app.depuis.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.depuis.AppViewModel
import app.depuis.Screen
import app.depuis.Wording
import app.depuis.model.AppData
import app.depuis.model.Habit
import app.depuis.model.Slices
import app.depuis.model.Span
import app.depuis.model.savedMinutes
import app.depuis.model.tasksDone
import java.time.ZoneId

/** Le tableau de bord. [more] : courbes propres à une version. */
@Composable
fun StatsScreen(data: AppData, now: Long, vm: AppViewModel, more: @Composable (Slices) -> Unit = {}) {
    val zone = ZoneId.systemDefault()
    var span by rememberSaveable { mutableStateOf(Span.MONTH) }
    var only by rememberSaveable { mutableStateOf<String?>(null) }
    val chosen = data.habits.find { it.id == only }
    val habits = chosen?.let(::listOf) ?: data.habits

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)) {
        SavedTime(habits, now, zone)
        MissingTime(habits, vm)

        Spacer(Modifier.height(20.dp))
        Chips { Span.entries.forEach { Choice(it.label, span == it) { span = it } } }
        if (data.habits.size > 1) {
            Chips {
                Choice("Toutes", chosen == null) { only = null }
                data.habits.forEach { habit -> Choice(habit.name, chosen == habit) { only = habit.id } }
            }
        }

        val done = remember(data) { data.tasksDone }
        val slices = remember(data, span, now, chosen) {
            val oldest = habits.map { it.startedAt } + if (chosen == null) done else emptyList()
            Slices(span, oldest.minOrNull(), now, zone)
        }

        if (habits.any { it.timeMinutes > 0 }) {
            val saved = remember(slices) { slices.growth { at -> habits.sumOf { it.savedMinutes(at, zone) } / 60 } }
            Spacer(Modifier.height(16.dp))
            LineChart(
                title = "Temps économisé",
                curve = saved,
                names = listOf("Temps économisé"),
                summary = listOf(formatSaved(saved.lines[0].last() * 60)),
                format = { formatHours(it * 60) },
                axisUnit = "\u00A0h",
                cumulative = true,
            )
        }

        val urges = habits.flatMap { it.urgeLog }
        val lapses = habits.flatMap { habit -> habit.lapses.map { it.at } }
        if (urges.isNotEmpty() || lapses.isNotEmpty()) {
            val curve = remember(slices) { slices.counts(urges, lapses) }
            Spacer(Modifier.height(24.dp))
            LineChart(
                title = "${Wording.URGES} et écarts" + slices.pace(),
                curve = curve,
                names = listOf(Wording.URGES, "Écarts"),
                summary = curve.lines.map { axisNumber(it.sum()) },
                format = ::axisNumber,
            )
            val undated = habits.sumOf { it.urgesPassed - it.urgeLog.size }
            if (undated > 0) Note("Hors courbe : ${plural(undated, "envie notée", "envies notées")} avant que l'app garde les dates.")
        }

        if (chosen == null) {
            if (done.isNotEmpty()) {
                val curve = remember(slices) { slices.counts(done) }
                Spacer(Modifier.height(24.dp))
                LineChart(
                    title = Wording.TASKS_DONE + slices.pace(),
                    curve = curve,
                    names = listOf(Wording.TASKS_DONE),
                    summary = curve.lines.map { axisNumber(it.sum()) },
                    format = ::axisNumber,
                )
            }
            Spacer(Modifier.height(24.dp))
            more(slices)
            ByHabit(data.habits, now, zone)
        }
        Spacer(Modifier.height(16.dp))
    }
}

private fun Slices.pace() = when (days) {
    1L -> ", par jour"
    7L -> ", par semaine"
    30L -> ", par mois"
    else -> ", par an"
}

@Composable
private fun SavedTime(habits: List<Habit>, now: Long, zone: ZoneId) {
    if (habits.none { it.timeMinutes > 0 }) {
        Text("Combien de temps as-tu économisé ?", style = MaterialTheme.typography.headlineSmall)
        return
    }
    val saved = remember(habits, now) { habits.sumOf { it.savedMinutes(now, zone) } }
    Text("Tu as économisé", style = MaterialTheme.typography.titleMedium)
    Text(formatHours(saved), style = CounterStyle.copy(fontSize = 52.sp, lineHeight = 56.sp))
    formatSavedDays(saved)?.let { Text("= $it", style = MaterialTheme.typography.headlineSmall) }
    Note("Des jours de 24 heures. Un jour avec un écart ne compte pas.")
}

@Composable
private fun MissingTime(habits: List<Habit>, vm: AppViewModel) {
    val missing = habits.filter { it.timeMinutes == 0 }
    if (habits.isEmpty()) Note(Wording.STATS_EMPTY)
    if (missing.isEmpty()) return
    Spacer(Modifier.height(8.dp))
    Note("Indique le temps que ça te prenait pour le compter :")
    missing.forEach { habit ->
        SecondaryButton("Ajouter la durée : ${habit.name}", { vm.open(Screen.HabitEdit(habit.id)) })
    }
}

@Composable
private fun ByHabit(habits: List<Habit>, now: Long, zone: ZoneId) {
    val timed = habits.filter { it.timeMinutes > 0 }
    if (timed.size < 2) return
    SectionTitle(Wording.BY_HABIT)
    timed.map { it to it.savedMinutes(now, zone) }.sortedByDescending { it.second }.forEach { (habit, saved) ->
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(habit.name, style = MaterialTheme.typography.bodyLarge)
                Note(habit.timeCostText())
            }
            Text(formatSaved(saved), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Chips(content: @Composable () -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}
