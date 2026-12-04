package app.lumo.wu

import app.lumo.state.Leave
import app.lumo.state.Settings

/**
 * Lumo's settings as WuOS shows them on Lumo's page (« Applications » in WuOS),
 * plain data so it can be tested; [WuSettingsProvider] sends them.
 *   kind "choice": [value] is one of [choices] (keys), shown with [labels]
 *   kind "switch": [value] is "true" or "false"
 *   kind "action": a button; [confirm], if any, is asked first
 */
object WuSettings {
    data class Row(
        val key: String,
        val label: String,
        val kind: String,
        val value: String = "",
        val choices: List<String> = emptyList(),
        val labels: List<String> = emptyList(),
        val note: String = "",
        val confirm: String = "",
    )

    const val CLEAR_CACHE = "clearCache"
    const val FORGET_LINKS = "forgetLinks"

    fun rows(s: Settings): List<Row> = listOf(
        Row(
            "onLeave", "En quittant une vidéo", "choice", s.onLeave,
            choices = listOf(Leave.PIP, Leave.SOUND, Leave.PAUSE),
            labels = listOf("Mini-fenêtre", "Son en arrière-plan", "Pause"),
            note = "La musique, elle, continue toujours.",
        ),
        Row("followWuos", "Suivre le thème de WuOS", "switch", s.followWuos.toString()),
        Row(CLEAR_CACHE, "Vider le cache", "action", note = "Images et polices gardées pour aller plus vite ; revient tout seul."),
        Row(
            FORGET_LINKS, "Oublier les liens récents", "action",
            note = "${s.streams.size} lien(s) gardé(s). Vos fichiers ne sont pas touchés.",
            confirm = "Oublier les liens joués récemment dans Lumo ?",
        ),
    )

    /** [s] with [key] set to [value], or null if that is not a setting or not a valid value. */
    fun set(s: Settings, key: String, value: String): Settings? = when (key) {
        "onLeave" -> if (value in Leave.ALL) s.copy(onLeave = value) else null
        "followWuos" -> value.toBooleanStrictOrNull()?.let { s.copy(followWuos = it) }
        else -> null
    }
}
