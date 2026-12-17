package com.wellsey.stillon.detect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Example messages, all "sent" on Monday 7 December 2026. */
class PlanDetectorTest {
    private val monday = LocalDate.of(2026, 12, 7)
    private fun read(text: String) = PlanDetector.read(text, monday)
    private fun at(h: Int, m: Int = 0) = LocalTime.of(h, m)

    @Test fun drinksFridayAtSeven() {
        val c = read("Drinks Friday at 7?")
        assertTrue(c.isPlan)
        assertEquals("Drinks", c.activity)
        assertEquals(LocalDate.of(2026, 12, 11), c.date)
        assertEquals(at(19), c.time)
    }

    @Test fun britishHalfSeven() {
        val c = read("fancy a pint tomorrow, half 7 at the Red Lion?")
        assertTrue(c.isPlan)
        assertEquals(LocalDate.of(2026, 12, 8), c.date)
        assertEquals(at(19, 30), c.time)
        assertEquals("the Red Lion", c.place)
    }

    @Test fun pmTimesAndPlaces() {
        val c = read("Booked a table at Dishoom for 8.30pm on Saturday")
        assertTrue(c.isPlan)
        assertEquals(at(20, 30), c.time)
        assertEquals(LocalDate.of(2026, 12, 12), c.date)
        assertEquals("Dishoom", c.place)
    }

    @Test fun placeStopsAtDayWords() {
        assertEquals("Wetherspoons", read("meet at Wetherspoons on Friday").place)
    }

    @Test fun tableForTwoIsNotATime() {
        val c = read("booked a table for 2 people")
        assertNull(c.time)
        assertFalse(c.isPlan)
    }

    @Test fun morningStaysMorning() {
        assertEquals(at(9), read("breakfast at 9 tomorrow?").time)
        assertEquals(at(10, 30), read("coffee 10:30am thursday").time)
    }

    @Test fun twentyFourHourClock() {
        assertEquals(at(19), read("cinema at 19:00 on weds").time)
    }

    @Test fun explicitDates() {
        assertEquals(LocalDate.of(2026, 12, 19), read("party on the 19th, you coming?").date)
        assertEquals(LocalDate.of(2026, 12, 24), read("xmas do 24th dec").date)
        assertEquals(LocalDate.of(2027, 1, 3), read("lunch 3 jan?").date)
        assertEquals(LocalDate.of(2026, 12, 15), read("gig on 15/12").date)
    }

    @Test fun nextFridayAndFridayWeek() {
        assertEquals(LocalDate.of(2026, 12, 18), read("dinner next friday?").date)
        assertEquals(LocalDate.of(2026, 12, 18), read("dinner friday week?").date)
    }

    @Test fun ambiguousShortDays() {
        assertNull(read("I sat down for a bit").date)
        assertNull(read("lovely in the sun").date)
        assertEquals(LocalDate.of(2026, 12, 12), read("footy sat?").date)
        assertEquals(LocalDate.of(2026, 12, 12), read("drinks sat night").date)
    }

    @Test fun weekend() {
        assertEquals(LocalDate.of(2026, 12, 12), read("bbq this weekend?").date)
    }

    @Test fun tonightIsToday() {
        val c = read("are you free tonight?")
        assertTrue(c.isPlan)
        assertEquals(monday, c.date)
    }

    @Test fun pastIsNotAPlan() {
        assertFalse(read("drinks last night were class").isPlan)
        assertFalse(read("did you see the match yesterday at 3").isPlan)
    }

    @Test fun pastThenFuture() {
        assertTrue(read("last night was a laugh, same again friday at 8?").isPlan)
    }

    @Test fun ordinaryChatIsNotAPlan() {
        assertFalse(read("haha that's mental").isPlan)
        assertFalse(read("did you get home ok").isPlan)
        assertFalse(read("I've got 2 kids at home").isPlan)
    }

    @Test fun codesAreIgnored() {
        assertFalse(read("Your verification code is 482913. Do not share it. Valid till 7pm").isPlan)
    }

    @Test fun businessAppointment() {
        val c = read("Reminder: your dentist appointment is on 14 Dec at 3:15pm")
        assertTrue(c.isPlan)
        assertEquals("Dentist", c.activity)
        assertEquals(at(15, 15), c.time)
    }

    @Test fun cancelling() {
        val c = read("so sorry, can't make it tonight, something's come up")
        assertTrue(c.cancel)
        assertFalse(c.isPlan)
    }

    @Test fun changing() {
        val c = read("can we make it 8 instead?")
        assertTrue(c.change)
        assertEquals(at(20), c.time)
    }

    @Test fun confirming() {
        assertTrue(read("sounds good, see you then").confirm)
        assertFalse(read("are we still on?").confirm)
    }

    @Test fun mineAndYours() {
        assertEquals("mine", read("come round mine at 6").place)
    }

    @Test fun mergingTwoMessages() {
        val first = read("fancy the cinema?")
        val second = read("thursday 7.30?")
        assertFalse(second.isPlan)
        val both = PlanDetector.merge(first, second)
        assertTrue(both.isPlan)
        assertEquals("Cinema", both.activity)
        assertEquals(at(19, 30), both.time)
        assertEquals(LocalDate.of(2026, 12, 10), both.date)
    }

