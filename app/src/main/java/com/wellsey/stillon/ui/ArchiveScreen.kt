package com.wellsey.stillon.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wellsey.stillon.data.Plan
import com.wellsey.stillon.data.PlanStore
import com.wellsey.stillon.ui.theme.LocalColors
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Plans that have been and gone, newest first, grouped by month. */
@Composable
fun ArchiveScreen(plans: List<Plan>, actions: CardActions, onBack: () -> Unit) {
    val t = LocalColors.current
    var confirmClear by remember { mutableStateOf(false) }
    val monthFmt = remember { DateTimeFormatter.ofPattern("MMMM yyyy", Locale.UK) }
    val byMonth = plans.groupBy { it.date?.format(monthFmt) ?: "No day set" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .glass(CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = t.text) }
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Archive", color = t.text, style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Black))
                    Text(
                        "Plans that have been and gone",
                        color = t.dim,
                        style = TextStyle(fontSize = 14.sp),
                    )
                }
                if (plans.isNotEmpty()) Pill("Clear") { confirmClear = true }
            }
        }
        if (plans.isEmpty()) {
            item {
                Text(
                    "Nothing here yet. Plans land here once they've finished.",
                    color = t.dim,
                    style = TextStyle(fontSize = 14.sp),
                    modifier = Modifier.padding(top = 24.dp),
                )
            }
        }
        byMonth.forEach { (month, list) ->
            item(key = "month-$month") {
                Text(
                    month,
                    color = t.text,
                    style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            items(list, key = { it.id }) { PlanCard(it, actions, past = true) }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear the archive?") },
            text = { Text("This forgets every finished plan. Anything in your calendar stays there.") },
            confirmButton = {
                TextButton(onClick = {
                    plans.forEach { PlanStore.remove(it.id) }
                    confirmClear = false
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}
