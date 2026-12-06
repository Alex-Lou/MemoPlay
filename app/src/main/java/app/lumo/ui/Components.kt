package app.lumo.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------------------------------------------------------------- Icons --

/** Hand-drawn line icons (24×24, round strokes), same style as Kit-nNote's. */
object Icons {
    private fun line(vararg d: String, width: Float = 2f): ImageVector {
        val b = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        for (p in d) b.addPath(
            pathData = addPathNodes(p), fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        )
        return b.build()
    }

    val folder = line("M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z")
    val file = line("M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z", "M14 3v5h5")
    val image = line("M5 4h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z", "M8.5 10.5a1.5 1.5 0 1 0 0-3 1.5 1.5 0 0 0 0 3z", "m21 15-5-5-11 11")
    val video = line("M4 6h11a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2z", "m17 10 5-3v10l-5-3")
    val music = line("M9 18V5l11-2v13", "M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0zM20 16a3 3 0 1 1-6 0 3 3 0 0 1 6 0z")
    val doc = line("M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z", "M14 3v5h5", "M9 13h6M9 17h4")
    val download = line("M12 4v11M7 10l5 5 5-5", "M5 20h14")
    val apk = line("M7 4h10a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z", "M11 17h2")
    val zip = line("M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z", "M14 3v5h5", "M10 4v1M10 7v1M10 10v1M9 13h2v3H9z")
    val star = line("m12 3 2.7 5.6 6.1.9-4.4 4.3 1 6.1L12 17l-5.4 2.9 1-6.1-4.4-4.3 6.1-.9z")
    val search = line("M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14z", "m20 20-3.5-3.5")
    val sort = line("M3 6h13M3 12h9M3 18h5", "M18 9V20M15 17l3 3 3-3")
    val more = line("M12 5h.01M12 12h.01M12 19h.01", width = 3f)
    val back = line("m15 18-6-6 6-6")
    val chevron = line("m9 18 6-6-6-6")
    val copy = line("M10 8h9a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1h-9a1 1 0 0 1-1-1V9a1 1 0 0 1 1-1z", "M15 8V5a1 1 0 0 0-1-1H5a1 1 0 0 0-1 1v10a1 1 0 0 0 1 1h4")
    val move = line("M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", "M10 13h6M13 10l3 3-3 3")
    val share = line("M18 8a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM6 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM18 22a3 3 0 1 0 0-6 3 3 0 0 0 0 6z", "m8.6 13.5 6.8 4M15.4 6.5l-6.8 4")
    val edit = line("M4 20h4L19 9l-4-4L4 16z", "m13.5 6.5 4 4")
    val info = line("M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z", "M12 11v5M12 8h.01")
    val check = line("m5 12.5 4.5 4.5L19 7.5")
    val plus = line("M12 5v14M5 12h14")
    val newFolder = line("M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", "M12 11v5M9.5 13.5h5")
    val trash = line("M3 6h18M8 6V4a1 1 0 0 1 1-1h6a1 1 0 0 1 1 1v2M6 6l1 14a1 1 0 0 0 1 1h8a1 1 0 0 0 1-1l1-14")
    val restore = line("M4 12a8 8 0 1 0 2.4-5.7", "M4 4v4h4")
    val broom = line("M19 3 11 11", "M6.5 12.5 11 11l1.5 4.5", "M4 21c0-5 2.5-8.5 2.5-8.5l6 3S11 19 4 21z")
    val x = line("M6 6l12 12M18 6 6 18")
    val sun = line("M12 16a4 4 0 1 0 0-8 4 4 0 0 0 0 8z", "M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4")
    /** A link: « thème de WuOS ». */
    val link = line("M10 13a5 5 0 0 0 7.5.5l3-3a5 5 0 0 0-7-7l-1.7 1.7", "M14 11a5 5 0 0 0-7.5-.5l-3 3a5 5 0 0 0 7 7l1.7-1.7")
    val moon = line("M21 12.8A9 9 0 1 1 11.2 3 7 7 0 0 0 21 12.8z")
    val home = line("M3 11 12 4l9 7", "M5 10v10h14V10")
    val selectAll = line("M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h6v6h-6z")
    val warn = line("M12 3 2 20h20z", "M12 10v4M12 17.5h.01")
    val play = line("M7 4.5v15l12.5-7.5z")
    val pause = line("M8 5v14M16 5v14", width = 3f)
    val next = line("M6 5v14l10-7z", "M18 5v14")
    // Repeat, drawn for Lumo: a straight way on (simple), a loop with a 1 (once), a loop with ∞ (loop).
    val repeatOff = line("M3 12h14", "m13 8 4 4-4 4", "M21 7v10")
    private const val LOOP_TOP = "M6 9.5V9a3 3 0 0 1 3-3h10"
    private const val LOOP_BOTTOM = "M18 14.5v.5a3 3 0 0 1-3 3H5"
    val repeatOnce = line(LOOP_TOP, "m16 3 3 3-3 3", LOOP_BOTTOM, "m8 21-3-3 3-3", "M11 11l1.5-1.2V15")
    val repeatLoop = line(LOOP_TOP, "m16 3 3 3-3 3", LOOP_BOTTOM, "m8 21-3-3 3-3",
        "M12 12c-.9-1-1.6-1.5-2.3-1.5a1.5 1.5 0 0 0 0 3c.7 0 1.4-.5 2.3-1.5s1.6-1.5 2.3-1.5a1.5 1.5 0 0 1 0 3c-.7 0-1.4-.5-2.3-1.5z", width = 1.8f)
    val prev = line("M18 5v14L8 12z", "M6 5v14")
    val back10 = line("M4 12a8 8 0 1 0 2.4-5.7", "M4 4v4h4", "M10.5 10v5M13.5 10h1.5a1 1 0 0 1 1 1v3a1 1 0 0 1-1 1h-1.5")
    val fwd10 = line("M20 12a8 8 0 1 1-2.4-5.7", "M20 4v4h-4", "M9 10v5M12 10h1.5a1 1 0 0 1 1 1v3a1 1 0 0 1-1 1H12")
    val pip = line("M3 6a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", "M12 12h7v6h-7z")
    val openFile = line("M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", "M10.5 10.5v5l4-2.5z")
    val turn = line("M4 9V5a1 1 0 0 1 1-1h4M20 15v4a1 1 0 0 1-1 1h-4", "M20 9V5a1 1 0 0 0-1-1h-4M4 15v4a1 1 0 0 0 1 1h4")
    val stream = line("M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z", "M3 12h18M12 3c2.5 2.7 3.5 5.7 3.5 9s-1 6.3-3.5 9c-2.5-2.7-3.5-5.7-3.5-9s1-6.3 3.5-9z")
}

