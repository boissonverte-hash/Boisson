package app.depuis

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.depuis.data.Store
import app.depuis.ui.ALWAYS_DARK
import app.depuis.ui.DepuisApp
import java.io.File

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels {
        val file = File(applicationContext.filesDir, "depuis.json")
        viewModelFactory { initializer { AppViewModel(Store(file)) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (ALWAYS_DARK) {
            // Icônes système claires, même si le téléphone est en thème clair.
            val dark = SystemBarStyle.dark(Color.TRANSPARENT)
            enableEdgeToEdge(dark, dark)
        } else {
            enableEdgeToEdge()
        }
        // Sans voile blanc derrière les boutons système : la barre du bas va jusqu'au bord.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        // Pas d'aperçu du contenu dans la liste des apps récentes.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(false)
        // Rien n'est proposé aux services de saisie automatique.
        window.decorView.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        setContent { DepuisApp(viewModel) }
    }
}
