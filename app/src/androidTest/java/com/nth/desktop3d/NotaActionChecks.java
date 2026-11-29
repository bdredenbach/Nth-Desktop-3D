package com.nth.desktop3d;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import java.lang.reflect.Field;
import java.time.Clock;
import java.util.concurrent.atomic.AtomicInteger;

/** Drive the native composer and inspect the destination, reconnect session or saved value. */
public final class NotaActionChecks {
    private final MainActivity activity;
    private final SettingsModel model;
    private final CrystalPreferences crystal;
    private final AtomicInteger requests = new AtomicInteger();
    private SettingsStudio studio;
    private NotaChatView chat;
    private String phrase;

    public NotaActionChecks(MainActivity activity) throws Exception {
        this.activity = activity;
        openChat();
        model = studio.model;
        crystal = model.crystal;
    }

    public void run(boolean online) throws Exception {
        int oldMode=model.value("drawer_scroll");
        int oldConsent=model.value("cloud_ai");
        boolean oldFeed=crystal.feedEnabled(), oldEdge=crystal.feedEdgeSwipe();
        int oldProvider=crystal.feedProvider();
        SharedPreferences prefs=activity.getSharedPreferences("nota_conversations",0);
        String saved=prefs.getString("document",null);
        try {
            model.set("cloud_ai",online?1:0);
            for(String[] example:new String[][]{
                {"Take me to my apps","App drawer"}, {"Let me pick a widget","Widgets"},
                {"Manage my dock slots","Dock spaces"}, {"Show my home pages","Manage desktops"},
                {"Pull up the crystal cards","Crystal cards"}, {"Open Nth Feed","Nth Feed"},
                {"Show me Discover connection details","Discover connection"}
            }) {
                fresh(example[0]);
                check(find(activity.getWindow().getDecorView(),"Close "+example[1])!=null,"missing destination "+example[1]);
            }
            fresh("Open launcher settings"); checkPage("root");
            fresh("Open 3D settings"); checkPage("root");
            fresh("Open Google Discover settings"); checkPage("feed");
            fresh("Open my desktop grid"); checkPage("home");
            AlertDialog grid=(AlertDialog)field(studio,"gridDialog").get(studio);
            check(grid!=null && grid.isShowing(),"missing grid editor"); grid.dismiss();

            model.set("drawer_scroll",0);
            fresh("Make my app drawer scroll sideways");
            check(model.value("drawer_scroll")==1,"drawer did not turn horizontal");
            send("Switch my app drawer to vertical");
            check(model.value("drawer_scroll")==0,"drawer did not return to vertical");

            crystal.setFeedAccess(false,2,false);
            fresh("Restore my Google discover"); pending("DISCOVER_REPAIR");
            send("yes"); pending("DISCOVER_REPAIR");
            check(feed(false,2,false),"ambiguous confirmation changed the feed");
            choose("Restore the Discover swipe");
            check(feed(true,0,true),"swipe settings were not restored");
            send("undo that"); check(feed(false,2,false),"undo did not restore all three preferences");

            fresh("When I swipe right on my home screen I used to get the Google Discover feed.");
            pending("DISCOVER_REPAIR"); choose("Never mind");
            check(chat.clarification()==null && feed(false,2,false),"cancel changed the feed");

            fresh("Open the feed"); pending("FEED_TARGET"); send("the second one");
            check(find(activity.getWindow().getDecorView(),"Close Nth Feed")!=null,"second feed choice did not open Nth Feed");
            crystal.setFeedAccess(false,1,false);
            fresh("I want Google Discover back when I swipe right");
            check(feed(true,0,true),"explicit restoration did not set the swipe");
            send("undo that");check(feed(false,1,false),"undo lost Google app provider");
            String before=session();
            int attempts=attempts();
            fresh("Open Google Discover");
            check(!before.equals(session()) && attempts()>attempts && feed(true,0,true),"did not start Discover reconnect");
            crystal.setFeedAccess(false,2,false); before=session();
            fresh("Bring back my Google Discover"); pending("DISCOVER_REPAIR"); choose("Open Google Discover");
            check(!before.equals(session()) && feed(true,0,true),"repair choice did not start Discover reconnect");

            before=session();
            fresh("Tap the Open Google Discover option in settings");
            check(!before.equals(session()),"named control did not reconnect Discover");
            before=session();
            fresh("Google Discover disappeared"); pending("DISCOVER_REPAIR");
            send("open it");check(!before.equals(session()),"open it lost the Discover target");
            before=session();
            fresh("My Google Discover feed is blank after updating. What can I try?");
            check(chat.answer.getText().toString().contains("Force stop") && session().equals(before),"troubleshooting opened Discover");
            fresh("Don't open Google Discover"); checkPage("nota"); check(session().equals(before),"negation opened Discover");
            fresh("Open Google Discover and then open the app drawer"); checkPage("nota");
            check(session().equals(before),"compound request opened Discover");
            fresh("How do I add a widget to my desktop?"); checkPage("nota");
            check(chat.answer.getText().toString().contains("Widgets"),"widget question did not get instructions");
            fresh("Open Discover Bank");
            check(!"feed".equals(field(studio,"current").get(studio)) && session().equals(before),"bank name opened Discover settings");
            check(requests.get()==0,"launcher command contacted cloud");
        } finally {
            closePanel();
            model.set("drawer_scroll",oldMode);model.set("cloud_ai",oldConsent);
            crystal.setFeedAccess(oldFeed,oldProvider,oldEdge);
            prefs.edit().putString("document",saved).apply();
        }
    }

