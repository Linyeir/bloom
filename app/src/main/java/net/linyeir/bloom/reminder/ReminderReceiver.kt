package net.linyeir.bloom.reminder

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import net.linyeir.bloom.BloomApplication
import net.linyeir.bloom.MainActivity
import net.linyeir.bloom.R
import java.time.LocalDate
import kotlin.random.Random

/**
 * Zeigt die Morgen-Erinnerung (Q55) und plant den nächsten Termin. Reagiert außerdem auf Neustart,
 * Zeit- und Zeitzonenwechsel sowie App-Updates, weil Android geplante Alarme dabei vergisst.
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as BloomApplication).container
        val done = goAsync()
        container.scope.launch {
            try {
                val s = container.settings.settings.filterNotNull().first()
                if (intent.action == ACTION_REMIND && s.reminderOn) {
                    // Wer heute schon da war, bekommt keine Erinnerung mehr.
                    if (LocalDate.now().toEpochDay() !in s.doneDays) show(context)
                }
                container.reminders.schedule(s)
            } finally {
                done.finish()
            }
        }
    }

    private fun show(context: Context) {
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = context.getSystemService(NotificationManager::class.java)
        ensureChannel(context)
        val titles = context.resources.getStringArray(R.array.reminder_titles)
        val texts = context.resources.getStringArray(R.array.reminder_texts)
        val i = Random.nextInt(titles.size)

        val open = PendingIntent.getActivity(
            context, 1,
            Intent(context, MainActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val begin = PendingIntent.getActivity(
            context, 2,
            Intent(context, MainActivity::class.java)
                .setAction(MainActivity.ACTION_BEGIN)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(titles[i])
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(Notification.Action.Builder(null, context.getString(R.string.begin), begin).build())
        texts.getOrNull(i)?.takeIf { it.isNotBlank() }?.let { builder.setContentText(it) }
        nm.notify(NOTIFICATION_ID, builder.build())
    }

    companion object {
        const val ACTION_REMIND = "net.linyeir.bloom.REMIND"
        const val CHANNEL_ID = "reminder"
        const val NOTIFICATION_ID = 7

        /** Leiser Kanal: kein Ton, keine Vibration. Einstellbar in den Android-Einstellungen. */
        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(CHANNEL_ID, context.getString(R.string.channel_reminder), NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }
}
