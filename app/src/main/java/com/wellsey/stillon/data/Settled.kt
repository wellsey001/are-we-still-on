package com.wellsey.stillon.data

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs

/**
 * Days and times you've already decided about ("replace" or "ignore" when a plan clashed with
 * your calendar). Anything else found for the same time is ignored.
 */
object Settled {
    private var prefs: SharedPreferences? = null
    private val slots = mutableSetOf<String>()

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.getSharedPreferences("settled", Context.MODE_PRIVATE)
        prefs = p
        val today = LocalDate.now()
        // Forget anything that's been and gone
        slots += p.getStringSet("slots", emptySet()).orEmpty().filter { key ->
            runCatching { !LocalDate.parse(key.substringBefore('|')).isBefore(today) }.getOrDefault(false)
        }
    }

    fun settle(date: LocalDate?, time: LocalTime?) {
        if (date == null) return
        synchronized(slots) {
            slots += "$date|${time ?: "*"}"
            prefs?.edit()?.putStringSet("slots", slots.toSet())?.apply()
        }
    }

    /** True if you've already decided about this day and time (within an hour either way). */
    fun isSettled(date: LocalDate?, time: LocalTime?): Boolean {
        if (date == null) return false
        return synchronized(slots) {
            slots.any { key ->
                val d = key.substringBefore('|')
                val t = key.substringAfter('|')
                d == date.toString() && (t == "*" || time == null || sameTime(LocalTime.parse(t), time))
            }
        }
    }

    /** Within an hour of each other: "5:30" and "about 6" are the same plan. */
    fun sameTime(a: LocalTime, b: LocalTime): Boolean = abs(a.toSecondOfDay() - b.toSecondOfDay()) <= 3600
}
