package app.lumo.player

import app.lumo.wu.WuJournal
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import app.lumo.media.Media
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What plays, for the whole app (screens, service, notification): Media3's
 * ExoPlayer by default; for one item Media3 can't play, libVLC takes over,
 * then the next item goes back to Media3. Main thread only.
 */
@OptIn(UnstableApi::class)
object Playback {
    enum class Engine { MEDIA3, VLC }

    private lateinit var app: Context
    lateinit var exo: ExoPlayer
        private set
    var vlc: VlcPlayer? = null
        private set
    /** Set by [PlaybackService]: the media session follows the engine in use. */
    var session: MediaSession? = null

    private val _engine = MutableStateFlow(Engine.MEDIA3)
    val engine: StateFlow<Engine> = _engine.asStateFlow()

    /** Lecture simple, the song once more, or the song in a loop (for this listening, not kept). */
    enum class Repeat { OFF, ONCE, LOOP }
    private val _repeat = MutableStateFlow(Repeat.OFF)
    val repeat: StateFlow<Repeat> = _repeat.asStateFlow()

    /** OFF → ONCE → LOOP → OFF. */
    fun nextRepeat(): Repeat = setRepeat(Repeat.entries[(_repeat.value.ordinal + 1) % Repeat.entries.size])

    private fun setRepeat(r: Repeat): Repeat {
        _repeat.value = r
        if (ready) exo.repeatMode = if (r == Repeat.OFF) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE
        return r
    }

    /** The player in use now. */
    val player: Player get() = if (_engine.value == Engine.VLC) vlc ?: exo else exo

    private var ready = false

