package app.depuis

import android.widget.FrameLayout
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import app.depuis.creed.HabitTheme
import app.depuis.data.Store
import app.depuis.model.AppData
import app.depuis.model.Creed
import app.depuis.model.Habit
import app.depuis.model.Lapse
import app.depuis.model.OwnWord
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
import java.time.LocalDateTime

/** Images de chaque écran : `./gradlew testNoxchallaDebugUnitTest -Pcaptures`, dans app/build/captures-noxchalla. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "fr-w411dp-h891dp-xhdpi")
class ScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @get:Rule val folder = TemporaryFolder()

    @Before
    fun onDemandOnly() = assumeTrue(System.getProperty("captures") == "true")

    private val now = System.currentTimeMillis()
    private fun ago(days: Double) = now - (days * 86_400_000).toLong()
    private val today = LocalDate.now().toEpochDay()

    private val habit = Habit(
        id = "a",
        name = "Pornographie",
        startedAt = ago(41.0),
        why = "Pouvoir me regarder en face, et me marier l'esprit clair.",
        trigger = "je suis seul le soir, au lit",
        replacement = "pose le téléphone dans la cuisine et fais mes ablutions",
        lapses = listOf(Lapse(ago(23.3))),
        urgesPassed = 12,
        urgeLog = listOf(1.0, 3.0, 4.0, 8.0, 12.0, 15.0, 15.2).map(::ago),
        timeMinutes = 60,
    )
    private val sample = AppData(
        habits = listOf(habit, Habit(name = "Tabac", startedAt = ago(12.22), timeMinutes = 45)),
        tasks = listOf(
            Task(id = "t", title = "Réviser le code de la route", whenWhere = "après Asr, à la bibliothèque", plannedDay = today),
            Task(title = "Appeler mon oncle", plannedDay = today, doneAt = now),
            Task(title = "Ranger le garage"),
        ),
        creed = Creed(
            ancestors = listOf("Aslan", "Movsar", "Doukvakha"),
            own = listOf(OwnWord(lock = "HONOR", text = "Un homme se juge à ce qu'il fait seul.", source = "mon grand-père")),
        ),
    )

    private fun turn(key: String, count: Int) = sample.copy(creed = Creed(turns = mapOf(key to count)))

    private fun shoot(name: String, data: AppData = sample, held: Int = 0, closing: Boolean = true, prepare: AppViewModel.() -> Unit = {}) {
        val store = Store(File(folder.root, "depuis.json"), Dispatchers.Unconfined)
        store.update { data }
        val vm = AppViewModel(store).apply(prepare)
        compose.activity.runOnUiThread { compose.activity.setContent { DepuisApp(vm) } }
        repeat(held) {
            compose.onNodeWithContentDescription(if (closing) "Maintiens pour fermer ce verrou" else "Maintiens pour ouvrir ce verrou")
                .performSemanticsAction(SemanticsActions.OnClick)
            compose.mainClock.advanceTimeBy(1_000)
        }
        compose.onRoot().captureRoboImage("build/captures-noxchalla/$name.png")
    }

    private fun urge(name: String, count: Int, held: Int) =
        shoot(name, turn(HabitTheme.PORN.name, count), held) { open(Screen.Urge("a")) }

    @Test fun habitudes() = shoot("habitudes")
    @Test fun quelleEnvie() = shoot("quelle-envie") { open(PickUrge) }
    @Test fun vide() = shoot("vide", AppData())
    @Test fun envieFoi() = urge("envie-1-foi", 0, 0)
    @Test fun envieHonneur() = urge("envie-2-honneur", 0, 1)
    @Test fun envieScience() = urge("envie-3-science", 0, 2)
    @Test fun envieFin() = urge("envie-4-fin", 0, 3)
    @Test fun envieLongue() = urge("envie-long", 10, 0)
    @Test fun envieGenerale() = urge("envie-1944", 3, 1)
    @Test fun lignee() = shoot("lignee", held = 1) { open(Screen.Urge("a")) }
    @Test fun ecart() = shoot("ecart") { open(Screen.LogLapse("a")) }
    @Test fun nouveau() = shoot("nouveau") { open(Screen.HabitEdit("a")) }
    @Test fun detail() = shoot("detail") { open(Screen.HabitDetail("a")) }
    @Test fun taches() = shoot("taches") { tab = Tab.TASKS }
    @Test fun tacheFoi() = shoot("tache-1-foi", turn(TASK_TURNS, 0), closing = false) { open(Push("t")) }
    @Test fun tacheHonneur() = shoot("tache-2-honneur", turn(TASK_TURNS, 1), 1, closing = false) { open(Push("t")) }
    @Test fun tacheFin() = shoot("tache-4-debut", turn(TASK_TURNS, 0), 3, closing = false) { open(Push("t")) }
    @Test fun verrous() = shoot("verrous") { tab = Tab.LOCKS }
    @Test fun textes() = shoot("textes") { open(AllTexts) }
    @Test fun bilan() = shoot("bilan") { tab = Tab.STATS }
    @Test fun apropos() = shoot("apropos") { open(Screen.About) }

    @Test
    fun grandTexte() {
        RuntimeEnvironment.setFontScale(1.6f)
        RuntimeEnvironment.setQualifiers("+w360dp-h640dp")
        compose.activityRule.scenario.recreate()
        urge("grand-texte", 0, 1)
    }

    @Test
    fun petitEcran() {
        RuntimeEnvironment.setQualifiers("+w360dp-h640dp")
        compose.activityRule.scenario.recreate()
        shoot("petit-ecran")
    }

    @Test
    fun widget() {
        compose.activity.runOnUiThread {
            val frame = FrameLayout(compose.activity)
            compose.activity.setContentView(frame, FrameLayout.LayoutParams(720, 440))
            frame.addView(VerseWidget.views(compose.activity, LocalDateTime.of(2026, 12, 30, 18, 0)).apply(compose.activity, frame))
        }
        compose.waitForIdle()
        compose.activity.findViewById<android.view.View>(R.id.widget).captureRoboImage("build/captures-noxchalla/widget.png")
    }
}
