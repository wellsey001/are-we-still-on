package com.wellsey.stillon.data

import java.time.LocalDateTime
import java.time.ZoneId

/** When a plan is over, so it can move to the Archive and its notifications can go. */
object PlanTiming {
    private const val DAY = 24L * 3600_000

    /**
     * When the plan finishes: its start plus the event length from Settings, the end of the day
     * for a plan with no time, or three days after it was found for a plan with no day.
     */
    fun endsAt(plan: Plan, eventHours: Int = SettingsStore.settings.value.eventHours): Long {
        val date = plan.date ?: return plan.created + 3 * DAY
        val zone = ZoneId.systemDefault()
        val time = plan.time ?: return date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return LocalDateTime.of(date, time).atZone(zone).toInstant().toEpochMilli() + eventHours * 3600_000L
    }

    fun isOver(plan: Plan, now: Long = System.currentTimeMillis()): Boolean = now >= endsAt(plan)
}
