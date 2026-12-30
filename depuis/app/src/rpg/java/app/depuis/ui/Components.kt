package app.depuis.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import app.depuis.R
import app.depuis.model.MilestoneProgress

/** Page secondaire : titre, retour, contenu défilant. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Page(
    title: String,
    onBack: (() -> Unit)?,
    closeIcon: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                painterResource(if (closeIcon) R.drawable.ic_close else R.drawable.ic_back),
                                contentDescription = if (closeIcon) "Fermer" else "Retour",
                            )
                        }
                    }
                },
                actions = actions,
            )
        },
        bottomBar = bottomBar,
    ) { padding ->
        Box(
            Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                content = content,
            )
            // Ici et non dans le Scaffold, où le clavier le cacherait.
            SnackbarHost(LocalSnackbars.current, Modifier.align(Alignment.BottomCenter))
        }
    }
}

private val WindowShape = PixelShape(3.dp)

/** La fenêtre de base du jeu : fond uni, bord clair, coins entaillés. */
fun Modifier.gameWindow(fill: Color = Panel, edge: Color = PanelEdge): Modifier =
    clip(WindowShape).background(fill).border(3.dp, edge, WindowShape)

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) =
    GameButton(text, onClick, modifier, enabled, Gold, GoldShade, MaterialTheme.colorScheme.onPrimary)

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) =
    GameButton(text, onClick, modifier, enabled, Color(0xFF3D4770), Color(0xFF272F50), Parchment)

/** Un bouton épais, qui s'enfonce quand on appuie. */
@Composable
private fun GameButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    face: Color,
    edge: Color,
    ink: Color,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        modifier
            .padding(vertical = 4.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(WindowShape)
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .drawBehind {
                val depth = 4.dp.toPx()
                drawRect(edge)
                val sink = if (pressed) depth else 0f
                drawRect(face, Offset(0f, sink), Size(size.width, size.height - depth))
            }
            .heightIn(min = 52.dp)
            .padding(start = 16.dp, end = 16.dp, top = if (pressed) 12.dp else 8.dp, bottom = if (pressed) 8.dp else 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = ink, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** Case à cocher en pixels. La zone tactile fait 48 dp. */
@Composable
fun TaskCheck(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val mark = MaterialTheme.colorScheme.onPrimary
    Box(
        modifier.size(48.dp).toggleable(checked, role = Role.Checkbox, onValueChange = onCheckedChange),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(26.dp)
                .gameWindow(fill = if (checked) Gold else Night, edge = if (checked) GoldShade else MaterialTheme.colorScheme.outline)
                .drawBehind {
                    if (!checked) return@drawBehind
                    val p = 2.dp.toPx()
                    // Une coche posée sur une grille de 13 carrés de côté.
                    listOf(3 to 6, 4 to 7, 5 to 8, 6 to 7, 7 to 6, 8 to 5, 9 to 4).forEach { (x, y) ->
                        drawRect(mark, Offset(x * p, y * p), Size(p, p * 2))
                    }
                },
        )
    }
}

@Composable
fun Counter(duration: BigDuration, size: TextUnit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            duration.number,
            Modifier.alignByBaseline(),
            style = CounterStyle.copy(fontSize = size, lineHeight = size),
            color = Gold,
        )
        Text(duration.unit, Modifier.alignByBaseline(), style = MaterialTheme.typography.titleLarge)
    }
}

/** Jauge en segments. Le texte à côté porte toujours la valeur : la barre est muette pour TalkBack. */
@Composable
fun Gauge(fraction: Float, color: Color, track: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(16.dp)
            .clearAndSetSemantics {}
            .gameWindow(fill = track, edge = Color(0xFF0D1122))
            .padding(3.dp),
    ) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).drawBehind {
                drawRect(color)
                drawRect(Color.White.copy(alpha = 0.28f), size = Size(size.width, 3.dp.toPx()))
            },
        )
    }
}

@Composable
fun MilestoneText(progress: MilestoneProgress, modifier: Modifier = Modifier) {
    val next = "${progress.next.label()}, ${formatDaysLeft(progress.daysLeft)}"
    Note(progress.justReached?.let { "${it.label()} : c'est fait. Ensuite : $next" } ?: "Prochain palier : $next", modifier)
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.titleSmall, color = Gold)
}

@Composable
fun Note(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
