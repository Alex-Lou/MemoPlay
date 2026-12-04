package app.lumo

import android.app.Application
import app.lumo.wu.WuJournal
import app.lumo.state.Prefs
import app.lumo.wu.WuLook

class LumoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        WuJournal.catchCrashes(this)
        Prefs.init(this)
        WuLook.start(this)
    }
}
