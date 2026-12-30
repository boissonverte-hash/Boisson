package app.depuis.game

import app.depuis.model.AppData
import app.depuis.model.DAILY_FOCUS
import app.depuis.model.Habit
import app.depuis.model.Hero
import app.depuis.model.cleanDays
import app.depuis.model.savedMinutes
import app.depuis.model.startMillis
import app.depuis.model.tasksDone
import app.depuis.model.toLocalDate
import java.time.ZoneId
import kotlin.math.floor

/*
 * Les règles du jeu. Tout se calcule à partir des données suivies : rien n'est stocké à part,
 * donc annuler une action annule aussi ce qu'elle a rapporté.
 */

const val XP_DAY = 10
const val XP_URGE = 15
const val XP_QUEST = 10

/** Au-delà, une envie compte toujours dans les statistiques, mais ne rapporte plus rien. */
const val URGES_PER_DAY = 5

/**
 * Jours gagnés contre l'ennemi : jours entiers sans écart, arrêtés à minuit dernier.
 * Un écart aujourd'hui ne reprend donc rien : la journée ne rapporte pas, c'est tout.
 */
fun Habit.wonDays(at: Long, zone: ZoneId): Int =
    floor(cleanDays(at.toLocalDate(zone).startMillis(zone), zone) + 1e-6).toInt()

/** Envies qui rapportent, [URGES_PER_DAY] par jour au plus. Celles sans date comptent toutes. */
fun Habit.countedUrges(at: Long, zone: ZoneId): Int =
    (urgesPassed - urgeLog.size) + urgeLog.cappedPerDay(URGES_PER_DAY, at, zone)

private fun List<Long>.cappedPerDay(limit: Int, at: Long, zone: ZoneId): Int =
    filter { it <= at }.groupingBy { it.toLocalDate(zone) }.eachCount().values.sumOf { minOf(it, limit) }

/** Trois quêtes par jour rapportent, pas plus : remplir sa liste de broutilles ne fait pas monter. */
fun AppData.xp(at: Long, zone: ZoneId): Int =
    habits.sumOf { it.wonDays(at, zone) * XP_DAY + it.countedUrges(at, zone) * XP_URGE } +
        tasksDone.cappedPerDay(DAILY_FOCUS, at, zone) * XP_QUEST

/** XP totale à atteindre pour ce niveau : 0, 40, 120, 240, 400… */
fun xpForLevel(level: Int): Int = 20 * level * (level - 1)

fun levelOf(xp: Int): Int = generateSequence(1) { it + 1 }.first { xp < xpForLevel(it + 1) }

fun rankOf(level: Int): String = when {
    level < 4 -> "Recrue"
    level < 8 -> "Sentinelle"
    level < 13 -> "Garde"
    level < 20 -> "Stratège"
    else -> "Légende"
}

/** L'ennemi change de forme quand sa barre de vie tombe à zéro. Rien ne la fait remonter. */
data class Foe(val form: Int, val hp: Int, val maxHp: Int)

private val formHp = listOf(5, 10, 25, 50, 90, 185)

/** Un jour gagné ou une envie surmontée enlève un point de vie. */
fun Habit.foe(at: Long, zone: ZoneId): Foe {
    var damage = wonDays(at, zone) + countedUrges(at, zone)
    var form = 1
    while (true) {
        val max = formHp.getOrElse(form - 1) { 365 }
        if (damage < max) return Foe(form, max - damage, max)
        damage -= max
        form++
    }
}

enum class Slot { WEAPON, SHIELD, ARMOR, CAPE, HEAD }

enum class Gear(val slot: Slot, val level: Int, val label: String, val sprite: String) {
    STAFF(Slot.WEAPON, 2, "Bâton de marche", "baton"),
    WOOD_SHIELD(Slot.SHIELD, 3, "Bouclier de bois", "bouclier"),
    SWORD(Slot.WEAPON, 5, "Épée de fer", "epee"),
    ARMOR(Slot.ARMOR, 7, "Plastron", "plastron"),
    CAPE(Slot.CAPE, 9, "Cape rouge", "cape"),
    STEEL_SHIELD(Slot.SHIELD, 12, "Bouclier d'acier", "bouclier_acier"),
    DAWN_SWORD(Slot.WEAPON, 16, "Épée de l'aube", "epee_aube"),
    CROWN(Slot.HEAD, 20, "Couronne", "couronne"),
}

/** Par emplacement, la meilleure pièce gagnée et non rangée. */
fun Hero.wornGear(level: Int): Set<Gear> = Gear.entries
    .filter { it.level <= level && it.name !in stored }
    .groupBy { it.slot }.values.mapTo(mutableSetOf()) { pieces -> pieces.maxBy { it.level } }

/** Range ou ressort une pièce. La porter range les meilleures du même emplacement, qui la cacheraient. */
fun Hero.toggle(gear: Gear, level: Int): Hero =
    if (gear in wornGear(level)) {
        copy(stored = stored + gear.name)
    } else {
        val hiding = Gear.entries.filter { it.slot == gear.slot && it.level > gear.level }.map { it.name }
        copy(stored = stored - gear.name + hiding)
    }

enum class Monster(val sprite: String, val label: String) {
    SLIME("gelee", "Gelée"),
    GHOST("spectre", "Spectre"),
    DRAGON("dragon", "Dragon"),
    SKULL("crane", "Crâne"),
    MIMIC("coffre", "Coffre piégé"),
    EYE("oeil", "Œil"),
}

/** Le monstre choisi, sinon un monstre stable tiré de l'identifiant (sauvegarde de la version simple). */
val Habit.monster: Monster
    get() = Monster.entries.find { it.sprite == foe } ?: Monster.entries[Math.floorMod(id.hashCode(), Monster.entries.size)]

class Medal(val name: String, val goal: String, val done: Int, val target: Int) {
    val earned: Boolean get() = done >= target
}

fun AppData.medals(now: Long, zone: ZoneId): List<Medal> {
    val days = habits.maxOfOrNull { it.wonDays(now, zone) } ?: 0
    val urges = habits.sumOf { it.urgesPassed }
    val quests = tasksDone.size
    val savedHours = (habits.sumOf { it.savedMinutes(now, zone) } / 60 + 1e-6).toInt()
    val recovery = habits.filter { it.lapses.isNotEmpty() }
        .maxOfOrNull { habit ->
            val marks = habit.lapses.map { it.at }.sorted() + now
            marks.zipWithNext { a, b -> ((b - a) / 86_400_000L).toInt() }.max()
        } ?: 0
    return listOf(
        Medal("Première victoire", "Surmonter une envie", urges, 1),
        Medal("Une semaine", "7 jours gagnés contre un ennemi", days, 7),
        Medal("De retour", "7 jours d'affilée après un écart", recovery, 7),
        Medal("Un jour repris", "24 heures économisées", savedHours, 24),
        Medal("Dix quêtes", "10 quêtes accomplies", quests, 10),
        Medal("Un mois", "30 jours gagnés contre un ennemi", days, 30),
        Medal("Sang-froid", "25 envies surmontées", urges, 25),
        Medal("Une semaine reprise", "168 heures économisées", savedHours, 168),
        Medal("Cent quêtes", "100 quêtes accomplies", quests, 100),
        Medal("Cent jours", "100 jours gagnés contre un ennemi", days, 100),
        Medal("Un an", "365 jours gagnés contre un ennemi", days, 365),
    )
}
