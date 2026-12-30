package app.depuis

import android.view.inputmethod.EditorInfo
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.centerLeft
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import app.depuis.data.Store
import app.depuis.model.AppData
import app.depuis.model.Habit
import app.depuis.model.Lapse
import app.depuis.model.Task
import app.depuis.ui.DepuisApp
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

private const val DAY = 86_400_000L

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-w411dp-h891dp-xhdpi")
class AppFlowTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val folder = TemporaryFolder()

    private val store by lazy { Store(File(folder.root, "depuis.json"), Dispatchers.Unconfined) }
    private val habits get() = store.data.value.habits
    private val tasks get() = store.data.value.tasks

    private fun start(data: AppData = AppData()) {
        store.update { data }
        compose.setContent { DepuisApp(AppViewModel(store)) }
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performClick()
    private fun field(label: String) = compose.onNode(hasText(label) and hasSetTextAction())

    private fun smoking(days: Long = 40, vararg lapses: Lapse) = Habit(
        name = "Tabac",
        startedAt = System.currentTimeMillis() - days * DAY,
        replacement = "marche dehors",
        lapses = lapses.toList(),
    )

    @Test
    fun `creer un suivi`() {
        start()
        tap("Commencer un suivi")
        compose.onNodeWithText("Enregistrer").performScrollTo().assertIsNotEnabled()
        field("Qu'est-ce que tu arrêtes ?").performScrollTo().performTextInput("Tabac")
        compose.onNodeWithText("Enregistrer").performScrollTo().performClick()
        compose.onNodeWithText("Tabac").assertIsDisplayed()
        assertEquals("Tabac", habits.single().name)
    }

    @Test
    fun `indiquer le temps que ca prenait remplit le tableau de bord`() {
        start(AppData(habits = listOf(smoking(84))))
        tap("Bilan")
        tap("Ajouter la durée : Tabac")
        field("Heures").performScrollTo().performTextInput("25")
        compose.onNodeWithText("Une journée n'a que 24 heures.").assertExists()
        compose.onNodeWithText("Enregistrer").performScrollTo().assertIsNotEnabled()
        field("Heures").performTextClearance()
        field("Heures").performTextInput("2")
        compose.onNodeWithText("Enregistrer").performScrollTo().performClick()

        assertEquals(120, habits.single().timeMinutes)
        compose.onNodeWithText("168\u00A0heures").assertIsDisplayed()
        compose.onNodeWithText("= 7\u00A0jours").assertIsDisplayed()
        // Les autres périodes et la lecture d'un point au doigt.
        tap("Tout")
        val chart = compose.onNodeWithContentDescription("Temps économisé", substring = true)
        chart.performScrollTo().performTouchInput { click(centerLeft) }
        compose.onNodeWithText("Jusqu'au", substring = true).assertExists()
    }

    @Test
    fun `une envie surmontee est comptee`() {
        start(AppData(habits = listOf(smoking())))
        tap("J'ai une envie")
        compose.onNodeWithText("Alors je : marche dehors").assertExists()
        tap("C'est passé")
        assertEquals(1, habits.single().urgesPassed)
        compose.onNodeWithText("Prochain palier", substring = true).assertIsDisplayed()
    }

    @Test
    fun `noter un ecart depuis l'envie, puis annuler`() {
        start(AppData(habits = listOf(smoking())))
        tap("J'ai une envie")
        tap("J'ai craqué")
        compose.onNodeWithText("Le compteur repart, mais 40 jours sans restent acquis.").assertIsDisplayed()
        field("La situation").performScrollTo().performTextInput("soirée")
        compose.onNodeWithText("Enregistrer et repartir").performScrollTo().performClick()

        assertEquals("soirée", habits.single().lapses.single().note)
        compose.onNodeWithText("40 sur 41").assertExists()
        tap("Annuler")
        compose.waitForIdle()
        assertTrue(habits.single().lapses.isEmpty())
        assertEquals("marche dehors", habits.single().replacement)
    }

    @Test
    fun `un ecart se voit tout de suite dans le temps economise`() {
        val midnight = LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        start(AppData(habits = listOf(Habit(name = "Tabac", startedAt = midnight, timeMinutes = 24 * 60))))
        compose.onNodeWithText("Temps économisé : 0 minute").assertDoesNotExist()
        tap("Tabac")
        tap("Noter un écart")
        compose.onNodeWithText("Enregistrer et repartir").performScrollTo().performClick()
        compose.onNodeWithText("0 minute").assertExists()
    }

    @Test
    fun `supprimer un suivi, puis annuler`() {
        start(AppData(habits = listOf(smoking())))
        tap("Tabac")
        tap("Modifier")
        compose.onNodeWithText("Supprimer ce suivi").performScrollTo().performClick()
        tap("Supprimer")
        compose.onNodeWithText("Commencer un suivi").assertIsDisplayed()
        tap("Annuler")
        compose.onNodeWithText("Tabac").assertIsDisplayed()
    }

    @Test
    fun `la quatrieme tache va dans plus tard, sauf avis contraire`() {
        start()
        tap("Tâches")
        repeat(4) {
            compose.onNode(hasSetTextAction()).performTextInput("tâche $it")
            compose.onNode(hasSetTextAction()).performImeAction()
        }
        val today = LocalDate.now().toEpochDay()
        assertEquals(listOf(today, today, today, null), tasks.map { it.plannedDay })
        // L'action du message, distincte du titre de section.
        compose.onAllNodesWithText("Aujourd'hui").assertCountEquals(2)[1].performClick()
        compose.waitForIdle()
        assertEquals(today, tasks.last().plannedDay)
    }

    @Test
    fun `cocher, modifier et supprimer une tache`() {
        start(AppData(tasks = listOf(Task(title = "Courses", plannedDay = LocalDate.now().toEpochDay()))))
        tap("Tâches")
        compose.onNodeWithContentDescription("Fait : Courses").performClick()
        assertTrue(tasks.single().doneAt != null)
        compose.onNodeWithText("1 sur 1").assertIsDisplayed()

        compose.onNodeWithContentDescription("Fait : Courses").performClick()
        tap("Courses")
        field("Quand et où ?").performTextInput("à midi")
        tap("Enregistrer")
        assertEquals("à midi", tasks.single().whenWhere)

        tap("Courses")
        tap("Supprimer")
        assertTrue(tasks.isEmpty())
    }

    @Test
    fun `la page a propos s'ouvre et se ferme`() {
        start()
        compose.onNodeWithContentDescription("Sauvegarde, sécurité et études").performClick()
        tap("Exporter")
        field("Mot de passe").performTextInput("court")
        field("Encore une fois").performTextInput("court")
        compose.onNodeWithText("Continuer").assertIsNotEnabled()
        tap("Annuler")
        compose.onNodeWithContentDescription("Retour").performClick()
        compose.onNodeWithText("Commencer un suivi").assertIsDisplayed()
    }

    @Test
    fun `le clavier recoit la consigne de ne rien apprendre`() {
        start(AppData(tasks = listOf(Task(title = "Courses"))))
        tap("Commencer un suivi")
        val name = field("Qu'est-ce que tu arrêtes ?")
        name.performClick()
        assertDiscreet(name)
        compose.onNodeWithContentDescription("Fermer").performClick()

        // Une boîte de dialogue a sa propre fenêtre : la consigne doit y arriver aussi.
        tap("Tâches")
        tap("Courses")
        val place = field("Quand et où ?")
        place.performClick()
        assertDiscreet(place)
    }

    private fun assertDiscreet(focused: SemanticsNodeInteraction) {
        val view = (focused.fetchSemanticsNode().root as ViewRootForTest).view
        // Robolectric ne donne pas le focus aux fenêtres de dialogue, contrairement à un téléphone.
        compose.runOnIdle {
            val window = view.rootView.parent
            window.javaClass.getMethod("windowFocusChanged", Boolean::class.java).invoke(window, true)
        }
        val info = EditorInfo()
        compose.runOnIdle { assertNotNull(view.onCreateInputConnection(info)) }
        assertTrue(info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0)
    }
}
