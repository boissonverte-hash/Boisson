package app.depuis

import app.depuis.creed.Faith
import app.depuis.creed.HabitTheme
import app.depuis.creed.Honor
import app.depuis.creed.Lock
import app.depuis.creed.Message
import app.depuis.creed.Own
import app.depuis.creed.Pool
import app.depuis.creed.Science
import app.depuis.creed.Scriptures
import app.depuis.creed.daily
import app.depuis.creed.habitTheme
import app.depuis.creed.mercy
import app.depuis.creed.rotate
import app.depuis.creed.taskPool
import app.depuis.creed.urgePool
import app.depuis.model.Habit
import app.depuis.ui.verseOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class TextsTest {
    private val scriptures = Scriptures(File("src/noxchalla/res/raw/textes.json").readText())
    private val pools: Map<String, Pool> =
        HabitTheme.entries.flatMap { theme -> Lock.entries.map { "$theme $it" to urgePool(it, theme) } }.toMap() +
            Lock.entries.associate { "TASKS $it" to taskPool(it) }
    private val faith = pools.values.flatMap { it.all }.filterIsInstance<Faith>() + mercy

    @Test
    fun `chaque texte sacre cite existe, et tous servent`() {
        val cited = faith.map { it.text } + daily
        cited.forEach { scriptures[it] }
        assertEquals(emptySet<String>(), scriptures.all.map { it.id }.toSet() - cited.toSet())
    }

    @Test
    fun `les textes sacres sont complets et references`() {
        scriptures.all.forEach { text ->
            assertTrue(text.id, text.arabic.any { it in '\u0621'..'\u064A' })
            assertTrue(text.id, text.french.length > 15)
            // Un extrait est signalé dans les deux langues, sauf quand la traduction commence en cours de phrase.
            if ("(…)" in text.arabic && text.isQuran) assertTrue(text.id, "(…)" in text.french)
            assertTrue(text.id, text.source.contains(text.id.substringAfter('-')) || text.id in text.source)
        }
    }

    @Test
    fun `le Coran domine toujours les hadiths`() {
        val (quran, hadith) = scriptures.all.partition { it.isQuran }
        assertTrue(quran.size >= 5 * hadith.size)
        pools.filterKeys { it.endsWith("FAITH") }.forEach { (name, pool) ->
            val (verses, others) = pool.all.map { scriptures[(it as Faith).text] }.partition { it.isQuran }
            assertTrue(name, verses.size >= 4 * others.size)
            // Le premier texte montré est un verset.
            assertTrue(name, scriptures[(rotate(0, emptyList(), pool.themed, pool.general) as Faith).text].isQuran)
        }
        assertTrue(mercy.all { scriptures[it.text].isQuran })
        assertTrue(daily.all { scriptures[it].isQuran })
    }

    @Test
    fun `chaque theme precis a ses propres textes dans les trois verrous`() {
        (HabitTheme.entries - HabitTheme.OTHER).forEach { theme ->
            assertTrue("$theme", urgePool(Lock.FAITH, theme).themed.size >= 2)
            assertTrue("$theme", urgePool(Lock.SCIENCE, theme).themed.isNotEmpty())
            if (theme != HabitTheme.SLEEP) assertTrue("$theme", urgePool(Lock.HONOR, theme).themed.isNotEmpty())
        }
    }

    @Test
    fun `chaque texte finit par une chose a faire, et la science dit ses limites`() {
        pools.values.flatMap { it.all }.forEach { message ->
            when (message) {
                is Faith -> assertTrue(message.act.isNotBlank())
                is Honor -> assertTrue(message.act.isNotBlank() && message.source.isNotBlank())
                is Science -> assertTrue(message.act.isNotBlank() && message.limit.isNotBlank() && message.source.isNotBlank())
                else -> error("Texte inattendu : $message")
            }
        }
    }

    @Test
    fun `les textes tournent sans se repeter avant la fin`() {
        pools.forEach { (name, pool) ->
            val shown = (0 until (2 * minOf(pool.themed.size, pool.general.size)).coerceAtLeast(2)).map { rotate(it, emptyList(), pool.themed, pool.general) }
            assertEquals(name, shown.size, shown.toSet().size)
            // Tous finissent par sortir.
            val all = (0 until 2 * pool.themed.size.coerceAtLeast(1) * pool.general.size).map { rotate(it, emptyList(), pool.themed, pool.general) }
            assertEquals(name, pool.all.toSet(), all.toSet())
        }
    }

    @Test
    fun `les paroles de l'utilisateur reviennent une fois sur trois, sans faire sauter les autres`() {
        val own = listOf(Own("a", ""), Own("b", ""))
        val pool = urgePool(Lock.HONOR, HabitTheme.PORN)
        val shown: List<Message> = (0 until 30).map { rotate(it, own, pool.themed, pool.general) }
        assertEquals(listOf(own[0], own[1], own[0]), listOf(shown[0], shown[3], shown[6]))
        assertEquals(10, shown.count { it is Own })
        assertEquals((0 until 20).map { rotate(it, emptyList(), pool.themed, pool.general) }, shown.filter { it !is Own })
    }

    @Test
    fun `le theme est devine d'apres le nom`() {
        fun guess(name: String) = HabitTheme.guess(name)
        assertEquals(HabitTheme.PORN, guess("Masturbation et porno"))
        assertEquals(HabitTheme.TOBACCO, guess("La cigarette"))
        assertEquals(HabitTheme.DRUGS, guess("Fumer des joints"))
        assertEquals(HabitTheme.ALCOHOL, guess("Bière le week-end"))
        assertEquals(HabitTheme.GAMBLING, guess("Paris sportifs"))
        assertEquals(HabitTheme.SCREENS, guess("Les réseaux le soir"))
        assertEquals(HabitTheme.SCREENS, guess("Jeux vidéo"))
        assertEquals(HabitTheme.ANGER, guess("M'énerver"))
        assertEquals(HabitTheme.SPEECH, guess("Médisance"))
        assertEquals(HabitTheme.FOOD, guess("Le sucre"))
        assertEquals(HabitTheme.SLEEP, guess("Me coucher à 3 h"))
        listOf("Écrire tard mes messages", "Procrastiner", "Ronger mes ongles", "").forEach { assertEquals(it, HabitTheme.OTHER, guess(it)) }
        // Le choix fait à la main l'emporte.
        assertEquals(HabitTheme.FOOD, Habit(name = "Tabac", startedAt = 0, theme = "FOOD").habitTheme)
        assertEquals(HabitTheme.TOBACCO, Habit(name = "Tabac", startedAt = 0, theme = "INCONNU").habitTheme)
    }

    @Test
    fun `le verset du jour change chaque jour`() {
        val day = LocalDate.of(2026, 12, 30)
        assertNotEquals(verseOf(day), verseOf(day.plusDays(1)))
        assertEquals(daily.toSet(), (0L until daily.size).map { verseOf(day.plusDays(it)) }.toSet())
        verseOf(LocalDate.of(1960, 1, 1))
    }
}
