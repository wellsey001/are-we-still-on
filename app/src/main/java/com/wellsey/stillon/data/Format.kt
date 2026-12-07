package com.wellsey.stillon.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object Format {
    private val dayFmt = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)
    private val longDayFmt = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.UK)

    /** "7pm", "7:30pm", "12pm". */
    fun time(t: LocalTime): String {
        val h = t.hour % 12
        val hour = if (h == 0) 12 else h
        val mins = if (t.minute == 0) "" else ":%02d".format(t.minute)
        return "$hour$mins${if (t.hour < 12) "am" else "pm"}"
    }

    /** "Today", "Tomorrow", "Fri 11 Dec". */
    fun day(d: LocalDate, today: LocalDate = LocalDate.now()): String = when (d) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        today.minusDays(1) -> "Yesterday"
        else -> d.format(dayFmt)
    }

    fun longDay(d: LocalDate): String = d.format(longDayFmt)

    /** "Today · 7:30pm", "Fri 11 Dec", or "No day yet". */
    fun whenOf(date: LocalDate?, time: LocalTime?): String {
        val parts = listOfNotNull(date?.let { day(it) }, time?.let { time(it) })
        return if (parts.isEmpty()) "No day yet" else parts.joinToString(" · ")
    }

    fun whenOf(p: Plan) = whenOf(p.date, p.time)

    /** Turns "mine" / "yours" / "ours" into something that makes sense on the card. */
    fun place(raw: String?, sender: String, fromMe: Boolean): String? = when (raw) {
        null -> null
        "mine" -> if (fromMe) "Your place" else "$sender's"
        "yours" -> if (fromMe) "Their place" else "Your place"
        "ours" -> if (fromMe) "Your place" else "$sender's"
        "town" -> "Town"
        else -> raw.replaceFirstChar { it.uppercase() }
    }
}
