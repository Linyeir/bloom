package net.linyeir.bloom.settings

import java.time.DayOfWeek
import java.time.LocalDate

enum class DotState { Done, Today, Open }

data class Dot(val day: LocalDate, val state: DotState)

/** Wochenpunkte Mo–So (Q24, Q73): ein Punkt pro Tag, egal welches Programm. */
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
     * Nach einer Pause (Q24, Q33): Es gab schon einmal eine Session, aber weder heute noch gestern.
     * Dann zeigt der Startbildschirm einen freundlichen Neuanfang-Satz, ohne das Verpasste zu nennen.
     */
    fun isFreshStart(today: LocalDate, doneDays: Set<Long>): Boolean {
        if (doneDays.isEmpty()) return false
        val t = today.toEpochDay()
        return t !in doneDays && (t - 1) !in doneDays
    }
}
