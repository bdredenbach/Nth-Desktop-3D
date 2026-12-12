package com.nth.desktop3d;

import android.app.*;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.function.BooleanSupplier;

/** Native feed UI with deterministic publisher transport; no external network required. */
public final class FeedSmoke {
    private final Instrumentation test;private final MainActivity activity;private final String output;private NativeFeedPage page;
    public FeedSmoke(Instrumentation test,MainActivity activity,String output){this.test=test;this.activity=activity;this.output=output;}
    public void run()throws Exception{
        SharedPreferences prefs=activity.getSharedPreferences("nth_native_feed",0);Map<String,?> before=prefs.getAll();AtomicBoolean offline=new AtomicBoolean(false);
        try{
            verifyPublisherUpgrade(prefs);
            main(()->{prefs.edit().clear().commit();FeedRepository repo=new FeedRepository(activity);repo.sources.clear();repo.sources.add(new FeedRepository.Source("Test Science","https://publisher.example/science.xml","Science",true));repo.sources.add(new FeedRepository.Source("Unavailable World","https://publisher.example/world.xml","World",true));repo.replaceSource(repo.sources.get(1),Collections.singletonList(new FeedParser.Entry("Cached world headline","https://publisher.example/cached","Retained when publisher is unavailable","Unavailable World","World",100)));repo.updated=System.currentTimeMillis();repo.save();});
            // Run the production parser on Android's SAX implementation (including its DTD rejection).
            String xml="<rss><channel><item><title>Crystal science story</title><link>https://publisher.example/science-story</link><description><![CDATA[<p>A real parsed excerpt.</p>]]></description><pubDate>Fri, 13 Nov 2026 12:00:00 GMT</pubDate></item></channel></rss>";
            FeedRepository.Fetcher transport=source->{if(offline.get()||source.name.contains("Unavailable"))throw new IOException("Fixture offline");return FeedParser.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),source.url,source.name,source.topic);};
            try{FeedParser.parse(new ByteArrayInputStream("<!DOCTYPE rss [<!ENTITY x SYSTEM 'file:///etc/passwd'>]><rss/>".getBytes(StandardCharsets.UTF_8)),"https://publisher.example/feed","Test","Science");throw new AssertionError("Android parser accepted DTD");}catch(org.xml.sax.SAXException expected){}
            main(()->{LinearLayout panel=(LinearLayout)invoke("openPanel",new Class[]{String.class},"Nth Feed");page=new NativeFeedPage(activity,new NativeFeedPage.Host(){public void cards(){}public void settings(){}},transport);set("nativeFeed",page);panel.addView(page,new LinearLayout.LayoutParams(-1,0,1));});
            click("Refresh");await(()->has("Crystal science story")&&has("Cached world headline")&&hasContains("Cached headlines retained"),"Partial refresh did not merge success and preserve failed publisher cache");capture("native-feed-headlines");
            tap(find(v->android.text.TextUtils.equals("Save story: Crystal science story",v.getContentDescription())));click("Saved");check(has("Crystal science story"),"Saved story missing");main(()->{FeedRepository reloaded=new FeedRepository(activity);check(reloaded.isSaved("https://publisher.example/science-story"),"Saved story did not persist");check(reloaded.cache.size()==2,"Refresh cache not persisted");});capture("native-feed-saved");
            click("News");main(()->((EditText)find(v->v instanceof EditText)).setText("no-such-story"));check(has("No headlines match your search."),"Search empty state missing");main(()->((EditText)find(v->v instanceof EditText)).setText(""));
            click("Sources");main(()->{Switch science=(Switch)find(v->v instanceof Switch&&"Science".contentEquals(((Switch)v).getText()));check(science!=null,"Interest control missing");science.performClick();});check(new FeedRepository(activity).interests.contains("Science"),"Interest did not persist");capture("native-feed-sources");
            main(()->{Switch toggle=(Switch)find(v->v instanceof Switch&&((Switch)v).getText().toString().startsWith("Unavailable World"));check(toggle!=null,"Publisher toggle missing");toggle.performClick();});click("News");check(!has("Cached world headline"),"Disabled publisher still displayed");
            offline.set(true);click("Refresh");await(()->hasContains("Could not refresh"),"Offline refresh status missing");check(has("Crystal science story"),"Offline refresh discarded cached stories");capture("native-feed-offline");
            tap(find(v->android.text.TextUtils.equals("Read story: Crystal science story",v.getContentDescription())));await(()->find(v->v instanceof WebView)!=null,"Article did not open inside launcher");
            AtomicReference<String> article=new AtomicReference<>();main(()->{WebView web=(WebView)find(v->v instanceof WebView);WebViewClient production=web.getWebViewClient();check(!web.getSettings().getAllowFileAccess()&&!web.getSettings().getAllowContentAccess()&&web.getSettings().getMixedContentMode()==WebSettings.MIXED_CONTENT_NEVER_ALLOW,"Reader security settings missing");web.setWebViewClient(new WebViewClient(){@Override public void onPageStarted(WebView view,String url,Bitmap icon){production.onPageStarted(view,url,icon);}@Override public WebResourceResponse shouldInterceptRequest(WebView view,WebResourceRequest request){return new WebResourceResponse("text/html","UTF-8",new ByteArrayInputStream("<html><body><h1>Publisher article fixture</h1></body></html>".getBytes(StandardCharsets.UTF_8)));}@Override public void onPageFinished(WebView view,String url){production.onPageFinished(view,url);view.evaluateJavascript("document.body.innerText",article::set);}});web.loadUrl("https://publisher.example/science-story");});await(()->article.get()!=null&&article.get().contains("Publisher article fixture"),"Internal publisher WebView did not render");capture("native-feed-reader");click("‹ Feed");await(()->has("Crystal science story")&&find(v->v instanceof WebView)==null,"Reader did not return to feed");
            main(()->{page.repository.hidden.add("https://publisher.example/science-story");page.repository.save();});click("Sources");click("Restore hidden stories");click("News");await(()->has("For you")&&has("Crystal science story"),"Restoring hidden stories failed");
            main(()->{page.pause();page.dispose();invoke("closePanel",new Class[0]);});
        }finally{main(()->{if(page!=null)page.dispose();invoke("closePanel",new Class[0]);SharedPreferences.Editor edit=prefs.edit().clear();for(Map.Entry<String,?> entry:before.entrySet()){Object value=entry.getValue();if(value instanceof String)edit.putString(entry.getKey(),(String)value);else if(value instanceof Long)edit.putLong(entry.getKey(),(Long)value);else if(value instanceof Boolean)edit.putBoolean(entry.getKey(),(Boolean)value);else if(value instanceof Integer)edit.putInt(entry.getKey(),(Integer)value);else if(value instanceof Set)edit.putStringSet(entry.getKey(),new HashSet<>((Set<String>)value));}edit.commit();});}
    }
    private void verifyPublisherUpgrade(SharedPreferences prefs) throws Exception {
        prefs.edit().clear().commit();
        FeedRepository old=new FeedRepository(activity);
        check(old.sources.size()==4 && old.sources.stream().noneMatch(s->s.url.contains("bbci.")),
                "New installation still uses former news feeds");
        old.sources.clear();
        old.sources.add(new FeedRepository.Source("BBC News · World","https://feeds.bbci.co.uk/news/world/rss.xml","World",false));
        old.sources.add(new FeedRepository.Source("BBC News · Technology","https://feeds.bbci.co.uk/news/technology/rss.xml","Technology",true));
        old.sources.add(new FeedRepository.Source("Personal","https://example.org/custom","Science",true));
        FeedParser.Entry saved=new FeedParser.Entry("Kept","https://example.org/kept","Summary","BBC News · World","World",123);
        old.saved.add(saved);old.cache.add(saved);old.read.add(saved.url);old.updated=99;old.save();
        FeedRepository changed=new FeedRepository(activity);
        check(changed.sources.size()==4 && !changed.sources.get(0).enabled && changed.sources.get(1).url.equals(NotaHeadlines.TECHNOLOGY.url)
                && changed.sources.get(2).url.equals("https://example.org/custom") && !changed.sources.get(3).enabled,
                "Feed upgrade lost a switch, custom source or publisher");
        check(changed.isSaved(saved.url) && changed.read.contains(saved.url) && changed.cache.isEmpty() && changed.updated==0,
                "Feed upgrade lost saved data or reused old publisher cache");
        changed.sources.remove(0);
        changed.save();
        check(new FeedRepository(activity).sources.size()==3,"Removed source reappeared");
        String item="<rss xmlns:dc='http://purl.org/dc/elements/1.1/'><channel><item><title>Test</title>"
                +"<dc:creator>Sample Author</dc:creator><link>https://www.eff.org/story</link></item></channel></rss>";
        NotaHeadlines tech=NotaHeadlines.TECHNOLOGY;
        List<FeedParser.Entry> parsed=FeedParser.parse(new ByteArrayInputStream(item.getBytes(StandardCharsets.UTF_8)),
                tech.url,tech.label(),tech.topic);
        FeedParser.Entry cached=FeedRepository.decode(FeedRepository.encode(parsed)).get(0);
        check("Sample Author".equals(cached.author) && NotaHeadlines.forEntry(cached)==tech,"Credit missing after caching");
    }
    private Object invoke(String name,Class<?>[] types,Object...args){try{Method m=MainActivity.class.getDeclaredMethod(name,types);m.setAccessible(true);return m.invoke(activity,args);}catch(Exception e){throw new AssertionError(e);}}
    private void set(String name,Object value){try{Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);f.set(activity,value);}catch(Exception e){throw new AssertionError(e);}}
    private View find(java.util.function.Predicate<View> match){return find(activity.getWindow().getDecorView(),match);}private View find(View root,java.util.function.Predicate<View> match){if(root.getVisibility()!=View.VISIBLE)return null;if(match.test(root))return root;if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++){View found=find(((ViewGroup)root).getChildAt(i),match);if(found!=null)return found;}return null;}
    private boolean has(String text){return find(v->v instanceof TextView&&text.contentEquals(((TextView)v).getText()))!=null;}private boolean hasContains(String text){return find(v->v instanceof TextView&&((TextView)v).getText().toString().contains(text))!=null;}
    private void click(String text){AtomicReference<View> found=new AtomicReference<>();main(()->found.set(find(v->v instanceof Button&&text.contentEquals(((Button)v).getText()))));check(found.get()!=null,"Feed button missing: "+text);tap(found.get());}
    private void tap(View view){check(view!=null,"Feed action missing");await(()->view.isAttachedToWindow()&&view.getWidth()>0&&view.getHeight()>0&&!view.isLayoutRequested()&&!page.isLayoutRequested(),"Feed control was not laid out");main(()->view.requestRectangleOnScreen(new android.graphics.Rect(0,0,view.getWidth(),view.getHeight()),true));SystemClock.sleep(250);await(()->!view.isLayoutRequested()&&!page.isLayoutRequested(),"Feed layout did not settle before native input");int[] xy=new int[2];main(()->view.getLocationOnScreen(xy));long time=SystemClock.uptimeMillis();for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}){MotionEvent event=MotionEvent.obtain(time,SystemClock.uptimeMillis(),action,xy[0]+view.getWidth()/2f,xy[1]+view.getHeight()/2f,0);event.setSource(InputDevice.SOURCE_TOUCHSCREEN);check(test.getUiAutomation().injectInputEvent(event,true),"Native feed tap failed");event.recycle();}SystemClock.sleep(250);}
    private void main(Runnable run){test.runOnMainSync(run);}private void await(BooleanSupplier condition,String message){long until=SystemClock.uptimeMillis()+12000;while(SystemClock.uptimeMillis()<until){AtomicBoolean ok=new AtomicBoolean();main(()->ok.set(condition.getAsBoolean()));if(ok.get())return;SystemClock.sleep(100);}throw new AssertionError(message);}private void check(boolean ok,String text){if(!ok)throw new AssertionError(text);}
    private void capture(String name)throws Exception{SystemClock.sleep(600);Bitmap bitmap=test.getUiAutomation().takeScreenshot();check(bitmap!=null,"No feed screenshot");File directory=output==null?new File(test.getTargetContext().getExternalFilesDir(null),"verification"):new File(output);directory.mkdirs();try(FileOutputStream out=new FileOutputStream(new File(directory,name+".png"))){bitmap.compress(Bitmap.CompressFormat.PNG,100,out);}finally{bitmap.recycle();}}
}
