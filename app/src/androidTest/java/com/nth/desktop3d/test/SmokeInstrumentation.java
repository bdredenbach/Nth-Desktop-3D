package com.nth.desktop3d.test;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.TextView;
import com.nth.desktop3d.MainActivity;
import java.util.concurrent.atomic.AtomicReference;

/** Real Android integration test without a third-party runtime test framework. */
public final class SmokeInstrumentation extends Instrumentation {
    private MainActivity activity;
    private String outputDirectory;
    private boolean polishOnly;private String phase="";
    @Override public void onCreate(Bundle args){super.onCreate(args);outputDirectory=args==null?null:args.getString("additionalTestOutputDir");phase=args==null?"":args.getString("phase","");polishOnly="polish".equals(phase);start();}
    private Bundle status(){Bundle b=new Bundle();b.putString("id","InstrumentationTestRunner");b.putInt("numtests",1);b.putInt("current",1);b.putString("class","com.nth.desktop3d.LauncherSmoke");b.putString("test","scenesMenusPersistenceAndLandscape");return b;}
    private MainActivity launchDesktop(){
        ActivityMonitor monitor=addMonitor(MainActivity.class.getName(),null,false);
        try{
            getTargetContext().startActivity(new Intent(getTargetContext(),MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            MainActivity first=(MainActivity)monitor.waitForActivityWithTimeout(25000);
            check(first!=null,"Cold launch timed out");
            // A newly booted image can apply its dynamic color overlay and recreate
            // Home before the first frame. Keep watching through startup so the
            // suite never receives a detached desktop from the original Activity.
            idle(1200);
            AtomicReference<MainActivity> ready=new AtomicReference<>();
            long deadline=SystemClock.uptimeMillis()+15000;
            do{
                main(()->{
                    MainActivity latest=(MainActivity)monitor.getLastActivity();
                    MainActivity current=latest==null?first:latest;
                    if(current.isDestroyed() || current.isFinishing())return;
                    View decor=current.getWindow().getDecorView();
                    if(decor.isAttachedToWindow() && decor.isLaidOut())ready.set(current);
                });
                if(ready.get()!=null){
                    if(ready.get()!=first)android.util.Log.i("NthSmoke","Following recreated Home at startup");
                    return ready.get();
                }
                SystemClock.sleep(100);
            }while(SystemClock.uptimeMillis()<deadline);
            throw new AssertionError("No attached launcher window after startup");
        }finally{removeMonitor(monitor);}
    }
    @Override public void onStart(){
        Bundle s=status();sendStatus(1,s);android.util.Log.i("NthSmoke","Starting suite: "+(phase.isEmpty()?"full":phase));
        try{
            if(phase.equals("transfer")){com.nth.desktop3d.FullArchiveTrial.run(getTargetContext());passed(s,"Full archive transfer, Undo, crash recovery, legacy and corruption checks passed.");return;}
            if(phase.startsWith("compat_")){replacementCheck();return;}
            android.accessibilityservice.AccessibilityServiceInfo accessibility=getUiAutomation().getServiceInfo();
            accessibility.flags|=android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS|android.accessibilityservice.AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS;
            getUiAutomation().setServiceInfo(accessibility);
            // Quickstep is not the app under test; keep it from owning Home/recents input.
            shell("cmd package set-home-activity com.nth.desktop3d/.MainActivity");
            // Android 11 can leave a null Home stack after force-stop; keep its launcher alive.
            if(android.os.Build.VERSION.SDK_INT>=31)shell("am force-stop com.android.launcher3");
            // Restore a populated desktop before the first Activity measure: this crashed in 0.1.0.
            com.nth.desktop3d.LauncherStore restored=new com.nth.desktop3d.LauncherStore(getTargetContext());
            restored.page=0;restored.mode=0;
            while(restored.pages.get(0).size()<24)restored.pages.get(0).add(new com.nth.desktop3d.LauncherStore.Item("builtin:notes","Restored "+restored.pages.get(0).size()));
            restored.preferences.edit().putBoolean("appsSeeded",true).putBoolean("welcomed",true).commit();restored.save();
            // These existing integration suites simulate a consenting adult on a test profile.
            // The live suite separately verifies unknown, child, teen and revoked states.
            if(phase.startsWith("nota")||phase.equals("live"))
                restored.preferences.edit().putInt("nota_cloud_audience_v1",3).putBoolean("nota_cloud_consent_v1",true).commit();
            activity=launchDesktop();
            if(phase.equals("backup_ui")){
                new com.nth.desktop3d.Crystal075Smoke(this,activity,outputDirectory).drawer();
                new com.nth.desktop3d.Backup077Smoke(this,activity,outputDirectory).run();
                passed(s,"Drawer controls and the native export, preview, cancellation and restore flows passed.");return;
            }
            if(phase.equals("folders")){new com.nth.desktop3d.DockFolderMoveSmoke(this,activity,outputDirectory).run();new com.nth.desktop3d.DesktopSubgridSmoke(this,activity,outputDirectory).run();com.nth.desktop3d.LauncherImportChecks.run(getTargetContext());com.nth.desktop3d.FolderBatchChecks.run(getTargetContext());new com.nth.desktop3d.PhysicalFolders090Smoke(this,activity).run();passed(s,"Fresh defaults, Look & feel placement, native folder controls, reverse close, interruption and reduced motion checks passed.");return;}
            if(phase.equals("nota_disconnected") || phase.equals("nota_restart")){
                com.nth.desktop3d.Nota096Smoke checks=new com.nth.desktop3d.Nota096Smoke(this,activity,outputDirectory);
                if(phase.equals("nota_restart"))checks.checkRestartAfterDelete();
                else checks.disconnectedHelp();
                passed(s,"Launcher help acceptance passed for "+phase+".");return;
            }
            if(phase.equals("nota_device")){
                new com.nth.desktop3d.Nota096Smoke(this,activity,outputDirectory).deviceConversations();
                passed(s,"Android device conversations passed on API "+android.os.Build.VERSION.SDK_INT+".");return;
            }
            if(phase.equals("nota_threads_novice")||phase.equals("nota_threads_intermediate")){
                new com.nth.desktop3d.Nota096Smoke(this,activity,outputDirectory).multiTurn(phase.equals("nota_threads_novice"));
                passed(s,"Multi-turn composer, setting changes, undo and context passed with cloud off and on.");return;
            }
            if(phase.equals("nota_intermediate")){new com.nth.desktop3d.Nota096Smoke(this,activity,outputDirectory).intermediateBarrage();passed(s,"Scoped commands, previews and clarification passed with cloud off and on.");return;}
            if(phase.equals("nota_novice")){new com.nth.desktop3d.Nota096Smoke(this,activity,outputDirectory).noviceBarrage();passed(s,"Plain-language launcher requests passed.");return;}
            if(phase.equals("nota_offline")){new com.nth.desktop3d.Nota096Smoke(this,activity,outputDirectory).offlineBarrage();passed(s,"Offline and online question regression passed.");return;}
            if(phase.equals("nota_clarify")){new com.nth.desktop3d.Nota096Smoke(this,activity,outputDirectory).clarification();passed(s,"Clarification checks passed.");return;}
            if(phase.equals("nota")){new com.nth.desktop3d.Nota096Smoke(this,activity,outputDirectory).run();passed(s,"Conversation persistence, bounded history, local/cloud isolation, source links, keyboard, rotation and opt-out cancellation passed.");return;}
            if(phase.equals("live")){new com.nth.desktop3d.LiveQuestions095Smoke(this,activity,outputDirectory).run();passed(s,"Opt-in live schedules, exact source quotes, ambiguity/staleness/refusal, source links and in-flight cancellation checks passed.");return;}
            if(phase.equals("adaptive")){new com.nth.desktop3d.ResponsiveSearch094Smoke(this,activity,outputDirectory).run();passed(s,"Responsive card sizing, complete Notes, wrapping actions, photo framing and local settings/note/folder/Nota search navigation passed.");return;}
            if(phase.equals("drawer")){new com.nth.desktop3d.DrawerDiscover093Smoke(this,activity,outputDirectory).run();passed(s,"Horizontal native drawer paging, search reset, accessibility, vertical fallback and separate-UID silent binding recovery passed.");return;}
            if(phase.equals("placement")){new com.nth.desktop3d.CardsPlacement093Smoke(this,activity,outputDirectory).run();passed(s,"Native drawer-card drag, edge paging/cancellation, automatic overflow, None icon shape, app resize/tap/revert and geometry backup checks passed.");return;}
            if(phase.equals("packs")){new com.nth.desktop3d.ScenePacks093Smoke(this,activity,outputDirectory).run();passed(s,"Scene motion pixels/freeze, adjustable lighting, pack validation, legacy scenes and native document export/import/cancel/draft controls passed.");return;}
            if(phase.equals("cards")){new com.nth.desktop3d.CardsShuffle092Smoke(this,activity,outputDirectory).run();passed(s,"Desktop card placement, note actions, native drag/resize, page lifecycle, backup/preset geometry, shuffle selection, timing and pause rules passed.");return;}
            if(phase.equals("presets")){new com.nth.desktop3d.DesktopPresets091Smoke(this,activity,outputDirectory).run();passed(s,"Preset assets, widgets, shortcuts, integrity, capacity, native Save/Cancel/Apply/Undo, category ordering and lighting checks passed.");return;}
            if(phase.equals("setup_consent")){activity=new com.nth.desktop3d.Setup083Smoke(this,activity,outputDirectory).run();passed(s,"Setup and affirmative accessibility consent passed.");return;}
            if(phase.equals("anchors")){activity=new com.nth.desktop3d.AutoSort084Smoke(this,activity,outputDirectory).run();activity=new com.nth.desktop3d.Anchors082Smoke(this,activity,outputDirectory).run();activity=new com.nth.desktop3d.Setup083Smoke(this,activity,outputDirectory).run();passed(s,"Fixed icon centers, reachable folders, persistent setup and corner light-shaft checks passed.");return;}
            if(phase.equals("scene_saver")){
                new com.nth.desktop3d.Realism087Smoke(this,activity,outputDirectory).batterySaver();
                passed(s,"Pond, canopy and meadow continue animating under Battery Saver.");return;
            }
            if(phase.equals("nature")){
                new com.nth.desktop3d.Realism087Smoke(this,activity,outputDirectory).nature();
                passed(s,"Eight scenes passed rendering, tilt, freeze, rotation, persistence, gallery and backup checks.");return;
            }
            if(phase.equals("realism")){new com.nth.desktop3d.SceneLighting089Smoke(this,activity).run();new com.nth.desktop3d.Discover085Smoke(this,activity,outputDirectory).run();new com.nth.desktop3d.Realism087Smoke(this,activity,outputDirectory).run();passed(s,"Photographic planet, aurora, optical glasses, asteroids, aquatic bank switching, motion, pause, rotation, backups and descriptorless Discover checks passed.");return;}
            if(phase.equals("interaction")){new com.nth.desktop3d.Interaction081Smoke(this,activity,outputDirectory).run();new com.nth.desktop3d.Polish074Smoke(this,activity,outputDirectory).run();passed(s,"Dock-aware fading, contextual surfaces, signed padding and native folder flick checks passed.");return;}
            if(phase.equals("crystal")){com.nth.desktop3d.FullArchiveTrial.run(getTargetContext());activity=new com.nth.desktop3d.DockSizing080Smoke(this,activity,outputDirectory).run();new com.nth.desktop3d.ScenesDock079Smoke(this,activity,outputDirectory).run();new com.nth.desktop3d.AquaticLight078Smoke(this,activity,outputDirectory).run();new com.nth.desktop3d.SceneCreator078Smoke(this,activity,outputDirectory).run();new com.nth.desktop3d.Backup077Smoke(this,activity,outputDirectory).run();new com.nth.desktop3d.Discover077Smoke(this,activity).run();new com.nth.desktop3d.Crystal075Smoke(this,activity,outputDirectory).run();new com.nth.desktop3d.Aquatic076Smoke(this,activity,outputDirectory).run();passed(s,"Crystal, aquatic, backup/reinstall, wallpaper and Discover update-repair checks passed.");return;}
            if(phase.equals("workspace")){new com.nth.desktop3d.Launcher070Smoke(this,activity,outputDirectory).run();s.putString("stream","Workspace interaction checks passed.\n");sendStatus(0,s);Bundle result=new Bundle();result.putString("stream","OK (workspace integration test)\n");finish(Activity.RESULT_OK,result);return;}
            if(polishOnly){new PolishSmoke(this,activity,outputDirectory).run();new com.nth.desktop3d.FeedSmoke(this,activity,outputDirectory).run();new com.nth.desktop3d.DiscoverSmoke(this,activity,outputDirectory).run();s.putString("stream","Native feed refresh, offline cache, sources, interests, saved stories, internal reader, settings, card data and overlay checks passed.\n");sendStatus(0,s);Bundle result=new Bundle();result.putString("stream","OK (1 focused integration test)\n");finish(Activity.RESULT_OK,result);return;}
            if(phase.equals("settings")){
                // A saved user note is the settings-only fixture. The core suite
                // separately verifies creating and reopening it through the UI.
                check(getTargetContext().getSharedPreferences("desktop3d",0).edit().putString("note","3D persistence smoke test").commit(),"Could not seed the saved note");
                activity=new SettingsSmoke(this,activity,outputDirectory).run();new com.nth.desktop3d.Polish073Smoke(this,activity,outputDirectory).run();new com.nth.desktop3d.Polish074Smoke(this,activity,outputDirectory).run();
                passed(s,"Settings preview, Nota, Undo, rotation, persistence and document backup checks passed.");return;
            }
            if(phase.equals("widgets")){
                new WidgetSmoke(this,activity,outputDirectory).run();
                passed(s,"Cross-process widget content, placement, padding, resize, lifecycle, rotation and pinned shortcut checks passed.");return;
            }
            assertRestoredGrid();capture("restored-desktop");
            ActivityMonitor monitor=addMonitor(MainActivity.class.getName(),null,false);main(()->activity.recreate());
            activity=(MainActivity)monitor.waitForActivityWithTimeout(25000);removeMonitor(monitor);check(activity!=null,"Activity recreation timed out");idle(700);assertRestoredGrid();
            optionalButton("Explore the desktop");idle(400);
            for(String name:com.nth.desktop3d.LauncherStore.MODES){
                invoke("showModes");clickScene(name);idle(400);
                check(getTargetContext().getSharedPreferences("desktop3d",0).getInt("mode",-1)==java.util.Arrays.asList(com.nth.desktop3d.LauncherStore.MODES).indexOf(name),"Scene mode not saved: "+name);
                capture(name.replace(' ','-'));
            }
            openBuiltin("Calculator");
            for(String key:new String[]{"2","×","(","3","+","4",")","="})clickButton(key);
            check(find(v->v instanceof TextView&&"14".contentEquals(((TextView)v).getText()))!=null,"Calculator did not return 14");back();
            openBuiltin("Nth Notes");main(()->{EditText e=(EditText)find(v->v instanceof EditText);check(e!=null,"Notes editor missing");e.setText("3D persistence smoke test");});back();
            openBuiltin("Nth Notes");check(find(v->v instanceof EditText&&((EditText)v).getText().toString().contains("persistence smoke test"))!=null,"Note did not persist");back();
            main(()->{View tile=find(v->android.text.TextUtils.equals("Nth Notes",v.getContentDescription()));check(tile!=null,"Desktop Notes shortcut missing");tile.performLongClick();});idle(400);
            check(find(v->v instanceof Button&&"Rename shortcut".contentEquals(((Button)v).getText()))!=null,"Long press did not open shortcut actions");back();
            int before=getTargetContext().getSharedPreferences("desktop3d",0).getInt("page",0);
            page(1);idle(650);
            check(getTargetContext().getSharedPreferences("desktop3d",0).getInt("page",0)==(before+1)%3,"Desktop did not advance");page(-1);idle(650);
            main(()->activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE));idle(1400);
            main(()->{View content=activity.findViewById(android.R.id.content);check(content.getWidth()>content.getHeight(),"Landscape did not apply");});
            assertRestoredGrid();capture("landscape");
            invoke("showControls");check(find(v->v instanceof Button&&"Internet".contentEquals(((Button)v).getText()))!=null,"Device flyout missing");back();
            main(()->activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT));idle(900);
            if(phase.equals("core")){
                passed(s,"Restored grid, recreation, all seven scenes, tools, notes, shortcut menu, paging, landscape and device controls passed.");return;
            }
            activity=new SettingsSmoke(this,activity,outputDirectory).run();
            // All seven scenes and their screenshots were verified above. Keep
            // unrelated native control checks off the software GPU's Pond load.
            main(()->{try{java.lang.reflect.Field f=MainActivity.class.getDeclaredField("store");f.setAccessible(true);com.nth.desktop3d.LauncherStore controls=(com.nth.desktop3d.LauncherStore)f.get(activity);controls.mode=0;controls.ambient=false;controls.save();java.lang.reflect.Method apply=MainActivity.class.getDeclaredMethod("applySettings",boolean.class);apply.setAccessible(true);apply.invoke(activity,true);}catch(Exception e){throw new AssertionError(e);}});
            new PolishSmoke(this,activity,outputDirectory).run();new com.nth.desktop3d.FeedSmoke(this,activity,outputDirectory).run();new com.nth.desktop3d.DiscoverSmoke(this,activity,outputDirectory).run();new com.nth.desktop3d.Launcher070Smoke(this,activity,outputDirectory).run();
            new WidgetSmoke(this,activity,outputDirectory).run();
            s.putString("stream","Cold restored grid (24 shortcuts), Activity recreation, all scenes, tools, gestures, landscape and device flyout passed. Separate-UID widget content, live updates, native drag/reflow, resize, app/folder collision, rejected widget overlap, configuration save/cancel, pause/resume, recreation, rotation and removal passed. Preview gallery, browser-style pin confirmation/cancellation, shortcut target/name/icon persistence, folder copies, removal and ordinary app placement passed. Live settings preview, Nota commands/Undo, adaptive opacity, document backups, fading viewport, one-line labels, crystal cards and cross-process Discover overlay passed.\n");sendStatus(0,s);
            Bundle result=new Bundle();result.putString("stream","OK (1 integration test)\n");finish(Activity.RESULT_OK,result);
        }catch(Throwable error){try{capture("failure");}catch(Throwable ignored){}s.putString("stack",android.util.Log.getStackTraceString(error));s.putString("stream",error.toString());sendStatus(-2,s);Bundle result=new Bundle();result.putString("shortMsg",error.toString());finish(Activity.RESULT_CANCELED,result);}
    }
    private void passed(Bundle status,String message){status.putString("stream",message+"\n");sendStatus(0,status);Bundle result=new Bundle();result.putString("stream","OK ("+phase+" integration test)\n");finish(Activity.RESULT_OK,result);}
    private void replacementCheck()throws Exception{
        android.content.SharedPreferences data=getTargetContext().getSharedPreferences("desktop3d",0),proof=getTargetContext().getSharedPreferences("discover_replace_check",0);
        if(phase.equals("compat_seed")){com.nth.desktop3d.LauncherStore saved=new com.nth.desktop3d.LauncherStore(getTargetContext());saved.pages.get(0).add(new com.nth.desktop3d.LauncherStore.Item("builtin:notes","Replacement proof"));saved.save();check(data.edit().putString("note","Saved note across release and Discover Test").commit(),"Could not seed a saved note");check(data.getString("layout","").contains("Replacement proof"),"Replacement proof layout was not stored");check(proof.edit().putString("token","same-app-kept-data").putString("layout",data.getString("layout","")).putString("note",data.getString("note","")).commit(),"Could not save replacement sentinel");}
        else{check(proof.getString("token","").equals("same-app-kept-data"),"In-place update lost preferences");check(proof.getString("layout","").equals(data.getString("layout","")),"In-place update changed desktop layout");check(proof.getString("note","").equals(data.getString("note","")),"In-place update changed notes");boolean debug=(getTargetContext().getApplicationInfo().flags&android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)!=0;check(debug==(phase.equals("compat_discover")||phase.equals("compat_google")),"Installed mode differs from the expected release/test mode");}
        Bundle result=new Bundle();result.putString("stream","OK (in-place replacement "+phase+")\n");finish(Activity.RESULT_OK,result);
    }
    private void assertRestoredGrid(){
        // App discovery can replace the initial tiles between the first draw and this check.
        long deadline=SystemClock.uptimeMillis()+15000;
        AtomicReference<String> pending=new AtomicReference<>();
        do {
            main(()->{
                ViewGroup stage=(ViewGroup)find(v->v.getClass().getSimpleName().equals("DesktopView"));
                java.util.ArrayList<View> shortcuts=new java.util.ArrayList<>();
                if(stage!=null) collectShortcuts(stage,shortcuts);
                pending.set("Restored desktop has "+shortcuts.size()+" of 24 shortcuts");
                if(shortcuts.size()!=24) return;
                for(View tile:shortcuts){
                    if(!tile.isLaidOut()||tile.isLayoutRequested()||tile.getWidth()==0||tile.getHeight()==0){
                        pending.set("Shortcut awaiting layout: "+tile.getTag()+" "+tile.getWidth()+"x"+tile.getHeight());
                        return;
                    }
                    check(tile.getTranslationX()>=0&&tile.getTranslationY()>=0,"Shortcut has negative position: "+tile.getTag());
                }
                pending.set(null);
            });
            if(pending.get()==null) return;
            SystemClock.sleep(50);
        } while(SystemClock.uptimeMillis()<deadline);
        throw new AssertionError(pending.get());
    }
    private void collectShortcuts(View view,java.util.List<View> result){
        if(view.getClass().getSimpleName().equals("IconTile"))result.add(view);
        if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++)collectShortcuts(group.getChildAt(i),result);
        }
    }
    private void clickScene(String name){main(()->{View v=find(x->x.getClass().getSimpleName().equals("SceneCard")&&x.getContentDescription()!=null&&x.getContentDescription().toString().startsWith(name));check(v!=null,"Scene missing: "+name);v.performClick();});idle(350);}
    private void openBuiltin(String label){
        invoke("showStart");capture("Start-menu");
        main(()->{EditText search=(EditText)find(v->v instanceof EditText);check(search!=null,"App search missing");search.setText(label);});idle(200);
        main(()->{GridView grid=(GridView)find(v->v instanceof GridView);check(grid!=null,"Drawer grid missing");View tile=find(v->label.contentEquals(java.util.Objects.toString(v.getContentDescription(),""))&&v.getClass().getSimpleName().equals("IconTile"));check(tile!=null,"Tool missing: "+label);tile.performClick();});idle(350);
    }
    private void invoke(String method){main(()->{try{java.lang.reflect.Method m=MainActivity.class.getDeclaredMethod(method);m.setAccessible(true);m.invoke(activity);}catch(Exception e){throw new AssertionError(e);}});idle(350);}
    private void page(int direction){main(()->{try{java.lang.reflect.Field f=MainActivity.class.getDeclaredField("desktop");f.setAccessible(true);Object desktop=f.get(activity);java.lang.reflect.Method m=desktop.getClass().getDeclaredMethod("changePage",int.class);m.setAccessible(true);m.invoke(desktop,direction);}catch(Exception e){throw new AssertionError(e);}});}
    private interface Match{boolean matches(View v);}
    private View find(Match m){return findIn(activity.getWindow().getDecorView(),m);}
    private View findIn(View v,Match m){if(v.getVisibility()!=View.VISIBLE)return null;if(m.matches(v))return v;if(v instanceof ViewGroup){ViewGroup group=(ViewGroup)v;for(int i=group.getChildCount()-1;i>=0;i--){View found=findIn(group.getChildAt(i),m);if(found!=null)return found;}}return null;}
    private void clickButton(String text){main(()->{View v=find(x->x instanceof Button&&(((Button)x).getText().toString().equals(text)||((Button)x).getText().toString().equals("✓  "+text)));check(v!=null,"Button missing: "+text);v.performClick();});idle(350);}
    private void optionalButton(String text){main(()->{View v=find(x->x instanceof Button&&text.contentEquals(((Button)x).getText()));if(v!=null)v.performClick();});}
    private void clickDescription(String description,boolean required){main(()->{View v=find(x->android.text.TextUtils.equals(description,x.getContentDescription())||(x instanceof Button&&description.contentEquals(((Button)x).getText())));if(required)check(v!=null,"Control missing: "+description);if(v!=null)v.performClick();});idle(350);}
    private void capture(String name){android.util.Log.i("NthSmoke","Checkpoint: "+name);
        android.graphics.Bitmap bitmap=getUiAutomation().takeScreenshot();check(bitmap!=null,"Cannot capture Android screen");
        java.io.File directory=outputDirectory==null?new java.io.File(getTargetContext().getExternalFilesDir(null),"verification"):new java.io.File(outputDirectory);
        directory.mkdirs();try(java.io.FileOutputStream stream=new java.io.FileOutputStream(new java.io.File(directory,name+".png"))){bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,stream);}catch(java.io.IOException e){throw new AssertionError(e);}finally{bitmap.recycle();}
    }
    private void back(){main(()->activity.onBackPressed());idle(300);}
    private void shell(String command)throws java.io.IOException{try(android.os.ParcelFileDescriptor.AutoCloseInputStream input=new android.os.ParcelFileDescriptor.AutoCloseInputStream(getUiAutomation().executeShellCommand(command))){byte[] bytes=new byte[1024];while(input.read(bytes)!=-1){}}}
    // A live wallpaper/physics loop need not leave the message queue completely idle.
    // Use a bounded animation wait and a UI-thread barrier instead of waiting forever.
    private void idle(long ms){SystemClock.sleep(ms);runOnMainSync(()->{});}
    private void main(Runnable r){AtomicReference<Throwable> failure=new AtomicReference<>();runOnMainSync(()->{try{r.run();}catch(Throwable e){failure.set(e);}});if(failure.get()!=null)throw new AssertionError(failure.get());}
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
