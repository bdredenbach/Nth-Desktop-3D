package com.nth.desktop3d;

import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/** Preserve the entire previous setup until every part of an import has committed. */
final class RestoreJournal {
    private static final Object LOCK=new Object();
    private static File pending(Context c){return new File(c.getFilesDir(),"restore-pending.nth3dbackup");}
    static File undo(Context c){return new File(c.getFilesDir(),"restore-undo.nth3dbackup");}
    static SettingsModel model(Context c){return new SettingsModel(new LauncherStore(c),new CrystalPreferences(c),rebuild->{});}
    static void restore(Context c,DesktopArchive next,DesktopArchive before,boolean undoing)throws Exception {
        synchronized(LOCK){
            if(pending(c).exists())throw new IOException("A previous restore still needs recovery");
            org.json.JSONObject oldHold=new DesktopPresets(c).restoreHold();
            AtomicFile journal=new AtomicFile(new File(c.getFilesDir(),"restore-journal.tmp"));
            FileOutputStream out=journal.startWrite();
            try{
                // ZipOutputStream closes its destination. AtomicFile owns the underlying descriptor.
                before.write(new FilterOutputStream(out){@Override public void close()throws IOException{flush();}});
                journal.finishWrite(out);
            }catch(Exception e){journal.failWrite(out);throw e;}
            Files.move(journal.getBaseFile().toPath(),pending(c).toPath(),StandardCopyOption.ATOMIC_MOVE);
            try{
                next.apply(c,model(c),undoing?null:before.bindings(c));
                if(undoing){Files.deleteIfExists(undo(c).toPath());Files.deleteIfExists(pending(c).toPath());}
                else Files.move(pending(c).toPath(),undo(c).toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            }catch(Exception failure){
                before.apply(c,model(c),oldHold);
                Files.deleteIfExists(pending(c).toPath());
                throw failure;
            }
            try{new DesktopPresets(c).collectWidgets(new LauncherStore(c));}
            catch(Exception error){android.util.Log.w("NthBackup","Widget cleanup deferred",error);}
        }
    }
    static void recover(Context c)throws Exception {
        synchronized(LOCK){
            File pending=pending(c);
            if(!pending.isFile())return;
            SettingsModel model=model(c);
            try(DesktopArchive previous=DesktopArchive.read(c,model,new FileInputStream(pending))){
                org.json.JSONObject hold=null;
                if(undo(c).isFile())try(DesktopArchive prior=DesktopArchive.read(c,model,new FileInputStream(undo(c)))){
                    hold=prior.bindings(c);
                }
                previous.apply(c,model,hold);
            }
            new AtomicFile(pending).delete();
        }
    }
    private RestoreJournal(){}
}
