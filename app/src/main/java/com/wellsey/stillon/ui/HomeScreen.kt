package com.wellsey.stillon.ui

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wellsey.stillon.calendar.Calendars
import com.wellsey.stillon.data.Plan
import com.wellsey.stillon.data.PlanActions
import com.wellsey.stillon.data.PlanStore
import com.wellsey.stillon.data.PlanTiming
import com.wellsey.stillon.data.Review
import com.wellsey.stillon.data.Status
import com.wellsey.stillon.listen.ChatListener
import com.wellsey.stillon.notify.Notifier
import com.wellsey.stillon.ui.theme.LocalColors
import kotlinx.coroutines.launch
import java.time.LocalDate

/** A plan the app was asked to show, e.g. from tapping a notification. */
data class OpenRequest(val planId: Long, val addToCalendar: Boolean, val id: Long = System.nanoTime())

@Composable
fun HomeScreen(request: OpenRequest?, resumeCount: Int, onRequestHandled: () -> Unit) {
    val ctx = LocalContext.current
    val t = LocalColors.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val plans by PlanStore.plans.collectAsState()

    // Re-checked each time you come back to the app (e.g. from the notification access screen)
    val listening = remember(resumeCount) { ChatListener.isAllowed(ctx) }
    val canNotify = remember(resumeCount) {
        ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
    var notifyAsked by remember { mutableStateOf(false) }

    var settingsOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Pair<Plan, String?>?>(null) }
    var waitingForCalendar by remember { mutableStateOf<Plan?>(null) }
    var archiveOpen by remember { mutableStateOf(false) }
    var highlight by remember { mutableStateOf<Long?>(null) }

    fun toast(text: String) = scope.launch { snackbar.showSnackbar(text) }

    fun openCalendarApp(plan: Plan) {
        val i = Calendars.insertIntent(plan) ?: return
        try {
            ctx.startActivity(i)
            PlanActions.keep(plan)
        } catch (_: Exception) {
            toast("No calendar app found")
        }
    }

    val calendarPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val plan = waitingForCalendar?.let { PlanStore.get(it.id) }
        waitingForCalendar = null
        if (plan == null) return@rememberLauncherForActivityResult
        if (result.values.all { it } && PlanActions.addToCalendar(ctx, plan)) {
            Notifier.cancel(ctx, plan)
            toast("Added to your calendar")
        } else {
            openCalendarApp(plan)
        }
    }
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notifyAsked = true
    }

    /** Actually puts it in the calendar (asking for calendar access first if needed). */
    fun putInCalendar(plan: Plan) {
        when {
            !Calendars.hasPermission(ctx) -> {
                waitingForCalendar = plan
                calendarPermission.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
            }
            PlanActions.addToCalendar(ctx, plan) -> {
                Notifier.cancel(ctx, plan)
                toast("Added to your calendar")
            }
            else -> openCalendarApp(plan) // no calendar on the phone to add to
        }
    }

    /** "Add to calendar" first shows the details, so you can fix the times before it goes in. */
    fun addToCalendar(plan: Plan) {
        editing = plan to (if (plan.date == null) "Pick a day, then add it to your calendar." else CHECK_TIMES)
    }

    val actions = CardActions(
        keep = { PlanActions.keep(it); Notifier.cancel(ctx, it) },
        dismiss = { plan ->
            PlanActions.dismiss(ctx, plan)
            Notifier.cancel(ctx, plan)
            scope.launch {
                val r = snackbar.showSnackbar("Binned “${plan.title}”", actionLabel = "Undo", withDismissAction = true)
                if (r == SnackbarResult.ActionPerformed) PlanActions.undoDismiss(plan)
            }
        },
        addToCalendar = ::addToCalendar,
        removeFromCalendar = { PlanActions.removeFromCalendar(ctx, it); toast("Removed from your calendar") },
        edit = { editing = it to null },
        openChat = { plan ->
            val i = ctx.packageManager.getLaunchIntentForPackage(plan.pkg)
            if (i != null) ctx.startActivity(i) else toast("Couldn't open ${plan.source.label}")
        },
        stillOn = { PlanActions.setStatus(it, Status.On) },
        replaceClash = { plan ->
            Notifier.cancel(ctx, plan)
            if (PlanActions.replaceClash(ctx, plan)) toast("Replaced in your calendar")
            else toast("Couldn't change that event (it may be read-only). Try Ignore, or edit it in your calendar")
        },
        ignoreClash = { plan ->
            Notifier.cancel(ctx, plan)
            PlanActions.ignoreClash(plan)
            toast("Ignored. Nothing else for that time will be picked up")
        },
        // Deleting only clears the card: anything in your calendar stays there.
        // "Remove from calendar" (under More) is the only thing that takes an event out.
        delete = { plan ->
            PlanActions.delete(ctx, plan)
            Notifier.cancel(ctx, plan)
            if (plan.eventId != null) toast("Deleted. It's still in your calendar")
        },
    )

    // Tapped a notification
    LaunchedEffect(request?.id) {
        val r = request ?: return@LaunchedEffect
        val plan = PlanStore.get(r.planId)
        onRequestHandled()
        if (plan == null) return@LaunchedEffect
        settingsOpen = false
        archiveOpen = false
        highlight = plan.id
        if (r.addToCalendar) addToCalendar(plan)
    }

    BackHandler(enabled = settingsOpen || archiveOpen) { settingsOpen = false; archiveOpen = false }

    val today = LocalDate.now()
    val now = System.currentTimeMillis()
    // Finished plans (past their end time, not just past midnight) move to the Archive
    fun isPast(p: Plan) = PlanTiming.isOver(p, now)
    val visible = plans.filter { it.review != Review.Dismissed }
    val byWhen = compareBy<Plan>({ it.date ?: LocalDate.MAX }, { it.time }, { it.created })
    val fresh = visible.filter { it.review == Review.New && !isPast(it) }.sortedWith(byWhen)
    val upcoming = visible.filter { it.review == Review.Kept && !isPast(it) }.sortedWith(byWhen)
    val past = visible.filter { isPast(it) }.sortedByDescending { it.date ?: LocalDate.MIN }

    GlowBackground {
        if (settingsOpen) {
            SettingsScreen(resumeCount = resumeCount, onBack = { settingsOpen = false })
        } else if (archiveOpen) {
            ArchiveScreen(plans = past, actions = actions, onBack = { archiveOpen = false })
        } else {
            val listState = rememberLazyListState()
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(top = 12.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Wordmark(28)
                            Text(
                                subtitle(fresh.size, upcoming.size),
                                color = t.dim,
                                style = TextStyle(fontSize = 14.sp),
                            )
                        }
                        Box(
                            Modifier
                                .size(44.dp)
                                .glass(CircleShape)
                                .clickable { settingsOpen = true },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.Settings, "Settings", tint = t.text) }
                    }
                }

                if (!listening || (!canNotify && !notifyAsked)) {
                    item {
                        SetupCard(
                            listening = listening,
                            canNotify = canNotify,
                            onNotify = { notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        )
                    }
                }

                if (fresh.isEmpty() && upcoming.isEmpty()) {
                    item { EmptyCard(listening, onTry = { settingsOpen = true }) }
                }

                if (fresh.isNotEmpty()) {
                    item { SectionTitle("Just spotted", fresh.size) }
                    items(fresh, key = { it.id }) { PlanCard(it, actions, highlight = it.id == highlight) }
                }
                if (upcoming.isNotEmpty()) {
                    item { SectionTitle("Coming up", upcoming.size) }
                    items(upcoming, key = { it.id }) { PlanCard(it, actions, highlight = it.id == highlight) }
                }
                if (past.isNotEmpty()) {
                    item {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .glass()
                                .clickable { archiveOpen = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Archive, null, tint = t.dim, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.size(10.dp))
                            Text(
                                "Archive",
                                color = t.text,
                                style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                if (past.size == 1) "1 plan" else "${past.size} plans",
                                color = t.faint,
                                style = TextStyle(fontSize = 14.sp),
                            )
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = t.faint)
                        }
                    }
                }
                item {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Shield, null, tint = t.faint, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("No internet access. Your chats stay on this phone.", color = t.faint, style = TextStyle(fontSize = 12.sp))
                    }
                }
            }
            // Scroll to a plan opened from a notification
            LaunchedEffect(highlight) {
                val id = highlight ?: return@LaunchedEffect
                val ordered = fresh + upcoming
                val index = ordered.indexOfFirst { it.id == id }
                if (index >= 0) {
                    val headerRows = 1 + (if (!listening || (!canNotify && !notifyAsked)) 1 else 0)
                    val sectionRows = if (index < fresh.size) 1 else (if (fresh.isNotEmpty()) 2 else 1)
                    listState.animateScrollToItem(headerRows + sectionRows + index)
                }
            }
        }

        SnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(16.dp),
        )
    }

    editing?.let { (plan, message) ->
        val forCalendar = message != null
        EditDialog(
            plan = plan,
            message = message?.takeIf { it != CHECK_TIMES },
            forCalendar = forCalendar,
            onDismiss = { editing = null },
            onSave = { d ->
                PlanActions.edit(ctx, plan) {
                    it.copy(
                        title = d.title, date = d.date, time = d.time, end = d.end, place = d.place,
                        review = if (it.review == Review.New) Review.Kept else it.review,
                    )
                }
                editing = null
                if (forCalendar && d.date != null) PlanStore.get(plan.id)?.let { putInCalendar(it) }
            },
        )
    }
}

