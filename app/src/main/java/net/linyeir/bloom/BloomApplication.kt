package net.linyeir.bloom

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import net.linyeir.bloom.audio.ToneSynth
import net.linyeir.bloom.audio.VoicePlayer
import net.linyeir.bloom.content.ContentRepository
import net.linyeir.bloom.reminder.ReminderReceiver
import net.linyeir.bloom.reminder.ReminderScheduler
import net.linyeir.bloom.session.SessionController
import net.linyeir.bloom.session.SoundCheck
import net.linyeir.bloom.settings.SettingsRepository

/** Handverdrahtete Abhängigkeiten (Q62: kein DI-Framework). */
class AppContainer(app: Application) {
    val scope: CoroutineScope = MainScope()
    val content = ContentRepository(app.assets)
    val voice = VoicePlayer(app, scope)
    val tones = ToneSynth()
    val settings = SettingsRepository(app, scope)
    val session = SessionController(app, scope, content, voice, tones, settings)
    val reminders = ReminderScheduler(app)
    val soundCheck = SoundCheck(session.environment, voice, tones) { line ->
        runCatching { content.appLines().lines[line] }.getOrNull()
    }
}

class BloomApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        ReminderReceiver.ensureChannel(this)
        // Erinnerung neu planen, sobald sich ihre Einstellungen ändern.
        container.scope.launch {
            container.settings.settings
                .filterNotNull()
                .map { Triple(it.reminderOn, it.reminderMinutes, it.reminderDays) }
                .distinctUntilChanged()
                .collect { container.reminders.schedule(container.settings.current) }
        }
    }
}
