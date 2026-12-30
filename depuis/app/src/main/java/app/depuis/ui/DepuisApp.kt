package app.depuis.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.depuis.AppViewModel
import app.depuis.R
import app.depuis.Screen
import app.depuis.Tab
import app.depuis.data.Store
import app.depuis.model.AppData
import app.depuis.model.taskBoard
import app.depuis.model.toLocalDate
import kotlinx.coroutines.flow.collectLatest
import java.time.ZoneId

@Composable
fun DepuisApp(vm: AppViewModel) {
    val data by vm.data.collectAsState()
    val now by rememberNow()
    val snackbars = remember { SnackbarHostState() }

    LaunchedEffect(vm) {
        // Un nouveau message remplace le précédent au lieu d'attendre son tour.
        vm.notices.collectLatest { notice ->
            val result = snackbars.showSnackbar(notice.text, notice.action, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) notice.onAction()
        }
    }

    DepuisTheme {
        CompositionLocalProvider(LocalSnackbars provides snackbars) {
            DiscreetKeyboard {
                BackHandler(enabled = vm.screens.size > 1) { vm.back() }
                CurrentScreen(vm, data, now)
                ProblemDialog(vm)
            }
        }
    }
}

@Composable
private fun CurrentScreen(vm: AppViewModel, data: AppData, now: Long) {
    fun habit(id: String?) = data.habits.find { it.id == id }

    when (val screen = vm.screens.last()) {
        Screen.Home -> Home(vm, data, now)
        Screen.About -> AboutScreen(vm)
        is Screen.HabitEdit -> HabitEditScreen(habit(screen.id), vm)
        is Screen.HabitDetail -> habit(screen.id)?.let { HabitDetailScreen(it, now, vm) }
        is Screen.Urge -> habit(screen.id)?.let { UrgeScreen(it, vm) }
        is Screen.LogLapse -> habit(screen.id)?.let { LapseScreen(it, vm) }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun Home(vm: AppViewModel, data: AppData, now: Long) {
    val today = now.toLocalDate(ZoneId.systemDefault())
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (vm.tab == Tab.HABITS) "Depuis" else formatWeekday(today)) },
                actions = {
                    IconButton(onClick = { vm.open(Screen.About) }) {
                        Icon(painterResource(R.drawable.ic_info), "Sauvegarde, sécurité et études")
                    }
                },
            )
        },
        bottomBar = {
            Column(Modifier.imePadding()) {
                if (vm.tab == Tab.TASKS) AddTaskField { vm.addTask(it, today) }
                if (!WindowInsets.isImeVisible) {
                    NavigationBar {
                        TabItem(vm, Tab.HABITS, "Habitudes", R.drawable.ic_time)
                        TabItem(vm, Tab.TASKS, "Tâches", R.drawable.ic_tasks)
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(LocalSnackbars.current) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 600.dp)) {
                when (vm.tab) {
                    Tab.HABITS -> HabitsScreen(data.habits, now, vm::open)
                    Tab.TASKS -> TasksScreen(taskBoard(data.tasks, today), today, vm)
                }
            }
        }
    }
}

@Composable
private fun RowScope.TabItem(vm: AppViewModel, tab: Tab, label: String, icon: Int) {
    NavigationBarItem(
        selected = vm.tab == tab,
        onClick = { vm.tab = tab },
        icon = { Icon(painterResource(icon), contentDescription = null) },
        label = { Text(label) },
    )
}

@Composable
private fun ProblemDialog(vm: AppViewModel) {
    val problem by vm.problem.collectAsState()
    val (title, text) = when (problem) {
        null -> return
        Store.Problem.UNREADABLE -> "Données illisibles" to
            "Le fichier de l'app est abîmé. Il a été mis de côté et l'app repart à vide. " +
            "Si tu as une sauvegarde, tu peux la restaurer depuis l'icône d'information."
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
