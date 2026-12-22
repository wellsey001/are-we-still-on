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
        return endDateTime(plan.copy(date = date), eventHours)!!.atZone(zone).toInstant().toEpochMilli()
    }

    /** The plan's end: the end time you set (the next day if it's before the start), or start + event length. */
    fun endDateTime(plan: Plan, eventHours: Int = SettingsStore.settings.value.eventHours): LocalDateTime? {
        val date = plan.date ?: return null
        val time = plan.time ?: return null
        val start = LocalDateTime.of(date, time)
        val end = plan.end ?: return start.plusHours(eventHours.toLong())
        val sameDay = LocalDateTime.of(date, end)
        return if (sameDay.isAfter(start)) sameDay else sameDay.plusDays(1)
    }

    /** The end time to suggest when you're adding a plan to your calendar. */
    fun suggestedEnd(plan: Plan): java.time.LocalTime? = endDateTime(plan)?.toLocalTime()

    fun isOver(plan: Plan, now: Long = System.currentTimeMillis()): Boolean = now >= endsAt(plan)
}
