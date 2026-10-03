package net.linyeir.bloom.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A compiled program, written by tools/build_content.py from the YAML files in content/programs. */
@Serializable
data class Program(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val variants: List<Variant> = emptyList(),
    val sections: List<Section> = emptyList(),
    val pools: Map<String, List<String>> = emptyMap(),
    val texts: Map<String, String> = emptyMap(),
)

@Serializable
data class Variant(
    val id: String,
    val title: String,
    val sectionIds: List<String>,
    val durationMin: Int = 0,
)

@Serializable
data class Section(
    val id: String,
    val title: String,
    val steps: List<Step>,
)

@Serializable
data class Step(
    val id: String,
    val type: String,
    val title: String,
    val hint: String = "",
    val pose: String? = null,
    val durationMs: Long,
    val sides: Int = 1,
    val showTimer: Boolean = true,
    val cues: List<Cue> = emptyList(),
)

/** Exactly one of [say] (audio key), [pool] (pool name) or [sound] is set. */
@Serializable
data class Cue(
    val atMs: Long,
    val say: String? = null,
    val pool: String? = null,
    val sound: String? = null,
)

@Serializable
data class AppLines(val lines: Map<String, String> = emptyMap())

/**
 * Grow, compiled from content/programs/grow.yaml. It has no variants: the app builds every session
 * from the chosen exercises and the progression (see GrowPlanner).
 */
@Serializable
data class GrowProgram(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val pools: Map<String, List<String>> = emptyMap(),
    /** Audio key → text of every spoken line, for showing a line on screen as well. */
    val texts: Map<String, String> = emptyMap(),
    val warmup: Step,
    /** Exercises per group: "legs", "core", "arms". */
    val exercises: Map<String, List<GrowExercise>>,
    val schedule: GrowSchedule,
    val progression: List<GrowBlock>,
    val adaptation: GrowAdaptation,
    /** On-screen lines after "How did today feel?": "easy", "right", "tough". */
    val feedback: Map<String, String> = emptyMap(),
    /** Audio keys for check-in days: "intro", "outro_mid", "outro_final". */
    val tests: Map<String, String> = emptyMap(),
)

@Serializable
data class GrowExercise(
    val id: String,
    val title: String,
    /** Audio key of "Next up, …". */
    val say: String,
    val hint: String = "",
    val pose: String? = null,
    /** Counts seconds instead of reps (plank, wall sit). */
    val timed: Boolean = false,
    /** Equipment the exercise needs, shown as a note ("bar"). */
    val needs: String? = null,
)

@Serializable
data class GrowSchedule(
    val weeks: Int,
    @SerialName("sessions_per_week") val sessionsPerWeek: Int,
    val rounds: Int,
    @SerialName("switch_countdown") val switchCountdown: Int,
    @SerialName("tests_after_weeks") val testsAfterWeeks: List<Int>,
)

/** Share of the last tested maximum. [start] and [end] are sets 1 to 4, [lastStart] and [lastEnd] the minimum for the last set. */
@Serializable
data class GrowBlock(
    val block: Int,
    val weeks: List<Int>,
    val start: List<Double>,
    val end: List<Double>,
    @SerialName("last_start") val lastStart: Double,
    @SerialName("last_end") val lastEnd: Double,
)

@Serializable
data class GrowAdaptation(
    @SerialName("easy_or_beat_by") val easyOrBeatBy: Int,
    val bump: Double,
    @SerialName("repeat_if_below_target") val repeatIfBelowTarget: Boolean,
)
