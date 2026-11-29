package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.*;

public class LivePlaylistTest {
    @Test public void m3uKeepsQuotedCommasGroupsHeadersAndMultipleLines() {
        LivePlaylist p = LivePlaylist.parse("\ufeff#EXTM3U\r\n#EXTINF:-1 group-title=\"央视,高清;新闻\" http-user-agent=\"TV/1\",CCTV-1\r\nhttps://example.test/one.m3u8\n"
                + "#EXTINF:-1 group-title=\"央视,高清\",CCTV-1\n#EXTVLCOPT:http-referrer=https://example.test/\nhttps://example.test/two.m3u8\n");
        assertEquals(2, p.channels.size());
        assertEquals("央视,高清", p.channels.get(0).group);
        assertEquals(2, p.channels.get(0).lines.size());
        assertEquals("TV/1", p.channels.get(0).lines.get(0).userAgent);
        assertEquals("https://example.test/", p.channels.get(0).lines.get(1).referer);
    }
    @Test public void txtMergesChannelsAndDeduplicatesLines() {
        LivePlaylist p = LivePlaylist.parse("央视,#genre#\nCCTV-1,https://example.test/a#https://example.test/b\nCCTV-1,https://example.test/a\n地方台，#genre#\n测试台，https://example.test/c");
        assertEquals(2, p.channels.size()); assertEquals(2, p.channels.get(0).lines.size());
        assertEquals("地方台", p.channels.get(1).group);
    }
    @Test public void parsesStreamHeadersWithoutLeakingIntoUrl() {
        LivePlaylist.Line line = LivePlaylist.parse("频道,https://example.test/a|User-Agent=TV%2F2&Referer=https%3A%2F%2Fexample.test%2F").channels.get(0).lines.get(0);
        assertEquals("https://example.test/a", line.url); assertEquals("TV/2", line.userAgent);
        assertEquals("https://example.test/", line.referer);
    }
    @Test public void channelMetadataDoesNotCarryOverToNextEntry() {
        LivePlaylist p = LivePlaylist.parse("#EXTM3U\n#EXTINF:-1 http-user-agent=\"first\",A\n#KODIPROP:inputstream.adaptive.manifest_type=hls\nhttps://example.test/a\n#EXTINF:-1,B\nhttps://example.test/b");
        assertEquals("hls", p.channels.get(0).lines.get(0).type);
        assertEquals("", p.channels.get(1).lines.get(0).type);
        assertEquals("", p.channels.get(1).lines.get(0).userAgent);
    }
    @Test(expected=IllegalArgumentException.class) public void htmlErrorPageCannotReplaceChannelCache() { LivePlaylist.parse("<html>Gateway error</html>"); }
    @Test(expected=IllegalArgumentException.class) public void rejectsUnsupportedWebviewOnlySource() { LivePlaylist.parse("网页,webview://https://example.test/"); }
    @Test public void stripsUnsafeHeadersAndRejectsFilePlayback() {
        LivePlaylist p = LivePlaylist.parse("A,https://example.test/a|User-Agent=bad%0D%0AInjected%3A1\nB,file:///etc/passwd");
        assertEquals(1, p.channels.size()); assertEquals("", p.channels.get(0).lines.get(0).userAgent);
        assertFalse(LivePlaylist.streamUrl("javascript:alert(1)")); assertTrue(LivePlaylist.streamUrl("rtsp://example.test/live"));
    }
}
