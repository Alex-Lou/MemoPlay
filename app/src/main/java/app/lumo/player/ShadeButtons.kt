package app.lumo.player

import androidx.media3.common.Player

/**
 * Android's media controls (notification, quick settings, lock screen):
 * « précédent » only when there is an item before, « suivant » only when
 * there is one after. Otherwise Android shows a button that does nothing
 * useful (« Accéder à l'élément précédent » on the first song).
 */
object ShadeButtons {
    /** The player commands to take away from Android's controls. */
    fun hidden(hasPrevious: Boolean, hasNext: Boolean): List<Int> = buildList {
        if (!hasPrevious) addAll(listOf(Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM))
        if (!hasNext) addAll(listOf(Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM))
    }

    /** The custom session command behind « Fermer ». */
    const val CLOSE_ACTION = "app.lumo.player.CLOSE"

    const val BACK = "Reculer de 10 secondes"
    const val FORWARD = "Avancer de 10 secondes"
    const val CLOSE = "Fermer"

    /** The notification's custom buttons, in order: « Fermer » is always there. */
    fun labels(): List<String> = listOf(BACK, FORWARD, CLOSE)
}
