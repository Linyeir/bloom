package net.linyeir.bloom.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import kotlin.coroutines.resume

/**
 * Spielt Ansagen aus den Assets (audio/<stimme>/<schlüssel>.ogg) nacheinander ab.
 * Fehlt eine Datei (z. B. weil die Audios noch nicht erzeugt sind), wird sie still übersprungen.
 */
class VoicePlayer(private val context: Context, scope: CoroutineScope) {
    /** "bella" oder "nicole" (Q91). */
    var voice: String = "bella"

    /** Lautstärke relativ zum Medienkanal, 0..1. */
    var gain: Float = 1f
        set(value) {
            field = value.coerceIn(0f, 1f)
            current?.setVolume(field, field)
        }

    private val queue = Channel<String>(Channel.UNLIMITED)
    private var current: MediaPlayer? = null
    private var waiting: CancellableContinuation<Unit>? = null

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

    /** Bricht die laufende Ansage ab und leert die Warteschlange (z. B. beim Überspringen). */
    fun clear() {
        while (queue.tryReceive().isSuccess) Unit
        current?.let { runCatching { it.stop() } }
        waiting?.takeIf { it.isActive }?.resume(Unit)
    }

    /** Hörprobe (Onboarding, Einstellungen): bricht alles andere ab und spielt [key] in [voiceId]. */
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
            Log.d(TAG, "Audio fehlt: $path")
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
    }
}
