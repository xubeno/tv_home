package com.gathin.tvhome;

import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=28)
@androidx.annotation.OptIn(markerClass=androidx.media3.common.util.UnstableApi.class)
public class Media3LivePlaybackTest {
    @Test public void extensionlessHlsCanRetryWithoutReplacingTheStableGatewayUrl() {
        LivePlaylist.Line line = new LivePlaylist.Line("https://example.test/live.php?id=CCTV1", "AptvPlayer-UA", "", "");
        PlaybackException unsupported = new PlaybackException("format", null, PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED);
        assertTrue(Media3LivePlayback.shouldRetryAsHls(line, unsupported));
        androidx.media3.common.MediaItem item = Media3LivePlayback.item(line, true);
        assertEquals(MimeTypes.APPLICATION_M3U8, item.localConfiguration.mimeType);
        assertEquals(line.url, item.localConfiguration.uri.toString());
    }
    @Test public void networkErrorsAndKnownFormatsDoNotCauseHlsRetryLoops() {
        LivePlaylist.Line gateway = new LivePlaylist.Line("https://example.test/play", "", "", "");
        PlaybackException network = new PlaybackException("network", null, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED);
        assertFalse(Media3LivePlayback.shouldRetryAsHls(gateway, network));
        PlaybackException unsupported = new PlaybackException("format", null, PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED);
        assertFalse(Media3LivePlayback.shouldRetryAsHls(new LivePlaylist.Line("https://example.test/a.m3u8", "", "", ""), unsupported));
        assertFalse(Media3LivePlayback.shouldRetryAsHls(new LivePlaylist.Line("https://example.test/play", "", "", "dash"), unsupported));
    }
}
