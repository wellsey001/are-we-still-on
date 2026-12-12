package com.wellsey.stillon.detect

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/**
 * Everything the rules noticed in one message (or a few messages read together).
 * Plain Kotlin with no Android parts, so the rules can be tested on GitHub before each build.
 */
data class Cues(
    val date: LocalDate? = null,
    /** The words that gave the day, e.g. "friday" or "tonight". */
    val dateWords: String? = null,
    val time: LocalTime? = null,
    val timeWords: String? = null,
    /** What the plan is, e.g. "Drinks" or "Cinema". */
    val activity: String? = null,
    /** Where, e.g. "the Red Lion", "Dave's", or the special words "mine", "yours", "ours". */
    val place: String? = null,
    /** Words like "let's", "fancy", "meet", "see you", "booked". */
    val planWords: Boolean = false,
    /** "make it 8 instead", "how about", "push it back"… */
    val change: Boolean = false,
    /** "can't make it", "rain check", "cancelled"… */
    val cancel: Boolean = false,
    /** "sounds good", "see you then", "I'm in"… */
    val confirm: Boolean = false,
    /** "maybe", "might come", "not sure yet"… */
    val maybe: Boolean = false,
    /** Talks about something that already happened ("last night", "yesterday"). */
    val past: Boolean = false,
    /** Codes, delivery texts and other messages from machines. */
    val automated: Boolean = false,
    val question: Boolean = false,
    /** Contains one of your "never a plan" words. */
    val ignored: Boolean = false,
    /** The place came from one of your words, so it's worth putting in the plan's name. */
    val myPlace: Boolean = false,
) {
    val hasWhen: Boolean get() = date != null || time != null
    val hasWhat: Boolean get() = planWords || activity != null || myPlace

    /** A day or time, plus something to do or a "let's"/"fancy", and not about the past. */
    val isPlan: Boolean get() = hasWhen && hasWhat && !past && !automated && !cancel && !ignored
}

object PlanDetector {

    // ---------- Words ----------

    private val numberWords = mapOf(
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12,
    )
    private const val NUM = "(\\d{1,2}|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve)"

    private val months = listOf(
        "jan(?:uary)?", "feb(?:ruary)?", "mar(?:ch)?", "apr(?:il)?", "may", "june?",
        "july?", "aug(?:ust)?", "sept?(?:ember)?", "oct(?:ober)?", "nov(?:ember)?", "dec(?:ember)?",
    )
    private val monthGroup = months.joinToString("|") { "(?:$it)" }

    private val activities: List<Pair<Regex, String>> = listOf(
        "drinks?|pints?|pub|beers?|bevv(?:y|ies)|cocktails?|wine|sesh|boozer" to "Drinks",
        "dinner|meal|restaurant|tea at|food" to "Dinner",
        "lunch" to "Lunch",
        "breakfast|brekkie|brekky" to "Breakfast",
        "brunch" to "Brunch",
        "coffee|coffees|cuppa|brew" to "Coffee",
        "curry" to "Curry",
        "nando'?s" to "Nando's",
        "pizza" to "Pizza",
        "takeaway|chippy" to "Takeaway",
        "cinema|film|movies?|flicks" to "Cinema",
        "gig|concert|festival" to "Gig",
        "party|house party" to "Party",
        "birthday|bday|b-day" to "Birthday",
        "bbq|barbecue|barbeque" to "BBQ",
        "football|footy|five[- ]a[- ]side|5[- ]a[- ]side|match" to "Football",
        "gym|workout|training" to "Gym",
        "parkrun|go for a run|run club" to "Run",
        "walk|hike|ramble" to "Walk",
        "golf" to "Golf",
        "bowling" to "Bowling",
        "darts" to "Darts",
        "snooker" to "Snooker",
        "quiz" to "Quiz",
        "karaoke" to "Karaoke",
        "games night|game night|board games" to "Games night",
        "poker" to "Poker",
        "swim|swimming" to "Swim",
        "shopping" to "Shopping",
        "picnic" to "Picnic",
        "beach" to "Beach",
        "wedding" to "Wedding",
        "christening" to "Christening",
        "xmas do|christmas do|work do|christmas party|xmas party" to "Christmas do",
        "night out" to "Night out",
        "day out|day trip" to "Day out",
        "haircut|hairdresser|barbers?" to "Haircut",
        "dentist" to "Dentist",
        "doctors?|gp" to "Doctor's",
        "appointment|appt" to "Appointment",
        "holiday|hols|trip" to "Trip",
        "sleepover" to "Sleepover",
        "gaming|play online" to "Gaming",
    ).map { (words, label) -> Regex("\\b(?:$words)\\b") to label }

