package com.gathin.tvhome;

import android.content.Context;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=28)
public class LiveTvSourcesTest {
    private Context context;
    private static final String RAW = "央视,#genre#\nCCTV-1,https://example.test/one.m3u8#https://example.test/two.m3u8";
    @Before public void reset() { context = RuntimeEnvironment.getApplication(); context.getSharedPreferences(LiveTvSources.PREFS, 0).edit().clear().commit(); }
    @Test public void localSourceFavoritesAndLastChannelSurviveNewRepository() throws Exception {
        LiveTvSources repo = new LiveTvSources(context, url -> { throw new AssertionError("Local list must not fetch"); });
        LiveTvSources.Source source = repo.save(null, "本地", "", RAW);
        LivePlaylist.Channel channel = repo.load(source, true).playlist.channels.get(0);
        repo.remember(source, channel); repo.rememberLine(source, channel, 1); repo.favorite(source, channel);
        LiveTvSources fresh = new LiveTvSources(context);
        assertEquals(source.id, fresh.selected().id); assertEquals(channel.key, fresh.lastChannel(source));
        assertEquals(1, fresh.lastLine(source, channel)); assertTrue(fresh.favorites(source).contains(channel.key));
    }
    @Test public void invalidRemoteRefreshRetainsLastGoodChannels() throws Exception {
        AtomicReference<String> response = new AtomicReference<>(RAW);
        LiveTvSources repo = new LiveTvSources(context, url -> response.get());
        LiveTvSources.Source source = repo.save(null, "订阅", "https://example.test/list", "");
        assertFalse(repo.load(source, true).stale);
        response.set("<html>server error</html>");
        assertTrue(repo.load(source, true).stale); assertEquals(RAW, repo.read(source));
    }
    @Test public void editedUrlCannotReuseOtherServersCache() throws Exception {
        LiveTvSources repo = new LiveTvSources(context, url -> RAW);
        LiveTvSources.Source source = repo.save(null, "订阅", "https://example.test/old", ""); repo.load(source, true);
        source = repo.save(source, "新订阅", "https://example.test/new", "");
        try { repo.read(source); fail("Changed URL must invalidate cache"); } catch (java.io.IOException expected) { }
        repo.delete(source); assertTrue(repo.list().isEmpty()); assertNull(repo.selected());
    }
    @Test public void malformedSourceCannotEscapePrivateCacheDirectory() {
        context.getSharedPreferences(LiveTvSources.PREFS, 0).edit().putString("sources", "[{\"id\":\"../../outside\",\"name\":\"bad\"}]").commit();
        assertTrue(new LiveTvSources(context).list().isEmpty());
        assertFalse(LiveTvSources.playlistUrl("file:///etc/passwd"));
        assertFalse(LiveTvSources.playlistUrl("https://user:password@example.test/list"));
    }
    @Test public void oversizedResponseIsRejectedBeforeItCanReplaceCache() throws Exception {
        byte[] oversized = new byte[LivePlaylist.MAX_BYTES + 1];
        try { LiveTvSources.bounded(new java.io.ByteArrayInputStream(oversized)); fail(); } catch (java.io.IOException expected) { }
    }
    @Test public void aptvImportWrapperBecomesTheOriginalSubscription() throws Exception {
        LiveTvSources repo = new LiveTvSources(context, url -> RAW);
        String raw = "https://raw.githubusercontent.com/example/channels/main/list.m3u";
        LiveTvSources.Source source = repo.save(null, "APTV", "https://add.aptv.app/https://gh.aptv.app/" + raw, "");
        assertEquals(raw, source.url); assertEquals(1, repo.load(source, true).playlist.channels.size());
    }
    @Test public void fileImportPreservesAptvHeadersAndExplicitHlsType() throws Exception {
        LiveTvSources repo = new LiveTvSources(context, url -> { throw new AssertionError("Imported source must work without a subscription fetch"); });
        repo.importFiles();
        java.io.File file = new java.io.File(context.getExternalFilesDir(null), "live-tv-imports/sample.m3u");
        String raw = "#EXTM3U\n#EXT-X-APP APTV\n#EXTINF:-1 http-user-agent=\"AptvPlayer-UA\" group-title=\"CCTV\",CCTV1\n#KODIPROP:inputstream.adaptive.manifest_type=hls\nhttps://example.test/live.php?id=CCTV1";
        try (java.io.FileOutputStream output = new java.io.FileOutputStream(file)) { output.write(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8)); }
        LiveTvSources.Source source = repo.importFile(file);
        LivePlaylist.Channel channel = repo.load(source, false).playlist.channels.get(0);
        assertEquals("AptvPlayer-UA", channel.lines.get(0).userAgent); assertEquals("hls", channel.lines.get(0).type);
        assertEquals("CCTV", channel.group); assertTrue(source.url.isEmpty());
    }
    @Test public void importRejectsFilesOutsideTheImportFolder() throws Exception {
        LiveTvSources repo = new LiveTvSources(context);
        java.io.File outside = new java.io.File(context.getFilesDir(), "outside-list.txt");
        try (java.io.FileOutputStream output = new java.io.FileOutputStream(outside)) { output.write(RAW.getBytes(java.nio.charset.StandardCharsets.UTF_8)); }
        try { repo.importFile(outside); fail("Cannot import another private file"); } catch (java.io.IOException expected) { }
    }
}
