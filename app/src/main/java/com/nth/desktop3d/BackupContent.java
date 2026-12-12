package com.nth.desktop3d;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import java.io.IOException;
import java.util.*;
import org.json.*;

/** User-authored state shared across desktops and named presets. */
final class BackupContent {
    private static final String[] TEXT={"nota_draft","card_weather_city"};
    private static final String[] FLAGS={"nota_web_always","gesture_hide_status","card_weather_fahrenheit","card_weather_location"};
    private static final String[] FEED_LISTS={"sources","saved","cache"};
    private static final String[] FEED_SETS={"hidden","read","interests"};

    static JSONObject capture(Context context,LauncherStore store)throws Exception {
        SharedPreferences prefs=store.preferences,feed=context.getSharedPreferences("nth_native_feed",0);
        JSONObject content=new JSONObject(),cards=new JSONObject(),news=new JSONObject();
        for(String key:TEXT)if(prefs.contains(key))cards.put(key,prefs.getString(key,""));
        for(String key:FLAGS)if(prefs.contains(key))cards.put(key,prefs.getBoolean(key,false));
        cards.put("menuStyle",store.menuStyle).put("scene_creator_step",prefs.getInt("scene_creator_step",0))
            .put("card_bookmarks",new JSONArray(prefs.getString("card_bookmarks","[]")));
        for(String key:FEED_LISTS)if(feed.contains(key))news.put(key,new JSONArray(feed.getString(key,"[]")));
        for(String key:FEED_SETS)if(feed.contains(key))news.put(key,new JSONArray(feed.getStringSet(key,Collections.emptySet())));
        news.put("updated",feed.getLong("updated",0));
        String chats=context.getSharedPreferences("nota_conversations",0).getString("document",null);
        if(chats!=null)content.put("conversations",new JSONObject(chats));
        return content.put("desktop",cards).put("feed",news);
    }

    static void validate(JSONObject content)throws Exception {
        JSONObject desktop=content.getJSONObject("desktop"),feed=content.getJSONObject("feed");
        for(String key:TEXT)if(desktop.has(key))DesktopBackup.text(desktop,key,1024*1024);
        for(String key:FLAGS)if(desktop.has(key)&&!(desktop.get(key) instanceof Boolean))throw new JSONException("Invalid "+key);
        DesktopBackup.integer(desktop,"menuStyle",0,2);
        DesktopBackup.integer(desktop,"scene_creator_step",0,3);
        JSONArray bookmarks=desktop.getJSONArray("card_bookmarks");
        if(bookmarks.length()>20)throw new JSONException("Too many reading links");
        for(int i=0;i<bookmarks.length();i++){
            JSONObject item=bookmarks.getJSONObject(i);
            Uri uri=Uri.parse(DesktopBackup.text(item,"url",2048));
            if(!("https".equalsIgnoreCase(uri.getScheme())||"http".equalsIgnoreCase(uri.getScheme()))||uri.getHost()==null)throw new JSONException("Invalid reading link");
            DesktopBackup.text(item,"title",2048);
        }
        for(String key:FEED_LISTS)if(feed.has(key)){
            JSONArray items=feed.getJSONArray(key);
            if(items.length()>(key.equals("sources")?12:240))throw new JSONException("Too many feed records");
            for(int i=0;i<items.length();i++){
                JSONObject item=items.getJSONObject(i);
                String url=item.getString("url");
                if(FeedParser.https(url,url).isEmpty())throw new JSONException("Invalid feed address");
                DesktopBackup.text(item,key.equals("sources")?"name":"title",65536);
                if(key.equals("sources")){item.getString("topic");item.getBoolean("enabled");}
            }
        }
        for(String key:FEED_SETS)if(feed.has(key)){
            JSONArray items=feed.getJSONArray(key);
            if(items.length()>500)throw new JSONException("Too many feed preferences");
            for(int i=0;i<items.length();i++)if(!(items.get(i) instanceof String))throw new JSONException("Invalid feed preference");
        }
        if(!(feed.get("updated") instanceof Number))throw new JSONException("Invalid feed timestamp");
        if(content.has("conversations")){
            JSONObject doc=content.getJSONObject("conversations");
            // The runtime reader recovers malformed documents with an empty chat. A restore must reject such loss.
            NotaConversation parsed=new NotaConversation(doc.toString());
            JSONArray chats=doc.getJSONArray("chats");
            if(chats.length()!=parsed.chats.size()||!doc.getString("current").equals(parsed.current().id))throw new JSONException("Invalid Nota history");
            Set<String> ids=new HashSet<>();
            for(int i=0;i<chats.length();i++){
                JSONObject chat=chats.getJSONObject(i);NotaConversation.Chat actual=parsed.chats.get(i);
                if(!ids.add(chat.getString("id"))||!actual.id.equals(chat.getString("id"))||actual.turns.size()!=chat.getJSONArray("turns").length())throw new JSONException("Invalid Nota conversation");
            }
        }
    }

    static void apply(Context context,LauncherStore store,JSONObject content,JSONArray photos)throws Exception {
        JSONObject desktop=content.getJSONObject("desktop"),feed=content.getJSONObject("feed");
        SharedPreferences.Editor editor=store.preferences.edit();
        for(String key:TEXT){editor.remove(key);if(desktop.has(key))editor.putString(key,desktop.getString(key));}
        for(String key:FLAGS){editor.remove(key);if(desktop.has(key))editor.putBoolean(key,desktop.getBoolean(key));}
        editor.putString("card_bookmarks",desktop.getJSONArray("card_bookmarks").toString())
            .putString("card_photo_uris",photos.toString()).remove("card_weather_cache").remove("weather_reports_v2")
            .remove("weatherapi_card_consent").remove("weatherapi_nota_consent")
            .putInt("scene_creator_step",desktop.getInt("scene_creator_step")).putInt("menuStyle",desktop.getInt("menuStyle"));
        commit(editor);
        store.menuStyle=desktop.getInt("menuStyle");
        SharedPreferences.Editor news=context.getSharedPreferences("nth_native_feed",0).edit();
        for(String key:FEED_LISTS){news.remove(key);if(feed.has(key))news.putString(key,feed.getJSONArray(key).toString());}
        for(String key:FEED_SETS){
            news.remove(key);
            if(feed.has(key)){Set<String> values=new LinkedHashSet<>();JSONArray items=feed.getJSONArray(key);
                for(int i=0;i<items.length();i++)values.add(items.getString(i));news.putStringSet(key,values);}
        }
        commit(news.putLong("updated",feed.getLong("updated")));
        SharedPreferences.Editor nota=context.getSharedPreferences("nota_conversations",0).edit().remove("document");
        if(content.has("conversations"))nota.putString("document",content.getJSONObject("conversations").toString());
        commit(nota);
    }
    private static void commit(SharedPreferences.Editor editor)throws IOException {
        if(!editor.commit())throw new IOException("Could not save restored content");
    }
    private BackupContent(){}
}