    private val planWords = Regex(
        "\\b(?:let'?s|shall\\s+(?:we|i)|fancy|wanna|want\\s+to|up\\s+for|(?:you|u|ya)\\s+free|" +
            "free\\s+(?:on|this|tonight|tomorrow|for|at)|meet(?:ing)?(?:\\s+up)?|see\\s+(?:you|ya|u)(?!\\s+(?:soon|later|again|around|sometime|some\\s+time|in\\s+a\\s+bit|x+\\b|mate|man|bro|pal|babe|hun|lad))|" +
            "pick\\s+(?:you|u)\\s+up|(?:come|coming|pop|popping)\\s+(?:round|over)|book(?:ed|ing)?|" +
            "table\\s+for|tickets?|plans?|catch\\s*up|hang\\s+out|link\\s+up|join\\s+us|coming\\s+to|" +
            "still\\s+on|be\\s+there|count\\s+me\\s+in|head(?:ing)?\\s+(?:out|to|over|down)|" +
            "go(?:ing)?\\s+for|grab|round\\s+(?:mine|yours|ours)|at\\s+(?:mine|yours|ours)|invited?|" +
            "same\\s+again|reservation|reserved|are\\s+we\\s+(?:still\\s+)?(?:on|going|doing))\\b"
    )

    private val changeWords = Regex(
        "\\b(?:instead|make\\s+it|change\\s+(?:it|of\\s+plan|the\\s+time)|move\\s+it|moved\\s+(?:it|to)|" +
            "push\\s+(?:it|back)|pushed|bring\\s+it\\s+forward|can\\s+we\\s+(?:do|make)|how\\s+about|" +
            "what\\s+about|rather|running\\s+late|now\\s+at|actually)\\b"
    )

    private val cancelWords = Regex(
        "\\b(?:can'?t\\s+(?:make|come|do)|cannot\\s+(?:make|come|do)|won'?t\\s+(?:make|be\\s+able)|" +
            "not\\s+(?:going\\s+to|gonna)\\s+(?:make|be\\s+able)|(?:have|got|need)\\s+to\\s+cancel|" +
            "cancel(?:led|ed|ling)?|rain\\s*check|call(?:ing)?\\s+it\\s+off|postponed?|another\\s+time|" +
            "bail(?:ing)?\\s+on|something'?s\\s+come\\s+up|something\\s+has\\s+come\\s+up|it'?s\\s+off|" +
            "not\\s+happening|(?:have|got)\\s+to\\s+skip|give\\s+it\\s+a\\s+miss|sack\\s+it\\s+off|" +
            "pull(?:ing)?\\s+out)\\b"
    )

    private val confirmWords = Regex(
        "\\b(?:still\\s+on|see\\s+(?:you|ya|u)\\s+(?:then|there|soon|later)|" +
            "sounds\\s+(?:good|great|perfect|grand|class)|perfect|deal|i'?m\\s+in|count\\s+me\\s+in|" +
            "i'?ll\\s+be\\s+there|defo|definitely|confirmed|booked|lovely|nice\\s+one|yes+|yeah+|yep|yup|" +
            "go\\s+on\\s+then|sorted)\\b"
    )

    private val maybeWords = Regex(
        "\\b(?:maybe|might\\s+(?:come|make\\s+it|be\\s+there|join|pop)|possibly|not\\s+sure|tbc|depends|" +
            "probably\\s+not|we'?ll\\s+see|let\\s+(?:you|u)\\s+know|touch\\s+and\\s+go)\\b"
    )

