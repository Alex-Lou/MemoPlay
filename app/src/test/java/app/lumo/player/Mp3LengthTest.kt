package app.lumo.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream

class Mp3LengthTest {
    // MPEG 1 layer III, 128 kb/s, 44 100 Hz: 417 bytes, 1152 samples (26.1 ms) each.
    private fun frames(n: Int, out: ByteArrayOutputStream) = repeat(n) {
        val f = ByteArray(417)
        f[0] = 0xFF.toByte(); f[1] = 0xFB.toByte(); f[2] = 0x90.toByte(); f[3] = 0x00
        out.write(f)
    }

    private fun id3(body: Int, out: ByteArrayOutputStream) {
        out.write(byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 3, 0, 0,
            (body shr 21 and 0x7F).toByte(), (body shr 14 and 0x7F).toByte(), (body shr 7 and 0x7F).toByte(), (body and 0x7F).toByte()))
        // A cover picture full of 0xFF: never taken for frames.
        out.write(ByteArray(body) { 0xFF.toByte() })
    }

    private fun length(bytes: ByteArray): Long? = Mp3Length.measureUs({ at, into, count ->
        if (at >= bytes.size) -1 else { val n = minOf(count, bytes.size - at.toInt()); System.arraycopy(bytes, at.toInt(), into, 0, n); n }
    }, bytes.size.toLong())

    private val perFrameUs = 1152 * 1_000_000.0 / 44100

    @Test fun readsTheFrameHeaders() {
        assertEquals(Mp3Length.Frame(417, 1152, 44100), Mp3Length.frame(0xFF, 0xFB, 0x90))
        assertEquals(Mp3Length.Frame(418, 1152, 44100), Mp3Length.frame(0xFF, 0xFB, 0x92)) // padded
        assertEquals(Mp3Length.Frame(1045, 1152, 44100), Mp3Length.frame(0xFF, 0xFB, 0xE2)) // 320 kb/s, padded
        assertEquals(576, Mp3Length.frame(0xFF, 0xF3, 0x90)!!.samples) // MPEG 2
        assertNull(Mp3Length.frame(0xFF, 0xFB, 0xF0)) // bad bitrate
        assertNull(Mp3Length.frame(0x49, 0x44, 0x33))
    }

    @Test fun aMixOfJoinedTracksIsCountedWhole() {
        val out = ByteArrayOutputStream()
        id3(3000, out)
        frames(4000, out)
        out.write("TAG".toByteArray()); out.write(ByteArray(125)) // end of the 1st track
        id3(70_000, out) // the 2nd track's tag, with its cover
        frames(6000, out)
        out.write(ByteArray(37) { 7 }) // garbage between tracks
        frames(5000, out)
        val us = length(out.toByteArray())
        assertNotNull(us)
        assertEquals(15000 * perFrameUs, us!!.toDouble(), perFrameUs)
    }

    @Test fun notAnMp3() {
        assertNull(length(ByteArray(50_000) { (it % 251).toByte() }))
    }
}
