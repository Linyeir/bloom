package net.linyeir.bloom.settings

import net.linyeir.bloom.grow.GrowState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class BackupTest {
    private val today = LocalDate.of(2026, 10, 3)
    private val settings = Settings(
        onboarded = true, palette = "sky", voice = "nicole", weekView = WeekView.Lights, reminderOn = true,
        reminderMinutes = 7 * 60 + 15, reminderDays = setOf(DayOfWeek.MONDAY, DayOfWeek.SATURDAY),
        quietMode = false, keepScreenOn = false, voiceVolume = 0.6f, gongVolume = 0.4f, holdSeconds = 45,
        vibration = true, skippedSteps = setOf("autogenic/heart", "morning/yoga"),
        doneDays = setOf(today.toEpochDay(), today.minusDays(2).toEpochDay()),
    )
    private val grow = GrowState(
        picks = mapOf("legs" to "squats", "core" to "plank", "arms" to "push_ups"),
        startMax = mapOf("legs" to 20, "core" to 60, "arms" to 10),
        max = mapOf("legs" to 24, "core" to 70, "arms" to 12),
        done = 7, checkedAt = 6, boost = mapOf("legs" to 0.05),
    )

    @Test
    fun everythingComesBackUnchanged() {
        val text = Backup.encode(settings, grow, today)
        val back = Backup.decode(text)!!
        assertEquals(settings, back.settings)
        assertEquals(grow, back.grow)
        assertEquals("2026-10-03", back.exported)
    }

    @Test
    fun theFileIsReadable() {
        val text = Backup.encode(settings, null, today)
        assertTrue(text.contains("\"app\": \"bloom\""))
        assertTrue(text.contains("\"2026-10-01\""))
        assertTrue(text.contains("\"grow\": null"))
    }

    @Test
    fun anOlderFileWithFewerFieldsKeepsDefaults() {
        val back = Backup.decode("""{"app":"bloom","format":1,"settings":{"palette":"rose"},"doneDays":["2026-09-30"]}""")!!
        assertEquals("rose", back.settings.palette)
        assertEquals(Settings().voice, back.settings.voice)
        assertEquals(setOf(LocalDate.of(2026, 9, 30).toEpochDay()), back.settings.doneDays)
        assertTrue(back.settings.onboarded)
        assertNull(back.grow)
    }

    @Test
    fun theOldSwitchForTheWeekDotsIsUnderstood() {
        fun week(settings: String) = Backup.decode("""{"app":"bloom","settings":{$settings}}""")!!.settings.weekView
        assertEquals(WeekView.Lights, week(""""showDots":true"""))
        assertEquals(WeekView.Hidden, week(""""showDots":false"""))
        assertEquals(WeekView.Sentence, week(""""palette":"rose""""))
        assertEquals(WeekView.Sentence, week(""""weekView":"sentence","showDots":true"""))
        assertEquals(WeekView.Hidden, week(""""weekView":"something new","showDots":false"""))
    }

    @Test
    fun anOlderBloomFindsItsSwitchInTheFile() {
        assertTrue(Backup.encode(settings, null, today).contains("\"showDots\": true"))
        assertTrue(Backup.encode(settings.copy(weekView = WeekView.Hidden), null, today).contains("\"showDots\": false"))
    }

    @Test
    fun valuesOutOfRangeAreBroughtBack() {
        val back = Backup.decode(
            """{"app":"bloom","settings":{"palette":"neon","voice":"robot","reminderMinutes":5000,"reminderDays":[0,3,9],
               "voiceVolume":3.0,"holdSeconds":5},"doneDays":["not a date","2026-10-02"],"future":"ignored"}""",
        )!!
        assertEquals(Settings().palette, back.settings.palette)
        assertEquals(Settings().voice, back.settings.voice)
        assertEquals(24 * 60 - 1, back.settings.reminderMinutes)
        assertEquals(setOf(DayOfWeek.WEDNESDAY), back.settings.reminderDays)
        assertEquals(1f, back.settings.voiceVolume, 0f)
        assertEquals(Settings.HOLD_RANGE.first, back.settings.holdSeconds)
        assertEquals(1, back.settings.doneDays.size)
    }

    @Test
    fun otherFilesAreNotBackups() {
        assertNull(Backup.decode("hello"))
        assertNull(Backup.decode("""{"app":"something else"}"""))
        assertNull(Backup.decode("[]"))
    }

    @Test
    fun theFileNameCarriesTheDate() {
        assertEquals("bloom-backup-2026-10-03.json", Backup.fileName(today))
    }
}
