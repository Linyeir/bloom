package net.linyeir.bloom.settings

import java.time.DayOfWeek

/**
 * Alle Einstellungen der App (Q39, Q42, Q46, Q56, Q65). Standardwerte gelten, bis das Onboarding
 * oder die Einstellungen etwas anderes speichern.
 */
data class Settings(
    val onboarded: Boolean = false,
    val palette: String = "lavender",
    val voice: String = "bella",
    val showDots: Boolean = true,
    val reminderOn: Boolean = false,
    /** Minuten seit Mitternacht. */
    val reminderMinutes: Int = 6 * 60 + 45,
    val reminderDays: Set<DayOfWeek> = DayOfWeek.entries.filter { it.value <= 5 }.toSet(),
    val quietMode: Boolean = true,
    val keepScreenOn: Boolean = true,
    /** Anteil der maximalen Medienlautstärke, 0..1. */
    val voiceVolume: Float = 0.7f,
    val gongVolume: Float = 0.55f,
    val holdSeconds: Int = 30,
    val vibration: Boolean = false,
    /** Schritte, die in den Einstellungen abgeschaltet wurden, als "programm/schritt". */
    val skippedSteps: Set<String> = emptySet(),
    /** Erledigte Tage als Epochentag (LocalDate.toEpochDay), bleibt auch ohne Wochenpunkte erhalten (Q40). */
    val doneDays: Set<Long> = emptySet(),
) {
    companion object {
        val HOLD_RANGE = 20..60
    }
}
