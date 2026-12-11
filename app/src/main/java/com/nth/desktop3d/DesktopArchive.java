package com.nth.desktop3d;

import android.content.Context;
import android.net.Uri;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;
import org.json.*;

/** Full device-transfer backup. Stage and verify each member before touching launcher state. */
final class DesktopArchive implements AutoCloseable {
    private static final int MB=1024*1024, MAX_TOTAL=384*MB;
    final File directory;
    final DesktopBackup.Prepared desktop;
    final JSONObject legacySettings;
    private final JSONObject content,collection;
    private final LayeredScene.Document draft;
    private final Set<String> savedScenes=new TreeSet<>();
    private final List<String> photos=new ArrayList<>();
    private final Set<String> icons=new HashSet<>();
    private final JSONObject hashes;

    private DesktopArchive(Context c,SettingsModel model,File dir,JSONObject manifest,JSONObject layout)throws Exception {
        directory=dir;
        hashes=manifest==null?null:manifest.getJSONObject("files");
        legacySettings="nth-desktop-3d-settings".equals(layout.optString("format"))?layout:null;
        if(legacySettings!=null){DesktopBackup.validateSettings(layout,model);desktop=null;}
        else desktop=new DesktopBackup.Prepared(layout,model);
        if(manifest==null){content=null;collection=null;draft=null;return;}
        if(legacySettings!=null||!"nth-desktop-3d".equals(manifest.getString("format"))||manifest.getInt("version")!=5)
            throw new IOException("Unsupported desktop archive");
        content=json(dir,"content.json",16*MB);
        BackupContent.validate(content);
        JSONArray presets=content.getJSONArray("presets");
        Set<String> expected=new HashSet<>(Arrays.asList("desktop.json","content.json"));
        for(int i=0;i<presets.length();i++)expected.add("preset-"+i+".json");
        int photoCount=DesktopBackup.integer(content,"photos",0,4);
        for(int i=0;i<photoCount;i++){
            String name="photo-"+i;
            CardPhotoProvider.imageType(new File(dir,name));
            photos.add(DesktopBackup.text(hashes,name,64));
            expected.add(name);
        }
        for(Iterator<String> it=hashes.keys();it.hasNext();){
            String name=it.next();
            if(savedSceneMember(name)){
                String key=name.substring(6,name.length()-5);
                LayeredScene.Document saved=LayeredScene.parse(json(dir,name,LayeredScene.MAX_BYTES));
                if(!key.equals(SceneShelf.id(saved))||(desktop.scene!=null&&key.equals(SceneShelf.id(desktop.scene))))throw new IOException("Invalid saved scene in backup");
                expected.add(name);savedScenes.add(key);
            }
            if(name.matches("[0-9a-f]{64}\\.png")){
                WallpaperStore.validate(Files.readAllBytes(new File(dir,name).toPath()));
                expected.add(name);icons.add(name);
            }
        }
        if(hashes.has("draft.json")){expected.add("draft.json");draft=LayeredScene.parse(json(dir,"draft.json",LayeredScene.MAX_BYTES));}
        else draft=null;
        if(expected.size()!=hashes.length())throw new IOException("Unexpected archive contents");
        for(String name:expected)if(!hashes.has(name))throw new IOException("Missing "+name);
        collection=new DesktopPresets(c).prepareCollection(dir,presets,model);
    }
    boolean full(){return content!=null;}
    String summary()throws JSONException {
        if(legacySettings!=null)return "This older file contains launcher settings only. Your desktop contents will be kept.";
        if(!full())return desktop.summary();
        int chats=content.has("conversations")?content.getJSONObject("conversations").getJSONArray("chats").length():0;
        return desktop.summary()+"\n\nAlso replaces saved presets ("+collection.getJSONArray("entries").length()+"), Nota conversations ("+
            chats+"), the Nota draft, feed and card content, selected card photos ("+photos.size()+"), the scene-creator draft and "+(savedScenes.size()+(desktop.scene==null?0:1))+" saved scenes.";
    }
    static JSONObject json(File dir,String name,int limit)throws Exception {
        try(InputStream in=new FileInputStream(new File(dir,name))){
            return new JSONObject(new String(WallpaperStore.read(in,limit),StandardCharsets.UTF_8));
        }
    }
    private static void json(File dir,String name,JSONObject value)throws IOException {
        Files.write(new File(dir,name).toPath(),value.toString().getBytes(StandardCharsets.UTF_8));
    }
    private static boolean savedSceneMember(String name){
        return name.length()==47&&name.startsWith("scene-")&&name.endsWith(".json")&&SceneShelf.validId(name.substring(6,42));
    }
    private static int limit(String name)throws IOException {
        if(savedSceneMember(name))return LayeredScene.MAX_BYTES;
        if(name.matches("photo-[0-3]"))return 64*MB;
        if(name.equals("desktop.json")||name.equals("content.json")||name.matches("preset-([0-9]|1[0-2])\\.json"))return 16*MB;
        if(name.equals("draft.json"))return LayeredScene.MAX_BYTES;
        if(name.matches("[0-9a-f]{64}\\.png"))return WallpaperStore.MAX_BYTES;
        if(name.equals("manifest.json"))return MB;
        throw new IOException("Unexpected archive member");
    }
    static String transfer(InputStream in,OutputStream out,long limit)throws Exception {
        if(in==null)throw new IOException("File unavailable");
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        byte[] buffer=new byte[32768];long size=0;int n;
        while((n=in.read(buffer))!=-1){
            size+=n;if(size>limit)throw new IOException("Backup exceeds its size limit");
            digest.update(buffer,0,n);if(out!=null)out.write(buffer,0,n);
        }
        StringBuilder hash=new StringBuilder();for(byte b:digest.digest())hash.append(String.format(Locale.ROOT,"%02x",b&255));
        return hash.toString();
    }
    static String check(InputStream in)throws Exception {return transfer(in,null,MAX_TOTAL+MB);}
    static DesktopArchive capture(Context c,SettingsModel model,JSONObject layout)throws Exception {
        File dir=Files.createTempDirectory(c.getCacheDir().toPath(),"nth-backup-").toFile();
        try{
            json(dir,"desktop.json",layout);
            JSONObject shared=BackupContent.capture(c,model.store);
            shared.put("presets",new DesktopPresets(c).exportTo(dir));
            JSONArray uris=new JSONArray(model.store.preferences.getString("card_photo_uris","[]"));
            if(uris.length()>4)throw new IOException("Too many card photos");
            for(int i=0;i<uris.length();i++)try(InputStream in=c.getContentResolver().openInputStream(Uri.parse(uris.getString(i)));
                                                OutputStream out=new FileOutputStream(new File(dir,"photo-"+i))){
                transfer(in,out,limit("photo-"+i));
            }catch(Exception e){throw new IOException("Card photo "+(i+1)+" could not be copied. Choose the photo again and retry.",e);}
            shared.put("savedSceneCollection",true);
            String selected=layout.has("customScene")?layout.getJSONObject("customScene").optString("sceneId",SceneShelf.ORIGINAL):"";
            for(File saved:SceneShelf.stored(c)){
                if(saved.getName().equals(selected+".json"))continue;
                Files.copy(saved.toPath(),new File(dir,"scene-"+saved.getName()).toPath());
            }
            json(dir,"content.json",shared.put("photos",uris.length()));
            LayeredScene.Document draft=LayeredScene.read(c,true);if(draft!=null)json(dir,"draft.json",draft.json());
            File[] icons=new File(c.getFilesDir(),"shortcut-icons").listFiles();
            if(icons!=null)for(File icon:icons)if(icon.getName().matches("[0-9a-f]{64}\\.png")){
                try(InputStream in=new FileInputStream(icon);OutputStream out=new FileOutputStream(new File(dir,icon.getName()))){transfer(in,out,limit(icon.getName()));}
            }
            JSONObject files=new JSONObject();long total=0;
            for(File file:Objects.requireNonNull(dir.listFiles())){
                total+=file.length();if(total>MAX_TOTAL||files.length()>=4096)throw new IOException("Backup too large");
                try(InputStream in=new FileInputStream(file)){files.put(file.getName(),transfer(in,null,limit(file.getName())));}
            }
            JSONObject manifest=new JSONObject().put("format","nth-desktop-3d").put("version",5).put("files",files);
            json(dir,"manifest.json",manifest);
            return new DesktopArchive(c,model,dir,manifest,layout);
        }catch(Exception e){delete(dir);throw e;}
    }
    void write(OutputStream target)throws Exception {
        if(target==null)throw new IOException("Destination unavailable");
        try(ZipOutputStream out=new ZipOutputStream(new BufferedOutputStream(target))){
            List<String> names=new ArrayList<>();hashes.keys().forEachRemaining(names::add);names.add("manifest.json");
            for(String name:names){
                out.putNextEntry(new ZipEntry(name));
                Files.copy(new File(directory,name).toPath(),out);
                out.closeEntry();
            }
        }
    }
    static DesktopArchive read(Context c,SettingsModel model,InputStream source)throws Exception {
        if(source==null)throw new IOException("Backup unavailable");
        File dir=Files.createTempDirectory(c.getCacheDir().toPath(),"nth-restore-").toFile();
        try(BufferedInputStream input=new BufferedInputStream(source)){
            input.mark(2);int first=input.read(),second=input.read();input.reset();
            if(first!='P'||second!='K'){
                JSONObject old=new JSONObject(new String(WallpaperStore.read(input,DesktopBackup.MAX_BYTES),StandardCharsets.UTF_8));
                return new DesktopArchive(c,model,dir,null,old);
            }
            File archive=new File(dir,"input.zip");
            try(OutputStream out=new FileOutputStream(archive)){transfer(input,out,MAX_TOTAL+MB);}
            try(ZipFile zip=new ZipFile(archive)){
                long remaining=MAX_TOTAL;
                Set<String> seen=new HashSet<>();
                Map<String,String> sums=new HashMap<>();
                Enumeration<? extends ZipEntry> entries=zip.entries();
                while(entries.hasMoreElements()){
                    ZipEntry entry=entries.nextElement();String name=entry.getName();
                    int max=limit(name);
                    if(!seen.add(name)||seen.size()>4097||entry.getSize()<0||entry.getSize()>Math.min(remaining,max))
                        throw new IOException("Invalid backup member");
                    File file=new File(dir,name);
                    try(InputStream in=zip.getInputStream(entry);OutputStream out=new FileOutputStream(file)){
                        sums.put(name,transfer(in,out,Math.min(remaining,max)));
                    }
                    remaining-=file.length();
                }
                JSONObject manifest=json(dir,"manifest.json",MB),files=manifest.getJSONObject("files");
                sums.remove("manifest.json");
                if(files.length()!=sums.size())throw new IOException("Incomplete backup");
                for(Map.Entry<String,String> item:sums.entrySet())if(!item.getValue().equals(files.getString(item.getKey())))throw new IOException("Damaged backup member");
                return new DesktopArchive(c,model,dir,manifest,json(dir,"desktop.json",DesktopBackup.MAX_BYTES));
            }finally{archive.delete();}
        }catch(Exception e){delete(dir);throw e;}
    }
    JSONObject bindings(Context c)throws Exception {
        Set<Integer> widgets=new HashSet<>();
        Set<String> shortcuts=new HashSet<>();
        if(desktop.origin.equals(DesktopBackup.install(c)))for(int i=0;i<desktop.widgets.length();i++){
            int id=desktop.widgets.getJSONObject(i).getInt("id");if(id>=0)widgets.add(id);
        }
        for(List<LauncherStore.Item> page:desktop.pages)for(LauncherStore.Item item:page)collectShortcuts(item,shortcuts);
        for(int i=0;i<desktop.dock.length();i++){
            JSONObject item=desktop.dock.getJSONObject(i).optJSONObject("item");
            if(item!=null)collectShortcuts(LauncherStore.Item.read(item,0),shortcuts);
        }
        JSONArray presets=new JSONArray(collection.getJSONArray("entries").toString());
        if(collection.has("undo"))presets.put(collection.getJSONObject("undo"));
        for(int i=0;i<presets.length();i++){
            JSONObject entry=presets.getJSONObject(i);
            JSONArray ids=entry.getJSONArray("widgetIds"),keys=entry.getJSONArray("shortcutKeys");
            for(int n=0;n<ids.length();n++)widgets.add(ids.getInt(n));
            for(int n=0;n<keys.length();n++)shortcuts.add(keys.getString(n));
        }
        return new JSONObject().put("widgetIds",new JSONArray(widgets)).put("shortcutKeys",new JSONArray(shortcuts));
    }
    private static void collectShortcuts(LauncherStore.Item item,Set<String> keys){
        if(PinnedShortcuts.isShortcut(item))keys.add(item.key);
        for(LauncherStore.Item child:item.children)collectShortcuts(child,keys);
    }
    void apply(Context c,SettingsModel model,JSONObject hold)throws Exception {
        if(!full())throw new IllegalStateException("Expected full archive");
        File photoDir=CardPhotoProvider.directory(c),iconDir=new File(c.getFilesDir(),"shortcut-icons");
        Files.createDirectories(photoDir.toPath());Files.createDirectories(iconDir.toPath());
        JSONArray uris=new JSONArray();
        for(int i=0;i<photos.size();i++){
            String hash=photos.get(i);copy(new File(directory,"photo-"+i),new File(photoDir,hash));
            uris.put(CardPhotoProvider.uri(c,hash).toString());
        }
        for(String icon:icons)copy(new File(directory,icon),new File(iconDir,icon));
        LayeredScene.write(c,draft,true);
        Set<Integer> previousWidgets=new HashSet<>();
        for(Map.Entry<String,?> pref:model.store.preferences.getAll().entrySet())if(pref.getKey().startsWith("widget_ids_page_"))
            for(String raw:pref.getValue().toString().split(","))try{previousWidgets.add(Integer.parseInt(raw));}catch(NumberFormatException ignored){}
        for(DockStore.Slot slot:model.store.dock.slots)if(slot.widgetId>=0)previousWidgets.add(slot.widgetId);
        new DesktopPresets(c).replaceCollection(directory,collection,hold,previousWidgets);
        BackupContent.apply(c,model.store,content,uris);
        desktop.apply(c,model,true,false);
        if(content.optBoolean("savedSceneCollection")||!savedScenes.isEmpty()){
            Files.createDirectories(SceneShelf.directory(c).toPath());
            for(String key:savedScenes)copy(new File(directory,"scene-"+key+".json"),SceneShelf.file(c,key));
            for(File old:SceneShelf.stored(c))if(!savedScenes.contains(old.getName().substring(0,36)))new AtomicFile(old).delete();
        }
        for(File old:Objects.requireNonNull(photoDir.listFiles()))if(!photos.contains(old.getName()))old.delete();
        for(File old:Objects.requireNonNull(iconDir.listFiles()))if(old.getName().matches("[0-9a-f]{64}\\.png")&&!icons.contains(old.getName()))old.delete();
    }
    private static void copy(File source,File target)throws IOException {
        AtomicFile atomic=new AtomicFile(target);
        FileOutputStream out=atomic.startWrite();
        try{Files.copy(source.toPath(),out);atomic.finishWrite(out);}
        catch(IOException error){atomic.failWrite(out);throw error;}
    }
    private static boolean stagingCleaned;
    static synchronized void cleanPreviousProcess(Context c){
        if(stagingCleaned)return;
        stagingCleaned=true;
        File[] dirs=c.getCacheDir().listFiles(f->f.isDirectory()&&
            (f.getName().startsWith("nth-backup-")||f.getName().startsWith("nth-restore-")));
        if(dirs!=null)for(File dir:dirs)delete(dir);
    }
    private static void delete(File dir){
        File[] files=dir.listFiles();if(files!=null)for(File file:files)file.delete();
        dir.delete();
    }
    @Override public void close(){delete(directory);}
}
