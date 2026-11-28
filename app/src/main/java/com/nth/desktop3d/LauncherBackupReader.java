package com.nth.desktop3d;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Reads only launcher placement metadata. Artwork and serialized launcher actions are never imported. */
final class LauncherBackupReader {
    static final int MAX_ROWS=20000;
    private static final int MB=1024*1024;
    static final class Unsupported extends IOException {
        Unsupported(String message){super(message);}
    }
    static final class App {
        final ComponentName component;
        final String pkg;
        final long profile;
        App(ComponentName component,String pkg,long profile){this.component=component;this.pkg=pkg;this.profile=profile;}
        String identity(){return (component==null?pkg:component.flattenToString())+"@"+profile;}
    }
    static final class Item {
        long id,container,screen,rank;
        double x,y;
        int type;
        String title;
        App app;
    }
    static final class Group {
        final String title;
        final List<App> apps=new ArrayList<>();
        Group(String title){this.title=title;}
    }
    final List<Item> items=new ArrayList<>();
    final Map<Long,Group> groups=new LinkedHashMap<>();
    final Map<Long,Integer> screens=new HashMap<>();
    final String fingerprint;
    final String launcher;
    private LauncherBackupReader(String fingerprint,String launcher){this.fingerprint=fingerprint;this.launcher=launcher;}

    static LauncherBackupReader read(Context context,InputStream source)throws Exception{
        File input=File.createTempFile("launcher-import-", ".tmp",context.getCacheDir());
        File unpacked=null;
        try{
            String hash;
            try(InputStream in=source;OutputStream out=new FileOutputStream(input)){hash=DesktopArchive.transfer(in,out,128L*MB);}
            byte[] signature=new byte[16];
            try(DataInputStream in=new DataInputStream(new FileInputStream(input))){in.readFully(signature);}
            if(Arrays.equals(signature,"SQLite format 3\0".getBytes(java.nio.charset.StandardCharsets.US_ASCII)))
                return database(input,hash,false);
            if(signature[0]!='P'||signature[1]!='K')throw unsupported();
            try(ZipFile zip=new ZipFile(input)){
                if(zip.size()>4096)throw new Unsupported("This archive contains too many files.");
                ZipEntry chosen=null,otherDatabase=null;
                int otherCount=0;
                Enumeration<? extends ZipEntry> entries=zip.entries();
                while(entries.hasMoreElements()){
                    ZipEntry entry=entries.nextElement();
                    String name=basename(entry);
                    if(entry.isDirectory())continue;
                    String lower=name.toLowerCase(Locale.ROOT);
                    if(lower.equals("nova.db")||lower.matches("launcher(?:_[a-z0-9_]+)?\\.db")){
                        if(chosen!=null)throw ambiguousDatabase();
                        chosen=entry;
                    }else if(lower.endsWith(".db")||lower.endsWith(".sqlite")||lower.endsWith(".sqlite3")){
                        otherDatabase=entry;otherCount++;
                    }
                }
                if(chosen==null){
                    if(otherCount>1)throw ambiguousDatabase();
                    if(otherDatabase==null)throw unsupported();
                    chosen=otherDatabase;
                }
                for(String suffix:new String[]{"-wal","-journal"}){
                    ZipEntry journal=zip.getEntry(chosen.getName()+suffix);
                    if(journal!=null&&journal.getSize()!=0)throw new Unsupported("This database has pending changes. Choose a completed launcher backup.");
                }
                if(chosen.getSize()>96L*MB)throw new Unsupported("The launcher database exceeds the 96 MB import limit.");
                unpacked=File.createTempFile("launcher-layout-", ".db",context.getCacheDir());
                try(InputStream in=zip.getInputStream(chosen);OutputStream out=new FileOutputStream(unpacked)){
                    hash=DesktopArchive.transfer(in,out,96L*MB);
                }
                return database(unpacked,hash,basename(chosen).equalsIgnoreCase("nova.db"));
            }
        }finally{
            SQLiteDatabase.deleteDatabase(input);
            if(unpacked!=null)SQLiteDatabase.deleteDatabase(unpacked);
        }
    }

    private static String basename(ZipEntry entry){
        String name=entry.getName();
        return name.substring(name.lastIndexOf('/')+1);
    }

    private static Unsupported ambiguousDatabase(){
        return new Unsupported("This backup contains several possible layout databases. Select one exported layout database instead.");
    }

    private static Unsupported unsupported(){
        return new Unsupported("Choose a Nova backup or a compatible Launcher3 layout database.");
    }

