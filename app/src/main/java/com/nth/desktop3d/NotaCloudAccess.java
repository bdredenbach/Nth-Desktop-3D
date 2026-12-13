package com.nth.desktop3d;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.CompoundButton;

import java.util.function.Consumer;

/** One local audience choice for both switches. Never exported in desktop backups. */
final class NotaCloudAccess {
    static final String GROUP = "nota_cloud_audience_v1";
    static final String CONSENT = "nota_cloud_consent_v1";
    static final int CHILD=1, TEEN=2, ADULT=3;

    static boolean eligible(SharedPreferences prefs) {
        int group=prefs.getInt(GROUP,0);
        return (group==TEEN || group==ADULT) && prefs.getBoolean(CONSENT,false);
    }
    static boolean enabled(SharedPreferences prefs) {
        return prefs.getBoolean("cloud_ai",false) && eligible(prefs);
    }
    static boolean teen(SharedPreferences prefs) { return prefs.getInt(GROUP,0)==TEEN; }

    static void changed(CompoundButton button, boolean on, SharedPreferences prefs, Consumer<Boolean> apply) {
        if (!on) {
            apply.accept(false);
            prefs.edit().remove(CONSENT).apply();
            return;
        }
        if (eligible(prefs)) { apply.accept(true); return; }
        button.setChecked(false);
        Context c=button.getContext();
        int group=prefs.getInt(GROUP,0);
        if (group==CHILD) {
            Ui.themeDialog(new AlertDialog.Builder(c).setTitle("Offline help")
                .setMessage("Cloud AI is off for this age group. You can still ask about the launcher or Android, use local commands and check the weather card.")
                .setPositiveButton("OK",null).create());
        } else if (group==ADULT || group==TEEN) {
            consent(button,prefs,group);
        } else {
            Ui.themeDialog(new AlertDialog.Builder(c).setTitle("Which age group are you in?")
                .setItems(new String[]{"Under 13","13–17","18 or older"},(d,index)->{
                    int choice=index+1;
                    Ui.themeDialog(new AlertDialog.Builder(c).setTitle("Confirm age group")
                        .setMessage("You selected "+new String[]{"under 13","13–17","18 or older"}[index]+". This choice stays on this device. We do not ask for a birth date or send your age to the AI service.")
                        .setNegativeButton("Cancel",null).setPositiveButton("Confirm",(dialog,which)->{
                            if(!button.isAttachedToWindow() || prefs.contains(GROUP))return;
                            prefs.edit().putInt(GROUP,choice).remove(CONSENT).putBoolean("cloud_ai",false).apply();
                            changed(button,true,prefs,apply);
                        }).create());
                }).setNegativeButton("Cancel",null).create());
        }
    }

    private static void consent(CompoundButton button,SharedPreferences prefs,int group) {
        boolean teen=group==TEEN;
        String notice=teen
            ? "With a parent or guardian’s permission, you can ask about study skills, space, science and phone basics. We send a standard question about the topic to the Nth Nota AI service. Your wording, past messages and settings stay here. Open web search is off. Don’t enter personal details. Answers can be wrong. Talk to a trusted adult if something feels wrong and use Report to flag a reply."
            : "Your message and recent cloud conversation turns go to Nth Nota AI’s service. Search providers may receive search terms and page readers may receive links. Launcher questions can include setting values. Your notes, cards and app list are not attached.";
        Ui.themeDialog(new AlertDialog.Builder(button.getContext())
            .setTitle(teen?"Allow teen cloud help?":"Allow Nth Nota AI cloud questions?")
            .setMessage(notice+" Weather lookups have separate consent. Conversations are stored locally and included in full desktop backups. Turn off Cloud questions at any time.")
            .setNegativeButton("Keep off",null)
            .setPositiveButton(teen?"I have permission":"Enable cloud",(d,w)->{
                if (!button.isAttachedToWindow() || prefs.getInt(GROUP,0)!=group) return;
                prefs.edit().putBoolean(CONSENT,true).apply();
                button.setChecked(true);
            }).create());
    }
}
