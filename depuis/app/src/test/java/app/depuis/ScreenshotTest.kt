package app.depuis

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import app.depuis.data.Store
import app.depuis.model.AppData
import app.depuis.model.Habit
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
 * Images de chaque écran, pour les regarder : `./gradlew testDebugUnitTest -Pcaptures`.
 * Elles arrivent dans app/build/captures.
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
        startedAt = ago(96.0),
        why = "Courir sans être essoufflé, et ne plus sentir la cendre.",
        trigger = "je sors de table",
        replacement = "bois un verre d'eau et marche cinq minutes",
        lapses = listOf(Lapse(ago(84.2), "Soirée chez des amis")),
        urgesPassed = 23,
    )
    private val sample = AppData(
        habits = listOf(tobacco, Habit(name = "Réseaux sociaux au lit", startedAt = ago(0.22))),
        tasks = listOf(
            Task(title = "Envoyer la facture", whenWhere = "après le café, au bureau", plannedDay = today),
            Task(title = "Appeler le dentiste", plannedDay = today, doneAt = now),
            Task(title = "Réserver le train", plannedDay = today - 1),
            Task(title = "Trier les photos de l'été et choisir celles à imprimer pour l'album"),
            Task(title = "Vider la cave", doneAt = ago(3.0)),
        ),
    )

    private fun shoot(name: String, data: AppData = sample, prepare: AppViewModel.() -> Unit = {}) {
        val store = Store(File(folder.root, "depuis.json"), Dispatchers.Unconfined)
        store.update { data }
        val vm = AppViewModel(store).apply(prepare)
        compose.setContent { DepuisApp(vm) }
        compose.onRoot().captureRoboImage("build/captures/$name.png")
    }

    @Test fun habitudes() = shoot("habitudes")
    @Test fun vide() = shoot("vide", AppData())
    @Test fun detail() = shoot("detail") { open(Screen.HabitDetail("tabac")) }
    @Test fun envie() = shoot("envie") { open(Screen.Urge("tabac")) }
    @Test fun ecart() = shoot("ecart") { open(Screen.LogLapse("tabac")) }
    @Test fun nouveau() = shoot("nouveau") { open(Screen.HabitEdit(null)) }
    @Test fun taches() = shoot("taches") { tab = Tab.TASKS }
    @Test fun apropos() = shoot("apropos") { open(Screen.About) }

    @Test
    fun sombre() {
        RuntimeEnvironment.setQualifiers("+night")
        shoot("sombre")
    }

    @Test
    fun grandTexte() {
        RuntimeEnvironment.setFontScale(1.6f)
        RuntimeEnvironment.setQualifiers("+w360dp-h640dp")
        shoot("grand-texte") { open(Screen.Urge("tabac")) }
    }

    @Test
    fun tachesSombre() {
        RuntimeEnvironment.setQualifiers("+night")
        shoot("taches-sombre") { tab = Tab.TASKS }
    }
}
