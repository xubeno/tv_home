package com.gathin.tvhome;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Local-only ordering: removing an app never destroys its saved favourite position. */
final class TvStyleModel {
    private TvStyleModel() {}

    static List<String> ordered(List<String> saved, List<String> available) {
        List<String> result = new ArrayList<>();
        Set<String> installed = new HashSet<>(available);
        Set<String> seen = new HashSet<>();
        for (String key : saved) if (installed.contains(key) && seen.add(key)) result.add(key);
        for (String key : available) if (seen.add(key)) result.add(key);
        return result;
    }

    static List<String> move(List<String> order, String key, int direction) {
        List<String> next = new ArrayList<>(order);
        int from = next.indexOf(key), to = from + direction;
        if (from >= 0 && to >= 0 && to < next.size()) {
            next.remove(from);
            next.add(to, key);
        }
        return next;
    }

    static boolean matches(String label, String pkg, String query) {
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        return label.toLowerCase(Locale.ROOT).contains(needle)
                || pkg.toLowerCase(Locale.ROOT).contains(needle);
    }
}