@Composable
fun MemoIcon(icon: ImageVector, contentDescription: String?, tint: Color = LumoThemeTokens.colors.text, size: Dp = 24.dp) {
    Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(size))
}

// ------------------------------------------------------------ Cat bits --

/** A paw print (Kit-nNote's "pinned" mark): filled, in [color]. */
@Composable
fun Paw(size: Dp, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension / 24f
        scale(s, s, pivot = Offset.Zero) {
            drawOval(color, Offset(6.3f, 12.4f), Size(11.4f, 8f))
            fun toe(cx: Float, cy: Float, rx: Float, ry: Float, deg: Float) =
                rotate(deg, Offset(cx, cy)) { drawOval(color, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2)) }
            toe(5.3f, 10.9f, 1.9f, 2.4f, -24f)
            toe(9.3f, 7.1f, 2.05f, 2.65f, -8f)
            toe(14.7f, 7.1f, 2.05f, 2.65f, 8f)
            toe(18.7f, 10.9f, 1.9f, 2.4f, 24f)
        }
    }
}

private val earLeft = PathParser().parsePathString("M19 52 C13 36 13 20 19 13 C25 9 38 17 46 27 Z").toPath()
private val earRight = PathParser().parsePathString("M81 52 C87 36 87 20 81 13 C75 9 62 17 54 27 Z").toPath()
private val earInLeft = PathParser().parsePathString("M23 40 C20 30 20 22 23 18 C27 17 34 22 39 28 Z").toPath()
private val earInRight = PathParser().parsePathString("M77 40 C80 30 80 22 77 18 C73 17 66 22 61 28 Z").toPath()

/**
 * The cat-eared round button from Kit-nNote (gradient head, ears, whiskers,
 * a "+" or any icon). One ear twitches now and then.
 */
@Composable
fun CatFab(onClick: () -> Unit, contentDescription: String, size: Dp = 88.dp, icon: ImageVector = Icons.plus) {
    val c = LumoThemeTokens.colors
    val twitch by rememberInfiniteTransition(label = "ear").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(11000), RepeatMode.Restart), label = "t",
    )
    val earAngle = when {
        twitch < 0.88f -> 0f
        twitch < 0.91f -> -9f
        twitch < 0.94f -> 3f
        twitch < 0.97f -> -5f
        else -> 0f
    }
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClickLabel = contentDescription, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val k = this.size.minDimension / 100f
            // In the drawing's own 100×100 space (it is drawn inside scale(k)).
            val grad = Brush.linearGradient(c.grad, Offset(0f, 0f), Offset(100f, 100f))
            scale(k, k, pivot = Offset.Zero) {
                // glow
                drawCircle(Brush.radialGradient(listOf(c.grad[1].copy(alpha = 0.45f), Color.Transparent), Offset(50f, 64f), 46f), 46f, Offset(50f, 64f))
                rotate(earAngle, Offset(40f, 40f)) { drawPath(earLeft, grad) }
                drawPath(earRight, grad)
                drawCircle(grad, 33f, Offset(50f, 58f))
                drawPath(earInLeft, Color(0x66FFD2E6))
                drawPath(earInRight, Color(0x66FFD2E6))
                drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.4f), Color.Transparent), Offset(38f, 44f), 34f), 33f, Offset(50f, 58f))
                val w = Stroke(1.8f, cap = StrokeCap.Round)
                drawLine(c.grad[0].copy(alpha = 0.75f), Offset(17f, 60f), Offset(2f, 58.5f), 1.8f, StrokeCap.Round)
                drawLine(c.grad[0].copy(alpha = 0.75f), Offset(17f, 66f), Offset(3f, 69.5f), 1.8f, StrokeCap.Round)
                drawLine(c.grad[2].copy(alpha = 0.75f), Offset(83f, 60f), Offset(98f, 58.5f), w.width, StrokeCap.Round)
                drawLine(c.grad[2].copy(alpha = 0.75f), Offset(83f, 66f), Offset(97f, 69.5f), w.width, StrokeCap.Round)
            }
        }
        Box(Modifier.padding(top = size * 0.16f)) {
            Icon(icon, contentDescription, tint = c.onPrimary, modifier = Modifier.size(size * 0.36f))
        }
    }
}

