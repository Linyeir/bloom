package net.linyeir.bloom.ui

import net.linyeir.bloom.settings.Dot
import net.linyeir.bloom.settings.DotState
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Small helpers that turn data into sentences. Bloom speaks English only, the sentences are in strings.xml. */
object Phrases {
    /** "Lunges", "Lunges and crunches", "Lunges, crunches and push-ups". */
    fun list(items: List<String>): String = when (items.size) {
        0 -> ""
        1 -> items.first()
        else -> items.dropLast(1).joinToString(", ") + " and " + items.last()
    }

    /** A step title in the middle of a sentence: "Push-up + Rotation" becomes "push-up and rotation". */
    fun inSentence(title: String): String = title.replace(" + ", " and ").lowercase(Locale.ENGLISH)

    /** The same for several titles at the start of a sentence: "Lunges, crunches and push-ups". */
    fun listOfTitles(titles: List<String>): String =
        list(titles.map(::inSentence)).replaceFirstChar { it.titlecase(Locale.ENGLISH) }

    /** The done days of this week by name. Days without a session are not mentioned anywhere. */
    fun doneDays(week: List<Dot>, today: LocalDate, todayName: String): String = list(
        week.filter { it.state == DotState.Done }.map {
            if (it.day == today) todayName else it.day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        },
    )

    /** How long a Wake step still takes, in words instead of a countdown. */
    fun timeLeft(ms: Long): TimeLeft = when {
        ms < 15_000 -> TimeLeft.Breaths
        ms < 50_000 -> TimeLeft.UnderAMinute
        ms < 90_000 -> TimeLeft.AboutAMinute
        else -> TimeLeft.Minutes(((ms + 30_000) / 60_000).toInt())
    }
}

sealed interface TimeLeft {
    data object Breaths : TimeLeft
    data object UnderAMinute : TimeLeft
    data object AboutAMinute : TimeLeft
    data class Minutes(val count: Int) : TimeLeft
}
