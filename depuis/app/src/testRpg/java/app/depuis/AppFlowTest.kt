package app.depuis

import android.os.Looper
import android.view.inputmethod.EditorInfo
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.centerLeft
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import app.depuis.data.Backup
import app.depuis.data.Store
import app.depuis.model.AppData
import app.depuis.model.Habit
import app.depuis.model.Hero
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
import org.robolectric.Shadows.shadowOf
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

    private fun start(data: AppData = AppData(), hero: Hero? = Hero(name = "Alix", seenLevel = 99)) {
        store.update { data.copy(hero = hero) }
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
    fun `creer son heros puis son premier ennemi`() {
        start(hero = null)
        compose.onNodeWithText("Commencer l'aventure").assertIsNotEnabled()
        field("Son nom").performScrollTo().performTextInput("Alix")
        compose.onNodeWithContentDescription("Bouclé").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Tenue : Prune").performScrollTo().performClick()
        tap("Commencer l'aventure")
        assertEquals(Hero(name = "Alix", skin = 1, hair = 2, outfit = 3), store.data.value.hero)

        tap("Choisir mon ennemi")
        compose.onNodeWithText("Enregistrer").performScrollTo().assertIsNotEnabled()
        field("Qu'est-ce que tu arrêtes ?").performScrollTo().performTextInput("Tabac")
        compose.onNodeWithContentDescription("Dragon").performScrollTo().performClick()
        compose.onNodeWithText("Enregistrer").performScrollTo().performClick()
        assertEquals("dragon", habits.single().foe)
        compose.onNodeWithText("Vie 5 / 5").assertIsDisplayed()
    }

    @Test
    fun `une envie vaincue rapporte de l'XP et blesse l'ennemi`() {
        // Trois jours tout juste : le jour en cours n'est compté qu'à minuit.
        start(AppData(habits = listOf(smoking(3))))
        compose.onNodeWithText("Vie 3 / 5").assertIsDisplayed()
        tap("J'ai une envie")
        compose.onNodeWithText("Alors je : marche dehors").assertExists()
        tap("C'est passé")
        assertEquals(1, habits.single().urgeLog.size)
        compose.onNodeWithText("Envie vaincue ! +15 XP").assertIsDisplayed()
        compose.onNodeWithText("Vie 2 / 5").assertIsDisplayed()
    }

    @Test
    fun `noter un ecart depuis l'envie, puis annuler`() {
        start(AppData(habits = listOf(smoking())))
        tap("J'ai une envie")
        tap("J'ai craqué")
        compose.onNodeWithText("Le compteur repart, mais 40 jours sans restent acquis.").assertIsDisplayed()
        compose.onNodeWithText("Ton héros garde son équipement", substring = true).assertIsDisplayed()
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
    fun `restaurer une sauvegarde de la version simple garde le heros`() {
        val hero = Hero(name = "Alix", outfit = 2, seenLevel = 99)
        store.update { AppData(habits = listOf(smoking(3)), hero = hero) }
        val vm = AppViewModel(store)
        compose.setContent { DepuisApp(vm) }
        val saved = Backup.encrypt(AppData(habits = listOf(smoking(90).copy(name = "Sucre"))), "mot de passe")
        vm.import("mot de passe") { saved.inputStream() }
        // Le déchiffrement se termine hors du fil principal : il faut laisser celui-ci recevoir le résultat.
        compose.waitUntil(20_000) {
            shadowOf(Looper.getMainLooper()).idle()
            !vm.busy
        }
        compose.onNodeWithText("Données restaurées").assertIsDisplayed()
        compose.onNodeWithText("Sucre").assertIsDisplayed()
        assertEquals(hero, store.data.value.hero)
        tap("Annuler")
        compose.onNodeWithText("Tabac").assertIsDisplayed()
    }

    @Test
    fun `le niveau gagne est annonce une seule fois`() {
        start(AppData(habits = listOf(smoking(15))), Hero(name = "Alix"))
        // 14 jours gagnés, 140 XP : niveau 3, avec le bâton et le bouclier.
        compose.onNodeWithText("Niveau 3 !").assertIsDisplayed()
        compose.onNodeWithText("Nouvel équipement : Bâton de marche, Bouclier de bois.").assertIsDisplayed()
        tap("Continuer")
        compose.onNodeWithText("Niveau 3 !").assertDoesNotExist()
        assertEquals(3, store.data.value.hero?.seenLevel)
        tap("Héros")
        compose.onNodeWithText("Bâton de marche").performScrollTo().performClick()
        assertEquals(setOf("STAFF"), store.data.value.hero?.stored)
        compose.onNodeWithText("Dans le sac").assertExists()
    }

    @Test
    fun `une quete accomplie rapporte de l'XP, trois fois par jour`() {
        val day = LocalDate.now().toEpochDay()
        start(AppData(tasks = List(4) { Task(title = "quête $it", plannedDay = day) }))
        tap("Quêtes")
        repeat(3) { compose.onNodeWithContentDescription("Fait : quête $it").performClick() }
        compose.onNodeWithText("Quête accomplie ! +10 XP").assertIsDisplayed()
        compose.onNodeWithContentDescription("Fait : quête 3").performClick()
        compose.onNodeWithText("Quête accomplie !").assertIsDisplayed()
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
    fun `supprimer un ennemi, puis annuler`() {
        start(AppData(habits = listOf(smoking())))
        tap("Tabac")
        tap("Modifier")
        compose.onNodeWithText("Supprimer cet ennemi").performScrollTo().performClick()
        tap("Supprimer")
        compose.onNodeWithText("Choisir mon ennemi").assertIsDisplayed()
        tap("Annuler")
        compose.onNodeWithText("Tabac").assertIsDisplayed()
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
        compose.onNodeWithText("Choisir mon ennemi").assertIsDisplayed()
    }

    @Test
    fun `le clavier recoit la consigne de ne rien apprendre`() {
        start(AppData(tasks = listOf(Task(title = "Courses"))))
        tap("Choisir mon ennemi")
        val name = field("Qu'est-ce que tu arrêtes ?")
        name.performClick()
        assertDiscreet(name)
        compose.onNodeWithContentDescription("Fermer").performClick()

        // Une boîte de dialogue a sa propre fenêtre : la consigne doit y arriver aussi.
        tap("Quêtes")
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
