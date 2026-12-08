package app.lumo.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import app.lumo.media.Library
import app.lumo.player.Playback
import app.lumo.state.Cover
import app.lumo.state.Prefs
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.withFrameMillis
import androidx.compose.foundation.Canvas
import app.lumo.player.Loudness
import kotlin.math.sin
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import kotlinx.coroutines.delay
import org.videolan.libvlc.util.VLCVideoLayout

/**
 * The player: a video full screen (tap to show the controls), or the music
 * with a big round cover in the theme's colours. In the mini window: the
 * picture alone. [onVideo] tells whether a video plays (for the mini window).
 */
@Composable
fun PlayerScreen(
    inPip: Boolean,
    onClose: () -> Unit,
    onPip: () -> Unit,
    onVideo: (video: Boolean, playing: Boolean) -> Unit,
    onPictureBounds: (android.graphics.Rect) -> Unit,
    onSettings: () -> Unit,
) {
    val s = rememberPlayState()
    val engine by Playback.engine.collectAsStateWithLifecycle()
    LaunchedEffect(s.video, s.playing) { onVideo(s.video, s.playing) }
    DisposableEffect(Unit) { onDispose { onVideo(false, false) } }

    if (s.video) {
        var controls by remember { mutableStateOf(true) }
        // Each touch on the controls (a button, the bar) counts: they hide 3 s after the last one.
        var touched by remember { mutableIntStateOf(0) }
        // In pause the controls stay; while it plays they hide by themselves.
        val shown = controls || !s.playing
        LaunchedEffect(controls, s.playing, touched) {
            if (!s.playing) controls = true // so they are still there for 3 s when it plays again
            else if (controls) { delay(3000); controls = false }
        }
        // Turned by hand (true: landscape, false: portrait); null: as the video is.
        var turned by remember(s.uri) { mutableStateOf<Boolean?>(null) }
        val wide = turned ?: (s.aspect > 1f)
        if (!inPip) FullScreen(landscape = turned ?: if (s.aspect > 1f) true else null)
        Box(
            Modifier.fillMaxSize().background(Color.Black)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { controls = !shown },
        ) {
            VideoSurface(
                engine,
                Modifier.fillMaxSize().onGloballyPositioned { c ->
                    val b = c.boundsInWindow()
                    onPictureBounds(android.graphics.Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt()))
                },
            )
            if (!inPip) AnimatedVisibility(shown, enter = fadeIn(), exit = fadeOut()) {
                Box(
                    Modifier.fillMaxSize()
                        // Seen, not taken: the buttons still get their touch.
                        .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false); touched++ } }
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Black.copy(alpha = 0.3f), Color.Black.copy(alpha = 0.65f)))),
                ) {
                    Header(s, onClose, onPip, light = true, Modifier.align(Alignment.TopCenter), onTurn = { turned = !wide; controls = true }, onSettings = onSettings)
                    VideoControls(s)
                }
            }
        }
    } else {
        // The music: its background moving behind (as chosen in the settings), its cover, its buttons.
        val c = LumoThemeTokens.colors
        val look by Prefs.settings.collectAsStateWithLifecycle()
        val cover = rememberCover(s.uri)
        val tints = remember(cover, look.backdrop, c) { backdropTints(look, c, cover) }
        val light = inkLight(look, c)
        val grad = if (look.coverButtons) listOf(tints.a, tints.b, tints.c) else c.grad
        Box(Modifier.fillMaxSize()) {
            MusicBackdrop(look, tints, s.playing, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(veilColour(look, c).copy(alpha = look.veil)))
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Header(s, onClose, onPip = null, light = light, titled = false, onSettings = onSettings)
                Spacer(Modifier.weight(1f))
                CoverArt(look.cover, cover, grad, s.playing)
                Text(
                    s.title.orEmpty(), color = if (light) Color.White else c.text, fontFamily = LumoThemeTokens.type.display, fontWeight = FontWeight.Bold,
                    fontSize = if (look.cover == Cover.NONE) 30.sp else 24.sp,
                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 28.dp),
                )
                s.subtitle?.let { Text(it, color = if (light) Color.White.copy(alpha = 0.75f) else c.muted, fontFamily = Fonts.body, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp)) }
                Spacer(Modifier.weight(1f))
                Controls(s, light = light, grad = grad, modifier = Modifier.navigationBarsPadding().padding(bottom = 16.dp))
            }
        }
    }
}

