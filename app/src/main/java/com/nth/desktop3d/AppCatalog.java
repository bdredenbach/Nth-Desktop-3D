package com.nth.desktop3d;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.graphics.drawable.Drawable;
import android.os.Process;
import android.os.UserHandle;
import android.os.UserManager;
import java.text.Collator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class AppCatalog {
    public static final class Entry {
        public final String key, label;
        public final ComponentName component;
        public final UserHandle user;
        public final Drawable icon;public int category=-1;
        long installed, updated;
        Entry(String key, String label, ComponentName component, UserHandle user, Drawable icon) {
            this.key = key; this.label = label; this.component = component; this.user = user; this.icon = icon;
        }
    }
    private final Context context;
    public final LauncherApps launcher;
    public final List<Entry> entries = new ArrayList<>();
    private final Map<String, Entry> byKey = new HashMap<>();
    public AppCatalog(Context context) { this.context = context; launcher = context.getSystemService(LauncherApps.class); }
    public List<Entry> load(){return load(true);}
    synchronized List<Entry> load(boolean withIcons) {
        List<Entry> next = new ArrayList<>();
        for (String[] b : new String[][]{{"cards", "Crystal cards"}, {"nota", IconLabel.NOTA_AI}, {"notes", "Nth Notes"}, {"calculator", "Calculator"}, {"calendar", "Calendar"}, {"settings", "3D settings"}, {"modes", "Scene studio"}})
            next.add(new Entry("builtin:" + b[0], b[1], null, Process.myUserHandle(), null));
        UserManager users = context.getSystemService(UserManager.class);
        Map<String,Long> updateTimes=new HashMap<>();
        for (UserHandle user : launcher.getProfiles()) {
            try {
                for (LauncherActivityInfo info : launcher.getActivityList(null, user)) {
                    if (info.getComponentName().getPackageName().equals(context.getPackageName())) continue;
                    String key = info.getComponentName().flattenToString() + "@" + users.getSerialNumberForUser(user);
                    Drawable icon=null;
                    if(withIcons)try { icon = info.getBadgedIcon(context.getResources().getDisplayMetrics().densityDpi); }
                    catch (RuntimeException ex) { icon = context.getPackageManager().getDefaultActivityIcon(); }
                    Entry entry=new Entry(key, info.getLabel().toString(), info.getComponentName(), user, icon);
                    try { entry.installed=info.getFirstInstallTime(); }
                    catch (RuntimeException unavailable) { /* The profile may lock during enumeration. */ }
                    if(user.equals(Process.myUserHandle())){
                        String pkg=info.getComponentName().getPackageName();
                        entry.updated=updateTimes.computeIfAbsent(pkg,name->{
                            try { return context.getPackageManager().getPackageInfo(name,0).lastUpdateTime; }
                            catch (android.content.pm.PackageManager.NameNotFoundException | SecurityException unavailable) { return 0L; }
                        });
                    }
                    entry.category=info.getApplicationInfo().category;next.add(entry);
                }
            } catch (SecurityException | IllegalStateException ignored) { /* Locked/unavailable profile. */ }
        }
        Collator collator = Collator.getInstance(); next.sort((a,b) -> collator.compare(a.label, b.label));
        return next;
    }
    public void apply(List<Entry> next) { entries.clear(); entries.addAll(next); byKey.clear(); for (Entry e : next) byKey.put(e.key, e); }
    PinnedShortcuts shortcuts;
    Drawable icon(LauncherStore.Item item){if(item.folder()){android.content.SharedPreferences prefs=context.getSharedPreferences("desktop3d",Context.MODE_PRIVATE);return new FolderPreviewDrawable(FolderOrder.items(item,prefs),this,prefs.getInt("folder_shape",VisualDefaults.FOLDER_SHAPE));}if(PinnedShortcuts.isShortcut(item))return shortcuts==null?null:shortcuts.icon(item);Entry entry=find(item.key);return entry==null?null:entry.icon;}
    public Entry find(String key) { return byKey.get(key); }
    public List<Entry> filter(String text, boolean builtins) {
        String q = text.toLowerCase(java.util.Locale.ROOT).trim(); List<Entry> out = new ArrayList<>();
        for (Entry e : entries) if ((!builtins || e.component == null) && LocalSearch.matches(q,e.label,"")) out.add(e);
        return out;
    }
}
