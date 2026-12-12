package com.nth.desktop3d;

import android.app.Instrumentation;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.*;
import org.json.*;

/** Native placement, input, lifecycle, persistence and foreground shuffle regressions. */
public final class CardsShuffle092Smoke {
    private final Instrumentation test;private final MainActivity activity;private final String output;
    public CardsShuffle092Smoke(Instrumentation test,MainActivity activity,String output){this.test=test;this.activity=activity;this.output=output;}
    public void run()throws Exception {data();ui();}
    private void data()throws Exception {
        String prefix="cards092_"+SystemClock.uptimeMillis();File directory=new File(activity.getCacheDir(),prefix);check(directory.mkdirs(),"Could not create isolated card data");Context isolated=new ContextWrapper(activity){@Override public SharedPreferences getSharedPreferences(String name,int mode){return super.getSharedPreferences(prefix+name,mode);}@Override public File getFilesDir(){return directory;}};
        try{main(()->{try{
            LauncherStore store=new LauncherStore(isolated);SettingsModel model=new SettingsModel(store,new CrystalPreferences(isolated),rebuild->{});SceneRandomizer randomizer=new SceneRandomizer(store,new Random(92));long now=1_800_000_000_000L;
            check(model.value("shuffle_enabled")==0&&model.value("shuffle_interval")==2&&randomizer.mask()==SceneRandomizer.ALL,"Fresh shuffle defaults changed");randomizer.sync(now);check(!randomizer.due(now+4_000_000,true),"Disabled shuffle ran");model.set("shuffle_enabled",1);model.set("shuffle_scenes",(1<<3)|(1<<5)|(1<<9));randomizer.sync(now);long due=store.preferences.getLong("shuffle_due",0);check(due==now+3_600_000&&!randomizer.due(due-1,true),"Shuffle interval was not respected");check(!randomizer.due(due,false)&&randomizer.due(due,true),"Eligibility did not gate an overdue shuffle");
            Set<Integer> seen=new HashSet<>();int previous=store.mode;for(int i=0;i<3;i++){int scene=randomizer.choose(due+i*3_600_000L);check(scene!=previous&&seen.add(scene)&&((1<<scene)&randomizer.mask())!=0,"Shuffle repeated or escaped selected scenes");previous=scene;randomizer=new SceneRandomizer(store,new Random(900+i));}check(seen.size()==3,"Restarting lost the selected-scene cycle");
            for(int source=1;source<=3;source++){model.set("wallpaper_source",source);randomizer.sync(now);check(!randomizer.due(now+4_000_000,true),"A non-built-in wallpaper was automatically replaced");}model.set("wallpaper_source",0);randomizer.sync(now);store.mode=7;randomizer.sync(now+10);check(store.preferences.getLong("shuffle_due",0)==now+10+randomizer.interval(),"A manual scene choice did not restart the interval");SceneRandomizer.reset(store);check(!store.preferences.contains("shuffle_due")&&!store.preferences.contains("shuffle_bag"),"Restore reset retained a stale deadline");
            for(List<LauncherStore.Item> page:store.pages)page.clear();LauncherStore.Item card=new LauncherStore.Item("card:notes","Notes");card.cellX=1;card.cellY=2;card.cardWidth=3;card.cardHeight=4;store.pages.get(0).add(card);store.preferences.edit().putString("note","Original shared content").apply();store.save();JSONObject document=DesktopBackup.capture(isolated,model);check(document.getInt("version")==4,"Card backup version was not advanced");DesktopBackup.Prepared prepared=new DesktopBackup.Prepared(document,model);check(prepared.cards==1&&prepared.shortcuts==0,"Cards were counted as app shortcuts");LauncherStore.Item copied=card.copy();check(!copied.id.equals(card.id)&&copied.cardWidth==3&&copied.cardHeight==4,"Copy lost card size or reused an identity");
            DesktopPresets presets=new DesktopPresets(isolated);presets.save("Cards and shuffle",null,new DesktopPresets.Snapshot(document,model));DesktopPresets.Entry saved=presets.list().entries.get(0);check(saved.cards==1,"Preset summary lost cards");store.pages.get(0).clear();store.preferences.edit().putString("note","Updated shared content").putLong("shuffle_due",1).apply();model.applyDesktopPreset(isolated,presets.prepare(saved.id,model));LauncherStore.Item restored=store.pages.get(0).get(0);check(restored.id.equals(card.id)&&restored.cardWidth==3&&restored.cardHeight==4&&restored.cellX==1&&restored.cellY==2,"Preset lost card identity, size or placement");check("Updated shared content".equals(store.preferences.getString("note",""))&&!store.preferences.contains("shuffle_due"),"Preset reverted shared content or kept a stale timer");
            String before=store.preferences.getString("layout","");JSONObject invalid=clone(document);invalid.getJSONArray("pages").getJSONObject(0).getJSONArray("items").getJSONObject(0).put("cardWidth",1);reject(invalid,model);invalid=clone(document);invalid.getJSONArray("pages").getJSONObject(0).getJSONArray("items").getJSONObject(0).put("key","card:unknown");reject(invalid,model);invalid=clone(document);LauncherStore.Item folder=new LauncherStore.Item("folder","Invalid nested card");folder.children.add(card);invalid.getJSONArray("pages").getJSONObject(0).put("items",new JSONArray().put(folder.json()));reject(invalid,model);invalid=clone(document);invalid.getJSONArray("pages").getJSONObject(0).put("items",new JSONArray());invalid.put("dock",new JSONArray().put(new JSONObject().put("item",card.json())));reject(invalid,model);check(before.equals(store.preferences.getString("layout","")),"Rejected card data changed the desktop");
            JSONObject legacy=clone(document);legacy.put("version",2);legacy.getJSONArray("pages").getJSONObject(0).put("items",new JSONArray().put(new LauncherStore.Item("builtin:notes","Legacy note").json()));check(new DesktopBackup.Prepared(legacy,model).shortcuts==1,"Previous backup format was not accepted");
        }catch(Exception error){throw new AssertionError(error);}});}finally{delete(directory);isolated.getSharedPreferences("desktop3d",0).edit().clear().commit();isolated.getSharedPreferences("desktop3d_crystal",0).edit().clear().commit();}
    }
    private void ui()throws Exception {
        main(()->invoke(activity,"showSettings","cards"));SettingsModel model=(SettingsModel)field(activity,"settingsModel");LauncherStore store=(LauncherStore)field(activity,"store");DesktopView desktop=(DesktopView)field(activity,"desktop");AtomicReference<DesktopBackup.Prepared> original=new AtomicReference<>();main(()->{try{original.set(new DesktopBackup.Prepared(DesktopBackup.capture(activity,model),model));}catch(Exception error){throw new AssertionError(error);}});
        try{
            main(()->{invoke(activity,"closePanel");for(List<LauncherStore.Item> page:store.pages)page.clear();store.page=0;store.preferences.edit().putString("note","A real desktop note").putBoolean("lock_layout",false).apply();model.set("shuffle_enabled",0);model.set("crystal_shadows",0);model.set("scene",0);model.set("grid_columns",4);model.set("grid_row_dp",112);store.save();invoke(activity,"applySettings",true);invoke(activity,"showSettings","cards");check(button("Place card on desktop")!=null,"Placeable cards were not reachable from Settings");button("Place card on desktop").performClick();});
            await(()->button("Notes")!=null,"Card chooser did not open");main(()->button("Notes").performClick());await(()->cardView(store,"notes")!=null,"Notes card was not placed");SystemClock.sleep(700);LauncherStore.Item note=card(store,"notes");check(note!=null,"Notes card did not enter canonical layout");
            main(()->{DesktopCardView view=cardView(store,"notes");check(hasText(view,"A real desktop note"),"Placed card did not render the saved note");check(button(view,"Open Nth Notes")!=null,"Placed note has no native action");button(view,"Open Nth Notes").performClick();});await(()->find(v->v instanceof EditText)!=null,"Notes editor did not open");main(()->{((EditText)find(v->v instanceof EditText)).setText("Updated from the desktop card");check((Boolean)field(field(cardView(store,"notes"),"content"),"paused"),"Covered card kept its observers active");desktop.rebuild();DesktopCardView rebuilt=cardView(store,"notes");check(rebuilt!=null&&(Boolean)field(field(rebuilt,"content"),"paused")&&!(Boolean)field(rebuilt,"active"),"A card rebuilt behind an open panel started active");invoke(activity,"closePanel");});await(()->hasText(cardView(store,"notes"),"Updated from the desktop card")&&!(Boolean)field(field(cardView(store,"notes"),"content"),"paused"),"Card did not resume and refresh after editing its note");
            main(()->check(cardView(store,"notes").performAccessibilityAction(AccessibilityNodeInfo.ACTION_LONG_CLICK,null),"Card menu has no accessibility long-press action"));systemClick("Refresh");
            await(()->{DesktopCardView view=cardView(store,"notes");return view!=null && view.hasWindowFocus() && view.isLaidOut() && !view.isLayoutRequested();},"Card did not regain input after Refresh");
            int oldY=note.cellY, cellHeight=(Integer)field(desktop,"ch");
            holdNotesCard(store,desktop,cellHeight);
            await(()->note.cellY==oldY+1,"Holding and dragging did not persist the card position");
            main(()->check(cardView(store,"notes").getElevation()==0,"Dragging a card re-enabled disabled shadows"));
            holdNotesCard(store,desktop,0);
            systemClick("Resize");
            resizeRightEdge(desktop,note);
            main(()->invoke(desktop,"clearSelection"));
            await(()->!(Boolean)field(activity,"catalogRefreshPending") && cardView(store,"notes")!=null,
                    "Deferred catalog refresh did not rebuild the resized card");
            check(note.cardWidth==3,"Rebuilding reverted card size");capture("cards092-notes-resized");
            main(()->{invoke(activity,"showPlaceCards");button("Media controls").performClick();});await(()->cardView(store,"media")!=null,"Media card was not placed");main(()->check(button(cardView(store,"media"),"Enable media access")!=null||hasText(cardView(store,"media"),"Nothing is playing"),"Media card fabricated playback or lost its access state"));
            main(()->{desktop.changePage(1);});await(()->store.page==1&&!(Boolean)field(desktop,"animating")&&cardView(store,"notes")==null,"Leaving the desktop retained the old card view");main(()->desktop.changePage(-1));await(()->store.page==0&&!(Boolean)field(desktop,"animating")&&cardView(store,"notes")!=null,"Returning did not recreate the desktop cards");
            main(()->{model.set("shuffle_scenes",(1<<3)|(1<<9));invoke(activity,"showSettings","shuffle");check(button("Shuffle 3D scene now")!=null,"Randomizer settings have no manual action");View selected=find(v->"setting:shuffle_scenes".equals(v.getTag()));check(selected!=null,"Selected-scene editor is missing");selected.performClick();});systemClick("Cancel");capture("cards092-randomizer-settings");String layout=store.preferences.getString("layout","");main(()->button("Shuffle 3D scene now").performClick());check(store.mode==3||store.mode==9,"Manual shuffle escaped the selected scenes");check(layout.equals(store.preferences.getString("layout","")),"Changing scene moved or resized desktop objects");
            main(()->{model.set("shuffle_enabled",1);SceneRandomizer controller=(SceneRandomizer)field(activity,"sceneRandomizer");controller.sync(System.currentTimeMillis());store.preferences.edit().putLong("shuffle_due",System.currentTimeMillis()-1).apply();int before=store.mode;invoke(activity,"randomizeIfDue");check(store.mode==before,"Automatic shuffle ran over an open menu");invoke(activity,"closePanel");set(activity,"shuffleHomeAfter",0L);set(desktop,"lastInteraction",0L);set(activity,"powerSave",true);invoke(activity,"randomizeIfDue");check(store.mode==before,"Battery saving did not pause automatic shuffle");});
            await(()->activity.getWindow().getDecorView().hasWindowFocus(),"Home did not regain focus");main(()->{set(activity,"powerSave",false);store.preferences.edit().putLong("shuffle_due",System.currentTimeMillis()-1).apply();int before=store.mode;invoke(activity,"randomizeIfDue");check(store.mode!=before,"Overdue automatic shuffle did not run on idle Home");int chosen=store.mode;invoke(activity,"randomizeIfDue");check(chosen==store.mode&&store.preferences.getLong("shuffle_due",0)>System.currentTimeMillis(),"Automatic shuffle replayed missed intervals");model.set("shuffle_enabled",0);});main(()->{check(activity.sceneLighting().frame().mode==store.mode,"Shuffled card lighting did not follow the scene");check((Integer)field(field(activity,"scene"),"sceneMode")==store.mode,"Shuffle did not configure the rendered scene");});SystemClock.sleep(5000);capture("cards092-shuffled-home");
            main(()->{try{DesktopBackup.Prepared saved=new DesktopBackup.Prepared(DesktopBackup.capture(activity,model),model);String id=note.id;int x=note.cellX,y=note.cellY,w=note.cardWidth;store.remove(note);desktop.rebuild();check(cardView(store,"notes")==null,"Removing a card retained its view");model.importDesktopBackup(activity,saved);LauncherStore.Item returned=card(store,"notes");check(returned.id.equals(id)&&returned.cellX==x&&returned.cellY==y&&returned.cardWidth==w,"Desktop backup lost card geometry");}catch(Exception error){throw new AssertionError(error);}});
        }catch(AssertionError error){
            capture("cards092-at-failure");
            throw error;
        }finally{main(()->{try{invoke(activity,"closePanel");model.importDesktopBackup(activity,original.get());}catch(Exception error){throw new AssertionError(error);}});}
    }
    private void resizeRightEdge(DesktopView desktop,LauncherStore.Item card){
        WorkspaceFrame workspace=(WorkspaceFrame)field(desktop,"workspace");
        await(()->workspace.resizing() && workspace.hasWindowFocus() && !workspace.isLayoutRequested()
                && !desktop.isLayoutRequested(),"Card resize frame did not regain input");
        test.waitForIdleSync();
        float[] handle=new float[3];
        main(()->{
            RectF selection=(RectF)field(workspace,"selection");
            int[] origin=new int[2];
            workspace.getLocationOnScreen(origin);
            handle[0]=origin[0]+selection.right-3;
            handle[1]=origin[1]+selection.centerY();
            handle[2]=(Integer)field(desktop,"cw");
            check(selection.right+handle[2]<=workspace.getWidth()+1,"No space to expand the card to the right");
        });
        int oldWidth=card.cardWidth;
        float x=handle[0],y=handle[1],dx=handle[2];
        long down=SystemClock.uptimeMillis();
        pointer(down,MotionEvent.ACTION_DOWN,x,y);
        try{
            await(()->(Integer)field(workspace,"edge")==2,"Pointer down did not select the card's right resize edge");
            main(()->{
                invoke(activity,"refreshCatalogViews");
                check(field(desktop,"workspace")==workspace && workspace.resizing()
                        && (Boolean)field(activity,"catalogRefreshPending"),
                        "App catalog refresh detached the resize gesture");
            });
            for(int i=1;i<=8;i++){
                pointer(down,MotionEvent.ACTION_MOVE,x+dx*i/8,y);
                SystemClock.sleep(24);
            }
        }finally{
            pointer(down,MotionEvent.ACTION_UP,x+dx,y);
        }
        await(()->card.cardWidth==oldWidth+1,"Native edge resize did not save the card span");
    }
    private LauncherStore.Item card(LauncherStore store,String type){for(LauncherStore.Item item:store.pages.get(store.page))if(item.key.equals("card:"+type))return item;return null;}
    private DesktopCardView cardView(LauncherStore store,String type){LauncherStore.Item item=card(store,type);return item==null?null:(DesktopCardView)find(v->("card:"+item.id).equals(v.getTag()));}
    private void holdNotesCard(LauncherStore store,DesktopView desktop,int distance) throws Exception {
        DrawerDragController drag=(DrawerDragController)field(activity,"drawerDrags");
        int[] point=new int[2];
        AtomicReference<DesktopCardView> target=new AtomicReference<>();
        await(()->{
            DesktopCardView view=cardView(store,"notes");
            if(drag.active() || view==null || !view.hasWindowFocus() || !view.isLaidOut()
                    || view.isLayoutRequested() || desktop.isLayoutRequested())return false;
            Rect visible=new Rect();
            if(!view.getLocalVisibleRect(visible) || visible.width()<Ui.dp(activity,48)
                    || visible.height()<Ui.dp(activity,40))return false;
            view.getLocationOnScreen(point);
            point[0]+=visible.centerX();
            point[1]+=visible.top+Ui.dp(activity,18);
            target.set(view);
            return true;
        },"The placed card did not regain its full input area after the previous action");
        java.lang.reflect.Field armed=HoldDragFrame.class.getDeclaredField("armed");
        armed.setAccessible(true);
        long down=SystemClock.uptimeMillis();
        float x=point[0],y=point[1];
        pointer(down,MotionEvent.ACTION_DOWN,x,y);
        try{
            await(()->{
                try{return armed.getBoolean(target.get());}
                catch(IllegalAccessException e){throw new AssertionError(e);}
            },"The notes card did not recognize the stationary touchscreen hold");
            for(int step=1;distance!=0 && step<=8;step++){
                y=point[1]+distance*step/8f;
                pointer(down,MotionEvent.ACTION_MOVE,x,y);
                SystemClock.sleep(24);
            }
        }finally{pointer(down,MotionEvent.ACTION_UP,x,y);}
    }
    private void pointer(long start,int action,float x,float y){MotionEvent event=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,x,y,0);event.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);try{check(test.getUiAutomation().injectInputEvent(event,true),"Touch injection failed");}finally{event.recycle();}}
    private Button button(String text){return button(activity.getWindow().getDecorView(),text);}private Button button(View root,String text){return (Button)find(root,v->v instanceof Button&&(text.contentEquals(((Button)v).getText())||text.contentEquals(Objects.toString(v.getContentDescription(),""))));}
    private boolean hasText(View root,String text){return root!=null&&find(root,v->v instanceof TextView&&((TextView)v).getText().toString().contains(text))!=null;}
    private View find(Predicate<View> predicate){return find(activity.getWindow().getDecorView(),predicate);}private View find(View root,Predicate<View> predicate){if(root==null||root.getVisibility()!=View.VISIBLE)return null;if(predicate.test(root))return root;if(root instanceof ViewGroup){ViewGroup group=(ViewGroup)root;for(int i=0;i<group.getChildCount();i++){View match=find(group.getChildAt(i),predicate);if(match!=null)return match;}}return null;}
    private void systemClick(String label){long end=SystemClock.uptimeMillis()+12000;while(SystemClock.uptimeMillis()<end){AccessibilityNodeInfo root=test.getUiAutomation().getRootInActiveWindow();if(root!=null)for(AccessibilityNodeInfo node:root.findAccessibilityNodeInfosByText(label))if(label.equalsIgnoreCase(Objects.toString(node.getText(),""))&&node.isEnabled()&&node.performAction(AccessibilityNodeInfo.ACTION_CLICK))return;SystemClock.sleep(100);}throw new AssertionError("Dialog action missing: "+label);}
    private static JSONObject clone(JSONObject document)throws Exception{return new JSONObject(document.toString());}private void reject(JSONObject document,SettingsModel model){boolean rejected=false;try{new DesktopBackup.Prepared(document,model);}catch(Exception expected){rejected=true;}check(rejected,"Invalid desktop card record was accepted");}
    private Object field(Object object,String name){try{java.lang.reflect.Field f=object.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(object);}catch(Exception error){throw new AssertionError(error);}}
    private void set(Object object,String name,Object value){try{java.lang.reflect.Field f=object.getClass().getDeclaredField(name);f.setAccessible(true);f.set(object,value);}catch(Exception error){throw new AssertionError(error);}}
    private void invoke(Object object,String name,Object... arguments){try{for(java.lang.reflect.Method method:object.getClass().getDeclaredMethods())if(method.getName().equals(name)&&method.getParameterCount()==arguments.length){method.setAccessible(true);method.invoke(object,arguments);return;}throw new NoSuchMethodException(name);}catch(Exception error){throw new AssertionError(error);}}
    private void main(Runnable task){AtomicReference<Throwable> error=new AtomicReference<>();test.runOnMainSync(()->{try{task.run();}catch(Throwable failure){error.set(failure);}});if(error.get()!=null)throw new AssertionError(error.get());}
    private void await(BooleanSupplier ready,String message){long end=SystemClock.uptimeMillis()+15000;while(SystemClock.uptimeMillis()<end){AtomicReference<Boolean> result=new AtomicReference<>(false);main(()->result.set(ready.getAsBoolean()));if(result.get())return;SystemClock.sleep(100);}throw new AssertionError(message);}
    private void capture(String name)throws Exception {SystemClock.sleep(1200);Bitmap image=test.getUiAutomation().takeScreenshot();check(image!=null,"Screenshot unavailable");File dir=output==null?new File(activity.getExternalFilesDir(null),"verification"):new File(output);dir.mkdirs();try(FileOutputStream out=new FileOutputStream(new File(dir,name+".png"))){image.compress(Bitmap.CompressFormat.PNG,100,out);}finally{image.recycle();}}
    private void delete(File file){File[] children=file.listFiles();if(children!=null)for(File child:children)delete(child);file.delete();}
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
