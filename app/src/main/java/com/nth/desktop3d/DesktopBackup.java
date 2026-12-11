package com.nth.desktop3d;

import android.appwidget.*;
import android.content.*;
import android.os.*;
import android.util.Base64;
import org.json.*;
import java.util.*;
import java.io.*;
import java.security.MessageDigest;

/** Self-contained desktop backups. Parse and validate the entire document before applying anything. */
final class DesktopBackup {
    static final String FORMAT="nth-desktop-3d-backup";
    static final int MAX_BYTES=16*1024*1024;
    private static final String[] GEOMETRY={"cell_x","cell_y","span_x","span_y","half_x","half_y"};
    static String install(Context c){SharedPreferences p=c.getSharedPreferences("desktop3d",0);String id=p.getString("backup_install_id","");if(id.isEmpty()){id=UUID.randomUUID().toString();p.edit().putString("backup_install_id",id).apply();}return id;}
    static String digest(byte[] bytes)throws IOException {try{StringBuilder out=new StringBuilder();for(byte b:MessageDigest.getInstance("SHA-256").digest(bytes))out.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return out.toString();}catch(java.security.NoSuchAlgorithmException e){throw new IOException(e);}}
    static JSONObject capture(Context c,SettingsModel model)throws Exception {
        LauncherStore s=model.store;JSONArray pages=new JSONArray(),widgets=new JSONArray();AppWidgetManager manager=AppWidgetManager.getInstance(c);
        for(int p=0;p<s.pageCount();p++){
            JSONArray items=new JSONArray();for(LauncherStore.Item item:s.pages.get(p))items.put(item.json());
            JSONObject desktop=new JSONObject().put("name",s.pageName(p)).put("pattern",s.preferences.getBoolean("folder_pattern_page_"+p,false)).put("items",items);if(AutoGrid.active(s,p))desktop.put("autoGrid",true).put("columns",s.preferences.getInt(AutoGrid.key("grid_columns",p),4)).put("rowDp",s.preferences.getInt(AutoGrid.key("grid_row_dp",p),112));pages.put(desktop);
            for(String raw:s.preferences.getString("widget_ids_page_"+p,"").split(","))try{
                int id=Integer.parseInt(raw);AppWidgetProviderInfo info=manager.getAppWidgetInfo(id);
                String provider=info==null?s.preferences.getString("widget_provider_"+id,""):info.provider.flattenToString();
                long user=info==null?s.preferences.getLong("widget_user_"+id,0):c.getSystemService(android.os.UserManager.class).getSerialNumberForUser(info.getProfile());
                JSONObject widget=new JSONObject().put("token",UUID.randomUUID().toString()).put("id",id).put("page",p).put("provider",provider).put("user",user).put("label",info==null?"Widget":java.util.Objects.toString(info.loadLabel(c.getPackageManager()),"Widget")).put("padding",s.preferences.getBoolean("widget_padding_"+id,false));
                for(String key:GEOMETRY)widget.put(key,s.preferences.getInt("widget_"+key+"_"+id,key.startsWith("span")?2:0));widgets.put(widget);
            }catch(NumberFormatException ignored){}
        }
        for(int i=0;i<DockStore.MAX;i++){DockStore.Slot slot=s.dock.slots.get(i);if(slot.widget()&&slot.widgetId>=0){int id=slot.widgetId;JSONObject w=new JSONObject().put("token",UUID.randomUUID().toString()).put("id",id).put("page",0).put("location","dock").put("slot",i).put("provider",slot.provider).put("user",slot.user).put("label",slot.label).put("padding",s.preferences.getBoolean("widget_padding_"+id,false));for(String key:GEOMETRY)w.put(key,key.startsWith("span")?1:0);widgets.put(w);}}
        JSONArray pending=new JSONArray(s.preferences.getString("restore_widgets","[]"));for(int i=0;i<pending.length();i++)widgets.put(pending.getJSONObject(i));
        JSONObject settings=model.exportSettings();settings.getJSONObject("values").put("grid_columns",s.preferences.getInt("grid_columns",4)).put("grid_row_dp",s.preferences.getInt("grid_row_dp",112));
        JSONObject out=new JSONObject().put("format",FORMAT).put("version",4).put("created",System.currentTimeMillis()).put("install",install(c)).put("settings",settings).put("pages",pages).put("page",s.page).put("home",s.homePage()).put("note",s.preferences.getString("note","")).put("widgets",widgets).put("dock",s.dock.json());
        LayeredScene.Document scene=LayeredScene.read(c,false);if(scene!=null)out.put("customScene",scene.json());
        byte[] photo=WallpaperStore.bytes(c);if(photo!=null)out.put("wallpaper",new JSONObject().put("sha256",digest(photo)).put("data",Base64.encodeToString(photo,Base64.NO_WRAP)));
        if(out.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length>MAX_BYTES)throw new IOException("Desktop backup is too large");return out;
    }
    static final class Prepared {
        final JSONObject settings;final List<List<LauncherStore.Item>> pages=new ArrayList<>();final JSONArray pageData,widgets;final JSONArray dock;
        final int page,home;final String note,origin;final byte[] photo;final LayeredScene.Document scene;int folders,shortcuts,cards;
        Prepared(JSONObject input,SettingsModel model)throws Exception {
            if(!FORMAT.equals(input.optString("format"))||(input.optInt("version")!=2&&input.optInt("version")!=3&&input.optInt("version")!=4))throw new JSONException("Not a supported desktop backup");
            settings=PaddingSettings.normalize(input.getJSONObject("settings"));
            JSONObject values=settings.getJSONObject("values");
            if(!values.has("grid_rows"))values.put("grid_rows",0);
            if(!values.has("grid_subgrid"))values.put("grid_subgrid",1);
            if(!values.has("folder_sort"))values.put("folder_sort",0);
            validateSettings(settings,model);
            pageData=input.getJSONArray("pages");if(pageData.length()<1||pageData.length()>LauncherStore.MAX_PAGES)throw new JSONException("Invalid desktop count");
            page=integer(input,"page",0,pageData.length()-1);home=integer(input,"home",0,pageData.length()-1);origin=text(input,"install",200);note=text(input,"note",1024*1024);
            Set<String> ids=new HashSet<>();int[] total={0};
            for(int n=0;n<pageData.length();n++){
                JSONObject desktop=pageData.getJSONObject(n);text(desktop,"name",200);if(!(desktop.get("pattern") instanceof Boolean))throw new JSONException("Invalid desktop layout");
                if(desktop.has("autoGrid")){if(!(desktop.get("autoGrid") instanceof Boolean))throw new JSONException("Invalid fitted grid");if(desktop.getBoolean("autoGrid")){integer(desktop,"columns",3,12);integer(desktop,"rowDp",88,240);}}
                JSONArray items=desktop.getJSONArray("items");if(items.length()>60)throw new JSONException("Too many desktop shortcuts");List<LauncherStore.Item> entries=new ArrayList<>();
                Set<String> cardTypes=new HashSet<>();for(int i=0;i<items.length();i++){JSONObject raw=items.getJSONObject(i);String cardType=CardLayout.type(raw.optString("key"));if(cardType!=null&&!cardTypes.add(cardType))throw new JSONException("Duplicate desktop card type");validateItem(raw,0,ids,total);entries.add(LauncherStore.Item.read(raw,0));count(raw);}pages.add(entries);
            }
            dock=input.has("dock")?input.getJSONArray("dock"):new JSONArray();if(dock.length()>DockStore.MAX)throw new JSONException("Too many dock spaces");
            for(int i=0;i<dock.length();i++){JSONObject slot=dock.getJSONObject(i);if(slot.has("empty")&&(!(slot.get("empty") instanceof Boolean)||slot.has("item")||slot.has("provider")))throw new JSONException("Invalid empty dock space");if(slot.has("item")&&slot.has("provider"))throw new JSONException("Conflicting dock contents");if(slot.has("item")){if(CardLayout.type(slot.getJSONObject("item").optString("key"))!=null||slot.getJSONObject("item").optBoolean("resizable",false))throw new JSONException("Cards belong on desktop pages");validateItem(slot.getJSONObject("item"),0,ids,total);count(slot.getJSONObject("item"));}else if(slot.has("provider")){integer(slot,"widgetId",-1,Integer.MAX_VALUE);String provider=text(slot,"provider",1000);if(ComponentName.unflattenFromString(provider)==null)throw new JSONException("Invalid dock widget");text(slot,"label",512);if(!(slot.get("user") instanceof Number))throw new JSONException("Invalid dock profile");}}
            Set<Integer> dockWidgets=new HashSet<>();
            widgets=input.getJSONArray("widgets");if(widgets.length()>300)throw new JSONException("Too many widgets");Set<String> tokens=new HashSet<>();
            for(int i=0;i<widgets.length();i++){
                JSONObject w=widgets.getJSONObject(i);if(w.has("location")){if(!"dock".equals(text(w,"location",20)))throw new JSONException("Invalid widget location");int index=integer(w,"slot",0,dock.length()-1);if(!dockWidgets.add(index))throw new JSONException("Duplicate dock widget");JSONObject slot=dock.getJSONObject(index);if(!slot.has("provider")||!slot.getString("provider").equals(w.getString("provider"))||slot.getInt("widgetId")!=w.getInt("id")||slot.getLong("user")!=w.getLong("user"))throw new JSONException("Dock widget mismatch");}integer(w,"id",-1,Integer.MAX_VALUE);integer(w,"page",0,pages.size()-1);String provider=text(w,"provider",1000);if(!provider.isEmpty()&&ComponentName.unflattenFromString(provider)==null)throw new JSONException("Invalid widget provider");text(w,"label",512);String token=text(w,"token",200);if(!tokens.add(token))throw new JSONException("Duplicate widget record");
                for(String half:new String[]{"half_x","half_y"})if(w.has(half))integer(w,half,0,1);
                integer(w,"cell_x",0,11);integer(w,"cell_y",0,119);integer(w,"span_x",1,12);integer(w,"span_y",1,12);if(!(w.get("padding") instanceof Boolean)||!(w.get("user") instanceof Number))throw new JSONException("Invalid widget placement");
            }
            for(int i=0;i<dock.length();i++)if(dock.getJSONObject(i).has("provider")&&!dockWidgets.contains(i))throw new JSONException("Missing dock widget placement");
            scene=input.has("customScene")?LayeredScene.parse(input.getJSONObject("customScene")):null;
            if(input.has("wallpaper")&&!(input.get("wallpaper") instanceof JSONObject))throw new JSONException("Invalid wallpaper record");JSONObject wallpaper=input.optJSONObject("wallpaper");if(wallpaper!=null){String encoded=text(wallpaper,"data",3*1024*1024);photo=Base64.decode(encoded,Base64.DEFAULT);if(!digest(photo).equals(text(wallpaper,"sha256",64)))throw new JSONException("Wallpaper checksum failed");WallpaperStore.validate(photo);}else photo=null;
        }
        private void count(JSONObject item)throws JSONException {if(CardLayout.type(item.getString("key"))!=null)cards++;else if("folder".equals(item.getString("key")))folders++;else shortcuts++;JSONArray children=item.getJSONArray("children");for(int i=0;i<children.length();i++)count(children.getJSONObject(i));}
        String summary(){return pages.size()+" desktops, "+folders+" folders, "+shortcuts+" shortcuts"+(cards>0?", "+cards+" desktop cards":"")+(widgets.length()>0?", "+widgets.length()+" widget placements":"")+".\n\nIncludes launcher settings, dock spaces, notes, photo wallpaper and your applied layered scene. Android widgets may need permission again after reinstalling. Current desktop contents will be replaced. Undo is available.";}
        void apply(Context c,SettingsModel model)throws Exception {apply(c,model,false,false);}
        void apply(Context c,SettingsModel model,boolean keepWidgetBindings,boolean keepNotes)throws Exception {
            LauncherStore s=model.store;Map<String,?> previousPreferences=s.preferences.getAll();JSONObject values=settings.getJSONObject("values");JSONArray oldIds=new JSONArray();
            for(String key:s.preferences.getAll().keySet())if(key.startsWith("widget_ids_page_"))for(String id:s.preferences.getString(key,"").split(","))try{oldIds.put(Integer.parseInt(id));}catch(NumberFormatException ignored){}
            for(DockStore.Slot slot:s.dock.slots)if(slot.widgetId>=0)oldIds.put(slot.widgetId);
            JSONArray nextDock=new JSONArray(dock.toString());
            byte[] previousPhoto=WallpaperStore.bytes(c);LayeredScene.Document previousScene=LayeredScene.read(c,false);SceneShelf.preserve(c,previousScene,scene);LayeredScene.write(c,scene,false);try{WallpaperStore.write(c,photo);}catch(Exception error){LayeredScene.write(c,previousScene,false);throw error;}
            // All values and layout records have already been checked. No Activity or app is launched from a backup.
            Map<SettingsModel.Spec,Integer> oldValues=new LinkedHashMap<>();for(Iterator<String> it=values.keys();it.hasNext();){String key=it.next();if(key.equals("cloud_ai"))continue;SettingsModel.Spec spec=model.specs.get(key);oldValues.put(spec,spec.get.getAsInt());}for(SettingsModel.Spec spec:oldValues.keySet())spec.put.accept(values.getInt(spec.id));if(values.has("wallpaper_source"))model.specs.get("wallpaper_source").put.accept(values.getInt("wallpaper_source"));
            SharedPreferences.Editor edit=s.preferences.edit();for(String key:s.preferences.getAll().keySet())if(key.startsWith("desktop_name_")||key.startsWith("folder_pattern_page_")||key.startsWith("auto_grid_")||key.startsWith("widget_"))edit.remove(key);
            JSONArray layout=new JSONArray();for(int p=0;p<pages.size();p++){JSONArray items=new JSONArray();for(LauncherStore.Item item:pages.get(p))items.put(item.json());layout.put(items);JSONObject d=pageData.getJSONObject(p);edit.putString("desktop_name_"+p,d.getString("name")).putBoolean("folder_pattern_page_"+p,d.getBoolean("pattern"));if(d.optBoolean("autoGrid",false))edit.putBoolean(AutoGrid.key("enabled",p),true).putInt(AutoGrid.key("grid_columns",p),d.getInt("columns")).putInt(AutoGrid.key("grid_row_dp",p),d.getInt("rowDp"));}
            JSONObject targets=settings.optJSONObject("gestureTargets");for(String[] gesture:GestureAssignments.GESTURES)edit.remove(gesture[0]+"_target");if(targets!=null)for(Iterator<String> it=targets.keys();it.hasNext();){String key=it.next();edit.putString(key+"_target",targets.getString(key));}
            AppWidgetManager manager=AppWidgetManager.getInstance(c);Set<Integer> reused=new HashSet<>();Map<Integer,List<Integer>> perPage=new HashMap<>();JSONArray pending=new JSONArray();
            for(int i=0;i<widgets.length();i++){
                JSONObject w=widgets.getJSONObject(i);int id=w.getInt("id");AppWidgetProviderInfo info=null;try{if(origin.equals(install(c))&&id>=0)info=manager.getAppWidgetInfo(id);}catch(RuntimeException ignored){}
                long user=info==null?-1:c.getSystemService(android.os.UserManager.class).getSerialNumberForUser(info.getProfile());
                if(info!=null&&info.provider.flattenToString().equals(w.getString("provider"))&&user==w.getLong("user")&&reused.add(id)){
                    if(w.optString("location").equals("dock"))nextDock.getJSONObject(w.getInt("slot")).put("widgetId",id);else{int p=w.getInt("page");perPage.computeIfAbsent(p,key->new ArrayList<>()).add(id);}geometry(edit,id,w);
                }else{if(w.optString("location").equals("dock")){nextDock.getJSONObject(w.getInt("slot")).put("widgetId",-1);}pending.put(new JSONObject(w.toString()).put("id",-1));}
            }
            for(Map.Entry<Integer,List<Integer>> entry:perPage.entrySet()){StringBuilder ids=new StringBuilder();for(int id:entry.getValue()){if(ids.length()>0)ids.append(',');ids.append(id);}edit.putString("widget_ids_page_"+entry.getKey(),ids.toString());}
            edit.putString("dock_slots",nextDock.toString()).putString("layout",layout.toString()).putInt("page_count",pages.size()).putInt("page",page).putInt("home_page",home).putString("note",keepNotes?s.preferences.getString("note",""):note).putBoolean("seeded",true).putBoolean("appsSeeded",true).putString("restore_widgets",pending.toString()).putBoolean("padding_expands_073",true).remove("sort_undo_page").remove("sort_undo_pages").remove("sort_undo_ids").remove("pending_widget_restore");
            if(!edit.commit()){restorePreferences(s.preferences,previousPreferences);for(Map.Entry<SettingsModel.Spec,Integer> entry:oldValues.entrySet())entry.getKey().put.accept(entry.getValue());if(oldValues.containsKey(model.specs.get("wallpaper_source")))model.specs.get("wallpaper_source").put.accept(oldValues.get(model.specs.get("wallpaper_source")));WallpaperStore.write(c,previousPhoto);LayeredScene.write(c,previousScene,false);throw new IOException("Could not save restored desktops");}
            s.dock.load();s.pages.clear();s.pages.addAll(pages);s.page=page;s.save();SceneRandomizer.reset(s);
            if(!keepWidgetBindings){LauncherWidgetHost host=new LauncherWidgetHost(c);for(int i=0;i<oldIds.length();i++){int id=oldIds.getInt(i);if(!reused.contains(id))try{host.deleteAppWidgetId(id);}catch(RuntimeException ignored){}}}
        }
    }
    private static void restorePreferences(SharedPreferences p,Map<String,?> values){SharedPreferences.Editor e=p.edit().clear();for(Map.Entry<String,?> entry:values.entrySet()){String k=entry.getKey();Object v=entry.getValue();if(v instanceof String)e.putString(k,(String)v);else if(v instanceof Integer)e.putInt(k,(Integer)v);else if(v instanceof Long)e.putLong(k,(Long)v);else if(v instanceof Float)e.putFloat(k,(Float)v);else if(v instanceof Boolean)e.putBoolean(k,(Boolean)v);}e.commit();}
    static void geometry(SharedPreferences.Editor edit,int id,JSONObject w)throws JSONException {for(String key:GEOMETRY)edit.putInt("widget_"+key+"_"+id,w.optInt(key,0));edit.putBoolean("widget_padding_"+id,w.getBoolean("padding")).putString("widget_provider_"+id,w.getString("provider")).putLong("widget_user_"+id,w.getLong("user"));}
    static int integer(JSONObject j,String key,int min,int max)throws JSONException {Object value=j.get(key);if(!(value instanceof Number)||!Double.isFinite(((Number)value).doubleValue())||((Number)value).doubleValue()!=((Number)value).longValue()||((Number)value).longValue()<min||((Number)value).longValue()>max)throw new JSONException("Invalid "+key);return ((Number)value).intValue();}
    static String text(JSONObject j,String key,int max)throws JSONException {Object value=j.get(key);if(!(value instanceof String)||((String)value).length()>max)throw new JSONException("Invalid "+key);return (String)value;}
    private static void validateItem(JSONObject item,int depth,Set<String> ids,int[] total)throws JSONException {
        if(++total[0]>20000||depth>2)throw new JSONException("Too many nested shortcuts");String id=text(item,"id",200);if(id.isEmpty()||id.startsWith("card:")||id.startsWith("widget:")||!ids.add(id))throw new JSONException("Duplicate shortcut identity");String key=text(item,"key",2048);if(key.isEmpty())throw new JSONException("Empty shortcut");if(key.startsWith("card:")){if(CardLayout.type(key)==null||depth!=0||item.has("shortcutPackage"))throw new JSONException("Invalid desktop card");integer(item,"cardWidth",2,12);integer(item,"cardHeight",2,12);}if(item.has("resizable")){if(!(item.get("resizable") instanceof Boolean)||depth!=0||key.equals("folder")||key.startsWith("card:"))throw new JSONException("Invalid resizable app tile");if(item.getBoolean("resizable")){integer(item,"appWidth",1,12);integer(item,"appHeight",1,12);}}text(item,"label",512);integer(item,"cellX",-1,11);integer(item,"cellY",-1,119);
        for(String name:new String[]{"x","y"}){Object value=item.get(name);if(!(value instanceof Number)||!Double.isFinite(((Number)value).doubleValue())||((Number)value).doubleValue()< -1||((Number)value).doubleValue()>1)throw new JSONException("Invalid shortcut position");}
        for(String half:new String[]{"halfX","halfY"})if(item.has(half))integer(item,half,0,1);
        if(item.has("folderSort")){if(!key.equals("folder"))throw new JSONException("Sort order belongs to a folder");integer(item,"folderSort",0,FolderOrder.NAMES.length-1);}
        if(!(item.get("fixed") instanceof Boolean))throw new JSONException("Invalid shortcut state");JSONArray children=item.getJSONArray("children");if(children.length()>1000||children.length()>0&&!key.equals("folder"))throw new JSONException("Invalid folder contents");for(int i=0;i<children.length();i++)validateItem(children.getJSONObject(i),depth+1,ids,total);
        if(item.has("shortcutPackage")){text(item,"shortcutPackage",300);text(item,"shortcutId",1000);if(!(item.get("shortcutUser") instanceof Number))throw new JSONException("Invalid shortcut profile");}
    }
    static void validateSettings(JSONObject settings,SettingsModel model)throws JSONException {
        if(!"nth-desktop-3d-settings".equals(settings.optString("format"))||settings.optInt("version")!=1)throw new JSONException("Unsupported settings record");JSONObject values=settings.getJSONObject("values");
        for(Iterator<String> it=values.keys();it.hasNext();){String key=it.next();if(key.equals("cloud_ai"))continue;SettingsModel.Spec spec=model.specs.get(key);if(spec==null)throw new JSONException("Unknown setting "+key);integer(values,key,spec.min,spec.max);}
        if(settings.has("gestureTargets")&&!(settings.get("gestureTargets") instanceof JSONObject))throw new JSONException("Invalid gesture targets");JSONObject targets=settings.optJSONObject("gestureTargets");if(targets!=null)for(Iterator<String> it=targets.keys();it.hasNext();){String key=it.next();if(!key.startsWith("gesture_")||!model.specs.containsKey(key))throw new JSONException("Invalid gesture");text(targets,key,2048);}
    }
    private DesktopBackup(){}
}