/** The cover: a disc or a square in a ring of the buttons' colours, a vinyl turning while it plays, or none. */
@Composable
private fun CoverArt(shape: String, cover: android.graphics.Bitmap?, grad: List<Color>, playing: Boolean) {
    val c = LumoThemeTokens.colors
    @Composable
    fun Picture(modifier: Modifier, icon: Int) {
        // Crossfade: the cover shows up softly once it is read.
        Crossfade(cover, modifier, label = "cover") { bmp ->
            if (bmp != null) Image(bmp.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(Icons.music, null, tint = c.primary, modifier = Modifier.size(icon.dp)) }
        }
    }
    if (shape == Cover.NONE) return
    // The pastille beats with the sound: up at once, down slowly. With libVLC (no level) it only breathes;
    // in pause it settles; with Android's animations off it stays still.
    var beat by remember { mutableFloatStateOf(0f) }
    val beatOnScreen = rememberOnScreen()
    val context = LocalContext.current
    val still = remember { android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    LaunchedEffect(playing, beatOnScreen, still) {
        if (!beatOnScreen) return@LaunchedEffect
        var last = 0L
        var t = 0f
        while (true) {
            var settled = false
            withFrameMillis { now ->
                val dt = if (last == 0L) 0f else minOf(0.1f, (now - last) / 1000f)
                last = now
                t += dt
                val lvl = Loudness.level
                val target = when {
                    !playing || still -> 0f
                    lvl > 0.01f -> lvl.coerceIn(0f, 1f)
                    else -> 0.15f * (0.5f + 0.5f * sin(t * 2.2f))
                }
                beat += (target - beat) * (if (target > beat) 0.55f else minOf(1f, dt * 3.5f))
                settled = target == 0f && beat < 0.005f
            }
            if (settled) { beat = 0f; return@LaunchedEffect }
        }
    }
    val swell = if (shape == Cover.VINYL) 0.03f else 0.07f
    val glow = grad.first()
    Box(contentAlignment = Alignment.Center) {
        // A soft light behind it, brighter on each beat.
        Canvas(Modifier.size(320.dp)) {
            if (beat > 0.005f) drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.5f * beat), Color.Transparent)), size.minDimension / 2)
        }
        Box(Modifier.graphicsLayer { val k = 1f + swell * beat; scaleX = k; scaleY = k }) { CoverShape(shape, grad, playing) { m, i -> Picture(m, i) } }
    }
}

@Composable
private fun CoverShape(shape: String, grad: List<Color>, playing: Boolean, Picture: @Composable (Modifier, Int) -> Unit) {
    val c = LumoThemeTokens.colors
    when (shape) {
        Cover.VINYL -> {
            var angle by remember { mutableFloatStateOf(0f) }
            val onScreen = rememberOnScreen()
            LaunchedEffect(playing, onScreen) {
                if (!playing || !onScreen) return@LaunchedEffect
                var last = 0L
                while (true) withFrameMillis { now -> if (last != 0L) angle = (angle + (now - last) * 0.04f) % 360f; last = now }
            }
            Box(
                Modifier.size(262.dp).graphicsLayer { rotationZ = angle }.clip(CircleShape).background(Color(0xFF0B0B0D))
                    .drawBehind {
                        // The grooves: fine rings, a light catching them on one side.
                        val step = 5.dp.toPx()
                        var r = size.minDimension / 2 - 4.dp.toPx()
                        while (r > 66.dp.toPx()) { drawCircle(Color.White.copy(alpha = 0.05f), r, style = Stroke(0.8.dp.toPx())); r -= step }
                        drawCircle(Brush.sweepGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.10f), Color.Transparent, Color.White.copy(alpha = 0.06f), Color.Transparent)))
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(122.dp).clip(CircleShape).background(Brush.linearGradient(grad)), contentAlignment = Alignment.Center) {
                    Picture(Modifier.size(114.dp).clip(CircleShape), 44)
                }
                Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFF0B0B0D)))
            }
        }
        Cover.SQUARE -> Box(
            Modifier.size(240.dp).clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(grad)),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(232.dp).clip(RoundedCornerShape(22.dp)).background(c.bg.copy(alpha = 0.82f)), contentAlignment = Alignment.Center) {
                Picture(Modifier.fillMaxSize(), 84)
            }
        }
        else -> Box(
            Modifier.size(240.dp).clip(CircleShape).background(Brush.linearGradient(grad)),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(232.dp).clip(CircleShape).background(c.bg.copy(alpha = 0.82f)), contentAlignment = Alignment.Center) {
                Picture(Modifier.fillMaxSize(), 84)
            }
        }
    }
}

