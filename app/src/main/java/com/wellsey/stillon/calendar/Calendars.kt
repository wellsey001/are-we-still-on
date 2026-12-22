package com.wellsey.stillon.calendar

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.util.Log
import com.wellsey.stillon.data.Plan
import com.wellsey.stillon.data.SettingsStore
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Puts plans in the phone's calendar, so they show up in Sundial, Google Calendar
 * or whichever calendar app you use.
 */
object Calendars {
    data class Cal(val id: Long, val name: String, val account: String, val color: Int, val primary: Boolean)

    fun hasPermission(ctx: Context): Boolean =
        ctx.checkSelfPermission(Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED &&
            ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Calendars you can add events to. */
    fun list(ctx: Context): List<Cal> {
        if (!hasPermission(ctx)) return emptyList()
        val out = mutableListOf<Cal>()
        try {
            ctx.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                arrayOf(
                    CalendarContract.Calendars._ID,
                    CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                    CalendarContract.Calendars.ACCOUNT_NAME,
                    CalendarContract.Calendars.CALENDAR_COLOR,
                    CalendarContract.Calendars.IS_PRIMARY,
                ),
                "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ? AND ${CalendarContract.Calendars.VISIBLE} = 1",
                arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString()),
                null,
            )?.use { c ->
                while (c.moveToNext()) {
                    out += Cal(
                        id = c.getLong(0),
                        name = c.getString(1) ?: "Calendar",
                        account = c.getString(2) ?: "",
                        color = c.getInt(3),
                        primary = c.getInt(4) == 1,
                    )
                }
            }
        } catch (e: Exception) {
            Log.w("StillOn", "Couldn't list calendars", e)
        }
        return out
    }

    /** The calendar chosen in Settings, or the phone's main one. */
    fun chosen(ctx: Context): Cal? {
        val all = list(ctx)
        val wanted = SettingsStore.settings.value.calendarId
        return all.firstOrNull { it.id == wanted } ?: all.firstOrNull { it.primary } ?: all.firstOrNull()
    }

    /** Adds the plan as an event and returns its id, or null if it couldn't. */
    fun add(ctx: Context, plan: Plan): Long? {
        val cal = chosen(ctx) ?: return null
        val values = eventValues(plan) ?: return null
        values.put(CalendarContract.Events.CALENDAR_ID, cal.id)
        return try {
            ctx.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)?.let { ContentUris.parseId(it) }
        } catch (e: Exception) {
            Log.w("StillOn", "Couldn't add event", e)
            null
        }
    }

    /** Moves the plan's event to the plan's new day and time. */
    fun update(ctx: Context, plan: Plan): Boolean {
        val id = plan.eventId ?: return false
        if (!hasPermission(ctx)) return false
        val values = eventValues(plan) ?: return false
        return try {
            ctx.contentResolver.update(
                ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id), values, null, null,
            ) > 0
        } catch (e: Exception) {
            Log.w("StillOn", "Couldn't update event", e)
            false
        }
    }

    fun delete(ctx: Context, eventId: Long): Boolean {
        if (!hasPermission(ctx)) return false
        return try {
            ctx.contentResolver.delete(
                ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId), null, null,
            ) > 0
        } catch (e: Exception) {
            false
        }
    }

    /**
     * An event already in your calendar overlapping the plan's time (or, for a plan with no time,
     * an all-day event that day). Events this app made for other plans don't count.
     */
    fun findClash(ctx: Context, plan: Plan, ownEvents: Set<Long>): com.wellsey.stillon.data.Clash? {
        if (!hasPermission(ctx)) return null
        val date = plan.date ?: return null
        val (start, end, allDay) = times(plan, date)
        // Look an hour either side of a timed plan
        val from = if (allDay) start else start - 3600_000L
        val to = if (allDay) end else end + 3600_000L
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, from)
            ContentUris.appendId(it, to)
        }.build()
        return try {
            ctx.contentResolver.query(
                uri,
                arrayOf(
                    CalendarContract.Instances.EVENT_ID,
                    CalendarContract.Instances.TITLE,
                    CalendarContract.Instances.BEGIN,
                    CalendarContract.Instances.ALL_DAY,
                ),
                null, null, "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val eventAllDay = c.getInt(3) == 1
                    if (id in ownEvents) continue
                    // A timed plan only clashes with timed events; a plan with no time only with all-day ones
                    if (eventAllDay != allDay) continue
                    return@use com.wellsey.stillon.data.Clash(id, c.getString(1) ?: "(No title)", c.getLong(2), eventAllDay)
                }
                null
            }
        } catch (e: Exception) {
            Log.w("StillOn", "Couldn't check the calendar", e)
            null
        }
    }

    /** Replaces an existing event's details with the plan's. Returns false if it can't be changed. */
    fun overwrite(ctx: Context, eventId: Long, plan: Plan): Boolean {
        if (!hasPermission(ctx)) return false
        val values = eventValues(plan) ?: return false
        return try {
            ctx.contentResolver.update(
                ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId), values, null, null,
            ) > 0
        } catch (e: Exception) {
            Log.w("StillOn", "Couldn't replace event", e)
            false
        }
    }

    /** Opens your calendar app with the plan filled in, for when this app can't add it itself. */
    fun insertIntent(plan: Plan): Intent? {
        val date = plan.date ?: return null
        val (start, end, allDay) = times(plan, date)
        return Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.Events.TITLE, plan.title)
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end)
            .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, allDay)
            .putExtra(CalendarContract.Events.EVENT_LOCATION, plan.place ?: "")
            .putExtra(CalendarContract.Events.DESCRIPTION, description(plan))
    }

    private fun eventValues(plan: Plan): ContentValues? {
        val date = plan.date ?: return null
        val (start, end, allDay) = times(plan, date)
        return ContentValues().apply {
            put(CalendarContract.Events.TITLE, plan.title)
            put(CalendarContract.Events.DTSTART, start)
            put(CalendarContract.Events.DTEND, end)
            put(CalendarContract.Events.ALL_DAY, if (allDay) 1 else 0)
            put(CalendarContract.Events.EVENT_TIMEZONE, if (allDay) "UTC" else ZoneId.systemDefault().id)
            put(CalendarContract.Events.EVENT_LOCATION, plan.place ?: "")
            put(CalendarContract.Events.DESCRIPTION, description(plan))
        }
    }

    private fun times(plan: Plan, date: java.time.LocalDate): Triple<Long, Long, Boolean> {
        val time = plan.time
        return if (time == null) {
            // All-day events are stored as UTC midnights
            val start = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            Triple(start, start + 24L * 3600_000, true)
        } else {
            val zone = ZoneId.systemDefault()
            val start = LocalDateTime.of(date, time).atZone(zone).toInstant().toEpochMilli()
            val end = com.wellsey.stillon.data.PlanTiming.endDateTime(plan.copy(date = date))!!
                .atZone(zone).toInstant().toEpochMilli()
            Triple(start, end, false)
        }
    }

    private fun description(plan: Plan): String {
        val quotes = plan.lines.joinToString("\n") { "${it.sender}: “${it.text}”" }
        return "From your ${plan.source.label} chat with ${plan.chat}:\n$quotes\n\nAdded by Are We Still On?"
    }
}
