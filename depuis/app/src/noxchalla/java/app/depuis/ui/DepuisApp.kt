package app.depuis.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.depuis.AllTexts
import app.depuis.AppViewModel
import app.depuis.PickUrge
import app.depuis.Push
import app.depuis.R
import app.depuis.Screen
import app.depuis.Tab
import app.depuis.VerseWidget
import app.depuis.creed.mercy
import app.depuis.model.AppData
import app.depuis.model.Creed
import app.depuis.model.taskBoard
import app.depuis.model.toLocalDate
import kotlinx.coroutines.flow.collectLatest
import java.time.ZoneId

@Composable
fun DepuisApp(vm: AppViewModel) {
    val data by vm.data.collectAsState()
    val now = rememberNow(data)
    val snackbars = remember { SnackbarHostState() }

    LaunchedEffect(vm) {
        // Un nouveau message remplace le précédent au lieu d'attendre son tour.
        vm.notices.collectLatest { notice ->
            val result = snackbars.showSnackbar(notice.text, notice.action, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) notice.onAction()
        }
    }
    UrgeFromWidget(vm, data)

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

/** « Tenir » touché sur l'écran d'accueil du téléphone : droit aux verrous. */
@Composable
private fun UrgeFromWidget(vm: AppViewModel, data: AppData) {
    val intent = LocalActivity.current?.intent ?: return
    var seen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // Une seule fois : ni après une rotation, ni en revenant par la liste des apps récentes.
        val old = seen || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        seen = true
        if (old || intent.action != VerseWidget.ACTION_URGE) return@LaunchedEffect
        if (data.habits.isNotEmpty()) vm.openUrge(data)
    }
}

/** Droit aux verrous. Avec plusieurs suivis, il faut d'abord dire lequel. */
private fun AppViewModel.openUrge(data: AppData) =
    open(data.habits.singleOrNull()?.let { Screen.Urge(it.id) } ?: PickUrge)

@Composable
private fun CurrentScreen(vm: AppViewModel, data: AppData, now: Long) {
    fun habit(id: String?) = data.habits.find { it.id == id }
    val creed = data.creed ?: Creed()

    when (val screen = vm.screens.last()) {
        Screen.Home -> Home(vm, data, creed, now)
        Screen.About -> AboutScreen(vm)
        AllTexts -> AllTextsScreen(data.habits, vm)
        PickUrge -> PickUrgeScreen(data.habits, vm)
        is Push -> data.tasks.find { it.id == screen.id }?.let { PushScreen(it, creed, vm) }
        is Screen.HabitEdit -> HabitEditScreen(habit(screen.id), vm, themePicker = { name, theme, onPick ->
            ThemePicker(name, theme, onPick)
        })
        is Screen.HabitDetail -> habit(screen.id)?.let { HabitDetailScreen(it, now, vm) { DetailHeader(it, now) } }
        is Screen.Urge -> habit(screen.id)?.let { UrgeScreen(it, creed, vm) }
        is Screen.LogLapse -> habit(screen.id)?.let { habit ->
            LapseScreen(habit, vm) { Mercy(habit.lapses.size) }
        }
    }
}

/** Après un écart, aucun reproche : un verset sur la miséricorde, et de quoi repartir. */
@Composable
private fun Mercy(count: Int) {
    val message = mercy[count % mercy.size]
    Column(Modifier.padding(top = 20.dp)) {
        ScriptureText(rememberScriptures()[message.text], big = false)
        Text(message.act, Modifier.padding(top = 12.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun Home(vm: AppViewModel, data: AppData, creed: Creed, now: Long) {
    val today = now.toLocalDate(ZoneId.systemDefault())
    Scaffold(
        topBar = {
            // L'onglet des habitudes a son paysage à la place, jusque sous l'heure.
            if (vm.tab != Tab.HABITS) {
                TopAppBar(
                    title = {
                        Text(
                            when (vm.tab) {
                                Tab.TASKS -> formatWeekday(today)
                                Tab.LOCKS -> "Les verrous"
                                else -> "Bilan"
                            },
                        )
                    },
                    actions = {
                        IconButton(onClick = { vm.open(Screen.About) }) {
                            Icon(painterResource(R.drawable.ic_info), "Sauvegarde, sécurité et études")
                        }
                    },
                )
            }
        },
        bottomBar = {
            Column(Modifier.imePadding()) {
                if (vm.tab == Tab.TASKS) AddTaskField { vm.addTask(it, today) }
                // Toujours à la même place, sans avoir à chercher au mauvais moment.
                if (vm.tab == Tab.HABITS && data.habits.isNotEmpty()) {
                    Surface {
                        PrimaryButton(
                            "J'ai une envie",
                            { vm.openUrge(data) },
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                }
                if (!WindowInsets.isImeVisible) {
                    NavigationBar {
                        TabItem(vm, Tab.HABITS, "Habitudes", R.drawable.ic_time)
                        TabItem(vm, Tab.TASKS, "Tâches", R.drawable.ic_tasks)
                        TabItem(vm, Tab.LOCKS, "Verrous", R.drawable.ic_lock_closed)
                        TabItem(vm, Tab.STATS, "Bilan", R.drawable.ic_stats)
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(LocalSnackbars.current) },
    ) { padding ->
        val inner = if (vm.tab == Tab.HABITS) PaddingValues(bottom = padding.calculateBottomPadding()) else padding
        Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 600.dp)) {
                when (vm.tab) {
                    Tab.HABITS -> HabitsScreen(data.habits, now, vm::open)
                    Tab.TASKS -> TasksScreen(taskBoard(data.tasks, today), today, vm) { task ->
                        TextButton(onClick = { vm.open(Push(task.id)) }) { Text("M'y mettre") }
                    }
                    Tab.LOCKS -> LocksScreen(creed, vm)
                    Tab.STATS -> StatsScreen(data, now, vm)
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
