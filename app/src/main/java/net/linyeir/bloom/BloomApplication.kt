package net.linyeir.bloom

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import net.linyeir.bloom.audio.ToneSynth
import net.linyeir.bloom.audio.VoicePlayer
import net.linyeir.bloom.content.ContentRepository
import net.linyeir.bloom.content.FunFacts
import net.linyeir.bloom.grow.GrowStore
import net.linyeir.bloom.reminder.ReminderReceiver
import net.linyeir.bloom.reminder.ReminderScheduler
import net.linyeir.bloom.session.SessionController
import net.linyeir.bloom.session.SoundCheck
import net.linyeir.bloom.settings.SettingsRepository

/** Hand-wired dependencies (Q62: no DI framework). */
class AppContainer(app: Application) {
    val scope: CoroutineScope = MainScope()
    val content = ContentRepository(app.assets)
    val voice = VoicePlayer(app, scope)
    val tones = ToneSynth()
    val settings = SettingsRepository(app, scope)
    val session = SessionController(app, scope, content, voice, tones, settings)
    val reminders = ReminderScheduler(app)
    val grow = GrowStore(app, scope, content)
    val funFacts = FunFacts(content)

    /** The program last chosen in the start menu, so the start screen comes back to it. */
    var lastProgramId: String? = null

    /** "New exercises" after six weeks: the start screen opens Grow's "Pick your three" right away. */
    var growPickRequested = false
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
        endQuietModeOnCrash()
        ReminderReceiver.ensureChannel(this)
        container.scope.launch(Dispatchers.Default) { container.tones.prepare() }
        // Reschedule the reminder whenever its settings change.
        container.scope.launch {
            container.settings.settings
                .filterNotNull()
                .map { Triple(it.reminderOn, it.reminderMinutes, it.reminderDays) }
                .distinctUntilChanged()
                .collect { container.reminders.schedule(container.settings.current) }
        }
    }

    /** A crash during a session must not leave the phone silent. */
    private fun endQuietModeOnCrash() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { container.session.environment.quietOff() }
            previous?.uncaughtException(thread, error)
        }
    }
}
