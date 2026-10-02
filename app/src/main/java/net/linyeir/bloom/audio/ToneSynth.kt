package net.linyeir.bloom.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * Erzeugt Gong und Countdown-Ton direkt im Code (keine Klangdateien, keine Lizenzfragen).
 * Gong: einige leicht verstimmte Teiltöne mit langem Ausklang. Tick: kurzer, weicher Ton.
 */
class ToneSynth {
    private val sampleRate = 44_100

    private val gong by lazy { track(gongSamples()) }
    private val tick by lazy { track(tickSamples()) }

    /** Lautstärke relativ zum Medienkanal, 0..1. */
    var gain: Float = 1f
        set(value) {
            field = value.coerceIn(0f, 1f)
        }

    fun play(name: String) {
        val t = when (name) {
            "gong" -> gong
            "tick" -> tick
            else -> return
        }
        runCatching {
            t.pause()
            t.stop()
            t.reloadStaticData()
            t.setVolume(gain)
            t.play()
        }
    }

    private fun gongSamples(): ShortArray {
        val partials = listOf(196.0 to 1.0, 394.2 to 0.45, 588.1 to 0.22, 991.0 to 0.10, 1402.0 to 0.05)
        val seconds = 4.5
        val n = (sampleRate * seconds).toInt()
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val attack = min(1.0, t / 0.008)
            var v = 0.0
            partials.forEachIndexed { k, (f, a) -> v += a * exp(-t * (0.9 + k * 0.6)) * sin(2 * PI * f * t) }
            (v * attack * 0.32 * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun tickSamples(): ShortArray {
        val n = (sampleRate * 0.14).toInt()
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val v = sin(2 * PI * 1046.5 * t) * exp(-t * 28) * min(1.0, t / 0.004)
            (v * 0.28 * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun track(samples: ShortArray): AudioTrack =
        AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
            .also { it.write(samples, 0, samples.size) }
}
