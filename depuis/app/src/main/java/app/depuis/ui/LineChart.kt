package app.depuis.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.depuis.model.Curve
import kotlin.math.ceil
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

/** Place gardée à droite pour le repère du dernier point. */
private val EDGE = 6.dp

/** Couleurs des courbes, vérifiées pour les daltonismes, et forme des repères. */
class ChartLook(val first: Color, val second: Color, val surface: Color, val square: Boolean)

/**
 * Une ou deux courbes. Toucher ou glisser donne la valeur d'un point.
 * [summary] résume toute la période quand rien n'est sélectionné.
 */
@Composable
fun LineChart(
    title: String,
    curve: Curve,
    names: List<String>,
    summary: List<String>,
    format: (Double) -> String,
    axisUnit: String = "",
    cumulative: Boolean = false,
) {
    val look = chartLook()
    val colors = listOf(look.first, look.second)
    val count = curve.starts.size
    var picked by remember(curve) { mutableStateOf<Int?>(null) }

    Column(Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Note(picked?.let { curve.period(it, cumulative) } ?: "Sur la période")
            names.forEachIndexed { line, name ->
                val value = picked?.let { format(curve.lines[line][it]) } ?: summary[line]
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (names.size > 1) Box(Modifier.padding(end = 4.dp).size(10.dp).background(colors[line]))
                    Text(if (names.size > 1) "$name : $value" else value, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (curve.max <= 0.0) {
            Note("Rien à montrer sur cette période.", Modifier.padding(vertical = 8.dp))
            return@Column
        }
        Spacer(Modifier.height(8.dp))

        val measurer = rememberTextMeasurer()
        val textStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
        val grid = MaterialTheme.colorScheme.outlineVariant
        val step = axisStep(curve.max)
        val top = ceil(curve.max / step - 1e-9) * step
        val ticks = generateSequence(0.0) { it + step }.takeWhile { it <= top + step / 2 }
            .map { measurer.measure(axisNumber(it) + axisUnit, textStyle) }.toList()
        val from = measurer.measure(shortDate(curve.starts.first()), textStyle)
        val to = measurer.measure("aujourd'hui", textStyle)
        val left = with(LocalDensity.current) { ticks.maxOf { it.size.width } + 8.dp.toPx() }
        val spoken = title + ", " + names.indices.joinToString { "${names[it]} : ${summary[it]}" }

        Canvas(
            Modifier
                .fillMaxWidth()
                .height(168.dp)
                .semantics { contentDescription = spoken }
                .pointerInput(curve, left) {
                    detectTapGestures { picked = nearest(it.x, left, size.width - EDGE.toPx(), count) }
                }
                .pointerInput(curve, left) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        picked = nearest(change.position.x, left, size.width - EDGE.toPx(), count)
                    }
                },
        ) {
            val right = size.width - EDGE.toPx()
            val roof = ticks.first().size.height / 2f
            val floor = size.height - from.size.height - 6.dp.toPx()
            fun x(i: Int) = if (count == 1) right else left + (right - left) * i / (count - 1)
            fun y(value: Double) = floor - ((floor - roof) * value / top).toFloat()

            ticks.forEachIndexed { i, text ->
                val at = y(i * step)
                drawLine(grid, Offset(left, at), Offset(size.width, at), 1.dp.toPx())
                drawText(text, topLeft = Offset(left - 8.dp.toPx() - text.size.width, at - text.size.height / 2f))
            }
            val dates = size.height - from.size.height
            drawText(from, topLeft = Offset(left, dates))
            drawText(to, topLeft = Offset(size.width - to.size.width, dates))

            curve.lines.forEachIndexed { line, values ->
                val path = Path()
                values.forEachIndexed { i, v -> if (i == 0) path.moveTo(x(i), y(v)) else path.lineTo(x(i), y(v)) }
                if (curve.lines.size == 1) {
                    val area = Path().apply {
                        addPath(path)
                        lineTo(x(count - 1), floor)
                        lineTo(x(0), floor)
                        close()
                    }
                    drawPath(area, colors[line].copy(alpha = 0.12f))
                }
                drawPath(
                    path,
                    colors[line],
                    style = Stroke(
                        2.dp.toPx(),
                        cap = if (look.square) StrokeCap.Square else StrokeCap.Round,
                        join = if (look.square) StrokeJoin.Miter else StrokeJoin.Round,
                    ),
                )
            }
            val marked = picked ?: (count - 1)
            if (picked != null) drawLine(textStyle.color, Offset(x(marked), roof), Offset(x(marked), floor), 1.dp.toPx())
            curve.lines.forEachIndexed { line, values ->
                marker(Offset(x(marked), y(values[marked])), colors[line], look)
            }
        }
    }
}

private fun DrawScope.marker(at: Offset, color: Color, look: ChartLook) {
    val r = 4.dp.toPx()
    val ring = 6.dp.toPx()
    if (look.square) {
        drawRect(look.surface, at - Offset(ring, ring), Size(ring * 2, ring * 2))
        drawRect(color, at - Offset(r, r), Size(r * 2, r * 2))
    } else {
        drawCircle(look.surface, ring, at)
        drawCircle(color, r, at)
    }
}

/** Le point le plus proche du doigt. */
private fun nearest(x: Float, left: Float, right: Float, count: Int): Int =
    ((x - left) / (right - left) * (count - 1)).roundToInt().coerceIn(0, count - 1)

/** Un pas rond (1, 2 ou 5 fois une puissance de dix) qui donne deux à cinq graduations entières. */
internal fun axisStep(max: Double): Double {
    val power = 10.0.pow(floor10(max / 2))
    return listOf(1.0, 2.0, 5.0, 10.0).map { it * power }.first { max / it <= 4.0 }.coerceAtLeast(1.0)
}

private fun floor10(value: Double) = kotlin.math.floor(log10(value))
