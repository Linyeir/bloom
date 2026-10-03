package net.linyeir.bloom.settings

import java.time.DayOfWeek
import java.time.LocalDate

enum class DotState { Done, Today, Open }

data class Dot(val day: LocalDate, val state: DotState)

/** Week dots Monday to Sunday (Q24, Q73): one dot per day, whatever the program. */
object WeekDots {
    fun week(today: LocalDate, doneDays: Set<Long>): List<Dot> {
        val monday = today.with(DayOfWeek.MONDAY)
        return (0L..6L).map { i ->
            val day = monday.plusDays(i)
            val state = when {
                day.toEpochDay() in doneDays -> DotState.Done
                day == today -> DotState.Today
                else -> DotState.Open
            }
            Dot(day, state)
        }
    }

    /**
     * After a break (Q24, Q33): there was a session before, but neither today nor yesterday. The start
     * screen then shows a kind line about beginning again, without naming what was missed.
     */
    fun isFreshStart(today: LocalDate, doneDays: Set<Long>): Boolean {
        if (doneDays.isEmpty()) return false
        val t = today.toEpochDay()
        return t !in doneDays && (t - 1) !in doneDays
    }
}
