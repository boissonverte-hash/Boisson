package app.depuis.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.depuis.AppViewModel
import app.depuis.Wording
import app.depuis.model.Habit
import java.time.LocalDate
import java.time.ZoneId

/**
 * Création si [habit] est null, sinon modification.
 * [foePicker] : choix du monstre, version RPG. [themePicker] : choix du thème, version Noxchalla.
 */
@Composable
fun HabitEditScreen(
    habit: Habit?,
    vm: AppViewModel,
    themePicker: @Composable (name: String, theme: String, onPick: (String) -> Unit) -> Unit = { _, _, _ -> },
    foePicker: @Composable (foe: String, onPick: (String) -> Unit) -> Unit = { _, _ -> },
) {
    val openedAt = rememberSaveable { System.currentTimeMillis() }
    val name = rememberTextFieldState(habit?.name.orEmpty())
    var startedAt by rememberSaveable { mutableLongStateOf(habit?.startedAt ?: openedAt) }
    val why = rememberTextFieldState(habit?.why.orEmpty())
    val trigger = rememberTextFieldState(habit?.trigger.orEmpty())
    val replacement = rememberTextFieldState(habit?.replacement.orEmpty())
    val time = rememberTimeCost(habit)
    var foe by rememberSaveable { mutableStateOf(habit?.foe.orEmpty()) }
    var theme by rememberSaveable { mutableStateOf(habit?.theme.orEmpty()) }
    var confirmDelete by remember { mutableStateOf(false) }

    Page(title = if (habit == null) Wording.NEW_HABIT else "Modifier", onBack = vm::back, closeIcon = true) {
        Field(name, "Qu'est-ce que tu arrêtes ?", hint = "Le tabac, les réseaux le soir…", singleLine = true)
        themePicker(name.trimmed, theme) { theme = it }

        Spacer(Modifier.height(20.dp))
        SectionTitle("Depuis quand ?")
        MomentField(
            at = startedAt,
            min = remember { LocalDate.now().minusYears(60).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() },
            // Le départ ne peut pas être après un écart déjà noté.
            max = habit?.lapses?.minOfOrNull { it.at } ?: openedAt,
            onChange = { startedAt = it },
        )

        Spacer(Modifier.height(20.dp))
        SectionTitle("Combien de temps ça te prenait ? (facultatif)")
        Note("Sert à calculer le temps que tu économises.")
        TimeCostFields(time)

        foePicker(foe) { foe = it }

        Spacer(Modifier.height(20.dp))
        SectionTitle("Pourquoi ? (facultatif)")
        Note("Tu reverras cette phrase pendant une envie.")
        Field(why, "Ma raison")

        Spacer(Modifier.height(20.dp))
        SectionTitle("Mon plan (facultatif)")
        Note("Écris ce que tu feras à la place. Une action marche mieux qu'une interdiction.")
        Field(trigger, "Quand…", hint = "je sors de table")
        Field(replacement, "…alors je", hint = "bois un verre d'eau et marche cinq minutes")

        Spacer(Modifier.height(24.dp))
        PrimaryButton(
            "Enregistrer",
            enabled = name.text.isNotBlank() && time.error == null,
            onClick = {
                val base = habit ?: Habit(name = "", startedAt = startedAt)
                vm.saveHabit(
                    base.copy(
                        name = name.trimmed,
                        startedAt = startedAt,
                        why = why.trimmed,
                        trigger = trigger.trimmed,
                        replacement = replacement.trimmed,
                        timeMinutes = time.minutes,
                        timePer = time.per,
                        foe = foe,
                        theme = theme,
                    ),
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )

        if (habit == null) {
            Note(
                "Alcool, somnifères ou tranquillisants pris chaque jour : parles-en à un médecin avant " +
                    "d'arrêter d'un coup. Le sevrage peut être dangereux.",
                Modifier.padding(vertical = 16.dp),
            )
        } else {
            TextButton(onClick = { confirmDelete = true }) {
                Text(Wording.DELETE_HABIT, color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (confirmDelete && habit != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Supprimer « ${habit.name} » ?") },
            text = { Text(Wording.DELETE_HABIT_DETAIL) },
            confirmButton = {
                TextButton(onClick = { vm.deleteHabit(habit) }) {
                    Text("Supprimer", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Annuler") } },
        )
    }
}
