package app.depuis

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.depuis.data.Backup
import app.depuis.data.Store
import app.depuis.model.AppData
import app.depuis.model.Habit
import app.depuis.model.Lapse
import app.depuis.model.Task
import app.depuis.model.addUrge
import app.depuis.model.editHabit
import app.depuis.model.editTask
import app.depuis.model.insertHabit
import app.depuis.model.putHabit
import app.depuis.model.putTask
import app.depuis.model.removeHabit
import app.depuis.model.removeTasks
import app.depuis.model.restoreTasks
import app.depuis.model.taskBoard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate

sealed interface Screen {
    data object Home : Screen
    data object About : Screen
    data class HabitDetail(val id: String) : Screen
    data class HabitEdit(val id: String?) : Screen
    data class Urge(val id: String) : Screen
    data class LogLapse(val id: String) : Screen
}

/** Message bref en bas de l'écran, avec une action facultative. */
class Notice(val text: String, val action: String? = null, val onAction: () -> Unit = {})

class AppViewModel(private val store: Store) : ViewModel() {
    val data = store.data
    val problem = store.problem

    val screens = mutableStateListOf<Screen>(Screen.Home)
    var tab by mutableStateOf(Tab.HABITS)
    var busy by mutableStateOf(false)
        private set

    /** Gardé en mémoire le temps que le système demande où enregistrer le fichier. */
    var exportPassword: String? = null

    private val _notices = Channel<Notice>(Channel.BUFFERED)
    val notices = _notices.receiveAsFlow()

    fun open(screen: Screen) {
        if (screens.last() != screen) screens += screen
    }

    fun back() {
        if (screens.size > 1) screens.removeAt(screens.lastIndex)
    }

    fun problemSeen() = store.problemSeen()

    fun update(change: (AppData) -> AppData) = store.update(change)

    private fun notify(text: String, action: String? = null, onAction: () -> Unit = {}) {
        _notices.trySend(Notice(text, action, onAction))
    }

    // Habitudes

    fun saveHabit(habit: Habit) {
        store.update { it.putHabit(habit) }
        back()
    }

    fun deleteHabit(habit: Habit) {
        val position = data.value.habits.indexOfFirst { it.id == habit.id }
        screens.clear()
        screens += Screen.Home
        store.update { it.removeHabit(habit.id) }
        notify("« ${habit.name} » supprimé", "Annuler") { store.update { it.insertHabit(position, habit) } }
    }

    fun urgePassed(id: String) {
        val before = data.value
        store.update { it.addUrge(id, System.currentTimeMillis()) }
        back()
        notify(Wording.urgePassed(before, data.value))
    }

    fun logLapse(id: String, lapse: Lapse, replacement: String) {
        val before = data.value.habits.find { it.id == id } ?: return
        store.update { data ->
            data.editHabit(id) { it.copy(lapses = it.lapses + lapse, replacement = replacement) }
        }
        // Retour au détail, même si l'écart a été noté depuis l'écran d'envie.
        screens.removeAll { it is Screen.Urge || it is Screen.LogLapse }
        open(Screen.HabitDetail(id))
        notify("Écart noté", "Annuler") {
            store.update { data ->
                data.editHabit(id) { it.copy(lapses = it.lapses - lapse, replacement = before.replacement) }
            }
        }
    }

    fun removeLapse(id: String, lapse: Lapse) {
        store.update { data -> data.editHabit(id) { it.copy(lapses = it.lapses - lapse) } }
        notify("Écart retiré", "Annuler") {
            store.update { data -> data.editHabit(id) { it.copy(lapses = it.lapses + lapse) } }
        }
    }

    // Tâches

    fun addTask(title: String, today: LocalDate) {
        val hasRoom = taskBoard(data.value.tasks, today).hasRoomToday
        val task = Task(title = title, plannedDay = if (hasRoom) today.toEpochDay() else null)
        store.update { it.putTask(task) }
        if (!hasRoom) {
            notify(Wording.DAY_FULL, "Aujourd'hui") { plan(task.id, today) }
        }
    }

    fun saveTask(task: Task) = store.update { it.putTask(task) }

    fun moveToToday(id: String, today: LocalDate) {
        if (taskBoard(data.value.tasks, today).hasRoomToday) {
            plan(id, today)
        } else {
            notify(Wording.THREE_OPEN, "Ajouter quand même") { plan(id, today) }
        }
    }

    fun moveToLater(id: String) = plan(id, null)

    private fun plan(id: String, day: LocalDate?) =
        store.update { data -> data.editTask(id) { it.copy(plannedDay = day?.toEpochDay()) } }

    fun setDone(id: String, done: Boolean) {
        val before = data.value
        store.update { data ->
            data.editTask(id) { it.copy(doneAt = if (done) System.currentTimeMillis() else null) }
        }
        if (done) Wording.taskDone(before, data.value)?.let { notify(it) }
    }

    fun deleteTasks(tasks: List<Task>) {
        store.update { it.removeTasks(tasks.map(Task::id).toSet()) }
        notify(if (tasks.size == 1) Wording.TASK_DELETED else "${tasks.size} ${Wording.TASKS_DELETED}", "Annuler") {
            store.update { it.restoreTasks(tasks) }
        }
    }

    // Sauvegarde

    fun export(open: () -> OutputStream?) {
        val password = exportPassword ?: return notify("L'export a été interrompu. Recommence.")
        exportPassword = null
        runBusy {
            val saved = withContext(Dispatchers.IO) {
                try {
                    val bytes = Backup.encrypt(data.value, password)
                    open()?.use { it.write(bytes) } != null
                } catch (e: IOException) {
                    false
                }
            }
            notify(if (saved) "Sauvegarde enregistrée" else "Impossible d'écrire ce fichier")
        }
    }

    fun import(password: String, open: () -> InputStream?) = runBusy {
        val message = try {
            val restored = withContext(Dispatchers.IO) {
                val bytes = open()?.use { it.readAtMost(Backup.MAX_FILE_BYTES) } ?: throw IOException()
                Backup.decrypt(bytes, password)
            }
            return@runBusy replaceAll(restored)
        } catch (e: IOException) {
            "Impossible de lire ce fichier"
        } catch (e: Backup.BackupException) {
            when (e.failure) {
                Backup.Failure.NOT_A_BACKUP -> "Ce fichier n'est pas une sauvegarde de l'app"
                Backup.Failure.WRONG_PASSWORD -> "Mot de passe incorrect, ou fichier abîmé"
                Backup.Failure.NEWER_VERSION -> "Cette sauvegarde vient d'une version plus récente de l'app"
            }
        }
        notify(message)
    }

    private fun replaceAll(restored: AppData) {
        val before = data.value
        // Une sauvegarde d'une autre version n'a pas de héros ou de lignée : on garde ce qui existe.
        store.update { restored.copy(hero = restored.hero ?: before.hero, creed = restored.creed ?: before.creed) }
        notify("Données restaurées", "Annuler") { store.update { before } }
    }

    private fun runBusy(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                block()
            } finally {
                busy = false
            }
        }
    }
}

/** Lit un flux en refusant les fichiers démesurés (mauvais fichier choisi). */
private fun InputStream.readAtMost(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    while (true) {
        val count = read(buffer)
        if (count < 0) return out.toByteArray()
        out.write(buffer, 0, count)
        if (out.size() > limit) throw Backup.BackupException(Backup.Failure.NOT_A_BACKUP)
    }
}
