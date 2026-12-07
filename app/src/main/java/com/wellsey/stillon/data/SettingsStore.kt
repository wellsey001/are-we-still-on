package com.wellsey.stillon.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class Settings(
    val whatsApp: Boolean = true,
    val messenger: Boolean = true,
    val sms: Boolean = true,
    /** Notify as soon as a new plan is spotted. */
    val notifyNew: Boolean = true,
    /** Notify when a plan changes or might be off. */
    val notifyChanges: Boolean = true,
    /** The calendar plans go into; -1 means the phone's main calendar. */
    val calendarId: Long = -1,
    /** How long calendar events last when a plan has a time. */
    val eventHours: Int = 2,
) {
    fun watches(source: Source) = when (source) {
        Source.WhatsApp -> whatsApp
        Source.Messenger -> messenger
        Source.SMS -> sms
    }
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
            whatsApp = p.getBoolean("whatsApp", d.whatsApp),
            messenger = p.getBoolean("messenger", d.messenger),
            sms = p.getBoolean("sms", d.sms),
            notifyNew = p.getBoolean("notifyNew", d.notifyNew),
            notifyChanges = p.getBoolean("notifyChanges", d.notifyChanges),
            calendarId = p.getLong("calendarId", d.calendarId),
            eventHours = p.getInt("eventHours", d.eventHours),
        )
    }

    fun update(change: (Settings) -> Settings) {
        val s = change(_settings.value)
        _settings.value = s
        prefs?.edit()
            ?.putBoolean("whatsApp", s.whatsApp)
            ?.putBoolean("messenger", s.messenger)
            ?.putBoolean("sms", s.sms)
            ?.putBoolean("notifyNew", s.notifyNew)
            ?.putBoolean("notifyChanges", s.notifyChanges)
            ?.putLong("calendarId", s.calendarId)
            ?.putInt("eventHours", s.eventHours)
            ?.apply()
    }
}
