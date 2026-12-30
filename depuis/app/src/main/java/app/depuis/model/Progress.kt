package app.depuis.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

fun Long.atZone(zone: ZoneId): ZonedDateTime = Instant.ofEpochMilli(this).atZone(zone)
fun Long.toLocalDate(zone: ZoneId): LocalDate = atZone(zone).toLocalDate()

/** Début de la période en cours : le dernier écart, sinon le départ. */
val Habit.currentSince: Long get() = lapses.maxOfOrNull { it.at } ?: startedAt

/** Durée écoulée, en jours calendaires de l'utilisateur (insensible aux changements d'heure). */
data class Elapsed(
    val totalDays: Long,
    val years: Int,
    val months: Int,
    val days: Int,
    val hours: Int,
    val minutes: Int,
)

fun elapsedBetween(from: Long, to: Long, zone: ZoneId): Elapsed {
    val start = from.atZone(zone)
    // Si l'horloge du téléphone recule, on affiche 0 plutôt qu'une durée négative.
    val end = maxOf(from, to).atZone(zone)
    val totalDays = ChronoUnit.DAYS.between(start, end)
    val totalMonths = ChronoUnit.MONTHS.between(start, end)
    val afterDays = start.plusDays(totalDays)
    val minutes = ChronoUnit.MINUTES.between(afterDays, end)
    return Elapsed(
        totalDays = totalDays,
        years = (totalMonths / 12).toInt(),
        months = (totalMonths % 12).toInt(),
        days = ChronoUnit.DAYS.between(start.plusMonths(totalMonths), end).toInt(),
        hours = (minutes / 60).toInt(),
        minutes = (minutes % 60).toInt(),
    )
}

fun Habit.longestStreak(now: Long, zone: ZoneId): Elapsed {
    val marks = listOf(startedAt) + lapses.map { it.at }.sorted() + maxOf(now, currentSince)
    val (from, to) = marks.zipWithNext().maxBy { (a, b) -> b - a }
    return elapsedBetween(from, to, zone)
}

/** Jours depuis le départ (aujourd'hui compris), et combien d'entre eux sont sans écart. */
data class DayCount(val without: Long, val total: Long)

fun Habit.dayCount(now: Long, zone: ZoneId): DayCount {
    val first = startedAt.toLocalDate(zone)
    val total = ChronoUnit.DAYS.between(first, maxOf(now, currentSince).toLocalDate(zone)) + 1
    val lapseDays = lapses.map { it.at.toLocalDate(zone) }.distinct().size
    return DayCount(without = total - lapseDays, total = total)
}

data class Milestone(val days: Int = 0, val years: Int = 0)

data class MilestoneProgress(
    val next: Milestone,
    /** Avancement entre le palier précédent et le suivant, de 0 à 1. */
    val fraction: Float,
    /** En jours de calendrier : 0 si le palier tombe aujourd'hui, 1 s'il tombe demain. */
    val daysLeft: Long,
    /** Palier franchi il y a moins de 24 heures, s'il y en a un. */
    val justReached: Milestone?,
)

private val dayMilestones = listOf(1, 3, 7, 14, 30, 60, 90, 180).map { Milestone(days = it) }

fun milestoneProgress(since: Long, now: Long, zone: ZoneId): MilestoneProgress {
    val start = since.atZone(zone)
    val current = maxOf(since, now).atZone(zone)
    val all = dayMilestones.asSequence() + generateSequence(1) { it + 1 }.map { Milestone(years = it) }

    var previous: Milestone? = null
    var previousDate = start
    for (milestone in all) {
        val date = start.plusDays(milestone.days.toLong()).plusYears(milestone.years.toLong())
        if (date > current) {
            val span = ChronoUnit.MILLIS.between(previousDate, date).toFloat()
            return MilestoneProgress(
                next = milestone,
                fraction = ChronoUnit.MILLIS.between(previousDate, current) / span,
                daysLeft = ChronoUnit.DAYS.between(current.toLocalDate(), date.toLocalDate()),
                justReached = previous.takeIf { ChronoUnit.HOURS.between(previousDate, current) < 24 },
            )
        }
        previous = milestone
        previousDate = date
    }
    error("La suite des paliers est infinie")
}
