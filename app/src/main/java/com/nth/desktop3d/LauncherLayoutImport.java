package com.nth.desktop3d;

import android.content.SharedPreferences;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONException;

/** Converts foreign layout records to ordinary Nth shortcuts. Preview and apply use the same plan. */
final class LauncherLayoutImport {
    private static final long HOME=-100,DOCK=-101;
    static final class Page {
        final String name;
        final List<LauncherStore.Item> items=new ArrayList<>();
        Page(String name){this.name=name;}
    }
    final List<Page> pages=new ArrayList<>();
    private final Set<String> existing=new HashSet<>();
    private final Map<String,AppCatalog.Entry> activities=new HashMap<>(),packages=new HashMap<>();
    private final Set<String> missing=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private final List<String> emptyFolders=new ArrayList<>();
    private final LauncherBackupReader source;
    private final long personal;
    private final int cols;
    private final boolean subgrid;
    private int folderCount,appCount,skipped,empty,already,unavailable,existingCount;
    private boolean applied;

    LauncherLayoutImport(LauncherBackupReader source,List<AppCatalog.Entry> installed,long personal,LauncherStore store){
        this.source=source;this.personal=personal;
        subgrid=store.preferences.getBoolean("grid_subgrid",true);
        cols=Math.max(3,Math.min(12,store.preferences.getInt("grid_columns",4)));
        for(List<LauncherStore.Item> p:store.pages)for(LauncherStore.Item i:p)remember(i);
        for(LauncherStore.Item i:store.dock.items())remember(i);
        for(AppCatalog.Entry e:installed){
            if(e.component==null)continue;
            int at=e.key.lastIndexOf('@');if(at<0)continue;
            String profile=e.key.substring(at);
            activities.put(e.component.flattenToString()+profile,e);
            String pkg=e.component.getPackageName()+profile;
            // A package with multiple launcher activities needs an exact activity match.
            if(packages.containsKey(pkg))packages.put(pkg,null);else packages.put(pkg,e);
        }
        build();
    }

    private void remember(LauncherStore.Item item){
        existing.add(item.id);existingCount++;
        for(LauncherStore.Item child:item.children)remember(child);
    }

    private void build(){
        List<LauncherBackupReader.Item> home=new ArrayList<>(),dock=new ArrayList<>();
        Map<Long,List<LauncherBackupReader.Item>> children=new HashMap<>();
        for(LauncherBackupReader.Item i:source.items){
            if(i.container==HOME)home.add(i);
            else if(i.container==DOCK)dock.add(i);
            else children.computeIfAbsent(i.container,k->new ArrayList<>()).add(i);
        }
        Comparator<LauncherBackupReader.Item> byCell=Comparator.comparingLong((LauncherBackupReader.Item i)->i.screen)
                .thenComparingDouble(i->i.y).thenComparingDouble(i->i.x).thenComparingLong(i->i.id);
        home.sort(Comparator.comparingLong((LauncherBackupReader.Item i)->source.screens.getOrDefault(i.screen,(int)Math.max(Integer.MIN_VALUE,Math.min(Integer.MAX_VALUE,i.screen)))).thenComparing(byCell));
        dock.sort(byCell);
        Map<Long,List<LauncherStore.Item>> screens=new LinkedHashMap<>();
        for(LauncherBackupReader.Item i:home){
            LauncherStore.Item item=root(i,children);
            if(item!=null){
                item.place(new DesktopGrid.Cell(item.id,false,0,0,1,1).snap((float)Math.max(0,Math.min(cols-1,i.x)),(float)Math.max(0,Math.min(60,i.y)),subgrid));
                screens.computeIfAbsent(i.screen,n->new ArrayList<>()).add(item);
            }
        }
        int number=0;
        for(List<LauncherStore.Item> items:screens.values())addPages(source.launcher+" home "+(++number),items,true);
        List<LauncherStore.Item> dockItems=new ArrayList<>();
        for(LauncherBackupReader.Item i:dock){LauncherStore.Item item=root(i,children);if(item!=null)dockItems.add(item);}
        addPages(source.launcher+" dock",dockItems,false);
        List<LauncherStore.Item> drawer=new ArrayList<>();
        for(Map.Entry<Long,LauncherBackupReader.Group> entry:source.groups.entrySet()){
            long id=entry.getKey();LauncherBackupReader.Group group=entry.getValue();
            List<LauncherBackupReader.Item> placed=children.remove(-200-id);
            LauncherStore.Item folder=folder("drawer/"+id,group.title,placed,group.apps);
            if(folder!=null)drawer.add(folder);
        }
        addPages(source.launcher+" drawer",drawer,false);
        for(List<LauncherBackupReader.Item> orphan:children.values())skipped+=orphan.size();
    }

