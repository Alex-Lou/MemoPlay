package app.lumo.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min
import kotlin.math.sqrt

/**
 * How loud the music is right now, 0 to 1, for « Bouge avec le son ». Read
 * from the sound Media3 plays (a copy of it, on its own thread): no
 * microphone, no permission. libVLC's sound does not pass here: the
 * background then only breathes.
 */
@OptIn(UnstableApi::class)
object Loudness : TeeAudioProcessor.AudioBufferSink {
    /** Smoothed, read by the background each frame. */
    @Volatile var level = 0f
        private set

    @Volatile private var encoding = C.ENCODING_PCM_16BIT

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        this.encoding = encoding
        level = 0f
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        val b = buffer.order(ByteOrder.nativeOrder())
        var sum = 0.0
        var n = 0
        // One sample in eight is plenty for a level, and keeps the sound's thread light.
        when (encoding) {
            C.ENCODING_PCM_16BIT -> {
                var i = b.position()
                while (i + 2 <= b.limit()) { val v = b.getShort(i) / 32768.0; sum += v * v; n++; i += 16 }
            }
            C.ENCODING_PCM_FLOAT -> {
                var i = b.position()
                while (i + 4 <= b.limit()) { val v = b.getFloat(i).toDouble(); sum += v * v; n++; i += 32 }
            }
            else -> return
        }
        if (n == 0) return
        val now = min(1f, sqrt(sum / n).toFloat() * 3.2f)
        // Quick to rise, slower to fall: the beat shows, the background doesn't flicker.
        level = if (now > level) level + (now - level) * 0.6f else level + (now - level) * 0.15f
    }
}
