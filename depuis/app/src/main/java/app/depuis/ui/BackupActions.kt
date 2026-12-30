package app.depuis.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.depuis.AppViewModel
import app.depuis.data.Backup
import java.time.LocalDate

/** Actions de sauvegarde. Chaque version de l'app dessine ses propres boutons. */
class BackupActions(val export: () -> Unit, val restore: () -> Unit)

@Composable
fun rememberBackupActions(vm: AppViewModel): BackupActions {
    val resolver = LocalContext.current.contentResolver
    var askExport by remember { mutableStateOf(false) }
    var askImport by remember { mutableStateOf<Uri?>(null) }

    val exporter = rememberLauncherForActivityResult(CreateDocument("application/octet-stream")) { uri ->
        if (uri == null) vm.exportPassword = null else vm.export { resolver.openOutputStream(uri, "wt") }
    }
    val importer = rememberLauncherForActivityResult(OpenDocument()) { uri -> askImport = uri }

    if (askExport) {
        PasswordDialog(
            title = "Choisis un mot de passe",
            text = "${Backup.MIN_PASSWORD} caractères au moins. Note-le quelque part : sans lui, " +
                "personne ne pourra ouvrir le fichier, toi compris.",
            confirm = "Continuer",
            creating = true,
            onDismiss = { askExport = false },
            onPassword = {
                askExport = false
                vm.exportPassword = it
                exporter.launch("depuis-${LocalDate.now()}.depuis")
            },
        )
    }
    askImport?.let { uri ->
        PasswordDialog(
            title = "Restaurer la sauvegarde",
            text = "Son contenu remplacera ce qui est dans l'app.",
            confirm = "Remplacer",
            creating = false,
            onDismiss = { askImport = null },
            onPassword = {
                askImport = null
                vm.import(it) { resolver.openInputStream(uri) }
            },
        )
    }

    return remember { BackupActions(export = { askExport = true }, restore = { importer.launch(arrayOf("*/*")) }) }
}

@Composable
private fun PasswordDialog(
    title: String,
    text: String,
    confirm: String,
    creating: Boolean,
    onDismiss: () -> Unit,
    onPassword: (String) -> Unit,
) {
    // remember, et non rememberTextFieldState : celui-ci écrirait le mot de passe dans l'état sauvegardé.
    val first = remember { TextFieldState() }
    val second = remember { TextFieldState() }
    val password = first.text.toString()
    val repeated = second.text.toString()
    val mismatch = creating && repeated.isNotEmpty() && repeated != password
    val valid = if (creating) password.length >= Backup.MIN_PASSWORD && repeated == password else password.isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text)
                PasswordField(first, "Mot de passe")
                if (creating) {
                    PasswordField(
                        second,
                        "Encore une fois",
                        error = if (mismatch) "Les deux mots de passe diffèrent" else null,
                    )
                }
            }
        },
        confirmButton = { TextButton(enabled = valid, onClick = { onPassword(password) }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun PasswordField(state: TextFieldState, label: String, error: String? = null) {
    OutlinedSecureTextField(
        state = state,
        label = { Text(label) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
    )
}
