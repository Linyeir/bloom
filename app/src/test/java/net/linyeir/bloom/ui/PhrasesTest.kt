package net.linyeir.bloom.ui

import net.linyeir.bloom.settings.WeekDots
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PhrasesTest {
    /** A Thursday. */
    private val today = LocalDate.of(2026, 10, 1)

    private fun week(vararg daysAgo: Long) =
        Phrases.doneDays(WeekDots.week(today, daysAgo.map { today.minusDays(it).toEpochDay() }.toSet()), today, "today")

    @Test
    fun listsReadLikeASentence() {
        assertEquals("", Phrases.list(emptyList()))
        assertEquals("a", Phrases.list(listOf("a")))
        assertEquals("a and b", Phrases.list(listOf("a", "b")))
        assertEquals("a, b and c", Phrases.list(listOf("a", "b", "c")))
    }

    @Test
    fun titlesFitIntoASentence() {
        assertEquals("push-up and rotation", Phrases.inSentence("Push-up + Rotation"))
        assertEquals("Lunges, crunches and push-ups", Phrases.listOfTitles(listOf("Lunges", "Crunches", "Push-ups")))
    }

    @Test
    fun onlyDoneDaysOfThisWeekAreNamed() {
        assertEquals("Monday and Tuesday", week(2, 3))
        assertEquals("Monday and today", week(0, 3))
        assertEquals("today", week(0))
        assertEquals("", week())
        // Last Sunday belongs to the week before
        assertEquals("", week(4))
    }

    @Test
    fun timeLeftIsSaidInWords() {
        assertEquals(TimeLeft.Breaths, Phrases.timeLeft(5_000))
        assertEquals(TimeLeft.UnderAMinute, Phrases.timeLeft(40_000))
        assertEquals(TimeLeft.AboutAMinute, Phrases.timeLeft(60_000))
        assertEquals(TimeLeft.Minutes(2), Phrases.timeLeft(90_000))
        assertEquals(TimeLeft.Minutes(3), Phrases.timeLeft(170_000))
    }
}
