package com.nth.desktop3d;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;
import android.os.PowerManager;
import android.os.StatFs;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Sample Android independently immediately after a chat reply. */
final class DeviceAnswerOracle {
    static String expected(Context context, String key) {
        switch (key) {
            case "DEVICE_SPACE":
                StatFs volume = new StatFs(context.getFilesDir().getAbsolutePath());
                return Long.toString((long)volume.getAvailableBlocksLong() * volume.getBlockSizeLong());
            case "DEVICE_MODEL": return Build.MODEL;
            case "DEVICE_VERSION": return "Android " + Build.VERSION.RELEASE;
            case "DEVICE_SAVER": return "Battery Saver is " + (context.getSystemService(PowerManager.class).isPowerSaveMode() ? "on" : "off");
            case "DEVICE_CHARGING":
            case "DEVICE_BATTERY":
                Intent state = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                if (state == null) return "unavailable";
                if (key.equals("DEVICE_CHARGING")) {
                    int status=state.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN);
                    if(status==BatteryManager.BATTERY_STATUS_FULL)return "fully charged";
                    if(status==BatteryManager.BATTERY_STATUS_CHARGING)return "is charging";
                    if(status==BatteryManager.BATTERY_STATUS_UNKNOWN)return "unavailable";
                    return "is not charging";
                }
                int level=state.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=state.getIntExtra(BatteryManager.EXTRA_SCALE,0);
                return level<0||scale<=0 ? "unavailable" : Math.round(100f*level/scale)+"%";
            default: throw new IllegalArgumentException(key);
        }
    }
    static boolean matches(String key,String answer,String expected) {
        if(!key.equals("DEVICE_SPACE"))return answer.toLowerCase(Locale.ROOT).contains(expected.toLowerCase(Locale.ROOT));
        Matcher number=Pattern.compile("([0-9]+(?:[.,][0-9]+)?) GB").matcher(answer);
        if(!number.find())return false;
        double gb=Double.parseDouble(number.group(1).replace(',','.'));
        return Math.abs(gb-Long.parseLong(expected)/1e9)<0.06;
    }
}
