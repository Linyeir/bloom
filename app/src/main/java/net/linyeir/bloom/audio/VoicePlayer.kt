package net.linyeir.bloom.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import kotlin.coroutines.resume

/**
 * Plays spoken lines from the assets (audio/<voice>/<key>.ogg) one after another.
 * A missing file (for example while a line has no take yet) is skipped silently.
 */
class VoicePlayer(private val context: Context, private val scope: CoroutineScope) {
    /** "bella" or "nicole" (Q91). */
    var voice: String = "bella"

    /** Volume relative to the media channel, 0..1. */
    var gain: Float = 1f
        set(value) {
            field = value.coerceIn(0f, 1f)
            current?.setVolume(field, field)
        }

    private val queue = Channel<String>(Channel.UNLIMITED)
    private var current: MediaPlayer? = null
    private var waiting: CancellableContinuation<Unit>? = null
    private var fade: Job? = null

    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    init {
        scope.launch(Dispatchers.Main) {
            for (key in queue) playNow(key)
        }
    }

    fun say(key: String) {
        queue.trySend(key)
    }

    fun pause() {
        current?.takeIf { it.isPlaying }?.pause()
    }

    fun resume() {
        current?.takeIf { !it.isPlaying }?.start()
    }

    /** Stops the current line and empties the queue (for example when skipping a step). */
    fun clear() {
        while (queue.tryReceive().isSuccess) Unit
        current?.let { runCatching { it.stop() } }
        waiting?.takeIf { it.isActive }?.resume(Unit)
    }

    /**
     * Lets the line that is playing fade out over [ms] instead of cutting it off (ending a session early),
     * and drops the lines still waiting. A line that starts later is not touched.
     */
    fun fadeOut(ms: Long = FADE_MS) {
        while (queue.tryReceive().isSuccess) Unit
        val player = current ?: return
        fade?.cancel()
        fade = scope.launch(Dispatchers.Main) {
            for (i in FADE_STEPS - 1 downTo 0) {
                delay(ms / FADE_STEPS)
                if (current !== player) return@launch
                val v = gain * i / FADE_STEPS
                runCatching { player.setVolume(v, v) }
            }
            if (current === player) {
                runCatching { player.stop() }
                waiting?.takeIf { it.isActive }?.resume(Unit)
            }
        }
    }

    /** Sample (onboarding, settings): stops everything else and plays [key] in [voiceId]. */
    fun preview(key: String, voiceId: String) {
        clear()
        voice = voiceId
        say(key)
    }

    val isSpeaking: Boolean get() = current != null

    private suspend fun playNow(key: String) {
        val path = "audio/$voice/$key.ogg"
        val player = MediaPlayer()
        try {
            context.assets.openFd(path).use { fd -> player.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length) }
            player.setAudioAttributes(attributes)
            player.setVolume(gain, gain)
            player.prepare()
        } catch (e: IOException) {
            Log.d(TAG, "Audio missing: $path")
            player.release()
            return
        }
        current = player
        suspendCancellableCoroutine<Unit> { cont ->
            waiting = cont
            player.setOnCompletionListener { if (cont.isActive) cont.resume(Unit) }
            cont.invokeOnCancellation { runCatching { player.stop() } }
            player.start()
        }
        waiting = null
        current = null
        player.release()
    }

    private companion object {
        const val TAG = "VoicePlayer"
        const val FADE_MS = 700L
        const val FADE_STEPS = 14
    }
}