// -------------------------------------------------------------- Shapes --

val CardShape = RoundedCornerShape(18.dp)

/** Kit-nNote's card: rounded 18dp, surface, thin border. */
@Composable
fun MemoCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val c = LumoThemeTokens.colors
    Surface(
        modifier = modifier.then(if (onClick != null) Modifier.clip(CardShape).clickable(onClick = onClick) else Modifier),
        shape = CardShape,
        color = c.surface,
        border = BorderStroke(1.dp, c.border),
        shadowElevation = if (c.isDark) 0.dp else 2.dp,
    ) { content() }
}

/** A pill-shaped button: gradient (primary) or quiet (surface). */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val c = LumoThemeTokens.colors
    val bg = if (primary) Modifier.background(gradBrush(), CircleShape) else Modifier.background(c.surface2, CircleShape).border(1.dp, c.border, CircleShape)
    Row(
        modifier
            .height(52.dp)
            .clip(CircleShape)
            .then(bg)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val fg = if (primary) c.onPrimary else c.text
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp))
            Box(Modifier.size(8.dp))
        }
        Text(text, color = fg, fontFamily = Fonts.body, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}

/** A round icon button (36–56dp). */
@Composable
fun RoundButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit, size: Dp = 52.dp, primary: Boolean = false) {
    val c = LumoThemeTokens.colors
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .then(if (primary) Modifier.background(gradBrush()) else Modifier.background(c.surface2).border(1.dp, c.border, CircleShape))
            .clickable(onClickLabel = contentDescription, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = if (primary) c.onPrimary else c.text, modifier = Modifier.size(size * 0.44f))
    }
}

/** A chip, selected = filled with primary. */
@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, contentDescription: String? = null) {
    val c = LumoThemeTokens.colors
    Box(
        modifier
            .clip(CircleShape)
            .then(if (selected) Modifier.background(c.primary) else Modifier.background(c.surface).border(1.dp, c.border, CircleShape))
            .clickable(role = Role.Checkbox, onClickLabel = contentDescription, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (selected) c.onPrimary else c.muted,
            fontFamily = Fonts.body,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 14.sp,
        )
    }
}

/** A progress ring in the brand gradient (0..1), with content in the middle. */
@Composable
fun ProgressRing(progress: Float, modifier: Modifier = Modifier, stroke: Dp = 10.dp, content: @Composable () -> Unit) {
    val c = LumoThemeTokens.colors
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val w = stroke.toPx()
            val inset = w / 2
            val arcSize = Size(size.width - w, size.height - w)
            drawArc(c.surface2, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(w))
            val sweep = 360f * (1f - progress.coerceIn(0f, 1f))
            drawArc(
                Brush.sweepGradient(c.grad + c.grad.first(), center), -90f, sweep, false,
                Offset(inset, inset), arcSize, style = Stroke(w, cap = StrokeCap.Round),
            )
        }
        content()
    }
}

// ------------------------------------------------------------ Tab bar --

data class Tab(val label: String, val icon: ImageVector)

/** The bottom bar: four tabs, the selected one in a soft gradient pill. */
@Composable
fun TabBar(tabs: List<Tab>, selected: Int, onSelect: (Int) -> Unit) {
    val c = LumoThemeTokens.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(c.bg.copy(alpha = 0.92f))
            .navigationBarsPadding()
            .padding(PaddingValues(horizontal = 12.dp, vertical = 8.dp)),
        horizontalArrangement = Arrangement.SpaceAround,
    ) {
        tabs.forEachIndexed { i, tab ->
            val on = i == selected
            Column(
                Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(role = Role.Tab, onClickLabel = tab.label) { onSelect(i) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .height(32.dp)
                        .clip(CircleShape)
                        .then(if (on) Modifier.background(Brush.linearGradient(c.grad.map { it.copy(alpha = 0.22f) })) else Modifier)
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(tab.icon, null, tint = if (on) c.primary else c.muted, modifier = Modifier.size(22.dp))
                }
                Text(
                    tab.label,
                    color = if (on) c.text else c.muted,
                    fontFamily = Fonts.body,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

/** A screen title: big, in the display font, with the brand gradient. */
@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    val c = LumoThemeTokens.colors
    val brush = remember(c) { Brush.linearGradient(c.grad) }
    Text(
        text,
        modifier = modifier,
        style = androidx.compose.ui.text.TextStyle(brush = brush),
        fontFamily = LumoThemeTokens.type.display,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
    )
}

