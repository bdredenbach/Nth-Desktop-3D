package com.nth.desktop3d;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The drawer supplies copies. A folder supplies the original shortcut identities. */
final class BatchShortcuts {
    static final class Result {
        final List<LauncherStore.Item> added=new ArrayList<>();
        int duplicates;
        String problem;
    }

    static Result transfer(LauncherStore store,LauncherStore.Item source,List<LauncherStore.Item> selection,
                           LauncherStore.Item destination,int page,String newFolderName){
        Result result=new Result();
        List<LauncherStore.Item> folders=store.folders();
        if((source!=null&&!folders.contains(source))||(destination!=null&&(!folders.contains(destination)||destination==source))
                ||page<0||page>=store.pageCount()){
            result.problem="This location is no longer available.";
            return result;
        }
        List<LauncherStore.Item> desktop=store.pages.get(page);
        boolean creating=newFolderName!=null;
        if(creating){
            if(desktop.size()>=60){result.problem="This desktop is full.";return result;}
            destination=new LauncherStore.Item("folder",newFolderName);
        }
        List<LauncherStore.Item> target=destination==null?desktop:destination.children;
        Set<String> keys=new HashSet<>();
        for(LauncherStore.Item item:target)keys.add(item.key);
        for(LauncherStore.Item item:selection){
            if(item.folder()||item.card()||(source!=null&&!source.children.contains(item)))continue;
            if(keys.add(item.key))result.added.add(item);
            else result.duplicates++;
        }
        if(target.size()+result.added.size()>(destination==null?60:1000)){
            result.added.clear();
            result.problem="There isn’t room for the whole selection here.";
            return result;
        }
        if(result.added.isEmpty())return result;
        if(creating)desktop.add(destination);
        for(LauncherStore.Item chosen:result.added){
            LauncherStore.Item item=source==null?chosen.copy():chosen;
            item.normalShortcut();
            item.x=item.y=-1;
            item.cellX=item.cellY=-1;
            target.add(item);
        }
        if(source!=null)source.children.removeAll(result.added);
        store.save();
        return result;
    }
}
