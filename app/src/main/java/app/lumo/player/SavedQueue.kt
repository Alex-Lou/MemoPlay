package app.lumo.player

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** One item of the saved queue: enough to build its Media3 item again ([Playback.item]). */
@Serializable
data class SavedItem(val uri: String, val title: String, val subtitle: String? = null, val video: Boolean = false)

/**
 * What was playing (the queue, the item, where in it), kept when playback
 * pauses or stops, so a Play that reaches an empty player (after Android
 * closed Lumo) starts again where the user was. Plain Kotlin: tested on the JVM.
 */
@Serializable
data class SavedQueue(val items: List<SavedItem>, val index: Int, val positionMs: Long) {
    companion object {
        /** A big folder is kept around the current item only (the saved text stays small). */
        const val MAX = 300

        private val json = Json { ignoreUnknownKeys = true }

        /** The queue to save: at most [MAX] items around [index]; null when there is nothing. */
        fun of(items: List<SavedItem>, index: Int, positionMs: Long): SavedQueue? {
            if (items.isEmpty()) return null
            val at = index.coerceIn(0, items.size - 1)
            val start = (at - MAX / 2).coerceIn(0, (items.size - MAX).coerceAtLeast(0))
            val kept = items.subList(start, minOf(items.size, start + MAX))
            return SavedQueue(kept, at - start, positionMs.coerceAtLeast(0))
        }

        fun encode(q: SavedQueue): String = json.encodeToString(q)

        /**
         * The saved text read back, cleaned: items without a link dropped, the
         * index kept on the same item and inside the list, no negative
         * position. Null when it is empty or unreadable (an older or broken save).
         */
        fun decode(text: String?): SavedQueue? {
            if (text.isNullOrBlank()) return null
            val q = runCatching { json.decodeFromString<SavedQueue>(text) }.getOrNull() ?: return null
            val items = q.items.filter { it.uri.isNotBlank() }
            if (items.isEmpty()) return null
            // The current item missing or without a link: start at the beginning, from 0.
            if (q.items.getOrNull(q.index)?.uri.isNullOrBlank()) return SavedQueue(items, 0, 0)
            val index = q.items.take(q.index).count { it.uri.isNotBlank() }
            return SavedQueue(items, index, q.positionMs.coerceAtLeast(0))
        }

        /**
         * Only the items that can still be read ([readable], e.g. a file shared
         * by another app loses its permission when Lumo closes). The current
         * item gone: the next readable one plays, from its start.
         */
        fun keepReadable(q: SavedQueue, readable: (SavedItem) -> Boolean): SavedQueue? {
            val ok = q.items.map(readable)
            val items = q.items.filterIndexed { i, _ -> ok[i] }
            if (items.isEmpty()) return null
            if (ok[q.index]) return SavedQueue(items, ok.take(q.index).count { it }, q.positionMs)
            val next = ok.take(q.index).count { it }.coerceAtMost(items.size - 1)
            return SavedQueue(items, next, 0)
        }
    }
}
