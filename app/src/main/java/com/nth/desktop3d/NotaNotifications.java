package com.nth.desktop3d;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.os.Process;
import android.provider.Settings;

/** Resolve only the app the user named in the current conversation. */
final class NotaNotifications {
    private NotaNotifications() {}

    static String name(String reply) {
        return reply.trim().replaceFirst("(?i)^(?:it['’]s |it is |the app is )", "").replaceFirst("[.!]+$", "").trim();
    }

    static boolean isName(String reply, AppCatalog catalog) {
        String name = name(reply);
        if (name.isEmpty() || name.length() > 100) return false;
        for (AppCatalog.Entry entry : catalog.entries) {
            if (entry.component != null && entry.label.equalsIgnoreCase(name)) return true;
        }
        String words = LiveQuestionPolicy.words(name);
        return !reply.contains("?") && words.split(" ").length <= 5
            && !words.matches("^(?:what|why|how|where|when|who|is|are|do|does|did|can|could|please|make|set|open|turn|show|hide|undo|put|write|tell|help|explain|my|i|yes|no|not sure)\\b.*")
            && name.matches("[\\p{L}\\p{N}][\\p{L}\\p{N} .'’+&:()_-]*");
    }

    static String open(Context context, AppCatalog catalog, String reply) {
        String name = name(reply);
        String target = null;
        for (AppCatalog.Entry entry : catalog.entries) {
            if (entry.component == null || !entry.label.equalsIgnoreCase(name)) continue;
            String pkg = entry.component.getPackageName();
            if (!Process.myUserHandle().equals(entry.user) || (target != null && !target.equals(pkg))) {
                target = null;
                break;
            }
            target = pkg;
        }
        if (target != null) {
            try {
                context.startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, target));
                return "Opened notification settings for " + name + ".";
            } catch (ActivityNotFoundException | SecurityException unavailable) {
                // The device may only provide an app list.
            }
        }
        try {
            context.startActivity(new Intent(Settings.ACTION_APPLICATION_SETTINGS));
            return "Opened Android’s app list. Choose " + name + ", then Notifications.";
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            return "Open Android Settings → Apps, choose " + name + ", then Notifications.";
        }
    }
}
