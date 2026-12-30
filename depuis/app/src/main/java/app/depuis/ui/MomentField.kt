package app.depuis.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.depuis.model.atZone
import app.depuis.model.toLocalDate
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

private const val DAY_MS = 86_400_000L

/** Deux boutons, date et heure. Le résultat reste toujours entre [min] et [max]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MomentField(at: Long, min: Long, max: Long, onChange: (Long) -> Unit, modifier: Modifier = Modifier) {
    val zone = ZoneId.systemDefault()
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }

    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { pickDate = true }) { Text(formatDate(at, zone)) }
        OutlinedButton(onClick = { pickTime = true }) { Text(formatTime(at, zone)) }
    }

    if (pickDate) {
        val first = min.toLocalDate(zone).toEpochDay()
        // Si l'horloge du téléphone a reculé, max peut précéder min.
        val last = max.toLocalDate(zone).toEpochDay().coerceAtLeast(first)
        // Le sélecteur raisonne en jours UTC ; on ne lui passe que des jours, jamais des instants.
        val state = rememberDatePickerState(
            initialSelectedDateMillis = at.toLocalDate(zone).toEpochDay() * DAY_MS,
            yearRange = LocalDate.ofEpochDay(first).year..LocalDate.ofEpochDay(last).year,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) =
                    Math.floorDiv(utcTimeMillis, DAY_MS) in first..last
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(
                    enabled = state.selectedDateMillis != null,
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            val day = millis.atZone(ZoneOffset.UTC).toLocalDate()
                            val moment = day.atTime(at.atZone(zone).toLocalTime()).atZone(zone)
                            onChange(moment.toInstant().toEpochMilli().coerceAtLeast(min).coerceAtMost(max))
                        }
                        pickDate = false
                    },
                ) { Text("Choisir") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Annuler") } },
        ) { DatePicker(state) }
    }

    if (pickTime) {
        val current = at.atZone(zone)
        val state = rememberTimePickerState(current.hour, current.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            text = { TimePicker(state) },
            confirmButton = {
                TextButton(onClick = {
                    val moment = current.toLocalDate().atTime(state.hour, state.minute).atZone(zone)
                    onChange(moment.toInstant().toEpochMilli().coerceAtLeast(min).coerceAtMost(max))
                    pickTime = false
                }) { Text("Choisir") }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("Annuler") } },
        )
    }
}
