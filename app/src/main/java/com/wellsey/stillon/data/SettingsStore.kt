package com.wellsey.stillon.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class Settings(
    /** Chat apps you've switched off. Everything is read unless it's in here. */
    val off: Set<Source> = emptySet(),
    /** Notify as soon as a new plan is spotted. */
    val notifyNew: Boolean = true,
    /** Notify when a plan changes or might be off. */
    val notifyChanges: Boolean = true,
    /** The calendar plans go into; -1 means the phone's main calendar. */
    val calendarId: Long = -1,
    /** How long calendar events last when a plan has a time. */
    val eventHours: Int = 2,
    /** Hours before a plan to ask "are we still on?"; 0 means no reminders. */
    val reminderHours: Int = 3,
) {
    fun watches(source: Source) = source !in off
}

object SettingsStore {
    private var prefs: SharedPreferences? = null
    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
        prefs = p
        val d = Settings()
        _settings.value = Settings(
            off = p.getStringSet("off", null).orEmpty()
                .mapNotNull { n -> Source.entries.firstOrNull { it.name == n } }.toSet(),
            notifyNew = p.getBoolean("notifyNew", d.notifyNew),
            notifyChanges = p.getBoolean("notifyChanges", d.notifyChanges),
            calendarId = p.getLong("calendarId", d.calendarId),
            eventHours = p.getInt("eventHours", d.eventHours),
            reminderHours = p.getInt("reminderHours", d.reminderHours),
        )
    }

    fun update(change: (Settings) -> Settings) {
        val s = change(_settings.value)
        _settings.value = s
        prefs?.edit()
            ?.putStringSet("off", s.off.map { it.name }.toSet())
            ?.putBoolean("notifyNew", s.notifyNew)
            ?.putBoolean("notifyChanges", s.notifyChanges)
            ?.putLong("calendarId", s.calendarId)
            ?.putInt("eventHours", s.eventHours)
            ?.putInt("reminderHours", s.reminderHours)
            ?.apply()
    }
}
