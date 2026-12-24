package net.linyeir.bloom.settings

import java.time.DayOfWeek

/** How the start screen shows the week. Days without a session are never mentioned in any of them. */
enum class WeekView(val id: String) {
    /** "You were here on Monday and Tuesday." */
    Sentence("sentence"),

    /** One glint on the water for each done day. */
    Lights("lights"),
    Hidden("hidden");

    companion object {
        /**
         * Before the third choice there was only a switch for the week dots, in the settings and in backups.
         * Whoever had dots gets the lights, whoever had them off sees nothing, as before.
         */
        fun of(id: String?, oldDots: Boolean?): WeekView =
            entries.firstOrNull { it.id == id } ?: when (oldDots) {
                true -> Lights
                false -> Hidden
                null -> Sentence
            }
    }
}

/**
 * All settings of the app (Q39, Q42, Q46, Q56, Q65). The defaults apply until onboarding or the
 * settings save something else.
 */
data class Settings(
    val onboarded: Boolean = false,
    val palette: String = "lavender",
    val voice: String = "bella",
    val weekView: WeekView = WeekView.Sentence,
    val reminderOn: Boolean = false,
    /** Minutes since midnight. */
    val reminderMinutes: Int = 6 * 60 + 45,
    val reminderDays: Set<DayOfWeek> = DayOfWeek.entries.filter { it.value <= 5 }.toSet(),
    val quietMode: Boolean = true,
    val keepScreenOn: Boolean = true,
    /** Share of the maximum media volume, 0..1. */
    val voiceVolume: Float = 0.7f,
    val gongVolume: Float = 0.55f,
    val holdSeconds: Int = 30,
    val vibration: Boolean = false,
    /** Steps switched off in the settings, as "program/step". */
    val skippedSteps: Set<String> = emptySet(),
    /** Done days as epoch days (LocalDate.toEpochDay), kept even with the week hidden (Q40). */
    val doneDays: Set<Long> = emptySet(),
    /** How many visits have shown the hint about the underlined words. Stays on this phone, not in backups. */
    val wordHints: Int = 0,
) {
    /**
     * The volume was changed to [level] during a session. The media channel follows the louder slider,
     * so both move together: the louder one lands on [level] and their balance stays the same.
     */
    fun withLoudestVolume(level: Float): Settings {
        val target = level.coerceIn(0f, 1f)
        val loudest = maxOf(voiceVolume, gongVolume)
        if (loudest <= 0f) return copy(voiceVolume = target, gongVolume = target)
        return copy(voiceVolume = voiceVolume / loudest * target, gongVolume = gongVolume / loudest * target)
    }

    companion object {
        val HOLD_RANGE = 20..60

        /** The hint about the underlined words shows on this many visits, or until one was tapped. */
        const val WORD_HINTS = 3
    }
}
