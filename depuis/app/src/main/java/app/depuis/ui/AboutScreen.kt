package app.depuis.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import app.depuis.AppViewModel
import app.depuis.data.Backup
import java.time.LocalDate

@Composable
fun AboutScreen(vm: AppViewModel) {
    Page(title = "À propos", onBack = vm::back) {
        BackupSection(vm)

        Spacer(Modifier.height(32.dp))
        SectionTitle("Tes données")
        Paragraph(
            "Tout reste dans ce téléphone. L'app ne demande aucune permission : sans celle d'Internet, " +
                "Android lui interdit toute connexion.",
        )
        Paragraph(
            "Rien n'est copié dans la sauvegarde Google. Si tu désinstalles l'app ou changes de " +
                "téléphone sans avoir exporté, tout est perdu.",
        )

        Spacer(Modifier.height(32.dp))
        SectionTitle("Les études derrière l'app")
        Paragraph(
            "Ces travaux ont guidé les choix de conception. L'app elle-même n'a été testée dans aucune étude, " +
                "et elle ne remplace pas un suivi médical.",
        )
        studies.forEach { StudyBlock(it) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Paragraph(text: String) {
    Text(text, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun StudyBlock(study: Study) {
    Column(Modifier.padding(top = 20.dp)) {
        Text(study.choice, style = MaterialTheme.typography.titleMedium)
        Text(study.finding, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium)
        Text(
            study.source,
            Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            fontStyle = FontStyle.Italic,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BackupSection(vm: AppViewModel) {
    val resolver = LocalContext.current.contentResolver
    var askExport by remember { mutableStateOf(false) }
    var askImport by remember { mutableStateOf<android.net.Uri?>(null) }

    val exporter = rememberLauncherForActivityResult(CreateDocument("application/octet-stream")) { uri ->
        if (uri == null) vm.exportPassword = null else vm.export { resolver.openOutputStream(uri, "wt") }
    }
    val importer = rememberLauncherForActivityResult(OpenDocument()) { uri -> askImport = uri }

    SectionTitle("Sauvegarde")
    Paragraph("Un fichier chiffré par un mot de passe, à ranger où tu veux.")
    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(enabled = !vm.busy, onClick = { askExport = true }) { Text("Exporter") }
        OutlinedButton(enabled = !vm.busy, onClick = { importer.launch(arrayOf("*/*")) }) { Text("Restaurer") }
    }
    if (vm.busy) {
        LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp))
        Note("Quelques secondes. Garde l'app ouverte.")
    }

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
