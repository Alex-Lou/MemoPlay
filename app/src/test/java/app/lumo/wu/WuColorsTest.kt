package app.lumo.wu

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class WuColorsTest {
    private val names = listOf("bg", "elev1", "elev2", "elev3", "surface", "text", "text2", "muted", "accent", "accent2", "onAccent", "danger", "line")
    private fun row(version: Int = 1, light: Int = 0): Map<String, Any?> =
        mapOf("version" to version, "theme" to "NEBULA", "light" to light) + names.mapIndexed { i, n -> n to (0xFF000000.toInt() or i) }

    @Test fun wuosColoursBecomeOurRoles() {
        val c = WuColors.of(row())!!
        assertEquals(true, c.isDark)
        assertEquals(Color(0xFF000000.toInt() or 0), c.bg)
        assertEquals(Color(0xFF000000.toInt() or 8), c.primary) // accent
        assertEquals(Color(0xFF000000.toInt() or 9), c.accent) // accent2
        assertEquals(Color(0xFF000000.toInt() or 6), c.muted) // text2
        assertEquals(3, c.grad.size)
        assertFalse(WuColors.of(row(light = 1))!!.isDark)
    }

    @Test fun anUnknownVersionOrAMissingColourIsIgnored() {
        assertNull(WuColors.of(row(version = 2)))
        assertNull(WuColors.of(row() - "danger"))
    }

    @Test fun theBackgroundGradientIsOptional() {
        assertNull(WuColors.of(row())!!.bgEnd) // an older WuOS: no bg2
        assertNull(WuColors.of(row() + ("bg2" to (0xFF000000.toInt() or 0)))!!.bgEnd) // plain: bg2 = bg
        assertEquals(Color(0xFF123456.toInt()), WuColors.of(row() + ("bg2" to 0xFF123456.toInt()))!!.bgEnd)
    }
}
