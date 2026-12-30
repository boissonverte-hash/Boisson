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
    /** Quand ont été faites les tâches supprimées depuis : effacer la liste n'efface pas les statistiques. */
    val doneLog: List<Long> = emptyList(),
    /** Version RPG seulement. L'autre version le garde tel quel, pour ne rien perdre en passant de l'une à l'autre. */
    val hero: Hero? = null,
    /** Version Noxchalla seulement. Gardé tel quel par les autres, comme le héros. */
    val creed: Creed? = null,
)

/** Ce que l'utilisateur ajoute lui-même aux trois verrous. */
@Serializable
data class Creed(
    /** Du plus proche au plus lointain : père, grand-père, arrière-grand-père… */
    val ancestors: List<String> = emptyList(),
    val own: List<OwnWord> = emptyList(),
    /** Combien de fois les verrous ont servi, par thème : fait tourner les textes. */
    val turns: Map<String, Int> = emptyMap(),
)

@Serializable
data class OwnWord(val id: String = newId(), val lock: String, val text: String, val source: String = "")

@Serializable
data class Hero(
    val name: String,
    val skin: Int = 0,
    val hair: Int = 0,
    val hairColor: Int = 0,
    val outfit: Int = 0,
    /** Équipement retiré par choix. Le reste se porte dès qu'il est gagné. */
    val stored: Set<String> = emptySet(),
    /** Dernier niveau annoncé à l'écran. */
    val seenLevel: Int = 1,
)

enum class TimePer { DAY, WEEK }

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
    /** Dates des envies passées. Celles d'avant la version 1.1 sont comptées ci-dessus, mais sans date. */
    val urgeLog: List<Long> = emptyList(),
    /** Temps que prenait l'habitude, en minutes par jour ou par semaine. 0 si non précisé. */
    val timeMinutes: Int = 0,
    val timePer: TimePer = TimePer.DAY,
    /** Monstre choisi, version RPG seulement. */
    val foe: String = "",
    /** Thème des textes affichés, version Noxchalla seulement. Vide : deviné d'après le nom. */
    val theme: String = "",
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
