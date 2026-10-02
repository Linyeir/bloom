package net.linyeir.bloom.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeekDotsTest {
    private val friday = LocalDate.of(2026, 10, 2)

    @Test
    fun weekStartsMondayAndMarksDoneAndToday() {
        val done = setOf(friday.minusDays(4).toEpochDay(), friday.minusDays(3).toEpochDay())
        val dots = WeekDots.week(friday, done)
        assertEquals(7, dots.size)
        assertEquals(LocalDate.of(2026, 9, 28), dots.first().day)
        assertEquals(listOf(DotState.Done, DotState.Done, DotState.Open, DotState.Open, DotState.Today, DotState.Open, DotState.Open), dots.map { it.state })
    }

    @Test
    fun doneTodayWinsOverToday() {
        val dots = WeekDots.week(friday, setOf(friday.toEpochDay()))
        assertEquals(DotState.Done, dots[4].state)
    }

    @Test
    fun freshStartOnlyAfterAGap() {
        assertFalse(WeekDots.isFreshStart(friday, emptySet()))
        assertFalse(WeekDots.isFreshStart(friday, setOf(friday.minusDays(1).toEpochDay())))
        assertFalse(WeekDots.isFreshStart(friday, setOf(friday.toEpochDay())))
        assertTrue(WeekDots.isFreshStart(friday, setOf(friday.minusDays(2).toEpochDay())))
    }
}
