package com.nth.desktop3d;

import android.content.SharedPreferences;
import java.lang.reflect.Field;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

/** Exercise successive messages through the composer, including a real panel reopen or a new chat. */
public final class NotaThreadChecks {
    public interface Driver {
        void main(Runnable action);
        void pump() throws Exception;
        void record(JSONObject row) throws Exception;
    }
    private final MainActivity activity;
    private final Driver driver;
    private final boolean live;
    private SettingsStudio studio;
    private NotaChatView chat;
    private volatile int gets,posts;
    private volatile String payload="",endpoint="",provider="";
    static final String[] KEYS={"icon_size","drawer_icon_size","folder_icon_size","label_size","desktop_labels","drawer_labels","folder_labels","drawer_scroll","dock_content","show_dock","tilt","lock_layout","reduced_motion","grid_subgrid","feed_enabled","feed_provider","feed_edge"};
    static final int[] SEED={90,100,115,12,0,1,0,0,0,0,1,0,0,0,0,2,0};
    public NotaThreadChecks(MainActivity activity,Driver driver,boolean live){
        this.activity=activity;this.driver=driver;this.live=live;
    }
    private Object field(Object object,String key){
        try{Field f=object.getClass().getDeclaredField(key);f.setAccessible(true);return f.get(object);}
        catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    private void open(){
        try{
            java.lang.reflect.Method m=MainActivity.class.getDeclaredMethod("showSettings",String.class);m.setAccessible(true);m.invoke(activity,"nota");
            studio=(SettingsStudio)field(activity,"settingsStudio");chat=(NotaChatView)field(studio,"chat");
            Field f=SettingsStudio.class.getDeclaredField("cloud");f.setAccessible(true);((NotaSettingsClient)f.get(studio)).close();
            f.set(studio,new NotaSettingsClient(studio.model.store.preferences,studio::pause,allowed->new LiveQuestions.Transport(){
                final LiveQuestionHttp network=live?new LiveQuestionHttp(allowed):null;
                public String get(String u)throws Exception{gets++;return live?network.get(u):"{\"chatVersion\":1,\"webSearch\":true}";}
                public String post(String u,String body)throws Exception{
                    posts++;payload=body;endpoint=u.substring(u.lastIndexOf('/')+1);
                    if(live){
                        String response=network.post(u,body);
                        provider=new JSONObject(response).optString("provider");
                        return response;
                    }
                    JSONObject req=new JSONObject(body);String q=req.optString("question");
                    if(q.contains("recent review"))return new JSONObject().put("text","In this fixture, the Pixel 10 lasted 12 hours browsing.")
                        .put("searched",true).put("sources",new JSONArray().put(new JSONObject().put("title","Pixel 10 review").put("url","https://example.org/test-review"))).toString();
                    if(q.contains("latest Android version"))return new JSONObject().put("text","Android 17 is the current stable release in this test fixture.")
                        .put("searched",true).put("sources",new JSONArray().put(new JSONObject().put("url","https://developer.android.com/about/versions"))).toString();
                    String text=q.contains("train")?(q.startsWith("What did") && !req.optString("messages").contains("Copper Finch")?"I do not have that name.":"Copper Finch"):"A drawer is a sliding storage box.";
                    return new JSONObject().put("text",text).toString();
                }
                public void cancel(){if(network!=null)network.cancel();}
            },Clock.systemUTC()));
        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    public int run(List<String> rows,String group,boolean online)throws Exception{
        String previous="";int failures=0,turn=0;
        List<String> expectedHistory=new java.util.ArrayList<>();
        Map<String,Integer> expected=new LinkedHashMap<>();
        for(String row:rows){
            if(row.isEmpty()||row.startsWith("#"))continue;
            String[] cells=row.split("\t",-1);
            if(!cells[0].startsWith(group))continue;
            boolean fresh=!previous.equals(cells[0]),reopen=cells[1].startsWith("[reopen]"),reset=cells[1].startsWith("[new]"),external=cells[1].startsWith("[external]");
            String question=cells[1].replaceFirst("^\\[(?:reopen|new|external)\\]","");
            if(fresh){turn=0;expectedHistory.clear();expected.clear();for(int i=0;i<KEYS.length;i++)expected.put(KEYS[i],SEED[i]);if(cells[0].startsWith("N"))expected.put("drawer_labels",0);}
            if(reset)expectedHistory.clear();
            driver.main(()->{
                if(reopen||studio==null||field(activity,"settingsStudio")!=studio||!"nota".equals(studio.page()))open();
                if(fresh){studio.model.set("cloud_ai",online?1:0);for(Map.Entry<String,Integer> item:expected.entrySet())if(studio.model.value(item.getKey())!=item.getValue())studio.model.set(item.getKey(),item.getValue());}
                if(fresh||reset)chat.newChat();
                if(external)studio.model.set("drawer_icon_size",125);
            });
            Map<String,Integer> beforeSettings=new LinkedHashMap<>();
            driver.main(()->{for(String key:KEYS)beforeSettings.put(key,studio.model.value(key));});
            driver.pump();int before=gets,beforePosts=posts;
            endpoint="";provider="";
            long started=System.nanoTime();
            driver.main(()->{chat.question.setText(question);chat.send.performClick();});
            long end=System.nanoTime()+(live?85L:8L)*1_000_000_000L;
            boolean[] busy={true};
            do{driver.pump();driver.main(()->busy[0]=chat.busy());if(busy[0])Thread.sleep(12);}while(busy[0]&&System.nanoTime()<end);
            if(busy[0])throw new AssertionError("Reply timed out: "+question);
            if(!cells[3].equals("-"))for(String change:cells[3].split(",")){String[] kv=change.split("=");expected.put(kv[0],Integer.parseInt(kv[1]));}
            SharedPreferences saved=activity.getSharedPreferences("nota_conversations",0);
            NotaConversation.Chat c=new NotaConversation(saved.getString("document","")).current();
            NotaConversation.Turn last=c.turns.get(c.turns.size()-1);
            String answer=last.answer.text,want=cells[2],problem="",observed="";
            boolean release=want.equals("ANDROID_RELEASE");
            boolean review=want.equals("ANDROID_REVIEW");
            boolean remote=release||review||want.equals("REMOTE")||want.equals("MEMORY");
            if(!remote && (last.answer.searchFallback || answer.equals(NotaOfflineHelp.offlineLimit(question))))
                problem+="fallback instead of a launcher answer; ";
            if(!last.question.equals(question))problem+="wrong transcript; ";
            boolean originalReview=review&&"Published battery test".equals(last.answer.kind);
            if((gets>before)!=(remote&&online)||(posts>beforePosts)!=(remote&&online&&!originalReview))problem+="wrong cloud route; ";
            if(remote&&online){
                if(posts>beforePosts){
                    JSONObject request=new JSONObject(payload);
                    JSONArray history=request.optJSONArray("messages");
                    if(history==null && endpoint.equals("write")){
                        String marker="\nRECENT CONVERSATION:\n",prompt=request.optString("prompt");
                        int start=prompt.indexOf(marker);
                        if(start>=0)history=new JSONArray(new org.json.JSONTokener(prompt.substring(start+marker.length())));
                    }
                    if(history==null||history.length()!=expectedHistory.size())problem+="wrong cloud history; ";
                    else for(int h=0;h<history.length();h++){
                        JSONObject message=history.getJSONObject(h);
                        if(!expectedHistory.get(h).equals(message.optString("content"))||!(h%2==0?"user":"assistant").equals(message.optString("role"))){
                            problem+="wrong cloud history content; ";break;
                        }
                    }
                }
                if(last.answer.searchFallback||!last.cloud||answer.trim().isEmpty()||(want.equals("MEMORY")&&!answer.toLowerCase(java.util.Locale.ROOT).contains("copper finch")))problem+="cloud answer; ";
                if(question.contains("drawer in furniture")||question.contains("describe one in a single sentence")){
                    if(!answer.matches("(?is).*(stor(?:e|age|ing)|slid(?:e|ing)|compartment).*"))problem+="unrelated furniture answer; ";
                    if(question.contains("single sentence")&&answer.trim().split("[.!?]\\s+").length!=1)problem+="missed one-sentence request; ";
                }
                if(question.contains("title that includes its name")&&!answer.toLowerCase(java.util.Locale.ROOT).contains("copper finch"))problem+="missing requested title name; ";
                if(review && (!LiveQuestionPolicy.hasBatteryTestConditions(answer) || last.answer.sources.isEmpty()))problem+="missing measured review; ";
                if(release && (!answer.matches("(?is).*Android\\s+[0-9]+.*") || last.answer.sources.isEmpty()))problem+="missing sourced Android release; ";
                if(last.cloud&&!last.answer.searchFallback){
                    expectedHistory.add(question);expectedHistory.add(answer);
                    while(expectedHistory.size()>12)expectedHistory.subList(0,2).clear();
                }
            }else if(want.equals("MEMORY")){if(!answer.toLowerCase(java.util.Locale.ROOT).contains("copper finch"))problem+="missing offline recall; ";}
            else if(remote){if(!answer.toLowerCase(java.util.Locale.ROOT).matches("(?s).*(offline|cloud questions).*"))problem+="expected offline limit; ";}
            else if(want.startsWith("DEVICE_")){
                observed=DeviceAnswerOracle.expected(activity,want);
                if(!DeviceAnswerOracle.matches(want,answer,observed))problem+="Android reports "+observed+"; ";
            }
            else if(want.startsWith("@")){if(c.clarification==null||!c.clarification.name().equals(want.substring(1)))problem+="wrong clarification; ";}
            else if(!Pattern.compile(want,Pattern.CASE_INSENSITIVE|Pattern.DOTALL).matcher(answer).find())problem+="wrong answer; ";
            Map<String,Integer> actual=new LinkedHashMap<>();driver.main(()->{for(String key:KEYS)actual.put(key,studio.model.value(key));});
            for(String key:KEYS)if(!expected.get(key).equals(actual.get(key)))problem+=key+" expected "+expected.get(key)+" got "+actual.get(key)+"; ";
            if(!problem.isEmpty())failures++;
            JSONArray sources=new JSONArray();
            for(LiveAnswer.Source source:last.answer.sources)sources.put(source.url);
            driver.record(new JSONObject().put("sources",sources).put("case",cells[0]).put("turn",++turn).put("online",online).put("question",question).put("answer",answer)
                .put("settingsBefore",new JSONObject(beforeSettings)).put("settingsAfter",new JSONObject(actual))
                .put("transport",live?"network":"fixture").put("workerReached", live && !provider.isEmpty()).put("cloudPosts",posts-beforePosts).put("endpoint",endpoint).put("provider",provider)
                .put("elapsedMs",(System.nanoTime()-started)/1_000_000L).put("error",problem).put("expected",want).put("androidValue",observed));
            previous=cells[0];
        }
        return failures;
    }
}
