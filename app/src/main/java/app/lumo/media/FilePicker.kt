package app.lumo.media

import android.content.Context
import android.content.Intent

/**
 * « Ouvrir un fichier »: Fold-Up, our files app, shows the videos and songs to
 * choose from; Android's own picker only if Fold-Up is not on the phone.
 */
object FilePicker {
    const val FOLD_UP = "app.foldup"
    private val TYPES = arrayOf("video/*", "audio/*", "application/ogg", "application/x-mpegurl")

    fun intent(context: Context): Intent {
        val foldUp = Intent(Intent.ACTION_GET_CONTENT).setPackage(FOLD_UP)
            .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES, TYPES)
        if (foldUp.resolveActivity(context.packageManager) != null) return foldUp
        return Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES, TYPES)
    }
}
