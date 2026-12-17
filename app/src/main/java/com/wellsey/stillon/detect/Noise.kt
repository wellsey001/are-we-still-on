package com.wellsey.stillon.detect

/**
 * Notifications that aren't someone writing to you: app chrome ("3 new messages"), calls, and
 * reactions. Reactions often quote the whole message they react to ("Liked your message: "Drinks
 * at mine Saturday after 6!""), which would otherwise look like a brand-new plan.
 */
object Noise {
    private val options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)

    private val appChrome = Regex(
        "^(?:\\d+ new messages?|\\d+ messages? from \\d+ chats?|checking for new messages|" +
            "whatsapp web is currently active|this message was deleted|you deleted this message|" +
            "missed (?:voice|video) call|incoming (?:voice|video) call|ongoing (?:voice|video) call|" +
            "calling…|ringing…|.*\\bis typing.*|.*mentioned you in (?:their|a|an) story.*)$",
        options,
    )

    private const val REACTION = "(?:liked|loved|laughed\\s+at|emphasi[sz]ed|questioned|disliked|hearted|reacted)"
    private const val THING = "(?:message|story|post|reel|photo|video|comment|note|voice\\s+message|link|gif|sticker)"

    private val reactions = listOf(
        // "Liked your message: …", "Reacted 😂 to your message", "Loved a message", "Reacted ❤️ to your story"
        Regex("^(?:[^:\\n]{1,40}\\s)?$REACTION\\b[^:\\n]{0,20}?\\s(?:to\\s+)?(?:your|a|an|their)\\s+$THING\\b.*$", options),
        // Tapbacks in text messages: Liked “Drinks at 7?”, Laughed at "…"
        Regex("^$REACTION\\s+[“\"'‘«].*$", options),
        // WhatsApp: "Reacted 👍 to: …" / "Reacted 👍 to “…”"
        Regex("^reacted\\s+\\S{1,12}\\s+to\\b.*$", options),
        // Forwarded posts and media: "Sent you a reel by…", "sent a photo"
        Regex("^(?:[^:\\n]{1,40}\\s)?sent\\s+(?:you\\s+)?(?:a|an)\\s+(?:reel|post|story|photo|video|sticker|gif|attachment|voice\\s+message|link)\\b.*$", options),
    )

    fun isNoise(text: String): Boolean {
        val t = text.trim().replace('’', '\'')
        return t.isEmpty() || appChrome.matches(t) || reactions.any { it.matches(t) }
    }
}
