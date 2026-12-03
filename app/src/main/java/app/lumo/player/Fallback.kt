package app.lumo.player

import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Tracks

/**
 * When Media3 can't play something and libVLC should try: a format or a
 * container it doesn't know, or a file whose sound (or picture) it can't
 * decode (an MKV with DTS sound plays silent in Media3). Plain Kotlin, tested.
 */
object Fallback {
    private val UNSUPPORTED = setOf(
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
    )

    /** An error of Media3 that libVLC may well get past (not a network or a missing file). */
    fun needsVlc(errorCode: Int): Boolean = errorCode in UNSUPPORTED

    /** The file has sound or picture, but Media3 can decode none of it. */
    fun missesTracks(tracks: Tracks): Boolean =
        listOf(C.TRACK_TYPE_AUDIO, C.TRACK_TYPE_VIDEO).any { tracks.containsType(it) && !tracks.isTypeSupported(it, false) }

    /** Links Media3 can't open at all (cameras, some live streams): straight to libVLC. */
    private val VLC_SCHEMES = setOf("rtsp", "rtsps", "rtmp", "rtmps", "mms")

    fun vlcOnly(scheme: String?): Boolean = scheme?.lowercase() in VLC_SCHEMES
}
