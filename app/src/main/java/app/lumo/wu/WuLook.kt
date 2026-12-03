package app.lumo.wu

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.lumo.state.Prefs
import app.lumo.ui.MemoColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The look of WuOS (our launcher), followed when « Suivre WuOS » is on:
 * its theme's colours and its two fonts, read from WuOS's LookProvider
 * (contract v1, docs/famille.md in WuOS). No WuOS, an older one, or
 * anything unreadable: [look] stays null and the app keeps its own theme.
 */
object WuLook {
    private val LOOK: Uri = Uri.parse("content://app.wuos.look/look")

    class Shared(val colors: MemoColors, val body: FontFamily?, val digits: FontFamily?)

    /** What WuOS shares now, or null. Compose state: the screens follow it. */
    var look by mutableStateOf<Shared?>(null)
        private set

    /** The look to use: WuOS's when it is there and the app follows it. */
    fun active(): Shared? = look?.takeIf { Prefs.settings.value.followWuos }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var watching = false

    /** Reads the look now, and again each time WuOS says it changed. */
    fun start(context: Context) {
        val app = context.applicationContext
        if (!watching) {
            watching = true
            runCatching {
                app.contentResolver.registerContentObserver(LOOK, false, object : ContentObserver(Handler(Looper.getMainLooper())) {
                    override fun onChange(selfChange: Boolean) = refresh(app)
                })
            }
        }
        refresh(app)
    }

    /** Reads it again (also on each return to the app, in case a change was missed). */
    fun refresh(context: Context) {
        val app = context.applicationContext
        scope.launch { look = withContext(Dispatchers.IO) { runCatching { read(app) }.getOrNull() } }
    }

    private fun read(context: Context): Shared? {
        val row = context.contentResolver.query(LOOK, null, null, null, null)?.use { c ->
            if (!c.moveToFirst()) return null
            (0 until c.columnCount).associate { i ->
                c.getColumnName(i) to if (c.getType(i) == android.database.Cursor.FIELD_TYPE_INTEGER) c.getInt(i) else c.getString(i)
            }
        } ?: return null
        val colors = WuColors.of(row) ?: return null
        return Shared(
            colors,
            body = font(context, "text", row["font"] as? String),
            digits = font(context, "digits", row["digits"] as? String),
        )
    }

    /** A font of WuOS as a file of ours (a font can't be read from another app's APK). */
    private fun font(context: Context, which: String, name: String?): FontFamily? = runCatching {
        if (name == null) return null
        val file = File(context.cacheDir, "wuos/$which-$name.ttf")
        if (!file.exists()) {
            file.parentFile?.mkdirs()
            val tmp = File(file.path + ".tmp")
            val input = context.contentResolver.openInputStream(Uri.parse("content://app.wuos.look/font/$which")) ?: return null
            input.use { i -> tmp.outputStream().use { i.copyTo(it) } }
            if (!tmp.renameTo(file)) return null
        }
        // One file for every weight (WuOS's fonts are variable, or Android thickens them).
        FontFamily(listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { Font(file, it) })
    }.getOrNull()
}

/** WuOS's colours (contract v1) as Lumo's roles. Plain Kotlin, tested. */
object WuColors {
    private const val VERSION = 1

    /**
     * WuOS's colours (ARGB ints, by column name) as Lumo's roles; null
     * if a version we don't know or a colour is missing.
     */
    fun of(row: Map<String, Any?>): MemoColors? {
        if (row["version"] != VERSION) return null
        fun c(name: String): Color = Color(row[name] as? Int ?: throw NoSuchElementException(name))
        return runCatching {
            val light = row["light"] == 1
            val accent = c("accent")
            val accent2 = c("accent2")
            val middle = lerp(accent, accent2, 0.5f)
            MemoColors(
                isDark = !light,
                bg = c("bg"), bg2 = c("elev1"), surface = c("surface"), surface2 = c("elev2"), border = c("line"),
                text = c("text"), muted = c("text2"),
                primary = accent, onPrimary = c("onAccent"), accent = accent2, accent2 = middle, danger = c("danger"),
                grad = listOf(accent, middle, accent2),
                glows = if (light) listOf(accent2.copy(alpha = 0.12f), accent.copy(alpha = 0.08f), Color.Transparent)
                else listOf(accent2.copy(alpha = 0.24f), accent.copy(alpha = 0.16f), accent.copy(alpha = 0.14f)),
                // Optional column (added later): a plain background when absent or equal to bg.
                bgEnd = (row["bg2"] as? Int)?.let(::Color)?.takeIf { it != c("bg") },
            )
        }.getOrNull()
    }
}