    /**
     * Things you say after a night out. "Tonight" and "tomorrow" in these messages are about
     * the night that just happened ("great to see you tonight", "don't feel too bad tomorrow").
     */
    private val afterwardsWords = Regex(
        "\\b(?:(?:great|good|nice|lovely|class|mint|amazing|brilliant)\\s+(?:to\\s+)?see(?:ing)?\\s+(?:you|ya|u|everyone|you\\s+all)|" +
            "hope\\s+(?:you|u|ya)\\s+(?:had|got\\s+home|enjoyed)|(?:had|have)\\s+(?:a|such\\s+a)\\s+(?:great|good|lovely|fun|class|top)\\s+(?:time|night|day)|" +
            "thanks?\\s+(?:you\\s+)?(?:for|4)\\s+(?:tonight|today|coming|having\\s+us|a\\s+(?:great|good|lovely))|" +
            "(?:don'?t|dont)\\s+feel\\s+too\\s+bad|get\\s+home\\s+(?:safe|ok)|did\\s+(?:you|u)\\s+get\\s+home|" +
            "what\\s+a\\s+(?:night|day|laugh)|cracking\\s+night|top\\s+night)\\b"
    )
    private val relativeDay = Regex("^(?:today|tonight|tonite|2nite|this\\s+(?:evening|afternoon|morning)|later\\s+today|tomorrow|tmrw|tmr|tmoz|tomoz|tomorow|tommorow|tommorrow|2moro|2morrow|2mrw)$")

    private val relativeDayWords = Regex("\\b(?:today|tonight|tonite|2nite|this\\s+(?:evening|afternoon|morning)|later\\s+today|tomorrow|tmrw|tmr|tmoz|tomoz|tomorow|tommorow|tommorrow|2moro|2morrow|2mrw)\\b")

    private val pastWords = Regex(
        "\\b(?:yesterday|last\\s+(?:night|week|weekend|mon|tues|wednes|thurs|fri|satur|sun)\\w*|" +
            "earlier\\s+today|the\\s+other\\s+(?:day|night)|" +
            "was\\s+(?:great|good|fun|amazing|class|mint|a\\s+laugh|lovely)|" +
            "had\\s+(?:a\\s+)?(?:great|good|lovely|fun))\\b"
    )

    private val automatedWords = Regex(
        "\\b(?:verification\\s+code|security\\s+code|one[- ]time|otp|passcode|reply\\s+stop|" +
            "text\\s+stop|unsubscribe|do\\s+not\\s+share|don'?t\\s+share\\s+this|your\\s+code)\\b"
    )

    private val morningWords = Regex("\\b(?:morning|breakfast|brekkie|brekky|brunch)\\b")

    // ---------- Reading a message ----------

    /** Reads one message. [today] is the day it was sent, used to work out "friday" or "tomorrow". */
    fun read(text: String, today: LocalDate, myWords: List<MyWord> = emptyList()): Cues {
        val lower = normalise(text)
        // Your own words win over the built-in ones; the first one in the message counts
        val mine = myWords.filter { it.isValid }
            .mapNotNull { w -> w.regex.find(lower)?.let { it.range.first to w } }
            .sortedBy { it.first }.map { it.second }
        val myPlace = mine.firstOrNull { it.kind == MyWord.Kind.Place }
        val myActivity = mine.firstOrNull { it.kind == MyWord.Kind.Activity }?.meaning
            ?: myPlace?.alsoActivity?.takeIf { it.isNotBlank() }
        var (date, dateWords) = findDate(lower, today) ?: (null to null)
        val afterwards = afterwardsWords.containsMatchIn(lower)
        if (afterwards && dateWords != null && relativeDay.matches(dateWords.trim())) {
            // "great seeing you tonight! same again friday?": tonight was the night out, friday is the plan
            val withoutRelative = lower.replace(relativeDayWords, " ")
            val proper = findDate(withoutRelative, today)
            if (proper != null) {
                date = proper.first
                dateWords = proper.second
            }
        }
        val (time, timeWords) = findTime(lower) ?: (null to null)
        // About the past: "last night was class" (no day mentioned), or an after-the-night message where
        // the only day is "tonight"/"tomorrow". A proper day still counts: "great seeing you, same again friday?"
        val words = dateWords
        val onlyRelativeDay = words == null || relativeDay.matches(words.trim())
        val past = (pastWords.containsMatchIn(lower) && date == null) ||
            (afterwards && onlyRelativeDay)
        return Cues(
            date = date,
            dateWords = dateWords,
            time = time,
            timeWords = timeWords,
            activity = myActivity ?: findActivity(lower),
            place = myPlace?.meaning ?: findPlace(text.replace('’', '\'')),
            planWords = planWords.containsMatchIn(lower) || mine.any { it.kind == MyWord.Kind.PlanWord },
            change = changeWords.containsMatchIn(lower),
            cancel = cancelWords.containsMatchIn(lower),
            confirm = confirmWords.containsMatchIn(lower) && !lower.trimEnd().endsWith("?") && !maybeWords.containsMatchIn(lower),
            maybe = maybeWords.containsMatchIn(lower),
            past = past,
            automated = automatedWords.containsMatchIn(lower),
            question = lower.contains('?'),
            ignored = mine.any { it.kind == MyWord.Kind.Never },
            myPlace = myPlace != null,
        )
    }

