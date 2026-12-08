package com.wellsey.stillon.listen

import android.content.Context
import com.wellsey.stillon.calendar.Calendars
import com.wellsey.stillon.data.Format
import com.wellsey.stillon.data.Line
import com.wellsey.stillon.data.MyWordStore
import com.wellsey.stillon.data.Plan
import com.wellsey.stillon.data.PlanStore
import com.wellsey.stillon.data.Review
import com.wellsey.stillon.data.SettingsStore
import com.wellsey.stillon.data.Status
import com.wellsey.stillon.detect.Cues
import com.wellsey.stillon.detect.PlanDetector
import com.wellsey.stillon.notify.Notifier
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Decides what each new message means: a new plan, a change to one, a call-off,
 * a "see you then", or nothing at all.
 */
object PlanEngine {
    private const val HOUR = 3600_000L
    private const val DAY = 24 * HOUR

    private data class Recent(val msg: ChatMessage, val cues: Cues)

    /** The last few messages in each chat, so "cinema?" then "thursday 7.30?" can be read together. */
    private val recent = HashMap<String, ArrayDeque<Recent>>()

    @Synchronized
    fun onMessage(ctx: Context, msg: ChatMessage) {
        val now = System.currentTimeMillis()
        if (now - msg.at > 2 * DAY) return
        if (!Seen.firstTime(ctx, msg)) return

        val zone = ZoneId.systemDefault()
        val sentAt = LocalDateTime.ofInstant(Instant.ofEpochMilli(msg.at), zone)
        val cues = PlanDetector.read(msg.text, sentAt.toLocalDate(), MyWordStore.words.value)
        val chatKey = "${msg.source}|${msg.chat}"
        val before = recent[chatKey].orEmpty().filter { msg.at - it.msg.at in 0..(90 * 60_000L) }
        remember(chatKey, Recent(msg, cues))
        if (cues.automated) return

        val open = PlanStore.openPlanFor(msg.source, msg.chat, now, sentAt.toLocalDate())
        if (open != null && handleOpenPlan(ctx, open, msg, cues, sentAt)) return

        // A plan in one message…
        if (cues.isPlan) {
            create(ctx, msg, cues, listOf(msg), sentAt)
            return
        }
        // …or spread over a few: "fancy the cinema?" / "yeah thursday 7.30?"
        if (before.isNotEmpty() && (cues.hasWhen || cues.hasWhat) && !cues.past && !cues.cancel) {
            val merged = before.fold(Cues()) { acc, r -> PlanDetector.merge(acc, r.cues) }
                .let { PlanDetector.merge(it, cues) }
            val contextHelped = before.any { it.cues.hasWhen || it.cues.hasWhat }
            if (merged.isPlan && contextHelped) {
                val used = before.filter { it.cues.hasWhen || it.cues.hasWhat }.map { it.msg }
                create(ctx, msg, merged, (used + msg).takeLast(3), sentAt)
            }
        }
    }

