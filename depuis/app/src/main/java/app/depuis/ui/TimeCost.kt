package app.depuis.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.then
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.depuis.model.Habit
import app.depuis.model.TimePer

/** Saisie de « 2 heures 30 par jour ». */
class TimeCost(val hours: TextFieldState, val rest: TextFieldState, per: MutableState<TimePer>) {
    var per by per
    val minutes: Int get() = hours.number * 60 + rest.number
    val error: String?
        get() = when {
            per == TimePer.DAY && minutes > 24 * 60 -> "Une journée n'a que 24 heures."
            per == TimePer.WEEK && minutes > 7 * 24 * 60 -> "Une semaine n'a que 168 heures."
            else -> null
        }

    private val TextFieldState.number get() = text.toString().toIntOrNull() ?: 0
}

@Composable
fun rememberTimeCost(habit: Habit?): TimeCost {
    val total = habit?.timeMinutes ?: 0
    fun shown(value: Int) = if (total == 0) "" else value.toString()
    val hours = rememberTextFieldState(shown(total / 60))
    val rest = rememberTextFieldState(shown(total % 60))
    val per = rememberSaveable { mutableStateOf(habit?.timePer ?: TimePer.DAY) }
    return remember(hours, rest, per) { TimeCost(hours, rest, per) }
}

@Composable
fun TimeCostFields(time: TimeCost) {
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField(time.hours, "Heures", 3, Modifier.weight(1f))
            NumberField(time.rest, "Minutes", 2, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PerChip(time, TimePer.DAY, "par jour")
            PerChip(time, TimePer.WEEK, "par semaine")
        }
        time.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun PerChip(time: TimeCost, per: TimePer, label: String) {
    FilterChip(selected = time.per == per, onClick = { time.per = per }, label = { Text(label) })
}

private val digitsOnly = InputTransformation { if (asCharSequence().any { !it.isDigit() }) revertAllChanges() }

@Composable
private fun NumberField(state: TextFieldState, label: String, digits: Int, modifier: Modifier) {
    OutlinedTextField(
        state = state,
        modifier = modifier,
        label = { Text(label) },
        inputTransformation = InputTransformation.maxLength(digits).then(digitsOnly),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}
