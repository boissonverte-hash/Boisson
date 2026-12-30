package app.depuis.model

import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.floor

/** Temps que prenait l'habitude, en moyenne par jour. */
val Habit.minutesPerDay: Double get() = if (timePer == TimePer.WEEK) timeMinutes / 7.0 else timeMinutes.toDouble()

/**
 * Jours sans écart entre le départ et [at], fractions comprises. Un jour avec un écart compte pour
 * zéro en entier : le temps économisé est sous-estimé plutôt que gonflé.
 */
fun Habit.cleanDays(at: Long, zone: ZoneId): Double {
    if (at <= startedAt) return 0.0
    val first = startedAt.toLocalDate(zone)
    val last = at.toLocalDate(zone)

    fun share(day: LocalDate): Double {
        val from = day.startMillis(zone)
        val to = day.plusDays(1).startMillis(zone)
        return (minOf(at, to) - maxOf(startedAt, from)).coerceAtLeast(0) / (to - from).toDouble()
    }

    val all = if (first == last) share(first) else share(first) + ChronoUnit.DAYS.between(first, last) - 1 + share(last)
    val lost = lapses.filter { it.at <= at }.map { it.at.toLocalDate(zone) }.distinct().sumOf(::share)
    return (all - lost).coerceAtLeast(0.0)
}

fun Habit.savedMinutes(at: Long, zone: ZoneId): Double = cleanDays(at, zone) * minutesPerDay

/** Tâches faites, y compris celles effacées depuis. */
val AppData.tasksDone: List<Long> get() = tasks.mapNotNull { it.doneAt } + doneLog

fun LocalDate.startMillis(zone: ZoneId): Long = atStartOfDay(zone).toInstant().toEpochMilli()

enum class Span(val label: String, val days: Int?) {
    WEEK("7 jours", 7),
    MONTH("30 jours", 30),
    YEAR("1 an", 365),
    ALL("Tout", null),
}

/**
 * Les points d'un graphique. Le point i couvre la période de [starts]\[i\] à [ends]\[i\] (jours inclus) ;
 * pour une courbe cumulée, il donne le total à la fin de cette période.
 */
class Curve(val starts: List<LocalDate>, val ends: List<LocalDate>, val lines: List<List<Double>>) {
    val max: Double get() = lines.maxOf { it.max() }
}

/** Découpe la période en tranches égales qui finissent aujourd'hui : un jour, une semaine, un mois ou un an. */
class Slices(span: Span, oldest: Long?, private val now: Long, private val zone: ZoneId) {
    private val today = now.toLocalDate(zone)
    private val dayCount: Long = span.days?.toLong()
        ?: maxOf(7, ChronoUnit.DAYS.between((oldest ?: now).toLocalDate(zone), today) + 1)
    val days: Long = when {
        dayCount <= 31 -> 1
        dayCount <= 400 -> 7
        dayCount <= 3_700 -> 30
        else -> 365
    }
    private val count = ((dayCount + days - 1) / days).toInt()
    private val ends = List(count) { today.minusDays((count - 1L - it) * days) }
    private val starts = ends.map { it.minusDays(days - 1) }

    /** Combien d'instants dans chaque tranche, pour chaque série. */
    fun counts(vararg series: List<Long>) = Curve(starts, ends, series.map(::count))

    /** Ce qu'une quantité cumulée a gagné depuis le début de la période. */
    fun growth(total: (Long) -> Double): Curve {
        val base = total(starts.first().startMillis(zone))
        // La fin d'aujourd'hui n'est pas arrivée : on s'arrête à maintenant.
        val marks = ends.dropLast(1).map { it.plusDays(1).startMillis(zone) } + now
        return Curve(starts, ends, listOf(marks.map { total(it) - base }))
    }

    private fun count(instants: List<Long>): List<Double> {
        val counts = DoubleArray(count)
        val first = starts.first()
        for (at in instants) {
            val index = floor(ChronoUnit.DAYS.between(first, at.toLocalDate(zone)) / days.toDouble()).toInt()
            if (index in counts.indices) counts[index]++
        }
        return counts.toList()
    }
}
