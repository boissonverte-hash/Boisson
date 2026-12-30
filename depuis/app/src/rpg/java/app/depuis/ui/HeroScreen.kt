package app.depuis.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.depuis.AppViewModel
import app.depuis.HeroEdit
import app.depuis.changeHero
import app.depuis.game.Gear
import app.depuis.game.Medal
import app.depuis.game.URGES_PER_DAY
import app.depuis.game.XP_DAY
import app.depuis.game.XP_QUEST
import app.depuis.game.XP_URGE
import app.depuis.game.levelOf
import app.depuis.game.medals
import app.depuis.game.rankOf
import app.depuis.game.toggle
import app.depuis.game.wornGear
import app.depuis.game.xpForLevel
import app.depuis.model.AppData
import app.depuis.model.DAILY_FOCUS
import app.depuis.model.Hero
import java.time.ZoneId

@Composable
fun HeroScreen(data: AppData, hero: Hero, xp: Int, now: Long, vm: AppViewModel) {
    val level = levelOf(xp)
    val medals = remember(data, now) { data.medals(now, ZoneId.systemDefault()) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
        Column(Modifier.fillMaxWidth().gameWindow().padding(3.dp)) {
            HeroScene(hero, hero.wornGear(level))
            Column(Modifier.padding(13.dp)) {
                Text("${rankOf(level)} de niveau $level", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                XpGauge(xp)
                Note("Encore ${xpForLevel(level + 1) - xp} XP avant le niveau ${level + 1}", Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(8.dp))
                SecondaryButton("Changer d'apparence", { vm.open(HeroEdit) }, Modifier.fillMaxWidth())
            }
        }

        Spacer(Modifier.height(20.dp))
        SectionTitle("Équipement")
        Note("Touche une pièce pour la porter ou la ranger.")
        Spacer(Modifier.height(8.dp))
        val worn = hero.wornGear(level)
        Gear.entries.forEach { gear ->
            GearRow(gear, owned = gear.level <= level, worn = gear in worn) { vm.changeHero { it.toggle(gear, level) } }
        }

        Spacer(Modifier.height(20.dp))
        SectionTitle("Médailles (${medals.count { it.earned }} sur ${medals.size})")
        medals.forEach { MedalRow(it) }

        Spacer(Modifier.height(20.dp))
        SectionTitle("Gagner de l'XP")
        Rule("Un jour sans écart", "$XP_DAY XP par ennemi")
        Rule("Une envie vaincue", "$XP_URGE XP")
        Rule("Une quête accomplie", "$XP_QUEST XP")
        Note(
            "Les jours sont comptés à minuit. Jusqu'à $DAILY_FOCUS quêtes et $URGES_PER_DAY envies par ennemi rapportent chaque jour. " +
                "Un jour avec un écart ne rapporte pas d'XP, mais tout ce que tu as gagné les autres jours reste.",
            Modifier.padding(top = 8.dp),
        )
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun HeroScene(hero: Hero, gear: Set<Gear>) {
    val sprites = LocalSprites.current
    val image = remember(hero, gear) { sprites.hero(hero, gear) }
    Box(Modifier.fillMaxWidth().height(176.dp).landscape(meadow), contentAlignment = Alignment.BottomCenter) {
        PixelImage(image, 6.dp, Modifier.padding(bottom = 18.dp).idle(6.dp))
    }
}

@Composable
fun XpGauge(xp: Int, modifier: Modifier = Modifier) {
    val level = levelOf(xp)
    val from = xpForLevel(level)
    Gauge((xp - from) / (xpForLevel(level + 1) - from).toFloat(), Gold, Color(0xFF3A2F2A), modifier)
}

@Composable
private fun GearRow(gear: Gear, owned: Boolean, worn: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .gameWindow(edge = if (worn) Gold else Color(0xFF3D4770))
            .clickable(enabled = owned, onClickLabel = if (worn) "Ranger" else "Porter", onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            if (owned) {
                val piece = LocalSprites.current.cropped(gear.sprite)
                // La plus grande échelle entière qui tient dans la case.
                PixelImage(piece, (48 / maxOf(piece.width, piece.height)).coerceAtMost(4).dp)
            } else {
                PixelIcon("i_verrou", 2.dp)
            }
        }
        Text(gear.label, Modifier.weight(1f).alpha(if (owned) 1f else 0.7f), style = MaterialTheme.typography.bodyLarge)
        Note(if (!owned) "Niveau ${gear.level}" else if (worn) "Sur toi" else "Dans le sac")
    }
}

@Composable
private fun MedalRow(medal: Medal) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelIcon(if (medal.earned) "i_medaille" else "i_verrou", 3.dp)
        Column(Modifier.weight(1f)) {
            Text(medal.name, style = MaterialTheme.typography.titleMedium)
            Note(medal.goal)
        }
        Note(if (medal.earned) "Gagnée" else "${medal.done} / ${medal.target}")
    }
}

