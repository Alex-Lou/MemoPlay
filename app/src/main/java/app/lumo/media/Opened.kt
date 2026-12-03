package app.lumo.media

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.media3.common.MediaItem
import app.lumo.player.Playback

/** A file that comes from outside the library: « Ouvrir avec Lumo » or « Ouvrir un fichier ». */
object Opened {
    /** A Media3 item for [uri], with its real name; [type] is the MIME type given with it, if any. */
    fun item(context: Context, uri: Uri, type: String? = null): MediaItem {
        val mime = type ?: runCatching { context.contentResolver.getType(uri) }.getOrNull()
        return Playback.item(uri.toString(), name(context, uri), video = mime?.startsWith("video/") == true)
    }

    /** The name the user knows (« Vacances.mkv »), not the raw link. */
    fun name(context: Context, uri: Uri): String = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Lecture"
}
