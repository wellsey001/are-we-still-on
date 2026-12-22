package com.wellsey.stillon.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbSunny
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import com.wellsey.stillon.data.Format
import com.wellsey.stillon.data.Plan
import com.wellsey.stillon.data.PlanTiming
import com.wellsey.stillon.ui.theme.LocalColors
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

/** What you've chosen in the dialog. [end] is null for all-day plans. */
data class PlanDetails(
    val title: String,
    val date: LocalDate?,
    val time: LocalTime?,
    val end: LocalTime?,
    val place: String?,
)

/**
 * Fix what the rules got wrong (name, day, start, end, place). With [forCalendar] it's the
 * "check before it goes in your calendar" step: the button says Add and needs a day.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditDialog(
    plan: Plan,
    message: String? = null,
    forCalendar: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (PlanDetails) -> Unit,
) {
    val ctx = LocalContext.current
    val t = LocalColors.current
    var title by remember { mutableStateOf(plan.title) }
    var place by remember { mutableStateOf(plan.place.orEmpty()) }
    var date by remember { mutableStateOf(plan.date) }
    var time by remember { mutableStateOf(plan.time) }
    // Suggest an end from Settings' event length, so you only change it if it's wrong
    var end by remember { mutableStateOf(plan.end ?: PlanTiming.suggestedEnd(plan)) }

    fun defaultLength(): Duration {
        val s = plan.time
        val e = plan.end ?: PlanTiming.suggestedEnd(plan)
        if (s == null || e == null) return Duration.ofHours(2)
        val d = Duration.between(s, e)
        return if (d.isNegative || d.isZero) d.plusDays(1) else d
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (forCalendar) "Add to calendar" else "Edit plan") },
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
                    Pill(date?.let { Format.day(it) } ?: "Pick a day", Icons.Rounded.Event, primary = date == null && forCalendar) {
                        val d = date ?: LocalDate.now()
                        DatePickerDialog(ctx, { _, y, m, day -> date = LocalDate.of(y, m + 1, day) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                    }
                }
                Text(if (time == null) "All day" else "Time", color = t.dim, style = TextStyle(fontSize = 13.sp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Pill(time?.let { "Starts ${Format.time(it)}" } ?: "Set a start time", Icons.Rounded.Schedule) {
                        val tm = time ?: LocalTime.of(19, 0)
                        TimePickerDialog(ctx, { _, h, min ->
                            val newStart = LocalTime.of(h, min)
                            // Moving the start keeps the same length
                            val length = time?.let { old -> end?.let { e -> Duration.between(old, e).let { if (it.isNegative) it.plusDays(1) else it } } }
                                ?: defaultLength()
                            time = newStart
                            end = newStart.plus(length)
                        }, tm.hour, tm.minute, false).show()
                    }
                    val start = time
                    if (start != null) {
                        val e = end ?: start.plus(defaultLength())
                        Pill("Ends ${Format.time(e)}", Icons.Rounded.Schedule) {
                            TimePickerDialog(ctx, { _, h, min -> end = LocalTime.of(h, min) }, e.hour, e.minute, false).show()
                        }
                        Pill("All day", Icons.Rounded.WbSunny) { time = null; end = null }
                    }
                }
                val start = time
                val finish = end
                if (start != null && finish != null && !finish.isAfter(start)) {
                    Text("Ends the next day", color = t.faint, style = TextStyle(fontSize = 12.sp))
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !forCalendar || date != null,
                onClick = {
                    onSave(
                        PlanDetails(
                            title = title.trim().ifEmpty { plan.title },
                            date = date,
                            time = time,
                            end = if (time == null) null else end,
                            place = place.trim().ifEmpty { null },
                        )
                    )
                },
            ) { Text(if (forCalendar) "Add" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
