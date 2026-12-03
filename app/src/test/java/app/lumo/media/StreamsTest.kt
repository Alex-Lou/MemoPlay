package app.lumo.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StreamsTest {
    @Test fun onlyWebLinksPlay() {
        assertEquals("https://radio.example.fr/live.mp3", Streams.normalize("  https://radio.example.fr/live.mp3 "))
        assertEquals("https://www.example.com/v.m3u8", Streams.normalize("www.example.com/v.m3u8"))
        assertNull(Streams.normalize("bonjour"))
        assertNull(Streams.normalize("ftp://example.com/a"))
        assertNull(Streams.normalize("https://exa mple.com"))
        assertNull(Streams.normalize("https://nodot/"))
    }

    @Test fun recentLinksStayFewAndUnique() {
        val list = (1..12).map { "https://e.fr/$it" }
        val after = Streams.remember(list, "https://e.fr/5")
        assertEquals("https://e.fr/5", after.first())
        assertEquals(12, after.size)
        assertEquals(12, Streams.remember(list, "https://e.fr/new").size)
    }

    @Test fun shortNames() {
        assertEquals("live.mp3", Streams.title("https://radio.example.fr/stream/live.mp3?x=1"))
        assertEquals("radio.example.fr", Streams.title("https://radio.example.fr/"))
        assertEquals("Été 2024.mp4", Streams.title("https://e.fr/%C3%89t%C3%A9%202024.mp4"))
    }
}
