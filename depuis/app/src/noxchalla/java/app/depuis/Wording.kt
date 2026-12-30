package app.depuis

import app.depuis.creed.HabitTheme
import app.depuis.creed.Lock
import app.depuis.model.AppData
import app.depuis.model.Creed
import app.depuis.model.OwnWord

enum class Tab { HABITS, TASKS, LOCKS, STATS }

/** « M'y mettre » : les trois verrous, puis cinq minutes pour commencer une tâche. */
data class Push(val id: String) : Screen

/** Choisir l'habitude quand l'envie est signalée depuis le widget. */
data object PickUrge : Screen

/** Tous les textes, à lire à tête reposée. */
data object AllTexts : Screen

private fun AppViewModel.changeCreed(change: (Creed) -> Creed) =
    update { data -> data.copy(creed = change(data.creed ?: Creed())) }

fun AppViewModel.countTurn(key: String) =
    changeCreed { it.copy(turns = it.turns + (key to (it.turns[key] ?: 0) + 1)) }

fun AppViewModel.setAncestors(names: List<String>) = changeCreed { it.copy(ancestors = names) }

fun AppViewModel.addOwn(lock: Lock, text: String, source: String) =
    changeCreed { it.copy(own = it.own + OwnWord(lock = lock.name, text = text, source = source)) }

fun AppViewModel.removeOwn(id: String) = changeCreed { creed -> creed.copy(own = creed.own.filterNot { it.id == id }) }

/** Clé de rotation des textes : un compte par thème, et un pour les tâches. */
const val TASK_TURNS = "TASKS"
val HabitTheme.turnKey: String get() = name

/** Mots propres à cette version, utilisés par le code commun. */
object Wording {
    const val NEW_HABIT = "Nouveau suivi"
    const val DELETE_HABIT = "Supprimer ce suivi"
    const val DELETE_HABIT_DETAIL = "Le compteur, le plan et les écarts notés seront effacés."
    val LAPSE_KEPT: String? = null
    const val URGES = "Envies repoussées"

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

    fun urgePassed(before: AppData, after: AppData): String = "Tu as tenu. Al hamdoulillah."
    fun taskDone(before: AppData, after: AppData): String? = null
}
