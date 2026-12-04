package app.lumo.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.ForwardingSeekMap
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.amr.AmrExtractor
import androidx.media3.extractor.mp3.Mp3Extractor
import androidx.media3.extractor.ts.AdtsExtractor
import androidx.media3.extractor.text.SubtitleParser
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap

/**
 * Media3's file readers, with MP3s of the phone told their real length
 * ([Mp3Length]) when their header says less (a mix « 2 min » long instead
 * of 50), and found by time exactly (« index seeking »: the frames are
 * followed, not the header's table). .aac and .amr: length and moving
 * worked out from their bitrate. Everything else as Media3 does.
 */
@OptIn(UnstableApi::class)
class Mp3Lengths(context: Context) : ExtractorsFactory {
    private val app = context.applicationContext
    private val defaults = DefaultExtractorsFactory()
        .setMp3ExtractorFlags(Mp3Extractor.FLAG_ENABLE_INDEX_SEEKING)
        // .aac (ADTS) and .amr files have no table of times: without this, no length and no moving in them.
        .setAdtsExtractorFlags(AdtsExtractor.FLAG_ENABLE_CONSTANT_BITRATE_SEEKING or AdtsExtractor.FLAG_ENABLE_CONSTANT_BITRATE_SEEKING_ALWAYS)
        .setAmrExtractorFlags(AmrExtractor.FLAG_ENABLE_CONSTANT_BITRATE_SEEKING or AmrExtractor.FLAG_ENABLE_CONSTANT_BITRATE_SEEKING_ALWAYS)

    override fun createExtractors(): Array<Extractor> = defaults.createExtractors()

    override fun createExtractors(uri: Uri, responseHeaders: Map<String, List<String>>): Array<Extractor> =
        defaults.createExtractors(uri, responseHeaders).map { if (it is Mp3Extractor) Measured(it, uri) else it }.toTypedArray()

    override fun experimentalSetTextTrackTranscodingEnabled(enabled: Boolean): ExtractorsFactory {
        defaults.experimentalSetTextTrackTranscodingEnabled(enabled); return this
    }

    override fun setSubtitleParserFactory(factory: SubtitleParser.Factory): ExtractorsFactory {
        defaults.setSubtitleParserFactory(factory); return this
    }

    /** Lengths already counted (a file played again: not counted again). */
    private val known = ConcurrentHashMap<String, Long>()

    /** The real length of the file at [uri] (on the phone only), counted on Media3's reading thread. */
    private fun lengthUs(uri: Uri): Long? {
        if (uri.scheme != "content" && uri.scheme != "file") return null
        known[uri.toString()]?.let { return it }
        val us = runCatching {
            app.contentResolver.openFileDescriptor(uri, "r")?.use { fd ->
                FileInputStream(fd.fileDescriptor).channel.use { ch ->
                    Mp3Length.measureUs({ at, into, count -> ch.read(ByteBuffer.wrap(into, 0, count), at) }, ch.size())
                }
            }
        }.getOrNull() ?: return null
        known[uri.toString()] = us
        return us
    }

    /** Media3's MP3 reader, whose length is put right when its header says less. */
    private inner class Measured(private val mp3: Mp3Extractor, private val uri: Uri) : Extractor by mp3 {
        override fun init(output: ExtractorOutput) = mp3.init(object : ExtractorOutput {
            override fun track(id: Int, type: Int) = output.track(id, type)
            override fun endTracks() = output.endTracks()
            override fun seekMap(seekMap: SeekMap) = output.seekMap(fixed(seekMap))
        })

        private fun fixed(map: SeekMap): SeekMap {
            val real = lengthUs(uri) ?: return map
            val said = map.durationUs
            // More than 2 s missing: the header is wrong (a few ms differ anyway, the encoder's silence).
            if (said != C.TIME_UNSET && real <= said + 2_000_000) return map
            return object : ForwardingSeekMap(map) {
                override fun getDurationUs() = real
            }
        }
    }
}
