package com.wellsey.stillon.listen

import android.content.Context
import com.wellsey.stillon.calendar.Calendars
import com.wellsey.stillon.data.Format
import com.wellsey.stillon.data.Line
import com.wellsey.stillon.data.MyWordStore
import com.wellsey.stillon.data.Plan
import com.wellsey.stillon.data.PlanStore
import com.wellsey.stillon.data.Review
import com.wellsey.stillon.data.Rsvp
import com.wellsey.stillon.data.SettingsStore
import com.wellsey.stillon.data.Settled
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

    /**
     * Chat apps repeat the earlier messages in a conversation each time a new one arrives, so only
     * messages newer than the last one already read from that conversation are looked at.
     */
    @Synchronized
    fun onNotification(ctx: Context, messages: List<ChatMessage>) {
        if (messages.isEmpty()) return
        for ((convo, msgs) in messages.groupBy { it.convo }) {
            val newest = msgs.maxOf { it.at }
            val mark = Seen.mark(ctx, convo)
            val fresh = if (mark == null) {
                // First time this conversation is seen: only its latest messages, not its backlog
                msgs.filter { newest - it.at <= 10 * 60_000L }
            } else {
                msgs.filter { it.at > mark }
            }
            Seen.setMark(ctx, convo, maxOf(mark ?: 0L, newest))
            fresh.sortedBy { it.at }.forEach { onMessage(ctx, it) }
        }
    }

    private fun onMessage(ctx: Context, msg: ChatMessage) {
        val now = System.currentTimeMillis()
        if (now - msg.at > 2 * DAY) return
        if (!Seen.firstTime(ctx, msg)) return

        val zone = ZoneId.systemDefault()
        val sentAt = LocalDateTime.ofInstant(Instant.ofEpochMilli(msg.at), zone)
        val cues = PlanDetector.read(msg.text, sentAt.toLocalDate(), MyWordStore.words.value)
        val chatKey = msg.convo
        // Earlier messages that could be part of the same plan: recent, and not already in a plan
        // (including ones you've binned, so they don't come back)
        val before = recent[chatKey].orEmpty()
            .filter { msg.at - it.msg.at in 0..(45 * 60_000L) }
            .filterNot { inAPlan(it.msg) }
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
            // In a group, one person dropping out doesn't call the plan off; only the organiser can
            if (open.group && msg.sender != open.organiser) {
                val updated = PlanStore.update(open.id) {
                    it.copy(people = answer(it.people, msg.sender, Rsvp.Out), lines = (it.lines + line).takeLast(4))
                } ?: return true
                if (settings.notifyChanges) Notifier.droppedOut(ctx, updated, msg.sender, msg.text)
                return true
            }
            val updated = PlanStore.update(open.id) {
                it.copy(
                    status = Status.Off, note = "${msg.sender}: “${msg.text}”", lines = (it.lines + line).takeLast(4),
                    people = if (it.group) answer(it.people, msg.sender, Rsvp.Out) else it.people,
                )
            } ?: return true
            if (settings.notifyChanges) Notifier.mightBeOff(ctx, updated, msg.sender, msg.text)
            return true
        }

        if (cues.maybe && open.group) {
            PlanStore.update(open.id) {
                it.copy(people = answer(it.people, msg.sender, Rsvp.Maybe), lines = (it.lines + line).takeLast(4))
            }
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

        if (cues.confirm) {
            if (!open.group && open.status == Status.Confirmed) return true
            PlanStore.update(open.id) {
                it.copy(
                    status = if (it.status == Status.Off && it.group) Status.Off else Status.Confirmed,
                    note = if (it.status == Status.Off && it.group) it.note else null,
                    lines = (it.lines + line).takeLast(4),
                    people = if (it.group) answer(it.people, msg.sender, Rsvp.In) else it.people,
                )
            }
            return true
        }
        return false
    }

    private fun create(ctx: Context, msg: ChatMessage, cues: Cues, messages: List<ChatMessage>, sentAt: LocalDateTime) {
        val (date, time) = PlanDetector.resolve(cues, sentAt)
        val now = System.currentTimeMillis()

        // You've already decided about this time (replaced or ignored a calendar clash)
        if (Settled.isSettled(date, time)) return

        // Already a plan for this day and time (from any chat): add to it rather than making another
        val twin = PlanStore.plans.value.firstOrNull { p ->
            p.review != Review.Dismissed && date != null && p.date == date &&
                (p.time == null || time == null || Settled.sameTime(p.time, time))
        }
        if (twin != null) {
            val added = PlanStore.update(twin.id) { p ->
                val newLines = messages.map { Line(it.sender, it.text, it.at) }.filterNot { l -> p.lines.any { it.text == l.text } }
                val betterTitle = p.activity == null && cues.activity != null && p.chat == msg.chat
                p.copy(
                    time = p.time ?: time,
                    activity = p.activity ?: cues.activity,
                    title = if (betterTitle) "${cues.activity} with ${p.chat}" else p.title,
                    place = p.place ?: Format.place(cues.place, msg.sender, msg.fromMe),
                    lines = (p.lines + newLines).takeLast(4),
                    people = if (p.group && msg.chat == p.chat) answer(p.people, msg.sender, Rsvp.In) else p.people,
                )
            }
            if (added?.eventId != null) Calendars.update(ctx, added)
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
            group = msg.group,
            organiser = messages.first().sender,
            people = if (msg.group) mapOf(messages.first().sender to Rsvp.In) else emptyMap(),
            created = now,
            updated = now,
        )
        // Something already in your calendar at this time? Ask whether to replace it or ignore this
        val ownEvents = PlanStore.plans.value.mapNotNull { it.eventId }.toSet()
        val clash = Calendars.findClash(ctx, plan, ownEvents)
        val toAdd = if (clash != null) plan.copy(clash = clash) else plan
        PlanStore.add(toAdd)
        if (clash != null) Notifier.clash(ctx, toAdd)
        else if (SettingsStore.settings.value.notifyNew) Notifier.newPlan(ctx, toAdd)
    }

    /** Records someone's latest answer, moving them to the end so the list reads in answer order. */
    private fun answer(people: Map<String, Rsvp>, who: String, r: Rsvp): Map<String, Rsvp> =
        LinkedHashMap(people).apply { remove(who); put(who, r) }

    private fun inAPlan(m: ChatMessage): Boolean = PlanStore.plans.value.any { p ->
        p.source == m.source && p.chat == m.chat && p.lines.any { it.at == m.at && it.text == m.text }
    }

    private fun remember(key: String, r: Recent) {
        val q = recent.getOrPut(key) { ArrayDeque() }
        q.addLast(r)
        while (q.size > 8) q.removeFirst()
        if (recent.size > 200) recent.keys.firstOrNull()?.let { recent.remove(it) }
    }
}

