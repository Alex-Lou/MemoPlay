package app.lumo

import android.app.PictureInPictureParams
import android.content.ComponentName
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import app.lumo.player.Playback
import app.lumo.player.PlaybackService
import app.lumo.state.Prefs
import app.lumo.ui.AppBackground
import app.lumo.ui.LibraryScreen
import app.lumo.ui.MemoClockTheme
import app.lumo.ui.PlayerScreen
import app.lumo.wu.WuLook
import com.google.common.util.concurrent.ListenableFuture

class MainActivity : ComponentActivity() {
    /** The player screen is open (else the library). */
    private var playerOpen by mutableStateOf(false)
    private var inPip by mutableStateOf(false)

    /** Connects to [PlaybackService]: it starts and keeps the media session (notification, background). */
    private var controller: ListenableFuture<MediaController>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Playback.init(this)
        controller = MediaController.Builder(this, SessionToken(this, ComponentName(this, PlaybackService::class.java))).buildAsync()
        if (savedInstanceState == null) openFrom(intent)
        setContent {
            val settings by Prefs.settings.collectAsStateWithLifecycle()
            MemoClockTheme(settings.theme, settings.followWuos) {
                AppBackground {
                    if (playerOpen) {
                        BackHandler { playerOpen = false }
                        PlayerScreen(inPip = inPip, onClose = { playerOpen = false }, onPip = ::enterPip, onVideo = ::updatePip)
                    } else {
                        LibraryScreen(theme = settings.theme, onOpenPlayer = { playerOpen = true })
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFrom(intent)
    }

    /** « Ouvrir avec Lumo » from another app (Fold-Up, a browser…): play it right away. */
    private fun openFrom(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri = intent.data ?: return
        val video = intent.type?.startsWith("video/") == true
        Playback.play(listOf(Playback.item(uri.toString(), nameOf(uri), video = video)))
        playerOpen = true
    }

    private fun nameOf(uri: Uri): String = runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Lecture"

    override fun onResume() {
        super.onResume()
        WuLook.refresh(this)
    }

    // --------------------------------------------------- Picture in picture --

    private var videoPlaying = false

    private fun pipParams(): PictureInPictureParams {
        val (w, h) = Playback.videoSize()
        val ratio = if (w > 0 && h > 0) Rational(w, h) else Rational(16, 9)
        // Android refuses ratios beyond 2.39:1 either way.
        val clamped = when {
            ratio.toFloat() > 2.39f -> Rational(239, 100)
            ratio.toFloat() < 1 / 2.39f -> Rational(100, 239)
            else -> ratio
        }
        val b = PictureInPictureParams.Builder().setAspectRatio(clamped)
        if (Build.VERSION.SDK_INT >= 31) b.setAutoEnterEnabled(videoPlaying).setSeamlessResizeEnabled(true)
        return b.build()
    }

    /** The player says whether a video plays: the middle button then shrinks it into a mini window by itself. */
    private fun updatePip(playing: Boolean) {
        videoPlaying = playing
        runCatching { setPictureInPictureParams(pipParams()) }
    }

    private fun enterPip() {
        runCatching { enterPictureInPictureMode(pipParams()) }
    }

    /** Before Android 12 there is no automatic mini window: ask for it when the user leaves. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT < 31 && videoPlaying && playerOpen) enterPip()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
        // The mini window closed (swiped away): stop the picture with it.
        if (!isInPictureInPictureMode && lifecycle.currentState == androidx.lifecycle.Lifecycle.State.CREATED) Playback.player.pause()
    }

    /** Leaving without a mini window: a video pauses; music goes on. */
    override fun onStop() {
        super.onStop()
        if (!isInPictureInPictureMode && Playback.hasVideo()) Playback.player.pause()
    }

    override fun onDestroy() {
        controller?.let { MediaController.releaseFuture(it) }
        super.onDestroy()
    }
}
