package net.linyeir.bloom.reminder

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

object ReminderTime {
    /**
     * The next reminder time after [now] on one of [days], [minutes] after midnight,
     * or null when no day is chosen.
     */
    fun next(now: LocalDateTime, minutes: Int, days: Set<DayOfWeek>): LocalDateTime? {
        if (days.isEmpty()) return null
        val time = LocalTime.of((minutes / 60).coerceIn(0, 23), (minutes % 60).coerceIn(0, 59))
        for (i in 0L..7L) {
            val candidate = now.toLocalDate().plusDays(i).atTime(time)
            if (candidate.isAfter(now) && candidate.dayOfWeek in days) return candidate
        }
        return null
    }
}
