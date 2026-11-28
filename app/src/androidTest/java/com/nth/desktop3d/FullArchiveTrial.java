package com.nth.desktop3d;

import android.content.*;
import android.graphics.Bitmap;
import android.net.Uri;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.*;
import org.json.*;

/** Real archive bytes across separate stores, including older files, failed restores and Undo. */
public final class FullArchiveTrial {
    private static Context isolated(Context app,File files,String prefix){
        files.mkdirs();
        return new ContextWrapper(app){
            @Override public File getFilesDir(){return files;}
            @Override public SharedPreferences getSharedPreferences(String name,int mode){return app.getSharedPreferences(prefix+name,mode);}
        };
    }
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    private static DesktopArchive capture(Context c)throws Exception {
        SettingsModel m=RestoreJournal.model(c);
        return DesktopArchive.capture(c,m,DesktopBackup.capture(c,m));
    }
    public static void run(Context app)throws Exception {
        File root=Files.createTempDirectory(app.getCacheDir().toPath(),"transfer-test").toFile();
        String id=UUID.randomUUID().toString();
        Context src=isolated(app,new File(root,"source"),id+"s"),dst=isolated(app,new File(root,"target"),id+"t");
        File originalPhoto=new File(root,"chosen.png");
        Bitmap bitmap=Bitmap.createBitmap(16,12,Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(0xff2d86b0);
        try(FileOutputStream out=new FileOutputStream(originalPhoto)){bitmap.compress(Bitmap.CompressFormat.PNG,100,out);}
        finally{bitmap.recycle();}
        byte[] pixels=Files.readAllBytes(originalPhoto.toPath());
        try{
            SettingsModel source=RestoreJournal.model(src);LauncherStore store=source.store;
            store.page=1;store.setHomePage(2);source.set("drawer_scroll",1);
            LauncherStore.Item folder=new LauncherStore.Item("folder","Campaign");
            folder.children.add(new LauncherStore.Item("builtin:notes","Adventure notes"));
            store.pages.get(1).add(folder);
            LauncherStore.Item card=new LauncherStore.Item("card:reading","Reading");card.spans(3,4);store.pages.get(1).add(card);
            store.dock.item(4,folder);store.save();
            LayeredScene.Document draft=new LayeredScene.Document();draft.lightIntensity=.42f;LayeredScene.write(src,draft,true);
            LayeredScene.Document scene=LayeredScene.copy(draft);scene.lightIntensity=.75f;LayeredScene.write(src,scene,false);
            String bookmarks=new JSONArray().put(new JSONObject().put("title","Campaign notes").put("url","https://example.org/notes")).toString();
            JSONObject widget=new JSONObject().put("id",73).put("page",1).put("label","Fixture").put("provider","test.pkg/.Widget")
                .put("token","test-token").put("user",0).put("cell_x",1).put("cell_y",2).put("span_x",2).put("span_y",3).put("padding",true);
            store.preferences.edit().putString("note","A note").putString("nota_draft","An unsent question").putBoolean("nota_web_always",true)
                .putBoolean("cloud_ai",true).putString("card_weather_city","Buffalo").putBoolean("card_weather_fahrenheit",true)
                .putString("card_bookmarks",bookmarks).putString("card_photo_uris",new JSONArray().put(Uri.fromFile(originalPhoto).toString()).toString())
                .putString("restore_widgets",new JSONArray().put(widget).toString()).commit();
            NotaConversation chats=new NotaConversation("");chats.append("One",LiveAnswer.plain("First answer","AI answer"),true);
            chats.newChat();chats.append("Two",LiveAnswer.plain("Second answer","Local"),false);
            src.getSharedPreferences("nota_conversations",0).edit().putString("document",chats.save()).commit();
            FeedRepository feed=new FeedRepository(src);feed.saved.add(new FeedParser.Entry("Astera","https://example.org/a","Summary","My news","Personal",1));
            feed.interests.add("Science");feed.save();
            JSONObject layout=DesktopBackup.capture(src,source);
            DesktopPresets presets=new DesktopPresets(src);
            presets.save("Campaign night",null,new DesktopPresets.Snapshot(layout,source));
            File archive=new File(root,"transfer.nth3dbackup");
            try(DesktopArchive captured=capture(src);OutputStream out=new FileOutputStream(archive)){captured.write(out);}
            check(originalPhoto.delete(),"Original external photo still exists");
            SettingsModel target=RestoreJournal.model(dst);
            target.store.preferences.edit().putString("nota_draft","Before restore").commit();
            DesktopPresets local=new DesktopPresets(dst);
            local.save("Old preset",null,new DesktopPresets.Snapshot(DesktopBackup.capture(dst,target),target));
            try(DesktopArchive damagedStage=DesktopArchive.read(dst,target,new FileInputStream(archive));DesktopArchive before=capture(dst)){
                // Simulate loss of staging storage after validation, during a multi-file restore.
                check(new File(damagedStage.directory,"ready-0").delete(),"Could not inject a write failure");
                boolean failed=false;
                try{RestoreJournal.restore(dst,damagedStage,before,false);}catch(IOException expected){failed=true;}
                check(failed&&local.list().entries.get(0).name.equals("Old preset")&&LayeredScene.read(dst,true)==null&&
                    "Before restore".equals(target.store.preferences.getString("nota_draft","")),"Partial restore was not rolled back");
            }
            try(DesktopArchive next=DesktopArchive.read(dst,target,new FileInputStream(archive));DesktopArchive before=capture(dst)){
                check(next.full()&&next.summary().contains("Nota conversations (2)"),"Missing preview counts");
                RestoreJournal.restore(dst,next,before,false);
            }
            SettingsModel fresh=RestoreJournal.model(dst);SharedPreferences p=fresh.store.preferences;
            check(fresh.store.page==1&&fresh.store.homePage()==2&&fresh.value("drawer_scroll")==1,"Page or drawer mode lost");
            check(fresh.store.pages.get(1).stream().anyMatch(x->x.id.equals(folder.id)&&x.children.size()==1),"Folder identities or contents lost");
            check(fresh.store.pages.get(1).stream().anyMatch(x->x.card()&&x.spanX()==3&&x.spanY()==4),"Card spans lost");
            check(fresh.store.dock.slots.get(4).item.children.size()==1,"Dock folder lost");
            check("An unsent question".equals(p.getString("nota_draft",""))&&p.getBoolean("nota_web_always",false),"Nota draft or web preference lost");
            check(!p.getBoolean("cloud_ai",false)&&!p.getBoolean("nota_chat_consent",false),"Foreign cloud consent applied");
            check(dst.getSharedPreferences("nota_conversations",0).getString("document","").equals(chats.save()),"Conversation order or selection lost");
            check(p.getString("card_bookmarks","").equals(bookmarks)&&p.getString("card_weather_city","").equals("Buffalo")&&p.getBoolean("card_weather_fahrenheit",false),"Reading or weather card data lost");
            check(new FeedRepository(dst).saved.size()==1&&new FeedRepository(dst).interests.contains("Science"),"Feed state lost");
            Uri restored=Uri.parse(new JSONArray(p.getString("card_photo_uris","[]")).getString(0));
            check(restored.equals(CardPhotoProvider.uri(dst,DesktopBackup.digest(pixels))),"Card photo still uses the old URI");
            check(Arrays.equals(pixels,Files.readAllBytes(new File(CardPhotoProvider.directory(dst),restored.getLastPathSegment()).toPath())),"Photo bytes changed");
            check(LayeredScene.read(dst,true).lightIntensity==.42f&&LayeredScene.read(dst,false).lightIntensity==.75f,"Scene draft and current scene did not round-trip");
            DesktopPresets.Entry entry=local.list().entries.get(0);
            check(entry.name.equals("Campaign night")&&local.prepare(entry.id,fresh).pages.get(1).stream().anyMatch(x->x.id.equals(folder.id)),"Named preset not usable after transfer");
            check(entry.json.getJSONArray("widgetIds").length()==0,"Foreign widget ID became a local cleanup candidate");
            JSONObject pending=new JSONArray(p.getString("restore_widgets","[]")).getJSONObject(0);
            check(pending.getInt("id")==-1&&pending.getInt("page")==1&&pending.getInt("span_y")==3,"Widget needs the original placement and fresh binding");
            try(DesktopArchive old=DesktopArchive.read(dst,fresh,new ByteArrayInputStream(layout.toString().getBytes("UTF-8")))){
                check(!old.full()&&old.desktop!=null,"Legacy desktop file rejected");
            }
            File pendingFile=new File(dst.getFilesDir(),"restore-pending.nth3dbackup");
            Files.copy(RestoreJournal.undo(dst).toPath(),pendingFile.toPath());
            RestoreJournal.recover(dst);
            check("Before restore".equals(p.getString("nota_draft",""))&&local.list().entries.get(0).name.equals("Old preset"),"Interrupted restore did not recover");
            try(DesktopArchive next=DesktopArchive.read(dst,fresh,new FileInputStream(archive));DesktopArchive before=capture(dst)){
                RestoreJournal.restore(dst,next,before,false);
            }
            // Capture needs a working reader for restored photos; this isolated target has its own files root.
            try(DesktopArchive previous=DesktopArchive.read(dst,fresh,new FileInputStream(RestoreJournal.undo(dst)));
                DesktopArchive current=DesktopArchive.read(dst,fresh,new FileInputStream(archive))){
                RestoreJournal.restore(dst,previous,current,true);
            }
            check(!RestoreJournal.undo(dst).exists()&&"Before restore".equals(p.getString("nota_draft",""))&&
                local.list().entries.get(0).name.equals("Old preset")&&new FeedRepository(dst).saved.isEmpty(),"Full Undo lost previous state");
            ByteArrayOutputStream damaged=new ByteArrayOutputStream();
            try(ZipInputStream in=new ZipInputStream(new FileInputStream(archive));ZipOutputStream out=new ZipOutputStream(damaged)){
                ZipEntry member;while((member=in.getNextEntry())!=null){
                    out.putNextEntry(new ZipEntry(member.getName()));
                    if(member.getName().equals("content.json"))out.write("{}".getBytes("UTF-8"));
                    else{byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);}
                    out.closeEntry();
                }
            }
            boolean rejected=false;
            try(DesktopArchive ignored=DesktopArchive.read(dst,fresh,new ByteArrayInputStream(damaged.toByteArray()))){}
            catch(IOException expected){rejected=true;}
            check(rejected&&"Before restore".equals(p.getString("nota_draft","")),"Corrupt member changed the active desktop");
        }finally{
            for(Context c:new Context[]{src,dst})for(String name:new String[]{"desktop3d","desktop3d_crystal","nota_conversations","nth_native_feed"})
                c.getSharedPreferences(name,0).edit().clear().commit();
            try(java.util.stream.Stream<java.nio.file.Path> paths=Files.walk(root.toPath())){
                paths.sorted(Comparator.reverseOrder()).forEach(path->path.toFile().delete());
            }
        }
    }
    private FullArchiveTrial(){}
}
