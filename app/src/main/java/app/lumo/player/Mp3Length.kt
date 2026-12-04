package app.lumo.player

/**
 * The real length of an MP3, counted frame by frame (each frame says how
 * long it is). Needed because a mix made by joining files often keeps, at
 * its start, the header of its first track: « 2 min » for a 50-min mix,
 * which Media3 believes. Plain Kotlin, tested (Mp3LengthTest).
 */
object Mp3Length {
    /** Reads [count] bytes of the file from [at] into [into]; how many were read (0 or less: the end). */
    fun interface Source {
        fun read(at: Long, into: ByteArray, count: Int): Int
    }

    /** One frame: its size in bytes and its sound, in samples at [rate] per second. */
    data class Frame(val bytes: Int, val samples: Int, val rate: Int)

    private val BITRATES_V1 = arrayOf(
        intArrayOf(32, 64, 96, 128, 160, 192, 224, 256, 288, 320, 352, 384, 416, 448), // layer I
        intArrayOf(32, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 384), // layer II
        intArrayOf(32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320), // layer III
    )
    private val BITRATES_V2 = arrayOf(
        intArrayOf(32, 48, 56, 64, 80, 96, 112, 128, 144, 160, 176, 192, 224, 256),
        intArrayOf(8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160),
        intArrayOf(8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160),
    )
    private val RATES = intArrayOf(44100, 48000, 32000)

    /** The frame whose header starts with bytes [b0] [b1] [b2], or null if it is not one. */
    fun frame(b0: Int, b1: Int, b2: Int): Frame? {
        if (b0 != 0xFF || (b1 and 0xE0) != 0xE0) return null
        val version = (b1 shr 3) and 3 // 3: MPEG 1, 2: MPEG 2, 0: MPEG 2.5
        val layer = (b1 shr 1) and 3 // 3: I, 2: II, 1: III
        val bitrateIndex = (b2 shr 4) and 0xF
        val rateIndex = (b2 shr 2) and 3
        if (version == 1 || layer == 0 || bitrateIndex == 0 || bitrateIndex == 15 || rateIndex == 3) return null
        val padding = (b2 shr 1) and 1
        val v1 = version == 3
        val l = 3 - layer // 0: I, 1: II, 2: III
        val bitrate = (if (v1) BITRATES_V1 else BITRATES_V2)[l][bitrateIndex - 1] * 1000
        val rate = RATES[rateIndex] / when (version) { 3 -> 1; 2 -> 2; else -> 4 }
        return when (l) {
            0 -> Frame((12 * bitrate / rate + padding) * 4, 384, rate)
            1 -> Frame(144 * bitrate / rate + padding, 1152, rate)
            else -> if (v1) Frame(144 * bitrate / rate + padding, 1152, rate) else Frame(72 * bitrate / rate + padding, 576, rate)
        }
    }

    /**
     * The length, in microseconds, of the MP3 of [size] bytes read from
     * [src]: its frames added up, tags (ID3, also in the middle of a mix)
     * skipped, garbage between frames passed over. Null if it has (almost) no frame.
     */
    fun measureUs(src: Source, size: Long): Long? {
        val h = ByteArray(10)
        var pos = 0L
        var us = 0.0
        var frames = 0
        while (pos + 4 <= size) {
            if (src.read(pos, h, 10) < 4) break
            val tagged = tagSize(h, size - pos)
            if (tagged > 0) { pos += tagged; continue }
            val f = frame(h[0].u, h[1].u, h[2].u)
            if (f != null && f.bytes > 4) {
                us += f.samples * 1_000_000.0 / f.rate
                frames++
                pos += f.bytes
                continue
            }
            pos = resync(src, pos + 1, size) ?: break
        }
        return if (frames >= 10) us.toLong() else null
    }

    /** An ID3 tag at this place (its whole size), or 0. */
    private fun tagSize(h: ByteArray, left: Long): Long = when {
        h[0] == 'I'.code.toByte() && h[1] == 'D'.code.toByte() && h[2] == '3'.code.toByte() -> {
            val body = (h[6].u and 0x7F shl 21) or (h[7].u and 0x7F shl 14) or (h[8].u and 0x7F shl 7) or (h[9].u and 0x7F)
            10L + body + if (h[5].u and 0x10 != 0) 10 else 0
        }
        // ID3 v1, 128 bytes (at the end of each joined track).
        h[0] == 'T'.code.toByte() && h[1] == 'A'.code.toByte() && h[2] == 'G'.code.toByte() && left >= 128 -> 128L
        else -> 0L
    }

    /** The next place from [from] where a frame starts and another follows it (or a tag, or the end). */
    private fun resync(src: Source, from: Long, size: Long): Long? {
        val chunk = ByteArray(64 * 1024)
        val next = ByteArray(10)
        var at = from
        while (at + 4 <= size) {
            val n = src.read(at, chunk, chunk.size)
            if (n < 4) return null
            for (i in 0 until n - 3) {
                val f = frame(chunk[i].u, chunk[i + 1].u, chunk[i + 2].u) ?: continue
                val after = at + i + f.bytes
                if (after + 4 > size) return at + i
                if (src.read(after, next, 10) < 4) return at + i
                if (frame(next[0].u, next[1].u, next[2].u) != null || tagSize(next, size - after) > 0) return at + i
            }
            at += n - 3
        }
        return null
    }

    private val Byte.u get() = toInt() and 0xFF
}
