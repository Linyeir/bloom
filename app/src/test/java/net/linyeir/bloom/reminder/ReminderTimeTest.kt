package net.linyeir.bloom.reminder

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime

class ReminderTimeTest {
    private val weekdays = DayOfWeek.entries.filter { it.value <= 5 }.toSet()

    @Test
    fun laterTodayIfStillAhead() {
        val now = LocalDateTime.of(2026, 9, 28, 6, 0) // Montag
        assertEquals(LocalDateTime.of(2026, 9, 28, 6, 45), ReminderTime.next(now, 6 * 60 + 45, weekdays))
    }

    @Test
    fun skipsToNextChosenDay() {
        val now = LocalDateTime.of(2026, 10, 2, 7, 0) // Freitag, nach der Zeit
        assertEquals(LocalDateTime.of(2026, 10, 5, 6, 45), ReminderTime.next(now, 6 * 60 + 45, weekdays))
    }

    @Test
    fun sameDayNextWeekIfOnlyDay() {
        val now = LocalDateTime.of(2026, 9, 28, 6, 45) // genau zur Zeit: nicht noch einmal
        assertEquals(LocalDateTime.of(2026, 10, 5, 6, 45), ReminderTime.next(now, 6 * 60 + 45, setOf(DayOfWeek.MONDAY)))
    }

    @Test
    fun noDaysNoReminder() {
        assertEquals(null, ReminderTime.next(LocalDateTime.of(2026, 9, 28, 6, 0), 400, emptySet()))
    }
}