/**
 * Remembers what has already been read, because chat apps re-post old messages with each new one.
 * Keys don't use names, which can change, only the conversation, the time and the words.
 */
object Seen {
    private const val SIX_HOURS = 6 * 3600_000L
    private val keys = LinkedHashSet<String>()
    /** Words recently read in each conversation, and when; catches re-posts with a new time. */
    private val texts = LinkedHashMap<String, Long>()
    private var loaded = false

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("seen", Context.MODE_PRIVATE)

    private fun load(ctx: Context) {
        if (loaded) return
        val p = prefs(ctx)
        keys += p.getString("keys2", "").orEmpty().split('\n').filter { it.isNotEmpty() }
        p.getString("texts", "").orEmpty().split('\n').forEach { line ->
            val i = line.lastIndexOf('@')
            if (i > 0) line.substring(i + 1).toLongOrNull()?.let { texts[line.substring(0, i)] = it }
        }
        loaded = true
    }

    @Synchronized
    fun firstTime(ctx: Context, msg: ChatMessage): Boolean {
        load(ctx)
        val words = msg.text.trim().lowercase().replace(Regex("\\s+"), " ").hashCode()
        val key = "${msg.convo}|${msg.at}|$words"
        val textKey = "${msg.convo}|$words"
        if (key in keys) return false
        val lastSeen = texts[textKey]
        keys += key
        texts[textKey] = msg.at
        while (keys.size > 1000) keys.remove(keys.first())
        val cutoff = System.currentTimeMillis() - 2 * SIX_HOURS
        texts.entries.removeAll { it.value < cutoff }
        prefs(ctx).edit()
            .putString("keys2", keys.joinToString("\n"))
            .putString("texts", texts.entries.joinToString("\n") { "${it.key}@${it.value}" })
            .apply()
        return lastSeen == null || kotlin.math.abs(msg.at - lastSeen) > SIX_HOURS
    }

    /** The time of the newest message already read from a conversation. */
    @Synchronized
    fun mark(ctx: Context, convo: String): Long? =
        prefs(ctx).getLong("mark|$convo", -1L).takeIf { it >= 0 }

    @Synchronized
    fun setMark(ctx: Context, convo: String, at: Long) {
        prefs(ctx).edit().putLong("mark|$convo", at).apply()
    }
}
