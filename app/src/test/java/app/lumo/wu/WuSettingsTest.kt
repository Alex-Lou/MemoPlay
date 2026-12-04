package app.lumo.wu

import app.lumo.state.Leave
import app.lumo.state.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WuSettingsTest {
    @Test fun rowsShowTheCurrentValues() {
        val rows = WuSettings.rows(Settings(onLeave = Leave.SOUND, followWuos = false)).associateBy { it.key }
        assertEquals(Leave.SOUND, rows.getValue("onLeave").value)
        assertEquals("false", rows.getValue("followWuos").value)
        assertEquals("action", rows.getValue(WuSettings.CLEAR_CACHE).kind)
    }

    @Test fun setKeepsOnlyValidValues() {
        val s = Settings()
        assertEquals(Leave.PAUSE, WuSettings.set(s, "onLeave", Leave.PAUSE)?.onLeave)
        assertEquals(false, WuSettings.set(s, "followWuos", "false")?.followWuos)
        assertNull(WuSettings.set(s, "onLeave", "explode"))
        assertNull(WuSettings.set(s, "followWuos", "maybe"))
        assertNull(WuSettings.set(s, "theme", "neo"))
    }
}
