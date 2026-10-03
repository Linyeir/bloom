package net.linyeir.bloom.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import net.linyeir.bloom.settings.Settings
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Schedules the morning reminder (Q5, Q66): AlarmManager.setWindow with a ten-minute window, no
 * exact-alarm permission. Only the next reminder is ever scheduled, never a repeating one.
 */
class ReminderScheduler(private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun schedule(s: Settings, now: LocalDateTime = LocalDateTime.now()) {
        val pending = pendingIntent()
        alarms.cancel(pending)
        if (!s.reminderOn) return
        val next = ReminderTime.next(now, s.reminderMinutes, s.reminderDays) ?: return
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        alarms.setWindow(AlarmManager.RTC_WAKEUP, at, WINDOW_MS, pending)
    }

    private fun pendingIntent(): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_REMIND),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private companion object {
        const val WINDOW_MS = 10 * 60_000L
    }
}