    fun init(context: Context) {
        if (ready) return
        ready = true
        app = context.applicationContext
        // The sound passes by Loudness on its way (a copy): « Bouge avec le son » follows the music.
        val renderers = object : androidx.media3.exoplayer.DefaultRenderersFactory(app) {
            override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean) =
                androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(androidx.media3.exoplayer.audio.TeeAudioProcessor(Loudness)))
                    .build()
        }
        exo = ExoPlayer.Builder(app, renderers)
            // MP3s told their real length (a mix's header often says only its first track's).
            .setMediaSourceFactory(androidx.media3.exoplayer.source.DefaultMediaSourceFactory(app, Mp3Lengths(app)))
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(SEEK_MS)
            .setSeekForwardIncrementMs(SEEK_MS)
            .build()
        exo.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                val vlc = Fallback.needsVlc(error.errorCode)
                WuJournal.warn(app, "Lecture : ${error.errorCodeName}" + if (vlc) ", passage à VLC" else "")
                if (vlc) toVlc()
            }

            // A file of the phone whose length or moving Media3 can't find: to the Journal, with its kind only.
            override fun onPlaybackStateChanged(state: Int) {
                // The end of the queue: stopped for good (Android's media controls go away), back at the last item's start.
                if (state == Player.STATE_ENDED) { stopForGood(fromStart = true); return }
                val item = exo.currentMediaItem ?: return
                if (state != Player.STATE_READY || !isLocal(item)) return
                if (exo.duration == C.TIME_UNSET || !exo.isCurrentMediaItemSeekable) {
                    val kind = exo.audioFormat?.sampleMimeType ?: exo.videoFormat?.sampleMimeType ?: "?"
                    WuJournal.warn(app, "Lecture : " + (if (exo.duration == C.TIME_UNSET) "longueur inconnue" else "pas de déplacement possible") + " ($kind)")
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                if (Fallback.missesTracks(tracks)) toVlc()
            }

            // « Une fois »: the song has started again, so the next end goes on to the following one.
            override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT && _repeat.value == Repeat.ONCE) setRepeat(Repeat.OFF)
            }
        })
        exo.repeatMode = if (_repeat.value == Repeat.OFF) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE
    }

    /** Plays [items] from [index] (a folder, or one file or link). */
    fun play(items: List<MediaItem>, index: Int = 0) {
        toMedia3()
        exo.setMediaItems(items, index.coerceIn(0, (items.size - 1).coerceAtLeast(0)), 0)
        startCurrent()
    }

    /** Plays exo's current item: with Media3, or with libVLC for a link Media3 can't open. */
    private fun startCurrent() {
        if (Fallback.vlcOnly(exo.currentMediaItem?.localConfiguration?.uri?.scheme)) { toVlc(); return }
        exo.prepare()
        exo.play()
    }

    /** Media3 can't: the same item, from where it was, through libVLC. */
    private fun toVlc() {
        if (_engine.value == Engine.VLC) return
        val item = exo.currentMediaItem ?: return
        val at = exo.currentPosition
        val video = isVideo(item)
        exo.stop()
        val v = vlc ?: VlcPlayer(app) { nextAfterVlc() }.also { vlc = it }
        _engine.value = Engine.VLC
        session?.player = v
        v.open(item, at, video)
    }

    /** Back to Media3; libVLC (tens of MB) is freed until it is needed again. */
    private fun toMedia3() {
        if (_engine.value == Engine.MEDIA3) return
        _engine.value = Engine.MEDIA3
        session?.player = exo
        vlc?.release()
        vlc = null
    }

    /** The service ends: both engines are freed ([init] builds them again next time). */
    fun release() {
        if (!ready) return
        session = null
        _engine.value = Engine.MEDIA3
        vlc?.release()
        vlc = null
        exo.release()
        ready = false
    }

    /** libVLC finished its item: the folder goes on with Media3. */
    private fun nextAfterVlc() {
        // Repeated: libVLC plays the same song again from the start.
        if (_repeat.value != Repeat.OFF) {
            val item = exo.currentMediaItem ?: return
            if (_repeat.value == Repeat.ONCE) setRepeat(Repeat.OFF)
            vlc?.open(item, 0, isVideo(item))
            return
        }
        if (!exo.hasNextMediaItem()) { stopForGood(fromStart = true); return }
        toMedia3()
        exo.seekToNextMediaItem()
        startCurrent()
    }

    /** Lumo's screens are visible (set by the activity): a pause there is not left behind. */
    var appVisible = false

    /**
     * Playback is over (end of the queue, a long pause, Lumo swiped away): the
     * player stops, so Android's media controls go away instead of staying as a
     * dead card. The queue stays, and [resume] starts it again.
     */
    fun stopForGood(fromStart: Boolean = false) {
        if (!ready) return
        val at = if (fromStart) 0L else player.currentPosition.coerceAtLeast(0)
        toMedia3()
        exo.pause()
        exo.stop()
        if (exo.mediaItemCount > 0) exo.seekTo(exo.currentMediaItemIndex, at)
    }

    /** « Lecture »: goes on, or starts again a queue that was stopped ([stopForGood], an error). */
    fun resume() {
        if (_engine.value == Engine.MEDIA3 && exo.playbackState == Player.STATE_IDLE && exo.mediaItemCount > 0) startCurrent()
        else player.play()
    }

    /** What plays now, to keep ([SavedQueue]); null when nothing. */
    fun saved(): SavedQueue? {
        if (!ready) return null
        val items = (0 until exo.mediaItemCount).map { i ->
            val item = exo.getMediaItemAt(i)
            SavedItem(
                uri = item.localConfiguration?.uri?.toString().orEmpty(),
                title = item.mediaMetadata.title?.toString() ?: "Lecture",
                subtitle = item.mediaMetadata.artist?.toString(),
                video = isVideo(item),
            )
        }
        return SavedQueue.of(items, exo.currentMediaItemIndex, player.currentPosition)
    }

    fun next() {
        if (!exo.hasNextMediaItem()) return
        toMedia3()
        exo.seekToNextMediaItem(); startCurrent()
    }

    fun previous() {
        if (_engine.value == Engine.VLC) {
            if ((vlc?.positionMs ?: 0) > 3000 || !exo.hasPreviousMediaItem()) { vlc?.seekTo(0); return }
            toMedia3()
            exo.seekToPreviousMediaItem(); startCurrent()
            return
        }
        exo.seekToPrevious(); if (exo.playbackState == Player.STATE_IDLE) exo.prepare(); exo.play()
    }

    /** The current item has a picture (a video, or a link that turned out to be one). */
    fun hasVideo(): Boolean = when (_engine.value) {
        Engine.VLC -> vlc?.hasVideo == true || exo.currentMediaItem?.let(::isVideo) == true
        Engine.MEDIA3 -> exo.videoSize.width > 0 || exo.currentMediaItem?.let(::isVideo) == true
    }

    /** The picture's width and height, 0 until known. */
    fun videoSize(): Pair<Int, Int> = when (_engine.value) {
        Engine.VLC -> vlc?.videoSize ?: (0 to 0)
        // Some videos have non-square pixels: their real width is width × ratio.
        Engine.MEDIA3 -> exo.videoSize.let { (it.width * it.pixelWidthHeightRatio).toInt() to it.height }
    }

    private const val VIDEO = "lumo.video"

    /** −10 s / +10 s, everywhere (screen, notification, mini window). */
    const val SEEK_MS = 10_000L

    /** A file of the phone (not a link). */
    fun isLocal(item: MediaItem): Boolean = item.localConfiguration?.uri?.scheme in setOf("content", "file")

    fun isVideo(item: MediaItem): Boolean = item.mediaMetadata.extras?.getBoolean(VIDEO) == true

    /** A Media3 item for one of the phone's files. */
    fun itemOf(m: Media): MediaItem = item(m.uri, m.title, m.folder, m.video)

    /** A Media3 item for a saved one ([SavedQueue]). */
    fun itemOf(s: SavedItem): MediaItem = item(s.uri, s.title, s.subtitle, s.video)

    /** A Media3 item for a file opened from another app, or a link (picture unknown until it plays). */
    fun item(uri: String, title: String, subtitle: String? = null, video: Boolean = false): MediaItem =
        MediaItem.Builder()
            .setMediaId(uri)
            .setUri(Uri.parse(uri))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(subtitle)
                    .setMediaType(if (video) MediaMetadata.MEDIA_TYPE_VIDEO else MediaMetadata.MEDIA_TYPE_MUSIC)
                    // The phone's files: their picture comes from Android ([Artwork]).
                    .setArtworkUri(Uri.parse(uri).takeIf { it.scheme == "content" })
                    .setExtras(Bundle().apply { putBoolean(VIDEO, video) })
                    .build(),
            )
            .build()
}
