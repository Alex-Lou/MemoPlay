package app.lumo.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import app.lumo.media.Media
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The small pictures of the lists, kept in memory so that scrolling back
 * does not decode them again. Bounded: an eighth of the app's memory at
 * most, the oldest go first.
 */
object Thumbs {
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8 / 1024).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }

    /** From the cache, else from Android (10+). Off the main thread. */
    suspend fun load(context: Context, uri: String): Bitmap? {
        cache.get(uri)?.let { return it }
        if (Build.VERSION.SDK_INT < 29) return null
        return withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.loadThumbnail(Uri.parse(uri), Size(320, 180), null) }.getOrNull()
        }?.also { cache.put(uri, it) }
    }

    /** Already decoded, if so (no blink when a row comes back on screen). */
    fun cached(uri: String): Bitmap? = cache.get(uri)
}

/** A small picture of the video or of the album; null meanwhile, or if there is none. */
@Composable
fun rememberThumb(m: Media): Bitmap? {
    val context = LocalContext.current
    val thumb = produceState(Thumbs.cached(m.uri), m.uri) {
        if (value == null) value = Thumbs.load(context.applicationContext, m.uri)
    }
    return thumb.value
}
