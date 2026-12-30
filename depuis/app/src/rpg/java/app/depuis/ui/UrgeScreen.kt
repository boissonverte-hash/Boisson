package app.depuis.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import app.depuis.AppViewModel
import app.depuis.Screen
import app.depuis.game.monster
import app.depuis.game.wornGear
import app.depuis.model.Habit
import app.depuis.model.Hero
import kotlin.math.ceil
import kotlin.math.sqrt

/** Trois minutes pour laisser passer l'envie. Le bouclier du héros suit la respiration. */
@Composable
fun UrgeScreen(habit: Habit, hero: Hero, level: Int, vm: AppViewModel) {
    val timer = rememberUrgeTimer()
    Page(
        title = habit.name,
        onBack = vm::back,
        closeIcon = true,
        bottomBar = {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).navigationBarsPadding()) {
                PrimaryButton("C'est passé", { vm.urgePassed(habit.id) }, Modifier.fillMaxWidth())
                if (timer.over) SecondaryButton("Encore trois minutes", timer::restart, Modifier.fillMaxWidth())
                TextButton(onClick = { vm.open(Screen.LogLapse(habit.id)) }, Modifier.fillMaxWidth()) {
                    Text("J'ai craqué")
                }
            }
        },
    ) {
        Battle(habit, hero, level, timer)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (timer.inhaling) "Inspire" else "Expire", style = MaterialTheme.typography.headlineMedium, color = Gold)
            Text(timer.timeLeft, style = MaterialTheme.typography.headlineMedium)
        }
        Gauge(timer.fractionLeft, Color(0xFF8A5BC7), Color(0xFF2E2347))
        Spacer(Modifier.height(12.dp))
        Text(
            if (timer.over) "Où en est l'envie ?" else "Observe l'envie monter puis redescendre, sans la suivre.",
            style = MaterialTheme.typography.bodyLarge,
        )
        if (habit.replacement.isNotBlank()) {
            Spacer(Modifier.height(16.dp))
            SectionTitle("Mon plan")
            PlanText(habit)
        }
        if (habit.why.isNotBlank()) {
            Spacer(Modifier.height(16.dp))
            SectionTitle("Pourquoi")
            Text(habit.why, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun Battle(habit: Habit, hero: Hero, level: Int, timer: UrgeTimer) {
    val sprites = LocalSprites.current
    val image = remember(hero, level) { sprites.hero(hero, hero.wornGear(level)) }
    val still = rememberStill()
    Box(Modifier.gameWindow().padding(3.dp)) {
        Box(Modifier.fillMaxWidth().height(230.dp).clipToBounds().landscape(habit.monster.biome)) {
            PixelIcon(
                habit.monster.sprite,
                5.dp,
                Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 24.dp).idle(5.dp),
            )
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = 26.dp)
                    .padding(bottom = 24.dp)
                    .drawBehind { shield(if (still) 0.8f else timer.scale) },
            ) { PixelImage(image, 5.dp) }
        }
    }
}

/** Un disque en gros pixels autour du héros. Il grandit à l'inspiration et rétrécit à l'expiration. */
private fun DrawScope.shield(scale: Float) {
    val pixel = 4.dp.toPx()
    val radius = 108.dp.toPx() * scale
    val rows = ceil(radius / pixel).toInt()
    val middle = Offset(size.width / 2, size.height / 2)
    for (row in -rows until rows) {
        val y = (row + 0.5f) * pixel
        if (y * y >= radius * radius) continue
        val half = ceil(sqrt(radius * radius - y * y) / pixel) * pixel
        val top = middle.y + row * pixel
        drawRect(Color(0x668FC4F5), Offset(middle.x - half, top), Size(half * 2, pixel))
        drawRect(Color(0xCCE3EBF5), Offset(middle.x - half, top), Size(pixel, pixel))
        drawRect(Color(0xCCE3EBF5), Offset(middle.x + half - pixel, top), Size(pixel, pixel))
    }
}