/** The picture: Media3's view, or libVLC's when it plays. */
@OptIn(UnstableApi::class)
@Composable
private fun VideoSurface(engine: Playback.Engine, modifier: Modifier) {
    if (engine == Playback.Engine.MEDIA3) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    player = Playback.exo
                }
            },
            onRelease = { it.player = null },
            modifier = modifier,
        )
    } else {
        AndroidView(
            factory = { ctx -> VLCVideoLayout(ctx).apply { layoutParams = ViewGroup.LayoutParams(-1, -1) } },
            update = { Playback.vlc?.attach(it) },
            onRelease = { Playback.vlc?.attach(null) },
            modifier = modifier,
        )
    }
}

@Composable
private fun Header(
    s: PlayState, onClose: () -> Unit, onPip: (() -> Unit)?, light: Boolean, modifier: Modifier = Modifier, onTurn: (() -> Unit)? = null,
    titled: Boolean = light, onSettings: () -> Unit,
) {
    val c = LumoThemeTokens.colors
    val ink = if (light) Color.White else c.text
    Row(modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBtn(Icons.back, "Retour à la bibliothèque", onClose, tint = ink)
        Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
            if (titled) Text(s.title.orEmpty(), color = ink, fontFamily = Fonts.body, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            // Honest about the engine: libVLC took over for this file.
            if (s.vlc) Text("Lu par libVLC", color = if (light) Color.White.copy(alpha = 0.7f) else c.muted, fontFamily = Fonts.body, fontSize = 12.sp)
        }
        if (onTurn != null) IconBtn(Icons.turn, "Tourner l'écran", onTurn, tint = ink)
        if (onPip != null) IconBtn(Icons.pip, "Mini fenêtre", onPip, tint = ink)
        IconBtn(Icons.more, "Réglages", onSettings, tint = ink)
    }
}

@Composable
private fun Controls(s: PlayState, light: Boolean, grad: List<Color>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Bar(s, light, grad.first())
        Buttons(s, light, Modifier.padding(top = 8.dp), grad, repeat = true)
        Spacer(Modifier.height(4.dp))
    }
}

/** Over a video, as on YouTube: the buttons in the middle of the picture, the bar at the bottom. */
@Composable
private fun VideoControls(s: PlayState, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize()) {
        Buttons(s, light = true, Modifier.align(Alignment.Center))
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Bar(s, light = true)
        }
    }
}

/** The error, then the bar with the times, or « En direct ». */
@Composable
private fun ColumnScope.Bar(s: PlayState, light: Boolean, accent: Color = LumoThemeTokens.colors.primary) {
    val c = LumoThemeTokens.colors
    val soft = if (light) Color.White.copy(alpha = 0.75f) else c.muted
    s.error?.let { Text(it, color = c.danger, fontFamily = Fonts.body, fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp)) }
    if (s.live) LivePill(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp)) else SeekBar(s, soft, accent)
}

