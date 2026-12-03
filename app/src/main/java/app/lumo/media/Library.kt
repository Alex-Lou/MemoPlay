package app.lumo.media

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.text.Collator
import java.util.Locale

/** A video or a song of the phone. */
data class Media(
    val uri: String,
    val title: String,
    /** The folder it is in (its name only: « Camera », « Download »…). */
    val folder: String,
    val durationMs: Long,
    val video: Boolean,
)

/** A folder and what it holds, sorted by name. */
data class Folder(val name: String, val items: List<Media>)

/** The phone's videos and music, by folder. The grouping is plain Kotlin (tested); the reading is at the bottom. */
object Library {
    private val collator: Collator = Collator.getInstance(Locale.FRENCH).apply { strength = Collator.PRIMARY }

    /** Folders by name (accents and case don't matter), each with its items by title. */
    fun folders(items: List<Media>): List<Folder> =
        items.groupBy { it.folder }
            .map { (name, list) -> Folder(name, list.sortedWith { a, b -> collator.compare(a.title, b.title) }) }
            .sortedWith { a, b -> collator.compare(a.name, b.name) }

    /** « 4:05 », « 1:02:09 ». */
    fun duration(ms: Long): String {
        if (ms <= 0) return ""
        val s = ms / 1000
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
    }

    /** The videos ([video]) or the songs of the phone; empty without permission. */
    fun read(context: Context, video: Boolean): List<Media> = runCatching {
        val collection: Uri = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val folderColumn = if (Build.VERSION.SDK_INT >= 29) MediaStore.MediaColumns.RELATIVE_PATH else MediaStore.MediaColumns.DATA
        val columns = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.TITLE, folderColumn, MediaStore.MediaColumns.DURATION)
        val selection = if (video) null else "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val out = mutableListOf<Media>()
        context.contentResolver.query(collection, columns, selection, null, null)?.use { c ->
            val id = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val name = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val title = c.getColumnIndexOrThrow(MediaStore.MediaColumns.TITLE)
            val folder = c.getColumnIndexOrThrow(folderColumn)
            val dur = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DURATION)
            while (c.moveToNext()) {
                val uri = ContentUris.withAppendedId(collection, c.getLong(id)).toString()
                val shown = (if (video) c.getString(name) else c.getString(title)) ?: c.getString(name) ?: "?"
                out += Media(uri, shown, folderOf(c.getString(folder)), c.getLong(dur), video)
            }
        }
        out
    }.getOrDefault(emptyList())

    /** « Movies/Séries/ » or « /storage/emulated/0/Movies/Séries/a.mkv » → « Séries ». */
    fun folderOf(path: String?): String {
        val p = path.orEmpty().trimEnd('/')
        val dir = if (p.substringAfterLast('/').contains('.') && p.startsWith("/")) p.substringBeforeLast('/') else p
        return dir.substringAfterLast('/').ifBlank { "Téléphone" }
    }
}
