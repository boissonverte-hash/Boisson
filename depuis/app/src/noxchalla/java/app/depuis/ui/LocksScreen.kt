package app.depuis.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import app.depuis.AllTexts
import app.depuis.AppViewModel
import app.depuis.addOwn
import app.depuis.creed.HabitTheme
import app.depuis.creed.Lock
import app.depuis.creed.Message
import app.depuis.creed.habitTheme
import app.depuis.creed.taskPool
import app.depuis.creed.urgePool
import app.depuis.model.Creed
import app.depuis.model.Habit
import app.depuis.removeOwn
import app.depuis.setAncestors

/** Ce que l'utilisateur ajoute de lui-même aux trois verrous. */
@Composable
fun LocksScreen(creed: Creed, vm: AppViewModel) {
    var editAncestors by rememberSaveable { mutableStateOf(false) }
    var addWord by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text("Entre l'envie et toi", style = MaterialTheme.typography.headlineSmall)
        Row(Modifier.padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Lock.entries.forEach { LockTile(it, Modifier.weight(1f)) }
        }
        Text(
            "Ils se ferment devant une envie, et s'ouvrent devant une tâche. Les textes changent à chaque fois.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Link("Lire tous les textes") { vm.open(AllTexts) }

        Spacer(Modifier.height(16.dp))
        SectionTitle("Ta lignée")
        if (creed.ancestors.isEmpty()) {
            Note("Écris le nom de ton père, de ton grand-père, et de ceux d'avant. Ils apparaîtront devant une envie, avec le tien à la suite.")
        } else {
            Text(creed.ancestors.joinToString(", "), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyLarge)
        }
        Link(if (creed.ancestors.isEmpty()) "Écrire leurs noms" else "Modifier les noms") { editAncestors = true }

        Spacer(Modifier.height(16.dp))
        SectionTitle("Tes paroles")
        if (creed.own.isEmpty()) {
            Note("Un verset qui te touche, une phrase de ton père, une raison à toi. Elles reviendront une fois sur trois.")
        }
        creed.own.forEach { word ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    Text(word.text, style = MaterialTheme.typography.bodyLarge)
                    val lock = Lock.entries.find { it.name == word.lock }
                    Note(listOfNotNull(lock?.label, word.source.ifBlank { null }).joinToString(", "))
                }
                TextButton(onClick = { vm.removeOwn(word.id) }) { Text("Retirer") }
            }
        }
        Link("Ajouter une parole") { addWord = true }
        Spacer(Modifier.height(16.dp))
    }

    if (editAncestors) AncestorsDialog(creed.ancestors, vm) { editAncestors = false }
    if (addWord) OwnWordDialog(vm) { addWord = false }
}

/** Bouton dont le texte s'aligne sur la marge de la page. */
@Composable
private fun Link(text: String, onClick: () -> Unit) {
    TextButton(onClick, Modifier.offset(x = (-12).dp)) { Text(text) }
}

@Composable
private fun LockTile(lock: Lock, modifier: Modifier) {
    val night = MaterialTheme.colorScheme.background
    Box(modifier.height(132.dp).clip(RoundedCornerShape(12.dp)), contentAlignment = Alignment.BottomStart) {
        Photo(lock.image, alignment = Alignment.Center)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to night.copy(alpha = 0f), 1f to night.copy(alpha = 0.9f))))
        Text(lock.label, Modifier.padding(10.dp), style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun AncestorsDialog(names: List<String>, vm: AppViewModel, onClose: () -> Unit) {
    val field = rememberTextFieldState(names.joinToString("\n"))
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Ta lignée") },
        text = {
            Column {
                Note("Un nom par ligne, en commençant par ton père.")
                Field(field, "Les noms", Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.setAncestors(field.text.split("\n").map(String::trim).filter(String::isNotEmpty))
                onClose()
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Annuler") } },
    )
}

@Composable
private fun OwnWordDialog(vm: AppViewModel, onClose: () -> Unit) {
    val text = rememberTextFieldState()
    val source = rememberTextFieldState()
    var lock by rememberSaveable { mutableStateOf(Lock.FAITH) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Ta parole") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Lock.entries.forEach { FilterChip(lock == it, { lock = it }, { Text(it.label) }) }
                }
                Field(text, "Le texte")
                Field(source, "D'où ça vient (facultatif)", hint = "mon père", singleLine = true)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    vm.addOwn(lock, text.trimmed, source.trimmed)
                    onClose()
                },
                enabled = text.text.isNotBlank(),
            ) { Text("Ajouter") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Annuler") } },
    )
}

/** Choix du thème à la création. Sans choix, il suit le nom. */
@Composable
fun ThemePicker(name: String, theme: String, onPick: (String) -> Unit) {
    val shown = HabitTheme.entries.find { it.name == theme } ?: HabitTheme.guess(name)
    var open by rememberSaveable { mutableStateOf(false) }
    if (name.isBlank()) return
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(shown.label, style = MaterialTheme.typography.bodyLarge)
            Note("Le thème des textes affichés pendant une envie")
        }
        TextButton(onClick = { open = !open }) { Text(if (open) "Fermer" else "Changer") }
    }
    if (open) {
        ThemeChips(shown) {
            onPick(it.name)
            open = false
        }
    }
}

@Composable
private fun ThemeChips(selected: HabitTheme?, others: @Composable () -> Unit = {}, onPick: (HabitTheme) -> Unit) {
    FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HabitTheme.entries.forEach { FilterChip(selected == it, { onPick(it) }, { Text(it.label) }) }
        others()
    }
}

/** Tout ce que l'app peut afficher, pour vérifier et pour lire à tête reposée. */
@Composable
fun AllTextsScreen(habits: List<Habit>, vm: AppViewModel) {
    var theme by rememberSaveable { mutableStateOf(habits.firstOrNull()?.habitTheme) }
    Page(title = "Les textes", onBack = vm::back) {
        ThemeChips(theme, others = { FilterChip(theme == null, { theme = null }, { Text("Tâches") }) }) { theme = it }
        Lock.entries.forEach { lock ->
            Spacer(Modifier.height(24.dp))
            Text(lock.label, style = MaterialTheme.typography.headlineMedium, color = lock.color)
            val pool = theme?.let { urgePool(lock, it) } ?: taskPool(lock)
            pool.themed.forEach { TextEntry(it, lock) }
            if (pool.themed.isNotEmpty()) {
                Text("Pour toutes les envies", Modifier.padding(top = 28.dp), style = MaterialTheme.typography.titleMedium, color = lock.color)
            }
            pool.general.forEach { TextEntry(it, lock) }
        }
    }
}

@Composable
private fun TextEntry(message: Message, lock: Lock) {
    Column(Modifier.padding(top = 20.dp)) {
        MessageText(message, lock, big = false)
        HorizontalDivider(Modifier.padding(top = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}
