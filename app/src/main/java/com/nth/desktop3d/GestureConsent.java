package com.nth.desktop3d;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;

/** An app-owned affirmative choice, separate from Android's service grant and backups. */
final class GestureConsent {
    private static final String STORE="nth_sensitive_consent";
    private static final String KEY="gesture_access_v1";
    static boolean accepted(Context c){return c.getSharedPreferences(STORE,Context.MODE_PRIVATE).getBoolean(KEY,false);}
    static void record(Context c){c.getSharedPreferences(STORE,Context.MODE_PRIVATE).edit().putBoolean(KEY,true).apply();}
    static void clear(Context c){c.getSharedPreferences(STORE,Context.MODE_PRIVATE).edit().remove(KEY).apply();}
    static void show(Activity activity,Runnable next){
        AlertDialog dialog=new AlertDialog.Builder(activity)
            .setTitle("Enable advanced gestures?")
            .setMessage("Nth Desktop 3D uses Android accessibility access only to perform system actions you assign to launcher gestures: open notifications, open quick settings, show recent apps or lock the screen.\n\nThe service does not retrieve window content, read typing or passwords, collect accessibility event data, or send it to other services. Access is optional. You can decline and keep using the launcher, or disable access in Android accessibility settings at any time.\n\nAgreeing allows the launcher to use this feature if you grant access in Android settings.")
            .setNegativeButton("Not now",null)
            .setPositiveButton("Agree & continue",(d,w)->{record(activity);next.run();})
            .create();
        Ui.themeDialog(dialog);
    }
    private GestureConsent(){}
}
