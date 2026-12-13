package com.nth.desktop3d;

import android.app.*;
import android.content.*;
import android.os.SystemClock;
import android.widget.*;
import org.json.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Deterministic provider fixtures, actual consent cancellation, and native source-link controls. */
public final class LiveQuestions095Smoke extends Trial093Support {
    private static final Clock CLOCK=Clock.fixed(Instant.parse("2026-11-17T02:00:00Z"),ZoneId.of("America/New_York"));
    private static final String FACT="A rainbow is caused by reflection and refraction of sunlight in water droplets.";
    public LiveQuestions095Smoke(Instrumentation test,MainActivity activity,String output){super(test,activity,output);}
    public void run()throws Exception{snapshot();boolean consent=store.preferences.getBoolean("cloud_ai",false);try{engine();consent();ui();ageChoice();}finally{main(()->store.preferences.edit().putBoolean("cloud_ai",consent).apply());restore();}}
    private static final String SCHEDULE="https://example.org/bills/schedule";
    private static final String MATCH="Buffalo Bills play Verified Opponent on November 22, 2026 at 1:00 PM EST.";
    private static String result(String text, String title, String url, boolean searched)throws Exception{
        JSONArray refs=new JSONArray();
        if(url!=null)refs.put(new JSONObject().put("title",title).put("url",url));
        return new JSONObject().put("text",text).put("sources",refs).put("searched",searched).toString();
    }
    private static final class Fake implements LiveQuestions.Transport {
        final AtomicInteger gets=new AtomicInteger(),posts=new AtomicInteger();final List<String> urls=new ArrayList<>();String prompt="",generated;
        boolean failCloud,block;String search,second;final CountDownLatch entered=new CountDownLatch(1),released=new CountDownLatch(1);
        Fake()throws Exception{
            search=result(MATCH,"Buffalo Bills schedule",SCHEDULE,true);
            generated=new JSONObject().put("text",new JSONObject().put("answer","Rainbows form when sunlight is reflected and refracted in water droplets.").put("uncertain",false).put("citations",new JSONArray().put(new JSONObject().put("source",1).put("quote",FACT))).toString()).toString();
        }
        public String get(String url)throws Exception{
            gets.incrementAndGet();urls.add(url);if(block){entered.countDown();released.await(8,TimeUnit.SECONDS);}
            if(url.contains("wikipedia.org"))return new JSONObject().put("query",new JSONObject().put("pages",new JSONArray().put(new JSONObject().put("title","Rainbow").put("index",1).put("fullurl","https://en.wikipedia.org/wiki/Rainbow").put("extract",FACT)))).toString();
            if(url.equals(LiveQuestions.CAPABILITIES))return new JSONObject().put("chatVersion",1).toString();
            throw new AssertionError("Unexpected direct network lookup");
        }
        public String post(String url,String json)throws Exception{
            posts.incrementAndGet();prompt=json;if(failCloud)throw new java.io.IOException("Quota");
            if(url.equals(LiveQuestions.CHAT)){
                JSONObject request=new JSONObject(json);
                checkRequest("search".equals(request.getString("mode")) && request.getBoolean("consentAccepted")
                        && !request.has("launcherContext") && !json.contains("PRIVATE_SETTINGS_SENTINEL"));
                return posts.get()>1 && second!=null?second:search;
            }
            checkRequest(url.equals(LiveQuestions.GATEWAY));
            return generated;
        }
        private static void checkRequest(boolean valid){if(!valid)throw new AssertionError("Wrong search mode, consent, context or endpoint");}
        public void cancel(){released.countDown();}
    }
    private void engine()throws Exception{
        LiveQuestions engine=new LiveQuestions(CLOCK);Fake fake=new Fake();LiveAnswer next=engine.answer("Who do the Buffalo Bills play next?","PRIVATE_SETTINGS_SENTINEL",fake,()->true);
        check(next.text.contains("Verified Opponent") && next.text.contains("1:00 PM EST")
                && next.sources.size()==1 && SCHEDULE.equals(next.sources.get(0).url)
                && next.checkedAt==CLOCK.millis() && fake.posts.get()==1,"Dated, sourced schedule lost");
        String bills="NFL Buffalo Bills next game";
        for(String status : new String[]{"preseason","playoff","kickoff time to be confirmed"}){
            Fake provider=new Fake();provider.search=result(MATCH.replace("at 1:00 PM EST",status),"Bills schedule",SCHEDULE,true);
            check(engine.answer(bills,"",provider,()->true).text.contains(status),"Changed the cited schedule");
        }
        for(String invalid : new String[]{MATCH.replace("2026","2025"),MATCH+" Canceled",MATCH+" Postponed",
                "Buffalo Bills play Verified Opponent", "Other team plays on 2026-11-28"}){
            Fake provider=new Fake();provider.search=result(invalid,"Bills schedule",SCHEDULE,true);
            check(engine.answer(bills,"",provider,()->true).searchFallback,"Invalid fixture presented as verified");
        }
        for(String bad : new String[]{result(MATCH,"Bills",null,true),result(MATCH,"Bills",SCHEDULE,false),
                result(MATCH,"Bills","http://example.org/schedule",true),result(MATCH,"Unrelated","https://example.org/other",true)}){
            Fake provider=new Fake();provider.search=bad;
            check(engine.answer(bills,"",provider,()->true).searchFallback,"Unsourced schedule accepted");
        }
        Fake sameCity=new Fake();
        sameCity.search=result("The Buffalo Sabres play on 2026-11-22.","Buffalo Sabres schedule","https://example.org/sabres",true);
        check(engine.answer(bills,"",sameCity,()->true).searchFallback,"Another team in the same city was accepted");
        sameCity.search=result(MATCH,"Buffalo Sabres schedule","https://example.org/sabres",true);
        check(engine.answer(bills,"",sameCity,()->true).searchFallback,"Wrong club cited for the answer");
        Fake abbreviated=new Fake();
        abbreviated.search=result(MATCH.replace("November","Nov."),"Buffalo Bills schedule",SCHEDULE,true);
        check(!engine.answer("Who do the Buffalo Bills play next week?", "",abbreviated,()->true).searchFallback,
                "Valid dated schedule rejected");
        Fake ambiguous=new Fake();
        LiveAnswer clarify=engine.answer("Who do the Giants play next?","",ambiguous,()->true);
        check(clarify.searchFallback&&clarify.text.contains("New York Giants")&&clarify.text.contains("San Francisco Giants")
                && ambiguous.posts.get()==0,"An ambiguous team was guessed");
        String phone="What battery life did a Pixel 10 review measure?";
        String measurement="Pixel 10 lasted 12 hours browsing.",title="Pixel 10 review",url="https://example.org/review";
        String valid=result(measurement,title,url,true);
        Fake review=new Fake();review.search=valid;
        check(engine.answer(phone,"PRIVATE_SETTINGS_SENTINEL",review,()->true).text.contains("12 hours browsing")
                && review.posts.get()==1,"Sourced measured review missing");
        Fake natural=new Fake();
        natural.search=result("Pixel 10 Pro lasted 12 hours browsing.","Pixel 10 Pro review","https://example.org/review",true);
        check(engine.answer("How long did the Pixel 10 last in a battery test?","",natural,()->true).searchFallback
                && natural.posts.get()==2,"Natural-language battery question bypassed model verification");
        Fake retry=new Fake();retry.search=result("Pixel 10 lasted 12 hours.","Pixel 10 review","https://example.org/review",true);
        retry.second=valid;
        check(engine.answer(phone,"",retry,()->true).sources.size()==1 && retry.posts.get()==2,"Measured retry missing");
        for(String bad:new String[]{result(measurement,"Pixel 10 Pro review",url,true),
                result("Pixel 10 lasted 12 hours.",title,url,true),
                result(measurement,title,"http://example.org/review",true),
                result(measurement,title,null,true),result(measurement,title,url,false)}){
            Fake provider=new Fake();provider.search=bad;
            LiveAnswer denied=engine.answer(phone,"",provider,()->true);
            check(denied.searchFallback && !denied.text.contains("12 hours") && provider.posts.get()==2,
                    "Unverified measurement shown or retry count changed");
        }
        for(String input:new String[]{bills,phone}){
            Fake canceled=new Fake();
            AtomicBoolean permitted=new AtomicBoolean(true);
            try{
                engine.converse(input,"",new JSONArray(),false,canceled,permitted::get,stage->permitted.set(false));
                throw new AssertionError("Canceled search returned a reply");
            }catch(CancellationException expected){
                check(canceled.gets.get()==1 && canceled.posts.get()==0,"Question sent after consent was withdrawn");
            }
        }
        Fake facts=new Fake();LiveAnswer grounded=engine.answer("What causes a rainbow?","PRIVATE_SETTINGS_SENTINEL",facts,()->true);check(grounded.kind.equals("Source-grounded AI")&&grounded.sources.size()==1,"Source-backed answer failed");
        check(!facts.prompt.contains("PRIVATE_SETTINGS_SENTINEL")&&new JSONObject(facts.prompt).getString("task").equals("summarize"),"General questions leaked settings or used brainstorming mode");
        LiveAnswer invalid=LiveQuestions.grounded("{\"answer\":\"An unsupported claim\",\"uncertain\":false,\"citations\":[{\"source\":1,\"quote\":\"These words are absent from the source\"}]}",grounded.sources,CLOCK.millis());check(invalid.searchFallback&&!invalid.text.contains("unsupported claim"),"Fabricated supporting quote was displayed");
        Fake quota=new Fake();quota.failCloud=true;check(engine.answer("What causes a rainbow?","",quota,()->true).sources.size()==1,"AI outage discarded the retrieved source");
        Fake unsupported=new Fake();check(engine.answer("What is the weather today?","",unsupported,()->true).searchFallback&&unsupported.gets.get()==0&&unsupported.posts.get()==0,"Unsupported live question fell back to model memory");
        check(!LiveAnswer.safeLink("javascript:alert(1)")&&!LiveAnswer.safeLink("https://user:password@example.com"),"Unsafe source URI was accepted");
    }
    private void consent()throws Exception{
        SharedPreferences prefs=activity.getSharedPreferences("live095-fixture",0);main(()->prefs.edit().clear().apply());AtomicInteger factories=new AtomicInteger();AtomicReference<LiveAnswer> result=new AtomicReference<>();
        NotaSettingsClient off=new NotaSettingsClient(prefs,()->{},allowed->{factories.incrementAndGet();try{return new Fake();}catch(Exception e){throw new AssertionError(e);}},CLOCK);
        try{main(()->off.ask("Who do the Bills play next?","",result::set));await(()->result.get()!=null,"Disabled-cloud explanation missing");check(factories.get()==0,"Cloud-off created a network transport");}finally{main(off::close);}
        for(int group:new int[]{0,NotaCloudAccess.CHILD}){
            main(()->prefs.edit().putInt(NotaCloudAccess.GROUP,group).putBoolean(NotaCloudAccess.CONSENT,true).putBoolean("cloud_ai",true).apply());
            result.set(null);
            NotaSettingsClient denied=new NotaSettingsClient(prefs,()->{},allowed->{factories.incrementAndGet();return null;},CLOCK);
            try{main(()->denied.ask("Explain rainbows","",result::set));await(()->result.get()!=null,"Missing restricted response");
                check(factories.get()==0,"Unknown age or child reached a transport");}finally{main(denied::close);}
        }
        main(()->prefs.edit().putInt(NotaCloudAccess.GROUP,NotaCloudAccess.TEEN).apply());
        Fake teen=new Fake();
        teen.generated=new JSONObject().put("text","Sunlight splits into colors in water droplets.").toString();
        NotaSettingsClient guarded=new NotaSettingsClient(prefs,()->{},allowed->teen,CLOCK);
        try{
            result.set(null);
            JSONArray privateHistory=new JSONArray().put("PRIVATE_SENTINEL");
            main(()->guarded.ask("Explain rainbows PRIVATE_SENTINEL","PRIVATE_SETTINGS",privateHistory,true,stage->{},result::set));
            await(()->result.get()!=null,"No teen answer");
            check(result.get().text.contains("Sunlight") && teen.gets.get()==0 && teen.posts.get()==1
                && !teen.prompt.contains("PRIVATE") && !teen.prompt.contains("messages") && teen.prompt.contains("rainbows"),
                "Teen question or history escaped topic isolation");
            result.set(null);
            main(()->guarded.ask("Send my password","",result::set));
            await(()->result.get()!=null,"No teen fallback");
            check(teen.posts.get()==1 && teen.gets.get()==0,"Sensitive question sent");
            result.set(null);teen.generated=new JSONObject().put("text","Contact me at https://example.org").toString();
            main(()->guarded.ask("Explain gravity","",result::set));
            await(()->result.get()!=null,"Missing filtered response");
            check(teen.posts.get()==2 && !result.get().text.contains("example.org") && result.get().sources.isEmpty()
                    && result.get().kind.contains("Filtered"),"Unreviewed link displayed");
        }finally{main(guarded::close);}
        main(()->prefs.edit().putInt(NotaCloudAccess.GROUP,NotaCloudAccess.ADULT).putBoolean("cloud_ai",true).apply());Fake blocked=new Fake();blocked.block=true;AtomicBoolean revoked=new AtomicBoolean(),delivered=new AtomicBoolean();
        NotaSettingsClient active=new NotaSettingsClient(prefs,()->revoked.set(true),allowed->blocked,CLOCK);
        try{main(()->active.ask("Who do the Buffalo Bills play next?","",reply->delivered.set(true)));check(blocked.entered.await(8,TimeUnit.SECONDS),"Provider fixture never started");main(()->prefs.edit().putBoolean("cloud_ai",false).apply());await(revoked::get,"Turning off consent did not cancel the reply");SystemClock.sleep(300);check(!delivered.get()&&blocked.posts.get()==0&&blocked.gets.get()==1,"A canceled request continued or delivered a late reply");}finally{main(active::close);}
        main(()->prefs.edit().clear().apply());
    }
    private void ui()throws Exception{
        main(()->{try{LayeredScene.write(activity,new LayeredScene.Document(),false);}catch(Exception e){throw new AssertionError(e);}store.ambient=false;store.preferences.edit().putInt("wallpaper_source",3).putBoolean("cloud_ai",false).apply();call(activity,"applySettings",true);call(activity,"showSettings","nota");});
        SettingsStudio studio=(SettingsStudio)field(activity,"settingsStudio");Fake fake=new Fake();NotaSettingsClient old=(NotaSettingsClient)field(studio,"cloud");main(old::close);
        NotaSettingsClient client=new NotaSettingsClient(store.preferences,studio::pause,allowed->fake,CLOCK);main(()->set(studio,"cloud",client));
        main(()->{((EditText)field(studio,"question")).setText("Who do the Buffalo Bills play next?");((Button)field(studio,"send")).performClick();});check(fake.gets.get()==0&&fake.posts.get()==0,"Native cloud-off Send performed a lookup");
        main(()->{model.set("cloud_ai",1);((EditText)field(studio,"question")).setText("Who do the Buffalo Bills play next?");((Button)field(studio,"send")).performClick();});await(()->((TextView)field(studio,"answer")).getText().toString().contains("Verified Opponent"),"Opt-in did not enable live questions");
        check(find(v->"nota-source:1".equals(v.getTag()))!=null,"Checked source button missing");capture("095-live-source-answer");
        AtomicReference<Intent> opened=new AtomicReference<>();Instrumentation.ActivityMonitor monitor=new Instrumentation.ActivityMonitor(){@Override public Instrumentation.ActivityResult onStartActivity(Intent intent){if(Intent.ACTION_VIEW.equals(intent.getAction())){opened.set(intent);return new Instrumentation.ActivityResult(Activity.RESULT_CANCELED,null);}return null;}};
        test.addMonitor(monitor);try{main(()->find(v->"nota-source:1".equals(v.getTag())).performClick());await(()->opened.get()!=null,"Source button did not open its URL");check(opened.get().getDataString().equals(SCHEDULE),"Source button opened a generated or wrong URL");}finally{test.removeMonitor(monitor);}
        main(()->{model.set("cloud_ai",0);((EditText)field(studio,"question")).setText("turn off tilt");((Button)field(studio,"send")).performClick();});check(!store.tilt,"Local commands stopped working with cloud off");
        main(()->call(activity,"closePanel"));
    }

