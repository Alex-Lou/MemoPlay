package app.lumo.ui

import android.graphics.Bitmap
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lumo.player.Loudness
import app.lumo.state.Backdrop
import app.lumo.state.Settings
import app.lumo.wu.WuLook
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/** A background's colours: three lights and the base they glow on; [light]: a light page (no adding of lights). */
data class Tints(val a: Color, val b: Color, val c: Color, val base: Color, val light: Boolean = false)

/** The theme's colours as a background's. */
fun tintsOf(c: LumoColors) = Tints(c.grad.first(), c.grad[c.grad.size / 2], c.grad.last(), c.bg, light = !c.isDark)

/**
 * A cover's colours, read from 144 of its pixels: its three most present
 * vivid hues, on a deep shade of its average. [fallback] for a cover with
 * no colour (black and white) or none at all.
 */
fun tintsOf(cover: Bitmap?, fallback: Tints): Tints {
    cover ?: return fallback
    val small = runCatching { Bitmap.createScaledBitmap(cover, 12, 12, true) }.getOrNull() ?: return fallback
    val hsv = FloatArray(3)
    val count = IntArray(12)
    val sums = Array(12) { FloatArray(3) }
    var r = 0f; var g = 0f; var b = 0f
    for (y in 0 until 12) for (x in 0 until 12) {
        val p = small.getPixel(x, y)
        val pr = android.graphics.Color.red(p) / 255f; val pg = android.graphics.Color.green(p) / 255f; val pb = android.graphics.Color.blue(p) / 255f
        r += pr; g += pg; b += pb
        android.graphics.Color.colorToHSV(p, hsv)
        if (hsv[1] < 0.25f || hsv[2] < 0.25f) continue
        val k = ((hsv[0] / 30f).toInt()).coerceIn(0, 11)
        count[k]++; sums[k][0] += pr; sums[k][1] += pg; sums[k][2] += pb
    }
    if (small !== cover) small.recycle()
    val top = (0 until 12).filter { count[it] > 0 }.sortedByDescending { count[it] }.take(3)
        .map { k -> vivid(Color(sums[k][0] / count[k], sums[k][1] / count[k], sums[k][2] / count[k])) }
    if (top.isEmpty()) return fallback
    val avg = Color(r / 144f, g / 144f, b / 144f)
    return Tints(top[0], top.getOrElse(1) { turn(top[0], 40f) }, top.getOrElse(2) { turn(top[0], -40f) }, lerp(avg, Color.Black, 0.72f))
}

/** A colour pushed to glow: full value, a good saturation. */
private fun vivid(c: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(c.toArgb(), hsv)
    return Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], max(hsv[1], 0.55f), max(hsv[2], 0.85f))))
}

private fun turn(c: Color, degrees: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(c.toArgb(), hsv)
    return Color(android.graphics.Color.HSVToColor(floatArrayOf((hsv[0] + degrees + 360f) % 360f, hsv[1], hsv[2])))
}

/** What moves in the scenes: made once, moved each frame (no new objects while it plays). */
class BackdropState {
    var t = 0f
    private var seed = 1234567L
    private fun rnd(): Float { seed = seed * 16807 % 2147483647; return seed / 2147483647f }

    // Méduses: the specks of the sea, the jellyfish.
    val snow = Array(60) { floatArrayOf(rnd(), rnd(), 0.5f + rnd() * 1.5f, rnd()) }
    val jelly = Array(5) { floatArrayOf(rnd(), rnd(), 0.5f + rnd() * 0.7f, rnd() * 6f) } // x, y, size, phase
    // Vortex: each speck's angle, distance (1 far → 0 centre), colour.
    val vortex = Array(220) { floatArrayOf(rnd() * 7f, rnd(), rnd()) }
    // Son: the rings sent on each beat (their age; < 0: unused).
    val rings = FloatArray(8) { -1f }
    var shown = 0f
    private var lastBeat = 0f

