package net.linyeir.bloom.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class VolumeTest {

    private fun check(voice: Float, gong: Float, s: Settings) {
        assertEquals(voice, s.voiceVolume, 0.001f)
        assertEquals(gong, s.gongVolume, 0.001f)
    }

    @Test
    fun turningDownKeepsTheBalance() {
        check(0.4f, 0.2f, Settings(voiceVolume = 0.8f, gongVolume = 0.4f).withLoudestVolume(0.4f))
    }

    @Test
    fun theLouderGongFollowsToo() {
        check(0.25f, 0.5f, Settings(voiceVolume = 0.5f, gongVolume = 1f).withLoudestVolume(0.5f))
    }

    @Test
    fun turningUpFromSilenceRaisesBoth() {
        check(0.5f, 0.5f, Settings(voiceVolume = 0f, gongVolume = 0f).withLoudestVolume(0.5f))
    }
}