    private void ageChoice() throws Exception {
        SharedPreferences prefs=store.preferences;
        int previous=prefs.getInt(NotaCloudAccess.GROUP,0);
        boolean approved=prefs.getBoolean(NotaCloudAccess.CONSENT,false);
        try{
            main(()->{
                prefs.edit().remove(NotaCloudAccess.GROUP).remove(NotaCloudAccess.CONSENT).putBoolean("cloud_ai",true).apply();
                call(activity,"showSettings","nota");
            });
            await(()->find(v->v instanceof Switch && "Cloud questions for Nth Nota AI".contentEquals(v.getContentDescription()==null?"":v.getContentDescription()))!=null,"Missing chat switch");
            Switch cloud=(Switch)find(v->v instanceof Switch && "Cloud questions for Nth Nota AI".equals(String.valueOf(v.getContentDescription())));
            main(()->{check(!cloud.isChecked(),"Legacy preference enabled AI without age choice");cloud.performClick();});
            tapDialog("13–17");
            tapDialog("Confirm");
            check(!NotaCloudAccess.enabled(prefs),"Age alone enabled AI");
            tapDialog("I have permission");
            await(()->NotaCloudAccess.teen(prefs)&&NotaCloudAccess.enabled(prefs)&&cloud.isChecked(),"Teen consent did not enable limited help");
            main(cloud::performClick);
            check(!NotaCloudAccess.eligible(prefs) && !NotaCloudAccess.enabled(prefs),"Switch did not revoke consent");
            main(()->{model.undo();check(!NotaCloudAccess.enabled(prefs),"Undo restored consent");});
        } finally {
            main(()->{call(activity,"closePanel");prefs.edit().putBoolean("cloud_ai",false).putInt(NotaCloudAccess.GROUP,previous)
                .putBoolean(NotaCloudAccess.CONSENT,approved).apply();});
        }
    }

    private void tapDialog(String label){
        long end=SystemClock.uptimeMillis()+10000;
        while(SystemClock.uptimeMillis()<end){
            android.view.accessibility.AccessibilityNodeInfo root=test.getUiAutomation().getRootInActiveWindow();
            if(root!=null)for(android.view.accessibility.AccessibilityNodeInfo node:root.findAccessibilityNodeInfosByText(label)){
                if(!label.equalsIgnoreCase(String.valueOf(node.getText())))continue;
                while(node!=null && !node.isClickable())node=node.getParent();
                if(node!=null && node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)){
                    SystemClock.sleep(350);return;
                }
            }
            SystemClock.sleep(120);
        }
        throw new AssertionError("Consent dialog missing "+label);
    }
}
