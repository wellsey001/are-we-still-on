package com.wellsey.stillon.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wellsey.stillon.data.Format
import com.wellsey.stillon.data.Plan
import com.wellsey.stillon.ui.theme.LocalColors
import java.time.LocalDate
import java.time.LocalTime

/** Fix what the rules got wrong: the name, day, time or place. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditDialog(
    plan: Plan,
    message: String? = null,
    onDismiss: () -> Unit,
    onSave: (title: String, date: LocalDate?, time: LocalTime?, place: String?) -> Unit,
) {
    val ctx = LocalContext.current
    val t = LocalColors.current
    var title by remember { mutableStateOf(plan.title) }
    var place by remember { mutableStateOf(plan.place.orEmpty()) }
    var date by remember { mutableStateOf(plan.date) }
    var time by remember { mutableStateOf(plan.time) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit plan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (message != null) Text(message, color = t.accent, style = TextStyle(fontSize = 14.sp))
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("What") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = place, onValueChange = { place = it },
                    label = { Text("Where") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Pill(date?.let { Format.day(it) } ?: "Pick a day", Icons.Rounded.Event) {
                        val d = date ?: LocalDate.now()
                        DatePickerDialog(ctx, { _, y, m, day -> date = LocalDate.of(y, m + 1, day) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                    }
                    Pill(time?.let { Format.time(it) } ?: "Pick a time", Icons.Rounded.Schedule) {
                        val tm = time ?: LocalTime.of(19, 0)
                        TimePickerDialog(ctx, { _, h, min -> time = LocalTime.of(h, min) }, tm.hour, tm.minute, false).show()
                    }
                    if (time != null) Pill("No time", Icons.Rounded.Close) { time = null }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(title.trim().ifEmpty { plan.title }, date, time, place.trim().ifEmpty { null })
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