/** ‹‹  −10 s  ⏯  +10 s  ›› */
@Composable
private fun Buttons(s: PlayState, light: Boolean, modifier: Modifier = Modifier, grad: List<Color> = LumoThemeTokens.colors.grad, repeat: Boolean = false) {
    val c = LumoThemeTokens.colors
    val ink = if (light) Color.White else c.text
    val context = LocalContext.current
    val mode by Playback.repeat.collectAsStateWithLifecycle()
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        IconBtn(Icons.prev, "Précédent", { Playback.previous() }, tint = ink)
        if (!s.live) IconBtn(Icons.back10, "Reculer de 10 secondes", { Playback.player.seekBack() }, tint = ink)
        Box(
            Modifier.size(68.dp).clip(CircleShape).background(Brush.linearGradient(grad))
                .clickable(onClickLabel = if (s.playing) "Pause" else "Lecture") { if (s.playing) Playback.player.pause() else Playback.resume() },
            contentAlignment = Alignment.Center,
        ) {
            val on = if (grad == c.grad) c.onPrimary else if (grad.first().luminance() > 0.45f) Color(0xFF14101C) else Color.White
            Icon(if (s.playing) Icons.pause else Icons.play, null, tint = on, modifier = Modifier.size(30.dp))
        }
        if (!s.live) IconBtn(Icons.fwd10, "Avancer de 10 secondes", { Playback.player.seekForward() }, tint = ink)
        IconBtn(Icons.next, "Suivant", { Playback.next() }, tint = ink, enabled = s.hasNext)
        if (repeat && !s.live) IconBtn(
            when (mode) { Playback.Repeat.OFF -> Icons.repeatOff; Playback.Repeat.ONCE -> Icons.repeatOnce; Playback.Repeat.LOOP -> Icons.repeatLoop },
            when (mode) { Playback.Repeat.OFF -> "Lecture simple"; Playback.Repeat.ONCE -> "Répéter une fois"; Playback.Repeat.LOOP -> "En boucle" },
            {
                val now = Playback.nextRepeat()
                val said = when (now) { Playback.Repeat.OFF -> "Lecture simple"; Playback.Repeat.ONCE -> "Ce morceau encore une fois"; Playback.Repeat.LOOP -> "Ce morceau en boucle" }
                android.widget.Toast.makeText(context, said, android.widget.Toast.LENGTH_SHORT).show()
            },
            tint = if (mode == Playback.Repeat.OFF) ink.copy(alpha = 0.6f) else grad.first(),
        )
    }
}

/** The bar: while dragging it follows the finger; the player seeks when it is let go. */
@Composable
private fun SeekBar(s: PlayState, soft: Color, accent: Color) {
    val c = LumoThemeTokens.colors
    var dragging by remember { mutableStateOf(false) }
    var drag by remember { mutableFloatStateOf(0f) }
    val known = s.durationMs > 0
    val fraction = if (known) (s.positionMs.toFloat() / s.durationMs).coerceIn(0f, 1f) else 0f
    Slider(
        value = if (dragging) drag else fraction,
        onValueChange = { dragging = true; drag = it },
        onValueChangeFinished = { Playback.player.seekTo((drag * s.durationMs).toLong()); dragging = false },
        enabled = known,
        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = soft.copy(alpha = 0.3f)),
    )
    Row(Modifier.fillMaxWidth()) {
        Text(Library.duration(if (dragging) (drag * s.durationMs).toLong() else s.positionMs).ifEmpty { "0:00" }, color = soft, fontFamily = Fonts.grotesk, fontSize = 12.sp)
        Spacer(Modifier.weight(1f))
        Text(Library.duration(s.durationMs).ifEmpty { "–:––" }, color = soft, fontFamily = Fonts.grotesk, fontSize = 12.sp)
    }
}

/** A live stream (radio, live video) has no end: « ● En direct » instead of the bar. */
@Composable
private fun LivePill(modifier: Modifier = Modifier) {
    val c = LumoThemeTokens.colors
    Row(
        modifier.clip(CircleShape).background(c.primary.copy(alpha = 0.16f)).padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(c.primary))
        Text("En direct", color = c.primary, fontFamily = Fonts.body, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp))
    }
}

/**
 * A video takes the whole screen: Android's bars hide (a swipe from the
 * edge shows them a moment), and the screen turns: [landscape] true or
 * false, or null to follow the phone. All back to normal when it closes.
 */
@Composable
private fun FullScreen(landscape: Boolean?) {
    val activity = LocalContext.current.findActivity() ?: return
    DisposableEffect(activity) {
        val bars = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            bars.show(WindowInsetsCompat.Type.systemBars())
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    LaunchedEffect(landscape) {
        activity.requestedOrientation = when (landscape) {
            true -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            false -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            null -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
