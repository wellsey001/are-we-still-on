package com.wellsey.stillon.data

import androidx.compose.ui.graphics.Color
import java.time.LocalDate
import java.time.LocalTime

/** Where a message came from. */
enum class Source(val label: String, val color: Color) {
    WhatsApp("WhatsApp", Color(0xFF25D366)),
    Messenger("Messenger", Color(0xFF0A7CFF)),
    SMS("Messages", Color(0xFFFFB020)),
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
)
