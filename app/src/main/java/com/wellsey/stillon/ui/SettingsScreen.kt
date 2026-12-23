package com.wellsey.stillon.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wellsey.stillon.calendar.Calendars
import com.wellsey.stillon.data.Format
import com.wellsey.stillon.data.MyWordStore
import com.wellsey.stillon.data.PlanStore
import com.wellsey.stillon.data.SettingsStore
import com.wellsey.stillon.data.Source
import com.wellsey.stillon.detect.Cues
import com.wellsey.stillon.detect.PlanDetector
import com.wellsey.stillon.listen.ChatListener
import com.wellsey.stillon.notify.Reminders
import com.wellsey.stillon.ui.theme.LocalColors
import com.wellsey.stillon.ui.theme.ThemeChoice
import com.wellsey.stillon.ui.theme.ThemeStore
import java.time.LocalDateTime

private const val RELEASES_URL = "https://github.com/wellsey001/are-we-still-on/releases/latest"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(resumeCount: Int, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val t = LocalColors.current
    val s by SettingsStore.settings.collectAsState()
    val theme by ThemeStore.choice.collectAsState()
    var calendarTick by remember { mutableIntStateOf(0) }
    val calendarOk = remember(resumeCount, calendarTick) { Calendars.hasPermission(ctx) }
    val calendars = remember(resumeCount, calendarTick) { Calendars.list(ctx) }
    val listening = remember(resumeCount) { ChatListener.isAllowed(ctx) }
    var confirmClear by remember { mutableStateOf(false) }

    val calendarPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        calendarTick++
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .glass(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = t.text) }
            Spacer(Modifier.size(12.dp))
            Text("Settings", color = t.text, style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Black))
        }

        com.wellsey.stillon.SeasonalSetting()

        Section("Try a message") { Tester() }

        Section("My words") { MyWordsSection() }

        Section("Chats to read") {
            Source.entries.forEach { src ->
                Toggle(src.label, src.blurb, s.watches(src)) { v ->
                    SettingsStore.update { it.copy(off = if (v) it.off - src else it.off + src) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (listening) "Notification access is on" else "Notification access is off, so nothing is being read",
                    color = if (listening) t.good else t.bad,
                    style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f),
                )
                Pill("Change") { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            }
        }

        Section("Tell me when") {
            Toggle("A plan is spotted", "With buttons to add it to your calendar or bin it", s.notifyNew) { v ->
                SettingsStore.update { it.copy(notifyNew = v) }
            }
            Toggle("A plan changes or might be off", "“Make it 8 instead”, “can't make it, sorry”", s.notifyChanges) { v ->
                SettingsStore.update { it.copy(notifyChanges = v) }
            }
            Text("Remind me on the day: “are we still on?”", color = t.dim, style = TextStyle(fontSize = 13.sp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Off", 1 to "1 hour before", 2 to "2 hours", 3 to "3 hours", 5 to "5 hours").forEach { (h, label) ->
                    Pill(label, primary = s.reminderHours == h) {
                        SettingsStore.update { it.copy(reminderHours = h) }
                        Reminders.sync(ctx)
                    }
                }
            }
            Text(
                "For plans you've kept or added to your calendar. Plans with no time get theirs at 10am.",
                color = t.faint,
                style = TextStyle(fontSize = 12.sp),
            )
        }

        Section("Calendar") {
            if (!calendarOk) {
                Text(
                    "Allow calendar access and “Add to calendar” works in one tap, from here or from the notification. " +
                        "Plans show up in Sundial or any other calendar app.",
                    color = t.dim,
                    style = TextStyle(fontSize = 14.sp),
                )
                FlowRow {
                    Pill("Allow calendar access", primary = true) {
                        calendarPermission.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
                    }
                }
            } else if (calendars.isEmpty()) {
                Text("There's no calendar on this phone to add to. Plans will open in your calendar app instead.", color = t.dim, style = TextStyle(fontSize = 14.sp))
            } else {
                Text("Add plans to", color = t.dim, style = TextStyle(fontSize = 13.sp))
                val chosen = Calendars.chosen(ctx)?.id
                calendars.forEach { cal ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .glass(fill = if (cal.id == chosen) t.accent.copy(alpha = 0.16f) else t.card)
                            .clickable { SettingsStore.update { it.copy(calendarId = cal.id) } }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(12.dp)
                                .background(Color(cal.color), CircleShape)
                        )
                        Spacer(Modifier.size(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(cal.name, color = t.text, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                            if (cal.account.isNotBlank() && cal.account != cal.name) {
                                Text(cal.account, color = t.faint, style = TextStyle(fontSize = 12.sp))
                            }
                        }
                        if (cal.id == chosen) Text("✓", color = t.accent, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold))
                    }
                }
            }
            Text("Events last", color = t.dim, style = TextStyle(fontSize = 13.sp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 2, 3, 4).forEach { h ->
                    Pill(if (h == 1) "1 hour" else "$h hours", primary = s.eventHours == h) {
                        SettingsStore.update { it.copy(eventHours = h) }
                    }
                }
            }
        }

        Section("Look") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeChoice.entries.forEach { c -> Pill(c.label, primary = theme == c) { ThemeStore.set(c) } }
            }
            var opening by remember { mutableStateOf(com.wellsey.stillon.Opening.isOn(ctx)) }
            Toggle("Opening animation", "Plays when you open the app", opening) {
                opening = it
                com.wellsey.stillon.Opening.setOn(ctx, it)
            }
        }

        Section("Tidy up") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Forget binned plans") { PlanStore.clearDismissed() }
                Pill("Forget everything") { confirmClear = true }
            }
        }

        Section("Updates") {
            val version = remember {
                try {
                    ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName
                } catch (_: Exception) {
                    null
                }
            }
            Text(
                "You have version ${version ?: "unknown"}. This opens the latest release on GitHub: if its number is " +
                    "higher, tap AreWeStillOn.apk there to update. The app itself never goes online.",
                color = t.dim,
                style = TextStyle(fontSize = 14.sp),
            )
            FlowRow {
                Pill("Check for updates", Icons.AutoMirrored.Rounded.OpenInNew, primary = true) {
                    try {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES_URL)))
                    } catch (_: Exception) {
                    }
                }
            }
        }

        Text(
            "Are We Still On? has no internet permission, so it can't send your messages anywhere. " +
                "It keeps the plans it finds (and a few words from the messages around them) on this phone only.",
            color = t.faint,
            style = TextStyle(fontSize = 12.sp),
            modifier = Modifier.padding(bottom = 24.dp),
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Forget every plan?") },
            text = { Text("This clears the list. Events already in your calendar stay there.") },
            confirmButton = { TextButton(onClick = { PlanStore.clearAll(); confirmClear = false }) { Text("Forget them") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    val t = LocalColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .glass()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, color = t.text, style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold))
        content()
    }
}

