package app.lumo.media

/** Links typed or pasted in « En ligne ». Plain Kotlin, tested. */
object Streams {
    private const val KEPT = 12

    /** The link to play from what was pasted (spaces trimmed, « www… » made https), or null if it is not a web link. */
    fun normalize(text: String): String? {
        val t = text.trim()
        if (t.isEmpty() || t.any { it.isWhitespace() }) return null
        val url = if (t.startsWith("www.", ignoreCase = true)) "https://$t" else t
        val scheme = url.substringBefore("://", "").lowercase()
        if (scheme !in setOf("http", "https", "rtsp", "rtmp")) return null
        return url.takeIf { it.substringAfter("://").substringBefore('/').contains('.') || it.contains("://localhost") }
    }

    /** [list] with [url] first, once, and at most a dozen. */
    fun remember(list: List<String>, url: String): List<String> = (listOf(url) + list.filter { it != url }).take(KEPT)

    /** A short name for a link: its last path part, else its host. */
    fun title(url: String): String {
        val path = url.substringAfter("://").substringBefore('?').substringBefore('#')
        val last = path.substringAfterLast('/', "")
        return java.net.URLDecoder.decode(last.ifBlank { path.substringBefore('/') }, "UTF-8")
    }
}
