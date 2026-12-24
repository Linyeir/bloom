package net.linyeir.bloom.settings

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import net.linyeir.bloom.grow.GrowState
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * One readable JSON file with everything Bloom keeps on the device: the settings, the done days and the
 * Grow cycle. Done days are ISO dates so the file can be read by a person. Fields missing in an older
 * file keep their defaults, unknown fields from a newer one are ignored.
 */
@Serializable
data class BackupFile(
    val app: String = APP,
    val format: Int = FORMAT,
    val exported: String = "",
    val settings: BackupSettings = BackupSettings(),
    val doneDays: List<String> = emptyList(),
    val grow: GrowState? = null,
) {
    companion object {
        const val APP = "bloom"
        const val FORMAT = 1
    }
}

@Serializable
data class BackupSettings(
    val palette: String = Settings().palette,
    val voice: String = Settings().voice,
    val weekView: String? = null,
    /** The older switch, still written so an older Bloom can read the file. */
    val showDots: Boolean? = null,
    val reminderOn: Boolean = Settings().reminderOn,
    val reminderMinutes: Int = Settings().reminderMinutes,
    /** 1 = Monday … 7 = Sunday. */
    val reminderDays: List<Int> = Settings().reminderDays.map { it.value }.sorted(),
    val quietMode: Boolean = Settings().quietMode,
    val keepScreenOn: Boolean = Settings().keepScreenOn,
    val voiceVolume: Float = Settings().voiceVolume,
    val gongVolume: Float = Settings().gongVolume,
    val holdSeconds: Int = Settings().holdSeconds,
    val vibration: Boolean = Settings().vibration,
    val skippedSteps: List<String> = emptyList(),
)

/** What a backup brings back: settings including the done days, and the Grow cycle (null = none). */
data class Restored(val settings: Settings, val grow: GrowState?, val exported: String)

object Backup {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }

    /** Suggested file name, for example "bloom-backup-2026-10-03.json". */
    fun fileName(today: LocalDate) = "bloom-backup-$today.json"

    fun encode(settings: Settings, grow: GrowState?, today: LocalDate): String = json.encodeToString(
        BackupFile.serializer(),
        BackupFile(
            exported = today.toString(),
            settings = BackupSettings(
                palette = settings.palette,
                voice = settings.voice,
                weekView = settings.weekView.id,
                showDots = settings.weekView != WeekView.Hidden,
                reminderOn = settings.reminderOn,
                reminderMinutes = settings.reminderMinutes,
                reminderDays = settings.reminderDays.map { it.value }.sorted(),
                quietMode = settings.quietMode,
                keepScreenOn = settings.keepScreenOn,
                voiceVolume = settings.voiceVolume,
                gongVolume = settings.gongVolume,
                holdSeconds = settings.holdSeconds,
                vibration = settings.vibration,
                skippedSteps = settings.skippedSteps.sorted(),
            ),
            doneDays = settings.doneDays.sorted().map { LocalDate.ofEpochDay(it).toString() },
            grow = grow,
        ),
    )

    /**
     * Reads a backup. Returns null when the text is not a Bloom backup at all. Values out of range are
     * brought back into range, so a hand-edited file cannot break the app. The result counts as onboarded.
     */
    fun decode(text: String): Restored? {
        val file = runCatching { json.decodeFromString(BackupFile.serializer(), text) }.getOrNull() ?: return null
        if (file.app != BackupFile.APP) return null
        val b = file.settings
        val d = Settings()
        val settings = Settings(
            onboarded = true,
            palette = b.palette.takeIf { it in PALETTES } ?: d.palette,
            voice = b.voice.takeIf { it in VOICES } ?: d.voice,
            weekView = WeekView.of(b.weekView, oldDots = b.showDots),
            reminderOn = b.reminderOn,
            reminderMinutes = b.reminderMinutes.coerceIn(0, 24 * 60 - 1),
            reminderDays = b.reminderDays.filter { it in 1..7 }.map(DayOfWeek::of).toSet(),
            quietMode = b.quietMode,
            keepScreenOn = b.keepScreenOn,
            voiceVolume = b.voiceVolume.coerceIn(0f, 1f),
            gongVolume = b.gongVolume.coerceIn(0f, 1f),
            holdSeconds = b.holdSeconds.coerceIn(Settings.HOLD_RANGE),
            vibration = b.vibration,
            skippedSteps = b.skippedSteps.toSet(),
            doneDays = file.doneDays.mapNotNull { runCatching { LocalDate.parse(it).toEpochDay() }.getOrNull() }.toSet(),
        )
        return Restored(settings, file.grow, file.exported)
    }

    private val PALETTES = setOf("lavender", "rose", "sky")
    private val VOICES = setOf("bella", "nicole")
}
