package app.lumo

import android.content.ComponentName
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import app.lumo.media.Opened
import app.lumo.player.Playback
import app.lumo.player.PlaybackService
import app.lumo.player.ShadeButtons
import app.lumo.state.Leave
import app.lumo.state.Prefs
import app.lumo.ui.AppBackground
import app.lumo.ui.LibraryScreen
import app.lumo.ui.LumoTheme
import app.lumo.ui.PlayerScreen
import app.lumo.ui.SettingsScreen
import app.lumo.wu.WuLook
import com.google.common.util.concurrent.ListenableFuture

class MainActivity : ComponentActivity() {
    companion object {
        /** From Android's media controls (notification, card): Lumo on « Lecture en cours ». */
        const val ACTION_NOW_PLAYING = "app.lumo.action.NOW_PLAYING"
    }

    /** The player screen is open (else the library). */
    private var playerOpen by mutableStateOf(false)
    private var settingsOpen by mutableStateOf(false)
    private var inPip by mutableStateOf(false)

    /** Connects to [PlaybackService]: it starts and keeps the media session (notification, background). */
    private var controller: ListenableFuture<MediaController>? = null
    private val mini = MiniWindow(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Playback.init(this)
        mini.start()
        controller = MediaController.Builder(this, SessionToken(this, ComponentName(this, PlaybackService::class.java))).buildAsync()
        if (savedInstanceState == null) openFrom(intent)
        setContent {
            val settings by Prefs.settings.collectAsStateWithLifecycle()
            LaunchedEffect(settings.onLeave) { onVideo(video, playing) }
            LumoTheme(settings.theme, settings.followWuos) {
                AppBackground {
                    // The library stays underneath (its tab, folder and scroll are kept); the player slides up over it.
                    Box(if (playerOpen) Modifier.clearAndSetSemantics { } else Modifier) {
                        LibraryScreen(theme = settings.theme, onOpenPlayer = { playerOpen = true }, onSettings = { settingsOpen = true })
                    }
                    AnimatedVisibility(
                        playerOpen,
                        enter = slideInVertically(tween(320)) { it } + fadeIn(tween(220)),
                        exit = slideOutVertically(tween(280)) { it } + fadeOut(tween(200)),
                    ) {
                        BackHandler { playerOpen = false }
                        AppBackground {
                            PlayerScreen(
                                inPip = inPip,
                                onClose = { playerOpen = false },
                                onPip = mini::enter,
                                onVideo = ::onVideo,
                                onPictureBounds = { mini.bounds = it },
                                onSettings = { settingsOpen = true },
                            )
                        }
                    }
                    // The settings, from the ⋮ of every screen, over everything.
                    AnimatedVisibility(
                        settingsOpen,
                        enter = slideInVertically(tween(300)) { it / 6 } + fadeIn(tween(220)),
                        exit = slideOutVertically(tween(240)) { it / 6 } + fadeOut(tween(180)),
                    ) {
                        AppBackground { SettingsScreen { settingsOpen = false } }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFrom(intent)
    }

    /** « Ouvrir avec Lumo » from another app (Fold-Up, a browser…): play it right away. Android's media controls: the player screen. */
    private fun openFrom(intent: Intent?) {
        if (intent?.action == ACTION_NOW_PLAYING) {
            settingsOpen = false
            playerOpen = Playback.player.currentMediaItem != null
            return
        }
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri = intent.data ?: return
        Playback.play(listOf(Opened.item(this, uri, intent.type)))
        playerOpen = true
    }

    override fun onResume() {
        super.onResume()
        WuLook.refresh(this)
    }

    // --------------------------------------------------- Picture in picture --

    /** A video is on the player screen, and plays. */
    private var video = false
    private var playing = false

    /** The player says whether a video is shown and plays (or the setting changed): the mini window follows. */
    private fun onVideo(video: Boolean, playing: Boolean) {
        this.video = video
        this.playing = playing
        mini.update(playing, auto = video && playing && Prefs.settings.value.onLeave == Leave.PIP)
    }

    /** Before Android 12 there is no automatic mini window: ask for it when the user leaves. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT < 31 && video && playerOpen && Playback.player.isPlaying && Prefs.settings.value.onLeave == Leave.PIP) mini.enter()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
        // The mini window's ✕ (or a swipe): the window leaves without Lumo coming back to the screen
        // (not even STARTED). Same as the notification's « Fermer »: all stops, the service ends.
        if (!isInPictureInPictureMode && !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) closePlayback()
    }

    /** « Fermer », asked from the screen side: the service's own close command. */
    private fun closePlayback() {
        val c = controller?.takeIf { it.isDone }?.let { runCatching { it.get() }.getOrNull() }
        if (c != null) c.sendCustomCommand(SessionCommand(ShadeButtons.CLOSE_ACTION, Bundle.EMPTY), Bundle.EMPTY)
        else Playback.stopForGood()
    }

    override fun onStart() {
        super.onStart()
        Playback.appVisible = true
        Playback.vlc?.showPicture(true)
    }

    /** Leaving without a mini window: a video pauses if so chosen, else its sound goes on; music always goes on. */
    override fun onStop() {
        super.onStop()
        Playback.appVisible = false
        if (isInPictureInPictureMode) return
        if (Playback.hasVideo() && Prefs.settings.value.onLeave == Leave.PAUSE) Playback.player.pause()
        Playback.vlc?.showPicture(false)
    }

    override fun onDestroy() {
        mini.stop()
        controller?.let { MediaController.releaseFuture(it) }
        super.onDestroy()
    }
}
