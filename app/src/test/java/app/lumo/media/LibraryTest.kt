package app.lumo.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryTest {
    private fun m(title: String, folder: String) = Media("content://$folder/$title", title, folder, 1000, true)

    @Test fun foldersAreSortedAsPeopleRead() {
        val f = Library.folders(listOf(m("b", "Été"), m("a", "camera"), m("Zoé", "Été"), m("élan", "Été"), m("c", "Download")))
        assertEquals(listOf("camera", "Download", "Été"), f.map { it.name })
        assertEquals(listOf("b", "élan", "Zoé"), f.last().items.map { it.title })
    }

    @Test fun durations() {
        assertEquals("", Library.duration(0))
        assertEquals("0:05", Library.duration(5_400))
        assertEquals("4:05", Library.duration(245_000))
        assertEquals("1:02:09", Library.duration(3_729_000))
    }

    @Test fun folderNames() {
        assertEquals("Séries", Library.folderOf("Movies/Séries/"))
        assertEquals("Camera", Library.folderOf("/storage/emulated/0/DCIM/Camera/a.mp4"))
        assertEquals("Téléphone", Library.folderOf(null))
    }
}
