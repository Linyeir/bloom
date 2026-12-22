package net.linyeir.bloom.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * Makes the gong and the countdown tick in code (no sound files, no licensing questions).
 * Gong: inharmonic partials like a gong or singing bowl, each a slowly beating pair. Tick: a short, soft tone.
 */
class ToneSynth {
    private val sampleRate = 44_100

    private val gong by lazy { track(gongSamples()) }
    private val tick by lazy { track(tickSamples()) }

    /** Volume relative to the media channel, 0..1. */
    var gain: Float = 1f
        set(value) {
            field = value.coerceIn(0f, 1f)
        }

    /** Builds both sounds ahead of time (off the main thread), so the first gong is not late. */
    fun prepare() {
        gong
        tick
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

    /**
     * A soft gong strike. Harmonic partials (1, 2, 3, 5, 7 × the base) sound like a piano, so the
     * partials here sit at the inharmonic ratios of a gong or singing bowl. Each one is a pair of
     * slightly detuned sines that beat slowly, which gives the shimmer. A soft mallet (18 ms),
     * upper partials that bloom a little later, and a short muffled thump of filtered noise.
     * The prototype is `tools/gong.py`, which renders the same sound as a WAV, so it can be judged without building.
     */
    private fun gongSamples(): ShortArray {
        // ratio to the base, amplitude, decay per second, beat in Hz, bloom time in seconds
        val modes = arrayOf(
            doubleArrayOf(1.000, 1.00, 0.95, 0.70, 0.00),
            doubleArrayOf(1.502, 0.30, 1.20, 1.10, 0.00),
            doubleArrayOf(2.720, 0.62, 1.25, 1.60, 0.06),
            doubleArrayOf(3.980, 0.30, 1.60, 2.20, 0.15),
            doubleArrayOf(5.150, 0.32, 1.80, 2.70, 0.20),
            doubleArrayOf(8.230, 0.16, 2.40, 3.30, 0.30),
            doubleArrayOf(11.85, 0.07, 3.20, 4.00, 0.40),
        )
        val base = 174.6
        val seconds = 4.5
        val n = (sampleRate * seconds).toInt()
        val out = DoubleArray(n)
        // The exponentials run as per-sample factors, so only the sines are computed in the loop.
        val decay = DoubleArray(modes.size) { modes[it][1] }
        val decayStep = DoubleArray(modes.size) { exp(-modes[it][2] / sampleRate) }
        val bloomLeft = DoubleArray(modes.size) { 1.0 }
        val bloomStep = DoubleArray(modes.size) { if (modes[it][4] > 0) exp(-1.0 / (sampleRate * modes[it][4])) else 0.0 }
        var thump = 1.6
        val thumpStep = exp(-1.0 / (sampleRate * 0.025))
        var seed = 0x2545F491L
        var lowpass = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val mallet = if (t < 0.018) 0.5 - 0.5 * cos(PI * t / 0.018) else 1.0
            var v = 0.0
            for (k in modes.indices) {
                val m = modes[k]
                val f = base * m[0]
                val env = if (m[4] > 0) decay[k] * (0.35 + 0.65 * (1 - bloomLeft[k])) else decay[k]
                v += env * (0.68 * sin(2 * PI * (f - m[3] / 2) * t) + 0.32 * sin(2 * PI * (f + m[3] / 2) * t + 1.3))
                decay[k] *= decayStep[k]
                bloomLeft[k] *= bloomStep[k]
            }
            seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
            val noise = seed.toDouble() / 0x3fffffff - 1.0
            lowpass += 0.08 * (noise - lowpass)
            v = v * mallet + lowpass * thump
            thump *= thumpStep
            out[i] = v * min(1.0, (seconds - t) / 0.5)
        }
        val peak = out.maxOf { abs(it) }.coerceAtLeast(1e-9)
        val scale = 0.55 * Short.MAX_VALUE / peak
        return ShortArray(n) { i -> (out[i] * scale).toInt().coerceIn(-32767, 32767).toShort() }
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