    /** Reads messages one after another as a single thought; later messages win. */
    fun merge(earlier: Cues, later: Cues): Cues = Cues(
        date = later.date ?: earlier.date,
        dateWords = if (later.date != null) later.dateWords else earlier.dateWords,
        time = later.time ?: earlier.time,
        timeWords = if (later.time != null) later.timeWords else earlier.timeWords,
        activity = later.activity ?: earlier.activity,
        place = later.place ?: earlier.place,
        planWords = earlier.planWords || later.planWords,
        change = later.change,
        cancel = later.cancel,
        confirm = later.confirm,
        maybe = later.maybe,
        past = later.past,
        automated = earlier.automated || later.automated,
        question = later.question,
        ignored = earlier.ignored || later.ignored,
        myPlace = if (later.place != null) later.myPlace else earlier.myPlace,
    )

    /**
     * The day and time a plan is for. A time with no day means today, or tomorrow if that
     * time has already gone (with half an hour's grace for "see you at 7" sent at 7:10).
     */
    fun resolve(cues: Cues, sentAt: LocalDateTime): Pair<LocalDate?, LocalTime?> {
        val time = cues.time
        val date = cues.date ?: time?.let {
            val nowMinutes = sentAt.hour * 60 + sentAt.minute
            val cutoff = (nowMinutes - 30).coerceAtLeast(0)
            val planMinutes = it.hour * 60 + it.minute
            if (planMinutes >= cutoff) sentAt.toLocalDate() else sentAt.toLocalDate().plusDays(1)
        }
        return date to time
    }

    fun normalise(text: String): String =
        text.replace('’', '\'').replace('‘', '\'').lowercase()

    // ---------- Days ----------

    private val dayNames = mapOf(
        "monday" to DayOfWeek.MONDAY, "mon" to DayOfWeek.MONDAY,
        "tuesday" to DayOfWeek.TUESDAY, "tues" to DayOfWeek.TUESDAY, "tue" to DayOfWeek.TUESDAY,
        "wednesday" to DayOfWeek.WEDNESDAY, "weds" to DayOfWeek.WEDNESDAY, "wed" to DayOfWeek.WEDNESDAY,
        "thursday" to DayOfWeek.THURSDAY, "thurs" to DayOfWeek.THURSDAY, "thur" to DayOfWeek.THURSDAY,
        "thu" to DayOfWeek.THURSDAY,
        "friday" to DayOfWeek.FRIDAY, "fri" to DayOfWeek.FRIDAY,
        "saturday" to DayOfWeek.SATURDAY, "sat" to DayOfWeek.SATURDAY,
        "sunday" to DayOfWeek.SUNDAY, "sun" to DayOfWeek.SUNDAY,
    )

    /** Short day names that are also ordinary words ("sat down", "the sun") need a nudge to count. */
    private val ambiguousDays = setOf("mon", "wed", "sat", "sun", "thu", "tue")

    private val weekdayRegex = Regex(
        "\\b(?:(next|this|on|by|till|until)\\s+)?" +
            "(monday|tuesday|wednesday|thursday|friday|saturday|sunday|tues|tue|weds|wed|thurs|thur|thu|fri|sat|sun|mon)" +
            "(?:\\s+(week))?\\b(\\s*(?:night|morning|morn|afternoon|eve|evening)|\\s*[?!]|\\s*$)?"
    )

