package app.lumo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.lumo.R
import app.lumo.wu.WuLook

/*
 * Design tokens, the same as Kit-nNote's tokens.css (and MemoCat's): one
 * palette (primitives), then roles per theme. Screens read roles only, via
 * LumoThemeTokens.colors, never a raw colour.
 */
private object Pal {
    val white = Color(0xFFFFFFFF)
    // Neo
    val night950 = Color(0xFF0D0B1A); val night900 = Color(0xFF14102B); val night850 = Color(0xFF171334)
    val night800 = Color(0xFF201A4D); val lilac50 = Color(0xFFECEBFF); val lilac400 = Color(0xFF9A94C8)
    val ink950 = Color(0xFF12071A); val pink500 = Color(0xFFFF3D9A); val cyan400 = Color(0xFF22D3EE)
    val purple500 = Color(0xFFA855F7); val coral500 = Color(0xFFFF5D73)
    // Scrapbook
    val sand200 = Color(0xFFF2E9DA); val sand250 = Color(0xFFEFE3D1); val sand300 = Color(0xFFE4D6BF)
    val paper0 = Color(0xFFFFFDF9); val paper50 = Color(0xFFFFFAF1); val paper100 = Color(0xFFFBF2E4)
    val brown800 = Color(0xFF3C332A); val brown500 = Color(0xFF8A7C68); val rose500 = Color(0xFFC65B7C)
    val sage500 = Color(0xFF6F9A76); val copper500 = Color(0xFFD98B53); val red700 = Color(0xFFC0392B)
}

@Immutable
data class LumoColors(
    val isDark: Boolean,
    val bg: Color, val bg2: Color, val surface: Color, val surface2: Color, val border: Color,
    val text: Color, val muted: Color,
    val primary: Color, val onPrimary: Color, val accent: Color, val accent2: Color, val danger: Color,
    /** The brand gradient's stops (pink → purple → cyan, or copper → rose). */
    val grad: List<Color>,
    /** The soft colour glows behind the app (top-left, top-right, bottom). */
    val glows: List<Color>,
    /** WuOS's background gradient end (bg → bgEnd), when its theme has one. */
    val bgEnd: Color? = null,
)

val NeoColors = LumoColors(
    isDark = true,
    bg = Pal.night950, bg2 = Pal.night900, surface = Pal.night850, surface2 = Pal.night800,
    border = Color.White.copy(alpha = 0.10f), text = Pal.lilac50, muted = Pal.lilac400,
    primary = Pal.pink500, onPrimary = Pal.ink950, accent = Pal.cyan400, accent2 = Pal.purple500, danger = Pal.coral500,
    grad = listOf(Pal.pink500, Pal.purple500, Pal.cyan400),
    glows = listOf(Pal.purple500.copy(alpha = 0.28f), Pal.cyan400.copy(alpha = 0.18f), Pal.pink500.copy(alpha = 0.20f)),
)

val ScrapbookColors = LumoColors(
    isDark = false,
    bg = Pal.sand200, bg2 = Pal.sand250, surface = Pal.paper50, surface2 = Pal.paper100,
    border = Pal.sand300, text = Pal.brown800, muted = Pal.brown500,
    primary = Pal.rose500, onPrimary = Pal.paper0, accent = Pal.sage500, accent2 = Pal.copper500, danger = Pal.red700,
    grad = listOf(Pal.copper500, Pal.rose500, Pal.rose500),
    glows = listOf(Pal.copper500.copy(alpha = 0.14f), Pal.rose500.copy(alpha = 0.10f), Color.Transparent),
)

object Fonts {
    private val inter = FontFamily(
        Font(R.font.inter_regular, FontWeight.Normal),
        Font(R.font.inter_medium, FontWeight.Medium),
        Font(R.font.inter_semibold, FontWeight.SemiBold),
    )
    private val spaceGrotesk = FontFamily(Font(R.font.space_grotesk_medium, FontWeight.Medium), Font(R.font.space_grotesk_bold, FontWeight.Bold))

