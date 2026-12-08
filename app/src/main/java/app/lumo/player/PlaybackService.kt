package app.lumo.player

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CacheBitmapLoader
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import app.lumo.MainActivity
import app.lumo.R
import app.lumo.state.Prefs
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import java.io.File

/**
 * Keeps the sound going with the screen off or in another app: the
 * notification (Lumo's icon, the picture, ‹‹ −10 s ⏯ +10 s ››, the bar),
 * the lock screen and the headphones all come from the media session.
 *
 * When playback is over (end of the queue, a long pause out of Lumo, Lumo
 * swiped away), the player stops and the service ends: Android's media
 * controls go away instead of staying as a card whose Play does nothing.
 * Lumo does not offer Android's « reprendre » cards after that (no
 * MediaBrowserService in the manifest); a Play that still reaches an empty
 * player starts the saved queue again ([onPlaybackResumption]).
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private var artwork: Artwork? = null
    private val main = Handler(Looper.getMainLooper())

    /** When the pause out of Lumo began (elapsed time), 0 when it plays or Lumo is on screen. */
    private var pausedSince = 0L

    /** Once a minute: a pause out of Lumo that lasts stops playback for good. */
    private val watch = object : Runnable {
        override fun run() {
            checkPause()
            main.postDelayed(this, CHECK_MS)
        }
    }

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.containsAny(Player.EVENT_TIMELINE_CHANGED, Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_REPEAT_MODE_CHANGED)) updateButtons()
            // Paused, stopped, or another item: what to start again from.
            if (events.containsAny(Player.EVENT_IS_PLAYING_CHANGED, Player.EVENT_MEDIA_ITEM_TRANSITION) && !player.isPlaying) save()
        }
    }

    override fun onCreate() {
        super.onCreate()
        Playback.init(this)
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().apply { setSmallIcon(R.drawable.ic_notif_lumo) },
        )
        // Touching the notification or the card: Lumo, on « Lecture en cours ». NEW_TASK + CLEAR_TOP so
        // Lumo's own task comes up with Lumo on top, never what another app (Fold-Up's file picker,
        // opened from « Ouvrir un fichier ») left there.
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).setAction(MainActivity.ACTION_NOW_PLAYING)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val art = Artwork(this).also { artwork = it }
        session = MediaSession.Builder(this, Playback.player)
            .setSessionActivity(open)
            .setBitmapLoader(CacheBitmapLoader(art))
            .setCustomLayout(listOf(button("Reculer de 10 secondes", R.drawable.ic_act_back10, Player.COMMAND_SEEK_BACK), button("Avancer de 10 secondes", R.drawable.ic_act_fwd10, Player.COMMAND_SEEK_FORWARD)))
            .setCallback(callback)
            .build()
            .also { Playback.session = it }
        Playback.exo.addListener(listener)
        main.postDelayed(watch, CHECK_MS)
    }

    private fun button(name: String, icon: Int, command: Int) =
        CommandButton.Builder().setDisplayName(name).setIconResId(icon).setPlayerCommand(command).build()

    private val callback = object : MediaSession.Callback {
        // Android's controls (they go through Media3's notification controller): only the useful buttons.
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            if (!session.isMediaNotificationController(controller)) return super.onConnect(session, controller)
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session).setAvailablePlayerCommands(shadeCommands()).build()
        }

        // Play reached an empty player (Lumo had been closed by Android): the saved queue, where it was.
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val saved = SavedQueue.decode(Prefs.queue)
                ?: return Futures.immediateFailedFuture(UnsupportedOperationException("Rien à reprendre"))
            val result = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            // Checking the files opens them: off the main thread.
            Thread {
                val q = SavedQueue.keepReadable(saved, ::readable)
                if (q == null) result.setException(UnsupportedOperationException("Plus rien de lisible"))
                else result.set(MediaSession.MediaItemsWithStartPosition(q.items.map { Playback.itemOf(it) }, q.index, q.positionMs))
            }.start()
            return result
        }
    }

    /** A saved item can still be read (a file shared by another app loses its permission once Lumo is closed). */
    private fun readable(item: SavedItem): Boolean {
        val uri = Uri.parse(item.uri)
        return when (uri.scheme) {
            "content" -> runCatching { contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false }.getOrDefault(false)
            "file" -> uri.path?.let { File(it).canRead() } == true
            else -> true
        }
    }

    /** All the player commands, without « précédent » / « suivant » when there is nothing there. */
    private fun shadeCommands(): Player.Commands {
        val hidden = ShadeButtons.hidden(Playback.exo.hasPreviousMediaItem(), Playback.exo.hasNextMediaItem())
        return MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon().removeAll(*hidden.toIntArray()).build()
    }

    private fun updateButtons() {
        val s = session ?: return
        val controller = s.mediaNotificationControllerInfo ?: return
        s.setAvailableCommands(controller, MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS, shadeCommands())
    }

    private fun save() {
        Playback.saved()?.let { Prefs.queue = SavedQueue.encode(it) }
    }

    private fun checkPause() {
        val p = Playback.player
        val paused = !Playback.appVisible && !p.playWhenReady && p.playbackState != Player.STATE_IDLE
        if (!paused) { pausedSince = 0; return }
        val now = SystemClock.elapsedRealtime()
        if (pausedSince == 0L) pausedSince = now
        else if (now - pausedSince >= PAUSE_LIMIT_MS) stopForGood()
    }

    /** Playback is over: saved, stopped (the notification goes), and the service ends once Lumo's screens let go of it. */
    private fun stopForGood() {
        pausedSince = 0
        save()
        Playback.stopForGood()
        stopSelf()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /** Swiped away from the recent apps while nothing plays: stop for good. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0 || p.playbackState == Player.STATE_IDLE) stopForGood()
    }

    override fun onDestroy() {
        main.removeCallbacks(watch)
        save()
        Playback.exo.removeListener(listener)
        session?.release()
        session = null
        // No card left behind with a session that no longer exists.
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        NotificationManagerCompat.from(this).cancel(DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID)
        artwork?.release()
        artwork = null
        Playback.release()
        super.onDestroy()
    }

    private companion object {
        const val CHECK_MS = 60_000L
        /** A pause out of Lumo longer than this ends playback (what later Media3 versions do by themselves). */
        const val PAUSE_LIMIT_MS = 10 * 60_000L
    }
}