@Composable
private fun Toggle(title: String, subtitle: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val t = LocalColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!on) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = t.text, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
            Text(subtitle, color = t.faint, style = TextStyle(fontSize = 12.sp))
        }
        Switch(
            checked = on,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = t.accent, checkedThumbColor = t.onAccent),
        )
    }
}

/** Type a message and see what the rules make of it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Tester() {
    val t = LocalColors.current
    var text by remember { mutableStateOf("") }
    val myWords by MyWordStore.words.collectAsState()
    Text(
        "Type something a mate might send and see what I make of it.",
        color = t.dim,
        style = TextStyle(fontSize = 14.sp),
    )
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        placeholder = { Text("fancy a pint friday, half 7 at the Crown?") },
        modifier = Modifier.fillMaxWidth(),
    )
    if (text.isNotBlank()) {
        val sentAt = LocalDateTime.now()
        val cues = PlanDetector.read(text, sentAt.toLocalDate(), myWords)
        val (date, time) = PlanDetector.resolve(cues, sentAt)
        val verdictColor = if (cues.isPlan) t.good else t.warn
        Text(verdict(cues), color = verdictColor, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (date != null) Tag("Day: ${Format.day(date)}" + (cues.dateWords?.let { " (“$it”)" } ?: ""), t.accent)
            if (time != null) Tag("Time: ${Format.time(time)}" + (cues.timeWords?.let { " (“$it”)" } ?: ""), t.accent)
            cues.activity?.let { Tag("What: $it", t.accent) }
            cues.place?.let { Tag("Where: ${Format.place(it, "Them", true)}", t.accent) }
            if (cues.planWords) Tag("Plan words", t.good)
            if (cues.change) Tag("Change words", t.warn)
            if (cues.cancel) Tag("Call-off words", t.bad)
            if (cues.confirm) Tag("Yes words", t.good)
            if (cues.past) Tag("About the past", t.bad)
            if (cues.automated) Tag("Automated text", t.bad)
            if (cues.ignored) Tag("One of your never-a-plan words", t.bad)
        }
        Spacer(Modifier.height(2.dp))
    }
}

private fun verdict(c: Cues): String = when {
    c.isPlan -> "Yep, that's a plan 🎉"
    c.automated -> "Looks like an automated text, so I'd ignore it"
    c.ignored -> "You've told me messages with that word are never plans"
    c.cancel -> "That's a call-off. If there's a plan in that chat, I'd mark it as might be off"
    c.past -> "That's about something that already happened"
    !c.hasWhen && !c.hasWhat -> "Not a plan: no day, time or anything to do"
    !c.hasWhen -> "Nearly: I need a day or a time. If one comes in the next message, I'll put them together"
    else -> "Nearly: I need something to do (drinks, dinner…) or plan words (let's, fancy, meet…). I'll check the message before it too"
}
