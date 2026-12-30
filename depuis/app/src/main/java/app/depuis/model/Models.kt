package app.depuis.model

import kotlinx.serialization.Serializable
import java.util.UUID

const val DATA_VERSION = 1

/** Tout ce que l'app enregistre. Les instants sont en millisecondes epoch. */
@Serializable
data class AppData(
    val version: Int = DATA_VERSION,
    val habits: List<Habit> = emptyList(),
    val tasks: List<Task> = emptyList(),
)

@Serializable
data class Habit(
    val id: String = newId(),
    val name: String,
    val startedAt: Long,
    val why: String = "",
    /** « Quand… » : la situation qui déclenche l'envie. */
    val trigger: String = "",
    /** « …alors je… » : l'action de remplacement. */
    val replacement: String = "",
    val lapses: List<Lapse> = emptyList(),
    val urgesPassed: Int = 0,
)

@Serializable
data class Lapse(val at: Long, val note: String = "")

@Serializable
data class Task(
    val id: String = newId(),
    val title: String,
    val whenWhere: String = "",
    /** Jour choisi pour la tâche (LocalDate.toEpochDay), ou null si elle attend. */
    val plannedDay: Long? = null,
    val doneAt: Long? = null,
)

fun newId(): String = UUID.randomUUID().toString()
