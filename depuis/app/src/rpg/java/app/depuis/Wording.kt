package app.depuis

import app.depuis.game.xp
import app.depuis.model.AppData
import app.depuis.model.Hero
import java.time.ZoneId

enum class Tab { HABITS, TASKS, HERO, STATS }

data object HeroEdit : Screen

fun AppViewModel.changeHero(change: (Hero) -> Hero) = update { data -> data.copy(hero = data.hero?.let(change)) }

/** Mots propres à cette version, utilisés par le code commun. */
object Wording {
    const val NEW_HABIT = "Nouvel ennemi"
    const val DELETE_HABIT = "Supprimer cet ennemi"
    const val DELETE_HABIT_DETAIL = "Le compteur, le plan, les écarts notés et l'XP gagnée contre lui seront effacés."
    val LAPSE_KEPT: String? = "Ton héros garde son équipement, et l'ennemi ne reprend pas de vie."
    const val URGES = "Envies vaincues"

    const val TASK = "Quête"
    const val ADD_TASK = "Ajouter une quête"
    const val EMPTY_TODAY = "Choisis une à trois quêtes pour aujourd'hui."
    const val TASK_DELETED = "Quête supprimée"
    const val TASKS_DELETED = "quêtes supprimées"
    const val TASKS_DONE = "Quêtes accomplies"
    const val DAY_FULL = "Journée déjà bien remplie : ajoutée à « Plus tard »"
    const val THREE_OPEN = "Tu as déjà trois quêtes ouvertes aujourd'hui"

    const val STATS_EMPTY = "Ajoute un ennemi et indique le temps qu'il te prenait. Le total s'affichera ici."
    const val BY_HABIT = "Par ennemi"

    fun urgePassed(before: AppData, after: AppData): String = "Envie vaincue !" + gain(before, after)
    fun taskDone(before: AppData, after: AppData): String? = "Quête accomplie !" + gain(before, after)

    private fun gain(before: AppData, after: AppData): String {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val gained = after.xp(now, zone) - before.xp(now, zone)
        return if (gained > 0) " +$gained XP" else ""
    }
}