    /** Returns true if the message was about [open] and has been dealt with. */
    private fun handleOpenPlan(ctx: Context, open: Plan, msg: ChatMessage, cues: Cues, sentAt: LocalDateTime): Boolean {
        val settings = SettingsStore.settings.value
        val line = Line(msg.sender, msg.text, msg.at)

        // "can't do 7, how about 8?" is a change, not a call-off
        if (cues.change && cues.hasWhen) {
            val was = Format.whenOf(open)
            val newDate = cues.date ?: open.date ?: PlanDetector.resolve(cues, sentAt).first
            val newTime = cues.time ?: open.time
            if (newDate == open.date && newTime == open.time) return false
            val updated = PlanStore.update(open.id) {
                it.copy(
                    date = newDate, time = newTime, status = Status.Changed,
                    note = "Moved from $was", lines = (it.lines + line).takeLast(4),
                )
            } ?: return true
            if (updated.eventId != null) Calendars.update(ctx, updated)
            if (settings.notifyChanges) Notifier.changed(ctx, updated, was)
            return true
        }

        if (cues.cancel) {
            val updated = PlanStore.update(open.id) {
                it.copy(status = Status.Off, note = "${msg.sender}: “${msg.text}”", lines = (it.lines + line).takeLast(4))
            } ?: return true
            if (settings.notifyChanges) Notifier.mightBeOff(ctx, updated, msg.sender, msg.text)
            return true
        }

        // Filling in what was missing, soon after the plan was found: "drinks friday?" / "yeah 8pm"
        val recentlyFound = System.currentTimeMillis() - open.created < 3 * HOUR
        val fillsTime = open.time == null && cues.time != null
        val fillsDay = open.date == null && cues.date != null
        if (recentlyFound && (fillsTime || fillsDay) && !cues.past) {
            val (d, t) = PlanDetector.resolve(cues, sentAt)
            val updated = PlanStore.update(open.id) {
                it.copy(
                    date = it.date ?: d,
                    time = it.time ?: t,
                    place = it.place ?: Format.place(cues.place, msg.sender, msg.fromMe),
                    lines = (it.lines + line).takeLast(4),
                )
            } ?: return true
            if (updated.eventId != null) Calendars.update(ctx, updated)
            return true
        }

        // A different plan in the same chat gets its own card
        if (cues.isPlan) {
            val (d, _) = PlanDetector.resolve(cues, sentAt)
            val sameDay = d == open.date
            val sameThing = cues.activity == null || cues.activity == open.activity
            if (!(sameDay && sameThing)) return false
            PlanStore.update(open.id) {
                it.copy(
                    time = it.time ?: cues.time,
                    place = it.place ?: Format.place(cues.place, msg.sender, msg.fromMe),
                    lines = (it.lines + line).takeLast(4),
                )
            }
            return true
        }

        if (cues.confirm && open.status != Status.Confirmed) {
            PlanStore.update(open.id) {
                it.copy(status = Status.Confirmed, note = null, lines = (it.lines + line).takeLast(4))
            }
            return true
        }
        return false
    }

    private fun create(ctx: Context, msg: ChatMessage, cues: Cues, messages: List<ChatMessage>, sentAt: LocalDateTime) {
        val (date, time) = PlanDetector.resolve(cues, sentAt)
        val now = System.currentTimeMillis()

        // The same plan seen again (say after the phone restarts): just add the message
        val twin = PlanStore.plans.value.firstOrNull {
            it.source == msg.source && it.chat == msg.chat && it.date == date &&
                it.activity == cues.activity && now - it.created < DAY
        }
        if (twin != null) {
            PlanStore.update(twin.id) { p ->
                val newLines = messages.map { Line(it.sender, it.text, it.at) }.filterNot { l -> p.lines.any { it.text == l.text } }
                p.copy(time = p.time ?: time, lines = (p.lines + newLines).takeLast(4))
            }
            return
        }

        val plan = Plan(
            id = now * 1000 + (msg.text.hashCode() and 0x3FF) % 1000,
            source = msg.source,
            pkg = msg.pkg,
            chat = msg.chat,
            title = (cues.activity ?: cues.place?.takeIf { cues.myPlace })
                ?.let { "$it with ${msg.chat}" } ?: "Plans with ${msg.chat}",
            activity = cues.activity,
            date = date,
            time = time,
            place = Format.place(cues.place, msg.sender, msg.fromMe),
            lines = messages.map { Line(it.sender, it.text, it.at) },
            created = now,
            updated = now,
        )
        PlanStore.add(plan)
        if (SettingsStore.settings.value.notifyNew) Notifier.newPlan(ctx, plan)
    }

    private fun remember(key: String, r: Recent) {
        val q = recent.getOrPut(key) { ArrayDeque() }
        q.addLast(r)
        while (q.size > 8) q.removeFirst()
        if (recent.size > 200) recent.keys.firstOrNull()?.let { recent.remove(it) }
    }
}

/** Remembers which messages have been read, because chat apps re-post old messages with each new one. */
object Seen {
    private val keys = LinkedHashSet<String>()
    private var loaded = false

    @Synchronized
    fun firstTime(ctx: Context, msg: ChatMessage): Boolean {
        val prefs = ctx.getSharedPreferences("seen", Context.MODE_PRIVATE)
        if (!loaded) {
            keys += prefs.getString("keys", "").orEmpty().split('\n').filter { it.isNotEmpty() }
            loaded = true
        }
        val key = "${msg.source}|${msg.chat}|${msg.sender}|${msg.at}|${msg.text.hashCode()}"
        if (!keys.add(key)) return false
        while (keys.size > 500) keys.remove(keys.first())
        prefs.edit().putString("keys", keys.joinToString("\n")).apply()
        return true
    }
}