    private LauncherStore.Item root(LauncherBackupReader.Item i,Map<Long,List<LauncherBackupReader.Item>> children){
        String key="item/"+i.id;
        if(i.type==2)return folder(key,i.title,children.remove(i.id),Collections.emptyList());
        if(i.type!=0){skipped++;return null;}
        String id=stable(key);
        if(existing.contains(id)){already++;return null;}
        LauncherStore.Item app=app(i.app,i.title,id);
        if(app!=null)appCount++;
        return app;
    }

    private LauncherStore.Item folder(String key,String name,List<LauncherBackupReader.Item> items,List<LauncherBackupReader.App> membership){
        LauncherStore.Item folder=new LauncherStore.Item("folder",name.isEmpty()?"Folder":name);
        folder.id=stable(key);
        if(existing.contains(folder.id)){already++;return null;}
        Set<String> raw=new HashSet<>(),matched=new HashSet<>();
        if(items!=null){
            items.sort(Comparator.comparingLong((LauncherBackupReader.Item i)->i.screen)
                    .thenComparingLong(i->i.rank<0?Long.MAX_VALUE:i.rank)
                    .thenComparingDouble(i->i.y).thenComparingDouble(i->i.x).thenComparingLong(i->i.id));
            for(LauncherBackupReader.Item child:items){
                if(child.type!=0){skipped++;continue;}
                member(folder,child.app,child.title,raw,matched);
            }
        }
        for(LauncherBackupReader.App ref:membership)member(folder,ref,"",raw,matched);
        if(folder.children.isEmpty()){empty++;if(emptyFolders.size()<20)emptyFolders.add(folder.label);return null;}
        folderCount++;appCount+=folder.children.size();
        return folder;
    }

    private void member(LauncherStore.Item folder,LauncherBackupReader.App ref,String label,Set<String> raw,Set<String> matched){
        if(ref!=null&&!raw.add(ref.identity()))return;
        String id=stable(folder.id+"/"+(ref==null?"":ref.identity()));
        if(existing.contains(id)){already++;return;}
        LauncherStore.Item item=app(ref,label,id);
        if(item!=null&&matched.add(item.key))folder.children.add(item);
    }

    private LauncherStore.Item app(LauncherBackupReader.App ref,String label,String id){
        if(ref==null){skipped++;return null;}
        long profile=ref.profile==-1?personal:ref.profile;
        AppCatalog.Entry e=ref.component==null?null:activities.get(ref.component.flattenToString()+"@"+profile);
        if(e==null)e=packages.get(ref.pkg+"@"+profile);
        if(e==null){
            unavailable++;
            missing.add((label.isEmpty()?ref.pkg:label)+(profile==personal?"":" (profile "+profile+")"));
            return null;
        }
        LauncherStore.Item item=new LauncherStore.Item(e.key,label.isEmpty()?e.label:label);
        item.id=id;
        return item;
    }

    private String stable(String key){
        return UUID.nameUUIDFromBytes((source.fingerprint+"/"+key).getBytes(StandardCharsets.UTF_8)).toString();
    }

