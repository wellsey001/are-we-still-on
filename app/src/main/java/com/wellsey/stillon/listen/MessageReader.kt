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
    /** Stays the same for a conversation even when its title changes ("Lads (3 messages)"). */
    val convo: String,
    /** From a group chat rather than a one-to-one chat. */
    val group: Boolean = false,
)

/** Pulls chat messages out of chat-app notifications (WhatsApp, Instagram, Messenger, texts and others). */
object MessageReader {

    /** Notifications that are about the app, not a message. */
    private val noise = Regex(
        "^(?:\\d+ new messages?|\\d+ messages? from \\d+ chats?|checking for new messages|" +
            "whatsapp web is currently active|this message was deleted|you deleted this message|" +
            "missed (?:voice|video) call|incoming (?:voice|video) call|ongoing (?:voice|video) call|" +
            "calling…|ringing…|.*\\bis typing.*|reacted .* to your message|liked (?:a|your) message|.*mentioned you in (?:their|a) story|.*sent (?:a|an) (?:photo|video|sticker|gif|attachment|voice message).*)$",
        RegexOption.IGNORE_CASE,
    )

    private val metaSender = Regex(
        "^(?:mentioned you|replied to you|reacted to your message|reply|mention|.*\\bmentioned you\\b.*)$",
        RegexOption.IGNORE_CASE,
    )

    fun sourceOf(ctx: Context, pkg: String): Source? =
        Source.entries.firstOrNull { pkg in it.packages }
            ?: if (pkg == defaultSms(ctx)) Source.SMS else null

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
            val chat = (style.conversationTitle?.toString()?.takeIf { it.isNotBlank() } ?: title)
                ?.let(::cleanTitle)?.takeIf { it.isNotBlank() }
                ?: return emptyList()
            val convo = convoId(sbn, chat)
            val group = style.isGroupConversation
            for (m in style.messages) {
                var text = m.text?.toString()?.trim().orEmpty()
                if (text.isEmpty() || noise.matches(text)) continue
                val person = m.person
                val fromMe = person == null || person.key == style.user.key && person.key != null
                var sender = if (fromMe) me else person?.name?.toString()?.takeIf { it.isNotBlank() } ?: chat
                // WhatsApp puts "Mentioned you" or "Replied to you" where the name goes, and the real
                // sender at the start of the text: "Oliver Barker: in for 5:30 @Chris Wells"
                if (metaSender.matches(sender)) {
                    val split = Regex("^([^:\\n]{1,50}):\\s+(.+)$", RegexOption.DOT_MATCHES_ALL).find(text)
                    if (split != null) {
                        sender = split.groupValues[1].trim()
                        text = split.groupValues[2].trim()
                    }
                }
                // "@Chris Wells" mentions aren't part of the plan
                text = text.replace(Regex("@\\u2068?[\\p{L}][\\p{L} .'-]{0,40}?\\u2069"), "").trim()
                out += ChatMessage(source, sbn.packageName, chat, sender, text, m.timestamp.takeIf { it > 0 } ?: sbn.postTime, fromMe, convo, group)
            }
        } else if (!source.needsChatLayout) {
            // Apps that don't use the messaging layout: the title is the person, the text is the message
            val text = (extras?.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras?.getCharSequence(Notification.EXTRA_TEXT))
                ?.toString()?.trim().orEmpty()
            val who = title?.let(::cleanTitle) ?: return emptyList()
            if (text.isEmpty() || noise.matches(text)) return emptyList()
            out += ChatMessage(source, sbn.packageName, who, who, text, n.`when`.takeIf { it > 0 } ?: sbn.postTime, false, convoId(sbn, who))
        }
        return out
    }

    /** WhatsApp titles like "Dave (3 messages)" or "Lads (2 new messages)". */
    private fun cleanTitle(t: String): String =
        t.replace(Regex("\\s*[(\\[]\\d+ (?:new )?messages?[)\\]]$", RegexOption.IGNORE_CASE), "").trim()

    /** Chat apps give each conversation a shortcut id that doesn't change; fall back to its name. */
    private fun convoId(sbn: StatusBarNotification, chat: String): String {
        val shortcut = sbn.notification?.shortcutId?.takeIf { it.isNotBlank() }
        return "${sbn.packageName}|${shortcut ?: chat}"
    }
}
