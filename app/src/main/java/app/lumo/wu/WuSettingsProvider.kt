package app.lumo.wu

import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import app.lumo.state.Prefs

/**
 * Lumo's settings for WuOS's « Applications » page, and for WuOS only: the caller must
 * be app.wuos signed with the same key as Lumo (else SecurityException).
 *   call("list")                        → "version" (1), "rows" (one Bundle per [WuSettings.Row])
 *   call("set", key, extras "value")    → "ok"
 *   call("run", key)                    → "ok"
 */
class WuSettingsProvider : ContentProvider() {
    override fun onCreate() = true

    private fun check() {
        val context = context!!
        val pm = context.packageManager
        val callers = pm.getPackagesForUid(Binder.getCallingUid())?.toList().orEmpty()
        val ok = callers == listOf(WUOS) && pm.checkSignatures(context.packageName, WUOS) == PackageManager.SIGNATURE_MATCH
        if (!ok) throw SecurityException("Not allowed")
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        check()
        val context = context!!
        Prefs.init(context)
        return when (method) {
            "list" -> Bundle().apply {
                putInt("version", 1)
                putParcelableArrayList("rows", ArrayList(WuSettings.rows(Prefs.settings.value).map { it.bundle() }))
            }
            "set" -> {
                val next = WuSettings.set(Prefs.settings.value, arg.orEmpty(), extras?.getString("value").orEmpty())
                if (next != null) Prefs.update { next }
                Bundle().apply { putBoolean("ok", next != null) }
            }
            "run" -> {
                val ok = when (arg) {
                    WuSettings.CLEAR_CACHE -> { context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }; true }
                    WuSettings.FORGET_LINKS -> { Prefs.update { it.copy(streams = emptyList()) }; true }
                    else -> false
                }
                Bundle().apply { putBoolean("ok", ok) }
            }
            else -> null
        }
    }

    private fun WuSettings.Row.bundle() = Bundle().apply {
        putString("key", key); putString("label", label); putString("kind", kind); putString("value", value)
        putStringArray("choices", choices.toTypedArray()); putStringArray("labels", labels.toTypedArray())
        putString("note", note); putString("confirm", confirm)
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0

    private companion object { const val WUOS = "app.wuos" }
}
