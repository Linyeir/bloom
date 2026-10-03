package net.linyeir.bloom.session

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import net.linyeir.bloom.BloomApplication
import net.linyeir.bloom.MainActivity
import net.linyeir.bloom.R

/**
 * Foreground service (mediaPlayback) for the running session (Q10, Q63). Keeps the app alive when the
 * screen is locked and shows the step and controls in the media notification. Media3 switches the
 * foreground state itself for as long as the [SessionPlayer] is "playing".
 */
@OptIn(UnstableApi::class)
class SessionService : MediaSessionService() {
    private var session: MediaSession? = null
    private var watch: Job? = null

    override fun onCreate() {
        super.onCreate()
        val container = (application as BloomApplication).container
        val controller = container.session
        val player = SessionPlayer(controller)

        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val s = MediaSession.Builder(this, player)
            .setId("bloom-session")
            .setSessionActivity(open)
            .build()
        session = s
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .setChannelId(CHANNEL_ID)
                .setChannelName(R.string.channel_session)
                .build()
                .apply { setSmallIcon(R.drawable.ic_notification) },
        )
        addSession(s)

        // Only report a change of step, pause or end, not every clock tick.
        watch = container.scope.launch {
            controller.ui
                .map { u -> u?.let { Triple(it.index, it.paused, it.finished) } }
                .distinctUntilChanged()
                .collect { key ->
                    if (key == null) {
                        stopSelf()
                    } else {
                        player.refresh()
                    }
                }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onDestroy() {
        watch?.cancel()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    private companion object {
        const val CHANNEL_ID = "session"
    }
}