    @Test fun timeWithNoDayRollsToTomorrowOnceItHasGone() {
        val c = read("let's meet at 6")
        val morning = PlanDetector.resolve(c, LocalDateTime.of(monday, at(10)))
        assertEquals(monday, morning.first)
        val late = PlanDetector.resolve(c, LocalDateTime.of(monday, at(21)))
        assertEquals(monday.plusDays(1), late.first)
    }

    // ---------- Your own words ----------

    private val myWords = listOf(
        MyWord("spoons", MyWord.Kind.Place, "Wetherspoons", "Drinks"),
        MyWord("the usual", MyWord.Kind.Activity, "Curry"),
        MyWord("you out", MyWord.Kind.PlanWord),
        MyWord("standup", MyWord.Kind.Never),
    )
    private fun mine(text: String) = PlanDetector.read(text, monday, myWords)

    @Test fun spoonsIsWetherspoonsAndDrinks() {
        val c = mine("spoons friday at 8?")
        assertTrue(c.isPlan)
        assertEquals("Wetherspoons", c.place)
        assertEquals("Drinks", c.activity)
        assertEquals(at(20), c.time)
    }

    @Test fun spoonsWithApostropheAndCapitals() {
        assertEquals("Wetherspoons", mine("'Spoons tomorrow?").place)
        assertNull(mine("pass me the teaspoons").place.takeIf { it == "Wetherspoons" })
    }

    @Test fun placeWithoutActivityStillCounts() {
        val c = PlanDetector.read("spoons tonight", monday, listOf(MyWord("spoons", MyWord.Kind.Place, "Wetherspoons")))
        assertTrue(c.isPlan)
        assertNull(c.activity)
        assertTrue(c.myPlace)
    }

    @Test fun myActivityWins() {
        assertEquals("Curry", mine("the usual on saturday?").activity)
    }

    @Test fun myPlanWords() {
        assertTrue(mine("you out tomorrow?").isPlan)
        assertFalse(read("you out tomorrow?").isPlan)
    }

    @Test fun neverAPlan() {
        assertFalse(mine("let's move standup to 10am tomorrow").isPlan)
        assertTrue(read("let's move standup to 10am tomorrow").isPlan)
    }

    @Test fun halfFinishedWordsAreIgnored() {
        assertFalse(MyWord("spoons", MyWord.Kind.Place).isValid)
        assertFalse(MyWord(" ", MyWord.Kind.PlanWord).isValid)
    }

    // ---------- Who's coming ----------

    @Test fun maybeIsNotYes() {
        val c = read("maybe, I'll let you know")
        assertTrue(c.maybe)
        assertFalse(c.confirm)
    }

    @Test fun inIsYes() {
        val c = read("I'm in 🍻")
        assertTrue(c.confirm)
        assertFalse(c.maybe)
    }

    @Test fun mightComeIsMaybe() {
        assertTrue(read("might come for one").maybe)
        assertTrue(read("not sure yet, depends on work").maybe)
    }

    // ---------- After a night out ----------

    @Test fun thanksForTonightIsNotAPlan() {
        val c = read(
            "It was great to see you tonight, man! Hope you had a great time and don't feel too bad " +
                "tomorrow 🤣. Take it easy and we'll see you soon! Xx"
        )
        assertTrue(c.past)
        assertFalse(c.isPlan)
    }

    @Test fun seeYouSoonIsAGoodbye() {
        assertFalse(read("see you soon!").planWords)
        assertFalse(read("see ya later mate").planWords)
        assertTrue(read("see you tomorrow at 7").isPlan)
    }

    @Test fun afterwardsButMakingANewPlan() {
        assertTrue(read("great seeing you tonight! same again friday at 8?").isPlan)
    }

    @Test fun getHomeSafe() {
        assertFalse(read("get home safe! drinks were class tonight").isPlan)
    }

    // ---------- Reactions aren't messages ----------

    @Test fun likesQuotingAPlanAreNoise() {
        assertTrue(
            Noise.isNoise(
                "Liked your message: \"Helloo - Just to let you know, Saturday night is still going on at mine " +
                    "by the way 😁. You're more than welcome to come join if you like! Anytime after 6 would be grand! Xxx\""
            )
        )
        assertTrue(Noise.isNoise("Reacted 😂 to your message: \"drinks friday at 7?\""))
        assertTrue(Noise.isNoise("Reacted ❤️ to your message"))
        assertTrue(Noise.isNoise("Dave reacted 👍 to your message"))
        assertTrue(Noise.isNoise("Reacted 👍 to: \"spoons at 8\""))
        assertTrue(Noise.isNoise("Liked “Drinks Friday at 7?”"))
        assertTrue(Noise.isNoise("Laughed at \"see you at half 7\""))
        assertTrue(Noise.isNoise("Loved a message"))
        assertTrue(Noise.isNoise("Sent you a reel by gigsuk"))
        assertTrue(Noise.isNoise("3 new messages"))
    }

    @Test fun realMessagesStartingWithReactionWordsAreKept() {
        assertFalse(Noise.isNoise("Liked the film, drinks friday at 7?"))
        assertFalse(Noise.isNoise("loved last night, same again saturday?"))
        assertFalse(Noise.isNoise("I sent a message to the group, spoons at 8?"))
        assertFalse(Noise.isNoise("Saturday night is still going on at mine, anytime after 6!"))
    }
}