    private static LauncherBackupReader database(File file,String hash,boolean nova)throws IOException{
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY|SQLiteDatabase.NO_LOCALIZED_COLLATORS)){
            Set<String> cols=columns(db,"favorites");
            if(!cols.containsAll(Arrays.asList("_id","itemType","container","screen","cellX","cellY","intent","title")))throw unsupported();
            Set<String> drawer=columns(db,"drawer_groups");
            LauncherBackupReader source=new LauncherBackupReader(hash,nova||!drawer.isEmpty()?"Nova":"Launcher3");
            String rank=cols.contains("rank")?"rank":"-1",profile=cols.contains("profileId")?"profileId":"-1";
            String sql="SELECT _id,itemType,container,screen,cellX,cellY,"+rank+",substr(title,1,160),substr(intent,1,8192),"+profile+" FROM favorites LIMIT "+(MAX_ROWS+1);
            try(Cursor c=db.rawQuery(sql,null)){
                limit(c);
                while(c.moveToNext()){
                    if(c.isNull(2))continue;
                    Item i=new Item();i.id=c.getLong(0);i.type=c.getInt(1);i.container=c.getLong(2);i.screen=c.getLong(3);
                    i.x=c.getDouble(4);i.y=c.getDouble(5);i.rank=c.getLong(6);i.title=label(c.getString(7));
                    if(i.type==0)i.app=parseApp(c.getString(8),c.isNull(9)?-1:c.getLong(9));
                    source.items.add(i);
                }
            }
            if(columns(db,"workspaceScreens").containsAll(Arrays.asList("_id","screenRank"))){
                try(Cursor c=db.rawQuery("SELECT _id,screenRank FROM workspaceScreens LIMIT "+(MAX_ROWS+1),null)){
                    limit(c);while(c.moveToNext())source.screens.put(c.getLong(0),c.getInt(1));
                }
            }
            if(drawer.containsAll(Arrays.asList("_id","title","groupType"))){
                try(Cursor c=db.rawQuery("SELECT _id,substr(title,1,160) FROM drawer_groups WHERE groupType IN ('FOLDER_APP_GROUP','TAB_APP_GROUP','FOLDER','TAB') ORDER BY "+(drawer.contains("tabOrder")?"tabOrder,":"")+"_id LIMIT "+(MAX_ROWS+1),null)){
                    limit(c);while(c.moveToNext())source.groups.put(c.getLong(0),new Group(label(c.getString(1))));
                }
                if(columns(db,"appgroups").containsAll(Arrays.asList("groupId","component"))){
                    try(Cursor c=db.rawQuery("SELECT groupId,substr(component,1,2048) FROM appgroups LIMIT "+(MAX_ROWS+1),null)){
                        limit(c);while(c.moveToNext()){
                            Group group=source.groups.get(c.getLong(0));
                            if(group!=null)group.apps.add(groupApp(c.getString(1)));
                        }
                    }
                }
            }
            return source;
        }
    }

    private static Set<String> columns(SQLiteDatabase db,String table){
        Set<String> cols=new HashSet<>();
        try(Cursor def=db.rawQuery("SELECT sql FROM sqlite_master WHERE name=? AND type='table'",new String[]{table})){
            if(!def.moveToFirst()||def.isNull(0)||!def.getString(0).trim().toUpperCase(Locale.ROOT).startsWith("CREATE TABLE "))return cols;
        }
        // Only fixed table names from this reader reach the pragma.
        try(Cursor c=db.rawQuery("PRAGMA table_info("+table+")",null)){while(c.moveToNext())cols.add(c.getString(1));}
        return cols;
    }

    private static void limit(Cursor c)throws IOException{
        if(c.getCount()>MAX_ROWS)throw new Unsupported("This launcher backup exceeds the supported item count.");
    }

    private static App groupApp(String raw){
        if(raw==null)return null;
        int split=raw.lastIndexOf('#');
        long profile=-1;
        if(split>=0){
            try{profile=Long.parseLong(raw.substring(split+1));}catch(NumberFormatException invalid){return null;}
            raw=raw.substring(0,split);
        }
        ComponentName component=ComponentName.unflattenFromString(raw);
        return component==null?null:new App(component,component.getPackageName(),profile);
    }

    private static App parseApp(String raw,long profile){
        if(raw==null||!raw.endsWith(";end")||!(raw.startsWith("#Intent;")||raw.startsWith("intent:#Intent;")))return null;
        // Android adds new launch flags over time. Read only the identity fields so a
        // newer phone's backup can be imported on an older Android release.
        String action=null,pkg=null;
        ComponentName component=null;
        boolean hasCategory=false,launcherCategory=false;
        for(String field:raw.substring(raw.indexOf("#Intent;")+"#Intent;".length()).split(";")){
            if(field.equals("SEL"))return null;
            int equal=field.indexOf('=');
            if(equal<0)continue;
            String key=field.substring(0,equal);
            String value=android.net.Uri.decode(field.substring(equal+1));
            switch(key){
                case "action": action=value;break;
                case "component": component=ComponentName.unflattenFromString(value);if(component==null)return null;break;
                case "package": pkg=value;break;
                case "category": hasCategory=true;launcherCategory|=Intent.CATEGORY_LAUNCHER.equals(value);break;
                case "scheme": return null;
                default: break;
            }
        }
        if(!Intent.ACTION_MAIN.equals(action)||(hasCategory&&!launcherCategory))return null;
        if(component!=null)pkg=component.getPackageName();
        return pkg==null||pkg.isEmpty()?null:new App(component,pkg,profile);
    }

    static String label(String value){
        return value==null?"":value.replaceAll("[\\p{Cntrl}\\p{Cf}]+"," ").trim();
    }
}
