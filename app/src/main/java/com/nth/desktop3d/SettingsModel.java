package com.nth.desktop3d;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import org.json.JSONObject;

/** One registry powers native controls, live previews, offline commands and settings backups. */
final class SettingsModel {
    static final int[] TEXT_COLORS={Ui.TEXT,0xFFFFFFFF,0xFFFFE7B1,0xFFACF3E5};
    interface Changed {void apply(boolean rebuild);}
    static final class Spec {
        final String id,page,title,help,normalizedTitle;final int min,max,step;final String[] options;final boolean toggle,rebuild;final IntSupplier get;final IntConsumer put;
        Spec(String id,String page,String title,String help,int min,int max,int step,String[] options,boolean toggle,boolean rebuild,IntSupplier get,IntConsumer put){this.id=id;this.page=page;this.title=title;this.normalizedTitle=LiveQuestionPolicy.words(title);this.help=help;this.min=min;this.max=max;this.step=step;this.options=options;this.toggle=toggle;this.rebuild=rebuild;this.get=get;this.put=put;}
        String value(){int v=get.getAsInt();if(id.equals("shuffle_scenes"))return Integer.bitCount(v)+" scenes";return toggle?(v==1?"On":"Off"):options!=null?options[Math.max(0,Math.min(options.length-1,v))]:String.valueOf(v);}
    }
    final LauncherStore store;final CrystalPreferences crystal;final Map<String,Spec> specs=new LinkedHashMap<>();
    private final Changed changed;private Runnable undo,gestureUndo;private boolean gesture,pendingRebuild;String lastChange="";
    SettingsModel(LauncherStore s,CrystalPreferences c,Changed changed){store=s;crystal=c;this.changed=changed;
        pref("grid_columns","home","Desktop grid columns","Apps, folders and widgets share this grid. Auto-sort fits its own page until you change this setting.",3,12,1,4,true);
        pref("grid_row_dp","home","Grid row height","Vertical cell spacing in dp. Rows fit inside the visible desktop. Changing this setting makes the sorted page manual.",88,240,4,112,true);
        pref("grid_rows","home","Desktop grid rows","Number of visible rows. Zero uses the saved row height.",0,12,1,0,true);
        bool("grid_subgrid","home","Subgrid positioning","Snap apps, folders and widgets halfway between rows and columns.",true,true);
        pref("icon_size","home","Desktop icon size","Resize icons in place. The desktop grid controls their spacing.",70,130,5,100,true);
        enumeration("icon_shape","look","App icon shape","Choose a Crystal shell, or None to show the original app artwork.",new String[]{"Rounded square","Circle","Square","None"},0,true);
        enumeration("folder_shape","look","Folder icon shape","Shape of folder thumbnails on Home and in the drawer.",new String[]{"Circle","Rounded square","Square"},VisualDefaults.FOLDER_SHAPE,true);
        bool("scene_lighting","look","Match scene lighting","Reflect the active scene across launcher glass. Icons and folders also catch the light you choose in Scene creator.",true,false);
        pref("scene_light_strength","look","Scene lighting strength","Blend scene reflections and highlights into icons, folders, menus and the dock. Zero restores neutral glass.",0,100,5,VisualDefaults.LIGHT_STRENGTH,false);
        bool("desktop_labels","home","Desktop labels","Show shortcut and folder names.",true,true);
        pref("label_size","home","Label text size","Text size in sp, with system font scaling.",10,18,1,12,true);
        pref("desktop_padding","home","Desktop side padding","Zero keeps standard spacing. Negative widens toward the screen edges; positive adds space.",-50,50,1,0,true);
        bool("lock_layout","home","Lock desktop layout","Prevent dragging and resizing while keeping taps and menus available.",false,false);
        bool("infinite_scroll","home","Infinite desktop scrolling","Wrap between the first and last desktop.",false,false);
        bool("auto_add_apps","home","Add newly installed apps","Place a shortcut on the current desktop when an app is installed.",false,false);
        bool("show_dock","dock","Show Start and clock dock","Show the Start, search, controls, clock and desktop navigation. Independent of dock spaces.",false,true);
        bool("dock_content","dock","Show dock spaces","Show app, folder or widget spaces. With the Start and clock dock off, these spaces sit at the bottom.",false,true);
        pref("dock_space_count","dock","Dock spaces count","How many content spaces are visible. Hidden spaces keep their contents.",1,5,1,3,true);
        pref("dock_space_height","dock","Dock spaces height","Height available for apps, folders and widgets in dp.",64,180,4,96,true);
        bool("dock_background","dock","Dock background","Use the selected Crystal material behind the dock.",true,false);
        bool("dock_clock","dock","Dock clock","Show the clock in the dock.",true,false);
        pref("dock_padding","dock","Dock padding","Zero keeps standard spacing. Negative expands the contents; positive adds space inside the dock.",-50,50,1,0,false);
        pref("dock_radius","dock","Dock corner radius","Round the dock surface in dp.",0,36,2,24,false);
        enumeration("folder_animation","look","Folder opening animation","Independent of menu opening animation. Tap the preview to replay.",PanelAnimations.FOLDERS,VisualDefaults.FOLDER_ANIMATION,false);
        enumeration("folder_sort","folders","Sort apps","Default order inside folders. Individual folders can choose their own order.",FolderOrder.NAMES,0,true);
        pref("folder_columns","folders","Folder columns","Number of icon columns inside folders.",2,6,1,3,false);
        pref("folder_icon_size","folders","Folder icon size","Icon size inside a folder, as a percentage.",70,130,5,100,false);
        bool("folder_labels","folders","Folder labels","Show shortcut names inside folders.",true,false);
        bool("folder_title","folders","Show folder name","Show the folder's title above its contents.",true,false);
        pref("folder_radius","folders","Folder corner radius","Round the folder window in dp.",0,36,2,26,false);
        enumeration("drawer_scroll","drawer","App drawer scrolling","Scroll vertically or swipe horizontally between pages.",new String[]{"Vertical","Horizontal"},0,false);
        pref("drawer_columns","drawer","App drawer columns","Phone columns; landscape can fit two additional columns.",3,6,1,3,false);
        pref("drawer_icon_size","drawer","App drawer icon size","App icon size as a percentage.",70,130,5,100,false);
        bool("drawer_labels","drawer","App drawer labels","Show installed app names.",true,false);
        for (DrawerSuggestions section : DrawerSuggestions.values())
            bool(section.setting,"drawer",section.title,"Show in drawer search. "+section.description,false,false);
        bool("search_folders","search","Search folders","Include matching desktop folders in app searches.",true,false);
        bool("search_keyboard","search","Open search keyboard","Focus the app search field when the drawer opens.",false,false);
        add("cloud_ai","search","Cloud questions for Nth Nota AI","Optional. Adults can send questions and recent conversations. Teen help uses standard topics without sending your words. Under 13, AI stays offline.",0,1,1,null,true,false,
            ()->NotaCloudAccess.enabled(store.preferences)?1:0,
            value->store.preferences.edit().putBoolean("cloud_ai",value==1 && NotaCloudAccess.eligible(store.preferences)).apply());
        bool("cards_in_search","cards","Cards in app search","Show matching cards in app search results.",true,false);
        for(String[] type:CrystalCards.TYPES)bool("card_"+type[0],"cards",type[1],"Show this card in the Cards panel. Placed desktop cards stay until removed.",true,false);
        enumeration("wallpaper_source","wallpaper","Wallpaper source","Use a 3D scene, your own photo, Android wallpaper, or your layered scene.",new String[]{"3D scene","Photo","Android wallpaper","My layered scene"},0,true);
        enumeration("wallpaper_fit","wallpaper","Photo fit","Fill the screen or show the complete photo.",new String[]{"Fill screen","Fit image"},0,false);
        pref("wallpaper_dim","wallpaper","Wallpaper dimming","Darken photo and Android wallpapers for readable icons.",0,70,5,20,false);
        bool("wallpaper_parallax","wallpaper","Wallpaper parallax","Add gentle depth to photos and your layered scene when tilt is enabled.",true,false);
        enumeration("home_rotation","look","Home screen rotation","Follow Android rotation, allow all device orientations, or keep a fixed orientation.",new String[]{"Follow system","Auto rotate","Portrait","Landscape"},0,false);
        bool("adaptive_glass","look","Fading menu backgrounds","Add opacity over desktop content and feather it to transparent in empty areas.",true,false);
        pref("glass_strength","look","Opacity over content","Maximum opacity percentage over icons, folders and widgets.",20,90,5,90,false);
        pref("glass_feather","look","Fade width","Soft edge width around background objects in dp.",12,80,4,80,false);
        pref("glass_empty","look","Empty-area opacity","Set to zero for an invisible menu background over open wallpaper.",0,25,1,0,false);
        enumeration("label_color","look","Label color","A readable light palette for desktop, folders and app drawer.",new String[]{"Ice","White","Warm","Mint"},0,true);
        add("transparency","look","Crystal transparency","Transparency of the Crystal cards and fixed material surfaces.",0,100,1,null,false,true,c::transparency,c::setTransparency);
        add("material","look","Crystal material","Surface material for icons and the dock.",0,3,1,CrystalPreferences.MATERIALS,false,true,c::material,c::setMaterial);
        add("lighting","look","Lighting","Highlight intensity on Crystal surfaces.",0,2,1,CrystalPreferences.LIGHTING,false,true,c::lighting,c::setLighting);
        add("menu_animation","look","Menu opening animation","How menus rise from the desktop plane.",0,4,1,CrystalPreferences.MENU_ANIMATIONS,false,false,c::menuAnimation,c::setMenuAnimation);
        bool("shuffle_enabled","shuffle","Automatic scene shuffle","Cycle selected built-in scenes while Home is idle. Photo, custom and Android wallpapers pause automatic shuffle.",false,false);
        enumeration("shuffle_interval","shuffle","Shuffle interval","An overdue change waits until Home is visible and idle; battery saving pauses changes.",SceneRandomizer.INTERVALS,2,false);
        pref("shuffle_scenes","shuffle","Selected scenes","Choose the built-in scenes included in the shuffle cycle.",1,SceneRandomizer.ALL,1,SceneRandomizer.ALL,false);
        add("scene","motion","Scene","Choose the desktop environment.",0,LauncherStore.MODES.length-1,1,LauncherStore.MODES,false,true,()->s.mode,v->{s.mode=v;s.preferences.edit().putInt("wallpaper_source",0).apply();});
        add("transition","look","Desktop transition","Perspective animation when changing desktops.",0,LauncherStore.TRANSITIONS.length-1,1,LauncherStore.TRANSITIONS,false,false,()->s.transition,v->s.transition=v);
        add("tilt","motion","Tilt parallax","Use device tilt to move the desktop perspective.",0,1,1,null,true,false,()->s.tilt?1:0,v->{s.tilt=v==1;c.setParallax(v==1);});
        add("depth","motion","3D depth","Depth of the scene and layered elements.",0,100,1,null,false,false,c::depth,c::setDepth);
        add("strength","motion","Tilt strength","How strongly device tilt affects the desktop.",0,100,1,null,false,false,()->Math.round(s.strength*100),v->s.strength=v/100f);
        add("motion","motion","Motion intensity","Strength of ambient Crystal movement.",0,100,1,null,false,false,c::motion,c::setMotion);
        add("ambient","motion","Ambient animation","Animate the environment while Home is visible.",0,1,1,null,true,false,()->s.ambient?1:0,v->s.ambient=v==1);
        pref("aquatic_light","motion","Aquatic light","Caustic reflections over pond stones and reef rock, with moving jellyfish-scene light shafts. Ambient animation controls movement.",0,100,5,75,false);
        add("reduced_motion","motion","Reduced motion","Keep settings previews and navigation steady.",0,1,1,null,true,true,()->s.reducedMotion?1:0,v->s.reducedMotion=v==1);
        add("quality","motion","Rendering quality","Balance scene detail and battery use.",0,2,1,new String[]{"Performance","Balanced","Cinematic"},false,false,c::qualityIndex,c::setQuality);
        bool("watch_tick","motion","Watch ticking","Play a quiet tick in Movement while the desktop is visible.",true,false);
        add("fish_count","motion","Fish count","Number of fish in Living Pond.",3,7,1,null,false,false,()->s.fishCount,v->s.fishCount=v);
        add("fish_speed","motion","Fish speed","Living Pond speed percentage.",20,150,5,null,false,false,()->Math.round(s.fishSpeed*100),v->s.fishSpeed=v/100f);
        add("ripples","motion","Water ripples","Respond to touches in Living Pond and Oil Slick.",0,1,1,null,true,false,()->s.ripples?1:0,v->s.ripples=v==1);
        add("shadows","motion","Scene shadows","Draw fish and leaf shadows in Living Pond.",0,1,1,null,true,false,()->s.shadows?1:0,v->s.shadows=v==1);
        add("crystal_shadows","look","Icon shadows","Elevation shadows under Crystal icon surfaces.",0,1,1,null,true,true,()->c.shadows()?1:0,v->c.setShadows(v==1));
        for(String[] gesture:GestureAssignments.GESTURES)enumeration(gesture[0],"gestures",gesture[1],"Choose a launcher action, installed app or saved shortcut.",GestureAssignments.ACTIONS,gesture[0].equals("gesture_up")?0:gesture[0].equals("gesture_down")?3:gesture[0].equals("gesture_pinch_in")?14:4,false);
        add("feed_enabled","feed","Enable feed","Open your selected feed from the first desktop's edge.",0,1,1,null,true,false,()->c.feedEnabled()?1:0,v->c.setFeedEnabled(v==1));
        add("feed_provider","feed","Feed provider","Google Discover opens inside the launcher using the Google app. Nth Feed remains available.",0,3,1,new String[]{"Google Discover","Google App","Nth Feed (built in)","Off"},false,false,c::feedProvider,c::setFeedProvider);
        add("feed_edge","feed","Feed edge swipe","Allow a right swipe on the first desktop to open the feed.",0,1,1,null,true,false,()->c.feedEdgeSwipe()?1:0,v->c.setFeedEdgeSwipe(v==1));
        add("feed_animation","feed","Animate feed opening","Animate Google overlay opening when supported.",0,1,1,null,true,false,()->c.feed3dTransition()?1:0,v->c.setFeed3dTransition(v==1));
    }
    private void add(String id,String page,String title,String help,int min,int max,int step,String[] options,boolean toggle,boolean rebuild,IntSupplier get,IntConsumer put){specs.put(id,new Spec(id,page,title,help,min,max,step,options,toggle,rebuild,get,put));}
    private void pref(String id,String page,String title,String help,int min,int max,int step,int fallback,boolean rebuild){add(id,page,title,help,min,max,step,null,false,rebuild,()->Math.max(min,Math.min(max,id.equals("grid_columns")||id.equals("grid_row_dp")?AutoGrid.value(store,id,fallback):store.preferences.getInt(id,fallback))),v->{if(id.equals("grid_columns")||id.equals("grid_row_dp")||id.equals("grid_rows"))AutoGrid.manual(store,id,v);else store.preferences.edit().putInt(id,v).apply();});}
    private void bool(String id,String page,String title,String help,boolean fallback,boolean rebuild){add(id,page,title,help,0,1,1,null,true,rebuild,()->store.preferences.getBoolean(id,fallback)?1:0,v->store.preferences.edit().putBoolean(id,v==1).apply());}
    private void enumeration(String id,String page,String title,String help,String[] options,int fallback,boolean rebuild){add(id,page,title,help,0,options.length-1,1,options,false,rebuild,()->Math.max(0,Math.min(options.length-1,store.preferences.getInt(id,fallback))),v->store.preferences.edit().putInt(id,v).apply());}
    private Runnable layoutUndo(){
        int wallpaperSource=store.preferences.getInt("wallpaper_source",0);List<Runnable> restore=new ArrayList<>();for(List<LauncherStore.Item> page:store.pages)for(LauncherStore.Item item:page){int x=item.cellX,y=item.cellY,hx=item.halfX,hy=item.halfY,w=item.cardWidth,h=item.cardHeight,aw=item.appWidth,ah=item.appHeight;boolean resized=item.resizable;float px=item.x,py=item.y;restore.add(()->{item.cellX=x;item.cellY=y;item.halfX=hx;item.halfY=hy;item.cardWidth=w;item.cardHeight=h;item.appWidth=aw;item.appHeight=ah;item.resizable=resized;item.x=px;item.y=py;});}
        Map<String,Object> widget=new LinkedHashMap<>();for(Map.Entry<String,?> entry:store.preferences.getAll().entrySet())if(widgetPosition(entry.getKey()))widget.put(entry.getKey(),entry.getValue());
        return ()->{store.preferences.edit().putInt("wallpaper_source",wallpaperSource).apply();for(Runnable task:restore)task.run();SharedPreferences.Editor edit=store.preferences.edit();for(String key:store.preferences.getAll().keySet())if(widgetPosition(key))edit.remove(key);for(Map.Entry<String,Object> e:widget.entrySet())if(e.getValue() instanceof Integer)edit.putInt(e.getKey(),(Integer)e.getValue());edit.apply();};
    }
    private boolean widgetPosition(String k){return k.startsWith("widget_half_")||k.startsWith("widget_cell_")||k.startsWith("widget_span_")||k.startsWith("widget_left_")||k.startsWith("widget_top_")||k.startsWith("widget_width_")||k.startsWith("widget_height_");}
    static boolean gridSetting(String id){
        return id.equals("grid_columns")||id.equals("grid_row_dp")||id.equals("grid_rows")||id.equals("grid_subgrid");
    }
    void applyDesktopGrid(int columns,int rows,boolean subgrid){
        if(columns<3||columns>12||rows<1||rows>12)throw new IllegalArgumentException("Invalid desktop grid");
        int page=store.page;
        String[] keys={"grid_rows","grid_columns","grid_row_dp","grid_subgrid",AutoGrid.key("enabled",page),"folder_pattern_page_"+page};
        Map<String,Object> old=new LinkedHashMap<>();
        Map<String,?> preferences=store.preferences.getAll();
        for(String key:keys)old.put(key,preferences.get(key));
        Runnable layout=layoutUndo();
        SharedPreferences.Editor edit=store.preferences.edit();
        AutoGrid.release(store,edit);
        edit.putInt("grid_columns",columns).putInt("grid_rows",rows).putBoolean("grid_subgrid",subgrid).apply();
        store.save();
        changed.apply(true);
        undo=()->{
            SharedPreferences.Editor restore=store.preferences.edit();
            for(String key:keys){
                Object value=old.get(key);
                if(value instanceof Boolean)restore.putBoolean(key,(Boolean)value);
                else if(value instanceof Integer)restore.putInt(key,(Integer)value);
                else restore.remove(key);
            }
            restore.apply();layout.run();store.save();changed.apply(true);
        };
    }
    private Runnable identifiedUndo;
    private String undoIdentity;
    String undoToken(){
        if(undo==null){identifiedUndo=null;undoIdentity=null;return "";}
        if(identifiedUndo!=undo){identifiedUndo=undo;undoIdentity=java.util.UUID.randomUUID().toString();}
        return undoIdentity;
    }
    String correctArea(NotaTurnFocus original,String id,int value){
        Spec next=specs.get(id),previous=specs.get(original.id);
        boolean sameKind=original.icons() && NotaTurnFocus.iconId(id)
                || original.labels() && id.matches("desktop_labels|drawer_labels|folder_labels");
        if(!sameKind || id.equals(original.id) || !original.canUndo(this)
                || value<next.min || value>next.max)return null;
        int old=value(id);
        android.content.SharedPreferences.Editor edit=store.preferences.edit();
        if(previous.toggle)edit.putBoolean(previous.id,original.before==1).putBoolean(id,value==1);
        else edit.putInt(previous.id,original.before).putInt(id,value);
        edit.apply();
        // Undo only the corrected request. The mistaken area is already restored.
        undo=old==value?null:()->{next.put.accept(old);changed.apply(next.rebuild);};
        changed.apply(previous.rebuild||next.rebuild);
        String unit=original.icons()?"%":"";
        String verb=original.labels()?" are ":" is ";
        return lastChange=previous.title+verb+"back to "+previous.value()+unit+". "+next.title+verb+next.value()+unit+".";
    }

