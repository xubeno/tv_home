package com.gathin.tvhome;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Java adaptation of 天光云影's M3uIptvParser, TxtIptvParser and channel grouping.
 * Copyright (c) 2020-PRESENT yaoxieyoulei. MIT; see licenses/MYTV-ANDROID.txt.
 * Source: yaoxieyoulei/mytv-android @ 00893f81017efca8b1c1da6a842b5e4d432597f5.
 */
final class LivePlaylist {
    static final int MAX_BYTES = 2 * 1024 * 1024, MAX_CHANNELS = 5000, MAX_LINES = 16;
    private static final Pattern ATTR = Pattern.compile("([\\w-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')");
    final List<Channel> channels;

    static final class Line {
        final String url, userAgent, referer, type;
        Line(String url, String userAgent, String referer, String type) {
            this.url = url; this.userAgent = header(userAgent); this.referer = header(referer); this.type = type;
        }
        private static String header(String value) {
            return value == null || value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0 ? "" : value.trim();
        }
        String key() { return url + "\n" + userAgent + "\n" + referer + "\n" + type; }
    }
    static final class Channel {
        final String name, group, key;
        final List<Line> lines;
        Channel(String name, String group, List<Line> lines) {
            this.name = name; this.group = group; this.key = group + "\n" + name;
            this.lines = Collections.unmodifiableList(new ArrayList<>(lines));
        }
    }
    private LivePlaylist(List<Channel> channels) { this.channels = Collections.unmodifiableList(channels); }

    static LivePlaylist parse(String input) {
        if (input == null || input.length() > MAX_BYTES) throw new IllegalArgumentException("Playlist size");
        String raw = input.replace("\ufeff", "").trim();
        if (raw.isEmpty() || raw.startsWith("<")) throw new IllegalArgumentException("Not a playlist");
        Map<String, Builder> grouped = new LinkedHashMap<>();
        boolean m3u = raw.startsWith("#EXTM3U");
        String name = "", group = "", agent = "", referer = "", type = "";
        for (String value : raw.split("\\r?\\n|\\r")) {
            String line = value.trim();
            if (line.isEmpty()) continue;
            if (m3u) {
                if (line.startsWith("#EXTINF:")) {
                    int comma = comma(line);
                    name = comma < 0 ? "" : line.substring(comma + 1).trim();
                    Map<String, String> attrs = attributes(comma < 0 ? line : line.substring(0, comma));
                    group = attrs.getOrDefault("group-title", "");
                    agent = attrs.getOrDefault("http-user-agent", "");
                    referer = attrs.getOrDefault("http-referrer", attrs.getOrDefault("http-referer", ""));
                    type = "";
                } else if (line.startsWith("#EXTGRP:")) group = line.substring(8).trim();
                else if (line.startsWith("#KODIPROP:inputstream.adaptive.manifest_type=")) type = line.substring(line.indexOf('=') + 1).trim();
                else if (line.startsWith("#EXTVLCOPT:http-user-agent=")) agent = line.substring(line.indexOf('=') + 1);
                else if (line.startsWith("#EXTVLCOPT:http-referrer=") || line.startsWith("#EXTVLCOPT:http-referer=")) referer = line.substring(line.indexOf('=') + 1);
                else if (!line.startsWith("#") && !line.startsWith("//") && !name.isEmpty()) {
                    for (String category : group.split(";", -1)) add(grouped, name, category, line, agent, referer, type);
                }
            } else {
                if (line.startsWith("#") || line.startsWith("//")) continue;
                int comma = line.indexOf(',');
                if (comma < 0) comma = line.indexOf('，');
                if (comma < 1) continue;
                String label = line.substring(0, comma).trim(), streams = line.substring(comma + 1).trim();
                if (streams.equalsIgnoreCase("#genre#")) group = label;
                else for (String stream : streams.split("#")) add(grouped, label, group, stream, "", "", "");
            }
        }
        List<Channel> channels = new ArrayList<>();
        for (Builder b : grouped.values()) channels.add(new Channel(b.name, b.group, b.lines));
        if (channels.isEmpty()) throw new IllegalArgumentException("No supported channels");
        return new LivePlaylist(channels);
    }

    private static int comma(String value) {
        char quote = 0;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (quote != 0) { if (c == quote) quote = 0; }
            else if (c == '\'' || c == '"') quote = c;
            else if (c == ',') return i;
        }
        return -1;
    }
    private static Map<String, String> attributes(String line) {
        Map<String, String> values = new LinkedHashMap<>();
        Matcher match = ATTR.matcher(line);
        while (match.find()) values.put(match.group(1).toLowerCase(Locale.ROOT), match.group(2) == null ? match.group(3) : match.group(2));
        return values;
    }
    private static void add(Map<String, Builder> groups, String name, String group, String address, String agent, String referer, String type) {
        String url = address.trim();
        // TVBox line labels are metadata, not part of the URL.
        int label = url.indexOf('$'); if (label >= 0) url = url.substring(0, label);
        int pipe = url.indexOf('|');
        if (pipe >= 0) {
            String options = url.substring(pipe + 1); url = url.substring(0, pipe);
            for (String option : options.split("&")) {
                int equals = option.indexOf('='); if (equals < 0) continue;
                try {
                    String key = option.substring(0, equals), v = URLDecoder.decode(option.substring(equals + 1), StandardCharsets.UTF_8.name());
                    if (key.equalsIgnoreCase("User-Agent")) agent = v;
                    if (key.equalsIgnoreCase("Referer")) referer = v;
                } catch (java.io.UnsupportedEncodingException | IllegalArgumentException ignored) { /* Invalid option only. */ }
            }
        }
        if (!streamUrl(url) || name.isEmpty() || name.length() > 160 || group.length() > 160) return;
        String key = group.trim() + "\n" + name;
        Builder b = groups.get(key);
        if (b == null) {
            if (groups.size() >= MAX_CHANNELS) throw new IllegalArgumentException("Too many channels");
            b = new Builder(name, group.trim()); groups.put(key, b);
        }
        Line candidate = new Line(url, agent, referer, type);
        for (Line existing : b.lines) if (existing.key().equals(candidate.key())) return;
        if (b.lines.size() < MAX_LINES) b.lines.add(candidate);
    }
    static boolean streamUrl(String value) {
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            return (scheme.equals("http") || scheme.equals("https") || scheme.equals("rtsp") || scheme.equals("udp"))
                    && uri.getRawAuthority() != null && !uri.getRawAuthority().isEmpty();
        } catch (Exception invalid) { return false; }
    }
    private static final class Builder {
        final String name, group;
        final List<Line> lines = new ArrayList<>();
        Builder(String name, String group) { this.name = name; this.group = group; }
    }
}