    /** Moves everything [dt] seconds on ([level]: the music's loudness now). */
    fun step(dt: Float, level: Float, playing: Boolean) {
        t += dt
        for (s in snow) { s[1] += dt * 0.012f * s[2]; if (s[1] > 1f) s[1] = 0f }
        for (j in jelly) {
            val pulse = sin(t * 1.6f + j[3])
            j[1] -= dt * (0.018f + 0.02f * max(0f, pulse)) * j[2]
            if (j[1] < -0.15f) { j[1] = 1.15f; j[0] = rnd() }
        }
        for (v in vortex) {
            v[1] -= dt * 0.07f * (1.2f - v[1])
            v[0] += dt * (0.25f + 1.2f * (1f - v[1]))
            if (v[1] < 0.03f) { v[1] = 1f; v[0] = rnd() * 7f }
        }
        val target = if (playing) level else 0f
        shown += (target - shown) * minOf(1f, dt * 12f)
        for (i in rings.indices) if (rings[i] >= 0f) { rings[i] += dt * 0.55f; if (rings[i] > 1.4f) rings[i] = -1f }
        // A beat: the sound jumps above what it was a moment ago.
        if (playing && level > 0.25f && level > lastBeat * 1.25f && t > 0.2f) {
            val free = rings.indexOfFirst { it < 0f }
            if (free >= 0 && rings.none { it in 0f..0.18f }) rings[free] = 0f
        }
        lastBeat = lastBeat + (level - lastBeat) * minOf(1f, dt * 4f)
    }
}

/** A soft round light. */
private fun DrawScope.light(at: Offset, radius: Float, c: Color, alpha: Float, add: Boolean) {
    if (radius <= 0f || alpha <= 0f) return
    drawCircle(Brush.radialGradient(listOf(c.copy(alpha = alpha.coerceIn(0f, 1f)), c.copy(alpha = 0f)), at, radius), radius, at,
        blendMode = if (add) BlendMode.Plus else BlendMode.SrcOver)
}

/** The music player's background, as [s] says, at the moment [st] is at. */
fun DrawScope.drawBackdrop(s: Settings, tints: Tints, st: BackdropState) {
    val w = size.width
    val h = size.height
    val k = s.intensity
    val t = st.t
    when (s.backdrop) {
        // Pochette and Thème: big slow sheets of light in its colours, which swell a little with the music.
        Backdrop.COVER, Backdrop.THEME -> {
            drawRect(tints.base)
            val add = !tints.light
            val cs = arrayOf(tints.a, tints.b, tints.c)
            val lvl = st.shown
            for (i in 0 until 5) {
                val sp = 0.11f + i * 0.037f
                light(Offset(w * (0.5f + 0.48f * sin(t * sp + i * 1.7f)), h * (0.45f + 0.42f * cos(t * sp * 0.8f + i * 2.3f))),
                    w * (0.75f + 0.2f * sin(t * 0.2f + i) + 0.12f * lvl), cs[i % 3], ((if (add) 0.42f else 0.3f) + 0.14f * lvl) * k, add)
            }
        }
        // Bouge avec le son: a halo that swells, rings on the beats, bars at the bottom.
        Backdrop.SOUND -> {
            drawRect(tints.base)
            val lvl = st.shown
            val c = Offset(w / 2, h * 0.36f)
            light(c, w * (0.55f + 0.3f * lvl), tints.a, (0.22f + 0.45f * lvl) * k, true)
            light(c, w * 0.35f, tints.c, 0.25f * lvl * k, true)
            for (r in st.rings) if (r >= 0f) {
                drawCircle(tints.a.copy(alpha = (0.4f * (1f - r / 1.4f) * k).coerceIn(0f, 1f)), w * 0.3f + r * w * 0.6f, c, style = Stroke(2f * density))
            }
            val n = 36
            val bw = w / n
            for (i in 0 until n) {
                val wave = abs(sin(i * 1.7f + t * 3.1f) * sin(i * 0.37f + t * 1.3f))
                val bh = h * 0.16f * k * (0.25f + 0.75f * wave) * (0.15f + 1.1f * lvl)
                val col = if (i % 2 == 0) tints.c else tints.a
                drawRect(Brush.verticalGradient(listOf(col.copy(alpha = 0f), col.copy(alpha = 0.5f)), h - bh, h), Offset(i * bw + 1f, h - bh), Size(bw - 2f, bh),
                    blendMode = BlendMode.Plus)
            }
        }
        Backdrop.SCENE -> if (s.scene == Backdrop.VORTEX) vortex(st, k) else jellyfish(st, k)
    }
}

