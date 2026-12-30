package app.depuis

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import app.depuis.ui.DepuisTheme
import app.depuis.ui.LocalSnackbars
import app.depuis.ui.Page
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-w411dp-h891dp-xhdpi")
class MessageTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `un message reste visible au-dessus du clavier`() {
        val keyboard = 300
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, keyboard * 2)) // xhdpi : 2 px par dp
            .build()
        val snackbars = SnackbarHostState()
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(insets)) {
                DepuisTheme {
                    CompositionLocalProvider(LocalSnackbars provides snackbars) {
                        Page("Titre", onBack = {}) { Text("Contenu") }
                    }
                }
                LaunchedEffect(Unit) { snackbars.showSnackbar("Mot de passe incorrect") }
            }
        }
        val message = compose.onNodeWithText("Mot de passe incorrect").getBoundsInRoot()
        val top = 891.dp - keyboard.dp // haut du clavier, voir qualifiers
        assertTrue("$message", message.bottom <= top)
        assertTrue("$message", message.bottom >= top - 60.dp)
    }
}
