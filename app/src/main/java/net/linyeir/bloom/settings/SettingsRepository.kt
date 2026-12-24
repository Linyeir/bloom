package net.linyeir.bloom.settings

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate

private val Context.settingsStore by preferencesDataStore(name = "settings")

/** Stores [Settings] on the device with DataStore (Q65, no cloud backup). */
class SettingsRepository(context: Context, private val scope: CoroutineScope) {
    private val store = context.applicationContext.settingsStore

    /** null while nothing is loaded yet (so onboarding does not flash up). */
    val settings: StateFlow<Settings?> = store.data
        .map { it.toSettings() }
        .stateIn(scope, SharingStarted.Eagerly, null)

    /** The current settings, or the defaults. */
    val current: Settings get() = settings.value ?: Settings()

    fun update(block: (Settings) -> Settings) {
        scope.launch { store.edit { prefs -> prefs.write(block(prefs.toSettings())) } }
    }

    fun markDone(day: LocalDate) = update { s ->
        val keepFrom = day.minusDays(KEEP_DAYS).toEpochDay()
        s.copy(doneDays = (s.doneDays + day.toEpochDay()).filter { it >= keepFrom }.toSet())
    }

    private fun Preferences.toSettings(): Settings {
        val d = Settings()
        return Settings(
            onboarded = this[ONBOARDED] ?: d.onboarded,
            palette = this[PALETTE] ?: d.palette,
            voice = this[VOICE] ?: d.voice,
            weekView = WeekView.of(this[WEEK_VIEW], oldDots = this[SHOW_DOTS]),
            reminderOn = this[REMINDER_ON] ?: d.reminderOn,
            reminderMinutes = this[REMINDER_MINUTES] ?: d.reminderMinutes,
            reminderDays = this[REMINDER_DAYS]?.mapNotNull { it.toIntOrNull()?.takeIf { v -> v in 1..7 }?.let(DayOfWeek::of) }?.toSet()
                ?: d.reminderDays,
            quietMode = this[QUIET] ?: d.quietMode,
            keepScreenOn = this[SCREEN_ON] ?: d.keepScreenOn,
            voiceVolume = this[VOICE_VOLUME] ?: d.voiceVolume,
            gongVolume = this[GONG_VOLUME] ?: d.gongVolume,
            holdSeconds = (this[HOLD_SECONDS] ?: d.holdSeconds).coerceIn(Settings.HOLD_RANGE),
            vibration = this[VIBRATION] ?: d.vibration,
            skippedSteps = this[SKIPPED] ?: d.skippedSteps,
            doneDays = this[DONE_DAYS]?.mapNotNull { it.toLongOrNull() }?.toSet() ?: d.doneDays,
            wordHints = this[WORD_HINTS] ?: d.wordHints,
        )
    }

    private fun MutablePreferences.write(s: Settings) {
        this[ONBOARDED] = s.onboarded
        this[PALETTE] = s.palette
        this[VOICE] = s.voice
        this[WEEK_VIEW] = s.weekView.id
        this[REMINDER_ON] = s.reminderOn
        this[REMINDER_MINUTES] = s.reminderMinutes
        this[REMINDER_DAYS] = s.reminderDays.map { it.value.toString() }.toSet()
        this[QUIET] = s.quietMode
        this[SCREEN_ON] = s.keepScreenOn
        this[VOICE_VOLUME] = s.voiceVolume
        this[GONG_VOLUME] = s.gongVolume
        this[HOLD_SECONDS] = s.holdSeconds
        this[VIBRATION] = s.vibration
        this[SKIPPED] = s.skippedSteps
        this[DONE_DAYS] = s.doneDays.map { it.toString() }.toSet()
        this[WORD_HINTS] = s.wordHints
    }

    private companion object {
        const val KEEP_DAYS = 400L
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val PALETTE = stringPreferencesKey("palette")
        val VOICE = stringPreferencesKey("voice")
        val WEEK_VIEW = stringPreferencesKey("week_view")

        /** Only read, from before [WEEK_VIEW]. */
        val SHOW_DOTS = booleanPreferencesKey("show_dots")
        val REMINDER_ON = booleanPreferencesKey("reminder_on")
        val REMINDER_MINUTES = intPreferencesKey("reminder_minutes")
        val REMINDER_DAYS = stringSetPreferencesKey("reminder_days")
        val QUIET = booleanPreferencesKey("quiet_mode")
        val SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val VOICE_VOLUME = floatPreferencesKey("voice_volume")
        val GONG_VOLUME = floatPreferencesKey("gong_volume")
        val HOLD_SECONDS = intPreferencesKey("hold_seconds")
        val VIBRATION = booleanPreferencesKey("vibration")
        val SKIPPED = stringSetPreferencesKey("skipped_steps")
        val DONE_DAYS = stringSetPreferencesKey("done_days")
        val WORD_HINTS = intPreferencesKey("word_hints")
    }
}
