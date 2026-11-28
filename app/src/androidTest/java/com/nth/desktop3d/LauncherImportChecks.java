package com.nth.desktop3d;

import android.content.*;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;
import java.util.zip.*;

public final class LauncherImportChecks {
    static AppCatalog.Entry entry(String pkg,String cls,long serial){
        ComponentName c=new ComponentName(pkg,pkg+"."+cls);
        return new AppCatalog.Entry(c.flattenToString()+"@"+serial,cls,c,android.os.Process.myUserHandle(),null);
    }
    private static void row(SQLiteDatabase db,int id,int type,int parent,String title,String component,int profile){
        String intent=component==null?null:"#Intent;action=android.intent.action.MAIN;category=android.intent.category.LAUNCHER;extendedLaunchFlags=0x4;component="+component+";end";
        db.execSQL("INSERT INTO favorites VALUES(?,?,?,?,?,?,?,?,?)",new Object[]{id,type,parent,7,0,0,title,intent,profile});
    }
    public static void run(Context base)throws Exception{
        Context context=new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences("import-test-"+name,mode);}
        };
        SharedPreferences prefs=context.getSharedPreferences("desktop3d",0);
        prefs.edit().clear().commit();
        File dbFile=File.createTempFile("import-fixture-",".db",base.getCacheDir());
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(dbFile,null)){
                db.execSQL("CREATE TABLE favorites (_id INTEGER PRIMARY KEY,itemType INTEGER,container INTEGER,screen INTEGER,cellX REAL,cellY REAL,title TEXT,intent TEXT,profileId INTEGER)");
                row(db,1,2,-100,"Work",null,-1);
                row(db,2,0,1,"First","app.a/.Main",-1);
                row(db,3,0,1,"Renamed activity","app.b/.Old",-1);
                row(db,4,0,1,"Work profile only","app.c/.Main",14);
                row(db,5,0,1,"Ambiguous","app.multi/.Old",-1);
                row(db,6,1,1,"Custom action","app.a/.Main",-1);
                row(db,7,0,-101,"App in dock","app.a/.Main",-1);
                row(db,8,4,-100,"Widget",null,-1);
                row(db,9,0,-202,"Also in group","app.a/.Main",-1);
                db.execSQL("CREATE TABLE drawer_groups (_id INTEGER,title TEXT,groupType TEXT)");
                db.execSQL("INSERT INTO drawer_groups VALUES(2,'Social','FOLDER_APP_GROUP')");
                db.execSQL("CREATE TABLE appgroups (groupId INTEGER,component TEXT)");
                db.execSQL("INSERT INTO appgroups VALUES(2,'app.a/app.a.Main#-1'),(2,'app.b/app.b.New#-1'),(-100,'hidden/hidden.Main#-1')");
            }
            ByteArrayOutputStream buffer=new ByteArrayOutputStream();
            try(ZipOutputStream zip=new ZipOutputStream(buffer);InputStream in=new FileInputStream(dbFile)){
                zip.putNextEntry(new ZipEntry("nova.db"));byte[] bytes=new byte[8192];int count;
                while((count=in.read(bytes))!=-1)zip.write(bytes,0,count);zip.closeEntry();
            }
            LauncherBackupReader reader=LauncherBackupReader.read(context,new ByteArrayInputStream(buffer.toByteArray()));
            List<AppCatalog.Entry> apps=Arrays.asList(entry("app.a","Main",0),entry("app.b","New",0),entry("app.c","Main",0),
                    entry("app.multi","A",0),entry("app.multi","B",0));
            LauncherStore store=new LauncherStore(context);
            int original=store.pageCount();
            String before=prefs.getString("layout","");
            LauncherLayoutImport plan=new LauncherLayoutImport(reader,apps,0,store);
            check(prefs.getString("layout","").equals(before)&&store.pageCount()==original,"Preview wrote desktop data");
            check(plan.pages.size()==3&&plan.problem(store)==null,"Missing home, dock or drawer");
            LauncherStore.Item folder=plan.pages.get(0).items.get(0);
            check(folder.children.size()==2&&folder.children.get(1).key.equals(apps.get(1).key),"Activity matching or profile isolation");
            check(plan.pages.get(2).items.get(0).children.size()==2,"Duplicate drawer membership");
            check(plan.summary().contains("Ambiguous")&&plan.summary().contains("Work profile only"),"Preview omitted unresolved apps");
            LauncherStore full=new LauncherStore(context);
            while(full.pages.size()<LauncherStore.MAX_PAGES)full.pages.add(new ArrayList<>());
            check(plan.problem(full)!=null&&prefs.getString("layout","").equals(before),"Page limit should preserve existing data");
            plan.apply(store);
            LauncherStore reopened=new LauncherStore(context);
            check(reopened.pageCount()==original+3&&reopened.page==original,"New desktops did not persist");
            check(reopened.pages.get(0).get(0).id.equals(store.pages.get(0).get(0).id)&&reopened.folders().stream().anyMatch(i->i.id.equals(folder.id)&&i.children.size()==2),"Previous or imported desktop missing");
            check(new LauncherLayoutImport(reader,apps,0,reopened).pages.isEmpty(),"Repeated import duplicated pages");
            try(InputStream in=new FileInputStream(dbFile)){
                check(LauncherBackupReader.read(context,in).fingerprint.equals(reader.fingerprint),"Raw database path differs from ZIP");
            }
        }finally{
            SQLiteDatabase.deleteDatabase(dbFile);
            prefs.edit().clear().commit();
        }
    }
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
