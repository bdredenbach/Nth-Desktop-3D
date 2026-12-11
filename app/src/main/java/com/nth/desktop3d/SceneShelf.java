package com.nth.desktop3d;

import android.content.Context;
import android.util.AtomicFile;
import android.util.Base64;
import android.util.JsonReader;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** The current scene keeps its original file for wallpaper, presets and older backups. */
final class SceneShelf {
    static final String ORIGINAL="00000000-0000-0000-0000-000000000000";
    static boolean validId(String id){
        try{return UUID.fromString(id).toString().equals(id);}catch(IllegalArgumentException bad){return false;}
    }
    static String id(LayeredScene.Document d){return d.sceneId.isEmpty()?ORIGINAL:d.sceneId;}
    static File directory(Context c){return new File(c.getFilesDir(),"saved-scenes");}
    static File file(Context c,String id){
        if(!validId(id))throw new IllegalArgumentException("Unknown scene ID");
        return new File(directory(c),id+".json");
    }
    static List<File> stored(Context c){
        File[] files=directory(c).listFiles((dir,name)->name.endsWith(".json")&&validId(name.substring(0,name.length()-5)));
        if(files==null)return Collections.emptyList();
        Arrays.sort(files,Comparator.comparing(File::getName));return Arrays.asList(files);
    }
    static class Entry {
        String id=ORIGINAL,title="My layered scene",description="";
        byte[] cover;
        LayeredScene.Document legacy;
        boolean current;
    }
    private static Entry entry(File file,boolean current)throws Exception{
        Entry e=new Entry();e.current=current;
        try(JsonReader reader=new JsonReader(new InputStreamReader(new AtomicFile(file).openRead(),StandardCharsets.UTF_8))){
            reader.beginObject();
            while(reader.hasNext()){
                switch(reader.nextName()){
                    case "sceneId":e.id=reader.nextString();break;
                    case "title":String title=reader.nextString().trim();if(!title.isEmpty())e.title=title;break;
                    case "description":e.description=reader.nextString();break;
                    case "cover":e.cover=Base64.decode(reader.nextString(),Base64.DEFAULT);break;
                    default:reader.skipValue();
                }
            }
            reader.endObject();
        }
        if(e.cover==null)e.legacy=LayeredScene.readFile(file);
        return e;
    }
    static synchronized List<Entry> list(Context c)throws Exception{
        List<Entry> result=new ArrayList<>();
        File active=LayeredScene.file(c,false);
        Entry current=active.exists()?entry(active,true):null;
        if(current!=null)result.add(current);
        for(File f:stored(c)){
            if(current!=null&&f.equals(file(c,current.id)))continue;
            result.add(entry(f,false));
        }
        result.sort(Comparator.comparing(e->e.title,String.CASE_INSENSITIVE_ORDER));
        return result;
    }
    static synchronized void activate(Context c,LayeredScene.Document next)throws Exception{
        LayeredScene.Document current=LayeredScene.read(c,false);
        preserve(c,current,next);
        LayeredScene.write(c,next,false);
        // A retry after interruption can find both copies. The applied file wins.
        new AtomicFile(file(c,id(next))).delete();
    }
    static synchronized void preserve(Context c,LayeredScene.Document previous,LayeredScene.Document next)throws Exception{
        if(previous==null||(next!=null&&id(previous).equals(id(next))))return;
        java.nio.file.Files.createDirectories(directory(c).toPath());
        LayeredScene.writeFile(file(c,id(previous)),previous);
    }
    static synchronized void select(Context c,String key)throws Exception{
        LayeredScene.Document current=LayeredScene.read(c,false);
        if(current!=null&&id(current).equals(key))return;
        LayeredScene.Document target=LayeredScene.readFile(file(c,key));
        if(target==null)throw new IOException("Scene has been removed");
        activate(c,target);
    }
    static synchronized void removeCurrent(Context c)throws Exception{
        LayeredScene.Document current=LayeredScene.read(c,false);if(current==null)return;
        LayeredScene.Document draft=LayeredScene.read(c,true);
        String key=id(current);new AtomicFile(file(c,key)).delete();
        List<File> others=stored(c);
        LayeredScene.Document next=others.isEmpty()?null:LayeredScene.readFile(others.get(0));
        LayeredScene.write(c,next,false);
        if(next!=null)new AtomicFile(others.get(0)).delete();
        if(draft!=null&&key.equals(id(draft))){LayeredScene.write(c,null,true);c.getSharedPreferences("desktop3d",0).edit().remove("scene_creator_step").apply();}
    }
    static synchronized boolean remove(Context c,String key)throws Exception{
        LayeredScene.Document current=LayeredScene.read(c,false);
        if(current!=null&&id(current).equals(key)){removeCurrent(c);return true;}
        LayeredScene.Document draft=LayeredScene.read(c,true);
        AtomicFile saved=new AtomicFile(file(c,key));saved.delete();
        if(saved.getBaseFile().exists())throw new IOException("Could not remove scene");
        if(draft!=null&&id(draft).equals(key)){
            LayeredScene.write(c,null,true);c.getSharedPreferences("desktop3d",0).edit().remove("scene_creator_step").apply();
        }
        return false;
    }
    private SceneShelf(){}
}
