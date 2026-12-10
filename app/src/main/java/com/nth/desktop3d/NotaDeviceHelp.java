package com.nth.desktop3d;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;
import android.os.PowerManager;
import android.os.StatFs;
import android.provider.Settings;
import java.util.Locale;

/** Read public Android facts locally and keep short follow-ups attached to their original topic. */
enum NotaDeviceHelp {
    AMOUNT(null),
    STORAGE(Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
    BATTERY(Intent.ACTION_POWER_USAGE_SUMMARY),
    SAVER(Settings.ACTION_BATTERY_SAVER_SETTINGS),
    PERMISSION(Settings.ACTION_APPLICATION_SETTINGS),
    BLUETOOTH(Settings.ACTION_BLUETOOTH_SETTINGS),
    DISPLAY(Settings.ACTION_DISPLAY_SETTINGS),
    NAVIGATION(Settings.ACTION_SETTINGS),
    PHONE(Settings.ACTION_DEVICE_INFO_SETTINGS);

    private final String settingsAction;
    NotaDeviceHelp(String settingsAction) { this.settingsAction = settingsAction; }
    String id() { return "android_" + name().toLowerCase(Locale.ROOT); }
    static NotaDeviceHelp fromFocus(String id) {
        if (id != null && id.startsWith("android_")) {
            for (NotaDeviceHelp topic : values()) if (topic.id().equals(id)) return topic;
        }
        return null;
    }

    static final class Reply {
        final NotaDeviceHelp topic;
        final String text;
        Reply(NotaDeviceHelp topic, String text) { this.topic = topic; this.text = text; }
    }
    private Reply say(String message) { return new Reply(this, message); }

    static Reply answer(Context context, String request, NotaTurnFocus focus) {
        String q = LiveQuestionPolicy.words(request).replaceFirst("^(?:please |can you tell me |could you tell me )", "");
        NotaDeviceHelp previous = focus == null ? null : fromFocus(focus.id);
        if (q.matches("open (?:the |my )?(?:android |system )?navigation(?: mode| bar)? settings"))
            return NAVIGATION.open(context);
        if (NotaNavigation.matches(q) || (previous == NAVIGATION && NotaNavigation.followUp(q)))
            return NAVIGATION.say(NotaNavigation.directions(q, Build.MANUFACTURER, Build.MODEL));
        switch (q) {
            case "open display settings": return DISPLAY.open(context);
            case "open storage settings": return STORAGE.open(context);
            case "open battery settings": return BATTERY.open(context);
            case "open battery saver settings": return SAVER.open(context);
            case "open bluetooth settings": return BLUETOOTH.open(context);
            case "open app permissions settings": return PERMISSION.open(context);
            case "open about phone": return PHONE.open(context);
        }
        if (previous == AMOUNT && q.matches("(?:free )?(?:storage|space)(?: please)?")) return freeSpace(context);
        if (previous == AMOUNT && q.matches("(?:my )?(?:battery|charge)(?: please)?")) return BATTERY.say(battery(context, false));
        boolean readAgain = q.matches("what about now|how much (?:is left|do i have left)(?: now)?|check again");
        if (q.matches("(?:how much|what(?: s| is)) (?:free |available )?(?:storage|space|room)(?: (?:space|do i have|is|is there|do i have left|is free|is available|is left|have i got))?(?: (?:on|in) (?:my|this|the) (?:phone|device))?(?: (?:free|available|left|now))?")
            || (previous == STORAGE && readAgain)) {
            return freeSpace(context);
        }
        if (q.matches("(?:my (?:phone|device) (?:says |is )?)?(?:my )?(?:storage is (?:almost |nearly )?full|running (?:out of|low on) (?:space|storage))"))
            return STORAGE.say("Open Android Settings → Storage to see what is using space. I can check how much space is available right now.");
        if ((previous == STORAGE && q.matches("(?:(?:which|what) app (?:is using|uses|used|takes up) the most(?: space| storage| room)?|what takes up the most (?:room|space))"))
            || q.matches("(?:which|what) app (?:is using|uses|used|takes up) the most (?:space|storage)"))
            return STORAGE.say("I can’t see the per-app storage breakdown here. Open Android Settings → Storage → Apps and compare the sizes.");
        if (previous == STORAGE && q.matches("(?:would|will|does|could) clearing (?:its|the|that app s) cache (?:help|free (?:up )?space)"))
            return STORAGE.say("Clearing cache can free temporary files, though the app may download them again. In its App info, choose Storage & cache → Clear cache. Clear storage also removes the app’s saved data.");
        if (previous == STORAGE && q.matches("(?:can you |please )?clear (?:it|that|the cache)(?: for me)?"))
            return STORAGE.say("I haven’t cleared anything. In the app’s Storage & cache screen, choose Clear cache to remove only temporary files.");
        if (previous == STORAGE && q.matches("would removing (?:a|the) home screen shortcut free (?:that|any) space"))
            return STORAGE.say("Removing a shortcut leaves the app installed and does not reclaim its storage.");

        if (q.matches("(?:what(?: s| is) (?:my |the )?(?:current |own )?battery (?:level|percentage|percent)|what (?:percentage|percent) is my battery at|how much (?:charge|battery)(?: do i have| is left)(?: left)?)(?: (?:right )?now)?")
            || (previous == BATTERY && (readAgain || q.matches("what (?:percent|percentage) is it at(?: now)?"))))
            return BATTERY.say(battery(context, false));
        if (q.equals("am i plugged in and charging") || q.matches("is (?:my phone|my device|my battery|this phone) charging(?: (?:right )?now)?")
            || (previous == BATTERY && q.matches("is it charging(?: (?:right )?now)?")))
            return BATTERY.say(battery(context, true));
        if (q.matches("(?:why (?:did|does) my (?:phone |phone s )?battery (?:drain|drop|die)(?: so (?:fast|quickly))?(?: overnight| last night)?|(?:my )?battery (?:drained|died) (?:overnight|last night)|my battery was (?:almost |nearly )?empty when i woke up(?: why)?|(?:which|what) app (?:used|uses|is using) the most battery)")
            || (previous == BATTERY && q.matches("(?:which|what) app (?:used|uses|is using) the most")))
            return BATTERY.say("I can’t see your per-app battery history. Open Android Settings → Battery → Battery usage, select the period when it dropped, and compare the apps and system entries.");
        if (q.matches("is (?:my )?battery saver (?:turned |switched )?(?:on|off|enabled)(?: (?:right )?now)?"))
            return SAVER.say("Battery Saver is " + (context.getSystemService(PowerManager.class).isPowerSaveMode() ? "on." : "off."));
        if (q.matches("(?:(?:how do i |how can i |can you )?(?:turn on|enable) battery saver)(?: on my (?:pixel|phone))?")
            || (previous == SAVER && q.matches("(?:can you |please )?turn it on")))
            return SAVER.say("In Android Settings → Battery → Battery Saver, switch it on. You can ask me to open those settings.");
        if (q.matches("(?:(?:can|does) (?:my |the )?[a-z0-9 ]{1,45} (?:use|access|have access to)|is [a-z0-9 ]{1,45} allowed to (?:use|access)) (?:the |my )?(?:microphone|camera|location)(?: permission)?"))
            return PERMISSION.say("I can’t see that app’s current grant. Open Android Settings → Apps, select the app, then Permissions to see its access.");
        if (previous == PERMISSION && q.matches("(?:how do i |how can i |where do i |please )?(?:turn (?:that permission|it) off|revoke (?:it|that permission))"))
            return PERMISSION.say("In the app’s Permissions screen, select the permission and choose Don’t allow.");
        if (q.matches("(?:(?:please |can you )?(?:enable|disable) bluetooth|(?:turn|switch) bluetooth (?:on|off)|(?:turn|switch) (?:on|off) bluetooth)"))
            return BLUETOOTH.say("Open Quick Settings and use the Bluetooth tile. You can also ask me to open Bluetooth settings.");
        if ((previous == BLUETOOTH && q.matches("is it (?:on|off)(?: now)?")) || q.matches("is (?:my )?bluetooth (?:on|off)(?: (?:right )?now)?"))
            return BLUETOOTH.say("I can’t confirm the Bluetooth switch from this chat. Check Bluetooth in Quick Settings.");
        if (previous != null && q.matches("did you (?:change|switch|turn on|enable|disable) (?:it|that)"))
            return previous.say("I didn’t change that Android setting. You can review it in Settings.");
        if (q.matches("(?:(?:which|what) (?:android version|version of android) (?:is (?:my|this) (?:phone|device) running|am i (?:on|running)|do i have)|what s my android version)"))
            return PHONE.say("This device is running Android " + Build.VERSION.RELEASE + ". You can check it under Android Settings → About phone → Android version.");
        if (q.matches("(?:what|which) (?:phone |device )?model (?:is this(?: phone| device)?|do i have|am i using)|what (?:phone|device) (?:am i using|do i have)"))
            return PHONE.say("Android reports this device model as " + Build.MODEL + ".");
        if (q.matches("how much (?:do i have left|is left)(?: now)?"))
            return AMOUNT.say("Do you mean remaining battery charge or available storage?");
        if (previous != null && previous.settingsAction != null && q.matches("(?:please )?open (?:it|that|those settings|that screen|that page|those|settings)"))
            return previous.open(context);
        return null;
    }

    private static Reply freeSpace(Context context) {
        StatFs volume = new StatFs(context.getFilesDir().getAbsolutePath());
        double gb = volume.getAvailableBytes() / 1_000_000_000d;
        return STORAGE.say(String.format(Locale.getDefault(), "About %.1f GB is available to apps on internal storage right now. Android Settings → Storage shows the breakdown.", gb));
    }

    private Reply open(Context context) {
        try {
            context.startActivity(new Intent(settingsAction));
            return say(this == NAVIGATION ? "Opened Android Settings. " +
                    NotaNavigation.directions("", Build.MANUFACTURER, Build.MODEL) : "Opened Android Settings.");
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            return say("This device couldn’t open that Settings screen directly. Open Android Settings and use its search.");
        }
    }

    private static String battery(Context context, boolean charging) {
        Intent state = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (state != null) {
            if (charging) {
                switch (state.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)) {
                    case BatteryManager.BATTERY_STATUS_FULL: return "Your battery is fully charged.";
                    case BatteryManager.BATTERY_STATUS_CHARGING: return "Your phone is charging.";
                    case BatteryManager.BATTERY_STATUS_NOT_CHARGING:
                    case BatteryManager.BATTERY_STATUS_DISCHARGING: return "Your phone is not charging.";
                    default: break;
                }
            } else {
                int level = state.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = state.getIntExtra(BatteryManager.EXTRA_SCALE, 0);
                if (level >= 0 && scale > 0 && level <= scale) return "Your battery is at " + Math.round(100f * level / scale) + "%.";
            }
        }
        return "The current battery reading is unavailable. Check Android Settings → Battery.";
    }
}
