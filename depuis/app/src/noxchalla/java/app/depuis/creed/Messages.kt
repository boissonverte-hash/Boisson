package app.depuis.creed

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class Lock(val label: String) { FAITH("Foi"), HONOR("Noxchalla"), SCIENCE("Science") }

/** Un texte affiché en grand par un verrou. */
sealed interface Message

/** Verset ou hadith, désigné par son identifiant dans `textes.json`, et une chose à faire tout de suite. */
data class Faith(val text: String, val act: String) : Message

/** [word] est un mot tchétchène, ou une date ; [meaning] ce qu'il veut dire. */
data class Honor(
    val word: String,
    val meaning: String,
    val question: String,
    val text: String,
    val act: String,
    val source: String,
) : Message

/** [limit] : ce que l'étude ne permet pas de dire. */
data class Science(
    val title: String,
    val text: String,
    val limit: String,
    val act: String,
    val source: String,
) : Message

/** Les noms donnés par l'utilisateur, du plus proche au plus lointain. */
data class Lineage(val names: List<String>) : Message

/** Phrase écrite par l'utilisateur. */
data class Own(val text: String, val source: String) : Message

/** Texte sacré tel qu'extrait par `outils/textes.py`. Rien n'est recopié à la main. */
@Serializable
data class Scripture(val id: String, val source: String, val arabic: String, val french: String) {
    val isQuran: Boolean get() = source.startsWith("Coran")
}

class Scriptures(raw: String) {
    private val byId = Json.decodeFromString<List<Scripture>>(raw).associateBy { it.id }
    val all: Collection<Scripture> get() = byId.values

    operator fun get(id: String): Scripture = byId[id] ?: error("Texte absent de textes.json : $id")
}

/**
 * Choisit le texte du [turn]-ième passage. Les textes du thème alternent avec les textes généraux,
 * et ceux de l'utilisateur, s'il en a écrit, reviennent une fois sur trois.
 */
fun rotate(turn: Int, own: List<Message>, themed: List<Message>, general: List<Message>): Message {
    if (own.isNotEmpty() && turn % 3 == 0) return own[turn / 3 % own.size]
    val rank = if (own.isEmpty()) turn else turn - turn / 3 - 1
    return when {
        themed.isEmpty() -> general[rank % general.size]
        general.isEmpty() -> themed[rank % themed.size]
        rank % 2 == 0 -> themed[rank / 2 % themed.size]
        else -> general[rank / 2 % general.size]
    }
}
