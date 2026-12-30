package app.depuis

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onRoot
import app.depuis.data.Store
import app.depuis.model.AppData
import app.depuis.model.Habit
import app.depuis.model.Hero
import app.depuis.model.Lapse
import app.depuis.model.Task
import app.depuis.ui.DepuisApp
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.Dispatchers
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * Images de chaque écran, pour les regarder : `./gradlew testRpgDebugUnitTest -Pcaptures`.
 * Elles arrivent dans app/build/captures-rpg.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "fr-w411dp-h891dp-xhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val folder = TemporaryFolder()

    @Before
    fun onDemandOnly() = assumeTrue(System.getProperty("captures") == "true")

    private val now = System.currentTimeMillis()
    private fun ago(days: Double) = now - (days * 86_400_000).toLong()
    private val today = LocalDate.now().toEpochDay()

    private val tobacco = Habit(
        id = "tabac",
        name = "Tabac",
        foe = "dragon",
        startedAt = ago(96.0),
        why = "Courir sans être essoufflé, et ne plus sentir la cendre.",
        trigger = "je sors de table",
        replacement = "bois un verre d'eau et marche cinq minutes",
        lapses = listOf(Lapse(ago(84.2), "Soirée chez des amis")),
        urgesPassed = 23,
        urgeLog = listOf(0.1, 1.2, 1.3, 2.0, 4.0, 5.1, 5.2, 5.3, 8.0, 9.0, 13.0, 14.0, 14.1, 19.0, 22.0, 25.0, 25.1, 25.2, 27.0, 28.0).map(::ago),
        timeMinutes = 90,
    )
    private val sample = AppData(
        habits = listOf(tobacco, Habit(name = "Réseaux sociaux au lit", startedAt = ago(12.22), lapses = listOf(Lapse(ago(5.0))), timeMinutes = 45, foe = "oeil")),
        hero = Hero(name = "Alix", hair = 1, hairColor = 3, outfit = 2, seenLevel = 14),
        tasks = listOf(
            Task(title = "Envoyer la facture", whenWhere = "après le café, au bureau", plannedDay = today),
            Task(title = "Appeler le dentiste", plannedDay = today, doneAt = now),
            Task(title = "Réserver le train", plannedDay = today - 1),
            Task(title = "Trier les photos de l'été et choisir celles à imprimer pour l'album"),
            Task(title = "Vider la cave", doneAt = ago(3.0)),
        ),
        doneLog = listOf(1.0, 1.1, 2.0, 3.0, 3.1, 3.2, 6.0, 7.0, 7.1, 9.0, 12.0, 15.0, 15.1, 20.0, 21.0, 26.0).map(::ago),
    )

    private fun shoot(name: String, data: AppData = sample, prepare: AppViewModel.() -> Unit = {}) {
        val store = Store(File(folder.root, "depuis.json"), Dispatchers.Unconfined)
        store.update { data }
        val vm = AppViewModel(store).apply(prepare)
        compose.setContent { DepuisApp(vm) }
        compose.onRoot().captureRoboImage("build/captures-rpg/$name.png")
    }

    @Test fun combats() = shoot("combats")
    @Test fun vide() = shoot("vide", AppData(hero = Hero(name = "Alix")))
    @Test fun creation() = shoot("creation", AppData())
    @Test fun detail() = shoot("detail") { open(Screen.HabitDetail("tabac")) }
    @Test fun envie() = shoot("envie") { open(Screen.Urge("tabac")) }
    @Test fun ecart() = shoot("ecart") { open(Screen.LogLapse("tabac")) }
    @Test fun nouveau() = shoot("nouveau") { open(Screen.HabitEdit(null)) }
    @Test fun quetes() = shoot("quetes") { tab = Tab.TASKS }
    @Test fun heros() = shoot("heros") { tab = Tab.HERO }
    @Test fun bilan() = shoot("bilan") { tab = Tab.STATS }
    @Test fun apropos() = shoot("apropos") { open(Screen.About) }

    @Test
    fun niveau() {
        val store = Store(File(folder.root, "depuis.json"), Dispatchers.Unconfined)
        store.update { sample.copy(hero = sample.hero!!.copy(seenLevel = 1)) }
        compose.setContent { DepuisApp(AppViewModel(store)) }
        compose.onNode(isDialog()).captureRoboImage("build/captures-rpg/niveau.png")
    }

    @Test
    fun grandTexte() {
        RuntimeEnvironment.setFontScale(1.6f)
        RuntimeEnvironment.setQualifiers("+w360dp-h640dp")
        shoot("grand-texte")
    }

    @Test
    fun grandTexteEnvie() {
        RuntimeEnvironment.setFontScale(1.6f)
        RuntimeEnvironment.setQualifiers("+w360dp-h640dp")
        shoot("grand-texte-envie") { open(Screen.Urge("tabac")) }
    }

    @Test
    fun herosEntier() {
        RuntimeEnvironment.setQualifiers("+h2300dp")
        shoot("heros-entier") { tab = Tab.HERO }
    }

    @Test
    fun bilanEntier() {
        RuntimeEnvironment.setQualifiers("+h2300dp")
        shoot("bilan-entier") { tab = Tab.STATS }
    }
}
