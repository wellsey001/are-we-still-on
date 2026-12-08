package com.wellsey.stillon.detect

/**
 * A word or phrase you've taught the app, like "spoons" meaning Wetherspoons.
 * Plain Kotlin so the rules (and their tests) can use it.
 */
data class MyWord(
    /** What people actually type, e.g. "spoons" or "the usual". */
    val phrase: String,
    val kind: Kind,
    /** What it means: the place or activity name. Not used for plan words and never-a-plan words. */
    val meaning: String = "",
    /** For places: what you usually do there, e.g. "Drinks" for Wetherspoons. */
    val alsoActivity: String = "",
) {
    enum class Kind(val label: String, val hint: String) {
        Place("Place", "“spoons” means Wetherspoons"),
        Activity("Activity", "“the usual” means Drinks"),
        PlanWord("Plan word", "“you out?” means someone's making plans"),
        Never("Never a plan", "Messages with “standup” are never plans"),
    }

    /** Matches the phrase as whole words, ignoring case and curly apostrophes. */
    val regex: Regex by lazy {
        Regex("(?<![\\w'])'?" + Regex.escape(PlanDetector.normalise(phrase.trim())) + "(?![\\w])")
    }

    val isValid: Boolean
        get() = phrase.isNotBlank() && (kind == Kind.PlanWord || kind == Kind.Never || meaning.isNotBlank())
}