    public void noviceRequests(boolean online,java.util.List<String> examples) throws Exception {
        String[] ids={"desktop_labels","drawer_labels","folder_labels","icon_size","drawer_icon_size","label_size",
            "tilt","lock_layout","reduced_motion","dock_content","show_dock","cloud_ai"};
        int[] old=new int[ids.length];
        for(int i=0;i<ids.length;i++) old[i]=model.value(ids[i]);
        SharedPreferences prefs=activity.getSharedPreferences("nota_conversations",0);
        String saved=prefs.getString("document",null);
        try {
            model.set("cloud_ai",online?1:0);
            String initial=model.exportSettings().toString();
            for(String line:examples) {
                if(line.isEmpty() || line.startsWith("#")) continue;
                int split=line.indexOf('|');
                String expected=line.substring(0,split);
                chat.newChat();
                send(line.substring(split+1));
                if(expected.equals("SHORTCUT_HELP")) says("Remove shortcut");
                else pending(expected);
                check(initial.equals(model.exportSettings().toString()),"describing a symptom changed settings");
            }

            model.set("desktop_labels",0);model.set("drawer_labels",0);model.set("folder_labels",0);
            fresh("The words under my pictures disappeared");
            send("yes");pending("MISSING_NAMES");
            send("I'm not sure");says("Unlock the phone");pending("MISSING_NAMES");
            openChat();pending("MISSING_NAMES");
            send("inside those little groups");
            check(model.value("folder_labels")==1 && model.value("desktop_labels")==0 && model.value("drawer_labels")==0,"wrong label scope");
            send("undo that");check(model.value("folder_labels")==0,"could not undo folder labels");
            fresh("I just see little pictures and no names");choose("Show names on my home screen");
            check(model.value("desktop_labels")==1 && model.value("drawer_labels")==0,"home labels missed");
            fresh("My apps lost their names");send("the second one please");check(model.value("drawer_labels")==1,"list labels missed");
            fresh("My apps lost their names");send("home");says("already on");pending("MISSING_NAMES");
            send("actual photos");says("photo app");

            model.set("label_size",12);model.set("icon_size",100);model.set("drawer_icon_size",100);
            fresh("Can you make this easier to read?");choose("Make things easier to see");send("the words under my icons");
            check(model.value("label_size")==13 && model.value("icon_size")==100,"wrong readability control");
            fresh("Everything on here is too tiny");send("the full list");
            check(model.value("drawer_icon_size")==105 && model.value("icon_size")==100,"wrong icon size scope");
            fresh("Everything on here is too tiny");send("everywhere");says("Android Settings");
            model.set("icon_size",130);fresh("Everything on here is too tiny");send("the first one");says("largest");
            fresh("Make this easier to read");choose("Shorten a piece of writing");pending("SHORTEN");

            model.set("show_dock",0);model.set("dock_content",0);fresh("The thing at the bottom went away");send("the clock");
            check(model.value("show_dock")==1 && model.value("dock_content")==0,"wrong bottom row");
            fresh("The thing at the bottom went away");send("my favorites");check(model.value("dock_content")==1,"favorites missed");
            fresh("The thing at the bottom went away");send("the three buttons");says("Android Settings");

            model.set("tilt",1);model.set("lock_layout",0);model.set("reduced_motion",0);
            fresh("Why does everything wiggle?");send("when I tip it");
            check(model.value("tilt")==0 && model.value("lock_layout")==0 && model.value("reduced_motion")==0,"other motion settings changed");
            fresh("My little squares won't stay put");send("when I touch them");check(model.value("lock_layout")==1,"layout lock missed");
            fresh("Why does everything wiggle?");send("the menus");check(model.value("reduced_motion")==1,"reduced motion missed");
            fresh("I want my old layout back");choose("Undo my last launcher change");check(model.value("reduced_motion")==0 && model.value("lock_layout")==1,"undo scope");
            fresh("I've messed up my home screen");send("my saved file");checkPage("backup");

            fresh("Get rid of that thing");send("keep the app");says("Remove shortcut");
            fresh("Get rid of that thing");send("the whole app");says("Android confirmation");checkPage("nota");
            fresh("Get rid of that thing");send("the weather box");says("Widget actions");checkPage("nota");
            fresh("One of my apps vanished from my first screen");send("put it back");says("Add to this desktop");
            fresh("I had an app here yesterday and now it's gone");send("the third one");says("Android Settings");
            fresh("I want the weather right there without opening anything");send("the app one");checkPanel("Widgets");
            fresh("Can I see my calendar without opening an app?");send("the shiny one");checkPanel("Place Crystal Card");

            openChat();chat.newChat();
            chooseWelcome();pending("GET_STARTED");choose("Get my previous layout back");pending("PREVIOUS_LAYOUT");
            choose("Find an app in the full list");checkPanel("App drawer");
            fresh("Get rid of that thing");send("none of those");pending("GET_STARTED");choose("Never mind");
            check(chat.clarification()==null,"cancellation left an active choice");
            fresh("The thing at the bottom went away");chat.newChat();check(chat.clarification()==null,"new chat inherited a choice");
            fresh("It’s gone");send("the bottom row");pending("MISSING_BAR");send("the back button");says("Android Settings");
            fresh("Can you put it back?");send("one of my apps");pending("MISSING_APP");choose("Check if it’s still installed");says("Android Settings");
            fresh("Get rid of that thing");chat.newChat();send("set desktop icon size to 95");
            check(model.value("icon_size")==95,"expert command got stuck in guidance");
            fresh("My little squares won't stay put");send("Open my desktop grid");checkPage("home");
            fresh("The thing at the bottom went away");send("Open Google Discover settings");checkPage("feed");
            check(requests.get()==0,"local guidance requested a cloud provider");
        } finally {
            closePanel();
            for(int i=0;i<ids.length;i++) model.set(ids[i],old[i]);
            prefs.edit().putString("document",saved).apply();
        }
    }

