package app.lumo.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.media3.common.Player
import app.lumo.player.Playback
import kotlinx.coroutines.delay

/** What the screens show of the playback, read a few times a second (it follows the engine in use). */
data class PlayState(
    val title: String? = null,
    val subtitle: String? = null,
    val playing: Boolean = false,
    val buffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val video: Boolean = false,
    val vlc: Boolean = false,
    val hasNext: Boolean = false,
    val error: String? = null,
)

fun readPlayState(): PlayState {
    val p = Playback.player
    val item = p.currentMediaItem ?: return PlayState()
    return PlayState(
        title = item.mediaMetadata.title?.toString(),
        subtitle = item.mediaMetadata.artist?.toString(),
        playing = p.isPlaying || (p.playWhenReady && p.playbackState == Player.STATE_BUFFERING),
        buffering = p.playbackState == Player.STATE_BUFFERING,
        positionMs = p.currentPosition.coerceAtLeast(0),
        durationMs = p.duration.takeIf { it > 0 } ?: 0,
        video = Playback.hasVideo(),
        vlc = Playback.engine.value == Playback.Engine.VLC,
        hasNext = Playback.exo.hasNextMediaItem(),
        error = p.playerError?.let { "Impossible de lire ce fichier." },
    )
}

@Composable
fun rememberPlayState(): PlayState {
    var s by remember { mutableStateOf(readPlayState()) }
    LaunchedEffect(Unit) { while (true) { s = readPlayState(); delay(250) } }
    return s
}
