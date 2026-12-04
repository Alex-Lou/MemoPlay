package app.lumo.wu

import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.util.Log
import kotlin.concurrent.thread

/**
 * Sends this app's events to WuOS's journal (Dash → Journal), on the phone
 * only. Only to the real WuOS (its package, signed with our key); without it,
 * nothing happens. Never a secret, a file's or a message's content.
 */
object WuJournal {
    private const val AUTHORITY = "app.wuos.journal"
    private const val WUOS = "app.wuos"

    fun info(context: Context, text: String) = log(context, "INFO", text)
    fun warn(context: Context, text: String) = log(context, "WARN", text)
    fun error(context: Context, text: String) = log(context, "ERROR", text)

    /** Off the main thread. */
    private fun log(context: Context, level: String, text: String) {
        val app = context.applicationContext
        thread(name = "wu-journal") { send(app, level, text) }
    }

    /** A crash is written to the journal (at once), then Android does as before. */
    fun catchCrashes(app: Application) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            send(app, "ERROR", "Plantage (${t.name}) : " + Log.getStackTraceString(e).take(1500))
            previous?.uncaughtException(t, e)
        }
    }

    private fun send(context: Context, level: String, text: String) {
        runCatching {
            val pm = context.packageManager
            val provider = pm.resolveContentProvider(AUTHORITY, 0) ?: return
            if (provider.packageName != WUOS || pm.checkSignatures(context.packageName, WUOS) != PackageManager.SIGNATURE_MATCH) return
            context.contentResolver.call(Uri.parse("content://$AUTHORITY"), "log", null, Bundle().apply {
                putString("level", level)
                putString("text", text)
            })
        }
    }
}
