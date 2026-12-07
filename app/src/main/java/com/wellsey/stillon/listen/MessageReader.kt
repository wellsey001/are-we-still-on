package com.wellsey.stillon.listen

import android.app.Notification
import android.content.Context
import android.provider.Telephony
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.wellsey.stillon.data.SettingsStore
import com.wellsey.stillon.data.Source

/** One chat message, taken from a notification. */
data class ChatMessage(
    val source: Source,
    val pkg: String,
    /** The person or group the chat is with. */
    val chat: String,
    val sender: String,
    val text: String,
    val at: Long,
    val fromMe: Boolean,
)

/** Pulls chat messages out of WhatsApp, Messenger and text-message notifications. */
object MessageReader {
    private val whatsApp = setOf("com.whatsapp", "com.whatsapp.w4b")
    private val messenger = setOf("com.facebook.orca", "com.facebook.mlite")
    private val smsApps = setOf(
        "com.google.android.apps.messaging", "com.samsung.android.messaging", "com.android.mms",
        "com.oplus.mms", "com.coloros.mms", "com.oneplus.mms", "com.android.messaging",
        "com.textra", "org.thoughtcrime.securesms",
    )

    /** Notifications that are about the app, not a message. */
    private val noise = Regex(
        "^(?:\\d+ new messages?|\\d+ messages? from \\d+ chats?|checking for new messages|" +
            "whatsapp web is currently active|this message was deleted|you deleted this message|" +
            "missed (?:voice|video) call|incoming (?:voice|video) call|ongoing (?:voice|video) call|" +
            "calling…|ringing…|.*sent (?:a|an) (?:photo|video|sticker|gif|attachment|voice message).*)$",
        RegexOption.IGNORE_CASE,
    )

    fun sourceOf(ctx: Context, pkg: String): Source? = when {
        pkg in whatsApp -> Source.WhatsApp
        pkg in messenger -> Source.Messenger
        pkg in smsApps || pkg == defaultSms(ctx) -> Source.SMS
        else -> null
    }

    private var defaultSmsCache: String? = null
    private var defaultSmsCheckedAt = 0L
    private fun defaultSms(ctx: Context): String? {
        val now = System.currentTimeMillis()
        if (now - defaultSmsCheckedAt > 60_000) {
            defaultSmsCache = try { Telephony.Sms.getDefaultSmsPackage(ctx) } catch (_: Exception) { null }
            defaultSmsCheckedAt = now
        }
        return defaultSmsCache
    }

    fun read(ctx: Context, sbn: StatusBarNotification): List<ChatMessage> {
        val source = sourceOf(ctx, sbn.packageName) ?: return emptyList()
        if (!SettingsStore.settings.value.watches(source)) return emptyList()
        val n = sbn.notification ?: return emptyList()
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return emptyList()
        if (n.category == Notification.CATEGORY_CALL) return emptyList()

        val extras = n.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()

        val style = try {
            NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
        } catch (_: Exception) {
            null
        }

        val out = mutableListOf<ChatMessage>()
        if (style != null && style.messages.isNotEmpty()) {
            val me = style.user.name?.toString()?.takeIf { it.isNotBlank() } ?: "You"
            val chat = style.conversationTitle?.toString()?.takeIf { it.isNotBlank() }
                ?: title?.let(::cleanTitle)
                ?: return emptyList()
            for (m in style.messages) {
                val text = m.text?.toString()?.trim().orEmpty()
                if (text.isEmpty() || noise.matches(text)) continue
                val person = m.person
                val fromMe = person == null || person.key == style.user.key && person.key != null
                val sender = if (fromMe) me else person?.name?.toString()?.takeIf { it.isNotBlank() } ?: chat
                out += ChatMessage(source, sbn.packageName, chat, sender, text, m.timestamp.takeIf { it > 0 } ?: sbn.postTime, fromMe)
            }
        } else {
            // Apps that don't use the messaging layout: the title is the person, the text is the message
            val text = (extras?.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras?.getCharSequence(Notification.EXTRA_TEXT))
                ?.toString()?.trim().orEmpty()
            val who = title?.let(::cleanTitle) ?: return emptyList()
            if (text.isEmpty() || noise.matches(text)) return emptyList()
            out += ChatMessage(source, sbn.packageName, who, who, text, n.`when`.takeIf { it > 0 } ?: sbn.postTime, false)
        }
        return out
    }

    /** WhatsApp titles like "Dave (3 messages)" or "Lads: Dave". */
    private fun cleanTitle(t: String): String = t.replace(Regex("\\s*\\(\\d+ (?:new )?messages?\\)$"), "").trim()
}
