package app.depuis.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.depuis.AppViewModel
import app.depuis.data.Store

@Composable
fun ProblemDialog(vm: AppViewModel) {
    val problem by vm.problem.collectAsState()
    val (title, text) = when (problem) {
        null -> return
        Store.Problem.UNREADABLE -> "Données illisibles" to
            "Le fichier de l'app est abîmé. Il a été mis de côté et l'app repart à vide. " +
            "Si tu as une sauvegarde, tu peux la restaurer depuis la page de sauvegarde."
        Store.Problem.NOT_SAVED -> "Modification non enregistrée" to
            "Le téléphone a refusé l'écriture. Libère de l'espace, puis refais ta dernière modification."
    }
    AlertDialog(
        onDismissRequest = vm::problemSeen,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = vm::problemSeen) { Text("Compris") } },
    )
}
