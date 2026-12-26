package com.wellsey.stillon.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wellsey.stillon.data.Format
import com.wellsey.stillon.data.Plan
import com.wellsey.stillon.data.Review
import com.wellsey.stillon.data.Rsvp
import com.wellsey.stillon.data.Status
import com.wellsey.stillon.notify.Notifier
import com.wellsey.stillon.ui.theme.LocalColors

/** What the buttons on a card do; the screen fills these in. */
class CardActions(
    val keep: (Plan) -> Unit,
    val dismiss: (Plan) -> Unit,
    val addToCalendar: (Plan) -> Unit,
    val removeFromCalendar: (Plan) -> Unit,
    val edit: (Plan) -> Unit,
    val openChat: (Plan) -> Unit,
    val stillOn: (Plan) -> Unit,
    val delete: (Plan) -> Unit,
    val replaceClash: (Plan) -> Unit,
    val ignoreClash: (Plan) -> Unit,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanCard(plan: Plan, actions: CardActions, past: Boolean = false, highlight: Boolean = false) {
    val t = LocalColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .glass(fill = if (highlight) t.accent.copy(alpha = 0.16f) else t.card)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tag(plan.source.label, plan.source.color)
            Spacer(Modifier.width(8.dp))
            Text(
                plan.chat,
                color = t.dim,
                style = TextStyle(fontSize = 13.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            statusTag(plan)?.let { (label, color) -> Tag(label, color) }
        }

        Text(
            plan.title,
            color = t.text,
            style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Detail(Icons.Rounded.Schedule, Format.whenOf(plan))
            plan.place?.let { Detail(Icons.Rounded.Place, it) }
            if (plan.group && plan.people.isNotEmpty()) Detail(Icons.Rounded.Group, whoIsComing(plan))
            if (plan.eventId != null) Detail(Icons.Rounded.EventAvailable, "In your calendar", t.good)
        }

        plan.note?.let {
            val c = if (plan.status == Status.Off) t.bad else t.warn
            Text(it, color = c, style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            plan.lines.takeLast(2).forEach { l ->
                Text(
                    "${l.sender}: “${l.text}”",
                    color = t.faint,
                    style = TextStyle(fontSize = 13.sp, fontStyle = FontStyle.Italic),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        plan.clash?.let { c ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .glass(RoundedCornerShape(16.dp), fill = t.warn.copy(alpha = 0.16f))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Already in your calendar: “${c.title}”${Notifier.clashTime(c)}",
                    color = t.text,
                    style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                )
                Text(
                    "Replace that event with this plan, or ignore this one? Either way, nothing else for this time will be picked up.",
                    color = t.dim,
                    style = TextStyle(fontSize = 12.sp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Replace", Icons.Rounded.Event, primary = true) { actions.replaceClash(plan) }
                    Pill("Ignore", Icons.Rounded.Close) { actions.ignoreClash(plan) }
                }
            }
        }

        if (!past && plan.clash == null) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 4.dp),
            ) {
                if (plan.review == Review.New) {
                    Pill("Keep", Icons.Rounded.Check, primary = true) { actions.keep(plan) }
                    if (plan.eventId == null) {
                        Pill("Add to calendar", Icons.Rounded.Event, enabled = plan.date != null) { actions.addToCalendar(plan) }
                    }
                    Pill("Edit", Icons.Rounded.Edit) { actions.edit(plan) }
                    Pill("Nah", Icons.Rounded.Close) { actions.dismiss(plan) }
                } else {
                    if (plan.status == Status.Off) {
                        Pill("It's still on", Icons.Rounded.Check, primary = true) { actions.stillOn(plan) }
                    }
                    if (plan.eventId == null) {
                        Pill(
                            "Add to calendar", Icons.Rounded.Event,
                            primary = plan.status != Status.Off, enabled = plan.date != null,
                        ) { actions.addToCalendar(plan) }
                    }
                    Pill("Edit", Icons.Rounded.Edit) { actions.edit(plan) }
                    Pill("Open chat", Icons.AutoMirrored.Rounded.OpenInNew) { actions.openChat(plan) }
                    MoreMenu(plan, actions)
                }
            }
        } else if (past) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Open chat", Icons.AutoMirrored.Rounded.OpenInNew) { actions.openChat(plan) }
                Pill("Delete", Icons.Rounded.Close) { actions.delete(plan) }
            }
        }
    }
}

