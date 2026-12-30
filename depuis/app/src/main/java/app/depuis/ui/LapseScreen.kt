package app.depuis.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.depuis.AppViewModel
import app.depuis.Wording
import app.depuis.model.Habit
import app.depuis.model.Lapse
import app.depuis.model.dayCount
import java.time.ZoneId

/** [comfort] : ce qu'une version ajoute sous le rappel des jours acquis. */
@Composable
fun LapseScreen(habit: Habit, vm: AppViewModel, comfort: @Composable () -> Unit = {}) {
    val openedAt = rememberSaveable { System.currentTimeMillis() }
    var at by rememberSaveable { mutableLongStateOf(openedAt) }
    val note = rememberTextFieldState()
    val replacement = rememberTextFieldState(habit.replacement)

    Page(title = "Noter un écart", onBack = vm::back, closeIcon = true) {
        val kept = habit.copy(lapses = habit.lapses + Lapse(at)).dayCount(openedAt, ZoneId.systemDefault()).without
        Text(
            if (kept > 0) {
                "Le compteur repart, mais ${plural(kept, "jour")} sans ${if (kept < 2) "reste acquis" else "restent acquis"}."
            } else {
                "Ça arrive à presque tout le monde au début. Le compteur repart d'ici."
            },
            style = MaterialTheme.typography.headlineSmall,
        )
        Wording.LAPSE_KEPT?.let { Note(it, Modifier.padding(top = 8.dp)) }
        comfort()

        Spacer(Modifier.height(24.dp))
        SectionTitle("Quand ?")
        MomentField(at, min = habit.startedAt, max = openedAt, onChange = { at = it })

        Spacer(Modifier.height(20.dp))
        SectionTitle("Qu'est-ce qui l'a déclenché ? (facultatif)")
        Note("Un lieu, une heure, une émotion, quelqu'un.")
        Field(note, "La situation")

        Spacer(Modifier.height(20.dp))
        SectionTitle("La prochaine fois, alors je… (facultatif)")
        Note("Ajuste ton plan pendant que c'est frais.")
        Field(replacement, "Mon action de remplacement")

        Spacer(Modifier.height(24.dp))
        PrimaryButton(
            "Enregistrer et repartir",
            onClick = { vm.logLapse(habit.id, Lapse(at, note.trimmed), replacement.trimmed) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
