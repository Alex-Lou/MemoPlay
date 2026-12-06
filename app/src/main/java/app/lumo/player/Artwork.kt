package app.lumo.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import androidx.annotation.OptIn
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import app.lumo.state.Prefs
import app.lumo.ui.shadeStill
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import java.io.IOException
import java.util.concurrent.Executors

/**
 * The picture of the notification, the lock screen and the headphones'
 * screens: a frame of the video, or the song's album cover. Media3 only
 * knows how to load images from the web; the phone's own videos and songs
 * get their picture from Android here, off the main thread.
 */
@OptIn(UnstableApi::class)
class Artwork(context: Context) : BitmapLoader {
    private val app = context.applicationContext
    private val worker = MoreExecutors.listeningDecorator(Executors.newSingleThreadExecutor())
    private val web = DataSourceBitmapLoader(app)

    override fun supportsMimeType(mimeType: String): Boolean = web.supportsMimeType(mimeType)

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> = web.decodeBitmap(data)

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> =
        if (uri.scheme == "content") worker.submit<Bitmap> { shade(uri) ?: throw IOException("Pas d'image pour ce fichier") }
        else web.loadBitmap(uri)

    /** A song's picture: its cover; without one (or when the settings say so), the player's background, still. A video keeps its frame. */
    private fun shade(uri: Uri): Bitmap? {
        val pic = picture(uri)
        val s = Prefs.settings.value
        if (app.contentResolver.getType(uri)?.startsWith("video/") == true) return pic
        if (pic != null && !s.shadeBackdrop) return pic
        return runCatching { shadeStill(s, pic) }.getOrDefault(pic)
    }

    private fun picture(uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= 29) runCatching { return app.contentResolver.loadThumbnail(uri, Size(512, 512), null) }
        // Older Android, or no thumbnail: the album cover inside the file, else a frame of the video.
        return runCatching {
            MediaMetadataRetriever().run {
                try {
                    setDataSource(app, uri)
                    embeddedPicture?.let { BitmapFactory.decodeByteArray(it, 0, it.size) } ?: getFrameAtTime(1_000_000)
                } finally { release() }
            }
        }.getOrNull()
    }

    fun release() = worker.shutdown()
}
