package app.lumo.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.C
import androidx.media3.common.Player
import app.lumo.player.Playback
import kotlinx.coroutines.delay

/** What the screens show of the playback, read a few times a second (it follows the engine in use). */
data class PlayState(
    /** The file or link that plays (for its picture). */
    val uri: String? = null,
    val title: String? = null,
    val subtitle: String? = null,
    val playing: Boolean = false,
    val buffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    /** A live stream (no end): known once it plays, never while it loads. */
    val live: Boolean = false,
    val video: Boolean = false,
    val vlc: Boolean = false,
    /** The picture's width / height; 0 until known. */
    val aspect: Float = 0f,
    val hasNext: Boolean = false,
    val error: String? = null,
)

fun readPlayState(): PlayState {
    val p = Playback.player
    val item = p.currentMediaItem ?: return PlayState()
    val (w, h) = Playback.videoSize()
    return PlayState(
        uri = item.localConfiguration?.uri?.toString(),
        title = item.mediaMetadata.title?.toString(),
        subtitle = item.mediaMetadata.artist?.toString(),
        playing = p.isPlaying || (p.playWhenReady && p.playbackState == Player.STATE_BUFFERING),
        buffering = p.playbackState == Player.STATE_BUFFERING,
        positionMs = p.currentPosition.coerceAtLeast(0),
        durationMs = p.duration.takeIf { it > 0 } ?: 0,
        // A file of the phone is never live, even when its length is not known.
        live = p.isCurrentMediaItemLive || (p.playbackState == Player.STATE_READY && p.duration == C.TIME_UNSET && !Playback.isLocal(item)),
        video = Playback.hasVideo(),
        vlc = Playback.engine.value == Playback.Engine.VLC,
        aspect = if (w > 0 && h > 0) w.toFloat() / h else 0f,
        hasNext = Playback.exo.hasNextMediaItem(),
        error = p.playerError?.let { "Impossible de lire ce fichier." },
    )
}

/**
 * The playback for a screen: read again on each player event, and while it
 * plays, 4 times a second for the bar (only while the screen is visible).
 * Nothing runs when nothing plays.
 */
@Composable
fun rememberPlayState(): PlayState {
    var s by remember { mutableStateOf(readPlayState()) }
    val engine by Playback.engine.collectAsStateWithLifecycle()
    DisposableEffect(engine) {
        val p = Playback.player
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) { s = readPlayState() }
        }
        p.addListener(listener)
        s = readPlayState()
        onDispose { p.removeListener(listener) }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(s.playing, lifecycle) {
        if (s.playing) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) { s = readPlayState(); delay(250) }
        }
    }
    return s
}
