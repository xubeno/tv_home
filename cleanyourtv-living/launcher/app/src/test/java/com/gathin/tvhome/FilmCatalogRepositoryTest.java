package com.gathin.tvhome;

import android.graphics.Bitmap;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
public class FilmCatalogRepositoryTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();
    private File dir;
    private byte[] old, jpeg;
    @Before public void cache() throws Exception {
        dir = folder.getRoot(); old = FilmCatalogTest.sample().toString().getBytes(StandardCharsets.UTF_8);
        Files.write(new File(dir, FilmCatalog.FILE).toPath(), old);
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        Bitmap.createBitmap(4, 6, Bitmap.Config.RGB_565).compress(Bitmap.CompressFormat.JPEG, 80, buffer);
        jpeg = buffer.toByteArray();
    }
    private byte[] response(String url) throws Exception {
        if (url.contains(".doubanio.com")) return jpeg;
        if (url.contains("/photos?")) return "{\"photos\":[]}".getBytes(StandardCharsets.UTF_8);
        if (url.contains("search_subjects")) {
            String id = url.contains("type=movie") ? "111" : "222";
            return new JSONObject().put("subjects", new JSONArray().put(new JSONObject().put("id", id)
                    .put("cover", "https://img1.doubanio.com/" + id + ".jpg"))).toString().getBytes(StandardCharsets.UTF_8);
        }
        return new JSONObject().put("title", "Updated title " + url.substring(url.lastIndexOf('/') + 1))
                .put("intro", "New description").put("genres", new JSONArray().put("剧情"))
                .put("rating", new JSONObject().put("value", 8.1)).toString().getBytes(StandardCharsets.UTF_8);
    }
    @Test public void oldCacheRemainsReadableWhileNewRequestIsPendingThenCommits() throws Exception {
        CountDownLatch started = new CountDownLatch(1), release = new CountDownLatch(1);
        java.util.concurrent.ExecutorService worker = Executors.newSingleThreadExecutor();
        java.util.concurrent.Future<?> job = worker.submit(() -> {
            try { FilmCatalogRepository.refresh(dir, (url, limit, deadline) -> {
                started.countDown(); if (!release.await(5, TimeUnit.SECONDS)) throw new IOException("Test timed out");
                return response(url);
            }); } catch (Exception e) { throw new RuntimeException(e); }
        });
        try {
            assertTrue(started.await(5, TimeUnit.SECONDS));
            assertArrayEquals(old, Files.readAllBytes(new File(dir, FilmCatalog.FILE).toPath()));
            release.countDown(); job.get(10, TimeUnit.SECONDS);
            JSONObject next = new JSONObject(new String(Files.readAllBytes(new File(dir, FilmCatalog.FILE).toPath()), StandardCharsets.UTF_8));
            assertEquals(2, FilmCatalog.parse(next).size());
            assertEquals("Updated title 111", next.getJSONArray("items").getJSONObject(0).getString("title"));
            assertEquals("tv", next.getJSONArray("items").getJSONObject(1).getString("kind"));
            assertTrue(new File(dir, "recommendations/111-poster.jpg").isFile());
        } finally { release.countDown(); worker.shutdownNow(); }
    }
    @Test public void networkFailureNeverReplacesLastGoodCatalogue() throws Exception {
        try { FilmCatalogRepository.refresh(dir, (url, limit, deadline) -> { throw new IOException("Offline"); }); fail(); }
        catch (IOException expected) { }
        assertArrayEquals(old, Files.readAllBytes(new File(dir, FilmCatalog.FILE).toPath()));
    }
    @Test public void missingRequiredPosterPreservesOldCacheAndLaterRetryRecovers() throws Exception {
        try {
            FilmCatalogRepository.refresh(dir, (url, limit, deadline) -> url.contains(".doubanio.com") ? new byte[]{1,2,3} : response(url));
            fail();
        } catch (Exception expected) { }
        assertArrayEquals(old, Files.readAllBytes(new File(dir, FilmCatalog.FILE).toPath()));
        FilmCatalogRepository.refresh(dir, (url, limit, deadline) -> response(url));
        assertEquals(2, FilmCatalog.parse(new JSONObject(new String(Files.readAllBytes(new File(dir, FilmCatalog.FILE).toPath()), StandardCharsets.UTF_8))).size());
    }
    @Test public void emptyOrPartialListsDoNotEraseEitherShelf() throws Exception {
        try {
            FilmCatalogRepository.refresh(dir, (url, limit, deadline) -> url.contains("type=tv")
                    ? "{\"subjects\":[]}".getBytes(StandardCharsets.UTF_8) : response(url));
            fail();
        } catch (IOException expected) { }
        assertArrayEquals(old, Files.readAllBytes(new File(dir, FilmCatalog.FILE).toPath()));
    }
    @Test public void validArtworkIsReusedAndUnusedOldArtworkIsPrunedAfterSuccess() throws Exception {
        File images = new File(dir, "recommendations"); assertTrue(images.mkdir());
        Files.write(new File(images, "999-poster.jpg").toPath(), jpeg);
        FilmCatalogRepository.refresh(dir, (url, limit, deadline) -> response(url));
        assertFalse(new File(images, "999-poster.jpg").exists());
        AtomicBoolean downloaded = new AtomicBoolean();
        FilmCatalogRepository.refresh(dir, (url, limit, deadline) -> {
            if (url.endsWith(".jpg")) { downloaded.set(true); throw new IOException("Poster should be reused"); }
            return response(url);
        });
        assertFalse(downloaded.get());
    }
    @Test public void recentAttemptBlocksRefreshUntilOneHourBoundary() {
        long savedAttempt = 1_000_000;
        assertTrue(FilmCatalogRepository.refreshDue(savedAttempt, 0));
        assertFalse(FilmCatalogRepository.refreshDue(savedAttempt + 60_000, savedAttempt));
        assertFalse(FilmCatalogRepository.refreshDue(savedAttempt + 3_599_999, savedAttempt));
        assertTrue(FilmCatalogRepository.refreshDue(savedAttempt + 3_600_000, savedAttempt));
        assertFalse(FilmCatalogRepository.refreshDue(savedAttempt - 1, savedAttempt));
    }
    @Test public void artworkHostsAndInjectedIdsAreRejected() throws Exception {
        assertTrue(FilmCatalogRepository.artworkUrl("https://img1.doubanio.com/view/photo/test.jpg"));
        assertFalse(FilmCatalogRepository.artworkUrl("http://img1.doubanio.com/a.jpg"));
        assertFalse(FilmCatalogRepository.artworkUrl("https://doubanio.com.evil.example/a.jpg"));
        assertFalse(FilmCatalogRepository.artworkUrl("https://user@img1.doubanio.com/a.jpg"));
        try {
            FilmCatalogRepository.refresh(dir, (url, limit, deadline) -> "{\"subjects\":[{\"id\":\"../config\"}]}".getBytes(StandardCharsets.UTF_8)); fail();
        } catch (IOException expected) { }
        assertArrayEquals(old, Files.readAllBytes(new File(dir, FilmCatalog.FILE).toPath()));
    }
}
