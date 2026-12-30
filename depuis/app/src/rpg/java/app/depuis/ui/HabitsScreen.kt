package app.depuis.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.depuis.Screen
import app.depuis.game.Monster

import app.depuis.game.foe
import app.depuis.game.monster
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
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(habits, key = { it.id }) { habit ->
            FoeCard(
                habit,
                now,
                onOpen = { open(Screen.HabitDetail(habit.id)) },
                onUrge = { open(Screen.Urge(habit.id)) },
            )
        }
        item {
            SecondaryButton("Affronter autre chose", { open(Screen.HabitEdit(null)) }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun FoeCard(habit: Habit, now: Long, onOpen: () -> Unit, onUrge: () -> Unit) {
    val zone = ZoneId.systemDefault()
    val duration = elapsedBetween(habit.currentSince, now, zone).big()
    Column(Modifier.fillMaxWidth().gameWindow().clickable(onClick = onOpen).padding(3.dp)) {
        MonsterScene(habit.monster, height = 104.dp, pixel = 3.dp)
        Column(Modifier.padding(start = 13.dp, end = 13.dp, top = 10.dp, bottom = 9.dp)) {
            Text(habit.name, style = MaterialTheme.typography.titleMedium)
            Counter(duration, 56.sp)
            duration.detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            Spacer(Modifier.height(8.dp))
            HitPoints(habit, now, zone)
            MilestoneText(milestoneProgress(habit.currentSince, now, zone), Modifier.padding(top = 4.dp))
            if (habit.timeMinutes > 0) Note("Temps économisé : " + formatSaved(habit.savedMinutes(now, zone)))
            Spacer(Modifier.height(8.dp))
            PrimaryButton("J'ai une envie", onUrge, Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun MonsterScene(monster: Monster, height: Dp, pixel: Dp) {
    Box(
        Modifier.fillMaxWidth().height(height).landscape(monster.biome),
        contentAlignment = Alignment.BottomCenter,
    ) {
        PixelIcon(monster.sprite, pixel, Modifier.padding(bottom = 10.dp).idle(pixel, phase = monster.ordinal * 150L))
    }
}

/** Vie de l'ennemi : un jour gagné ou une envie vaincue, un point de moins. */
@Composable
private fun HitPoints(habit: Habit, now: Long, zone: ZoneId) {
    val foe = habit.foe(now, zone)
    val shown by animateFloatAsState(foe.hp / foe.maxHp.toFloat(), label = "vie")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Vie ${foe.hp} / ${foe.maxHp}", style = MaterialTheme.typography.bodyMedium)
        Text("Forme ${foe.form}", style = MaterialTheme.typography.bodyMedium)
    }
    Gauge(shown, Blood, BloodTrack)
}

@Composable
fun ColumnScope.DetailHeader(habit: Habit, now: Long) {
    val zone = ZoneId.systemDefault()
    val duration = elapsedBetween(habit.currentSince, now, zone).big()
    Box(Modifier.gameWindow().padding(3.dp)) { MonsterScene(habit.monster, height = 150.dp, pixel = 5.dp) }
    Spacer(Modifier.height(8.dp))
    Counter(duration, 88.sp)
    duration.detail?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
    Note("Depuis ${formatMoment(habit.currentSince, now, zone)}")
    Spacer(Modifier.height(12.dp))
    HitPoints(habit, now, zone)
    MilestoneText(milestoneProgress(habit.currentSince, now, zone), Modifier.padding(top = 4.dp))
}

/** Choix du monstre, dans le formulaire commun. */
@Composable
fun FoePicker(foe: String, suggested: Monster, onPick: (String) -> Unit) {
    // Le choix proposé est enregistré d'emblée : le monstre affiché est celui qu'on aura.
    LaunchedEffect(Unit) { if (foe.isEmpty()) onPick(suggested.sprite) }
    Spacer(Modifier.height(20.dp))
    SectionTitle("À quoi ressemble-t-il ?")
    Row(
        Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Monster.entries.forEach { monster ->
            val selected = monster.sprite == foe
            Box(
                Modifier
                    .clip(PixelShape(3.dp))
                    .selectable(selected, role = Role.RadioButton) { onPick(monster.sprite) }
                    .landscape(monster.biome)
                    .border(4.dp, if (selected) Gold else PanelEdge, PixelShape(3.dp))
                    .padding(12.dp)
                    .height(60.dp)
                    .semantics { contentDescription = monster.label },
                contentAlignment = Alignment.BottomCenter,
            ) { PixelIcon(monster.sprite, 3.dp) }
        }
    }
}

@Composable
private fun EmptyHabits(onAdd: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center) {
        Column(Modifier.fillMaxWidth().gameWindow().padding(3.dp)) {
            MonsterScene(Monster.SLIME, height = 150.dp, pixel = 5.dp)
            Column(Modifier.padding(16.dp)) {
                Text("Qu'est-ce que tu arrêtes ?", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Donne-lui un nom, une date de départ et un visage. Chaque jour sans lui enlève de la vie.",
                    style = MaterialTheme.typography.bodyLarge,

                )
                Spacer(Modifier.height(16.dp))
                PrimaryButton("Choisir mon ennemi", onAdd, Modifier.fillMaxWidth())
            }
        }
    }
}
