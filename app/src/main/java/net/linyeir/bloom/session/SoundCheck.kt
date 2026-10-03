package net.linyeir.bloom.session

import net.linyeir.bloom.audio.ToneSynth
import net.linyeir.bloom.audio.VoicePlayer

/**
 * Samples for onboarding and settings (Q57): voice and gong separately, at the slider values.
 * Sets the media volume for that and restores it with [finish].
 */
class SoundCheck(
    private val environment: SessionEnvironment,
    private val voice: VoicePlayer,
    private val tones: ToneSynth,
    /** Audio key of a line from content/app.yaml, for example "voice_sample". */
    private val sampleKey: (String) -> String?,
) {
    private var active = false

    fun voice(voiceId: String, voiceVolume: Float, gongVolume: Float, line: String = "voice_sample") {
        apply(voiceVolume, gongVolume)
        sampleKey(line)?.let { voice.preview(it, voiceId) }
    }

    fun gong(voiceVolume: Float, gongVolume: Float) {
        apply(voiceVolume, gongVolume)
        tones.play("gong")
    }

    fun stopVoice() = voice.clear()

    /** A slider moved while a sample plays: follow with the volume right away. */
    fun adjust(voiceVolume: Float, gongVolume: Float) {
        if (active) apply(voiceVolume, gongVolume)
    }

    fun finish() {
        if (!active) return
        active = false
        voice.clear()
        environment.restoreVolume()
    }

    private fun apply(voiceVolume: Float, gongVolume: Float) {
        val loudest = maxOf(voiceVolume, gongVolume, 0.05f)
        voice.gain = voiceVolume / loudest
        tones.gain = gongVolume / loudest
        environment.applyVolume(loudest)
        active = true
    }
}
