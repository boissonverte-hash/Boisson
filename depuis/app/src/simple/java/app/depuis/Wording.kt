package app.depuis

import app.depuis.model.AppData

enum class Tab { HABITS, TASKS, STATS }

/** Mots propres à cette version, utilisés par le code commun. */
object Wording {
    const val NEW_HABIT = "Nouveau suivi"
    const val DELETE_HABIT = "Supprimer ce suivi"
    const val DELETE_HABIT_DETAIL = "Le compteur, le plan et les écarts notés seront effacés."
    val LAPSE_KEPT: String? = null
    const val URGES = "Envies passées"

    const val TASK = "Tâche"
    const val ADD_TASK = "Ajouter une tâche"
    const val EMPTY_TODAY = "Choisis une à trois tâches pour aujourd'hui."
    const val TASK_DELETED = "Tâche supprimée"
    const val TASKS_DELETED = "tâches supprimées"
    const val TASKS_DONE = "Tâches faites"
    const val DAY_FULL = "Journée déjà bien remplie : ajoutée à « Plus tard »"
    const val THREE_OPEN = "Tu as déjà trois tâches ouvertes aujourd'hui"

    const val STATS_EMPTY = "Commence un suivi et indique le temps que ça te prenait. Le total s'affichera ici."
    const val BY_HABIT = "Par habitude"

    fun urgePassed(before: AppData, after: AppData): String = "Envie passée. C'est noté."
    fun taskDone(before: AppData, after: AppData): String? = null
}
