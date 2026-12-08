package com.nth.desktop3d;

import android.content.SharedPreferences;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class FolderOrder {
    static final String[] NAMES={"Original order","Name (A–Z)","Name (Z–A)"};

    static int defaultOrder(SharedPreferences prefs){
        return Math.max(0,Math.min(NAMES.length-1,prefs.getInt("folder_sort",0)));
    }

    static boolean move(LauncherStore.Item folder,LauncherStore.Item item,int target,SharedPreferences prefs){
        List<LauncherStore.Item> order=new ArrayList<>(items(folder,prefs));
        int from=order.indexOf(item);
        if(from<0 || target<0 || target>=order.size())return false;
        if(from==target)return true;
        order.remove(from);
        order.add(target,item);
        folder.children.clear();
        folder.children.addAll(order);
        folder.folderSort=0;
        return true;
    }

    static List<LauncherStore.Item> items(LauncherStore.Item folder,SharedPreferences prefs){
        int order=folder.folderSort==-1?defaultOrder(prefs):folder.folderSort;
        if(order==0)return folder.children;
        List<LauncherStore.Item> sorted=new ArrayList<>(folder.children);
        Collator collator=Collator.getInstance();
        collator.setStrength(Collator.SECONDARY);
        Comparator<LauncherStore.Item> byName=(a,b)->collator.compare(a.label,b.label);
        sorted.sort(order==1?byName:byName.reversed());
        return sorted;
    }
}
