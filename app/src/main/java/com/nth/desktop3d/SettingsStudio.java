package com.nth.desktop3d;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@android.annotation.SuppressLint("ViewConstructor")
final class SettingsStudio extends LinearLayout {
    interface Host {default void area(String id){}default void close(){}void setup();void home();void defaultApps();void arrange();void recenter();void feed();void reconnectFeed();void openDiscoverOnce();void feedDetails();String feedStatus();void googleApp();void cards();void widgets();void folder();void overview();void manage();void autoSort();String desktop(boolean add);void apps();void about();void backup(boolean restore);default void importLauncher(){}default void undoDesktopRestore(){}default void restoreWidgets(){}default void photoWallpaper(){}default void androidWallpaper(boolean live){}default void sceneWallpaper(){}default void createScene(){}default void importScene(){}default void exportScene(){}default void removeScene(){}default void dockSpaces(){}default void placeCards(){}default void randomizer(LinearLayout body){}default Runnable presets(LinearLayout body){return ()->{};}default int visibleGridRows(){return 6;}boolean openApp(String query);}
    static final String[][] PAGES={{"look","Look & feel","Desktop, menu and folder effects, glass and color"},{"home","Home screen","Grid, icon size, labels and placement"},{"dock","Dock","Visibility, spacing and material"},{"folders","Folders","Live folder layout and appearance"},{"drawer","App drawer","Icon layout and names"},{"search","Search & Nth Nota AI","Folder search, keyboard and cloud questions"},{"cards","Cards","Media, calendar, weather, photos and reading in crystal"},{"wallpaper","Wallpaper","Photos, your layered scenes and Android wallpapers"},{"motion","Scenes & motion","Aquatic scenes, 3D depth, tilt and motion"},{"shuffle","Scene randomizer","Selected scenes and optional timed shuffle"},{"gestures","Gestures","Actions on empty desktop space"},{"feed","Feed page","Built-in news, interests and edge swipe"},{"presets","Desktop presets","Save and restore complete desktop setups"},{"backup","Backup & restore","Desktops, folders, shortcuts, notes and settings"},{"nota","Nth Nota AI","Conversations, ideas, web answers and local commands"},{"about","Launcher","Default Home and app information"}};
    final SettingsModel model;private final Host host;private final SettingsPreview preview;private final EditText search;private final TextView title;
    private final AppCatalog catalog;private LinearLayout suggestions;private final LinearLayout body;private final ScrollView scroll;private String current="root",parent="root";private boolean advanced,searching;private final NotaSettingsClient cloud;private TextView answer;private Button send,undo;private EditText question;private NotaChatView chat;private NotaWeather weather;private final LinearLayout navigation;
    SettingsStudio(Context c,SettingsModel model,AppCatalog catalog,Host host,String page){
        super(c);this.model=model;this.host=host;this.catalog=catalog;cloud=new NotaSettingsClient(model.store.preferences,this::pause);setOrientation(VERTICAL);setClipChildren(false);setClipToPadding(false);
        navigation=Ui.row(c);
        Button back=Ui.quiet(c,"‹ Settings",this::back);
        navigation.addView(back,new LayoutParams(Ui.dp(c,110),Ui.dp(c,44)));
        title=Ui.text(c,"",17,Ui.TEXT);
        title.setTypeface(null,Typeface.BOLD);
        navigation.addView(title,new LayoutParams(0,-2,1));
        addView(navigation);
        search=new EditText(c);OptionStyle.search(search);search.setHint("Search settings");search.setContentDescription("Search settings");search.setTextColor(Ui.TEXT);search.setHintTextColor(Ui.MUTED);addView(search,new LayoutParams(-1,Ui.dp(c,48)));
        preview=new SettingsPreview(c,model,catalog);LayoutParams pp=new LayoutParams(-1,Ui.dp(c,c.getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE?96:172));pp.setMargins(0,Ui.dp(c,10),0,Ui.dp(c,12));addView(preview,pp);
        scroll=new FadingSettingsScrollView(c);body=Ui.column(c);body.setClipChildren(true);scroll.addView(body);addView(scroll,new LayoutParams(-1,0,1));
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int count,int after){}public void afterTextChanged(Editable e){}public void onTextChanged(CharSequence s,int st,int before,int count){if(searching)return;renderSearch(s.toString());}});
        setFocusableInTouchMode(true);requestFocus();showPage(page==null?"root":page);
    }
    void refreshPreview(){preview.refresh();}
    String page(){return current;}
    void tilt(float x,float y){preview.tilt(x,y);}
    boolean back(){if(!search.getText().toString().isEmpty()){search.setText("");return true;}if(current.equals("root"))return false;showPage(current.startsWith("choice:")?parent:"root");return true;}
    void activityPaused(){if(weather==null || !weather.waitingPermission()) pause();}
    void weatherPermissionResult(){if(weather!=null) weather.permissionResult();}
    void pause(){if(weather!=null){weather.close();weather=null;}cloud.cancel();if(chat!=null){chat.stop();syncChat();}else if(send!=null)send.setEnabled(true);}
    private android.app.AlertDialog gridDialog;
    void dispose(){if(gridDialog!=null)gridDialog.dismiss();pause();if(pageCleanup!=null){pageCleanup.run();pageCleanup=null;}model.endGesture();cloud.close();}
    private String pageTitle(String id){for(String[] p:PAGES)if(p[0].equals(id))return p[1];return "Settings";}
    private Runnable pageCleanup;
    private void clear(){if(pageCleanup!=null){pageCleanup.run();pageCleanup=null;}pause();if(chat!=null){removeView(chat);chat=null;}body.removeAllViews();question=null;answer=null;send=null;undo=null;scroll.scrollTo(0,0);}
    void showPage(String id){
        if(id.startsWith("choice:")){SettingsModel.Spec spec=model.specs.get(id.substring(7));if(spec!=null&&spec.options!=null){choice(spec);return;}id="root";}current=id;host.area(id);advanced=false;searching=true;search.setText("");searching=false;clear();
        boolean chatPage=id.equals("nota");
        title.setText(id.equals("root")?"":pageTitle(id));
        navigation.setVisibility(id.equals("root")||chatPage?GONE:VISIBLE);
        scroll.setVisibility(chatPage?GONE:VISIBLE);
        preview.setVisibility(chatPage?GONE:VISIBLE);
        preview.page(id);
        search.setVisibility(chatPage?GONE:VISIBLE);
        if(id.equals("root")){for(String[] page:PAGES)row(page[1],page[2],()->showPage(page[0]));return;}
        if(id.equals("nota")){nota();return;}
        if(id.equals("shuffle")){host.randomizer(body);control(model.specs.get("shuffle_enabled"));control(model.specs.get("shuffle_interval"));return;}
        if(id.equals("presets")){pageCleanup=host.presets(body);return;}
        if(id.equals("backup")){paragraph("Back up desktops, folders, dock spaces, widgets, settings, named presets, wallpaper, and both applied and draft scenes. The file also contains your notes, Nota conversations and draft, feed, reading links, and photo-card images. Android may ask you to reconnect widgets, shortcuts or permissions on another device.");row("Export desktop backup","Save and verify a .nth3dbackup file",()->host.backup(false));row("Restore backup","Preview the file before replacing desktop contents",()->host.backup(true));
            row("Import from another launcher","Add folders and installed apps from a Nova backup or Launcher3 database",host::importLauncher);
            try{int pending=new org.json.JSONArray(model.store.preferences.getString("restore_widgets","[]")).length();if(pending>0)row("Restore widgets ("+pending+")","Approve saved widget providers and positions",host::restoreWidgets);}catch(org.json.JSONException ignored){}
            if(RestoreJournal.undo(getContext()).isFile())row("Undo desktop restore","Recover the setup from before your last full restore",host::undoDesktopRestore);
            if(model.canUndo())row("Undo last restore or change",model.lastChange,()->{model.undo();showPage("backup");});return;}

        if(id.equals("about")){row("Setup & permissions","Default Home, media access and optional card permissions",host::setup);row("Set default Home","Choose Nth Desktop 3D as your launcher",host::home);row("About Nth Desktop 3D","Version and project information",host::about);return;}
        renderControls(id);
    }
    private void renderControls(String id){
        if(id.equals("dock"))row("Manage dock spaces","Choose apps, folders or Android widgets",host::dockSpaces);
        if(id.equals("motion"))row("Scene randomizer","Shuffle now or cycle selected scenes",()->showPage("shuffle"));
        if(id.equals("motion"))SceneCreatorBanner.addTo(body,"Manage custom scene","Edit object motion, depth and lighting",host::createScene);
        if(id.equals("wallpaper")){row("Import scene pack","Open a scene shared as a .nth3dscene file",host::importScene);if(LayeredScene.file(getContext(),false).exists())row("Export my scene","Share just your custom scene",host::exportScene);if(LayeredScene.file(getContext(),false).exists())row("Remove my scene","Remove the saved layered scene",host::removeScene);SceneCreatorBanner.addTo(body,"Create or edit a scene","Gallery background, separate objects and parallax depth",host::createScene);row("Choose a photo","Use an image from your device",host::photoWallpaper);}
        if(id.equals("look")){row("Desktop presets","Save or restore your complete setup",()->showPage("presets"));for(String effect:new String[]{"transition","menu_animation","folder_animation"})control(model.specs.get(effect));}
        if(id.equals("home"))row("Desktop grid",gridSummary(),this::openGrid);
        List<SettingsModel.Spec> settings=new ArrayList<>();for(SettingsModel.Spec s:model.specs.values())if(s.page.equals(id)&&!SettingsModel.gridSetting(s.id)&&!(id.equals("look")&&(s.id.equals("transition")||s.id.equals("menu_animation")||s.id.equals("folder_animation"))))settings.add(s);
        int visible=id.equals("home")?6:id.equals("motion")?9:id.equals("look")?7:settings.size();
        for(int i=0;i<Math.min(visible,settings.size());i++)control(settings.get(i));
        if(settings.size()>visible){LinearLayout extra=Ui.column(getContext());Button advancedButton=Ui.quiet(getContext(),"Advanced  ▾",()->{advanced=!advanced;extra.setVisibility(advanced?VISIBLE:GONE);});body.addView(advancedButton,new LayoutParams(-1,Ui.dp(getContext(),48)));body.addView(extra);extra.setVisibility(GONE);for(int i=visible;i<settings.size();i++)control(settings.get(i),extra);}
        if(id.equals("dock"))row("Manage dock spaces","Choose apps, folders or Android widgets",host::dockSpaces);
        if(id.equals("wallpaper")){if(LayeredScene.file(getContext(),false).exists())row("Remove my scene","Remove the saved layered scene",host::removeScene);row("Choose a 3D scene","Use the animated scene library",host::sceneWallpaper);row("Android wallpapers","Choose from installed wallpaper apps",()->host.androidWallpaper(false));row("Live wallpapers","Open Android’s live wallpaper picker",()->host.androidWallpaper(true));}
        if(id.equals("home")){row("Manage desktops","Preview, reorder and choose your Home screen",host::manage);row("Widgets","Browse previews and add a widget",host::widgets);row("Arrange desktop","Arrange shortcuts around existing widgets",host::arrange);row("Add desktop","Create and switch to an empty home screen",()->{host.desktop(true);preview.refresh();});row("Remove empty desktop","Keep at least one desktop; screens with items are kept",()->{host.desktop(false);preview.refresh();});row("New folder","Create a folder on this desktop",host::folder);row("All desktop shortcuts","Open or manage shortcuts on every desktop",host::overview);}
        if(id.equals("home")||id.equals("folders")||id.equals("drawer"))row("Auto pick and sort","Preview category folders and add a sorted desktop",host::autoSort);
        if(id.equals("drawer"))row("Open app drawer","Try the current layout",host::apps);
        if(id.equals("search"))row("Open Nth Nota AI","Local setting commands and optional cloud explanations",()->showPage("nota"));
        if(id.equals("folders"))row("Folder opening animation","Choose effects in Look & feel",()->focusSetting("folder_animation"));
        if(id.equals("motion"))row("Desktop transition","Choose effects in Look & feel",()->focusSetting("transition"));
        if(id.equals("motion"))row("Replay desktop transition","Animate the selected effect in the preview",preview::playTransition);
        if(id.equals("motion"))row("Recenter tilt","Center perspective while holding the phone comfortably",host::recenter);
        if(id.equals("cards"))row("Place card on desktop","Add a movable, resizable Crystal Card",host::placeCards);
        if(id.equals("cards"))row("Open crystal cards","Try your enabled cards",host::cards);
        if(id.equals("feed")){paragraph(host.feedStatus());paragraph("Nth Feed includes native news, interests, saved headlines and a publisher reader. It works without a companion app. Google Discover is the default and requires the Google app.");row("Open Nth Feed","News, sources and saved stories",host::feed);row("Open Google Discover","Connect the overlay inside Nth Desktop",host::reconnectFeed);row("Discover connection details","Connection stage, build mode and a copyable report",host::feedDetails);row("Open Google app","Open Google separately",host::googleApp);row("Open crystal cards","Media, calendar, weather, photos and reading",host::cards);}
        if(id.equals("gestures"))paragraph("Swipe on desktop space, apps or folders before holding. Widgets and Android navigation keep their own gestures.");
    }
    private void renderSearch(String value){
        String q=value.trim().toLowerCase(Locale.ROOT);if(q.isEmpty()){showPage(current.startsWith("choice:")?parent:current);return;}
        clear();navigation.setVisibility(VISIBLE);title.setText("Search results");int matches=0;
        if(LocalSearch.matches(q,"Desktop grid","rows columns row height subgrid positioning half cells Home screen")){
            matches++;row("Desktop grid",gridSummary(),()->focusSetting("grid_columns"));
        }
        for(SettingsModel.Spec s:model.specs.values())if(!SettingsModel.gridSetting(s.id)&&LocalSearch.matches(q,s.title,s.help+" "+pageTitle(s.page))){matches++;row(s.title,pageTitle(s.page)+" · "+s.value(),()->{focusSetting(s.id);});}
        if(matches==0)paragraph("No matching settings. Try grid, folders, opacity, gestures or tilt.");
    }
    void draftQuestion(String text){if(!current.equals("nota"))showPage("nota");chat.draft(text);}
    void findSettings(String text){search.setText(text);}
    private int gridRows(){
        int saved=model.value("grid_rows");
        return saved==0||AutoGrid.active(model.store,model.store.page)||model.store.preferences.getBoolean("folder_pattern_page_"+model.store.page,false)
                ?host.visibleGridRows():saved;
    }
    private String gridSummary(){return model.value("grid_columns")+" columns × "+gridRows()+" rows";}
    private void openGrid(){
        gridDialog=DesktopGridDialog.show(getContext(),model.value("grid_columns"),gridRows(),model.value("grid_subgrid")==1,
                (columns,rows,half)->{model.applyDesktopGrid(columns,rows,half);showPage("home");});
    }
    void focusSetting(String id){if(SettingsModel.gridSetting(id)){showPage("home");openGrid();return;}SettingsModel.Spec spec=model.specs.get(id);if(spec==null)return;if(spec.options!=null){choice(spec);return;}showPage(spec.page);View target=body.findViewWithTag("setting:"+id);if(target==null)return;for(android.view.ViewParent p=target.getParent();p instanceof View&&p!=body;p=p.getParent()){if(((View)p).getVisibility()==GONE)advanced=true;((View)p).setVisibility(VISIBLE);}android.view.ViewTreeObserver observer=target.getViewTreeObserver();observer.addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener(){public void onGlobalLayout(){if(observer.isAlive())observer.removeOnGlobalLayoutListener(this);if(target.isAttachedToWindow()&&target.getHeight()>0)target.requestRectangleOnScreen(new android.graphics.Rect(0,0,target.getWidth(),target.getHeight()),true);}});}
    private void control(SettingsModel.Spec s){control(s,body);}
    private void control(SettingsModel.Spec s,LinearLayout parent){
        LinearLayout card=Ui.column(getContext());card.setTag("setting:"+s.id);card.setPadding(0,Ui.dp(getContext(),8),0,Ui.dp(getContext(),12));parent.addView(card,new LayoutParams(-1,-2));
        if(s.toggle){Switch toggle=new Switch(getContext());OptionStyle.toggle(toggle);toggle.setText(s.title);toggle.setTextSize(15);toggle.setTextColor(Ui.TEXT);toggle.setMinHeight(Ui.dp(getContext(),48));toggle.setChecked(s.get.getAsInt()==1);toggle.setOnCheckedChangeListener((button,value)->{if(s.id.equals("cloud_ai")){
            NotaCloudAccess.changed(button,value,model.store.preferences,allowed->{
                model.set(s.id,allowed?1:0);preview.refresh();if(!allowed)pause();
            });
        }else {model.set(s.id,value?1:0);preview.refresh();}});card.addView(toggle,new LayoutParams(-1,-2));}
        else if(s.options!=null){Button option=OptionStyle.row(getContext(),s.title+"  ·  "+s.value(),()->choice(s));option.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);card.addView(option,new LayoutParams(-1,-2));}
        else{
            TextView label=Ui.text(getContext(),s.title+"  ·  "+s.value(),15,Ui.TEXT);label.setTypeface(null,Typeface.BOLD);card.addView(label);
            SeekBar slider=new SeekBar(getContext());OptionStyle.slider(slider);slider.setContentDescription(s.title);slider.setMax((s.max-s.min)/s.step);slider.setProgress((s.get.getAsInt()-s.min)/s.step);card.addView(slider,new LayoutParams(-1,Ui.dp(getContext(),44)));
            slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar bar,int value,boolean user){if(user){model.set(s.id,s.min+value*s.step);label.setText(s.title+"  ·  "+s.value());preview.refresh();}}public void onStartTrackingTouch(SeekBar bar){model.beginGesture();}public void onStopTrackingTouch(SeekBar bar){model.endGesture();}});
        }
        TextView help=Ui.text(getContext(),s.help,12,Ui.MUTED);help.setPadding(0,Ui.dp(getContext(),3),0,0);card.addView(help,new LayoutParams(-1,-2));
    }
    private void choice(SettingsModel.Spec s){navigation.setVisibility(VISIBLE);scroll.setVisibility(VISIBLE);preview.setVisibility(VISIBLE);host.area(s.page);parent=s.page;current="choice:"+s.id;clear();title.setText(s.title);search.setVisibility(VISIBLE);preview.page(s.id.equals("transition")?"transition":s.id.equals("menu_animation")||s.id.equals("folder_animation")?s.id:s.id.equals("folder_shape")?"folder_shape":s.id.equals("icon_shape")?"drawer":s.page);
        if(s.id.startsWith("gesture_")){row("Apps","Assign an installed app",()->gestureTargets(s,false));row("Shortcuts","Assign a saved desktop or folder shortcut",()->gestureTargets(s,true));}
        for(int i=0;i<s.options.length;i++){final int index=i;row((s.get.getAsInt()==i?"✓  ":"")+s.options[i],"Apply to the live preview",()->{if(s.id.startsWith("gesture_")&&(index==16||index==17)){gestureTargets(s,index==17);return;}model.set(s.id,index);preview.refresh();choice(s);if(s.id.equals("transition"))preview.playTransition();});}
        row("Done","Return to "+pageTitle(s.page),()->showPage(s.page));
    }
    private void row(String title,String detail,Runnable action){Button button=OptionStyle.row(getContext(),title+"\n"+detail,action);button.setContentDescription(title);button.setTextSize(14);button.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);button.setMinHeight(Ui.dp(getContext(),64));button.setElevation(Ui.dp(getContext(),2));button.setCameraDistance(Ui.dp(getContext(),1800));button.setOnTouchListener((v,e)->{if(!model.store.reducedMotion){if(e.getActionMasked()==android.view.MotionEvent.ACTION_DOWN)v.animate().translationZ(Ui.dp(getContext(),8)).scaleX(1.015f).scaleY(1.015f).setDuration(100).start();else if(e.getActionMasked()==android.view.MotionEvent.ACTION_UP||e.getActionMasked()==android.view.MotionEvent.ACTION_CANCEL)v.animate().translationZ(0).scaleX(1).scaleY(1).setDuration(180).start();}return false;});LayoutParams lp=new LayoutParams(-1,-2);lp.bottomMargin=Ui.dp(getContext(),6);body.addView(button,lp);}
    private void paragraph(String text){TextView view=Ui.text(getContext(),text,14,Ui.MUTED);view.setPadding(0,Ui.dp(getContext(),8),0,Ui.dp(getContext(),14));body.addView(view,new LayoutParams(-1,-2));}
    private void nota(){
        chat=new NotaChatView(getContext(),model.store.preferences,new NotaChatView.Host(){public void send(String text){ask(text);}public void stop(){pause();}public void changedCloud(boolean enabled){model.set("cloud_ai",enabled?1:0);if(!enabled)pause();}public void menu(){showChatMenu();}public void close(){host.close();}});addView(chat,new LayoutParams(-1,0,1));syncChat();
    }
    private void syncChat(){if(chat==null)return;chat.syncCloud();question=chat.question;send=chat.send;answer=chat.answer;suggestions=chat.suggestions;}
    private void reply(String text){if(chat!=null){chat.finish(LiveAnswer.plain(text,"On this device"),false);syncChat();}}
    private void offlineReply(String text){chat.finish(LiveAnswer.plain(text,"Offline answer"),false);syncChat();}
    private void clarify(NotaClarification prompt){
        clarify(prompt,prompt.question);
    }

    private void clarify(NotaClarification prompt,String message) {
        chat.finish(LiveAnswer.plain(message,"On this device"),false,prompt);
        syncChat();
    }

    private void chooseGuidance(NotaGuidance.Choice choice) {
        switch(choice) {
            case HOME_NAMES: guidedToggle("desktop_labels",1,"Names are already on for home screen shortcuts. If the names disappear when you open a folder or the app list, those screens have their own label switches."); break;
            case LIST_NAMES: guidedToggle("drawer_labels",1,"Names are already on in the full app list. If the problem is on your first screen, choose home screen names instead."); break;
            case FOLDER_NAMES: guidedToggle("folder_labels",1,"Names are already on inside folders. The name under a closed folder uses the home screen’s label setting."); break;
            case CAPTIONS: reply("Those words belong to your photo app. Open the picture there and look in its details or information panel for a caption or description."); break;
            case HOME_SIZE: enlarge("icon_size"); break;
            case TEXT_SIZE: enlarge("label_size"); break;
            case LIST_SIZE: enlarge("drawer_icon_size"); break;
            case PHONE_TEXT: focusReply("In Android Settings, search for “Display size and text.” Adjust Display size to enlarge items across apps, or Font size for text. You can also ask me to open display settings.",new NotaTurnFocus(NotaDeviceHelp.DISPLAY.id())); break;
            case FAVORITES: guidedToggle("dock_content",1,"The favorite-app row is already on. In 3D settings → Dock → Manage dock spaces, choose a space to see or change what it holds."); break;
            case CLOCK: guidedToggle("show_dock",1,"The Start and clock row is already enabled. Close the current panel to see it on the desktop."); break;
            case NAVIGATION: reply("The Back, Home, and recent-apps buttons belong to Android. Open Android Settings and search for “navigation.” Choose button navigation if you prefer visible buttons."); break;
            case TILT: guidedToggle("tilt",0,"The tilt effect is already off. If the movement happens when opening screens, Reduced motion is the next setting to try."); break;
            case ANIMATION: guidedToggle("reduced_motion",1,"Reduced motion is already on. If the background still shifts when you tip the phone, try turning off Tilt parallax."); break;
            case INSIDE_APP: reply("The launcher’s motion settings affect the desktop and its menus. For movement inside an app, look in that app’s display or motion settings. Include the app name and what moves if you ask for more help."); break;
            case LOCK: guidedToggle("lock_layout",1,"Your desktop layout is already locked. To move items again, turn off Lock desktop layout under Home screen in 3D settings."); break;
            case UNDO: reply(model.canUndo()?model.undo():"There’s no launcher change available to undo. If you saved a backup, you can review it in 3D settings → Backup & restore."); break;
            case BACKUP: reply("Opening Backup & restore. Choose Restore backup to preview a saved file before applying it."); showPage("backup"); break;
            case FIND_APP: runLauncherAction(NotaLauncherAction.APP_DRAWER); break;
            case LOST_SHORTCUT: clarify(NotaClarification.MISSING_APP); break;
            case LOST_ROW: clarify(NotaClarification.MISSING_BAR); break;
            case LOST_NAMES: clarify(NotaClarification.MISSING_NAMES); break;
            case REPLACE_SHORTCUT: focusReply("Open the full app list and find the app. Touch and hold its picture, then choose Add to this desktop. This puts a shortcut on the current page.",new NotaTurnFocus("shortcut_help")); break;
            case CHECK_INSTALL: reply("Open Android Settings → Apps and look for the app by name. If it’s there, open the launcher’s full app list to find its shortcut. If it’s missing from Android’s list too, check the store where you installed it."); break;
            case PICK_WIDGET: runLauncherAction(NotaLauncherAction.WIDGETS); break;
            case PLACE_CARD: reply("Choose a crystal card to place on the current desktop."); host.placeCards(); break;
            case SHORTCUT: focusReply("Touch and hold the app’s picture on your home screen, then tap Remove shortcut. The app stays installed and you can still open it from the full app list.",new NotaTurnFocus("shortcut_help")); break;
            case UNINSTALL: reply("Open the full app list and touch and hold the app you mean. Choose Uninstall if it’s offered, then review the Android confirmation."); break;
            case WIDGET: reply("Touch and hold the widget on your desktop until Widget actions appears. Choose Remove to take that widget off the desktop."); break;
            case READABILITY: clarify(NotaClarification.SMALL_ITEMS); break;
            case SHORT_TEXT: clarify(NotaClarification.SHORTEN); break;
            case STEADY: clarify(NotaClarification.UNWANTED_MOTION); break;
            case RECOVER: clarify(NotaClarification.PREVIOUS_LAYOUT); break;
        }
    }

    private void guidedToggle(String id,int value,String already) {
        if(model.value(id)==value) clarify(chat.clarification(),already);
        else setChatSetting(id,value);
    }

    private void enlarge(String id) {
        SettingsModel.Spec spec=model.specs.get(id);
        int value=model.value(id);
        if(value==spec.max) clarify(chat.clarification(),spec.title+" is already at its largest setting ("+spec.value()+").");
        else setChatSetting(id,Math.min(spec.max,value+spec.step),1);
    }

    private void runLauncherAction(NotaLauncherAction action) {
        if (action.message != null) reply(action.message);
        switch (action) {
            case ASK_REPAIR: clarify(NotaClarification.DISCOVER_REPAIR); break;
            case ASK_FEED: clarify(NotaClarification.FEED_TARGET); break;
            case RESTORE_SWIPE:
                String oldToken=model.undoToken(),restored=model.restoreDiscoverSwipe();
                focusReply(restored,oldToken.equals(model.undoToken())?null:new NotaTurnFocus("last_launcher_change",0,0,0,model.undoToken()));break;
            case HORIZONTAL: setChatSetting("drawer_scroll",1); break;
            case VERTICAL: setChatSetting("drawer_scroll",0); break;
            case DISCOVER_ONCE: host.openDiscoverOnce(); break;
            case BACKUP_PREVIEW: showPage("backup"); break;
            case FOLDER_TO_DOCK: case SORT_ONE_FOLDER: break;
            case DISCOVER_GESTURE:
                boolean active=model.crystal.feedEnabled() && model.crystal.feedProvider()==0 && model.crystal.feedEdgeSwipe();
                focusReply("Swipe right from your first desktop. "+(active?"Your swipe is set to Google Discover.":"To use Google Discover there, open 3D settings → Feed page and select Google Discover with the edge swipe enabled."),new NotaTurnFocus("discover_help"));break;
            case SUBGRID_HELP:
                reply("Yes. In 3D settings → Home screen → Desktop grid, turn on Subgrid positioning. Then drag the widget, app or folder halfway between grid positions. Subgrid positioning is currently "+model.specs.get("grid_subgrid").value()+".");break;
            case DISCOVER: host.reconnectFeed(); break;
            case FEED_SETTINGS: showPage("feed"); break;
            case FEED_DETAILS: host.feedDetails(); break;
            case NTH_FEED: host.feed(); break;
            case GOOGLE_APP: host.googleApp(); break;
            case CARDS: host.cards(); break;
            case APP_DRAWER: host.apps(); break;
            case WIDGETS: host.widgets(); break;
            case DOCK_SPACES: host.dockSpaces(); break;
            case DESKTOPS: host.manage(); break;
            case GRID: focusSetting("grid_columns"); break;
            case ROOT_SETTINGS: showPage("root"); break;
        }
    }

    private void chooseDefault(NotaClarification.DefaultTarget target){
        switch(target){
            case HOME_APP:
                reply("Choose Nth Desktop 3D in Android’s Home app picker if prompted.");
                host.home();
                break;
            case HOME_PAGE:
                reply("In Manage desktops, tap Set Home on the page you want.");
                host.manage();
                break;
            case NOTA_ASSISTANT:
                reply("Nth Nota AI runs inside Nth Desktop 3D. To open it with a gesture, choose Nth Nota AI in the launcher’s gesture settings. Android’s default assistant picker can only offer apps registered as system assistants.");
                break;
            case OTHER_APP:
                reply("Choose the type of app you want to change in Android’s Default apps settings.");
                host.defaultApps();
                break;
        }
    }

    private void focusReply(String text,NotaTurnFocus focus){
        chat.finish(LiveAnswer.plain(text,"On this device"),false,null,null,focus);syncChat();
    }
    private void setChatSetting(String id,int value){setChatSetting(id,value,0);}
    private void setChatSetting(String id,int value,int step){
        int before=model.value(id);
        NotaTurnFocus previous=chat==null?null:chat.focus();
        String result=model.set(id,value);
        SettingsModel.Spec spec=model.specs.get(id);
        String lastToggle=spec!=null && spec.toggle && !id.equals("cloud_ai") && model.value(id)==value?id:null;
        if(chat!=null){
            NotaTurnFocus focus=null;
            if(NotaTurnFocus.supported(id)){
                focus=new NotaTurnFocus(id);
                if(model.value(id)==value && value!=before)focus=new NotaTurnFocus(id,before,value,step,model.undoToken());
                else if(previous!=null && previous.id.equals(id))focus=previous;
            }
            if(focus==null && spec!=null && model.value(id)==value && value!=before)
                focus=new NotaTurnFocus("last_launcher_change",0,0,0,model.undoToken());
            chat.finish(LiveAnswer.plain(result,"On this device"),false,null,lastToggle,focus);
            syncChat();
        }
    }

    private void scopedSetting(NotaScopedSetting request,String area){
        if(request.operation==NotaScopedSetting.Operation.CONFLICT){
            reply("Which single change would you like first? Give the area and the value you want for it.");
            return;
        }
        if(request.operation==NotaScopedSetting.Operation.FOLDER_NAMES){clarify(NotaClarification.DESKTOP_FOLDER_NAMES);return;}
        if(request.operation==NotaScopedSetting.Operation.WRONG_UNIT){
            reply(request.setting.equals("icons")?"Icon size uses a percentage. Give the area and percentage, such as “set drawer icons to 110%”.":"Label text size uses sp. Give the size and the area to change.");return;
        }
        if(area==null){clarify(NotaClarification.ICON_AREA);return;}
        String id=request.id(area);
        SettingsModel.Spec spec=model.specs.get(id);
        int value=model.value(id);
        String unit=id.endsWith("icon_size")?"%":id.equals("label_size")?" sp":"";
        boolean sharedText=id.equals("label_size");
        String sharedEffect=sharedText?" It applies on Home, in the drawer, and inside folders.":"";
        if(request.operation==NotaScopedSetting.Operation.READ){readFocus(id,sharedEffect);return;}
        if(request.operation==NotaScopedSetting.Operation.EXPLAIN){
            String page=sharedText||area.equals("home")?"Home screen":area.equals("drawer")?"App drawer":"Folders";
            String effect=spec.toggle?" Hiding names leaves the app icons in place.":" Move the slider to adjust the size.";
            focusReply("Open 3D settings → "+page+" → "+spec.title+"."+effect+" The current value is "+spec.value()+unit+"."+sharedEffect,new NotaTurnFocus(id));
            return;
        }
        int target=request.operation==NotaScopedSetting.Operation.STEP?Math.min(spec.max,Math.max(spec.min,value+request.amount*spec.step)):request.amount;
        if(sharedText && target!=value && target>=spec.min && target<=spec.max){
            chat.pendingLabelSize(target);
            clarify(NotaClarification.SHARED_LABEL_SIZE,"Changing label text from "+value+" sp to "+target+" sp affects Home, the drawer, and folders. Apply it to all three?");
            return;
        }
        setChatSetting(id,target,request.operation==NotaScopedSetting.Operation.STEP?request.amount:0);preview.refresh();
    }

    private void readFocus(String id,String detail){
        SettingsModel.Spec spec=model.specs.get(id);
        String unit=NotaTurnFocus.iconId(id)?"%":id.equals("label_size")?" sp":"";
        NotaTurnFocus focus=chat.focus();
        if(focus==null || !focus.id.equals(id))focus=new NotaTurnFocus(id);
        String verb=id.endsWith("_labels")?" are currently ":" is currently ";
        focusReply(spec.title+verb+spec.value()+unit+"."+detail,focus);
    }
    private static final java.util.regex.Pattern FOLLOW_VALUE=java.util.regex.Pattern.compile(
        "(?:(?:set|make|change) (?:it|them|those|that) (?:to )?)?(-?[0-9]{1,6})(%| percent| sp)?(?: then| instead)?");
    private static final java.util.regex.Pattern FOLLOW_AREA=java.util.regex.Pattern.compile(
        "(what about|and|i meant|change that to|use) (.+?)( instead| too| as well)?");
    private static final java.util.regex.Pattern FOLLOW_STEP=java.util.regex.Pattern.compile(
        "(?:(?:only |just )?(?:make (?:them|it|those) )?(?:one (?:notch|step)|a notch|a little|a bit) (bigger|larger|smaller)(?: again)?|(?:one more (?:step|notch)|a little more|another (?:step|notch)))");
    private boolean threadReply(String words,NotaClarification pending){
        String phrase=words.replaceFirst("^actually[, ]+","").replaceAll(",","").replaceFirst(" please$","");
        NotaTurnFocus focus=chat.focus();
        if(pending!=null && NotaClarification.cancel(phrase)){reply("Canceled.");return true;}
        if(phrase.matches("(?:then )?leave (?:it|them|both) alone|no leave both alone") && (pending!=null||focus!=null)){
            reply("I kept your settings unchanged.");return true;
        }
        if(pending==NotaClarification.SHARED_LABEL_SIZE && phrase.matches("(?:what about )?(?:only|just) (?:on |in )?(?:home|the drawer|folders)")){
            clarify(pending,"This slider is shared by all three areas. You can apply it to all three or leave the size as it is.");return true;
        }
        if(pending!=null)return false;
        boolean undo=phrase.matches("undo (?:that|it)|put (?:it|them|those|that) back(?: the way (?:it was|they were))?");
        if(undo && focus!=null && !focus.undoToken.isEmpty()){
            if(focus.canUndo(model))focusReply(model.undo(),new NotaTurnFocus(focus.id));
            else reply("The setting has changed since that conversation. Ask for its current value before choosing what to change.");
            return true;
        }
        if(undo && ((focus!=null && NotaTurnFocus.supported(focus.id)) || phrase.startsWith("undo"))){
            reply("There is no setting change from this conversation to undo.");return true;
        }
        if(focus==null){
            if(FOLLOW_STEP.matcher(phrase).matches() && !chat.followsCloudReply()){clarify(NotaClarification.SMALL_ITEMS);return true;}
            return false;
        }
        if(focus.id.equals("shortcut_help") && phrase.matches("will (?:the app|it) still be (?:there|installed)|will (?:it|that) (?:delete|uninstall|remove) (?:my |the )?app")){
            focusReply("The app stays installed. Removing its Home shortcut leaves the app available in your app drawer.",focus);return true;
        }
        if(focus.id.equals("discover_help") && phrase.matches("(?:just )?open it (?:this|just this) once")){
            runLauncherAction(NotaLauncherAction.DISCOVER_ONCE);return true;
        }
        SettingsModel.Spec spec=model.specs.get(focus.id);
        if(spec==null)return false;
        if(phrase.matches("what (?:is|size (?:is|are)) (?:it|they|them|those)(?: set to)?(?: now)?|how (?:big|large) (?:is|are) (?:it|they)(?: now)?|which way is it(?: now)?|(?:is it|are they|are those) (?:still )?(?:on|off)(?: now)?")){
            readFocus(focus.id,"");return true;
        }
        java.util.regex.Matcher area=FOLLOW_AREA.matcher(phrase);
        if((focus.icons()||focus.labels()) && (area.matches()||phrase.endsWith(" instead"))){
            boolean matched=area.matches();
            String scope=NotaScopedSetting.scope(matched?area.group(2):phrase.substring(0,phrase.length()-8));
            if(scope!=null){
                String id=focus.icons()?(scope.equals("home")?"icon_size":scope+"_icon_size"):(scope.equals("home")?"desktop":scope)+"_labels";
                boolean correct=phrase.endsWith(" instead")||(matched&&area.group(1).equals("i meant"));
                boolean also=phrase.matches(".* (?:too|as well)");
                if(!correct&&!also){readFocus(id,"");return true;}
                if(!focus.canUndo(model)){focusReply("Which change would you like to make there? Give the area and value.",focus);return true;}
                if(id.equals(focus.id)){readFocus(id,"");return true;}
                SettingsModel.Spec destination=model.specs.get(id);
                int old=model.value(id),target=focus.step==0?focus.applied:Math.max(destination.min,Math.min(destination.max,old+focus.step*destination.step));
                if(correct){
                    String result=model.correctArea(focus,id,target);
                    if(result==null)focusReply("Which setting should I change? You can undo the previous change first.",focus);
                    else focusReply(result,new NotaTurnFocus(id,old,target,focus.step,model.undoToken()));
                }else setChatSetting(id,target,focus.step);
                return true;
            }
        }
        if(focus.icons()){
            java.util.regex.Matcher value=FOLLOW_VALUE.matcher(phrase),step=FOLLOW_STEP.matcher(phrase);
            if(value.matches()){
                if(" sp".equals(value.group(2))){focusReply("Icon sizes use a percentage. Which percentage would you like?",focus);return true;}
                setChatSetting(focus.id,Integer.parseInt(value.group(1)));return true;
            }
            if(step.matches()){
                boolean smaller="smaller".equals(step.group(1)) || (step.group(1)==null && focus.step<0);
                int delta=smaller?-1:1;
                setChatSetting(focus.id,Math.max(spec.min,Math.min(spec.max,model.value(focus.id)+delta*spec.step)),delta);return true;
            }
        }
        if(spec.toggle && phrase.matches("(?:just )?turn (?:it|them|those) (?:back )?(?:on|off)(?: again)?")){
            setChatSetting(focus.id,phrase.matches(".* on(?: again)?")?1:0);return true;
        }
        if(focus.id.equals("drawer_scroll") && phrase.matches("(?:make it|switch it to|back to) (?:sideways|horizontal|vertical|up and down)")){
            setChatSetting(focus.id,phrase.matches(".*(?:sideways|horizontal)")?1:0);return true;
        }
        return false;
    }

    private String toggleId(String words){
        String name=words.replaceFirst("^(?:the |my )","");
        if(name.equals("tilt") || name.equals("parallax"))return "tilt";
        if(name.equals("dock"))return "show_dock";
        if(name.equals("cloud questions"))return "cloud_ai";
        if(name.equals("feed"))return "feed_enabled";
        for(SettingsModel.Spec spec:model.specs.values())
            if(spec.toggle && name.equals(spec.title.toLowerCase(Locale.ROOT)))return spec.id;
        return null;
    }

    private void offlineHeadlines(String query) {
        NotaHeadlines topic=NotaHeadlines.match(query);
        LiveAnswer saved=topic==null?null:topic.read(new FeedRepository(getContext()).visible(false,""),java.time.Clock.systemDefaultZone(),true);
        if(saved==null)reply(NotaOfflineHelp.offlineLimit("news"));
        else{chat.finish(saved,false);syncChat();}
    }

    private boolean notificationHelp(String text, NotaClarification pending) {
        String q=LiveQuestionPolicy.words(text);
        if(q.matches("(?:(?:my |the )?notifications (?:have stopped|stopped|are missing|are silent)|why are (?:my |the )?notifications silent|i (?:stopped getting|am missing) notifications)")){
            clarify(NotaClarification.NOTIFICATIONS, "Is this happening for one app or for every app? For silent alerts, also check your notification volume and Do Not Disturb.");
        } else if(pending==NotaClarification.NOTIFICATIONS && q.matches("(?:(?:only|just) )?(?:for |in |from )?(?:one|a single) app")){
            clarify(NotaClarification.NOTIFICATION_APP);
        } else if(pending==NotaClarification.NOTIFICATIONS && q.matches("(?:(?:for|in|from) )?(?:all (?:my )?apps|every app)|everywhere")){
            reply("Check notification volume and Do Not Disturb in Quick Settings. In Android Settings → Notifications, check App notifications for disabled apps.");
        } else if(pending==NotaClarification.NOTIFICATION_SETTINGS && q.matches("open (?:it|that|settings|those settings|(?:app )?notification settings)")){
            reply(NotaNotifications.open(getContext(),catalog,chat.lastQuestion()));
        } else if(pending==NotaClarification.NOTIFICATION_APP && NotaNotifications.isName(text,catalog)){
            String name=NotaNotifications.name(text);
            clarify(NotaClarification.NOTIFICATION_SETTINGS,"For "+name+", open Android Settings → Apps → "+name+" → Notifications. Check Allow notifications and whether the affected category is silent or turned off. I can’t read or change those settings here.");
        } else return false;
        return true;
    }

    private void ask(String input){
        String text=input.trim();if(text.isEmpty()||chat==null||chat.busy())return;
        org.json.JSONArray history=chat.context();boolean searchAlways=chat.alwaysSearch();cloud.cancel();chat.begin(text);syncChat();
        String words=NotaClarification.words(text);
        boolean dropTopic=words.startsWith("never mind,") || words.startsWith("nevermind,");
        boolean newTopic=dropTopic || words.startsWith("new question:") || words.startsWith("different question:") || (chat.clarification()!=null && words.startsWith("instead,"));
        if(newTopic){
            text=text.substring(text.indexOf(dropTopic||words.startsWith("instead,")?',':':')+1).trim();
            words=NotaClarification.words(text);
        }
        NotaClarification pending=newTopic?null:chat.clarification();
        if (LiveQuestionPolicy.words(text).equals("help with my android")) { clarify(NotaClarification.ANDROID_HELP);return; }
        if(pending!=null && NotaClarification.cancel(words)){reply("Canceled.");return;}
        if(pending==NotaClarification.NEWS && words.matches("[\\p{L}][\\p{L} .,'’&-]{0,60}")
                && !words.matches("^(?:what|how|when|where|why|who|can|could|please|make|set|open|turn|explain|tell|write|summarize)\\b.*")){
            if (NotaClarification.stillUnclear(words)){clarify(pending);return;}
            String request="What are today’s headlines for "+text+"?";
            if (model.value("cloud_ai")==0){offlineHeadlines(request);return;}
            askCloud(request,history,true);
            return;
        }
        if(pending!=null && pending.writing()){
            if(model.value("cloud_ai")==0){
                if(pending==NotaClarification.REWRITE) offlineReply(NotaOfflineTasks.lightEdit(text));
                else offlineReply(NotaOfflineTasks.excerpt(text,pending==NotaClarification.SHORTEN));
                return;
            }
            askCloud(pending.writingRequest(text),history,false);
            return;
        }
        String description=NotaGuidance.normalize(words);
        NotaTurnFocus previousTopic = newTopic ? null : chat.focus();
        String folderHelp = NotaOfflineHelp.folderHelp(text, previousTopic != null && "folder_help".equals(previousTopic.id));
        if (folderHelp != null) {
            focusReply(folderHelp, new NotaTurnFocus("folder_help"));
            return;
        }
        NotaDeviceHelp.Reply device = NotaDeviceHelp.answer(getContext(), text, previousTopic);
        if (device != null && (device.topic != NotaDeviceHelp.AMOUNT || newTopic || !chat.followsCloudReply())) {
            focusReply(device.text, new NotaTurnFocus(device.topic.id()));
            return;
        }
        if(notificationHelp(text, pending))return;
        if(!newTopic && threadReply(words,pending))return;
        if(pending!=null && pending.guide!=null){
            NotaGuidance.Choice choice=pending.guide.choice(description);
            if(choice!=null){chooseGuidance(choice);return;}
            if(description.matches("none of (?:those|these)|something else|neither|no")){
                clarify(NotaClarification.GET_STARTED);return;
            }
            if(description.matches("what do you mean|whats the difference|can you explain|im not sure|not sure|i dont know|maybe")){
                clarify(pending,pending.guide.example());return;
            }
        }
        if((pending==NotaClarification.SHARED_LABEL_SIZE || pending==NotaClarification.DESKTOP_FOLDER_NAMES) && words.matches("no|nope|keep it as it is")){
            reply("Canceled.");return;
        }
        if(pending==NotaClarification.SHARED_LABEL_SIZE && words.matches("yes|all three|apply to all three")){
            Integer target=chat.pendingLabelSize();
            if(target!=null){setChatSetting("label_size",target);preview.refresh();return;}
            reply("Which label text size would you like?");return;
        }
        if(pending==NotaClarification.DESKTOP_FOLDER_NAMES && words.matches("yes|both|turn on desktop labels")){
            setChatSetting("desktop_labels",1);return;
        }
        if(pending==NotaClarification.ICON_AREA){
            String area=NotaScopedSetting.scope(words);
            NotaScopedSetting original=area==null?null:chat.unscopedIconRequest();
            if(original!=null){scopedSetting(original,area);return;}
        }
        NotaScopedSetting scoped=NotaScopedSetting.parse(words);
        if(scoped!=null){scopedSetting(scoped,scoped.area);return;}
        if(words.matches("make (?:it|this|that) (?:a (?:notch|bit|little) )?bigger") && !chat.followsCloudReply()){
            clarify(NotaClarification.SMALL_ITEMS);return;
        }
        if(NotaGuidance.wantsShortcutHelp(description)){chooseGuidance(NotaGuidance.Choice.SHORTCUT);return;}
        NotaClarification symptom=NotaClarification.describe(description);
        if(symptom!=null && !(chat.followsCloudReply() && !newTopic && NotaGuidance.refersToConversation(description))){
            clarify(symptom);return;
        }
        NotaLauncherAction followUp=NotaLauncherAction.followUp(words,pending);
        if(followUp!=null){runLauncherAction(followUp);return;}
        NotaClarification prompt=NotaClarification.request(words,chat.followsCloudReply() && history.length()>0);
        if(prompt!=null){
            String last=chat.lastOfflineAnswer();
            if(last!=null && !newTopic && (prompt==NotaClarification.SHORTEN || prompt==NotaClarification.SUMMARIZE)){
                String body=last.replaceFirst("^(?:Short excerpt|Light edit|Your text is already brief):\\s*", "");
                offlineReply(NotaOfflineTasks.excerpt(body,prompt==NotaClarification.SHORTEN));return;
            }
            String previous=chat.lastToggle();
            SettingsModel.Spec spec=previous==null?null:model.specs.get(previous);
            if(!newTopic && (prompt==NotaClarification.ENABLE || prompt==NotaClarification.DISABLE)
                    && words.matches(".*\\b(?:it|this|that)\\b.*") && spec!=null && spec.toggle && !previous.equals("cloud_ai")){
                setChatSetting(previous,prompt==NotaClarification.ENABLE?1:0);
                preview.refresh();
            }else clarify(prompt);
            return;
        }
        if(pending==NotaClarification.DEFAULT || NotaClarification.explicitDefault(words)){
            NotaClarification.DefaultTarget target=NotaClarification.defaultTarget(words);
            if(target!=null){chooseDefault(target);return;}
        }
        if(pending!=null && NotaClarification.stillUnclear(words)){clarify(pending);return;}
        if(pending==NotaClarification.ENABLE || pending==NotaClarification.DISABLE){
            String id=toggleId(words);
            if(id!=null){
                if(id.equals("cloud_ai")){reply("Use the Cloud questions switch below to choose whether Nota can go online.");return;}
                setChatSetting(id,pending==NotaClarification.ENABLE?1:0);preview.refresh();return;
            }
        }
        if(words.matches("(?s)^(?:don['’]?t|do not|never|please don['’]?t) (?:set|change|switch|make|turn|enable|disable|hide|show|delete|remove|open|shrink|enlarge|increase|decrease|reduce|bump|nudge)\\b.*")){
            reply("Understood. I kept your settings unchanged.");return;
        }
        if(words.matches("(?s)^(?:turn|set|enable|disable|switch|change|hide|show|delete|remove|open) .+ (?:and|then|or) (?:turn|set|enable|disable|switch|change|hide|show|delete|remove|open) .+")){
            reply("Please give me one action at a time so I can confirm each change.");return;
        }
        NotaLauncherAction action=NotaLauncherAction.resolve(words,pending);
        if(action!=null){runLauncherAction(action);return;}
        if((pending==NotaClarification.OPEN || pending==NotaClarification.DEFAULT)
                && !words.isEmpty() && !catalog.filter(words,false).isEmpty()){
            if(pending==NotaClarification.DEFAULT)chooseDefault(NotaClarification.DefaultTarget.OTHER_APP);
            else{
                reply("Looking for "+text+".");
                host.openApp(words);
            }
            return;
        }
        if(words.startsWith("open ") || words.startsWith("launch ")){
            String name=words.substring(words.indexOf(' ')+1).replaceFirst("^(?:an? |the )?app (?:called|named) ","");
            for(AppCatalog.Entry entry:catalog.entries){
                if(entry.component!=null && entry.label.equalsIgnoreCase(name)){
                    reply("Looking for "+entry.label+".");host.openApp(name);return;
                }
            }
        }
        String local=NotaOfflineHelp.answer(text,model,getContext());
        if(local!=null){offlineReply(local);return;}
        String excerpt=NotaOfflineTasks.excerpt(text);
        if(excerpt!=null){offlineReply(excerpt);return;}
        SettingsCommands.Command command=explicitCommand(text);if(command==null)command=SettingsCommands.parse(text);
        if(command!=null){if("cloud_ai".equals(command.id)){reply("Use the Cloud questions switch below to choose whether Nota can go online.");return;}if(command.id!=null&&command.id.startsWith("gesture_")&&command.value!=null&&(command.value==16||command.value==17)){reply("Choose the app or shortcut for that gesture.");gestureTargets(model.specs.get(command.id),command.value==17);return;}if(command.page!=null){reply("Opening the requested launcher settings.");showPage(command.page);return;}if(command.id.equals("undo"))reply(model.undo());else if(command.id.equals("add_desktop")||command.id.equals("remove_desktop"))reply(host.desktop(command.id.equals("add_desktop")));else{int value=command.value;if(value==Integer.MIN_VALUE+1)value=Math.min(model.specs.get(command.id).max,model.value(command.id)+10);if(value==Integer.MIN_VALUE+2)value=Math.max(model.specs.get(command.id).min,model.value(command.id)-10);setChatSetting(command.id,value);}preview.refresh();return;}
        if(words.startsWith("open ") || words.startsWith("launch ")){
            String name=words.substring(words.indexOf(' ')+1).trim().replaceFirst("^(?:an? |the )?app (?:called|named) ","");
            List<AppCatalog.Entry> matches=catalog.filter(name,false);
            if(matches.isEmpty()){reply("I couldn’t find an installed app named “"+name+"”. Check its name in the app drawer.");return;}
            reply(matches.size()==1?"Opening "+matches.get(0).label+".":"Choose the app from the matching results.");
            host.openApp(name);return;
        }
        NotaClarification unresolved=NotaGuidance.unresolved(description);
        if(unresolved!=null){clarify(unresolved);return;}
        if(model.value("cloud_ai")==0){
            NotaStarter starter=NotaStarter.find(text);
            if(starter!=null){chat.finish(starter.builtIn(model),false);syncChat();return;}
            if(NotaHeadlines.match(text)!=null){offlineHeadlines(text);return;}
            String remembered=chat.recalledName(text);
            if(remembered!=null){offlineReply(remembered);return;}
            reply(NotaOfflineHelp.offlineLimit(text));return;
        }
        String weatherCity=CurrentWeather.cityInQuestion(text);
        if(weatherCity!=null) {
            weather=new NotaWeather((android.app.Activity)getContext(),model.store.preferences,chat,cloud,answer->{
                weather.close(); weather=null;
                chat.finish(answer,false); syncChat();
            });
            weather.start(weatherCity);
            return;
        }
        askCloud(text,history,searchAlways);
    }
    private void askCloud(String text,org.json.JSONArray history,boolean searchAlways){
        NotaStarter starter=NotaStarter.find(text);
        String context=starter==NotaStarter.DESKTOP
                ?"Reduced motion: "+model.specs.get("reduced_motion").value()+"\nTilt parallax: "+model.specs.get("tilt").value()+"\nMotion intensity: "+model.specs.get("motion").value()
                :model.context();
        chat.progress("Thinking about your question");
        cloud.ask(text,context,history,searchAlways,stage->{if(chat!=null)chat.progress(stage);},result->{
            if(chat==null)return;
            if(NotaCloudAccess.teen(model.store.preferences)){
                chat.finish(result,false);
                syncChat();
                return;
            }
            LiveAnswer answer=starter==null?result:starter.complete(result,model);
            if(answer.searchFallback){
                String remembered=chat.recalledName(text);
                if(remembered!=null){offlineReply(remembered);return;}
            }
            chat.finish(answer,answer==result && !result.searchFallback);
            syncChat();
        });
    }
    private void showChatMenu(){
        SceneMenu menu=new SceneMenu(getContext(),"Nth Nota AI",null);
        menu.action("New conversation",()->{chat.newChat();syncChat();});
        menu.action("Recent conversations",chat::recent);
        menu.action("Command examples",this::showExamples);
        menu.action("Undo last setting change",()->{pause();chat.begin("Undo last setting change");reply(model.undo());preview.refresh();});
        menu.action("Cloud questions settings",()->showPage("search"));
        menu.action("Delete this conversation",chat::delete);
        menu.show();
    }
    private void openSource(String url){if(!LiveAnswer.safeLink(url))return;try{getContext().startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(url)));}catch(android.content.ActivityNotFoundException|SecurityException unavailable){android.widget.Toast.makeText(getContext(),"A browser is unavailable.",android.widget.Toast.LENGTH_SHORT).show();}}
    void restored(){showPage("backup");}
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){super.onSizeChanged(w,h,oldw,oldh);int desired=Ui.dp(getContext(),getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE?96:172);LayoutParams p=(LayoutParams)preview.getLayoutParams();if(p.height!=desired){p.height=desired;preview.setLayoutParams(p);}}
    private SettingsCommands.Command explicitCommand(String input){String value=input.toLowerCase(Locale.ROOT).trim().replaceAll("[.!?]+$","");for(String[] page:PAGES)if(value.equals("open "+page[1].toLowerCase(Locale.ROOT)+" settings"))return new SettingsCommands.Command(null,null,page[0]);for(SettingsModel.Spec spec:model.specs.values()){String prefix="set "+spec.title.toLowerCase(Locale.ROOT)+" to ";if(!value.startsWith(prefix))continue;String target=value.substring(prefix.length());if(spec.toggle&&(target.equals("on")||target.equals("off")))return new SettingsCommands.Command(spec.id,target.equals("on")?1:0,null);if(spec.options!=null){for(int i=0;i<spec.options.length;i++)if(target.equals(spec.options[i].toLowerCase(Locale.ROOT)))return new SettingsCommands.Command(spec.id,i,null);return null;}try{return new SettingsCommands.Command(spec.id,Integer.parseInt(target),null);}catch(NumberFormatException e){return null;}}return null;}
    private void showExamples(){
        SceneMenu menu=new SceneMenu(getContext(),"Command examples",null);
        menu.action("Launcher settings",()->showPage("root"));
        exampleGroup(menu,"Home screen",list->exampleRows(menu,list,
            "Help with my home screen","What size are my drawer icons right now?","Only one notch bigger.","Undo that.",
            "open Home screen settings","add desktop","remove this desktop","open Calculator"));
        exampleGroup(menu,"Android and device",list->exampleRows(menu,list,
            "Help with my Android","My notifications stopped","Open display settings","How much room is left on this phone?","Which app is using the most space?",
            "Open storage settings","What’s my battery percentage?","Am I plugged in and charging?",
            "Is Battery Saver turned on right now?","What Android version am I on?","What model is this phone?",
            "How do I take a scrolling screenshot?","How do I change my default browser on Android?"));
        exampleGroup(menu,"Writing and planning",list->exampleRows(menu,list,
            "What causes a rainbow?","Help me write a warm thank-you message.","Help me plan a relaxed, productive day.",
            "Explain that in a simpler way."));
        exampleGroup(menu,"Web and weather",list->exampleRows(menu,list,
            "What are the latest technology headlines?","What is the latest Android version available today?",
            "What's the weather in Buffalo?"));
        exampleGroup(menu,"Launcher setting commands",list->{
            for(String[] page:PAGES)if(!page[0].equals("nota"))exampleRows(menu,list,"open "+page[1]+" settings");
            for(SettingsModel.Spec spec:model.specs.values()){
                list.addView(Ui.text(getContext(),spec.title,15,Ui.accent(getContext())));
                if(spec.id.startsWith("gesture_"))exampleRows(menu,list,"open gesture settings");
                else if(spec.toggle)exampleRows(menu,list,"set "+spec.title+" to on","set "+spec.title+" to off");
                else if(spec.options!=null)for(String option:spec.options)exampleRows(menu,list,"set "+spec.title+" to "+option);
                else exampleRows(menu,list,"set "+spec.title+" to "+spec.min,"set "+spec.title+" to "+spec.max);
            }
        });
        menu.show();
    }
    private void exampleGroup(SceneMenu menu,String title,java.util.function.Consumer<LinearLayout> populate){
        Context c=getContext();
        LinearLayout group=Ui.column(c);
        group.setPaddingRelative(Ui.dp(c,12),0,0,0);
        group.setVisibility(GONE);
        Button toggle=Ui.quiet(c,title,null);
        toggle.setContentDescription(title);toggle.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        setGroupArrow(toggle,false);
        toggle.setOnClickListener(v->{
            boolean expand=group.getVisibility()!=VISIBLE;
            if(expand && group.getChildCount()==0)populate.accept(group);
            group.setVisibility(expand?VISIBLE:GONE);setGroupArrow(toggle,expand);
            if(android.os.Build.VERSION.SDK_INT>=30)toggle.setStateDescription(expand?"Expanded":"Collapsed");
        });
        menu.rows.addView(toggle,new LayoutParams(-1,-2));menu.rows.addView(group,new LayoutParams(-1,-2));
    }
    private void setGroupArrow(Button button,boolean expanded){
        GlyphDrawable arrow=new GlyphDrawable(expanded?"down":"right",Ui.accent(getContext()));
        int size=Ui.dp(getContext(),20);arrow.setBounds(0,0,size,size);
        button.setCompoundDrawablesRelative(null,null,arrow,null);
    }
    private void exampleRows(SceneMenu menu,LinearLayout group,String... examples){
        for(String example:examples){
            Button button=Ui.quiet(getContext(),example,()->{menu.dialog.dismiss();if(chat!=null)chat.draft(example);});
            button.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            group.addView(button,new LayoutParams(-1,-2));
        }
    }
    private void gestureTargets(SettingsModel.Spec spec,boolean shortcuts){navigation.setVisibility(VISIBLE);scroll.setVisibility(VISIBLE);preview.setVisibility(VISIBLE);host.area(spec.page);parent=spec.page;current="choice:"+spec.id;search.setVisibility(VISIBLE);preview.page("gestures");clear();title.setText(spec.title+" · "+(shortcuts?"Shortcuts":"Apps"));if(shortcuts){java.util.List<LauncherStore.Item> items=new ArrayList<>();for(java.util.List<LauncherStore.Item> page:model.store.pages)for(LauncherStore.Item item:page){items.add(item);if(item.folder())items.addAll(item.children);}if(items.isEmpty())paragraph("Add a shortcut to a desktop first.");for(LauncherStore.Item item:items)row(item.label,item.folder()?"Open saved folder":"Open saved shortcut",()->{model.store.preferences.edit().putString(spec.id+"_target",item.id).apply();model.set(spec.id,17);choice(spec);});}else for(AppCatalog.Entry app:catalog.entries)row(app.label,"Launch app",()->{model.store.preferences.edit().putString(spec.id+"_target",app.key).apply();model.set(spec.id,16);choice(spec);});row("Launcher actions","Choose a built-in action",()->choice(spec));}
}
