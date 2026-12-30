package app.depuis.ui

import app.depuis.model.Elapsed
import app.depuis.model.Milestone
import app.depuis.model.atZone
import app.depuis.model.toLocalDate
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val fullDate = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)
private val dayAndMonth = DateTimeFormatter.ofPattern("d MMMM", Locale.FRENCH)
private val weekday = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)
private val clock = DateTimeFormatter.ofPattern("HH:mm", Locale.FRENCH)

fun plural(count: Long, one: String, many: String = one + "s"): String =
    if (count < 2) "$count $one" else "$count $many"

fun plural(count: Int, one: String, many: String = one + "s"): String = plural(count.toLong(), one, many)

/** Le grand chiffre et son unité : « 84 » + « jours », ou « 5 » + « heures » le premier jour. */
data class BigDuration(val number: String, val unit: String, val detail: String?)

fun Elapsed.big(): BigDuration = when {
    totalDays > 0 -> BigDuration(
        number = totalDays.toString(),
        unit = if (totalDays < 2) "jour" else "jours",
        detail = when {
            years > 0 || months > 0 -> calendar()
            hours > 0 -> "et " + plural(hours, "heure")
            else -> null
        },
    )
    hours > 0 -> BigDuration(
        number = hours.toString(),
        unit = if (hours < 2) "heure" else "heures",
        detail = if (minutes > 0) "et " + plural(minutes, "minute") else null,
    )
    else -> BigDuration(minutes.toString(), if (minutes < 2) "minute" else "minutes", null)
}

/** « 1 an, 2 mois et 3 jours » */
fun Elapsed.calendar(): String {
    val parts = listOfNotNull(
        years.takeIf { it > 0 }?.let { plural(it, "an") },
        months.takeIf { it > 0 }?.let { "$it mois" },
        days.takeIf { it > 0 }?.let { plural(it, "jour") },
    )
    return if (parts.size < 2) parts.joinToString() else parts.dropLast(1).joinToString() + " et " + parts.last()
}

/** Forme courte : « 84 jours », « 5 heures », « 12 minutes ». */
fun Elapsed.short(): String = big().let { "${it.number} ${it.unit}" }

fun Milestone.label(): String = if (years > 0) plural(years, "an") else plural(days, "jour")

fun formatDate(at: Long, zone: ZoneId): String = at.atZone(zone).format(fullDate)
fun formatTime(at: Long, zone: ZoneId): String = at.atZone(zone).format(clock)
fun formatWeekday(date: LocalDate): String =
    date.format(weekday).replaceFirstChar { it.titlecase(Locale.FRENCH) }

fun formatDaysLeft(days: Long): String = when (days) {
    0L -> "aujourd'hui"
    1L -> "demain"
    else -> "dans $days jours"
}

/** « aujourd'hui à 14:30 », « hier à 22:10 », « le 3 mars 2026 à 09:00 » */
fun formatMoment(at: Long, now: Long, zone: ZoneId): String {
    val day = when (ChronoUnit.DAYS.between(at.toLocalDate(zone), now.toLocalDate(zone))) {
        0L -> "aujourd'hui"
        1L -> "hier"
        else -> "le " + formatDate(at, zone)
    }
    return "$day à ${formatTime(at, zone)}"
}

/** Rappel neutre d'un jour prévu et passé : « prévue hier », « prévue le 3 mars ». */
fun formatPlannedDay(day: LocalDate, today: LocalDate): String =
    if (day == today.minusDays(1)) "prévue hier" else "prévue le " + day.format(dayAndMonth)
