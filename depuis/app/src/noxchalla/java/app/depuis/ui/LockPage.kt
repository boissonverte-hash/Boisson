package app.depuis.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.depuis.R
import app.depuis.creed.Faith
import app.depuis.creed.Honor
import app.depuis.creed.Lineage
import app.depuis.creed.Lock
import app.depuis.creed.Message
import app.depuis.creed.Own
import app.depuis.creed.Science
import app.depuis.creed.Scripture
import app.depuis.creed.Scriptures

/** Les textes sacrés, lus une fois. */
@Composable
fun rememberScriptures(): Scriptures {
    val resources = LocalContext.current.resources
    return remember { Scriptures(resources.openRawResource(R.raw.textes).bufferedReader().use { it.readText() }) }
}

/**
 * Les trois verrous l'un après l'autre, en plein écran. [step] va de 0 à 2.
 * [closing] : on les ferme devant une envie, on les ouvre devant une tâche.
 */
@Composable
fun LockSequence(
    step: Int,
    closing: Boolean,
    messages: List<Message>,
    onClose: () -> Unit,
    onHeld: () -> Unit,
) {
    AnimatedContent(
        step,
        transitionSpec = { fadeIn(tween(450)) togetherWith fadeOut(tween(300)) },
        label = "verrou",
    ) { shown ->
        val lock = Lock.entries[shown]
        FullScreen(
            image = lock.image,
            top = {
                IconButton(onClick = onClose) { Icon(painterResource(R.drawable.ic_close), "Fermer") }
                Spacer(Modifier.weight(1f))
                Progress(shown, closing)
            },
            bottom = {
                HoldButton(
                    if (closing) "Maintiens pour fermer ce verrou" else "Maintiens pour ouvrir ce verrou",
                    lock.color,
                    closing,
                    // La page qui s'efface reste un instant sous le doigt : elle ne compte plus.
                    onDone = { if (shown == step) onHeld() },
                )
            },
        ) {
            Text(
                lock.label,
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                color = lock.color,
            )
            Spacer(Modifier.height(12.dp))
            MessageText(messages[shown], lock)
        }
    }
}

/** Où on en est : trois cadenas, ceux déjà passés en couleur. */
@Composable
private fun Progress(step: Int, closing: Boolean) {
    Row(
        Modifier.padding(end = 12.dp).semantics(mergeDescendants = true) { contentDescription = "Verrou ${step + 1} sur 3" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Lock.entries.forEachIndexed { index, lock ->
            val passed = index < step
            Icon(
                painterResource(if (passed == closing) R.drawable.ic_lock_closed else R.drawable.ic_lock_open),
                contentDescription = null,
                Modifier.size(22.dp),
                tint = when {
                    passed -> lock.color
                    index == step -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                },
            )
        }
    }
}

/**
 * Image, texte posé vers le bas, action fixe en dessous. Un texte court laisse voir l'image ;
 * un texte long monte devant elle, qui s'assombrit d'autant.
 */
@Composable
fun FullScreen(
    image: Int,
    top: @Composable RowScope.() -> Unit,
    bottom: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    var textHeight by remember { mutableIntStateOf(0) }
    val screen = with(LocalDensity.current) { LocalConfiguration.current.screenHeightDp.dp.toPx() }
    val scroll = rememberScrollState()

    Backdrop(image) { ((textHeight / screen - 0.42f) * 3f).coerceIn(0f, 0.8f) }
    Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically, content = top)
        BoxWithConstraints(Modifier.weight(1f).widthIn(max = 600.dp)) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(scroll).heightIn(min = maxHeight),
                verticalArrangement = Arrangement.Bottom,
            ) {
                Column(
                    Modifier
                        .onSizeChanged { textHeight = it.height }
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 16.dp),
                    content = content,
                )
            }
        }
        Column(Modifier.widthIn(max = 600.dp).padding(horizontal = 20.dp, vertical = 12.dp), content = bottom)
    }
}

@Composable
fun MessageText(message: Message, lock: Lock, big: Boolean = true) {
    when (message) {
        is Faith -> {
            ScriptureText(rememberScriptures()[message.text], big)
            Act(message.act, lock)
        }
        is Honor -> {
            WordLine(message.word, message.meaning)
            Headline(message.question, big)
            Body(message.text)
            Source(message.source)
            Act(message.act, lock)
        }
        is Science -> {
            Headline(message.title, big)
            Body(message.text)
            Text(
                "Limite : ${message.limit}",
                Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Source(message.source)
            Act(message.act, lock)
        }
        is Lineage -> {
            WordLine("Ta lignée", null)
            message.names.asReversed().forEach { Text(it, style = MaterialTheme.typography.headlineSmall) }
            Text("Toi.", style = MaterialTheme.typography.headlineMedium, color = lock.color)
            Body("Ils t'ont transmis leur nom. Que vas-tu y ajouter, maintenant ?")
            Act("Fais une chose que tu pourrais leur raconter.", lock)
        }
        is Own -> {
            Headline(message.text, big)
            if (message.source.isNotBlank()) Source(message.source)
        }
    }
}

/** Le texte arabe en grand, puis la traduction et la référence. */
@Composable
fun ScriptureText(scripture: Scripture, big: Boolean = true) {
    ArabicText(scripture.arabic, big)
    val long = scripture.french.length > 190
    Text(
        scripture.french,
        Modifier.padding(top = 12.dp),
        style = TextStyle(
            fontFamily = Spectral,
            fontSize = if (!big) 17.sp else if (long) 19.sp else 22.sp,
            lineHeight = if (!big) 24.sp else if (long) 26.sp else 30.sp,
            color = MaterialTheme.colorScheme.onSurface,
        ),
    )
    Source(scripture.source + if (scripture.isQuran) "" else ", sens traduit")
}

@Composable
private fun ArabicText(text: String, big: Boolean) {
    val size = when {
        !big -> 22.sp
        text.length > 260 -> 23.sp
        text.length > 130 -> 26.sp
        else -> 32.sp
    }
    Text(
        text,
        Modifier.fillMaxWidth(),
        style = TextStyle(
            fontFamily = Amiri,
            fontSize = size,
            lineHeight = 1.85.em,
            textDirection = TextDirection.Rtl,
            textAlign = TextAlign.Start,
            // Un lecteur d'écran passe en voix arabe.
            localeList = LocaleList("ar"),
            color = MaterialTheme.colorScheme.onSurface,
        ),
    )
}

@Composable
private fun WordLine(word: String, meaning: String?) {
    Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            word,
            Modifier.alignByBaseline(),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Medium),
        )
        meaning?.let {
            Text(
                it,
                Modifier.alignByBaseline(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Headline(text: String, big: Boolean) {
    Text(text, style = if (big) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall)
}

@Composable
private fun Body(text: String) {
    Text(text, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun Source(text: String) {
    Note(text, Modifier.padding(top = 8.dp))
}

/** La chose à faire tout de suite : un avertissement seul marche moins bien qu'avec une issue. */
@Composable
private fun Act(text: String, lock: Lock) {
    Column(Modifier.padding(top = 20.dp)) {
        Text("Maintenant", style = MaterialTheme.typography.labelLarge, color = lock.color)
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}