/** "Dave, Sam ✓ · Jo ? · Max ✗" */
private fun whoIsComing(plan: Plan): String =
    listOf(Rsvp.In, Rsvp.Maybe, Rsvp.Out).mapNotNull { r ->
        plan.people.filterValues { it == r }.keys.takeIf { it.isNotEmpty() }?.joinToString(", ")?.let { "$it ${r.mark}" }
    }.joinToString(" · ")

/** Just the plan itself: who said what in the chat stays private. */
private fun sharePlan(ctx: android.content.Context, plan: Plan) {
    val day = plan.date?.format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM"))
    val time = plan.time?.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
    val text = listOfNotNull(plan.title, listOfNotNull(day, time).joinToString(", ").ifEmpty { null }, plan.place).joinToString("\n")
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text)
    ctx.startActivity(android.content.Intent.createChooser(send, null))
}

private const val WHERE_NEXT = "com.wellsey.wherenext"

private fun whereNext() = android.content.Intent("$WHERE_NEXT.ADD").setPackage(WHERE_NEXT)

private fun hasWhereNext(ctx: android.content.Context) = ctx.packageManager.resolveActivity(whereNext(), 0) != null

/** Opens the plan in Where Next?, filled in, for you to check and save to a trip. */
private fun toWhereNext(ctx: android.content.Context, plan: Plan) {
    val i = whereNext()
        .putExtra("name", plan.title)
        .putExtra("place", plan.place.orEmpty())
        .putExtra("date", plan.date?.toString())
        .putExtra("time", plan.time?.toString())
        .putExtra("notes", "From your chat with ${plan.chat}")
    try { ctx.startActivity(i) } catch (_: Exception) {
        android.widget.Toast.makeText(ctx, "Update Where Next? from Knock-Off first", android.widget.Toast.LENGTH_LONG).show()
    }
}

@Composable
private fun MoreMenu(plan: Plan, actions: CardActions) {
    var open by remember { mutableStateOf(false) }
    Box {
        Pill("More", Icons.Rounded.MoreHoriz) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (plan.eventId != null) {
                DropdownMenuItem(text = { Text("Remove from calendar") }, onClick = { open = false; actions.removeFromCalendar(plan) })
            }
            if (plan.status == Status.Changed || plan.status == Status.Off) {
                DropdownMenuItem(text = { Text("Mark as still on") }, onClick = { open = false; actions.stillOn(plan) })
            }
            val ctx = androidx.compose.ui.platform.LocalContext.current
            DropdownMenuItem(text = { Text("Share") }, onClick = { open = false; sharePlan(ctx, plan) })
            if (hasWhereNext(ctx)) DropdownMenuItem(text = { Text("Add to Where Next?") }, onClick = { open = false; toWhereNext(ctx, plan) })
            DropdownMenuItem(text = { Text("Not a plan, hide it") }, onClick = { open = false; actions.dismiss(plan) })
            DropdownMenuItem(text = { Text("Delete") }, onClick = { open = false; actions.delete(plan) })
        }
    }
}

@Composable
private fun Detail(icon: ImageVector, text: String, color: androidx.compose.ui.graphics.Color = LocalColors.current.dim) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = color, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium))
    }
}

@Composable
private fun statusTag(plan: Plan): Pair<String, androidx.compose.ui.graphics.Color>? {
    val t = LocalColors.current
    return when (plan.status) {
        Status.Off -> plan.status.label to t.bad
        Status.Changed -> plan.status.label to t.warn
        Status.Confirmed -> plan.status.label to t.good
        Status.On -> if (plan.review == Review.Kept) plan.status.label to t.good else "New" to t.accent
    }
}
