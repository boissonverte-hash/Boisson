package app.depuis.ui

import app.depuis.model.Curve
import app.depuis.model.Elapsed
import app.depuis.model.Habit
import app.depuis.model.Milestone
import app.depuis.model.TimePer
import app.depuis.model.atZone
import app.depuis.model.toLocalDate
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.floor

private val fullDate = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)
private val dayAndMonth = DateTimeFormatter.ofPattern("d MMMM", Locale.FRENCH)
private val weekday = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)
private val shortDay = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)
private val monthAndYear = DateTimeFormatter.ofPattern("MMM yyyy", Locale.FRENCH)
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

/** Nombre à la française, arrondi vers le bas : l'app n'annonce jamais plus que la réalité. */
private fun number(value: Double, decimals: Int): String =
    DecimalFormat("#,##0" + if (decimals > 0) "." + "#".repeat(decimals) else "", frenchNumbers)
        .apply { roundingMode = RoundingMode.DOWN }
        .format(value + 1e-6)

// Espace insécable ordinaire : toutes les polices l'ont, contrairement à l'espace fine de Locale.FRENCH.
private val frenchNumbers = DecimalFormatSymbols(Locale.FRENCH).apply { groupingSeparator = '\u00A0' }

private fun amount(value: Double, unit: String): String =
    number(value, if (value < 10) 1 else 0) + "\u00A0" + if (value + 1e-6 < 2) unit else unit + "s"

/** « 168 heures », « 3,5 heures », « 45 minutes » */
fun formatHours(minutes: Double): String = when {
    minutes + 1e-6 < 60 -> plural(floor(minutes + 1e-6).toLong(), "minute")
    else -> amount(minutes / 60, "heure")
}

/** « 7 jours » de 24 heures, ou null tant qu'il n'y a pas un dixième de jour. */
fun formatSavedDays(minutes: Double): String? = (minutes / 1440).takeIf { it + 1e-6 >= 0.1 }?.let { amount(it, "jour") }

/** « 168 heures = 7 jours » */
fun formatSaved(minutes: Double): String = listOfNotNull(formatHours(minutes), formatSavedDays(minutes)).joinToString(" = ")

/** « 2 h 30 par jour » */
fun Habit.timeCostText(): String {
    val hours = timeMinutes / 60
    val rest = timeMinutes % 60
    val time = when {
        hours == 0 -> "$rest min"
        rest == 0 -> "$hours h"
        else -> "%d h %02d".format(hours, rest)
    }
    return time + if (timePer == TimePer.DAY) " par jour" else " par semaine"
}

fun axisNumber(value: Double): String = number(value, 1)

fun shortDate(day: LocalDate): String =
    day.format(if (day.isBefore(LocalDate.now().minusDays(400))) monthAndYear else shortDay)

/** La période d'un point : « 3 mars », « du 3 au 9 mars », ou « jusqu'au 9 mars » pour un cumul. */
fun Curve.period(index: Int, cumulative: Boolean): String {
    val from = starts[index]
    val to = ends[index]
    return when {
        cumulative -> "Jusqu'au " + shortDate(to)
        from == to -> shortDate(to)
        else -> "Du " + shortDate(from) + " au " + shortDate(to)
    }
}