/** Méduses: the deep sea, specks drifting down, jellyfish rising as they pulse. */
private fun DrawScope.jellyfish(st: BackdropState, k: Float) {
    val w = size.width
    val h = size.height
    val t = st.t
    drawRect(Brush.verticalGradient(0f to Color(0xFF0B3A4A), 0.6f to Color(0xFF062330), 1f to Color(0xFF030C14)))
    light(Offset(w * 0.5f, -h * 0.05f), w * 0.9f, Color(0xFF78E6FF), 0.16f * k, true)
    for (s in st.snow) {
        drawCircle(Color(0xFFBEF0FF).copy(alpha = (0.12f + 0.25f * s[3]) * k + 0.05f), s[2] * density,
            Offset(s[0] * w + sin(t * 0.4f + s[3] * 9f) * 6f * density, s[1] * h))
    }
    val path = Path()
    for (j in st.jelly) {
        val pulse = sin(t * 1.6f + j[3])
        val x = j[0] * w + sin(t * 0.3f + j[3]) * 14f * density
        val y = j[1] * h
        val bw = 38f * density * j[2] * (1f + 0.08f * pulse)
        val bh = 26f * density * j[2] * (1f - 0.08f * pulse)
        for (i in 0 until 5) {
            val sx = x + (i - 2) * bw * 0.18f
            path.rewind(); path.moveTo(sx, y)
            path.quadraticTo(sx + sin(t * 2f + i + j[3]) * 6f * density, y + bh * 1.8f, sx + sin(t * 1.4f + i) * 4f * density, y + bh * 3.6f)
            drawPath(path, Brush.verticalGradient(listOf(Color(0xFFC8F0FF).copy(alpha = 0.35f * k), Color.Transparent), y, y + bh * 3.6f),
                style = Stroke(1.2f * density, cap = StrokeCap.Round))
        }
        light(Offset(x, y - bh * 0.4f), bw * 1.4f, Color(0xFF8FE9FF), 0.18f * k, true)
        path.rewind(); path.moveTo(x - bw / 2, y)
        path.cubicTo(x - bw / 2, y - bh * 1.3f, x + bw / 2, y - bh * 1.3f, x + bw / 2, y)
        path.quadraticTo(x, y + bh * 0.25f, x - bw / 2, y); path.close()
        drawPath(path, Brush.radialGradient(
            0f to Color(0xFFFFE1F8).copy(alpha = 0.8f * k), 0.5f to Color(0xFFAAE6FF).copy(alpha = 0.45f * k), 1f to Color(0x006EBEF0),
            center = Offset(x, y - bh * 0.6f), radius = bw * 0.7f,
        ))
    }
}

