package com.nth.desktop3d;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import java.util.Arrays;
import java.util.Collections;
import org.json.JSONObject;

public final class FolderBatchChecks {
    public static void run(Context base)throws Exception{
        Context isolated=new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String name,int mode){
                return base.getSharedPreferences("batch-check-"+name,mode);
            }
        };
        SharedPreferences prefs=isolated.getSharedPreferences("desktop3d",0);
        prefs.edit().clear().commit();
        try{
            LauncherStore store=new LauncherStore(isolated);
            LauncherStore.Item from=new LauncherStore.Item("folder","Work");
            LauncherStore.Item to=new LauncherStore.Item("folder","Pinned");
            LauncherStore.Item z=new LauncherStore.Item("pkg/z@0","Zulu");
            LauncherStore.Item a=new LauncherStore.Item("pkg/a@0","Alpha");
            from.children.addAll(Arrays.asList(z,a));
            store.pages.get(0).add(from);
            store.dock.slots.get(0).item=to;
            SettingsModel model=new SettingsModel(store,new CrystalPreferences(isolated),rebuild->{});
            model.set("folder_sort",1);
            check(FolderOrder.items(from,prefs).get(0)==a,"Default alphabetical order");
            from.folderSort=2;
            check(FolderOrder.items(from,prefs).get(0)==z&&from.children.get(0)==z,"Folder override preserved original order");
            JSONObject backup=DesktopBackup.capture(isolated,model);
            DesktopBackup.Prepared restored=new DesktopBackup.Prepared(backup,model);
            check(restored.settings.getJSONObject("values").getInt("folder_sort")==1,"Global sort backup");
            check(restored.pages.get(0).stream().anyMatch(i->i.id.equals(from.id)&&i.folderSort==2),"Folder override backup");
            backup.getJSONObject("settings").getJSONObject("values").remove("folder_sort");
            check(new DesktopBackup.Prepared(backup,model).settings.getJSONObject("values").getInt("folder_sort")==0,"Old backup uses original order");
            JSONObject legacy=z.json().put("key","builtin:nota").put("label","Nth Nota");
            check("Nth NotaAI".equals(LauncherStore.Item.read(legacy,1).label),"Old built-in name");
            check("Nth Nota".equals(new LauncherStore.Item("notes/notes.Main@0","Nth Nota").label),"Separate notes app label");
            check("My assistant".equals(new LauncherStore.Item("builtin:nota","My assistant").label),"Custom assistant name");
            to.children.add(z.copy());
            BatchShortcuts.Result move=BatchShortcuts.transfer(store,from,Arrays.asList(z,a),to,0,null);
            check(move.duplicates==1&&move.added.size()==1&&to.children.contains(a)&&from.children.contains(z),"Cross-dock move and duplicates");
            LauncherStore again=new LauncherStore(isolated);
            check(again.dock.slots.get(0).item.children.get(1).id.equals(a.id),"Saved moved identity");
            BatchShortcuts.Result create=BatchShortcuts.transfer(store,null,Arrays.asList(z,a),null,1,"Team");
            LauncherStore.Item team=store.pages.get(1).get(store.pages.get(1).size()-1);
            check(create.added.size()==2&&team.children.size()==2&&!team.children.get(0).id.equals(z.id),"New folder from drawer copies");
            while(store.pages.get(2).size()<60)store.pages.get(2).add(new LauncherStore.Item("f"+store.pages.get(2).size(),"F"));
            check(BatchShortcuts.transfer(store,from,Collections.singletonList(z),null,2,null).problem!=null&&from.children.contains(z),"Full destination kept source");
            LauncherStore.Item other=new LauncherStore.Item("pkg/z@10","Work profile");
            from.children.add(other);
            BatchUninstall.removeShortcuts(store,"pkg",0);
            check(from.children.size()==1&&from.children.get(0)==other&&to.children.isEmpty()&&team.children.isEmpty(),"Removal isolated to the confirmed package and profile");
        }finally{
            prefs.edit().clear().commit();
            isolated.getSharedPreferences("desktop3d_crystal",0).edit().clear().commit();
        }
    }

    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
