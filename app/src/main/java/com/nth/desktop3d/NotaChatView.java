package com.nth.desktop3d;

import android.content.*;
import android.graphics.Typeface;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import android.text.*;
import org.json.JSONArray;

/** Native Nth Nota AI studio: a quiet reading surface with a fixed, keyboard-aware composer. */
@android.annotation.SuppressLint("ViewConstructor")
final class NotaChatView extends LinearLayout {
    interface Host { void send(String text); void stop(); void changedCloud(boolean enabled); void menu(); void close(); }
    final EditText question; final Button send; TextView answer; LinearLayout suggestions;
    private final Host host; private final SharedPreferences draft,storage; private final NotaConversation conversations;
    private final ScrollView scroll; private final LinearLayout transcript; private final TextView status,chatTitle; private final Switch cloud;
    private final Button web,jump; private final LinearLayout composer,breadcrumb;
    private enum Anchor { TOP, LATEST_REPLY, BOTTOM }
    private Anchor anchorAfterLayout;
    private String pending; private boolean busy,search,syncingCloud;
    NotaChatView(Context c,SharedPreferences draft,Host host){
        super(c);this.host=host;this.draft=draft;storage=c.getSharedPreferences("nota_conversations",Context.MODE_PRIVATE);conversations=new NotaConversation(storage.getString("document",""));setOrientation(VERTICAL);search=draft.getBoolean("nota_web_always",false);setTag("nota-ai-studio");
        LinearLayout header=Ui.row(c);header.setPadding(0,0,0,Ui.dp(c,10));NotaDesign.Mark mark=new NotaDesign.Mark(c);header.addView(mark,new LayoutParams(Ui.dp(c,32),Ui.dp(c,32)));
        LinearLayout brand=Ui.column(c);brand.setPadding(Ui.dp(c,10),0,0,0);TextView name=label("Nth Nota AI",17,NotaDesign.TEXT);name.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));brand.addView(name);TextView sub=label("A little space to think.",11,NotaDesign.MUTED);sub.setPadding(0,Ui.dp(c,3),0,0);brand.addView(sub);header.addView(brand,new LayoutParams(0,-2,1));
        header.addView(icon("compose","New conversation",this::newChat),new LayoutParams(Ui.dp(c,44),Ui.dp(c,44)));header.addView(icon("more","Conversation menu",host::menu),new LayoutParams(Ui.dp(c,44),Ui.dp(c,44)));header.addView(icon("close","Close Nth Nota AI",host::close),new LayoutParams(Ui.dp(c,44),Ui.dp(c,44)));addView(header,new LayoutParams(-1,-2));
        breadcrumb=Ui.row(c);chatTitle=label("",12,NotaDesign.MUTED);chatTitle.setSingleLine(true);chatTitle.setEllipsize(TextUtils.TruncateAt.END);breadcrumb.addView(chatTitle,new LayoutParams(0,-2,1));Button history=NotaDesign.action(c,"Recent chats",this::recent);history.setTag("nota-history");breadcrumb.addView(history,new LayoutParams(-2,Ui.dp(c,44)));addView(breadcrumb,new LayoutParams(-1,-2));
        View rule=new View(c);rule.setBackgroundColor(NotaDesign.LINE);addView(rule,new LayoutParams(-1,Ui.dp(c,1)));
        FrameLayout viewport=new FrameLayout(c);scroll=new ScrollView(c);scroll.setFillViewport(true);scroll.setClipToPadding(false);scroll.setVerticalScrollBarEnabled(false);scroll.setTag("nota-transcript");transcript=Ui.column(c);transcript.setPadding(Ui.dp(c,2),Ui.dp(c,20),Ui.dp(c,2),Ui.dp(c,24));scroll.addView(transcript,new ScrollView.LayoutParams(-1,-2));viewport.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
        jump=NotaDesign.action(c,"↓  Latest",this::bottom);jump.setTag("nota-latest");jump.setContentDescription("Jump to latest message");jump.setBackground(Ui.touch(c,NotaDesign.surface(c,NotaDesign.SURFACE,22),22));jump.setElevation(Ui.dp(c,5));FrameLayout.LayoutParams jp=new FrameLayout.LayoutParams(-2,Ui.dp(c,44),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);jp.bottomMargin=Ui.dp(c,8);viewport.addView(jump,jp);jump.setVisibility(GONE);scroll.setOnScrollChangeListener((View.OnScrollChangeListener)(v,x,y,oldX,oldY)->updateJump());addView(viewport,new LayoutParams(-1,0,1));
        composer=Ui.column(c);composer.setTag("nota-composer");composer.setPadding(Ui.dp(c,12),Ui.dp(c,8),Ui.dp(c,8),Ui.dp(c,6));composer.setBackground(NotaDesign.surface(c,NotaDesign.SURFACE,24));
        LinearLayout input=Ui.row(c);input.setGravity(Gravity.BOTTOM);question=new EditText(c);question.setTextSize(16);question.setTextColor(NotaDesign.TEXT);question.setHintTextColor(NotaDesign.MUTED);question.setHint("Message Nth Nota AI");question.setContentDescription("Message Nth Nota AI");question.setBackgroundColor(android.graphics.Color.TRANSPARENT);question.setPadding(Ui.dp(c,4),Ui.dp(c,10),Ui.dp(c,10),Ui.dp(c,12));question.setMinLines(1);question.setMaxLines(4);question.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES|InputType.TYPE_TEXT_FLAG_MULTI_LINE);question.setImeOptions(EditorInfo.IME_ACTION_SEND);question.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2000)});input.addView(question,new LayoutParams(0,-2,1));send=NotaDesign.action(c,"↑",()->{if(busy)host.stop();else host.send(question.getText().toString());});send.setTextSize(24);send.setTextColor(NotaDesign.CANVAS);send.setPadding(0,0,0,0);send.setTag("nota-send");input.addView(send,new LayoutParams(Ui.dp(c,44),Ui.dp(c,44)));composer.addView(input,new LayoutParams(-1,-2));
        LinearLayout modes=Ui.row(c);cloud=new Switch(c);cloud.setText("Cloud questions");cloud.setContentDescription("Cloud questions for Nth Nota AI");cloud.setTextColor(NotaDesign.MUTED);cloud.setTextSize(12);cloud.setMinHeight(Ui.dp(c,44));cloud.setThumbTintList(android.content.res.ColorStateList.valueOf(NotaDesign.ACCENT));cloud.setChecked(draft.getBoolean("cloud_ai",false));modes.addView(cloud,new LayoutParams(0,-2,1));web=NotaDesign.action(c,search?"Web · Always":"Web · Auto",()->{search=!search;draft.edit().putBoolean("nota_web_always",search).apply();updateWeb();});web.setTag("nota-search-mode");modes.addView(web,new LayoutParams(-2,Ui.dp(c,44)));composer.addView(modes);addView(composer,new LayoutParams(-1,-2));
        cloud.setOnCheckedChangeListener((button,enabled)->{if(syncingCloud)return;if(enabled&&!draft.getBoolean("nota_chat_consent",false)){cloud.setChecked(false);android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(c).setTitle("Allow Nth Nota AI cloud questions?").setMessage("Your message and recent cloud conversation turns are sent to Nth Nota AI's service. Search providers may receive relevant search terms, and page readers may receive links you ask the AI to read. Launcher questions can include current setting values. WeatherAPI.com receives your chosen city or permitted approximate coordinates through our Cloudflare service. Weather lookups stay out of AI chat context. Notes, cards and your app list are not attached. Conversations are saved locally and included when you export a full desktop backup. You can switch cloud questions off at any time.").setNegativeButton("Keep off",null).setPositiveButton("Enable cloud",(d,w)->{draft.edit().putBoolean("nota_chat_consent",true).apply();cloud.setChecked(true);}).create();Ui.themeDialog(dialog);return;}host.changedCloud(enabled);status();});
        status=label("",10,NotaDesign.MUTED);status.setGravity(Gravity.CENTER);status.setPadding(0,Ui.dp(c,8),0,0);status.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);addView(status,new LayoutParams(-1,-2));
        question.setText(draft.getString("nota_draft",""));question.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int count,int after){}public void afterTextChanged(Editable e){draft.edit().putString("nota_draft",e.toString()).apply();updateSend();}public void onTextChanged(CharSequence s,int st,int before,int count){}});question.setOnEditorActionListener((v,action,event)->{if(action==EditorInfo.IME_ACTION_SEND&&!busy){host.send(question.getText().toString());return true;}return false;});renderSavedChat();status();updateWeb();
    }
    private Button icon(String glyph,String description,Runnable run){Button b=Ui.icon(getContext(),glyph,description,run);b.setTag("nota-"+glyph);return b;}
    private void persist(){storage.edit().putString("document",conversations.save()).apply();}
    JSONArray context(){return conversations.current().context();}
    NotaClarification clarification(){return conversations.current().clarification;}
    String recalledName(String question){return conversations.current().recalledName(question);}
    NotaTurnFocus focus(){return conversations.current().focus;}
    String lastToggle(){return conversations.current().lastToggle;}
    void pendingLabelSize(int target){conversations.current().pendingLabelSize=target;}
    Integer pendingLabelSize(){return conversations.current().pendingLabelSize;}
    NotaScopedSetting unscopedIconRequest(){
        java.util.List<NotaConversation.Turn> turns=conversations.current().turns;
        for(int i=turns.size()-1;i>=0;i--){
            NotaScopedSetting request=NotaScopedSetting.parse(NotaClarification.words(turns.get(i).question));
            if(request==null)continue;
            if(request.area==null && request.setting.equals("icons"))return request;
        }
        return null;
    }
    String lastQuestion() {
        java.util.List<NotaConversation.Turn> turns=conversations.current().turns;
        return turns.isEmpty()?"":turns.get(turns.size()-1).question;
    }
    String lastOfflineAnswer() {
        java.util.List<NotaConversation.Turn> turns=conversations.current().turns;
        if(turns.isEmpty())return null;
        LiveAnswer reply=turns.get(turns.size()-1).answer;
        return "Offline answer".equals(reply.kind)||"Built-in answer".equals(reply.kind)?reply.text:null;
    }
    boolean followsCloudReply(){
        java.util.List<NotaConversation.Turn> turns=conversations.current().turns;
        return !turns.isEmpty() && turns.get(turns.size()-1).cloud;
    }
    boolean alwaysSearch(){return search;}
    boolean busy(){return busy;}
    private void status(){status.setText(busy?"Working on your reply · Stop at any time":cloud.isChecked()?"Cloud on · Check important details against sources":"Cloud off · Offline help and launcher commands available");updateWeb();}
    private void updateWeb(){web.setText(search?"Web · Always":"Web · Auto");web.setContentDescription(search?"Web search always; tap for automatic":"Web search automatic; tap for always");web.setTextColor(search?NotaDesign.ACCENT:NotaDesign.MUTED);}
    private void updateSend(){boolean ready=busy||!question.getText().toString().trim().isEmpty();send.setEnabled(ready);send.setAlpha(ready?1:.45f);send.setText(busy?"■":"↑");send.setTextSize(busy?17:24);send.setContentDescription(busy?"Stop reply":"Send to Nth Nota AI");send.setBackground(Ui.touch(getContext(),NotaDesign.surface(getContext(),NotaDesign.ACCENT,16),16));}
    void syncCloud(){syncingCloud=true;cloud.setChecked(draft.getBoolean("cloud_ai",false));syncingCloud=false;status();}
    void draft(String text){question.setText(text);question.setSelection(question.length());question.requestFocus();}
    void begin(String text){pending=text;busy=true;question.setText("");render(Anchor.BOTTOM);status();}
    void progress(String text){
        if(!busy || answer==null)return;
        if(nearBottom()){
            anchorAfterLayout=Anchor.BOTTOM;
            requestLayout();
        }
        answer.setText(text);
    }
    void finish(LiveAnswer reply,boolean context){finish(reply,context,null);}
    void finish(LiveAnswer reply,boolean context,NotaClarification clarification){finish(reply,context,clarification,null);}
    void finish(LiveAnswer reply,boolean context,NotaClarification clarification,String lastToggle){
        finish(reply,context,clarification,lastToggle,null);
    }
    void finish(LiveAnswer reply,boolean context,NotaClarification clarification,String lastToggle,NotaTurnFocus focus){if(pending==null)return;conversations.append(pending,reply,context,clarification);
        if (CurrentWeather.reading(reply)) expireReading();
        conversations.current().lastToggle=lastToggle;conversations.current().focus=focus;pending=null;busy=false;persist();render(Anchor.BOTTOM);status();}
    void stop(){if(pending!=null)finish(LiveAnswer.plain("Reply stopped. You can send another message whenever you’re ready.","Stopped"),false);}
    private void expireReading() {
        NotaConversation.Chat chat = conversations.current();
        NotaConversation.Turn turn = chat.turns.get(chat.turns.size()-1);
        java.lang.ref.WeakReference<NotaChatView> owner = new java.lang.ref.WeakReference<>(this);
        java.lang.ref.WeakReference<NotaConversation.Chat> history = new java.lang.ref.WeakReference<>(chat);
        java.lang.ref.WeakReference<NotaConversation.Turn> reading = new java.lang.ref.WeakReference<>(turn);
        postDelayed(() -> {
            NotaChatView view = owner.get();
            NotaConversation.Chat conversation = history.get();
            NotaConversation.Turn original = reading.get();
            if (conversation == null || original == null || view == null) return;
            int index = conversation.turns.indexOf(original);
            if (index < 0) return;
            conversation.turns.set(index, new NotaConversation.Turn(original.question,
                    LiveAnswer.plain(CurrentWeather.EXPIRED, "Weather"), false));
            if (view.conversations.current() == conversation && !view.busy) view.render(null);
        }, CurrentWeather.remainingMillis(turn.answer));
    }
    void newChat(){host.stop();conversations.newChat();persist();question.setText("");render(Anchor.TOP);status();}
    void recent(){
        SceneMenu menu=new SceneMenu(getContext(),"Recent conversations",null);
        historyRows(menu);
        menu.show();
    }
    private void historyRows(SceneMenu menu){
        menu.rows.removeAllViews();
        Context c=getContext();
        if(conversations.chats.size()==1 && conversations.current().turns.isEmpty()){
            TextView empty=Ui.text(c,"No saved conversations yet.",14,Ui.MUTED);
            Ui.pad(empty,12);menu.rows.addView(empty);return;
        }
        for(NotaConversation.Chat saved:conversations.chats){
            boolean selected=saved==conversations.current();
            String title=saved.title();
            String detail=saved.turns.isEmpty()?"No messages yet":saved.turns.size()+" exchanges · "+
                java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(new java.util.Date(saved.updated));
            LinearLayout row=Ui.row(c);
            Button open=Ui.quiet(c,(selected?"●  ":"")+title+"\n"+detail,()->{
                if(saved!=conversations.current()){
                    host.stop();conversations.select(saved.id);persist();question.setText("");renderSavedChat();status();
                }
                menu.dialog.dismiss();
            });
            open.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            row.addView(open,new LayoutParams(0,-2,1));
            Button trash=Ui.icon(c,"trash","Delete conversation: "+title,()->confirmDelete(saved,menu));
            trash.setTag("nota-delete:"+saved.id);
            int size=Ui.dp(c,48);
            row.addView(trash,new LayoutParams(size,size));
            menu.rows.addView(row,new LayoutParams(-1,-2));
        }
    }
    void delete(){confirmDelete(conversations.current(),null);}
    private void confirmDelete(NotaConversation.Chat saved,SceneMenu history){
        Ui.themeDialog(new android.app.AlertDialog.Builder(getContext()).setTitle("Delete this conversation?")
            .setMessage("Remove “"+saved.title()+"” and its messages from this device?")
            .setNegativeButton("Cancel",null).setPositiveButton("Delete",(dialog,which)->{
                boolean selected=saved==conversations.current();
                if(selected)host.stop();
                conversations.delete(saved.id);persist();
                if(selected){question.setText("");renderSavedChat();status();}
                if(history!=null && history.dialog.isShowing()){
                    if(selected)history.dialog.dismiss();
                    else historyRows(history);
                }
            }).create());
    }
    private TextView label(String text,int size,int color){return NotaReplyView.text(getContext(),text,size,color);}
    private void renderSavedChat(){
        render(conversations.current().turns.isEmpty()?Anchor.TOP:Anchor.LATEST_REPLY);
    }
    private void render(Anchor anchor){
        anchorAfterLayout=anchor;
        answer=null;suggestions=null;transcript.removeAllViews();chatTitle.setText(conversations.current().title());
        if(conversations.current().turns.isEmpty()&&pending==null)welcome();
        for(NotaConversation.Turn t:conversations.current().turns){user(t.question);assistant(t.answer,t.question,false);}
        if(pending==null && suggestions!=null && clarification()!=null){
            for(String choice:clarification().choices) addChoice(choice);
            addChoice("Never mind");
        }
        if(pending!=null){user(pending);assistant(LiveAnswer.plain("Thinking about your question", "Nth Nota AI"),pending,true);}
        updateSend();
    }
    private void addChoice(String label){
        Button choice=NotaDesign.action(getContext(),label,()->host.send(label));
        suggestions.addView(choice,new LayoutParams(-1,-2));
    }
    private void welcome(){
        Context c=getContext();LinearLayout welcome=Ui.column(c);welcome.setGravity(Gravity.CENTER);welcome.setPadding(Ui.dp(c,4),Ui.dp(c,14),Ui.dp(c,4),Ui.dp(c,14));welcome.addView(new NotaDesign.Mark(c),new LayoutParams(Ui.dp(c,62),Ui.dp(c,62)));
        LinearLayout intro=Ui.column(c);
        intro.setGravity(Gravity.CENTER);
        intro.setPadding(Ui.dp(c,16),Ui.dp(c,8),Ui.dp(c,16),Ui.dp(c,8));
        intro.setBackground(NotaDesign.surface(c,0xAA181B24,18));
        LayoutParams introParams=new LayoutParams(-2,-2);
        introParams.setMargins(0,Ui.dp(c,12),0,Ui.dp(c,16));
        welcome.addView(intro,introParams);
        TextView heading=label("Where shall we begin?",29,NotaDesign.TEXT);heading.setGravity(Gravity.CENTER);heading.setTypeface(Typeface.create("serif",Typeface.NORMAL));intro.addView(heading,new LayoutParams(-2,-2));TextView detail=label("Describe what you see, even if you don’t know its name.",13,NotaDesign.MUTED);detail.setGravity(Gravity.CENTER);detail.setPadding(0,Ui.dp(c,6),0,0);intro.addView(detail);
        LinearLayout pair=null;
        for(NotaStarter starter:NotaStarter.values()){
            if(starter.ordinal()%2==0){pair=Ui.row(c);welcome.addView(pair,new LayoutParams(-1,-2));}
            addWelcomeCard(pair,starter.title,starter.detail,"nota-prompt:"+starter.ordinal(),()->draft(starter.question),true);
        }
        LinearLayout help=Ui.row(c);
        welcome.addView(help,new LayoutParams(-1,-2));
        addWelcomeCard(help,"Help with my home screen","Find apps, widgets and settings","nota-home-help",()->host.send("Help with my home screen"),false);
        addWelcomeCard(help,"Help with my Android","Check storage, battery and more","nota-android-help",()->host.send("Help with my Android"),false);
        transcript.addView(welcome,new LayoutParams(-1,-2));
    }
    private void addWelcomeCard(LinearLayout pair,String title,String detail,String tag,Runnable action,boolean editable){
        Context c=getContext();
        String heading=title+"  ↗";
        SpannableString card=new SpannableString(heading+"\n"+detail);
        int start=heading.length()+1;
        card.setSpan(new android.text.style.ForegroundColorSpan(NotaDesign.MUTED),start,card.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        card.setSpan(new android.text.style.RelativeSizeSpan(.92f),start,card.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        card.setSpan(new android.text.style.TypefaceSpan("sans-serif"),start,card.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        Button b=NotaDesign.action(c,title,action);
        b.setText(card);b.setTag(tag);b.setContentDescription(editable?heading:title);
        b.setMinHeight(Ui.dp(c,80));b.setMinimumHeight(Ui.dp(c,80));b.setTextColor(NotaDesign.TEXT);b.setTextSize(13);
        b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        b.setBackground(Ui.touch(c,NotaDesign.surface(c,0xDF20242F,16),16));
        b.setPadding(Ui.dp(c,12),Ui.dp(c,13),Ui.dp(c,10),Ui.dp(c,13));
        LayoutParams params=new LayoutParams(0,LayoutParams.MATCH_PARENT,1);
        params.setMarginEnd(pair.getChildCount()==0?Ui.dp(c,8):0);
        params.bottomMargin=Ui.dp(c,8);
        pair.addView(b,params);
    }
    private void user(String text){Context c=getContext();TextView user=label(text,16,NotaDesign.TEXT);user.setTextIsSelectable(true);user.setLineSpacing(Ui.dp(c,3),1.03f);user.setPadding(Ui.dp(c,16),Ui.dp(c,13),Ui.dp(c,16),Ui.dp(c,13));user.setBackground(NotaDesign.surface(c,0xE1303443,20));LayoutParams p=new LayoutParams(-2,-2);p.gravity=Gravity.END;p.leftMargin=Ui.dp(c,32);p.topMargin=Ui.dp(c,6);p.bottomMargin=Ui.dp(c,24);transcript.addView(user,p);}
    private void assistant(LiveAnswer reply,String query,boolean pendingReply){
        Context c=getContext();LinearLayout block=Ui.column(c);
        int inset=Ui.dp(c,12);
        block.setPadding(inset,inset,inset,inset);
        block.setBackground(NotaDesign.surface(c,0xC4181B24,20));
        LinearLayout heading=Ui.row(c);heading.addView(new NotaDesign.Mark(c),new LayoutParams(Ui.dp(c,23),Ui.dp(c,23)));TextView name=label("Nth Nota AI",12,NotaDesign.ACCENT);name.setPadding(Ui.dp(c,8),0,0,0);name.setTypeface(null,Typeface.BOLD);heading.addView(name,new LayoutParams(0,-2,1));
        if(!pendingReply && !CurrentWeather.reading(reply)){
            Button report=NotaDesign.action(c,"Report",()->NotaReportDialog.show(c,reply.text,new LiveQuestionHttp(()->true)));
            report.setContentDescription("Report this Nth Nota AI reply");
            heading.addView(report,new LayoutParams(-2,Ui.dp(c,44)));
        }
        LayoutParams hp=new LayoutParams(-1,Ui.dp(c,pendingReply?32:44));hp.bottomMargin=Ui.dp(c,8);block.addView(heading,hp);
        if(pendingReply){answer=label(reply.text,16,NotaDesign.MUTED);answer.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);answer.setTag("nota-answer");block.addView(answer,new LayoutParams(-1,-2));}
        else{NotaReplyView prose=new NotaReplyView(c,reply.text);answer=prose.primary;answer.setTag("nota-answer");block.addView(prose,new LayoutParams(-1,-2));}
        suggestions=Ui.column(c);block.addView(suggestions);if(!reply.sources.isEmpty()){TextView sources=label("SOURCES  ·  "+reply.sources.size(),10,NotaDesign.MUTED);sources.setLetterSpacing(.12f);sources.setPadding(0,Ui.dp(c,10),0,Ui.dp(c,8));suggestions.addView(sources);int i=0;for(LiveAnswer.Source source:reply.sources){String domain=android.net.Uri.parse(source.url).getHost();Button link=NotaDesign.action(c,(++i)+"  "+source.title+"  ↗\n"+(domain==null?"Public source":domain.replaceFirst("^www\\.","")),()->open(source.url));link.setTextColor(NotaDesign.TEXT);link.setTextSize(12);link.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);link.setBackground(Ui.touch(c,NotaDesign.surface(c,0xFF20242E,12),12));link.setTag("nota-source:"+i);link.setContentDescription("Open source: "+source.title);LayoutParams lp=new LayoutParams(-1,-2);lp.bottomMargin=Ui.dp(c,6);suggestions.addView(link,lp);}}
        if(reply.searchFallback){Button fallback=NotaDesign.action(c,"Search the web  ↗",()->open("https://www.google.com/search?q="+android.net.Uri.encode(query)));fallback.setTag("nota-web-search");suggestions.addView(fallback,new LayoutParams(-1,-2));}
        if(!pendingReply){LinearLayout actions=Ui.row(c);Button copy=NotaDesign.action(c,"Copy",()->NotaReplyView.copy(c,reply.text));copy.setContentDescription("Copy Nth Nota AI reply");actions.addView(copy,new LayoutParams(-2,Ui.dp(c,44)));Button reuse=NotaDesign.action(c,"Edit question",()->draft(query));reuse.setContentDescription("Edit question without sending");actions.addView(reuse,new LayoutParams(-2,Ui.dp(c,44)));TextView meta=label(reply.kind+(reply.checkedAt>0?" · "+java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(new java.util.Date(reply.checkedAt)):""),10,NotaDesign.MUTED);meta.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);if(reply.checkedAt>0)meta.setContentDescription(reply.kind+" · "+java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(reply.checkedAt)));actions.addView(meta,new LayoutParams(0,-2,1));block.addView(actions,new LayoutParams(-1,-2));}
        LayoutParams p=new LayoutParams(-1,-2);p.bottomMargin=Ui.dp(c,24);transcript.addView(block,p);
    }
    private void open(String url){if(!LiveAnswer.safeLink(url))return;try{getContext().startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url)));}catch(ActivityNotFoundException|SecurityException missing){Toast.makeText(getContext(),"A browser is unavailable.",Toast.LENGTH_SHORT).show();}}
    private int bottomY(){return Math.max(0,transcript.getHeight()-scroll.getHeight());}
    private boolean nearBottom(){return bottomY()-scroll.getScrollY()<Ui.dp(getContext(),90);}

    @Override protected void onLayout(boolean changed,int left,int top,int right,int bottom){
        int oldHeight=scroll.getHeight();
        int oldWidth=scroll.getWidth();
        View last=transcript.getChildAt(transcript.getChildCount()-1);
        boolean latestVisible=last!=null && last.getTop()<scroll.getScrollY()+oldHeight;
        boolean atEnd=oldHeight>0 && scroll.getScrollY()==bottomY();
        super.onLayout(changed,left,top,right,bottom);
        // The transcript and the composer now have their final bounds for this frame.
        Anchor anchor=anchorAfterLayout;
        anchorAfterLayout=null;
        if(anchor==null && oldWidth>0 && oldWidth!=scroll.getWidth() && latestVisible && !busy)anchor=Anchor.LATEST_REPLY;
        if(anchor==Anchor.BOTTOM || (anchor==null && atEnd && scroll.getHeight()!=oldHeight)){
            scroll.scrollTo(0,bottomY());
        }else if(anchor==Anchor.LATEST_REPLY){
            int target=last==null?0:last.getTop();
            if(answer!=null && answer.isAttachedToWindow()){
                android.graphics.Rect textBounds=new android.graphics.Rect();
                answer.getDrawingRect(textBounds);transcript.offsetDescendantRectToMyCoords(answer,textBounds);
                target=textBounds.top;
            }
            scroll.scrollTo(0,Math.max(0,target-Ui.dp(getContext(),8)));
        }else if(anchor==Anchor.TOP){
            scroll.scrollTo(0,0);
        }
        updateJump();
    }
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){super.onSizeChanged(w,h,oldw,oldh);boolean compact=h<Ui.dp(getContext(),390);breadcrumb.setVisibility(compact?GONE:VISIBLE);status.setVisibility(compact?GONE:VISIBLE);transcript.setPadding(Ui.dp(getContext(),2),Ui.dp(getContext(),20),Ui.dp(getContext(),2),Ui.dp(getContext(),compact?8:24));}
    private void updateJump(){jump.setVisibility(!nearBottom()&&!conversations.current().turns.isEmpty()?VISIBLE:GONE);}
    private void bottom(){scroll.scrollTo(0,bottomY());updateJump();}
}
