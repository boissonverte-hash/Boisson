package app.depuis.model

import java.time.LocalDate

/** Nombre de tâches ouvertes conseillé pour une journée. */
const val DAILY_FOCUS = 3

class TaskBoard(val today: List<Task>, val later: List<Task>, val done: List<Task>) {
    val openToday: Int get() = today.count { it.doneAt == null }
    val hasRoomToday: Boolean get() = openToday < DAILY_FOCUS
}

/**
 * Répartit les tâches. Une tâche prévue un jour passé et non faite retourne d'elle-même
 * en tête de « Plus tard » : la liste du jour repart vide chaque matin.
 */
fun taskBoard(tasks: List<Task>, today: LocalDate): TaskBoard {
    val day = today.toEpochDay()
    val (planned, others) = tasks.partition { it.plannedDay == day }
    return TaskBoard(
        today = planned.sortedBy { it.doneAt != null },
        later = others.filter { it.doneAt == null }.sortedBy { it.plannedDay == null },
        done = others.filter { it.doneAt != null }.sortedByDescending { it.doneAt },
    )
}
