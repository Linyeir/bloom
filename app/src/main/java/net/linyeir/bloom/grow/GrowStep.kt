package net.linyeir.bloom.grow

enum class GrowStepKind {
    /** Two minutes of warm-up before every session and check-in. */
    Warmup,

    /** Check-in: the voice explains it, the screen says the same. */
    Intro,

    /** One set. Waits for "Done", the number can be changed with + and −. */
    Set,

    /** Ten seconds between two sets, with soft ticks at the end. */
    Switch,

    /** Check-in: as many clean reps as feel good, then the number is entered. */
    Test,

    /** Closing line and gong, then "How did today feel?" or the check-in result. */
    Closing,
}

/** What the Grow screens need to know about a step, on top of [net.linyeir.bloom.engine.PlannedStep]. */
data class GrowStep(
    val kind: GrowStepKind,
    val week: Int,
    val day: Int,
    val checkIn: Boolean,
    val group: Group? = null,
    val timed: Boolean = false,
    /** 1-based round of a set, 0 elsewhere. */
    val round: Int = 0,
    val rounds: Int = 0,
    /** 1-based number of this set or test among all of them, 0 elsewhere. */
    val number: Int = 0,
    val count: Int = 0,
    /** Target reps or seconds. For the last set it is the minimum, for a test the last maximum. */
    val target: Int = 0,
    /** The last round ("as many as feel good"). */
    val last: Boolean = false,
    /** For a switch: what comes next. */
    val nextTitle: String? = null,
    val nextTarget: Int = 0,
    val nextTimed: Boolean = false,
    val nextHint: String = "",
    val nextLast: Boolean = false,
)