/** Marks the edit dialog as the "check before adding to your calendar" step, with no extra message. */
private const val CHECK_TIMES = "\u0000check"

private fun subtitle(fresh: Int, upcoming: Int): String = when {
    fresh == 0 && upcoming == 0 -> "Listening out for plans"
    fresh == 0 -> "$upcoming coming up"
    else -> "$fresh new, $upcoming coming up"
}

@Composable
private fun SectionTitle(text: String, count: Int, modifier: Modifier = Modifier) {
    val t = LocalColors.current
    Row(modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = t.text, style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold))
        Spacer(Modifier.size(8.dp))
        Text("$count", color = t.faint, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetupCard(listening: Boolean, canNotify: Boolean, onNotify: () -> Unit) {
    val ctx = LocalContext.current
    val t = LocalColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .glass(fill = t.accent.copy(alpha = 0.14f))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Let me read your chats", color = t.text, style = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold))
        Text(
            "Are We Still On? reads WhatsApp, Instagram, Messenger and text notifications (plus Telegram, Signal and Discord) as they arrive and picks out plans. " +
                "It can't see messages from before you switch it on, and nothing leaves your phone.",
            color = t.dim,
            style = TextStyle(fontSize = 14.sp),
        )
        Step(1, "Allow notification access", done = listening) {
            val direct = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(
                    Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    ComponentName(ctx, ChatListener::class.java).flattenToString(),
                )
            try {
                ctx.startActivity(direct)
            } catch (_: Exception) {
                ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }
        if (!listening) {
            Text(
                "Switch greyed out, or a “Restricted setting” message? Android blocks this for apps installed from a " +
                    "download. Open App info, tap ⋮ at the top, choose Allow restricted settings, then try again.",
                color = t.faint,
                style = TextStyle(fontSize = 12.sp),
            )
            FlowRow {
                Pill("Open App info") {
                    ctx.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
                    )
                }
            }
        }
        Step(2, "Allow notifications, so I can tell you when I spot a plan", done = canNotify, onClick = onNotify)
    }
}

