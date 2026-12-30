package app.depuis.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.depuis.AppViewModel
import app.depuis.HeroEdit
import app.depuis.Screen
import app.depuis.Tab
import app.depuis.game.Monster
import app.depuis.game.levelOf
import app.depuis.game.monster
import app.depuis.game.wornGear
import app.depuis.game.xp
import app.depuis.model.AppData
import app.depuis.model.Hero
import app.depuis.model.Slices
import app.depuis.model.taskBoard
import app.depuis.model.toLocalDate
import kotlinx.coroutines.flow.collectLatest
import java.time.ZoneId

@Composable
fun DepuisApp(vm: AppViewModel) {
    val data by vm.data.collectAsState()
    val now = rememberNow(data)
    val snackbars = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val sprites = remember { SpriteBook(resources) }

    LaunchedEffect(vm) {
        // Un nouveau message remplace le précédent au lieu d'attendre son tour.
        vm.notices.collectLatest { notice ->
            val result = snackbars.showSnackbar(notice.text, notice.action, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) notice.onAction()
        }
    }

    DepuisTheme {
        CompositionLocalProvider(LocalSnackbars provides snackbars, LocalSprites provides sprites) {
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
    val xp = remember(data, now) { data.xp(now, ZoneId.systemDefault()) }
    val level = levelOf(xp)
    val hero = data.hero ?: return HeroEditScreen(null, level, vm)
    fun habit(id: String?) = data.habits.find { it.id == id }

    when (val screen = vm.screens.last()) {
        Screen.Home -> {
            Home(vm, data, hero, xp, now)
            LevelUpDialog(hero, level, vm)
        }
        Screen.About -> AboutScreen(vm)
        HeroEdit -> HeroEditScreen(hero, level, vm)
        is Screen.HabitEdit -> HabitEditScreen(habit(screen.id), vm) { foe, onPick ->
            val suggested = habit(screen.id)?.monster ?: Monster.entries[data.habits.size % Monster.entries.size]
            FoePicker(foe, suggested, onPick)
        }
        is Screen.HabitDetail -> habit(screen.id)?.let { HabitDetailScreen(it, now, vm) { DetailHeader(it, now) } }
        is Screen.Urge -> habit(screen.id)?.let { UrgeScreen(it, hero, level, vm) }
        is Screen.LogLapse -> habit(screen.id)?.let { LapseScreen(it, vm) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Home(vm: AppViewModel, data: AppData, hero: Hero, xp: Int, now: Long) {
    val zone = ZoneId.systemDefault()
    val today = now.toLocalDate(zone)
    Scaffold(
        topBar = { Status(hero, xp, onInfo = { vm.open(Screen.About) }) },
        bottomBar = {
            Column(Modifier.imePadding()) {
                if (vm.tab == Tab.TASKS) AddTaskField { vm.addTask(it, today) }
                if (!WindowInsets.isImeVisible) {
                    Row(Modifier.fillMaxWidth().background(Panel).navigationBarsPadding().selectableGroup()) {
                        TabItem(vm, Tab.HABITS, "Combats", "i_epee")
                        TabItem(vm, Tab.TASKS, "Quêtes", "i_parchemin")
                        TabItem(vm, Tab.HERO, "Héros", "i_heaume")
                        TabItem(vm, Tab.STATS, "Bilan", "i_courbe")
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
                    Tab.HERO -> HeroScreen(data, hero, xp, now, vm)
                    Tab.STATS -> StatsScreen(data, now, vm) { XpChart(data, it, zone) }
                }
            }
        }
    }
}

/** Toujours en haut de l'écran : portrait, nom, niveau et XP. */
@Composable
private fun Status(hero: Hero, xp: Int, onInfo: () -> Unit) {
    val sprites = LocalSprites.current
    val level = levelOf(xp)
    val image = remember(hero, level) { sprites.hero(hero, hero.wornGear(level)) }
    Row(
        Modifier.fillMaxWidth().background(Panel).statusBarsPadding().padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(52.dp).gameWindow(fill = Color(0xFF7DB4D8)).padding(3.dp).clipToBounds(),
            contentAlignment = Alignment.TopCenter,
        ) { PixelImage(image, 2.dp) }
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    hero.name,
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("Niveau $level", style = MaterialTheme.typography.titleMedium, color = Gold)
            }
            XpGauge(xp)
        }
        IconButton(onClick = onInfo, Modifier.semantics { contentDescription = "Sauvegarde, sécurité et études" }) {
            PixelIcon("i_livre", 2.dp)
        }
    }
}

@Composable
private fun RowScope.TabItem(vm: AppViewModel, tab: Tab, label: String, icon: String) {
    val selected = vm.tab == tab
    Column(
        Modifier
            .weight(1f)
            .selectable(selected, role = Role.Tab) { vm.tab = tab }
            .background(if (selected) Color(0xFF323B60) else Panel),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(4.dp).background(if (selected) Gold else Color.Transparent))
        Spacer(Modifier.height(8.dp))
        PixelIcon(icon, 2.dp)
        Text(
            label,
            Modifier.padding(top = 4.dp, bottom = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Gold else Parchment,
        )
    }
}

@Composable
private fun XpChart(data: AppData, slices: Slices, zone: ZoneId) {
    val curve = remember(slices) { slices.growth { data.xp(it, zone).toDouble() } }
    LineChart(
        title = "XP gagnée",
        curve = curve,
        names = listOf("XP gagnée"),
        summary = listOf(axisNumber(curve.lines[0].last()) + " XP"),
        format = { axisNumber(it) + " XP" },
        cumulative = true,
    )
    Spacer(Modifier.height(24.dp))
}
