package com.wellsey.stillon.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.wellsey.stillon.MainActivity
import com.wellsey.stillon.R
import com.wellsey.stillon.calendar.Calendars
import com.wellsey.stillon.data.Format
import com.wellsey.stillon.data.Plan
import com.wellsey.stillon.data.PlanTiming

object Notifier {
    private const val NEW = "new_plans"
    private const val CHANGES = "plan_changes"
    private const val REMINDERS = "plan_reminders"

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(NEW, "Plans spotted", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "When a plan turns up in one of your chats"
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANGES, "Changes and call-offs", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "When a plan moves, or someone can't make it"
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(REMINDERS, "Reminders on the day", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "A nudge a few hours before a plan: are we still on?"
            }
        )
    }

    fun idFor(plan: Plan): Int = (plan.id xor (plan.id ushr 32)).toInt()

    /** "Plan spotted: Drinks with Dave". */
    fun newPlan(ctx: Context, plan: Plan) {
        val details = listOfNotNull(Format.whenOf(plan), plan.place?.let { "at $it" }).joinToString(" · ")
        val quote = plan.lines.lastOrNull()?.let { "${it.sender}: “${it.text}”" }
        val b = base(ctx, NEW, plan)
            .setContentTitle("Plan spotted: ${plan.title}")
            .setContentText(details)
            .setStyle(NotificationCompat.BigTextStyle().bigText(listOfNotNull(details, quote).joinToString("\n")))
        if (plan.date != null) b.addAction(0, "Add to calendar", addIntent(ctx, plan))
        b.addAction(0, "Nah", broadcast(ctx, plan, PlanActionReceiver.DISMISS))
        post(ctx, plan, b)
    }

    /** "Change of plan: Drinks with Dave — now Fri 11 Dec · 8pm". */
    fun changed(ctx: Context, plan: Plan, was: String) {
        val now = Format.whenOf(plan)
        val b = base(ctx, CHANGES, plan)
            .setContentTitle("Change of plan: ${plan.title}")
            .setContentText("Now $now (was $was)")
        if (plan.review == com.wellsey.stillon.data.Review.New && plan.date != null) {
            b.addAction(0, "Add to calendar", addIntent(ctx, plan))
        }
        post(ctx, plan, b)
    }

    /** "Are we still on? Drinks with Dave might be off". */
    fun mightBeOff(ctx: Context, plan: Plan, sender: String, text: String) {
        val b = base(ctx, CHANGES, plan)
            .setContentTitle("Are we still on? 🤔")
            .setContentText("${plan.title} might be off")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("${plan.title} (${Format.whenOf(plan)}) might be off.\n$sender: “$text”")
            )
        if (plan.eventId != null) b.addAction(0, "Remove from calendar", broadcast(ctx, plan, PlanActionReceiver.UNCALENDAR))
        b.addAction(0, "It's still on", broadcast(ctx, plan, PlanActionReceiver.STILL_ON))
        post(ctx, plan, b)
    }

    /** "Already in your calendar: Nando's at 5:30pm. Replace it, or ignore this plan?" */
    fun clash(ctx: Context, plan: Plan) {
        val c = plan.clash ?: return
        val whenText = clashTime(c)
        val b = base(ctx, NEW, plan)
            .setContentTitle("Already in your calendar ${Format.whenOf(plan)}")
            .setContentText("“${c.title}”$whenText. Replace it with ${plan.title}?")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "You've already got “${c.title}”$whenText.\nNew from ${plan.chat}: ${plan.title}." +
                        "\nReplace the calendar event, or ignore this plan?"
                )
            )
            .addAction(0, "Replace", broadcast(ctx, plan, PlanActionReceiver.REPLACE))
            .addAction(0, "Ignore", broadcast(ctx, plan, PlanActionReceiver.IGNORE))
        post(ctx, plan, b)
    }

    fun clashTime(c: com.wellsey.stillon.data.Clash): String {
        if (c.allDay) return ""
        val t = java.time.Instant.ofEpochMilli(c.start).atZone(java.time.ZoneId.systemDefault()).toLocalTime()
        return " at ${Format.time(t)}"
    }

    /** "Jo can't make Drinks with Lads" (group plans, someone other than the organiser). */
    fun droppedOut(ctx: Context, plan: Plan, sender: String, text: String) {
        val coming = plan.people.filterValues { it == com.wellsey.stillon.data.Rsvp.In }.keys
        val b = base(ctx, CHANGES, plan)
            .setContentTitle("$sender can't make ${plan.title}")
            .setContentText(if (coming.isEmpty()) "“$text”" else "Still coming: ${coming.joinToString(", ")}")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "“$text”" + if (coming.isEmpty()) "" else "\nStill coming: ${coming.joinToString(", ")}"
                )
            )
        post(ctx, plan, b)
    }

    /** "Are we still on? Drinks with Dave at 8pm". */
    fun reminder(ctx: Context, plan: Plan) {
        val details = listOfNotNull(Format.whenOf(plan), plan.place?.let { "at $it" }).joinToString(" · ")
        val coming = plan.people.filterValues { it == com.wellsey.stillon.data.Rsvp.In }.keys
        val b = base(ctx, REMINDERS, plan)
            .setContentTitle("Are we still on? ${plan.title}")
            .setContentText(details)
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    details + if (coming.isEmpty()) "" else "\nComing: ${coming.joinToString(", ")}"
                )
            )
        ctx.packageManager.getLaunchIntentForPackage(plan.pkg)?.let { chat ->
            val pi = PendingIntent.getActivity(
                ctx, idFor(plan) * 16 + 7, chat, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            b.addAction(0, "Open ${plan.source.label}", pi)
        }
        b.addAction(0, "It's off", broadcast(ctx, plan, PlanActionReceiver.CALL_OFF))
        post(ctx, plan, b)
    }

    fun cancel(ctx: Context, plan: Plan) = NotificationManagerCompat.from(ctx).cancel(idFor(plan))

    private fun base(ctx: Context, channel: String, plan: Plan) =
        NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_stat_plan)
            .setColor(0xFFFF7A59.toInt())
            .setAutoCancel(true)
            .setSubText(plan.source.label)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setContentIntent(openIntent(ctx, plan, null))
            .also { b ->
                // Clears itself from the notification shade once the plan's finished
                val left = PlanTiming.endsAt(plan) - System.currentTimeMillis()
                if (left > 0) b.setTimeoutAfter(left)
            }

    private fun post(ctx: Context, plan: Plan, b: NotificationCompat.Builder) {
        if (ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        try {
            NotificationManagerCompat.from(ctx).notify(idFor(plan), b.build())
        } catch (_: SecurityException) {
        }
    }

    /**
     * "Add to calendar" works straight from the notification when calendar access is allowed.
     * Otherwise it opens the app, which asks for access first.
     */
    private fun addIntent(ctx: Context, plan: Plan): PendingIntent =
        if (Calendars.hasPermission(ctx)) broadcast(ctx, plan, PlanActionReceiver.ADD)
        else openIntent(ctx, plan, MainActivity.ACTION_ADD)

    private fun openIntent(ctx: Context, plan: Plan, action: String?): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(MainActivity.EXTRA_PLAN, plan.id)
            .putExtra(MainActivity.EXTRA_ACTION, action)
        val code = idFor(plan) * 16 + (if (action == null) 0 else 1)
        return PendingIntent.getActivity(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun broadcast(ctx: Context, plan: Plan, action: String): PendingIntent {
        val i = Intent(ctx, PlanActionReceiver::class.java)
            .setAction(action)
            .putExtra(MainActivity.EXTRA_PLAN, plan.id)
        val code = idFor(plan) * 16 + 2 + PlanActionReceiver.ALL.indexOf(action)
        return PendingIntent.getBroadcast(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}