    public void intermediateRequests(boolean online,java.util.List<String> rows) throws Exception {
        String[] ids={"icon_size","drawer_icon_size","folder_icon_size","label_size","desktop_labels","drawer_labels","folder_labels","drawer_scroll"};
        int[] seed={90,100,115,12,0,1,0,0}, old=new int[ids.length];
        for(int i=0;i<ids.length;i++)old[i]=model.value(ids[i]);
        int consent=model.value("cloud_ai"),subgrid=model.value("grid_subgrid");
        boolean enabled=crystal.feedEnabled(),edge=crystal.feedEdgeSwipe();int provider=crystal.feedProvider();
        SharedPreferences prefs=activity.getSharedPreferences("nota_conversations",0);
        String saved=prefs.getString("document",null);
        try {
            model.set("cloud_ai",online?1:0);
            for(String row:rows){
                if(row.isEmpty()||row.startsWith("#"))continue;
                String[] fields=row.split("\\|",-1);
                for(int i=0;i<ids.length;i++)if(model.value(ids[i])!=seed[i])model.set(ids[i],seed[i]);
                fresh(fields[0]);checkPage("nota");says(fields[3]);
                for(int i=0;i<ids.length;i++){
                    int expected=ids[i].equals(fields[1])?Integer.parseInt(fields[2]):seed[i];
                    check(model.value(ids[i])==expected,"wrong saved value for "+ids[i]);
                }
            }
            fresh("Bump the text under desktop icons up one notch.");pending("SHARED_LABEL_SIZE");send("no");
            check(model.value("label_size")==12 && chat.clarification()==null,"declining a shared change adjusted text");
            fresh("Bump the text under desktop icons up one notch.");model.set("label_size",14);openChat();choose("Apply to all three");check(model.value("label_size")==13,"approved label size was lost");
            send("undo that");check(model.value("label_size")==14,"undo missed shared label size");
            fresh("Set icons to 110%.");pending("ICON_AREA");send("not sure");pending("ICON_AREA");
            openChat();choose("Inside folders");check(model.value("folder_icon_size")==110&&model.value("icon_size")==90,"lost requested amount or area after reopening");
            send("undo that");check(model.value("folder_icon_size")==115,"undo missed original folder size");
            fresh("Set icons to 105%.");send("the second one");check(model.value("drawer_icon_size")==105&&model.value("icon_size")==90,"ordinal picked the wrong area");
            fresh("Set icons to 125%.");send("Never mind");check(chat.clarification()==null&&model.value("folder_icon_size")==115,"cancel applied a size");
            fresh("Set icons to 125%.");send("Open Google Discover settings");checkPage("feed");
            fresh("Show the names under my folder icons on the desktop.");choose("Turn on desktop labels");
            check(model.value("desktop_labels")==1&&model.value("folder_labels")==0,"wrong scope after consent");
            model.set("drawer_icon_size",130);fresh("Make my drawer icons a notch bigger.");says("already");check(model.value("drawer_icon_size")==130,"exceeded upper limit");
            model.set("folder_icon_size",70);fresh("Shrink the icons inside folders by one step.");says("already");check(model.value("folder_icon_size")==70,"exceeded lower limit");
            fresh("Let me see what's in my backup before I replace anything.");checkPage("backup");
            check(field(activity,"restoreConfirmation").get(activity)==null,"preview request started a restore");
            fresh("Could I put this folder down with my favorites?");says("empty space");
            int sort=model.value("folder_sort");fresh("I want to alphabetize what's inside a folder, just this one.");says("Sort apps");check(model.value("folder_sort")==sort,"changed the global sort");
            crystal.setFeedAccess(false,2,false);
            fresh("Which way do I swipe for Google Discover?");says("first desktop");check(feed(false,2,false),"a question changed the feed");
            int attempt=attempts();fresh("Open Discover just this once, leave my swipe alone.");
            check(attempts()>attempt&&feed(false,2,false),"one-time open changed swipe settings or never attempted Discover");
            int pages=model.store.pageCount();fresh("Show me where I can add another page without adding it yet.");checkPanel("Manage desktops");check(model.store.pageCount()==pages,"added a page during preview");
            model.set("grid_subgrid",0);fresh("Can I put a widget between grid lines?");says("currently Off");check(model.value("grid_subgrid")==0,"enabled subgrid from a question");
            int columns=model.value("grid_columns"),gridRows=model.value("grid_rows");
            fresh("Let me see the home grid before I change it.");checkPage("home");
            AlertDialog grid=(AlertDialog)field(studio,"gridDialog").get(studio);
            check(grid!=null&&grid.isShowing(),"missing grid preview");grid.dismiss();
            check(model.value("grid_columns")==columns&&model.value("grid_rows")==gridRows,"preview changed the grid");
            check(requests.get()==0,"sent a launcher request to the cloud");
        }finally{
            closePanel();
            for(int i=0;i<ids.length;i++)model.set(ids[i],old[i]);
            model.set("grid_subgrid",subgrid);model.set("cloud_ai",consent);crystal.setFeedAccess(enabled,provider,edge);
            prefs.edit().putString("document",saved).apply();
        }
    }