@Composable
private fun Rule(what: String, gain: String) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(what, style = MaterialTheme.typography.bodyLarge)
        Text(gain, style = MaterialTheme.typography.bodyLarge, color = Gold)
    }
}

/** Création du héros si [hero] est null, sinon retouche. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HeroEditScreen(hero: Hero?, level: Int, vm: AppViewModel) {
    val name = rememberTextFieldState(hero?.name.orEmpty())
    var skin by rememberSaveable { mutableIntStateOf(hero?.skin ?: 1) }
    var hair by rememberSaveable { mutableIntStateOf(hero?.hair ?: 0) }
    var hairColor by rememberSaveable { mutableIntStateOf(hero?.hairColor ?: 0) }
    var outfit by rememberSaveable { mutableIntStateOf(hero?.outfit ?: 0) }
    val look = (hero ?: Hero(name = "")).copy(skin = skin, hair = hair, hairColor = hairColor, outfit = outfit)
    val backup = rememberBackupActions(vm)

    Page(
        title = if (hero == null) "Crée ton héros" else "Apparence",
        onBack = if (hero == null) null else vm::back,
        closeIcon = true,
        bottomBar = {
            PrimaryButton(
                if (hero == null) "Commencer l'aventure" else "Enregistrer",
                onClick = {
                    vm.update { it.copy(hero = look.copy(name = name.trimmed)) }
                    if (hero != null) vm.back()
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).navigationBarsPadding(),
                enabled = name.text.isNotBlank(),
            )
        },
    ) {
        Box(Modifier.gameWindow().padding(3.dp)) { HeroScene(look, look.wornGear(level)) }
        Spacer(Modifier.height(8.dp))
        Field(name, "Son nom", singleLine = true)

        Spacer(Modifier.height(16.dp))
        SectionTitle("Coiffure")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val sprites = LocalSprites.current
            hairStyles.forEachIndexed { i, (label, _) ->
                val face = remember(skin, hairColor, outfit) { sprites.hero(look.copy(hair = i), emptySet()) }
                Portrait(face, label, hair == i) { hair = i }
            }
        }
        Tints("Peau", skins, skin) { skin = it }
        Tints("Couleur des cheveux", hairColors, hairColor) { hairColor = it }
        Tints("Tenue", outfits, outfit) { outfit = it }

        if (hero == null) {
            Spacer(Modifier.height(20.dp))
            Note("Tu utilises déjà Depuis ? Exporte tes données là-bas, puis restaure-les ici : tes compteurs te suivent.")
            SecondaryButton("Restaurer une sauvegarde", backup.restore, enabled = !vm.busy)
            if (vm.busy) Note("Quelques secondes. Garde l'app ouverte.")
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Portrait(face: ImageBitmap, label: String, selected: Boolean, onPick: () -> Unit) {
    Box(
        Modifier
            .padding(top = 8.dp)
            .clip(PixelShape(3.dp))
            .selectable(selected, role = Role.RadioButton, onClick = onPick)
            .background(Color(0xFF7DB4D8))
            .border(4.dp, if (selected) Gold else PanelEdge, PixelShape(3.dp))
            .padding(8.dp)
            .semantics { contentDescription = label },
    ) { PixelImage(face, 3.dp) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Tints(title: String, tints: List<Tint>, selected: Int, onPick: (Int) -> Unit) {
    Spacer(Modifier.height(16.dp))
    SectionTitle(title)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        tints.forEachIndexed { i, tint ->
            Box(
                Modifier
                    .padding(top = 8.dp)
                    .size(48.dp)
                    .clip(PixelShape(3.dp))
                    .selectable(selected == i, role = Role.RadioButton) { onPick(i) }
                    .background(Color(0xFF000000 or tint.main.toLong()))
                    .border(4.dp, if (selected == i) Gold else PanelEdge, PixelShape(3.dp))
                    .semantics { contentDescription = "$title : ${tint.name}" },
            )
        }
    }
}

/** Annonce les niveaux gagnés depuis la dernière ouverture, et ce qu'ils ont débloqué. */
@Composable
fun LevelUpDialog(hero: Hero, level: Int, vm: AppViewModel) {
    if (level <= hero.seenLevel) return
    val won = Gear.entries.filter { it.level in hero.seenLevel + 1..level }
    val sprites = LocalSprites.current
    val image = remember(hero, level) { sprites.hero(hero, hero.wornGear(level)) }
    fun close() = vm.changeHero { it.copy(seenLevel = level) }
    AlertDialog(
        onDismissRequest = ::close,
        title = { Text("Niveau $level !", style = MaterialTheme.typography.headlineLarge, color = Gold) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                PixelImage(image, 6.dp)
                Spacer(Modifier.height(12.dp))
                Text(
                    when (won.size) {
                        0 -> "${hero.name} devient plus fort."
                        1 -> "Nouvel équipement : ${won[0].label}."
                        else -> "Nouvel équipement : " + won.joinToString { it.label } + "."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        },
        confirmButton = { TextButton(onClick = ::close) { Text("Continuer") } },
    )
}
