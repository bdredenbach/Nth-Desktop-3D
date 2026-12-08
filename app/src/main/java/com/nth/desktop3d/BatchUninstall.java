package com.nth.desktop3d;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.LauncherApps;
import android.net.Uri;
import android.os.Bundle;
import android.os.UserHandle;
import android.os.UserManager;
import java.util.ArrayList;
import java.util.List;

/** The head stays in the queue until Android returns its decision for that package and profile. */
final class BatchUninstall {
    static final int REQUEST=3092;
    private final MainActivity activity;
    private final ArrayList<String> pending=new ArrayList<>();

    BatchUninstall(MainActivity activity,Bundle saved){
        this.activity=activity;
        if(saved!=null&&saved.getStringArrayList("uninstallQueue")!=null)
            pending.addAll(saved.getStringArrayList("uninstallQueue"));
    }

    boolean active(){return !pending.isEmpty();}

    void save(Bundle out){
        if(!pending.isEmpty())out.putStringArrayList("uninstallQueue",new ArrayList<>(pending));
    }

    void start(List<String> keys){
        if(!pending.isEmpty())return;
        pending.addAll(keys);
        next();
    }

    private static String packageOf(String key){
        int at=key.lastIndexOf('@');
        ComponentName component=at<0?null:ComponentName.unflattenFromString(key.substring(0,at));
        return component==null?null:component.getPackageName();
    }

    private long serial(String key){return Long.parseLong(key.substring(key.lastIndexOf('@')+1));}

    private void next(){
        while(!pending.isEmpty()){
            String key=pending.get(0);
            String pkg=packageOf(key);
            try{
                UserHandle user=activity.getSystemService(UserManager.class).getUserForSerialNumber(serial(key));
                if(pkg!=null&&user!=null&&!activity.getSystemService(LauncherApps.class).getActivityList(pkg,user).isEmpty()){
                    Intent intent=new Intent(Intent.ACTION_UNINSTALL_PACKAGE,Uri.fromParts("package",pkg,null));
                    intent.putExtra(Intent.EXTRA_USER,user);
                    intent.putExtra(Intent.EXTRA_RETURN_RESULT,true);
                    activity.startActivityForResult(intent,REQUEST);
                    return;
                }
            }catch(RuntimeException unavailable){
                pending.clear();
                activity.toast("Android could not open the uninstall prompt for "+pkg+".");
                return;
            }
            pending.remove(0);
        }
    }

    void result(int result,LauncherStore store){
        if(pending.isEmpty())return;
        String key=pending.remove(0);
        if(result!=Activity.RESULT_OK){
            pending.clear();
            activity.toast("Uninstall stopped.");
            return;
        }
        String pkg=packageOf(key);
        long serial=serial(key);
        UserHandle user=activity.getSystemService(UserManager.class).getUserForSerialNumber(serial);
        try{
            if(user!=null&&activity.getSystemService(LauncherApps.class).getActivityList(pkg,user).isEmpty())
                removeShortcuts(store,pkg,serial);
        }catch(SecurityException|IllegalStateException ignored){ /* A profile may have just locked. */ }
        next();
    }

    static void removeShortcuts(LauncherStore store,String pkg,long serial){
        for(List<LauncherStore.Item> page:store.pages){
            for(LauncherStore.Item folder:page)if(folder.folder())folder.children.removeIf(i->belongs(i,pkg,serial));
            page.removeIf(i->belongs(i,pkg,serial));
        }
        for(DockStore.Slot slot:store.dock.slots){
            if(slot.item==null)continue;
            if(slot.item.folder())slot.item.children.removeIf(i->belongs(i,pkg,serial));
            else if(belongs(slot.item,pkg,serial)){slot.item=null;slot.blank=true;}
        }
        store.save();
    }

    private static boolean belongs(LauncherStore.Item item,String pkg,long serial){
        if(PinnedShortcuts.isShortcut(item))return pkg.equals(item.shortcutPackage)&&item.shortcutUser==serial;
        return item.key.endsWith("@"+serial)&&pkg.equals(packageOf(item.key));
    }
}
