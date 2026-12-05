package app.lumo.update

import app.lumo.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** "Is there a newer APK?" — the app's only network call (as in Kit-nNote and MemoClock). */
object UpdateCheck {
    private const val REPO = "Alex-Lou/MemoPlay"
    const val APK_URL = "https://github.com/$REPO/releases/latest/download/Lumo.apk"
    private const val LATEST_API = "https://api.github.com/repos/$REPO/releases/latest"

    fun buildOfTag(tag: String?): Int? = tag?.let { Regex("-build\\.(\\d+)$").find(it)?.groupValues?.get(1)?.toIntOrNull() }

    /** The newest build online, or null: no answer (no network, GitHub down…). */
    suspend fun latestBuild(): Int? = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL(LATEST_API).openConnection() as HttpURLConnection
            c.connectTimeout = 8000; c.readTimeout = 8000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            try {
                if (c.responseCode != 200) null
                else buildOfTag(JSONObject(c.inputStream.bufferedReader().readText()).optString("tag_name"))
            } finally {
                c.disconnect()
            }
        }.getOrNull()
    }

    /** Any failure, or a local build: no. */
    suspend fun isUpdateAvailable(): Boolean =
        BuildConfig.BUILD_NUMBER > 1 && (latestBuild() ?: 0) > BuildConfig.BUILD_NUMBER
}
