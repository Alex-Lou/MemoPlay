package app.lumo.player

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CacheBitmapLoader
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import app.lumo.MainActivity
import app.lumo.R

/**
 * Keeps the sound going with the screen off or in another app: the
 * notification (Lumo's icon, the picture, ‹‹ −10 s ⏯ +10 s ››, the bar),
 * the lock screen and the headphones all come from the media session.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private var artwork: Artwork? = null

    override fun onCreate() {
        super.onCreate()
        Playback.init(this)
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().apply { setSmallIcon(R.drawable.ic_notif_lumo) },
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val art = Artwork(this).also { artwork = it }
        session = MediaSession.Builder(this, Playback.player)
            .setSessionActivity(open)
            .setBitmapLoader(CacheBitmapLoader(art))
            .setCustomLayout(listOf(button("Reculer de 10 secondes", R.drawable.ic_act_back10, Player.COMMAND_SEEK_BACK), button("Avancer de 10 secondes", R.drawable.ic_act_fwd10, Player.COMMAND_SEEK_FORWARD)))
            .build()
            .also { Playback.session = it }
    }

    private fun button(name: String, icon: Int, command: Int) =
        CommandButton.Builder().setDisplayName(name).setIconResId(icon).setPlayerCommand(command).build()

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /** Swiped away from the recent apps while nothing plays: stop for good. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        session?.release()
        session = null
        artwork?.release()
        artwork = null
        Playback.release()
        super.onDestroy()
    }
}