@Composable
private fun Step(n: Int, text: String, done: Boolean, onClick: () -> Unit) {
    val t = LocalColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .glass()
            .clickable(enabled = !done, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (done) {
            Icon(Icons.Rounded.CheckCircle, null, tint = t.good, modifier = Modifier.size(22.dp))
        } else {
            Box(
                Modifier
                    .size(22.dp)
                    .glass(CircleShape, fill = t.accent),
                contentAlignment = Alignment.Center,
            ) { Text("$n", color = t.onAccent, style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold)) }
        }
        Spacer(Modifier.size(12.dp))
        Text(
            text,
            color = if (done) t.dim else t.text,
            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
        )
    }
}

@Composable
private fun EmptyCard(listening: Boolean, onTry: () -> Unit) {
    val t = LocalColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .glass()
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("🦗", style = TextStyle(fontSize = 40.sp))
        Text("No plans yet", color = t.text, style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold))
        Text(
            if (listening) "Your mates are being suspiciously quiet. When someone says “drinks Friday at 7?”, it'll show up here."
            else "Once notification access is on, plans like “drinks Friday at 7?” will show up here.",
            color = t.dim,
            style = TextStyle(fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
        )
        Spacer(Modifier.height(4.dp))
        Pill("Try a message", primary = true, onClick = onTry)
    }
}
