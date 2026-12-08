package com.nth.desktop3d;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

/** Local launcher activity, keyed by component, profile and installation. */
enum DrawerSuggestions {
    RECENT("drawer_recent", "Recently used apps", "Apps you last opened from Nth Desktop 3D."),
    NEW("drawer_new", "Newly installed apps", "Apps ordered by their original installation date."),
    FREQUENT("drawer_frequent", "Most frequently used apps", "Apps you open most often from Nth Desktop 3D.");

    final String setting, title, description;

    DrawerSuggestions(String setting, String title, String description) {
        this.setting = setting;
        this.title = title;
        this.description = description;
    }

    private static String historyKey(AppCatalog.Entry app) {
        return app.key + ":" + app.installed;
    }

    static void record(SharedPreferences history, AppCatalog.Entry app) {
        String key = historyKey(app);
        history.edit().putLong("last:" + key, System.currentTimeMillis())
                .putLong("count:" + key, history.getLong("count:" + key, 0) + 1).apply();
    }

    List<AppCatalog.Entry> top(List<AppCatalog.Entry> catalog, Map<String,?> history) {
        List<AppCatalog.Entry> apps = new ArrayList<>();
        Map<AppCatalog.Entry,Long> scores = new HashMap<>();
        for (AppCatalog.Entry app : catalog) {
            if (app.key.startsWith("builtin:")) continue;
            Object value = this == NEW ? Long.valueOf(app.installed)
                    : history.get((this == RECENT ? "last:" : "count:") + historyKey(app));
            long score = value instanceof Long ? (Long)value : 0;
            if (score > 0) {
                scores.put(app, score);
                apps.add(app);
            }
        }
        // The catalog is already alphabetical, so tied scores have a stable order.
        apps.sort(Comparator.comparingLong((AppCatalog.Entry app) -> scores.get(app)).reversed());
        return apps.subList(0, Math.min(4, apps.size()));
    }
}
