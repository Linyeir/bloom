package net.linyeir.bloom.session

import net.linyeir.bloom.audio.ToneSynth
import net.linyeir.bloom.audio.VoicePlayer

/**
 * Hörproben für Onboarding und Einstellungen (Q57): Stimme und Gong getrennt, mit den Reglerwerten.
 * Setzt dafür vorübergehend die Medienlautstärke und stellt sie mit [finish] wieder her.
 */
class SoundCheck(
    private val environment: SessionEnvironment,
    private val voice: VoicePlayer,
    private val tones: ToneSynth,
    /** Audio-Schlüssel einer Zeile aus content/app.yaml, z. B. "voice_sample". */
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

    /** Reglerwert geändert, während eine Probe läuft: Lautstärke sofort nachziehen. */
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
