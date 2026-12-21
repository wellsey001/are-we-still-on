package com.wellsey.stillon.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.wellsey.stillon.data.Plan
import com.wellsey.stillon.data.PlanStore
import com.wellsey.stillon.data.PlanTiming
import com.wellsey.stillon.data.Review
import com.wellsey.stillon.data.SettingsStore
import com.wellsey.stillon.data.Status
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * "Are we still on?" a few hours before each plan you've kept. Alarms are worked out again
 * whenever plans change, when the app starts and after the phone restarts, so a plan that
 * moves gets its reminder moved too.
 */
object Reminders {
    private const val EXTRA_PLAN = "plan"
    private const val EXTRA_AT = "at"

    /** When the reminder for [plan] should go off, or null if it shouldn't have one. */
    fun timeFor(plan: Plan, hoursBefore: Int): Long? {
        if (hoursBefore <= 0) return null
        if (plan.review != Review.Kept && plan.eventId == null) return null
        if (plan.status == Status.Off) return null
        val date = plan.date ?: return null
        val zone = ZoneId.systemDefault()
        return if (plan.time != null) {
            LocalDateTime.of(date, plan.time).atZone(zone).toInstant().toEpochMilli() - hoursBefore * 3600_000L
        } else {
            // No time: mid-morning on the day
            LocalDateTime.of(date, LocalTime.of(10, 0)).atZone(zone).toInstant().toEpochMilli()
        }
    }

    fun sync(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val hours = SettingsStore.settings.value.reminderHours
        val now = System.currentTimeMillis()
        for (plan in PlanStore.plans.value) {
            if (PlanTiming.isOver(plan, now)) Notifier.cancel(ctx, plan)
            val at = timeFor(plan, hours)
            val pi = intent(ctx, plan, at ?: 0L)
            if (at == null || at <= now || plan.remindedFor == at) {
                am.cancel(pi)
            } else {
                // A 10-minute window doesn't need the "exact alarms" permission and saves battery
                am.setWindow(AlarmManager.RTC_WAKEUP, at, 10 * 60_000L, pi)
            }
        }
    }

    private fun intent(ctx: Context, plan: Plan, at: Long): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java)
            .setAction("com.wellsey.stillon.REMIND")
            .putExtra(EXTRA_PLAN, plan.id)
            .putExtra(EXTRA_AT, at)
        return PendingIntent.getBroadcast(
            ctx, Notifier.idFor(plan), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** Fires the reminder, if the plan still wants this one. */
    internal fun fire(ctx: Context, intent: Intent) {
        val plan = PlanStore.get(intent.getLongExtra(EXTRA_PLAN, -1)) ?: return
        val at = intent.getLongExtra(EXTRA_AT, -1)
        val expected = timeFor(plan, SettingsStore.settings.value.reminderHours) ?: return
        // The plan moved since this alarm was set: the new alarm will handle it
        if (expected != at || plan.remindedFor == at) return
        PlanStore.update(plan.id) { it.copy(remindedFor = at) }
        Notifier.reminder(ctx, plan)
    }
}

/** Reminder alarms, plus putting them back after the phone restarts or the app updates. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            "com.wellsey.stillon.REMIND" -> Reminders.fire(ctx, intent)
            else -> Reminders.sync(ctx) // boot, time change, app updated
        }
    }
}
