package app.depuis.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import app.depuis.AppViewModel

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
    val backup = rememberBackupActions(vm)
    SectionTitle("Sauvegarde")
    Paragraph("Un fichier chiffré par un mot de passe, à ranger où tu veux.")
    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryButton("Exporter", backup.export, enabled = !vm.busy)
        SecondaryButton("Restaurer", backup.restore, enabled = !vm.busy)
    }
    if (vm.busy) {
        LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp))
        Note("Quelques secondes. Garde l'app ouverte.")
    }
}
