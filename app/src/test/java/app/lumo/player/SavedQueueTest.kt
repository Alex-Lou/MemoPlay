package app.lumo.player

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SavedQueueTest {
    private fun song(n: Int) = SavedItem("content://media/external/audio/media/$n", "Chanson $n", "Musique")

    @Test fun savedThenReadBackIsTheSame() {
        val q = SavedQueue.of(listOf(song(1), song(2), SavedItem("https://radio.example/live", "Radio", video = false)), 1, 42_000)!!
        assertEquals(q, SavedQueue.decode(SavedQueue.encode(q)))
        assertEquals(1, q.index)
        assertEquals(42_000, q.positionMs)
    }

    @Test fun nothingToSaveOrRead() {
        assertNull(SavedQueue.of(emptyList(), 0, 0))
        assertNull(SavedQueue.decode(null))
        assertNull(SavedQueue.decode(""))
        assertNull(SavedQueue.decode("pas du json"))
        assertNull(SavedQueue.decode("""{"items":[],"index":0,"positionMs":0}"""))
    }

    @Test fun aBigFolderKeepsTheItemsAroundTheCurrentOne() {
        val all = (0 until 1000).map(::song)
        val q = SavedQueue.of(all, 700, 5)!!
        assertEquals(SavedQueue.MAX, q.items.size)
        assertEquals(song(700), q.items[q.index])
        val first = SavedQueue.of(all, 3, 5)!!
        assertEquals(song(3), first.items[first.index])
        val last = SavedQueue.of(all, 999, 5)!!
        assertEquals(song(999), last.items[last.index])
    }

    @Test fun readingBackRepairsABrokenSave() {
        // Index out of the list, negative position: from the start.
        val outside = SavedQueue.decode(SavedQueue.encode(SavedQueue(listOf(song(1), song(2)), 7, -3)))!!
        assertEquals(0, outside.index)
        assertEquals(0, outside.positionMs)
        // Items without a link are dropped; the current item stays the same one.
        val holes = SavedQueue.decode(SavedQueue.encode(SavedQueue(listOf(SavedItem("", "?"), song(1), song(2)), 2, 9_000)))!!
        assertEquals(listOf(song(1), song(2)), holes.items)
        assertEquals(song(2), holes.items[holes.index])
        assertEquals(9_000, holes.positionMs)
        // Negative position on a good item: 0.
        assertEquals(0, SavedQueue.decode(SavedQueue.encode(SavedQueue(listOf(song(1)), 0, -50)))!!.positionMs)
    }

    @Test fun unreadableFilesAreLeftOut() {
        val q = SavedQueue(listOf(song(1), song(2), song(3), song(4)), 2, 12_000)
        // The current one still readable: same song, same place.
        val some = SavedQueue.keepReadable(q) { it != song(1) }!!
        assertEquals(listOf(song(2), song(3), song(4)), some.items)
        assertEquals(song(3), some.items[some.index])
        assertEquals(12_000, some.positionMs)
        // The current one gone: the next readable one, from its start.
        val next = SavedQueue.keepReadable(q) { it != song(3) }!!
        assertEquals(song(4), next.items[next.index])
        assertEquals(0, next.positionMs)
        // The current and all after gone: the last readable one.
        val before = SavedQueue.keepReadable(q) { it == song(1) }!!
        assertEquals(song(1), before.items[before.index])
        assertNull(SavedQueue.keepReadable(q) { false })
    }
}

class ShadeButtonsTest {
    private val prev = listOf(Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
    private val next = listOf(Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)

    @Test fun onlyTheUsefulButtons() {
        assertEquals(emptyList<Int>(), ShadeButtons.hidden(hasPrevious = true, hasNext = true))
        assertEquals(prev, ShadeButtons.hidden(hasPrevious = false, hasNext = true))
        assertEquals(next, ShadeButtons.hidden(hasPrevious = true, hasNext = false))
        // One song alone: neither.
        assertEquals(prev + next, ShadeButtons.hidden(hasPrevious = false, hasNext = false))
    }

    @Test fun closeIsAlwaysTheLastButton() {
        assertEquals("Fermer", ShadeButtons.labels().last())
    }
}
