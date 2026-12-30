package app.depuis

import app.depuis.model.DayCount
import app.depuis.model.Elapsed
import app.depuis.model.Habit
import app.depuis.model.Lapse
import app.depuis.model.Milestone
import app.depuis.model.currentSince
import app.depuis.model.dayCount
import app.depuis.model.elapsedBetween
import app.depuis.model.longestStreak
import app.depuis.model.milestoneProgress
import app.depuis.ui.BigDuration
import app.depuis.ui.big
import app.depuis.ui.calendar
import app.depuis.ui.formatDaysLeft
import app.depuis.ui.formatMoment
import app.depuis.ui.formatPlannedDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

private val zone = ZoneId.of("Europe/Brussels")
private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

class ProgressTest {
    private fun habit(start: String, vararg lapses: String) =
        Habit(name = "Tabac", startedAt = at(start), lapses = lapses.map { Lapse(at(it)) })

    @Test
    fun `duree en annees, mois et jours`() {
        val elapsed = elapsedBetween(at("2025-01-31T10:00"), at("2026-03-02T12:30"), zone)
        assertEquals(Elapsed(totalDays = 395, years = 1, months = 1, days = 2, hours = 2, minutes = 30), elapsed)
        assertEquals("1 an, 1 mois et 2 jours", elapsed.calendar())
    }

    @Test
    fun `le passage a l'heure d'ete ne retire pas un jour`() {
        // 23 heures réelles séparent ces deux instants.
        assertEquals(1, elapsedBetween(at("2026-03-28T12:00"), at("2026-03-29T12:00"), zone).totalDays)
    }

    @Test
    fun `une horloge qui recule donne zero`() {
        val elapsed = elapsedBetween(at("2026-05-02T10:00"), at("2026-05-01T10:00"), zone)
        assertEquals(Elapsed(0, 0, 0, 0, 0, 0), elapsed)
    }

    @Test
    fun `grand chiffre selon la duree`() {
        fun big(to: String) = elapsedBetween(at("2026-05-01T10:00"), at(to), zone).big()
        assertEquals(BigDuration("0", "minute", null), big("2026-05-01T10:00"))
        assertEquals(BigDuration("5", "heures", "et 1 minute"), big("2026-05-01T15:01"))
        assertEquals(BigDuration("1", "jour", "et 2 heures"), big("2026-05-02T12:00"))
        assertEquals(BigDuration("40", "jours", "1 mois et 9 jours"), big("2026-06-10T10:00"))
    }

    @Test
    fun `un ecart relance le compteur mais garde le total et le record`() {
        val habit = habit("2026-01-01T08:00", "2026-01-21T22:00")
        val now = at("2026-01-30T09:00")
        assertEquals(at("2026-01-21T22:00"), habit.currentSince)
        assertEquals(DayCount(without = 29, total = 30), habit.dayCount(now, zone))
        assertEquals(20, habit.longestStreak(now, zone).totalDays)
    }

    @Test
    fun `deux ecarts le meme jour ne comptent qu'une fois`() {
        val habit = habit("2026-01-01T08:00", "2026-01-05T09:00", "2026-01-05T21:00")
        assertEquals(DayCount(without = 9, total = 10), habit.dayCount(at("2026-01-10T12:00"), zone))
    }

    @Test
    fun `un ecart note apres coup ne masque pas le plus recent`() {
        assertEquals(
            at("2026-01-09T09:00"),
            habit("2026-01-01T08:00", "2026-01-09T09:00", "2026-01-05T09:00").currentSince,
        )
    }

    @Test
    fun `progression entre deux paliers`() {
        val progress = milestoneProgress(at("2026-01-01T08:00"), at("2026-01-06T08:00"), zone)
        assertEquals(Milestone(days = 7), progress.next)
        assertEquals(0.5f, progress.fraction, 0.001f)
        assertEquals(2, progress.daysLeft)
        assertNull(progress.justReached)
    }

    @Test
    fun `le palier tombe aujourd'hui, demain ou plus tard`() {
        val start = at("2026-01-01T18:00")
        assertEquals("demain", formatDaysLeft(milestoneProgress(start, at("2026-01-01T19:00"), zone).daysLeft))
        assertEquals("aujourd'hui", formatDaysLeft(milestoneProgress(start, at("2026-01-02T08:00"), zone).daysLeft))
        assertEquals("dans 2 jours", formatDaysLeft(milestoneProgress(start, at("2026-01-02T18:00"), zone).daysLeft))
    }

    @Test
    fun `palier franchi signale pendant une journee`() {
        val start = at("2026-01-01T08:00")
        assertEquals(Milestone(days = 7), milestoneProgress(start, at("2026-01-08T08:00"), zone).justReached)
        assertEquals(Milestone(days = 7), milestoneProgress(start, at("2026-01-09T07:59"), zone).justReached)
        assertNull(milestoneProgress(start, at("2026-01-09T08:00"), zone).justReached)
    }

    @Test
    fun `les paliers deviennent annuels et ne s'arretent jamais`() {
        val start = at("2020-02-29T08:00")
        assertEquals(Milestone(years = 1), milestoneProgress(start, at("2020-12-01T08:00"), zone).next)
        assertEquals(Milestone(years = 41), milestoneProgress(start, at("2060-12-01T08:00"), zone).next)
    }

    @Test
    fun `dates en clair`() {
        val now = at("2026-05-02T10:00")
        assertEquals("aujourd'hui à 09:05", formatMoment(at("2026-05-02T09:05"), now, zone))
        assertEquals("hier à 23:59", formatMoment(at("2026-05-01T23:59"), now, zone))
        assertEquals("le 3 mars 2026 à 09:00", formatMoment(at("2026-03-03T09:00"), now, zone))
        val today = LocalDate.of(2026, 5, 2)
        assertEquals("prévue hier", formatPlannedDay(today.minusDays(1), today))
        assertEquals("prévue le 28 avril", formatPlannedDay(LocalDate.of(2026, 4, 28), today))
    }
}
