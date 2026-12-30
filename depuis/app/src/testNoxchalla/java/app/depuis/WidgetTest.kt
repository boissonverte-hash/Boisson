package app.depuis

import android.content.Intent
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.depuis.data.Store
import app.depuis.model.AppData
import app.depuis.model.Habit
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-w411dp-h891dp-xhdpi")
class WidgetTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()

    private fun save(vararg names: String) = Store(File(context.filesDir, "depuis.json"), Dispatchers.Unconfined)
        .update { AppData(habits = names.map { Habit(name = it, startedAt = 1_700_000_000_000) }) }

    private fun fromWidget() = ActivityScenario.launch<MainActivity>(
        Intent(context, MainActivity::class.java).setAction(VerseWidget.ACTION_URGE),
    )

    @Test
    fun `le widget montre le verset et rien de personnel`() {
        save("Tabac")
        val view = VerseWidget.views(context, LocalDateTime.of(2026, 12, 30, 18, 0)).apply(context, FrameLayout(context))
        val texts = listOf(R.id.verse, R.id.source, R.id.urge).map { view.findViewById<TextView>(it).text.toString() }
        assertTrue(texts[1], texts[1].startsWith("Coran "))
        assertEquals("Tenir", texts[2])
        assertTrue(texts.none { "Tabac" in it })
        view.findViewById<TextView>(R.id.urge).performClick()
        val intent = shadowOf(context).nextStartedActivity
        assertEquals(VerseWidget.ACTION_URGE, intent.action)
        assertEquals(MainActivity::class.java.name, intent.component?.className)
    }

    @Test
    fun `le bouton du widget mene droit aux verrous, une seule fois`() {
        save("Tabac")
        fromWidget().use { scenario ->
            compose.onNodeWithContentDescription("Verrou 1 sur 3").assertExists()
            compose.onNodeWithContentDescription("Fermer").performClick()
            compose.onNodeWithText("J'ai une envie").assertExists()
            scenario.recreate()
            compose.onNodeWithText("J'ai une envie").assertExists()
        }
    }

    @Test
    fun `avec plusieurs suivis, il demande lequel`() {
        save("Tabac", "Colère")
        fromWidget().use {
            compose.onNodeWithText("Colère").performClick()
            compose.onNodeWithContentDescription("Verrou 1 sur 3").assertExists()
        }
    }
}
