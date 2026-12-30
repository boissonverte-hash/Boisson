package app.depuis

import app.depuis.game.Foe
import app.depuis.game.Gear
import app.depuis.game.foe
import app.depuis.game.levelOf
import app.depuis.game.medals
import app.depuis.game.toggle
import app.depuis.game.wonDays
import app.depuis.game.wornGear
import app.depuis.game.xp
import app.depuis.game.xpForLevel
import app.depuis.model.AppData
import app.depuis.model.Habit
import app.depuis.model.Hero
import app.depuis.model.Lapse
import app.depuis.model.Task
import app.depuis.model.removeTasks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class AdventureTest {
    private val zone = ZoneId.of("Europe/Brussels")
    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()
    private val now = at("2026-12-11T18:00")
    private val habit = Habit(name = "Tabac", startedAt = at("2026-12-01T00:00"))

    @Test
    fun `un ecart aujourd'hui ne retire rien de ce qui est gagne`() {
        val before = AppData(habits = listOf(habit.copy(urgesPassed = 2, urgeLog = listOf(now, now))))
        val after = AppData(habits = before.habits.map { it.copy(lapses = listOf(Lapse(now))) })
        assertEquals(10 * 10 + 2 * 15, before.xp(now, zone))
        assertEquals(before.xp(now, zone), after.xp(now, zone))
        assertEquals(before.habits[0].foe(now, zone), after.habits[0].foe(now, zone))
        // Demain, cette journée n'aura simplement rien rapporté.
        val tomorrow = at("2026-12-12T18:00")
        assertEquals(before.xp(now, zone), after.xp(tomorrow, zone))
        assertEquals(before.xp(now, zone) + 10, before.xp(tomorrow, zone))
    }

    @Test
    fun `seuls les jours entiers comptent`() {
        val late = Habit(name = "", startedAt = at("2026-12-10T22:00"))
        assertEquals(0, late.wonDays(at("2026-12-11T01:00"), zone))
        assertEquals(1, late.wonDays(at("2026-12-12T01:00"), zone))
    }

    @Test
    fun `les quetes et les envies sont plafonnees par jour`() {
        val yesterday = at("2026-12-10T12:00")
        val quests = AppData(doneLog = List(20) { now } + yesterday)
        assertEquals(3 * 10 + 10, quests.xp(now, zone))
        val fresh = Habit(name = "", startedAt = now, urgesPassed = 12, urgeLog = List(9) { now })
        // Trois envies sans date (avant la version 1.1), et cinq retenues sur neuf.
        assertEquals((3 + 5) * 15, AppData(habits = listOf(fresh)).xp(now, zone))
    }

    @Test
    fun `effacer les quetes faites ne retire pas d'XP`() {
        val task = Task(title = "a", doneAt = now)
        val data = AppData(tasks = listOf(task))
        assertEquals(data.xp(now, zone), data.removeTasks(setOf(task.id)).xp(now, zone))
    }

    @Test
    fun `les niveaux suivent leurs seuils`() {
        assertEquals(1, levelOf(0))
        assertEquals(1, levelOf(39))
        assertEquals(2, levelOf(40))
        for (level in 1..60) {
            assertEquals(level, levelOf(xpForLevel(level)))
            assertEquals(level, levelOf(xpForLevel(level + 1) - 1))
        }
    }

    @Test
    fun `l'ennemi change de forme et sa vie ne tombe jamais a zero`() {
        fun after(days: Long) = habit.foe(habit.startedAt + days * 86_400_000L + 3_600_000L, zone)
        assertEquals(Foe(1, 5, 5), after(0))
        assertEquals(Foe(1, 1, 5), after(4))
        assertEquals(Foe(2, 10, 10), after(5))
        assertEquals(Foe(3, 25, 25), after(15))
        for (days in 0L..1500L step 7) assertTrue(after(days).hp in 1..after(days).maxHp)
    }

    @Test
    fun `porter une piece range celles qui la cacheraient`() {
        val hero = Hero(name = "Alix")
        assertEquals(setOf(Gear.SWORD, Gear.WOOD_SHIELD), hero.wornGear(5))
        val old = hero.toggle(Gear.STAFF, 5)
        assertEquals(setOf(Gear.STAFF, Gear.WOOD_SHIELD), old.wornGear(5))
        assertEquals(setOf(Gear.SWORD, Gear.WOOD_SHIELD), old.toggle(Gear.SWORD, 5).wornGear(5))
        assertFalse(Gear.WOOD_SHIELD in hero.toggle(Gear.WOOD_SHIELD, 5).wornGear(5))
    }

    @Test
    fun `ranger une piece n'empeche pas de porter la suivante quand elle est gagnee`() {
        val old = Hero(name = "Alix").toggle(Gear.STAFF, 2)
        assertEquals(emptySet<Gear>(), old.wornGear(2))
        assertTrue(Gear.SWORD in old.wornGear(5))
    }

    @Test
    fun `reprendre apres un ecart vaut une medaille`() {
        fun comeback(lapse: String) = AppData(habits = listOf(habit.copy(lapses = listOf(Lapse(at(lapse))))))
            .medals(now, zone).single { it.name == "De retour" }.earned
        assertTrue(comeback("2026-12-04T10:00"))
        assertFalse(comeback("2026-12-05T10:00"))
        assertFalse(AppData(habits = listOf(habit)).medals(now, zone).single { it.name == "De retour" }.earned)
    }
}