    private void addPages(String name,List<LauncherStore.Item> items,boolean positioned){
        for(int offset=0;offset<items.size();offset+=60){
            Page p=new Page(offset==0?name:name+" ("+(offset/60+1)+")");
            p.items.addAll(items.subList(offset,Math.min(items.size(),offset+60)));
            List<DesktopGrid.Cell> occupied=new ArrayList<>();
            for(int index=0;index<p.items.size();index++){
                LauncherStore.Item item=p.items.get(index);
                int x=positioned?item.cellX:index%cols,y=positioned?item.cellY:index/cols;
                DesktopGrid.Cell desired=new DesktopGrid.Cell(item.id,false,x,y,1,1,item.halfX,item.halfY);
                DesktopGrid.Cell cell=DesktopGrid.nearest(desired,occupied,cols,61,subgrid);
                item.place(cell);occupied.add(cell);
            }
            pages.add(p);
        }
    }

    String problem(LauncherStore store){
        if(applied)return "This import has already been added.";
        if(pages.isEmpty())return already>0?"No new items to add.":"No supported folders or app shortcuts matched this device.";
        if(store.pageCount()+pages.size()>LauncherStore.MAX_PAGES)return "There aren’t enough free desktop pages for this layout.";
        if(existingCount+appCount+folderCount>20000)return "This layout would exceed the supported shortcut count.";
        for(Page page:pages)for(LauncherStore.Item item:page.items)if(item.children.size()>1000)return "A folder exceeds the limit of 1,000 apps.";
        return null;
    }

    String summary(){
        StringBuilder s=new StringBuilder(source.launcher+" layout\n\n"+appCount+" matched app shortcuts · "+folderCount+" folders · "+pages.size()+" new desktops");
        int shownRoots=0;
        for(Page p:pages){
            if(shownRoots>=100){s.append("\n  …");break;}
            s.append("\n\n").append(p.name);
            for(LauncherStore.Item i:p.items){
                if(shownRoots++>=100){s.append("\n  …");break;}
                s.append("\n  ").append(i.label).append(i.folder()?" ("+i.children.size()+")":"");
            }
        }
        if(unavailable>0){
            s.append("\n\nUnavailable or ambiguous app entries: ").append(unavailable);
            int shown=0;for(String name:missing){if(shown++==30){s.append("\n  + ").append(missing.size()-30).append(" more");break;}s.append("\n  ").append(name);}
        }
        if(empty>0)s.append("\nEmpty or unmatched folders skipped: ").append(empty).append("\n  ").append(android.text.TextUtils.join(", ",emptyFolders));
        if(skipped>0)s.append("\nUnsupported layout entries skipped: ").append(skipped);
        if(already>0)s.append("\nPreviously imported items skipped: ").append(already);
        s.append("\n\nHome positions fit your grid. Dock items and drawer groups go on separate desktops. App icons come from this device. Widgets, custom actions, gestures and visual settings are skipped.");
        return s.toString();
    }

    String contents()throws JSONException{
        JSONArray all=new JSONArray();
        for(Page p:pages){
            JSONArray items=new JSONArray();
            for(LauncherStore.Item i:p.items)items.put(i.json());
            all.put(new JSONArray().put(p.name).put(items));
        }
        return all.toString();
    }

    void apply(LauncherStore store)throws Exception{
        String problem=problem(store);
        if(problem!=null)throw new IllegalStateException(problem);
        int first=store.pageCount();
        JSONArray layout=new JSONArray();
        for(List<LauncherStore.Item> page:store.pages){
            JSONArray entries=new JSONArray();
            for(LauncherStore.Item item:page)entries.put(item.json());
            layout.put(entries);
        }
        SharedPreferences.Editor edit=store.preferences.edit();
        for(Page p:pages){
            int n=layout.length();
            JSONArray entries=new JSONArray();
            for(LauncherStore.Item item:p.items)entries.put(item.json());
            layout.put(entries);
            AutoGrid.clear(edit,n);
            edit.putString("desktop_name_"+n,p.name).remove("widget_ids_page_"+n).remove("folder_pattern_page_"+n);
        }
        // A single preferences write publishes layout, page names, count and current page together.
        edit.putString("layout",layout.toString()).putInt("page_count",layout.length()).putInt("page",first).apply();
        for(Page p:pages)store.pages.add(p.items);
        store.page=first;
        applied=true;
    }
}
