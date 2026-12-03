package app.lumo.state

import android.content.Context
import app.lumo.media.Streams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Settings(
    val theme: String = "neo",
    /** Follow WuOS's theme and fonts when WuOS is there (else [theme]). */
    val followWuos: Boolean = true,
    /** The links played lately, newest first. */
    val streams: List<String> = emptyList(),
)

/** The few things remembered between launches, in SharedPreferences. */
object Prefs {
    private const val FILE = "lumo"
    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()
    private lateinit var appContext: Context

    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        val p = appContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        _settings.value = Settings(
            theme = p.getString("theme", "neo") ?: "neo",
            followWuos = p.getBoolean("followWuos", true),
            streams = p.getString("streams", "").orEmpty().split('\n').filter { it.isNotBlank() },
        )
    }

    fun update(change: (Settings) -> Settings) {
        val s = change(_settings.value)
        _settings.value = s
        appContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString("theme", s.theme)
            .putBoolean("followWuos", s.followWuos)
            .putString("streams", s.streams.joinToString("\n"))
            .apply()
    }

    fun rememberStream(url: String) = update { it.copy(streams = Streams.remember(it.streams, url)) }
}