/** Vortex: specks spiralling into a dark eye, faster as they near it. */
private fun DrawScope.vortex(st: BackdropState, k: Float) {
    val w = size.width
    val h = size.height
    drawRect(Color(0xFF0D0B1A))
    val cx = w / 2
    val cy = h * 0.38f
    val reach = hypot(w, h) * 0.6f
    val cs = arrayOf(Color(0xFFFF3D9A), Color(0xFFA855F7), Color(0xFF22D3EE))
    light(Offset(cx, cy), w * 0.8f, Color(0xFFA855F7), 0.12f * k, true)
    for (v in st.vortex) {
        val r = v[1] * reach
        val a = v[0]
        val tail = 0.06f + 0.18f * (1f - v[1])
        val p1 = Offset(cx + cos(a) * r, cy + sin(a) * r * 0.62f)
        val p0 = Offset(cx + cos(a - tail) * r * 1.02f, cy + sin(a - tail) * r * 0.62f * 1.02f)
        drawLine(cs[(v[2] * 3).toInt().coerceIn(0, 2)].copy(alpha = 0.6f * k), p0, p1, (0.8f + 1.8f * (1f - v[1])) * density, StrokeCap.Round, blendMode = BlendMode.Plus)
    }
    drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent), Offset(cx, cy), 60f * density), 60f * density, Offset(cx, cy))
}

/**
 * The background, moving: about 30 images a second, only while Lumo is on
 * screen; slowed right down when Android's animations are turned off.
 */
@Composable
fun MusicBackdrop(s: Settings, tints: Tints, playing: Boolean, modifier: Modifier = Modifier) {
    val st = remember { BackdropState() }
    var frame by remember { mutableLongStateOf(0L) }
    val onScreen = rememberOnScreen()
    val context = LocalContext.current
    val calm = remember { AndroidSettings.Global.getFloat(context.contentResolver, AndroidSettings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    LaunchedEffect(onScreen, s.speed, playing) {
        if (!onScreen) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameMillis { now ->
                if (last == 0L) last = now
                val dt = (now - last) / 1000f
                if (dt >= 0.03f) {
                    last = now
                    // In pause, or nothing playing, the scene keeps moving, slow and calm; « Son » rests.
                    val pace = (if (calm) 0.15f else s.speed) * (if (playing) 1f else 0.25f)
                    st.step(minOf(dt, 0.1f) * pace, Loudness.level, playing)
                    frame = now
                }
            }
        }
    }
    Canvas(modifier) {
        frame // read: each new frame draws again
        drawBackdrop(s, tints, st)
    }
}

/** A still of the background ([px] square), for Android's media notification. */
fun stillBackdrop(s: Settings, tints: Tints, px: Int = 512): Bitmap {
    val image = ImageBitmap(px, px)
    val st = BackdropState().apply { repeat(60) { step(0.12f, 0.5f, true) } }
    CanvasDrawScope().draw(Density(px / 360f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(image), Size(px.toFloat(), px.toFloat())) {
        drawBackdrop(s, tints, st)
    }
    return image.asAndroidBitmap()
}

/** White ink on the player's background (every one is dark), but the theme's own on a light theme. */
fun inkLight(s: Settings, c: LumoColors) = s.backdrop != Backdrop.THEME || c.isDark

/** The veil's colour: black on the dark backgrounds, white on a light theme. */
fun veilColour(s: Settings, c: LumoColors) = if (inkLight(s, c)) Color.Black else Color.White

/** Lumo is on screen (started): the animations run only then. */
@Composable
fun rememberOnScreen(): Boolean {
    val state by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    return state.isAtLeast(Lifecycle.State.STARTED)
}

/** The background's colours: the theme's, or the cover's (on a deep night when it has none). */
fun backdropTints(s: Settings, c: LumoColors, cover: Bitmap?): Tints {
    val theme = tintsOf(c)
    return if (s.backdrop == Backdrop.THEME) theme else tintsOf(cover, theme.copy(base = Color(0xFF14102B), light = false))
}

/** For Android's media notification, away from Compose: the theme Lumo shows now. */
fun shadeStill(s: Settings, cover: Bitmap?): Bitmap {
    val c = WuLook.look?.takeIf { s.followWuos }?.colors ?: if (s.theme == "scrapbook") ScrapbookColors else NeoColors
    return stillBackdrop(s, backdropTints(s, c, cover))
}
