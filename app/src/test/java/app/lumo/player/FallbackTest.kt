package app.lumo.player

import androidx.media3.common.PlaybackException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FallbackTest {
    @Test fun formatsGoToVlcNotNetworkTrouble() {
        assertTrue(Fallback.needsVlc(PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED))
        assertTrue(Fallback.needsVlc(PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED))
        assertFalse(Fallback.needsVlc(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED))
        assertFalse(Fallback.needsVlc(PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND))
    }

    @Test fun cameraAndLiveLinksGoStraightToVlc() {
        assertTrue(Fallback.vlcOnly("rtsp"))
        assertTrue(Fallback.vlcOnly("RTMP"))
        assertFalse(Fallback.vlcOnly("https"))
        assertFalse(Fallback.vlcOnly("content"))
        assertFalse(Fallback.vlcOnly(null))
    }
}