    String set(String id,int value){Spec s=specs.get(id);if(s==null)return "That setting is not available.";if(value<s.min||value>s.max)return s.title+" must be between "+s.min+" and "+s.max+".";
        int old=s.get.getAsInt();int previousRows=store.preferences.getInt("grid_rows",0);if(old==value&&!(id.equals("grid_row_dp")&&previousRows!=0))return s.title+" is already "+s.value()+".";
        // An Undo from the settings history must never re-enable an online service.
        if(id.equals("cloud_ai")){
            s.put.accept(value);undo=null;changed.apply(false);
            return s.title+" set to "+s.value()+".";
        }
        Runnable layout=layoutUndo();Runnable before=()->{s.put.accept(old);if(id.equals("grid_row_dp"))store.preferences.edit().putInt("grid_rows",previousRows).apply();layout.run();store.save();changed.apply(true);};if(gesture&&gestureUndo==null)gestureUndo=before;s.put.accept(value);if(id.equals("grid_row_dp"))store.preferences.edit().putInt("grid_rows",0).apply();store.save();if(gesture&&s.rebuild)pendingRebuild=true;changed.apply(s.rebuild&&!gesture);undo=gesture?gestureUndo:before;lastChange=s.title+" set to "+s.value()+".";return lastChange;
    }
    String restoreDiscoverSwipe() {
        boolean enabled = crystal.feedEnabled();
        int provider = crystal.feedProvider();
        boolean edge = crystal.feedEdgeSwipe();
        if (enabled && provider == 0 && edge)
            return "Your right swipe already uses Google Discover. Choose Open Google Discover to reconnect it.";
        crystal.setFeedAccess(true, 0, true);
        changed.apply(false);
        undo = () -> { crystal.setFeedAccess(enabled, provider, edge); changed.apply(false); };
        return lastChange = "Google Discover is set to open when you swipe right from the first desktop.";
    }
    void beginGesture(){gesture=true;gestureUndo=null;pendingRebuild=false;}
    void endGesture(){gesture=false;gestureUndo=null;if(pendingRebuild){pendingRebuild=false;changed.apply(true);}}
    boolean canUndo(){return undo!=null;}
    String undo(){if(undo==null)return "There is no setting change to undo.";Runnable previous=undo;undo=null;try{previous.run();return lastChange="Last change undone.";}catch(RuntimeException error){undo=previous;return lastChange="Could not complete Undo. Please try again.";}}
    JSONObject exportSettings()throws org.json.JSONException {JSONObject values=new JSONObject();for(Spec s:specs.values())if(!s.id.equals("cloud_ai"))values.put(s.id,s.get.getAsInt());JSONObject targets=new JSONObject();for(String[] gesture:GestureAssignments.GESTURES){String target=store.preferences.getString(gesture[0]+"_target","");if(!target.isEmpty())targets.put(gesture[0],target);}return new JSONObject().put("format","nth-desktop-3d-settings").put("version",1).put("paddingOffsets",true).put("values",values).put("gestureTargets",targets);}
    void importSettings(JSONObject input)throws org.json.JSONException {
        if(!"nth-desktop-3d-settings".equals(input.optString("format"))||input.optInt("version")!=1)throw new org.json.JSONException("Not a supported 3D settings backup.");
        input=PaddingSettings.normalize(input);JSONObject values=input.getJSONObject("values");if(values.has("grid_row_dp")&&!values.has("grid_rows"))values.put("grid_rows",0);Map<Spec,Integer> next=new LinkedHashMap<>(),old=new LinkedHashMap<>();
        java.util.Iterator<String> keys=values.keys();while(keys.hasNext()){String key=keys.next();Spec s=specs.get(key);if(key.equals("cloud_ai"))continue;Object raw=values.get(key);if(s==null||!(raw instanceof Number)||((Number)raw).doubleValue()!=((Number)raw).intValue())throw new org.json.JSONException("Unsupported setting: "+key);int value=((Number)raw).intValue();if(value<s.min||value>s.max)throw new org.json.JSONException("Invalid value for "+s.title);next.put(s,value);old.put(s,s.get.getAsInt());}
        JSONObject targets=input.optJSONObject("gestureTargets");Map<String,String> oldTargets=new LinkedHashMap<>();if(targets!=null){java.util.Iterator<String> targetKeys=targets.keys();while(targetKeys.hasNext()){String key=targetKeys.next();Object target=targets.get(key);if(!key.startsWith("gesture_")||!specs.containsKey(key)||!(target instanceof String)||((String)target).length()>2048)throw new org.json.JSONException("Unsupported gesture target");oldTargets.put(key,store.preferences.getString(key+"_target",""));}}
        if(targets!=null)for(String key:oldTargets.keySet())store.preferences.edit().putString(key+"_target",targets.getString(key)).apply();
        Runnable layout=layoutUndo();for(Map.Entry<Spec,Integer> entry:next.entrySet())entry.getKey().put.accept(entry.getValue());if(next.containsKey(specs.get("wallpaper_source")))specs.get("wallpaper_source").put.accept(next.get(specs.get("wallpaper_source")));store.save();changed.apply(true);undo=()->{for(Map.Entry<String,String> target:oldTargets.entrySet())store.preferences.edit().putString(target.getKey()+"_target",target.getValue()).apply();for(Map.Entry<Spec,Integer> entry:old.entrySet())entry.getKey().put.accept(entry.getValue());layout.run();store.save();changed.apply(true);};lastChange="Settings restored. Desktop items and notes were kept.";
    }
    void importDesktopBackup(android.content.Context context,DesktopBackup.Prepared next)throws Exception {
        DesktopBackup.Prepared before=new DesktopBackup.Prepared(DesktopBackup.capture(context,this),this);
        next.apply(context,this);changed.apply(true);
        undo=()->{try{before.apply(context,this);changed.apply(true);}catch(Exception error){throw new IllegalStateException("Could not restore the previous desktop",error);}};
        SceneRandomizer.reset(store);lastChange="Desktop backup restored. Undo is available.";
    }
    void applyDesktopPreset(android.content.Context context,DesktopBackup.Prepared next)throws Exception {next.apply(context,this,true,true);SceneRandomizer.reset(store);undo=null;gestureUndo=null;lastChange="Desktop preset applied. Previous desktop is available in Desktop presets.";changed.apply(true);}
    int value(String id){return specs.get(id).get.getAsInt();}
    int labelColor(){return TEXT_COLORS[value("label_color")];}
    String context(){StringBuilder b=new StringBuilder();for(Spec s:specs.values())b.append(s.title).append(": ").append(s.value()).append(". ").append(s.help).append('\n');return b.toString();}
}