    private void chooseWelcome() {
        View button=find(chat,"Help with my home screen");
        check(button!=null,"missing welcome action");button.performClick();
    }
    private void checkPanel(String title) {
        check(find(activity.getWindow().getDecorView(),"Close "+title)!=null,"missing "+title);
    }
    private void says(String part) {
        check(chat.answer!=null && chat.answer.getText().toString().contains(part),"expected an answer containing "+part);
    }

    private void fresh(String text) throws Exception {
        if(field(activity,"settingsStudio").get(activity)!=studio || !"nota".equals(studio.page()))openChat();
        chat.newChat();send(text);
    }
    private void send(String text) {phrase=text;chat.question.setText(text);chat.send.performClick();check(!chat.busy(),"sent a local request to the cloud");}
    private void choose(String label) { View button=find(chat.suggestions,label);check(button!=null,"missing choice "+label);button.performClick(); }
    private void pending(String kind){check(chat.clarification()!=null && kind.equals(chat.clarification().name()),"missing clarification "+kind);}
    private void checkPage(String page) throws Exception {
        check(field(activity,"settingsStudio").get(activity)==studio && page.equals(field(studio,"current").get(studio)),"expected settings page "+page);
    }
    private String session() throws Exception {Object client=field(activity,"discover").get(activity);return (String)field(client,"bindingSession").get(client);}
    private int attempts() throws Exception {Object client=field(activity,"discover").get(activity);return field(client,"attempt").getInt(client);}
    private boolean feed(boolean enabled,int provider,boolean edge){return enabled==crystal.feedEnabled() && provider==crystal.feedProvider() && edge==crystal.feedEdgeSwipe();}
    private void openChat() throws Exception {
        java.lang.reflect.Method open=MainActivity.class.getDeclaredMethod("showSettings",String.class);open.setAccessible(true);open.invoke(activity,"nota");
        studio=(SettingsStudio)field(activity,"settingsStudio").get(activity);
        chat=(NotaChatView)field(studio,"chat").get(studio);
        Field cloud=field(studio,"cloud");((NotaSettingsClient)cloud.get(studio)).close();
        cloud.set(studio,new NotaSettingsClient(studio.model.store.preferences,studio::pause,allowed->{
            requests.incrementAndGet();throw new IllegalStateException("Unexpected cloud request");
        },Clock.systemUTC()));
    }
    private void closePanel() throws Exception {
        java.lang.reflect.Method close=MainActivity.class.getDeclaredMethod("closePanel");close.setAccessible(true);close.invoke(activity);
    }
    private static Field field(Object object,String name)throws Exception{Field f=object.getClass().getDeclaredField(name);f.setAccessible(true);return f;}
    private void check(boolean ok,String failure){if(!ok)throw new AssertionError(phrase+" — "+failure);}
    private static View find(View view,String label){
        if(view==null)return null;
        if(label.contentEquals(view.getContentDescription()==null?"":view.getContentDescription()))return view;
        if(view instanceof Button && label.contentEquals(((Button)view).getText()))return view;
        if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++){
            View hit=find(((ViewGroup)view).getChildAt(i),label);if(hit!=null)return hit;
        }
        return null;
    }
}
