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
    /** Leaving Lumo during a video: [Leave.PIP] (mini window), [Leave.SOUND] or [Leave.PAUSE]. */
    val onLeave: String = Leave.PIP,
    /** The music player's background: [Backdrop.COVER], [Backdrop.SCENE], [Backdrop.SOUND] or [Backdrop.THEME]. */
    val backdrop: String = Backdrop.THEME,
    /** Its scene, when [backdrop] is [Backdrop.SCENE]: [Backdrop.JELLY] or [Backdrop.VORTEX]. */
    val scene: String = Backdrop.JELLY,
    /** How strong its lights are, 0.2 to 1. */
    val intensity: Float = 0.7f,
    /** How fast it moves, 0.3 to 2. */
    val speed: Float = 1f,
    /** The veil over it (so the title reads), 0 to 0.7. */
    val veil: Float = 0.25f,
    /** The cover: [Cover.DISC], [Cover.SQUARE], [Cover.VINYL] or [Cover.NONE]. */
    val cover: String = Cover.DISC,
    /** The player's buttons in the theme's colours (false) or the cover's (true). */
    val coverButtons: Boolean = false,
    /** Android's media notification shows the cover (false) or a still of the player's background (true). */
    val shadeBackdrop: Boolean = false,
)

/** The music player's backgrounds, and their scenes. */
object Backdrop {
    const val COVER = "cover"
    const val SCENE = "scene"
    const val SOUND = "sound"
    const val THEME = "theme"
    val ALL = listOf(COVER, SCENE, SOUND, THEME)
    const val JELLY = "jelly"
    const val VORTEX = "vortex"
    val SCENES = listOf(JELLY, VORTEX)
}

/** The cover's shapes in the music player. */
object Cover {
    const val DISC = "disc"
    const val SQUARE = "square"
    const val VINYL = "vinyl"
    const val NONE = "none"
    val ALL = listOf(DISC, SQUARE, VINYL, NONE)
}

object Leave {
    const val PIP = "pip"
    const val SOUND = "sound"
    const val PAUSE = "pause"
    val ALL = listOf(PIP, SOUND, PAUSE)
}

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
            onLeave = p.getString("onLeave", Leave.PIP).takeIf { it in Leave.ALL } ?: Leave.PIP,
            backdrop = p.getString("backdrop", null).takeIf { it in Backdrop.ALL } ?: Backdrop.THEME,
            scene = p.getString("scene", null).takeIf { it in Backdrop.SCENES } ?: Backdrop.JELLY,
            intensity = p.getFloat("intensity", 0.7f).coerceIn(0.2f, 1f),
            speed = p.getFloat("speed", 1f).coerceIn(0.3f, 2f),
            veil = p.getFloat("veil", 0.25f).coerceIn(0f, 0.7f),
            cover = p.getString("cover", null).takeIf { it in Cover.ALL } ?: Cover.DISC,
            coverButtons = p.getBoolean("coverButtons", false),
            shadeBackdrop = p.getBoolean("shadeBackdrop", false),
        )
    }

    fun update(change: (Settings) -> Settings) {
        val s = change(_settings.value)
        _settings.value = s
        appContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString("theme", s.theme)
            .putBoolean("followWuos", s.followWuos)
            .putString("streams", s.streams.joinToString("\n"))
            .putString("onLeave", s.onLeave)
            .putString("backdrop", s.backdrop).putString("scene", s.scene)
            .putFloat("intensity", s.intensity).putFloat("speed", s.speed).putFloat("veil", s.veil)
            .putString("cover", s.cover).putBoolean("coverButtons", s.coverButtons).putBoolean("shadeBackdrop", s.shadeBackdrop)
            .apply()
    }

    fun rememberStream(url: String) = update { it.copy(streams = Streams.remember(it.streams, url)) }

    /** The last queue, as text ([app.lumo.player.SavedQueue]): kept apart from the settings, it changes often. */
    var queue: String?
        get() = appContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("queue", null)
        set(value) = appContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString("queue", value).apply()
}
