package com.nth.desktop3d;

import android.app.*;
import android.content.*;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.File;
import java.io.FileOutputStream;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Conversation persistence, context boundaries, native composer and deterministic cloud transport. */
public final class Nota096Smoke extends Trial093Support {
    private static final Clock CLOCK=Clock.fixed(Instant.parse("2026-11-17T03:00:00Z"),ZoneId.of("America/New_York"));
    public Nota096Smoke(Instrumentation test,MainActivity activity,String output){super(test,activity,output);}
    public void run()throws Exception{
        snapshot();SharedPreferences saved=activity.getSharedPreferences("nota_conversations",0);String original=saved.getString("document","");boolean cloud=store.preferences.getBoolean("cloud_ai",false);String draft=store.preferences.getString("nota_draft","");
        try{storage();engine();welcomeStarters();clarification();ui();autoScroll();studioPolish();new NotaReportSmoke(test,activity,output).run();new WeatherSmoke(test,activity,output).run();}finally{main(()->{call(activity,"closePanel");saved.edit().putString("document",original).apply();store.preferences.edit().putBoolean("cloud_ai",cloud).putString("nota_draft",draft).apply();activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);});restore();}
    }
    private void storage()throws Exception{
        NotaConversation memory=new NotaConversation("");
        memory.append("I called my cat Willow.",LiveAnswer.plain("OK","On this device"),false);
        memory.append("I never said the cat was named Acorn.",LiveAnswer.plain("OK","On this device"),false);
        check(memory.current().recalledName("What did I call my cat?").contains("Willow"),"Quoted a negated naming statement");
        check(memory.current().recalledName("What did I call my dog?")==null,"Recalled a different subject");
        memory.newChat();
        check(memory.current().recalledName("What did I name my cat?")==null,"Recalled a name from another chat");
        NotaConversation saved=new NotaConversation("");String first=saved.current().id;
        saved.append("Explain a rainbow.",LiveAnswer.plain("Sunlight bends in water droplets.","AI answer"),true);
        saved.append("turn off tilt",LiveAnswer.plain("Tilt off.","On this device"),false);
        saved.append("Latest forecast?",LiveAnswer.unavailable("Unavailable",CLOCK.millis(),Collections.emptyList()),true);
        saved.append("Incomplete",LiveAnswer.plain("Stopped","Stopped"),false);
        JSONArray history=saved.current().context();check(history.length()==2&&!history.toString().contains("Tilt"),"Local/failed/stopped actions leaked into model context");
        saved.newChat();check(saved.current().context().length()==0,"New conversation inherited old context");saved.select(first);check(saved.current().context().length()==2,"Selecting a saved chat lost context");
        NotaConversation restored=new NotaConversation(saved.save());check(restored.current().id.equals(first)&&restored.current().turns.size()==4,"Conversation round trip lost messages or selection");
        for(int i=0;i<40;i++)restored.append("Question "+i,LiveAnswer.plain(new String(new char[1800]).replace('\0','x'),"AI answer"),true);check(restored.current().turns.size()==24&&restored.current().context().length()<=12,"Conversation/context size is unbounded");
        for(int i=0;i<18;i++){restored.newChat();restored.append("Chat "+i,LiveAnswer.plain("Answer","AI answer"),true);}check(restored.chats.size()==12,"Saved chat capacity is unbounded");
        check(new NotaConversation("invalid").current()!=null,"Corrupt local data crashed the chat");
    }
    private static final class Fake implements LiveQuestions.Transport {
        int gets,posts;boolean legacy,block,rateLimited;String payload="",endpoint="";final CountDownLatch entered=new CountDownLatch(1),released=new CountDownLatch(1);
        public String get(String url)throws Exception{gets++;if(url.equals(NotaHeadlines.WORLD.url))return "<rss xmlns:dc='http://purl.org/dc/elements/1.1/'><channel><item><dc:creator>Fixture author</dc:creator><title>Fixture story</title><link>https://example.org/story</link><pubDate>2026-11-17T02:00:00Z</pubDate></item></channel></rss>";if(legacy)throw new java.io.IOException("Old gateway");return "{\"chatVersion\":1,\"webSearch\":true}";}
        public String post(String url,String json)throws Exception{posts++;payload=json;endpoint=url;if(rateLimited)throw new java.io.IOException("HTTP 429");if(block){entered.countDown();released.await(8,TimeUnit.SECONDS);}return legacy?"{\"text\":\"A simpler explanation.\"}":"{\"text\":\"Light bends and reflects in water droplets.\",\"searched\":true,\"sources\":[{\"title\":\"Rainbow science\",\"url\":\"https://science.example/rainbow\",\"detail\":\"Retrieved source\"},{\"title\":\"Unsafe\",\"url\":\"javascript:alert(1)\"}]}";}
        public void cancel(){released.countDown();}
    }
    private void engine()throws Exception{
        Fake fake=new Fake();JSONArray history=new JSONArray().put(new JSONObject().put("role","user").put("content","Explain rainbows.")).put(new JSONObject().put("role","assistant").put("content","Light bends."));
        LiveAnswer answer=new LiveQuestions(CLOCK).converse("Explain that simply.","PRIVATE_SETTINGS_SENTINEL",history,false,fake,()->true,stage->{});JSONObject payload=new JSONObject(fake.payload);
        check(payload.getJSONArray("messages").length()==2&&fake.endpoint.equals(LiveQuestions.CHAT),"Conversation context did not reach the chat endpoint");check(!payload.has("launcherContext"),"An ordinary question leaked launcher settings");check(answer.sources.size()==1&&answer.kind.equals("Web sources"),"Source URL filtering or reply label failed");
        Fake legacy=new Fake();legacy.legacy=true;LiveAnswer fallback=new LiveQuestions(CLOCK).converse("Help me plan today.","",history,false,legacy,()->true,stage->{});check(fallback.text.equals("A simpler explanation.")&&legacy.endpoint.equals(LiveQuestions.GATEWAY)&&new JSONObject(legacy.payload).getString("prompt").contains("Explain rainbows."),"Existing gateway lost conversational compatibility");
        Fake off=new Fake();boolean canceled=false;try{new LiveQuestions(CLOCK).converse("Explain rainbows.","",history,false,off,()->false,stage->{});}catch(CancellationException expected){canceled=true;}check(canceled&&off.gets==0&&off.posts==0,"Consent-off conversation performed network work");
    }
    private NotaSettingsClient inject(SettingsStudio studio,Fake fake){NotaSettingsClient old=(NotaSettingsClient)field(studio,"cloud");main(old::close);NotaSettingsClient client=new NotaSettingsClient(store.preferences,studio::pause,allowed->fake,CLOCK);main(()->set(studio,"cloud",client));return client;}
    private NotaChatView chat(){Object studio=field(activity,"settingsStudio");return studio==null?null:(NotaChatView)field(studio,"chat");}
    private void send(String text){main(()->{chat().question.setText(text);chat().send.performClick();});}
    private void welcomeStarters() throws Exception {
        SharedPreferences saved = activity.getSharedPreferences("nota_conversations", 0);
        main(() -> call(activity, "showSettings", "nota"));
        Fake fake = new Fake();
        inject((SettingsStudio) field(activity, "settingsStudio"), fake);
        for (String route : new String[]{"offline", "online", "rate limited"}) {
            boolean online = !route.equals("offline");
            boolean generated = route.equals("online");
            main(() -> { model.set("cloud_ai", online ? 1 : 0); chat().syncCloud(); });
            fake.rateLimited = route.equals("rate limited");
            for (NotaStarter starter : NotaStarter.values()) {
                int postsBefore = fake.posts;
                main(() -> {
                    chat().newChat();
                    View card = chat().findViewWithTag("nota-prompt:" + starter.ordinal());
                    check(card != null && card.performClick(), "Missing card " + starter.title);
                    check(starter.question.contentEquals(chat().question.getText()), "Incorrect draft for " + starter.title);
                    chat().send.performClick();
                });
                await(() -> !chat().busy(), "Starter did not finish: " + starter.title);
                NotaConversation.Chat current = new NotaConversation(saved.getString("document", "")).current();
                check(current.turns.size() == 1, "Starter did not produce exactly one reply");
                NotaConversation.Turn turn = current.turns.get(0);
                check(turn.question.equals(starter.question) && turn.cloud == generated, "Wrong history for " + route);
                String expected = generated ? "Light bends and reflects in water droplets." : starter.builtIn(model).text;
                check(turn.answer.text.equals(expected) && chat().answer.getText().length() > 0, "Wrong reply for " + starter.title);
                if (!generated) check(turn.answer.kind.equals("Built-in answer"), "Missing on-device attribution");
                check(fake.posts - postsBefore == (online ? 1 : 0), "Unexpected request count for " + route);
                if (online) {
                    JSONObject payload = new JSONObject(fake.payload);
                    check(payload.has("launcherContext") == (starter == NotaStarter.DESKTOP), "Wrong launcher context");
                } else check(fake.gets == 0, "A cloud-off card contacted the gateway");
            }
        }
        main(() -> call(activity, "closePanel"));
    }
    public void multiTurn(boolean novice) throws Exception {
        runConversations("nota-multiturn.tsv", novice ? "novice-turns" : "intermediate-turns", novice);
    }

    public void deviceConversations() throws Exception {
        runConversations("nota-device.tsv", "android-device-turns", null);
    }

    private void runConversations(String asset, String logName, Boolean novice) throws Exception {
        runConversations(asset,logName,novice,false);
    }

    private void runConversations(String asset, String logName, Boolean novice, boolean disconnected) throws Exception {
        snapshot();
        SharedPreferences transcripts=activity.getSharedPreferences("nota_conversations",0);
        String saved=transcripts.getString("document",null);
        boolean consent=store.preferences.getBoolean("cloud_ai",false);
        String draft=store.preferences.getString("nota_draft",null);
        File folder=output==null?new File(activity.getExternalFilesDir(null),"verification"):new File(output);
        folder.mkdirs();
        List<String> rows=new ArrayList<>();
        List<String> misses=new ArrayList<>();
        try(java.io.BufferedReader input=new java.io.BufferedReader(new java.io.InputStreamReader(
                test.getContext().getAssets().open(asset),java.nio.charset.StandardCharsets.UTF_8));
            java.io.BufferedWriter log=new java.io.BufferedWriter(new java.io.OutputStreamWriter(new FileOutputStream(
                new File(folder,logName+".jsonl")),java.nio.charset.StandardCharsets.UTF_8))){
            String line;
            while((line=input.readLine())!=null){
                if(line.isEmpty()||line.startsWith("#"))continue;
                if((novice==null || line.startsWith("N")==novice) && (!disconnected || line.startsWith("A")))rows.add(line);
            }
            check(!rows.isEmpty(),"No multi-turn cases found");
            NotaThreadChecks checks=new NotaThreadChecks(activity,new NotaThreadChecks.Driver(){
                public void main(Runnable task){Nota096Smoke.this.main(task);}
                public void pump(){/* The instrumentation thread and Android main looper run independently. */}
                public void record(JSONObject row)throws Exception{
                    row.put("networkDisconnected",disconnected).put("build",activity.getPackageManager().getPackageInfo(activity.getPackageName(),0).versionName)
                        .put("device",android.os.Build.MODEL).put("api",android.os.Build.VERSION.SDK_INT);
                    log.write(row.toString());log.newLine();log.flush();
                    if(!row.getString("error").isEmpty()&&misses.size()<5)misses.add(row.toString());
                }
            },false);
            int failed=checks.run(rows,"",false)+checks.run(rows,"",true);
            check(failed==0,failed+" multi-turn misses. "+misses);
            if (novice == null && !disconnected) {checkAndroidSettingsHandoff();checkNotificationShortcut();}
        }finally{
            restore();
            main(()->{
                transcripts.edit().putString("document",saved).apply();
                store.preferences.edit().putBoolean("cloud_ai",consent).putString("nota_draft",draft).apply();
            });
        }
    }
    private void checkAndroidSettingsHandoff() throws Exception {
        main(()->chat().newChat());
        send("How much free space is on my phone?");
        android.app.UiAutomation ui=test.getUiAutomation();
        android.view.accessibility.AccessibilityEvent opened=ui.executeAndWaitForEvent(
            ()->send("Open it."),
            event->event.getEventType()==android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                && "com.android.settings".contentEquals(event.getPackageName()==null?"":event.getPackageName()),
            15000);
        opened.recycle();
        long end=android.os.SystemClock.uptimeMillis()+15000;
        boolean focused=false;
        while(android.os.SystemClock.uptimeMillis()<end && !focused){
            for(android.view.accessibility.AccessibilityWindowInfo window:ui.getWindows()){
                android.view.accessibility.AccessibilityNodeInfo root=window.getRoot();
                if(window.isFocused() && root!=null && android.text.TextUtils.equals("com.android.settings",root.getPackageName())){
                    focused=true;break;
                }
            }
            if(!focused)android.os.SystemClock.sleep(100);
        }
        check(focused,"Android Storage did not obtain input focus");
        try (android.os.ParcelFileDescriptor back=ui.executeShellCommand("input keyevent KEYCODE_BACK");
             java.io.InputStream result=new android.os.ParcelFileDescriptor.AutoCloseInputStream(back)) {
            while(result.read()!=-1) { /* Wait for Android to finish the Back command. */ }
        }
        await(()->activity.hasWindowFocus(),"Returning from Android Storage did not restore the launcher");
    }
    private void checkNotificationShortcut() throws Exception {
        main(()->chat().newChat());
        send("My notifications stopped");
        send("Only for one app");
        send("Shortcut fixture");
        await(()->((AppCatalog)field(field(activity,"settingsStudio"),"catalog")).entries.stream()
            .anyMatch(e->"Shortcut fixture".equals(e.label)),"Fixture missing from launcher catalog");
        AtomicReference<Intent> opened=new AtomicReference<>();
        Instrumentation.ActivityMonitor monitor=new Instrumentation.ActivityMonitor(){
            @Override public Instrumentation.ActivityResult onStartActivity(Intent intent){
                if(!android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS.equals(intent.getAction()))return null;
                opened.set(intent);return new Instrumentation.ActivityResult(Activity.RESULT_CANCELED,null);
            }
        };
        test.addMonitor(monitor);
        try{
            click("Open notification settings");
            check(opened.get()!=null && "com.nth.desktop3d.widgetfixture".equals(opened.get()
                .getStringExtra(android.provider.Settings.EXTRA_APP_PACKAGE)),"Notification shortcut targeted the wrong app");
        }finally{test.removeMonitor(monitor);}
    }

    private NotaConversation savedChats(){
        return new NotaConversation(activity.getSharedPreferences("nota_conversations",0).getString("document",""));
    }

    public void disconnectedHelp() throws Exception {
        android.app.UiAutomation ui=test.getUiAutomation();
        ui.adoptShellPermissionIdentity(android.Manifest.permission.ACCESS_NETWORK_STATE);
        try{
            android.net.ConnectivityManager network=activity.getSystemService(android.net.ConnectivityManager.class);
            await(()->network.getActiveNetwork()==null,"Emulator still has an active network");
        }finally{ui.dropShellPermissionIdentity();}
        runConversations("nota-device.tsv","disconnected-help-turns",null,true);
        main(()->{
            activity.getSharedPreferences("nota_conversations",0).edit().clear().apply();
            model.set("cloud_ai",1);
            call(activity,"showSettings","nota");
        });
        send("Why do leaves change color in autumn?");
        await(()->!chat().busy(),"Offline network request hung");
        check(savedChats().current().turns.get(0).answer.searchFallback &&
            find(v->"nota-web-search".equals(v.getTag()))!=null,"Offline cloud failure had no recovery path");
        String retained=savedChats().current().id;
        main(()->chat().newChat());
        send("What Android version am I on?");
        String removed=savedChats().current().id;
        click("Recent chats");
        clickHistoryTrash(removed);
        systemClick("Delete");
        await(()->savedChats().current().turns.isEmpty() && field(activity,"areaMenu")==null,"Active delete did not return to empty chat");
        SharedPreferences marker=activity.getSharedPreferences("nota_restart_check",0);
        check(marker.edit().putString("keep",retained).putString("remove",removed).putString("active",savedChats().current().id).commit(),
            "Unable to save restart expectations");
    }

    public void checkRestartAfterDelete(){
        main(()->call(activity,"showSettings","nota"));
        SharedPreferences marker=activity.getSharedPreferences("nota_restart_check",0);
        NotaConversation saved=savedChats();
        check(saved.chats.size()==2 && saved.current().id.equals(marker.getString("active",null)) &&
            saved.current().turns.isEmpty() && chat().question.length()==0,"Cold start did not restore the empty chat");
        check(saved.chats.stream().anyMatch(c->c.id.equals(marker.getString("keep",null)) && c.turns.size()==1)
            && saved.chats.stream().noneMatch(c->c.id.equals(marker.getString("remove",null))),"Cold start changed the wrong conversation");
    }

    private void cloudFailureRecovery() throws Exception {
        main(()->{chat().newChat();model.set("cloud_ai",1);model.set("drawer_icon_size",100);chat().syncCloud();});
        Fake fake=new Fake();
        inject((SettingsStudio)field(activity,"settingsStudio"),fake);
        send("Make drawer icons bigger");
        check(model.value("drawer_icon_size")==105,"Initial launcher change did not apply once");
        send("Explain double rainbows.");
        await(()->!chat().busy(),"First online reply timed out");
        String originalHistory=chat().context().toString();
        check(chat().context().length()==2,"Missing successful cloud turn");
        fake.rateLimited=true;
        String follow="Describe that in a single sentence.";
        send(follow);
        await(()->!chat().busy(),"Rate-limited reply hung");
        check(chat().context().toString().equals(originalHistory) && find(v->"nota-web-search".equals(v.getTag()))!=null,
            "Failure lost history or recovery controls");
        main(()->{
            View response=(View)chat().suggestions.getParent();
            View edit=find(response,v->"Edit question without sending".contentEquals(java.util.Objects.toString(v.getContentDescription(),"")));
            check(edit!=null && edit.performClick() && follow.contentEquals(chat().question.getText()),"Edit lost the failed question");
        });
        fake.rateLimited=false;
        int before=fake.posts;
        main(()->chat().send.performClick());
        await(()->!chat().busy(),"Retry hung");
        check(fake.posts==before+1 && new JSONObject(fake.payload).getJSONArray("messages").toString().equals(originalHistory)
            && chat().context().length()==4 && model.value("drawer_icon_size")==105,"Retry lost context or repeated a launcher action");
    }

    /** Replays the same questions through the native composer with consent off and on. */
    public void offlineBarrage() throws Exception {
        snapshot();
        SharedPreferences saved=activity.getSharedPreferences("nota_conversations",0);
        String previous=saved.getString("document",null);
        SharedPreferences prefs=store.preferences;
        boolean consent=prefs.getBoolean("cloud_ai",false);
        String draft=prefs.getString("nota_draft","");
        try {
            main(()->call(activity,"showSettings","nota"));
            Fake fake=new Fake();
            inject((SettingsStudio)field(activity,"settingsStudio"),fake);
            String fixture="Light bends and reflects in water droplets.";
            for(boolean on:new boolean[]{false,true}) {
                main(()->{model.set("cloud_ai",on?1:0);chat().syncCloud();});
                try(java.io.BufferedReader rows=new java.io.BufferedReader(new java.io.InputStreamReader(
                        test.getContext().getAssets().open("nota-regression.tsv"),java.nio.charset.StandardCharsets.UTF_8))){
                    String row;
                    while((row=rows.readLine())!=null){
                        if(row.startsWith("#")||row.isEmpty())continue;
                        String[] fields=row.split("\\|",3);
                        String question=fields[1];
                        boolean remote=on && !fields[0].equals("local");
                        int before=fake.gets;
                        main(()->chat().newChat());
                        send(question);
                        await(()->chat()!=null&&!chat().busy(),"Chat did not answer "+question);
                        NotaConversation.Chat current=new NotaConversation(saved.getString("document","")).current();
                        check(current.turns.size()==1,"Unexpected history for "+question);
                        LiveAnswer answer=current.turns.get(0).answer;
                        // The generic fixture returns rainbow science, never a schedule or review.
                        boolean matched=remote ? (LiveQuestionPolicy.nextGame(question)
                            ? answer.searchFallback && answer.sources.isEmpty() && answer.text.contains("dated schedule")
                                && "search".equals(new JSONObject(fake.payload).optString("mode"))
                            : LiveQuestionPolicy.measuredBatteryReview(question)
                            ? answer.searchFallback&&answer.text.contains("measured battery runtime") : LiveQuestionPolicy.latestAndroidRelease(question)
                                ? answer.searchFallback && answer.text.contains("verify the latest stable Android release")
                                : answer.text.equals(fixture))
                            : java.util.regex.Pattern.compile(fields[2],java.util.regex.Pattern.CASE_INSENSITIVE|java.util.regex.Pattern.DOTALL)
                                .matcher(answer.text).find();
                        check(matched && (fake.gets>before)==remote,"Wrong route or answer (cloud "+on+") for "+question+": "+answer.text);
                    }
                }
            }
            main(()->{model.set("cloud_ai",0);chat().newChat();});
            send("Summarize this");send("Avery will bring the maps. We meet on Friday. Lunch is at noon.");
            check(chat().answer.getText().toString().contains("Avery"),"Offline pasted text was not summarized");
            send("Make it shorter");
            check(chat().clarification()==null && chat().context().length()==0 && chat().answer.getText().toString().contains("Avery"),"Offline follow-up lost context or entered cloud history");
            main(()->chat().newChat());send("Today's top headlines");send("World news");
            check(chat().clarification()==null && chat().answer.getText().toString().contains("Cloud questions"),"Offline news scope got stuck");
            main(()->{model.set("cloud_ai",1);chat().newChat();});
            send("Today's top headlines");send("World news");
            await(()->!chat().busy(),"Scoped news did not finish");
            main(()->{
                View replyRoot=(View)chat().answer.getParent();
                for(String expectedCredit:new String[]{"Global Voices","Fixture story","Fixture author","CC BY 3.0","https://creativecommons.org/licenses/by/3.0/"}){
                    check(find(replyRoot,v->v instanceof TextView && ((TextView)v).getText().toString().contains(expectedCredit))!=null,"Missing visible news attribution: "+expectedCredit);
                }
            });
            LiveAnswer savedNews=new NotaConversation(saved.getString("document","")).current().turns.get(1).answer;
            check(savedNews.sources.size()==1 && "https://example.org/story".equals(savedNews.sources.get(0).url),"News article link lost on restore");
            for(boolean online:new boolean[]{false,true}) main(()->{
                try { new NotaActionChecks(activity).run(online); }
                catch(Exception failure){throw new IllegalStateException(failure);}
            });
        } finally {
            main(()->{call(activity,"closePanel");saved.edit().putString("document",previous).apply();
                prefs.edit().putBoolean("cloud_ai",consent).putString("nota_draft",draft).apply();});
            restore();
        }
    }

    public void intermediateBarrage() throws Exception {
        try(java.io.BufferedReader reader=new java.io.BufferedReader(new java.io.InputStreamReader(
                test.getContext().getAssets().open("nota-intermediate.tsv"),java.nio.charset.StandardCharsets.UTF_8))){
            List<String> rows=new ArrayList<>();
            String line;while((line=reader.readLine())!=null)rows.add(line);
            for(boolean online:new boolean[]{false,true})main(()->{
                try{new NotaActionChecks(activity).intermediateRequests(online,rows);}
                catch(Exception error){throw new IllegalStateException(error);}
            });
        }
    }

    public void noviceBarrage() throws Exception {
        snapshot();
        try(java.io.BufferedReader reader=new java.io.BufferedReader(new java.io.InputStreamReader(
                test.getContext().getAssets().open("nota-novice.tsv"),java.nio.charset.StandardCharsets.UTF_8))) {
            List<String> examples=new ArrayList<>();
            String line;
            while((line=reader.readLine())!=null) examples.add(line);
            for(boolean online:new boolean[]{false,true}) main(()->{
                try { new NotaActionChecks(activity).noviceRequests(online,examples); }
                catch(Exception failure){throw new IllegalStateException(failure);}
            });
            main(()->{call(activity,"showSettings","nota");model.set("cloud_ai",1);chat().newChat();});
            Fake fake=new Fake();inject((SettingsStudio)field(activity,"settingsStudio"),fake);
            send("Tell me a bedtime story about a sailboat.");
            await(()->!chat().busy(),"Cloud response did not finish");
            int posts=fake.posts;
            send("Can you make this easier to read?");
            await(()->!chat().busy(),"Cloud writing follow-up did not finish");
            check(fake.posts>posts && chat().clarification()==null,"Writing follow-up switched to launcher settings");
        } finally {restore();}
    }

    public void clarification()throws Exception{
        SharedPreferences saved=activity.getSharedPreferences("nota_conversations",0);
        String original=saved.getString("document",null);
        boolean consent=store.preferences.getBoolean("cloud_ai",false), tilt=store.tilt;
        String draft=store.preferences.getString("nota_draft","");
        try{
            main(()->{
                saved.edit().clear().apply();
                store.preferences.edit().putBoolean("cloud_ai",false).apply();
                call(activity,"showSettings","nota");
            });
            Fake offline=new Fake();
            inject((SettingsStudio)field(activity,"settingsStudio"),offline);
            send("Make default");
            check(chat().clarification()==NotaClarification.DEFAULT && button("Home app")!=null,"Missing local default choices with cloud off");
            send("yes");
            check(chat().clarification()==NotaClarification.DEFAULT,"Yes chose a default without a target");
            String first=new NotaConversation(saved.getString("document","")).current().id;
            click("New conversation");
            check(chat().clarification()==null && button("Home app")==null,"New chat inherited a pending choice");
            main(()->{
                call(activity,"closePanel");
                NotaConversation chats=new NotaConversation(saved.getString("document",""));
                chats.select(first);
                saved.edit().putString("document",chats.save()).apply();
                call(activity,"showSettings","nota");
            });
            check(button("Home page")!=null,"Reopening the saved chat lost its choices");
            send("the second one");
            check(find(v->v instanceof DesktopManagerView)!=null,"Home page did not open Manage desktops");
            check(offline.gets==0 && offline.posts==0,"Cloud-off clarification contacted the network");
            main(()->{
                model.set("cloud_ai",1);
                call(activity,"showSettings","nota");
            });
            Fake online=new Fake();
            inject((SettingsStudio)field(activity,"settingsStudio"),online);
            send("Make default");
            click("Home app");
            check(chat().clarification()==null && chat().answer.getText().toString().contains("Home app picker"),"Home app choice did not use the picker flow");
            send("make it my default");
            click("Never mind");
            check(chat().clarification()==null && button("Home page")==null,"Canceled choices remained active");
            send("turn it off");
            check(chat().clarification()==NotaClarification.DISABLE,"No toggle follow-up");
            click("Tilt");
            check(!store.tilt && chat().clarification()==null,"Tilt choice was not applied");
            send("Turn it back on");
            check(store.tilt && chat().clarification()==null,"The immediately preceding toggle did not resolve it");
            send("Open it");
            send("Never mind");
            check(online.posts==0 && online.gets==0 && chat().context().length()==0,"Local clarifications leaked to the cloud");
            send("Summarize this");
            check(chat().clarification()==NotaClarification.SUMMARIZE,"Missing text was not requested");
            send("Make default");
            await(()->!chat().busy(),"Clarified writing request did not finish");
            JSONObject request=new JSONObject(online.payload);
            check(request.getString("question").equals("Summarize the following text:\n\nMake default")
                && request.getJSONArray("messages").length()==0,"Pasted content lost its instruction or included local history");
            send("Make it shorter");
            await(()->!chat().busy(),"Follow-up to an existing cloud reply did not finish");
            check(new JSONObject(online.payload).getJSONArray("messages").length()==2,"Existing cloud reply did not supply writing context");
            send("Make default");
            send("Explain double rainbows.");
            await(()->!chat().busy(),"New question was stuck in clarification");
            check(chat().clarification()==null && new JSONObject(online.payload).getString("question").equals("Explain double rainbows."),"Topic change did not reach normal routing");
        }finally{
            main(()->{
                call(activity,"closePanel");
                saved.edit().putString("document",original).apply();
                store.preferences.edit().putBoolean("cloud_ai",consent).putString("nota_draft",draft).apply();
                model.set("tilt",tilt?1:0);
            });
        }
    }

    private void ui()throws Exception{
        main(()->{activity.getSharedPreferences("nota_conversations",0).edit().clear().apply();store.preferences.edit().putBoolean("cloud_ai",false).putString("nota_draft","").putBoolean("nota_web_always",false).apply();try{LayeredScene.write(activity,new LayeredScene.Document(),false);}catch(Exception error){throw new AssertionError(error);}store.ambient=false;model.set("reduced_motion",1);store.preferences.edit().putInt("wallpaper_source",3).apply();call(activity,"applySettings",true);call(activity,"showSettings","nota");});
        SettingsStudio studio=(SettingsStudio)field(activity,"settingsStudio");Fake fake=new Fake();inject(studio,fake);
        await(()->((android.view.View)field(activity,"panel")).isLaidOut()&&((android.view.View)field(activity,"panel")).getAlpha()>.99f,"Chat panel did not become visible");check(find(v->v instanceof SettingsPreview)==null,"Settings preview consumes the chat screen");check(button("Conversation menu")!=null&&button("Close Nth Nota AI")!=null,"Chat navigation is missing");sceneBackgrounds();capture("097-nota-welcome");
        click("Explore an idea  ↗");check(fake.gets==0&&fake.posts==0&&!chat().question.getText().toString().isEmpty(),"A suggested prompt sent itself");
        send("Explain double rainbows.");check(fake.gets==0&&fake.posts==0,"Cloud-off send used the network");send("turn off tilt");check(!store.tilt,"Local launcher command stopped working");
        main(()->{model.set("cloud_ai",1);chat().syncCloud();});send("Explain double rainbows.");await(()->!chat().busy(),"Cloud reply did not finish");check(new JSONObject(fake.payload).getJSONArray("messages").length()==0,"Local exchanges became cloud history");
        send("Explain that simply.");await(()->!chat().busy(),"Follow-up reply did not finish");check(new JSONObject(fake.payload).getJSONArray("messages").length()==2,"Follow-up did not include the previous cloud exchange");capture("097-nota-conversation");
        AtomicReference<Intent> opened=new AtomicReference<>();Instrumentation.ActivityMonitor monitor=new Instrumentation.ActivityMonitor(){@Override public Instrumentation.ActivityResult onStartActivity(Intent intent){if(Intent.ACTION_VIEW.equals(intent.getAction())){opened.set(intent);return new Instrumentation.ActivityResult(Activity.RESULT_CANCELED,null);}return null;}};test.addMonitor(monitor);try{main(()->find(v->"nota-source:1".equals(v.getTag())).performClick());await(()->opened.get()!=null,"Source link did not open");check(opened.get().getDataString().equals("https://science.example/rainbow"),"Source link opened a fabricated URL");}finally{test.removeMonitor(monitor);}
        main(()->{call(activity,"closePanel");check(desktop.isShown(),"Closing chat left the desktop hidden");call(activity,"showSettings","nota");});check(chat().context().length()==4,"Reopening lost the conversation");
        main(()->activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE));await(()->activity.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE,"Landscape did not apply");await(()->chat()!=null && chat().getWidth()>chat().getHeight() && chat().answer!=null && chat().answer.getGlobalVisibleRect(new Rect()),"Landscape opens below the latest reply text");check(chat().context().length()==4,"Rotation lost conversation history");capture("097-nota-landscape");
        main(()->activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT));await(()->activity.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT,"Portrait did not return");await(()->chat()!=null&&chat().getWidth()>0,"Portrait chat missing");
        studio=(SettingsStudio)field(activity,"settingsStudio");Fake blocked=new Fake();blocked.block=true;inject(studio,blocked);send("Tell me more.");check(blocked.entered.await(8,TimeUnit.SECONDS),"Blocked request never started");main(()->model.set("cloud_ai",0));await(()->!chat().busy(),"Opt-out did not stop the reply");SystemClock.sleep(300);check(chat().answer.getText().toString().contains("stopped"),"Late reply replaced the stopped state");check(chat().context().length()==4,"Stopped request entered model context");
        main(()->chat().newChat());check(chat().context().length()==0,"New chat inherited context");capture("097-nota-new-chat");
        main(()->{chat().draft("A draft stays ready while I type.");((android.view.inputmethod.InputMethodManager)activity.getSystemService(Context.INPUT_METHOD_SERVICE)).showSoftInput(chat().question,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);});SystemClock.sleep(700);check(rect(chat().send).height()>0&&rect(chat().question).height()>0,"Keyboard hid the composer");capture("097-nota-keyboard");
    }
    private void sceneBackgrounds() throws Exception {
        View layered = (View) field(activity, "layeredWallpaper");
        View scene = (View) field(activity, "scene");
        NotaChatView opened = chat();
        check(layered.isShown() && !desktop.isShown(), "Chat obscured the layered scene or exposed desktop icons");
        Rect transcript = rect(find(v -> "nota-transcript".equals(v.getTag())));
        // Hold material lighting still so a change inside the transcript proves the wallpaper shows through.
        main(() -> {
            model.set("scene_lighting", 0);
            model.set("wallpaper_source", 0);
        });
        for (int fading : new int[]{1, 0}) {
            main(() -> {
                model.set("adaptive_glass", fading);
                model.set("scene", 2);
            });
            Bitmap planet = captureScene(false, fading);
            check(scene.isShown(), "Planet scene unavailable behind chat");
            try {
                main(() -> model.set("scene", 8));
                Bitmap ice = captureScene(true, fading);
                try {
                    int changed = 0, samples = 0;
                    for (int y = transcript.top + 4; y < transcript.bottom - 4; y += 8) {
                        for (int x = transcript.left + 4; x < transcript.right - 4; x += 8) {
                            int a = planet.getPixel(x, y), b = ice.getPixel(x, y);
                            int delta = Math.abs(Color.red(a) - Color.red(b)) + Math.abs(Color.green(a) - Color.green(b))
                                    + Math.abs(Color.blue(a) - Color.blue(b));
                            if (delta > 24) changed++;
                            samples++;
                        }
                    }
                    check(changed > samples / 12, "Scene change is hidden by the chat background");
                } finally { ice.recycle(); }
            } finally { planet.recycle(); }
            check(chat() == opened && !desktop.isShown(), "Changing the scene replaced the conversation or exposed the desktop");
        }
        main(() -> {
            model.set("adaptive_glass", 1);
            model.set("scene_lighting", 1);
            model.set("wallpaper_source", 3);
        });
        check(layered.isShown() && !desktop.isShown(), "Switching back to the layered scene broke the backdrop");
    }
    private Bitmap captureScene(boolean ice, int fading) throws Exception {
        long deadline = SystemClock.uptimeMillis() + 15000;
        String name = "099-nota-" + (ice ? "ice-" : "planet-") + fading;
        while (SystemClock.uptimeMillis() < deadline) {
            Bitmap frame = test.getUiAutomation().takeScreenshot();
            if (frame != null) {
                // The exposed side margin is dark space or blue ice. Wait for composition
                // before comparing pixels inside the chat or saving the evidence frame.
                int samples = 0, blue = 0;
                for (int y = frame.getHeight() / 3; y < frame.getHeight() * 2 / 3; y += 8) {
                    int pixel = frame.getPixel(4, y);
                    if (Color.green(pixel) > 24 && Color.blue(pixel) > Color.red(pixel) + 12) blue++;
                    samples++;
                }
                if (ice ? blue > samples / 2 : blue < samples / 10) {
                    File dir = output == null ? new File(activity.getExternalFilesDir(null), "verification") : new File(output);
                    dir.mkdirs();
                    try (FileOutputStream stream = new FileOutputStream(new File(dir, name + ".png"))) {
                        frame.compress(Bitmap.CompressFormat.PNG, 100, stream);
                    }
                    return frame;
                }
                frame.recycle();
            }
            SystemClock.sleep(120);
        }
        capture(name + "-timeout");
        throw new AssertionError("Timed out waiting for " + name + ", selected scene=" + store.mode
                + ", renderer=" + ((SceneSurface) field(activity,"scene")).displayedMode());
    }
    private void autoScroll(){
        ScrollView viewport=chat().findViewWithTag("nota-transcript");
        StringBuilder paragraphs=new StringBuilder();
        for(int i=0;i<36;i++)paragraphs.append("Paragraph ").append(i+1).append(" of the answer.\n\n");
        LiveAnswer longReply=LiveAnswer.plain(paragraphs.toString(),"AI answer");
        java.util.function.BooleanSupplier atBottom=()->viewport.getScrollY()>0
            && !viewport.isLayoutRequested() && !viewport.canScrollVertically(1);

        main(()->{
            chat().newChat();
            chat().begin("First question");
            chat().finish(longReply,false);
        });
        await(atBottom,"A reply completed in the same frame as Send did not scroll to its end");
        main(()->{
            viewport.scrollTo(0,0);
            chat().begin("Second question");
        });
        await(atBottom,"Sending from earlier in the transcript did not reveal the new question");
        main(()->{
            viewport.scrollTo(0,0);
            chat().progress("Checking sources");
        });
        await(()->!viewport.isLayoutRequested() && viewport.getScrollY()==0,"Progress interrupted reading earlier messages");
        main(()->chat().finish(longReply,false));
        await(atBottom,"A long answer did not scroll to its end while reading an earlier message");

        main(()->viewport.scrollTo(0,0));
        send("Make default");
        await(()->chat().clarification()==NotaClarification.DEFAULT && atBottom.getAsBoolean(),
            "A local reply did not scroll to its clarification choices");
        main(()->chat().newChat());
        await(()->!viewport.isLayoutRequested() && viewport.getScrollY()==0,"New chat retained a queued scroll");
    }

    private void helpAndHistory() throws Exception {
        main(()->{chat().newChat();model.set("cloud_ai",0);model.set("scene",8);model.set("wallpaper_source",0);chat().syncCloud();});
        capture("120-nota-welcome-ice");
        click("Help with my Android");
        check(chat().clarification()==NotaClarification.ANDROID_HELP,"Android help did not open its device topics");
        click("How much storage is free on this device?");
        check(chat().answer.getText().toString().contains("available to apps"),"Android storage choice missed the local device route");
        SharedPreferences prefs=activity.getSharedPreferences("nota_conversations",0);
        NotaConversation.Chat previous=new NotaConversation(prefs.getString("document","")).current();
        main(()->chat().newChat());
        send("What Android version am I on?");
        String current=new NotaConversation(prefs.getString("document","")).current().id;
        main(()->chat().draft("Keep this draft"));
        click("Conversation menu");
        check(field(activity,"areaMenuBody")!=null,"Nota overflow did not use the scene menu presenter");
        check(find((View)field(activity,"areaMenuBody"),v->v instanceof TextView && "Launcher settings".contentEquals(((TextView)v).getText()))==null,"Duplicate settings shortcut in overflow");
        capture("120-nota-overflow-ice");
        main(()->model.set("scene",9));
        capture("120-nota-overflow-lava");
        systemClick("Command examples");
        systemClick("Android and device");
        capture("120-nota-command-examples");
        systemClick("Is Battery Saver turned on right now?");
        check("Is Battery Saver turned on right now?".contentEquals(chat().question.getText()),"Device example did not fill the composer");
        check(new NotaConversation(prefs.getString("document","")).current().turns.size()==1,"Device example sent itself");
        main(()->chat().draft("Keep this draft"));
        click("Recent chats");
        capture("120-nota-history");
        clickHistoryTrash(previous.id);
        systemClick("Cancel");
        check(new NotaConversation(prefs.getString("document","")).chats.stream().anyMatch(c->previous.id.equals(c.id)),"Cancel removed the chat");
        clickHistoryTrash(previous.id);
        systemClick("Delete");
        await(()->new NotaConversation(prefs.getString("document","")).chats.stream().noneMatch(c->previous.id.equals(c.id)),
                "Confirmed history deletion did not remove its saved ID");
        NotaConversation remaining=new NotaConversation(prefs.getString("document",""));
        check(remaining.chats.stream().noneMatch(c->previous.id.equals(c.id)) && current.equals(remaining.current().id)
                && "Keep this draft".contentEquals(chat().question.getText()),"Deleting an older conversation changed the active chat or draft");
        clickHistoryTrash(current);
        systemClick("Delete");
        await(()->!current.equals(new NotaConversation(prefs.getString("document","")).current().id) && chat().question.length()==0,
                "Deleting the selected chat did not restore a valid chat");
        await(()->field(activity,"areaMenu")==null && savedChats().current().turns.isEmpty(),"Active deletion did not return to an empty chat");
    }

    private void clickHistoryTrash(String id) {
        main(()->{
            View sheet=(View)field(activity,"areaMenuBody");
            View trash=sheet.findViewWithTag("nota-delete:"+id);
            check(trash!=null&&trash.getContentDescription().toString().startsWith("Delete conversation:"),"Missing accessible history delete action");
            trash.performClick();
        });
    }

    private void studioPolish()throws Exception{
        main(()->{((android.view.inputmethod.InputMethodManager)activity.getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(chat().question.getWindowToken(),0);chat().newChat();});
        String code="  int count = 3;\n  System.out.println(count);";
        String rich="## A small plan\n\nStart with **one clear idea**, then take a quiet moment.\n\n- Write it down\n- Make a little space\n\n> Small steps count.\n\n```java\n"+code+"\n```\n\n| Option | Time |\n| --- | --- |\n| Start small | 5 minutes |\n| Take a break | 10 minutes |";
        main(()->{chat().begin("Help me shape a calmer day.");chat().finish(LiveAnswer.plain(rich,"AI answer"),false);});
        check(button("New conversation")!=null&&button("Conversation menu")!=null,"Dedicated AI header controls missing");
        check(find(v->v instanceof TextView&&"A small plan".contentEquals(((TextView)v).getText()))!=null,"Markdown heading was not rendered");
        check(find(v->v instanceof TableLayout)!=null,"Comparison table missing");
        main(()->button("Copy code").performClick());
        main(()->{android.content.ClipboardManager clipboard=(android.content.ClipboardManager)activity.getSystemService(Context.CLIPBOARD_SERVICE);check(clipboard.hasPrimaryClip()&&code.contentEquals(clipboard.getPrimaryClip().getItemAt(0).getText()),"Code copy lost its whitespace or contents");});
        main(()->button("Edit question without sending").performClick());check(chat().question.getText().toString().equals("Help me shape a calmer day."),"Edit question did not restore its draft");
        main(()->{chat().question.setText("");ScrollView transcript=(ScrollView)find(v->"nota-transcript".equals(v.getTag()));transcript.scrollTo(0,0);});SystemClock.sleep(1500);capture("097-nota-formatted");
        main(()->((ScrollView)find(v->"nota-transcript".equals(v.getTag()))).fullScroll(View.FOCUS_DOWN));capture("097-nota-code-table");
        helpAndHistory();
        cloudFailureRecovery();
        main(()->chat().draft("A draft for the previous conversation."));click("New conversation");check(chat().context().length()==0&&chat().question.length()==0,"Header new chat kept the prior draft or context");
        click("Conversation menu");systemClick("Command examples");systemClick("Launcher settings");await(()->((SettingsStudio)field(activity,"settingsStudio")).page().equals("root"),"Chat menu cannot return to launcher settings");check(desktop.isShown(),"Returning to Settings left the desktop hidden");
    }

}
