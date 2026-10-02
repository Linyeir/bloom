package net.linyeir.bloom.session

import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.SimpleBasePlayer.MediaItemData
import androidx.media3.common.SimpleBasePlayer.PositionSupplier
import androidx.media3.common.SimpleBasePlayer.State
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import net.linyeir.bloom.engine.SessionPlan

/**
 * Macht die Session für Media3 sichtbar, ohne selbst Audio abzuspielen: Jeder Schritt ist ein
 * Eintrag der Playlist. Play/Pause, Weiter und Zurück aus Benachrichtigung, Sperrbildschirm oder
 * Kopfhörer landen beim [SessionController].
 */
@OptIn(UnstableApi::class)
class SessionPlayer(private val controller: SessionController) : SimpleBasePlayer(Looper.getMainLooper()) {

    private var playlistFor: SessionPlan? = null
    private var playlist: List<MediaItemData> = emptyList()

    /** Nach Schritt- oder Pausenwechsel aufrufen. */
    fun refresh() = invalidateState()

    override fun getState(): State {
        val ui = controller.ui.value
        val plan = controller.plan
        if (ui == null || plan == null) {
            return State.Builder()
                .setAvailableCommands(Player.Commands.Builder().add(Player.COMMAND_STOP).build())
                .setPlaybackState(Player.STATE_IDLE)
                .build()
        }
        if (playlistFor !== plan) {
            playlistFor = plan
            playlist = plan.steps.mapIndexed { i, step ->
                MediaItemData.Builder("step-$i")
                    .setMediaItem(MediaItem.Builder().setMediaId("step-$i").build())
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(step.title)
                            .setArtist(step.sectionTitle)
                            .setAlbumTitle(ui.programTitle)
                            .build(),
                    )
                    .setDurationUs(step.durationMs * 1_000)
                    .build()
            }
        }
        val playing = !ui.paused && !ui.finished
        return State.Builder()
            .setAvailableCommands(COMMANDS)
            .setPlaylist(playlist)
            .setCurrentMediaItemIndex(ui.index)
            .setContentPositionMs(PositionSupplier.getExtrapolating(ui.elapsedInStepMs, if (playing) 1f else 0f))
            .setPlayWhenReady(!ui.paused, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .setPlaybackState(if (ui.finished) Player.STATE_ENDED else Player.STATE_READY)
            .build()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        if (playWhenReady) controller.resume() else controller.pause()
        return Futures.immediateVoidFuture()
    }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        when (seekCommand) {
            Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> controller.next()
            Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> controller.previous()
        }
        return Futures.immediateVoidFuture()
    }

    override fun handleStop(): ListenableFuture<*> {
        controller.stop()
        return Futures.immediateVoidFuture()
    }

    override fun handleRelease(): ListenableFuture<*> = Futures.immediateVoidFuture()

    private companion object {
        val COMMANDS: Player.Commands = Player.Commands.Builder()
            .addAll(
                Player.COMMAND_PLAY_PAUSE,
                Player.COMMAND_STOP,
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                Player.COMMAND_GET_TIMELINE,
                Player.COMMAND_GET_METADATA,
            )
            .build()
    }
}