    private val monthFirst = Regex("\\b($monthGroup)\\.?\\s+(\\d{1,2})(?:st|nd|rd|th)?\\b")
    private val dayFirst = Regex("\\b(\\d{1,2})(?:st|nd|rd|th)?\\s+(?:of\\s+)?($monthGroup)\\b")
    private val ordinalOnly = Regex("\\b(\\d{1,2})(st|nd|rd|th)\\b")
    private val numericDate = Regex("(?<![\\d/])(\\d{1,2})/(\\d{1,2})(?:/(\\d{2,4}))?(?![\\d/])")

    private fun findDate(lower: String, today: LocalDate): Pair<LocalDate, String>? {
        explicitDate(lower, today)?.let { return it }

        Regex("\\bday\\s+after\\s+(?:tomorrow|tmrw|tmr)\\b").find(lower)?.let {
            return today.plusDays(2) to it.value
        }
        Regex("\\b(?:tomorrow|tmrw|tmr|tmoz|tomoz|tomorow|tommorow|tommorrow|2moro|2morrow|2mrw)\\b").find(lower)?.let {
            return today.plusDays(1) to it.value
        }
        Regex("\\b(?:today|tonight|tonite|2nite|this\\s+evening|this\\s+afternoon|this\\s+morning|later\\s+today)\\b")
            .find(lower)?.let { return today to it.value }

        for (m in weekdayRegex.findAll(lower)) {
            val prefix = m.groupValues[1]
            val name = m.groupValues[2]
            val weekAfter = m.groupValues[3].isNotEmpty()
            // A matched ending: "sat night", "sat?", or the day as the last word of the message
            val hasEnding = m.groups[4] != null
            if (name in ambiguousDays && prefix.isEmpty() && !hasEnding && !weekAfter) continue
            // "in the sun", "on the sat nav"
            val before = lower.substring(0, m.range.first).trimEnd()
            if (name in ambiguousDays && prefix.isEmpty() && (before.endsWith(" the") || before == "the")) continue
            val dow = dayNames[name] ?: continue
            var date = if (prefix == "next") {
                // "next friday" = the friday in next week
                today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)).with(TemporalAdjusters.nextOrSame(dow))
            } else {
                today.with(TemporalAdjusters.nextOrSame(dow))
            }
            if (weekAfter) date = date.plusWeeks(1) // "friday week"
            return date to m.value.trim()
        }

        Regex("\\b(next\\s+|this\\s+|the\\s+)?weekend\\b").find(lower)?.let {
            val next = it.groupValues[1].trim() == "next"
            val dow = today.dayOfWeek
            var sat = if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) today
            else today.with(TemporalAdjusters.next(DayOfWeek.SATURDAY))
            if (next) sat = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)).with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))
            return sat to it.value.trim()
        }
        return null
    }

    private fun explicitDate(lower: String, today: LocalDate): Pair<LocalDate, String>? {
        monthFirst.find(lower)?.let { m ->
            val month = monthNumber(m.groupValues[1])
            val day = m.groupValues[2].toInt()
            makeDate(today, day, month, null)?.let { return it to m.value }
        }
        dayFirst.find(lower)?.let { m ->
            val day = m.groupValues[1].toInt()
            val month = monthNumber(m.groupValues[2])
            makeDate(today, day, month, null)?.let { return it to m.value }
        }
        numericDate.find(lower)?.let { m ->
            val day = m.groupValues[1].toInt()
            val month = m.groupValues[2].toInt()
            val year = m.groupValues[3].takeIf { it.isNotEmpty() }?.toInt()?.let { if (it < 100) 2000 + it else it }
            makeDate(today, day, month, year)?.let { return it to m.value }
        }
        ordinalOnly.find(lower)?.let { m ->
            val day = m.groupValues[1].toInt()
            // "the 14th": this month, or next month if the 14th has gone
            val thisMonth = runCatching { today.withDayOfMonth(day) }.getOrNull()
            val date = when {
                thisMonth != null && !thisMonth.isBefore(today) -> thisMonth
                else -> runCatching { today.plusMonths(1).withDayOfMonth(day) }.getOrNull()
            }
            if (date != null) return date to m.value
        }
        return null
    }

    private fun monthNumber(word: String): Int {
        months.forEachIndexed { i, pattern -> if (Regex("^(?:$pattern)$").matches(word)) return i + 1 }
        return 0
    }

    private fun makeDate(today: LocalDate, day: Int, month: Int, year: Int?): LocalDate? {
        if (month !in 1..12 || day !in 1..31) return null
        val y = year ?: today.year
        val date = runCatching { LocalDate.of(y, month, day) }.getOrNull() ?: return null
        // "5th jan" said in december means next year
        if (year == null && date.isBefore(today.minusDays(1))) {
            return runCatching { LocalDate.of(y + 1, month, day) }.getOrNull()
        }
        return date
    }

    // ---------- Times ----------

    private val ampm = Regex("(?<![\\d£$€.:])(\\d{1,2})(?:[:.](\\d{2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.)(?:ish)?(?![a-z])")
    private val halfPast = Regex("\\bhalf\\s+(?:past\\s+)?$NUM\\b")
    private val quarter = Regex("\\bquarter\\s+(past|to)\\s+$NUM\\b")
    private val clock = Regex("(?<![\\d£$€.,])([01]?\\d|2[0-3])[:.]([0-5]\\d)(?![\\d.%])")
    private val oclock = Regex("\\b$NUM\\s*(?:o'?clock|ish)\\b")
    private val prepNumber = Regex(
        "(?:\\b(?:at|for|from|around|about|by|till|until|after|before|say|like|make\\s+it|how\\s+about|what\\s+about)|@)\\s+(?:about\\s+|around\\s+)?(\\d{1,2})(?![\\d:./%£])" +
            "(?!\\s*(?:people|ppl|person|of\\s+us|of\\s+them|pints?|mins?|minutes?|hours?|hrs?|days?|weeks?|months?|" +
            "years?|yrs?|quid|pounds?|percent|times?|x\\b|st\\b|nd\\b|rd\\b|th\\b|items?|kids?|adults?|tickets?|seats?|nights?|k\\b))"
    )
    private val prepWord = Regex(
        "\\b(?:at|around|about|by|till|until)\\s+(?:about\\s+|around\\s+)?" +
            "(one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve)\\b" +
            "(?!\\s*(?:people|of\\s+us|of\\s+them|pints?|mins?|minutes?|hours?|days?|weeks?|point|thing|more|or\\s+two))"
    )

    private fun findTime(lower: String): Pair<LocalTime, String>? {
        val morning = morningWords.containsMatchIn(lower)

        ampm.find(lower)?.let { m ->
            val h = m.groupValues[1].toInt()
            val min = m.groupValues[2].toIntOrNull() ?: 0
            val pm = m.groupValues[3].startsWith("p")
            if (h in 1..12 && min in 0..59) {
                val hour = (h % 12) + if (pm) 12 else 0
                return LocalTime.of(hour, min) to m.value.trim()
            }
        }
        halfPast.find(lower)?.let { m ->
            val h = hourOf(m.groupValues[1])
            if (h != null && h in 1..12) return LocalTime.of(guessHour(h, morning), 30) to m.value
        }
        quarter.find(lower)?.let { m ->
            val h = hourOf(m.groupValues[2])
            if (h != null && h in 1..12) {
                val base = guessHour(h, morning)
                val t = if (m.groupValues[1] == "past") LocalTime.of(base, 15) else LocalTime.of(base, 0).minusMinutes(15)
                return t to m.value
            }
        }
        clock.find(lower)?.let { m ->
            val raw = m.groupValues[1]
            val h = raw.toInt()
            val min = m.groupValues[2].toInt()
            // "09:30" and "19:00" say exactly what they mean; "7.30" needs a guess
            val hour = if (raw.startsWith("0") || h >= 13 || h == 0) h else guessHour(h, morning)
            return LocalTime.of(hour, min) to m.value
        }
        oclock.find(lower)?.let { m ->
            val h = hourOf(m.groupValues[1])
            if (h != null && h in 1..12) return LocalTime.of(guessHour(h, morning), 0) to m.value
        }
        prepNumber.find(lower)?.let { m ->
            val h = m.groupValues[1].toInt()
            if (h in 1..12) return LocalTime.of(guessHour(h, morning), 0) to m.value.trim()
            if (h in 13..23) return LocalTime.of(h, 0) to m.value.trim()
        }
        prepWord.find(lower)?.let { m ->
            val h = hourOf(m.groupValues[1])
            if (h != null) return LocalTime.of(guessHour(h, morning), 0) to m.value
        }
        Regex("\\b(?:noon|midday)\\b").find(lower)?.let { return LocalTime.NOON to it.value }
        Regex("\\blunch\\s*time\\b").find(lower)?.let { return LocalTime.of(12, 30) to it.value }
        Regex("\\bafter\\s+work\\b").find(lower)?.let { return LocalTime.of(17, 30) to it.value }
        return null
    }

    private fun hourOf(s: String): Int? = s.toIntOrNull() ?: numberWords[s]

    /** Plans between friends are mostly afternoons and evenings: "at 7" means 7pm unless it's breakfast. */
    private fun guessHour(h: Int, morning: Boolean): Int = when {
        h == 12 -> 12
        morning -> h
        h in 1..11 -> h + 12
        else -> h
    }

    // ---------- What and where ----------

    private fun findActivity(lower: String): String? =
        activities.mapNotNull { (re, label) -> re.find(lower)?.let { it.range.first to label } }
            .minByOrNull { it.first }?.second

    private val placeRegex = Regex(
        "(?:\\b[Aa]t|@)\\s+((?:[Tt]he\\s+)?[A-Z][\\w'&-]*(?:\\s+(?:[A-Z][\\w'&-]*|of|on|the|and|&|de|la)){0,4})"
    )
    private val notPlaces = setOf(
        "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday",
        "Mon", "Tue", "Tues", "Wed", "Weds", "Thu", "Thur", "Thurs", "Fri", "Sat", "Sun",
        "Today", "Tonight", "Tomorrow", "Christmas", "Xmas", "Easter", "Half", "Quarter",
        "I", "I'm", "Im", "Ill", "I'll", "Least", "Lunch", "Dinner", "Breakfast", "Brunch", "Noon",
        "Midday", "Some", "Any", "All", "Last", "First", "The", "Work", "Home",
        "January", "February", "March", "April", "May", "June", "July", "August", "September",
        "October", "November", "December", "Jan", "Feb", "Mar", "Apr", "Jun", "Jul", "Aug",
        "Sep", "Sept", "Oct", "Nov", "Dec",
    )
    private val trailingFillers = setOf("of", "on", "the", "and", "&", "de", "la", "The")

    private fun findPlace(text: String): String? {
        val lower = text.lowercase()
        Regex("\\b(?:at|round|to|back\\s+to)\\s+(mine|yours|ours)\\b").find(lower)?.let { return it.groupValues[1] }
        Regex("\\b(?:in|into)\\s+town\\b").find(lower)?.let { return "town" }
        Regex("\\b(?:in|into)\\s+(?:the\\s+)?(?:city\\s+centre|city\\s+center)\\b").find(lower)?.let { return "the city centre" }

        for (m in placeRegex.findAll(text)) {
            val all = m.groupValues[1].split(Regex("\\s+"))
            // Stop at a day or time word: "Wetherspoons on Friday" is just "Wetherspoons"
            val cut = all.drop(1).indexOfFirst { it in notPlaces && !it.equals("the", ignoreCase = true) }
            val words = (if (cut >= 0) all.take(cut + 1) else all).toMutableList()
            while (words.isNotEmpty() && words.last() in trailingFillers) words.removeAt(words.lastIndex)
            if (words.isEmpty()) continue
            val firstReal = words.firstOrNull { !it.equals("the", ignoreCase = true) } ?: continue
            if (firstReal in notPlaces || firstReal.trimEnd('\'', 's') in notPlaces) continue
            val place = words.joinToString(" ")
            return if (place.startsWith("The ")) "the " + place.removePrefix("The ") else place
        }
        return null
    }
}
