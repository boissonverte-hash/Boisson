package app.depuis

import app.depuis.model.AppData
import app.depuis.model.Habit
import app.depuis.model.Lapse
import app.depuis.model.Slices
import app.depuis.model.Span
import app.depuis.model.Task
import app.depuis.model.TimePer
import app.depuis.model.removeTasks
import app.depuis.model.restoreTasks
import app.depuis.model.savedMinutes
import app.depuis.model.tasksDone
import app.depuis.ui.axisStep
import app.depuis.ui.formatHours
import app.depuis.ui.formatSaved
import app.depuis.ui.formatSavedDays
import app.depuis.ui.timeCostText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class StatsTest {
    private val zone = ZoneId.of("Europe/Brussels")
    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()
    private fun habit(start: String, vararg lapses: String) = Habit(
        name = "Écrans",
        startedAt = at(start),
        timeMinutes = 120,
        lapses = lapses.map { Lapse(at(it)) },
    )

    @Test
    fun `deux heures par jour pendant 84 jours font 168 heures, soit 7 jours`() {
        val saved = habit("2026-09-01T08:00").savedMinutes(at("2026-11-24T08:00"), zone)
        // Le passage à l'heure d'hiver est dans la période : les jours restent des jours.
        assertEquals("168 heures = 7 jours", formatSaved(saved).replace('\u00A0', ' '))
    }

    @Test
    fun `un jour avec un ecart ne rapporte rien, meme avec deux ecarts`() {
        val now = at("2026-12-11T00:00")
        assertEquals(20 * 60.0, habit("2026-12-01T00:00").savedMinutes(now, zone), 0.01)
        val broken = habit("2026-12-01T00:00", "2026-12-05T10:00", "2026-12-05T23:00")
        assertEquals(18 * 60.0, broken.savedMinutes(now, zone), 0.01)
    }

    @Test
    fun `le temps par semaine est reparti sur sept jours`() {
        val weekly = habit("2026-12-01T00:00").copy(timeMinutes = 420, timePer = TimePer.WEEK)
        assertEquals(14 * 60.0, weekly.savedMinutes(at("2026-12-15T00:00"), zone), 0.01)
    }

    @Test
    fun `rien avant le depart, ni si l'horloge recule`() {
        assertEquals(0.0, habit("2026-12-10T00:00").savedMinutes(at("2026-12-01T00:00"), zone), 0.0)
    }

    @Test
    fun `la courbe cumulee part de la periode et finit au total gagne`() {
        val habit = habit("2026-12-01T00:00", "2026-12-20T12:00")
        val now = at("2026-12-25T12:00")
        val curve = Slices(Span.WEEK, habit.startedAt, now, zone).growth { habit.savedMinutes(it, zone) }
        // Du 19 au 25 : l'écart du 20 donne un plat, et aujourd'hui compte pour une demi-journée.
        assertEquals(listOf(120.0, 120.0, 240.0, 360.0, 480.0, 600.0, 660.0), curve.lines[0].map { Math.round(it).toDouble() })
    }

    @Test
    fun `chaque evenement tombe dans une seule tranche`() {
        val now = at("2026-12-25T12:00")
        val events = listOf("2026-12-25T00:00", "2026-12-25T11:59", "2026-12-19T00:00", "2026-12-18T23:59").map(::at)
        val curve = Slices(Span.WEEK, null, now, zone).counts(events)
        assertEquals(listOf(1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 2.0), curve.lines[0])
        val all = Slices(Span.ALL, at("2020-01-01T10:00"), now, zone).counts(listOf(at("2020-01-01T10:00"), now))
        assertEquals(2.0, all.lines[0].sum(), 0.0)
        assertEquals(1.0, all.lines[0].last(), 0.0)
    }

    @Test
    fun `effacer les taches faites garde les statistiques`() {
        val done = Task(title = "a", doneAt = 5L)
        val open = Task(title = "b")
        val data = AppData(tasks = listOf(done, open))
        val cleared = data.removeTasks(setOf(done.id, open.id))
        assertEquals(listOf(5L), cleared.tasksDone)
        assertEquals(data.tasksDone, cleared.restoreTasks(listOf(done, open)).tasksDone)
    }

    @Test
    fun `durees lisibles, jamais arrondies vers le haut`() {
        fun String?.plain() = this?.replace('\u00A0', ' ')
        assertEquals("0 minute", formatHours(0.0))
        assertEquals("59 minutes", formatHours(59.9))
        assertEquals("1 heure", formatHours(60.0).plain())
        assertEquals("1,5 heure", formatHours(90.0).plain())
        assertEquals("9,9 heures", formatHours(599.0).plain())
        assertEquals("1 460 heures", formatHours(1460 * 60.0).plain())
        assertNull(formatSavedDays(143.0))
        assertEquals("0,1 jour", formatSavedDays(144.0).plain())
        assertEquals("2 jours", formatSavedDays(2880.0).plain())
        assertEquals("2 h 05 par jour", Habit(name = "", startedAt = 0, timeMinutes = 125).timeCostText())
    }

    @Test
    fun `l'axe a des graduations entieres et peu nombreuses`() {
        for (max in listOf(0.2, 1.0, 2.0, 3.0, 5.0, 9.0, 12.0, 47.0, 58.0, 101.0, 1460.0, 99999.0)) {
            val step = axisStep(max)
            assertTrue("$max", step >= 1.0 && step % 1.0 == 0.0)
            assertTrue("$max", Math.ceil(max / step) in 1.0..5.0)
        }
    }
}
