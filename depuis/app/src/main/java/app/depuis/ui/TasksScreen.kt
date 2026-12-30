package app.depuis.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.depuis.AppViewModel
import app.depuis.R
import app.depuis.Wording
import app.depuis.model.Task
import app.depuis.model.TaskBoard
import java.time.LocalDate

/** [action] : bouton ajouté par une version aux tâches ouvertes du jour. */
@Composable
fun TasksScreen(board: TaskBoard, today: LocalDate, vm: AppViewModel, action: @Composable (Task) -> Unit = {}) {
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var showDone by rememberSaveable { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        val doneToday = board.today.size - board.openToday
        header("Aujourd'hui", if (board.today.isEmpty()) null else "$doneToday sur ${board.today.size}")
        if (board.today.isEmpty()) {
            message(Wording.EMPTY_TODAY)
        }
        items(board.today, key = { it.id }) { task ->
            TaskRow(task, today, vm, onEdit = { editing = task.id }, action = action)
        }

        if (board.later.isNotEmpty()) {
            header("Plus tard", null)
            items(board.later, key = { it.id }) { task ->
                TaskRow(task, today, vm, onEdit = { editing = task.id }, canPlan = true)
            }
        }

        if (board.done.isNotEmpty()) {
            item(key = "done") { DoneHeader(board.done, showDone, { showDone = !showDone }, vm) }
            if (showDone) {
                items(board.done, key = { it.id }) { task ->
                    TaskRow(task, today, vm, onEdit = { editing = task.id })
                }
            }
        }
    }

    (board.today + board.later + board.done).find { it.id == editing }?.let { task ->
        TaskDialog(task, inToday = task in board.today, today, vm, onClose = { editing = null })
    }
}

private fun LazyListScope.header(title: String, count: String?) = item(key = title) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp)) {
        SectionTitle(title, Modifier.weight(1f))
        count?.let { Note(it) }
    }
}

private fun LazyListScope.message(text: String) = item(key = text) {
    Text(
        text,
        Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun DoneHeader(done: List<Task>, expanded: Boolean, onToggle: () -> Unit, vm: AppViewModel) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clickable(onClickLabel = if (expanded) "Replier" else "Déplier", onClick = onToggle)
            .heightIn(min = 48.dp)
            .padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionTitle("Fait (${done.size})")
        Icon(
            painterResource(R.drawable.ic_expand),
            contentDescription = null,
            Modifier.padding(start = 4.dp).rotate(if (expanded) 180f else 0f),
            tint = MaterialTheme.colorScheme.primary,
        )
        if (expanded) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { vm.deleteTasks(done) }) { Text("Tout effacer") }
            }
        }
    }
}

@Composable
private fun TaskRow(
    task: Task,
    today: LocalDate,
    vm: AppViewModel,
    onEdit: () -> Unit,
    canPlan: Boolean = false,
    action: @Composable (Task) -> Unit = {},
) {
    val done = task.doneAt != null
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Modifier", onClick = onEdit)
            .heightIn(min = 56.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TaskCheck(
            checked = done,
            onCheckedChange = { vm.setDone(task.id, it) },
            modifier = Modifier.semantics { contentDescription = "Fait : ${task.title}" },
        )
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(
                task.title,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (done) TextDecoration.LineThrough else null,
                color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            val missedDay = task.plannedDay?.takeIf { !done && it < today.toEpochDay() }?.let(LocalDate::ofEpochDay)
            val details = listOfNotNull(
                task.whenWhere.ifBlank { null },
                missedDay?.let { formatPlannedDay(it, today) },
            )
            if (details.isNotEmpty()) Note(details.joinToString(", "))
        }
        if (!done) action(task)
        if (canPlan) {
            IconButton(onClick = { vm.moveToToday(task.id, today) }) {
                Icon(
                    painterResource(R.drawable.ic_today),
                    contentDescription = "Faire aujourd'hui : ${task.title}",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun TaskDialog(task: Task, inToday: Boolean, today: LocalDate, vm: AppViewModel, onClose: () -> Unit) {
    val title = rememberTextFieldState(task.title)
    val whenWhere = rememberTextFieldState(task.whenWhere)

    fun save() {
        vm.saveTask(task.copy(title = title.trimmed.ifEmpty { task.title }, whenWhere = whenWhere.trimmed))
        onClose()
    }

    AlertDialog(
        onDismissRequest = onClose,
        text = {
            Column {
                Field(title, Wording.TASK)
                Field(whenWhere, "Quand et où ?", hint = "après le café, au bureau")
                Note("Fixer un moment précis aide à passer à l'acte, et libère l'esprit d'ici là.", Modifier.padding(top = 8.dp))
                if (task.doneAt == null) {
                    TextButton(onClick = {
                        save()
                        if (inToday) vm.moveToLater(task.id) else vm.moveToToday(task.id, today)
                    }) { Text(if (inToday) "Remettre à plus tard" else "Faire aujourd'hui") }
                }
            }
        },
        confirmButton = { TextButton(onClick = ::save, enabled = title.text.isNotBlank()) { Text("Enregistrer") } },
        dismissButton = {
            TextButton(onClick = {
                vm.deleteTasks(listOf(task))
                onClose()
            }) { Text("Supprimer", color = MaterialTheme.colorScheme.error) }
        },
    )
}

@Composable
fun AddTaskField(onAdd: (String) -> Unit) {
    val field = rememberTextFieldState()
    fun submit() {
        if (field.text.isBlank()) return
        onAdd(field.trimmed)
        field.clearText()
    }
    OutlinedTextField(
        state = field,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        placeholder = { Text(Wording.ADD_TASK) },
        lineLimits = TextFieldLineLimits.SingleLine,
        // Le clavier reste ouvert : on peut vider sa tête d'une traite.
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Done,
        ),
        onKeyboardAction = { submit() },
        trailingIcon = {
            IconButton(onClick = ::submit, enabled = field.text.isNotBlank()) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = "Ajouter")
            }
        },
    )
}