    /** The text's font: WuOS's when the app follows it. */
    val body: FontFamily get() = WuLook.active()?.body ?: inter
    /** The numbers' font: WuOS's when the app follows it. */
    val grotesk: FontFamily get() = WuLook.active()?.digits ?: spaceGrotesk
    val script = FontFamily(Font(R.font.caveat_bold, FontWeight.Bold))
}

@Immutable
data class LumoType(val display: FontFamily, val body: FontFamily, val script: FontFamily)

private val LocalColors = staticCompositionLocalOf { NeoColors }
private val LocalType = staticCompositionLocalOf { LumoType(Fonts.grotesk, Fonts.body, Fonts.script) }

object LumoThemeTokens {
    val colors: LumoColors @Composable get() = LocalColors.current
    val type: LumoType @Composable get() = LocalType.current
}

/**
 * Scrapbook titles use the handwritten font, like in Kit-nNote; numbers stay in the grotesk.
 * With [followWuos] and WuOS there, WuOS's colours and fonts instead.
 */
@Composable
fun LumoTheme(theme: String, followWuos: Boolean, content: @Composable () -> Unit) {
    val wu = WuLook.look?.takeIf { followWuos }
    val colors = wu?.colors ?: if (theme == "scrapbook") ScrapbookColors else NeoColors
    val type = LumoType(
        display = if (wu == null && theme == "scrapbook") Fonts.script else Fonts.grotesk,
        body = Fonts.body,
        script = Fonts.script,
    )
    val scheme = if (colors.isDark) {
        darkColorScheme(
            primary = colors.primary, onPrimary = colors.onPrimary, secondary = colors.accent,
            background = colors.bg, surface = colors.surface, onSurface = colors.text, onBackground = colors.text,
            surfaceVariant = colors.surface2, onSurfaceVariant = colors.muted, outline = colors.border, error = colors.danger,
            surfaceContainerHigh = colors.surface, surfaceContainerHighest = colors.surface2, surfaceContainerLow = colors.bg2,
        )
    } else {
        lightColorScheme(
            primary = colors.primary, onPrimary = colors.onPrimary, secondary = colors.accent,
            background = colors.bg, surface = colors.surface, onSurface = colors.text, onBackground = colors.text,
            surfaceVariant = colors.surface2, onSurfaceVariant = colors.muted, outline = colors.border, error = colors.danger,
            surfaceContainerHigh = colors.surface, surfaceContainerHighest = colors.surface2, surfaceContainerLow = colors.bg2,
        )
    }
    CompositionLocalProvider(LocalColors provides colors, LocalType provides type) {
        MaterialTheme(
            colorScheme = scheme,
            typography = MaterialTheme.typography.copy(
                bodyLarge = TextStyle(fontFamily = Fonts.body, fontSize = 16.sp),
                bodyMedium = TextStyle(fontFamily = Fonts.body, fontSize = 14.sp),
                labelLarge = TextStyle(fontFamily = Fonts.body, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
            ),
            content = content,
        )
    }
}

/** The app's background: the base colour with three soft glows (as Kit-nNote's --app-bg). */
@Composable
fun AppBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val c = LumoThemeTokens.colors
    Box(
        modifier
            .fillMaxSize()
            .background(c.bgEnd?.let { Brush.linearGradient(listOf(c.bg, it)) } ?: SolidColor(c.bg))
            .drawBehind {
                val r = size.maxDimension * 0.62f
                drawRect(Brush.radialGradient(listOf(c.glows[0], Color.Transparent), Offset(size.width * 0.08f, -size.height * 0.08f), r))
                drawRect(Brush.radialGradient(listOf(c.glows[1], Color.Transparent), Offset(size.width * 1.1f, size.height * 0.06f), r * 0.85f))
                drawRect(Brush.radialGradient(listOf(c.glows[2], Color.Transparent), Offset(size.width * 0.5f, size.height * 1.15f), r * 0.75f))
            },
        content = content,
    )
}

/** The brand gradient as a brush. */
@Composable
fun gradBrush(): Brush = Brush.linearGradient(LumoThemeTokens.colors.grad)
