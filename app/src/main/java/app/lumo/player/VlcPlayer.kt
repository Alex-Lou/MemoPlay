package app.lumo.player

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

/**
 * libVLC behind Media3's Player: one item at a time, play, pause, seek.
 * The media session (notification, headphones, lock screen) drives it like
 * ExoPlayer, so only what differs lives here.
 */
@OptIn(UnstableApi::class)
class VlcPlayer(context: Context, private val onEnded: () -> Unit) : SimpleBasePlayer(Looper.getMainLooper()) {
    private val app = context.applicationContext
    private val vlc = LibVLC(app, arrayListOf("--no-drop-late-frames", "--no-skip-frames", "--audio-time-stretch"))
    private val mp = MediaPlayer(vlc)
    private val main = Handler(Looper.getMainLooper())

    private var item: MediaItem? = null
    private var fd: ParcelFileDescriptor? = null
    private var wantPlay = false
    private var state = Player.STATE_IDLE
    private var error: PlaybackException? = null
    private var durationMs = 0L
    private var layout: VLCVideoLayout? = null
    private var waitingForView = false
    /** A video waiting for its view starts anyway after a moment (cancelled by the next file). */
    private val startAnyway = Runnable { if (waitingForView) start() }

    /** Has a picture (libVLC opened a video output). */
    var hasVideo = false
        private set

    /** The picture's size, 0 until known. */
    val videoSize: Pair<Int, Int>
        get() = mp.currentVideoTrack?.let { it.width to it.height } ?: (0 to 0)

    init {
        mp.setEventListener { e ->
            when (e.type) {
                MediaPlayer.Event.Playing -> state = Player.STATE_READY
                MediaPlayer.Event.Buffering -> if (e.buffering < 100f && state != Player.STATE_READY) state = Player.STATE_BUFFERING
                MediaPlayer.Event.LengthChanged -> durationMs = e.lengthChanged
                MediaPlayer.Event.Vout -> hasVideo = e.voutCount > 0
                MediaPlayer.Event.EndReached -> {
                    state = Player.STATE_ENDED
                    wantPlay = false
                    main.post(onEnded)
                }
                MediaPlayer.Event.EncounteredError -> {
                    error = PlaybackException("libVLC ne peut pas lire ce fichier", null, PlaybackException.ERROR_CODE_UNSPECIFIED)
                    state = Player.STATE_IDLE
                    wantPlay = false
                }
            }
            invalidateState()
        }
    }

    /** Plays [media] from [startMs]. A video waits for its picture to have a place (or 1.5 s, then plays anyway). */
    fun open(media: MediaItem, startMs: Long, video: Boolean) {
        closeMedia()
        item = media
        error = null
        hasVideo = false
        durationMs = 0
        state = Player.STATE_BUFFERING
        val uri = media.localConfiguration?.uri ?: return
        val m = if (uri.scheme == "content") {
            fd = app.contentResolver.openFileDescriptor(uri, "r")
            Media(vlc, fd!!.fileDescriptor)
        } else if (uri.scheme == "file") Media(vlc, uri.path) else Media(vlc, uri)
        mp.media = m
        m.release()
        if (startMs > 0) mp.time = startMs
        wantPlay = true
        if (video && layout == null) {
            waitingForView = true
            main.postDelayed(startAnyway, 1500)
        } else start()
        invalidateState()
    }

    private fun start() {
        main.removeCallbacks(startAnyway)
        waitingForView = false
        mp.play()
    }

    /** Where to draw the picture (the player screen); null when it goes away. */
    fun attach(view: VLCVideoLayout?) {
        if (view == layout) return
        if (layout != null) mp.detachViews()
        layout = view
        // No picture to draw on (the app in the background): the sound goes on alone, the picture comes back with its view.
        mp.setVideoTrackEnabled(view != null)
        if (view != null) {
            mp.attachViews(view, null, false, false)
            if (waitingForView) start()
        }
    }

    /** The app goes to the background without a mini window ([show] false): the sound goes on alone. */
    fun showPicture(show: Boolean) {
        mp.setVideoTrackEnabled(show && layout != null)
    }

    private fun closeMedia() {
        main.removeCallbacks(startAnyway)
        waitingForView = false
        if (mp.media != null) mp.stop()
        runCatching { fd?.close() }
        fd = null
    }

    override fun getState(): State {
        val commands = Player.Commands.Builder().addAll(
            Player.COMMAND_PLAY_PAUSE, Player.COMMAND_PREPARE, Player.COMMAND_STOP, Player.COMMAND_RELEASE,
            Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM, Player.COMMAND_SEEK_BACK, Player.COMMAND_SEEK_FORWARD,
            Player.COMMAND_GET_CURRENT_MEDIA_ITEM, Player.COMMAND_GET_TIMELINE, Player.COMMAND_GET_METADATA,
        ).build()
        val b = State.Builder()
            .setAvailableCommands(commands)
            .setPlayWhenReady(wantPlay, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .setContentPositionMs { mp.time.coerceAtLeast(0) }
            .setPlayerError(error)
            .setSeekBackIncrementMs(Playback.SEEK_MS)
            .setSeekForwardIncrementMs(Playback.SEEK_MS)
        val current = item
        if (current != null) {
            b.setPlaylist(
                listOf(
                    MediaItemData.Builder(current.mediaId.ifEmpty { "vlc" })
                        .setMediaItem(current)
                        .setMediaMetadata(current.mediaMetadata)
                        .setDurationUs(if (durationMs > 0) durationMs * 1000 else androidx.media3.common.C.TIME_UNSET)
                        .setIsSeekable(true)
                        .build(),
                ),
            )
            b.setPlaybackState(state)
        } else {
            b.setPlaybackState(Player.STATE_IDLE)
        }
        return b.build()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        wantPlay = playWhenReady
        if (state == Player.STATE_ENDED && playWhenReady) mp.time = 0
        if (playWhenReady) { if (!waitingForView) mp.play() } else mp.pause()
        return Futures.immediateVoidFuture()
    }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        mp.time = positionMs.coerceAtLeast(0)
        if (state == Player.STATE_ENDED) state = Player.STATE_READY
        return Futures.immediateVoidFuture()
    }

    override fun handlePrepare(): ListenableFuture<*> = Futures.immediateVoidFuture()

    override fun handleStop(): ListenableFuture<*> {
        wantPlay = false
        closeMedia()
        item = null
        state = Player.STATE_IDLE
        return Futures.immediateVoidFuture()
    }

    override fun handleRelease(): ListenableFuture<*> {
        main.removeCallbacksAndMessages(null)
        closeMedia()
        if (layout != null) mp.detachViews()
        layout = null
        mp.setEventListener(null)
        mp.release()
        vlc.release()
        return Futures.immediateVoidFuture()
    }

    /** For the screens: where it is (ms). */
    val positionMs: Long get() = mp.time.coerceAtLeast(0)
}
