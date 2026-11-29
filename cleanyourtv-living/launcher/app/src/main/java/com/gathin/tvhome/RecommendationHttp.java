package com.gathin.tvhome;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/** Bounded first-party HTTPS requests. No login cookies, account tokens or device identity. */
final class RecommendationHttp {
    interface Fetcher { byte[] request(String url, String body, int limit, long deadline) throws Exception; }
    private static final Set<String> APIS = new java.util.HashSet<>(java.util.Arrays.asList("pbaccess.video.qq.com", "tv6.aiseet.atianqi.com",
            "www.youku.com", "api.bilibili.com", "pianku.api.mgtv.com", "node.video.qq.com", "pcweb.api.mgtv.com"));
    private static final String[] IMAGE_DOMAINS = {"qpic.cn", "gtimg.cn", "gtimg.com", "alicdn.com", "ykimg.com", "hdslb.com", "hitv.com"};
    private RecommendationHttp() { }
    static boolean artworkUrl(String address) {
        try {
            URL url = new URL(address);
            if (!secure(url)) return false;
            for (String domain : IMAGE_DOMAINS) if (url.getHost().equals(domain) || url.getHost().endsWith("." + domain)) return true;
        } catch (Exception ignored) { }
        return false;
    }
    private static boolean secure(URL url) {
        return url.getProtocol().equals("https") && url.getUserInfo() == null && (url.getPort() == -1 || url.getPort() == 443);
    }
    static byte[] request(String address, String body, int limit, long deadline) throws Exception {
        URL url = new URL(address);
        boolean artwork = artworkUrl(address);
        for (int redirect = 0; redirect < 4; redirect++) {
            if (!secure(url) || !(artwork ? artworkUrl(url.toString()) : APIS.contains(url.getHost()))) throw new IOException("Unsupported host");
            if (Thread.currentThread().isInterrupted()) throw new IOException("Cancelled");
            long remaining = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
            if (remaining <= 0) throw new IOException("Deadline exceeded");
            HttpURLConnection connection = (HttpURLConnection)url.openConnection();
            connection.setConnectTimeout((int)Math.min(5000, remaining));
            connection.setReadTimeout((int)Math.min(6000, remaining));
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36");
            String host = url.getHost();
            connection.setRequestProperty("Referer", host.contains("bilibili") || host.endsWith("hdslb.com") ? "https://www.bilibili.com/"
                    : host.contains("mgtv") || host.endsWith("hitv.com") ? "https://www.mgtv.com/"
                    : host.contains("youku") || host.endsWith("alicdn.com") || host.endsWith("ykimg.com") ? "https://www.youku.com/" : "https://v.qq.com/");
            try {
                if (body != null) {
                    connection.setRequestMethod("POST"); connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type", "application/json");
                    connection.setRequestProperty("Origin", "https://v.qq.com");
                    byte[] bytes = body.getBytes(StandardCharsets.UTF_8); connection.setFixedLengthStreamingMode(bytes.length);
                    try (java.io.OutputStream output = connection.getOutputStream()) { output.write(bytes); }
                }
                int status = connection.getResponseCode();
                if (status >= 300 && status <= 399) {
                    if (body != null) throw new IOException("POST redirected");
                    String location = connection.getHeaderField("Location");
                    if (location == null) throw new IOException("Missing location");
                    url = new URL(url, location); continue;
                }
                if (status != 200) throw new IOException("HTTP " + status);
                if (connection.getContentLengthLong() > limit) throw new IOException("Response too large");
                try (InputStream input = connection.getInputStream(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                    byte[] buffer = new byte[8192]; int count;
                    while ((count = input.read(buffer)) != -1) {
                        if (Thread.currentThread().isInterrupted() || System.nanoTime() >= deadline) throw new IOException("Deadline exceeded");
                        if (output.size() + count > limit) throw new IOException("Response too large");
                        output.write(buffer, 0, count);
                    }
                    return output.toByteArray();
                }
            } finally { connection.disconnect(); }
        }
        throw new IOException("Redirect limit exceeded");
    }
}
