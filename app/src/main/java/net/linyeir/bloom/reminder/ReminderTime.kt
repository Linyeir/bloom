package net.linyeir.bloom.reminder

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

object ReminderTime {
    /**
     * Nächster Erinnerungszeitpunkt nach [now] an einem der [days] um [minutes] nach Mitternacht,
     * oder null, wenn kein Tag gewählt ist.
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
