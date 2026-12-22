package com.wellsey.stillon.data

import androidx.compose.ui.graphics.Color
import java.time.LocalDate
import java.time.LocalTime

/**
 * Where a message came from. [packages] are the apps whose notifications are read.
 * [needsChatLayout] skips notifications that aren't chat messages (likes, follows, mentions in
 * servers you're not chatting in), by only reading ones that use Android's messaging layout.
 */
enum class Source(
    val label: String,
    val color: Color,
    val blurb: String,
    val packages: Set<String>,
    val needsChatLayout: Boolean = false,
) {
    WhatsApp("WhatsApp", Color(0xFF25D366), "Including WhatsApp Business", setOf("com.whatsapp", "com.whatsapp.w4b")),
    Messenger("Messenger", Color(0xFF0A7CFF), "Facebook Messenger and Messenger Lite", setOf("com.facebook.orca", "com.facebook.mlite")),
    Instagram(
        "Instagram", Color(0xFFE1306C), "Direct messages only, not likes or comments",
        setOf("com.instagram.android", "com.instagram.lite"), needsChatLayout = true,
    ),
    SMS(
        "Messages", Color(0xFFFFB020), "Text messages, in whichever texting app you use",
        setOf(
            "com.google.android.apps.messaging", "com.samsung.android.messaging", "com.android.mms",
            "com.oplus.mms", "com.coloros.mms", "com.oneplus.mms", "com.android.messaging", "com.textra",
        ),
    ),
    Telegram(
        "Telegram", Color(0xFF2AABEE), "Telegram and Telegram X",
        setOf("org.telegram.messenger", "org.telegram.messenger.web", "org.thunderdog.challegram"), needsChatLayout = true,
    ),
    Signal("Signal", Color(0xFF3A76F0), "Signal and Molly", setOf("org.thoughtcrime.securesms", "im.molly.app"), needsChatLayout = true),
    Discord("Discord", Color(0xFF5865F2), "DMs and server channels that notify you", setOf("com.discord"), needsChatLayout = true),
}

/** Whether you've looked at a plan yet. */
enum class Review { New, Kept, Dismissed }

/** Whether the plan still seems to be happening, judging by later messages. */
enum class Status(val label: String) {
    On("Still on"),
    Confirmed("Confirmed"),
    Changed("Changed"),
    Off("Might be off"),
}

/** Whether someone in a group chat is coming. */
enum class Rsvp(val mark: String) { In("✓"), Maybe("?"), Out("✗") }

/** Something already in your calendar at the same time as a plan. */
data class Clash(val eventId: Long, val title: String, val start: Long, val allDay: Boolean)

/** One message quoted on a plan's card. */
data class Line(val sender: String, val text: String, val at: Long)

data class Plan(
    val id: Long,
    val source: Source,
    /** The app the messages came from, for "Open chat". */
    val pkg: String,
    /** The person or group the chat is with. */
    val chat: String,
    val title: String,
    val activity: String?,
    val date: LocalDate?,
    val time: LocalTime?,
    /** When it finishes, if you've set it; otherwise the event length from Settings is used. */
    val end: LocalTime? = null,
    val place: String?,
    val lines: List<Line>,
    val review: Review = Review.New,
    val status: Status = Status.On,
    /** Why the status changed, e.g. "Moved from 7pm". */
    val note: String? = null,
    val created: Long,
    val updated: Long,
    /** The calendar event made for this plan, if any. */
    val eventId: Long? = null,
    /** Found in a group chat, so who's coming is tracked person by person. */
    val group: Boolean = false,
    /** Who's said they're in, maybe or out, by name, in the order they answered. */
    val people: Map<String, Rsvp> = emptyMap(),
    /** The reminder time already sent for this plan, so it isn't sent twice (or is sent again if the plan moves). */
    val remindedFor: Long? = null,
    /** Who suggested it; in a group, only they can call the whole thing off. */
    val organiser: String? = null,
    /** An event already in your calendar at this time, waiting for you to replace it or ignore this plan. */
    val clash: Clash? = null,
)
