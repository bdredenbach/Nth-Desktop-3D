package com.nth.desktop3d;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;

/** A saved draft is separate from the applied wallpaper. Applying is always explicit. */
@android.annotation.SuppressLint("ViewConstructor")
final class SceneComposer extends LinearLayout {
    interface Host {void pick(boolean object);void saveDraft(LayeredScene.Document d);void apply(LayeredScene.Document d);void discard();default void exportPack(LayeredScene.Document document){}default void importPack(){}}
    final LayeredScene.Document document;final LayerSceneView preview;
    private final FrameLayout previewFrame;
    private SceneSurface livePreview;
    private SceneCover camera;
    private byte[] defaultCover;
    private final LinearLayout stage;
    private boolean foreground=true;
    private boolean reducePreview,allowParallax=true,allowAmbient=true;
    private LauncherStore previewSettings;
    private long lastPreviewFrame;
    private android.app.AlertDialog picker;
    private final Host host;
    private final LinearLayout controls,navigation,progress;
    private final TextView heading,previewName,previewDetail;
    private final ScrollView scroll;
    private LinearLayout group;
    private int step;private String selected;private boolean applying,disposed;
    private final Runnable persist;
    SceneComposer(Context c,LayeredScene.Document d,Host host){
        super(c);setOrientation(VERTICAL);this.document=d;this.host=host;persist=()->{if(!applying&&!disposed)this.host.saveDraft(document);};
        heading=OptionStyle.label(c,"",16,Ui.TEXT);heading.setPadding(0,dp(4),0,dp(7));addView(heading);
        progress=Ui.row(c);addView(progress);
        for(int i=0;i<4;i++){
            View mark=new View(c);LayoutParams size=new LayoutParams(0,dp(3),1);
            if(i>0)size.setMarginStart(dp(5));progress.addView(mark,size);
        }
        scroll=new ScrollView(c);scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(false);
        LayoutParams scroller=new LayoutParams(-1,0,1);scroller.topMargin=dp(10);addView(scroll,scroller);
        LinearLayout body=Ui.column(c);scroll.addView(body);
        stage=Ui.row(c);stage.setBackground(OptionStyle.glass(c,0xEC213745,0xF0142232,0x71859CA8,18));Ui.pad(stage,12);body.addView(stage);
        previewFrame=new FrameLayout(c);previewFrame.setBackground(Ui.surface(0xFF172938,9,c));previewFrame.setClipToOutline(true);
        preview=new LayerSceneView(c);preview.document(d);previewFrame.addView(preview,new FrameLayout.LayoutParams(-1,-1));
        stage.addView(previewFrame,new LayoutParams(dp(110),dp(200)));
        LinearLayout caption=Ui.column(c);LayoutParams cap=new LayoutParams(0,-2,1);cap.setMarginStart(dp(15));stage.addView(caption,cap);
        caption.addView(OptionStyle.label(c,"Scene preview",12,Ui.accent(c)));
        previewName=OptionStyle.label(c,"",20,Ui.TEXT);previewName.setPadding(0,dp(5),0,dp(7));caption.addView(previewName);
        previewDetail=Ui.text(c,"",13,Ui.MUTED);previewDetail.setShadowLayer(0,0,0,0);caption.addView(previewDetail);
        controls=Ui.column(c);body.addView(controls);
        navigation=Ui.row(c);navigation.setPadding(0,dp(8),0,0);addView(navigation,new LayoutParams(-1,-2));
        if(!d.objects.isEmpty())selected=d.objects.get(d.objects.size()-1).id;render();
    }
    private int dp(int n){return Ui.dp(getContext(),n);}
    int step(){return step;}
    void step(int value){step=Math.max(0,Math.min(3,value));render();scroll.scrollTo(0,0);}
    void tilt(float x,float y){
        if(camera!=null&&camera.isShowing())camera.tilt(x,y,allowParallax&&!reducePreview);
        if(step!=2)return;
        preview.tilt(x,y);
        if(livePreview!=null){
            float gain=allowParallax&&document.motion&&!reducePreview?document.strength*document.backgroundDepth*2:0;
            livePreview.tilt(x*gain,y*gain);if(!allowAmbient)livePreview.requestRender();
        }
    }
    void foreground(boolean active){if(!active&&camera!=null)camera.dismiss();if(active!=foreground){foreground=active;syncLivePreview();}}
    void reduced(boolean reduced){motion(reduced,allowParallax,allowAmbient);}
    void motion(boolean reduced,boolean parallax){motion(reduced,parallax,true);}
    void motion(boolean reduced,boolean parallax,boolean ambient){reducePreview=reduced;allowParallax=parallax;allowAmbient=ambient;preview.moving(!reduced&&parallax);preview.lighting(!reduced&&ambient);syncLivePreview();}
    private void syncLivePreview(){
        boolean enabled=foreground&&!disposed&&step==2&&document.liveBase&&!document.base.isEmpty();
        preview.liveUnderlay(enabled);
        if(!enabled){if(livePreview!=null){livePreview.onPause();previewFrame.removeView(livePreview);livePreview=null;}return;}
        if(livePreview==null){
            livePreview=new SceneSurface(getContext());
            livePreview.setZOrderMediaOverlay(true);
            previewFrame.addView(livePreview,0,new FrameLayout.LayoutParams(-1,-1));
        }
        if(previewSettings==null)previewSettings=new LauncherStore(getContext());
        previewSettings.ambient=allowAmbient;
        livePreview.configure(previewSettings,reducePreview,SceneLibrary.get(document.base).mode);
        livePreview.configureCrystal(new CrystalPreferences(getContext()));livePreview.requestRender();
    }
    void previewFrame(long time){
        if(camera!=null)camera.frame(time,allowAmbient&&!reducePreview);
        if(livePreview!=null&&allowAmbient&&!reducePreview&&livePreview.isShown()&&time-lastPreviewFrame>=33_000_000L){
            lastPreviewFrame=time;livePreview.requestRender();
        }
    }
    private void browse(SceneLibrary.Group group,java.util.function.Consumer<SceneLibrary.Entry> choice){
        if(picker!=null&&picker.isShowing())picker.dismiss();
        picker=SceneLibraryPicker.open(getContext(),group,choice);
    }
    void chooseBackground(SceneLibrary.Entry e,boolean blend){
        if(blend)document.blend=e.key;
        else{document.base=e.key;document.background=null;}
        preview.refreshAssets();changed();render();
    }
    void addIngredient(SceneLibrary.Entry e){
        if(e.background()||document.objects.size()>=LayeredScene.MAX_OBJECTS)return;
        if(e.action==SceneLibrary.Action.CRYSTAL||e.action==SceneLibrary.Action.ORB||e.action==SceneLibrary.Action.STAR){add(e.key);return;}
        LayeredScene.ObjectLayer o=new LayeredScene.ObjectLayer();
        o.kind="ingredient";o.ingredient=e.key;o.name=e.label;
        o.x=.35f+document.objects.size()%3*.15f;o.y=.38f+document.objects.size()%3*.1f;
        o.movement=e.action==SceneLibrary.Action.STILL||e.action==SceneLibrary.Action.WEB?0:4;
        o.size=e.group==SceneLibrary.Group.ELEMENTS?.55f:e.group==SceneLibrary.Group.INSECTS?.20f:.32f;
        document.objects.add(o);selected=o.id;preview.refreshAssets();changed();render();
    }
    void focus(String setting){
        if(setting.equals("opacity")&&selected==null&&!document.objects.isEmpty())selected=document.objects.get(0).id;
        step(setting.equals("opacity")?1:2);
        String title=setting.equals("opacity")?"Object transparency":setting.equals("shafts")?"Dancing light shafts":"Caustic lighting";
        View target=controls.findViewWithTag("scene-slider:"+title);
        if(target==null)return;
        target.addOnLayoutChangeListener(new View.OnLayoutChangeListener(){
            public void onLayoutChange(View v,int l,int t,int r,int b,int ol,int ot,int or,int ob){
                v.removeOnLayoutChangeListener(this);
                android.graphics.Rect bounds=new android.graphics.Rect(0,0,v.getWidth(),v.getHeight());
                scroll.offsetDescendantRectToMyCoords(v,bounds);
                scroll.scrollTo(0,Math.max(0,bounds.top-dp(36)));
            }
        });
    }
    private void changed(){defaultCover=null;preview.invalidate();removeCallbacks(persist);postDelayed(persist,400);}
    void persistNow(){removeCallbacks(persist);if(!applying&&!disposed)host.saveDraft(document);}
    void applied(){applying=true;removeCallbacks(persist);}
    void failed(){applying=false;render();}
    void image(byte[] bytes,boolean object){if(disposed)return;
        long bytesToStore=bytes.length+(document.cover==null?0:document.cover.length)+(object&&document.background!=null?document.background.length:0);
        for(LayeredScene.ObjectLayer layer:document.objects)if(layer.image!=null)bytesToStore+=layer.image.length;
        if((bytesToStore+2)/3*4+32_768>LayeredScene.MAX_BYTES){Toast.makeText(getContext(),"Choose a smaller image or remove an image layer first.",Toast.LENGTH_LONG).show();return;}
        if(object){if(document.objects.size()>=LayeredScene.MAX_OBJECTS)return;LayeredScene.ObjectLayer o=new LayeredScene.ObjectLayer();o.kind="image";o.name="Image "+(document.objects.size()+1);o.image=bytes;document.objects.add(o);selected=o.id;step=1;}else{document.background=bytes;document.base="";document.liveBase=false;step=0;}preview.refreshAssets();changed();render();}
    void add(String kind){if(document.objects.size()>=LayeredScene.MAX_OBJECTS)return;LayeredScene.ObjectLayer o=new LayeredScene.ObjectLayer();o.kind=kind;o.name=kind.equals("orb")?"Glass orb":kind.equals("star")?"Prism star":"Crystal";o.x=.35f+document.objects.size()%3*.15f;o.y=.38f+document.objects.size()%3*.1f;document.objects.add(o);selected=o.id;preview.selected(selected);changed();render();}
    private void render(){
        syncLivePreview();heading.setText(new String[]{"1 · Background","2 · Objects","3 · Depth & preview","4 · Scene card"}[step]);
        for(int i=0;i<progress.getChildCount();i++)progress.getChildAt(i).setBackground(Ui.surface(i<=step?Ui.accent(getContext()):0xFF475B69,3,getContext()));
        preview.editing(step==1,this::changed,id->{selected=id;renderControls();});if(step!=2)preview.tilt(0,0);
        preview.selected(step==1?selected:null);
        int width=step==1?130:98;previewFrame.setLayoutParams(new LayoutParams(dp(width),dp(width*19/10)));
        stage.setVisibility(step==3?GONE:VISIBLE);renderControls();navigation.removeAllViews();
        Button back=Ui.quiet(getContext(),step==0?"Discard draft":"Back",()->{
            if(step==0)Ui.themeDialog(new android.app.AlertDialog.Builder(getContext()).setTitle("Discard this scene draft?").setMessage("Your applied wallpaper will stay as it is.").setNegativeButton("Keep editing",null).setPositiveButton("Discard",(dialog,which)->{applying=true;removeCallbacks(persist);host.discard();}).create());
            else step(step-1);
        });
        navigation.addView(back,new LayoutParams(0,-2,1));
        Button next=Ui.primary(getContext(),step==3?"Apply scene":"Next",()->{
            if(step<3){step(step+1);return;}
            document.title=cardTitle();document.description=document.description.trim();
            if(document.cover==null)document.cover=defaultCover;
            applied();host.apply(document);
        });
        next.setEnabled(!applying);navigation.addView(next,new LayoutParams(0,-2,1));
    }
    private void updateCaption(){
        SceneLibrary.Entry base=SceneLibrary.get(document.base),blend=SceneLibrary.get(document.blend);
        previewName.setText(base!=null?base.label:document.background==null?"Midnight gradient":"Gallery photo");
        int count=document.objects.size();
        String detail=(blend==null?"":"Blended with "+blend.label+"\n")+count+(count==1?" object layer":" object layers");
        if(step==1)detail+=count==0?"\nAdd a layer below.":"\nDrag a layer in the preview to position it.";
        if(step==2&&document.motion)detail+="\nTilt to preview depth.";
        previewDetail.setText(detail);
    }
    private void section(String title){
        Context c=getContext();TextView label=OptionStyle.label(c,title,15,Ui.TEXT);
        label.setPadding(dp(2),dp(15),0,dp(6));controls.addView(label);
        group=Ui.column(c);controls.addView(group);
    }
    private void addRow(View v){
        LayoutParams row=new LayoutParams(-1,-2);row.bottomMargin=dp(5);group.addView(v,row);
    }
    private void paragraph(String value){
        TextView t=Ui.text(getContext(),value,13,Ui.MUTED);t.setShadowLayer(0,0,0,0);t.setPadding(dp(3),dp(2),dp(3),dp(8));group.addView(t);
    }
    private void action(String label,Runnable run){addRow(OptionStyle.row(getContext(),label,run));}
    private LayeredScene.ObjectLayer selected(){for(LayeredScene.ObjectLayer o:document.objects)if(o.id.equals(selected))return o;return null;}
    private void slider(String label,int min,int max,int value,IntConsumer set){
        Context c=getContext();LinearLayout card=Ui.column(c);card.setBackground(OptionStyle.card(c));card.setPadding(dp(13),dp(9),dp(13),0);addRow(card);
        LinearLayout caption=Ui.row(c);card.addView(caption);caption.addView(OptionStyle.label(c,label,14,Ui.TEXT),new LayoutParams(0,-2,1));
        String unit=label.equals("Scene light direction")||label.equals("Object rotation")?"°":"%";
        TextView number=OptionStyle.label(c,value+unit,14,Ui.accent(c));number.setPaddingRelative(dp(6),0,0,0);number.setFontFeatureSettings("tnum");caption.addView(number);
        SeekBar bar=new SeekBar(c);OptionStyle.slider(bar);bar.setContentDescription(label);bar.setTag("scene-slider:"+label);
        bar.setMax(max-min);bar.setProgress(value-min);card.addView(bar,new LayoutParams(-1,dp(48)));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){persistNow();}
            public void onProgressChanged(SeekBar b,int n,boolean user){if(user){int v=n+min;number.setText(v+unit);set.accept(v);changed();}}
        });
    }
    private void toggle(String label,boolean value,CompoundButton.OnCheckedChangeListener listener){
        Switch sw=new Switch(getContext());OptionStyle.toggle(sw);sw.setBackground(OptionStyle.control(getContext()));sw.setPaddingRelative(dp(14),dp(5),dp(14),dp(5));
        sw.setText(label);sw.setChecked(value);sw.setOnCheckedChangeListener(listener);addRow(sw);
    }
    private void categories(){
        SceneLibrary.Group[] groups={SceneLibrary.Group.ANIMALS,SceneLibrary.Group.INSECTS,SceneLibrary.Group.ELEMENTS,SceneLibrary.Group.OBJECTS};
        int[] art={R.drawable.category_animal,R.drawable.category_insect,R.drawable.category_element,R.drawable.category_object};
        for(int i=0;i<groups.length;i+=2){
            LinearLayout row=Ui.row(getContext());addRow(row);
            for(int j=i;j<i+2;j++){
                SceneLibrary.Group category=groups[j];Button b=Ui.button(getContext(),category.title,()->browse(category,this::addIngredient));
                Drawable thumbnail=getResources().getDrawable(art[j],getContext().getTheme()).mutate();
                thumbnail.setBounds(0,0,dp(51),dp(40));b.setCompoundDrawables(null,thumbnail,null,null);b.setCompoundDrawablePadding(dp(4));
                b.setPadding(dp(6),dp(7),dp(6),dp(8));b.setMinHeight(dp(78));
                LayoutParams tile=new LayoutParams(0,-2,1);if(j>i)tile.setMarginStart(dp(6));row.addView(b,tile);
            }
        }
    }
    private void buttons(String[] labels,Runnable[] actions){
        LinearLayout row=Ui.row(getContext());addRow(row);
        for(int i=0;i<labels.length;i++){
            Button b=Ui.button(getContext(),labels[i],actions[i]);b.setPadding(dp(6),dp(7),dp(6),dp(7));
            LayoutParams size=new LayoutParams(0,-2,1);if(i>0)size.setMarginStart(dp(6));row.addView(b,size);
        }
    }
    private void renderControls(){
        controls.removeAllViews();updateCaption();
        if(step==0)backgroundControls();
        else if(step==1)objectControls();
        else if(step==2)lightingControls();
        else cardControls();
    }
    private void backgroundChoices(){
        Context c=getContext();HorizontalScrollView strip=new HorizontalScrollView(c);
        strip.setContentDescription("Scene backgrounds");strip.setHorizontalScrollBarEnabled(true);
        LinearLayout row=Ui.row(c);row.setBaselineAligned(false);strip.addView(row);addRow(strip);
        for(SceneLibrary.Entry entry:SceneLibrary.list(SceneLibrary.Group.BACKGROUNDS)){
            LinearLayout tile=Ui.column(c);boolean selected=entry.key.equals(document.base);
            tile.setBackground(OptionStyle.control(c));tile.setSelected(selected);tile.setClipToOutline(true);tile.setFocusable(true);
            tile.setContentDescription("Choose "+entry.label+" background"+(selected?", selected":""));
            tile.setOnClickListener(v->chooseBackground(entry,false));
            FrameLayout cover=new FrameLayout(c);tile.addView(cover,new LayoutParams(-1,dp(54)));
            ImageView art=new ImageView(c);art.setImageResource(SceneCatalog.PREVIEWS[entry.mode]);art.setScaleType(ImageView.ScaleType.CENTER_CROP);cover.addView(art);
            if(selected){
                TextView check=OptionStyle.label(c,"✓",13,Ui.TEXT);check.setGravity(Gravity.CENTER);check.setBackground(Ui.surface(0xED163B50,12,c));
                cover.addView(check,new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.TOP|Gravity.END));
                tile.post(()->strip.scrollTo(tile.getLeft()-(strip.getWidth()-tile.getWidth())/2,0));
            }
            TextView label=OptionStyle.label(c,entry.label,12,Ui.TEXT);label.setGravity(Gravity.CENTER);label.setPadding(dp(3),dp(4),dp(3),dp(5));tile.addView(label);
            LayoutParams space=new LayoutParams(dp(96),-1);space.setMarginEnd(dp(6));row.addView(tile,space);
        }
    }
    private String cardTitle(){String t=document.title.trim();return t.isEmpty()?"My scene":t;}
    private void cardControls(){
        Context c=getContext();section("Card preview");
        if(document.cover==null&&defaultCover==null)defaultCover=SceneCover.still(c,document);
        SceneCard card=new SceneCard(c,cardTitle(),document.description,SceneCover.artwork(c,document.cover!=null?document.cover:defaultCover),false);
        card.setClickable(false);card.setFocusable(false);card.addTo(group);
        action(document.cover==null?"Take scene photo":"Retake scene photo",()->{
            camera=new SceneCover(c,document,reducePreview,allowParallax,allowAmbient,bytes->{
                document.cover=bytes;changed();renderControls();
            });
            camera.show();
        });
        section("Scene details");
        field("Scene name",document.title,80,false,value->{document.title=value;card.updateCopy(cardTitle(),document.description);});
        field("Description (optional)",document.description,320,true,value->{document.description=value;card.updateCopy(cardTitle(),value);});
    }
    private void field(String label,String value,int limit,boolean multiline,java.util.function.Consumer<String> update){
        Context c=getContext();group.addView(OptionStyle.label(c,label,14,Ui.TEXT));
        EditText input=new EditText(c);input.setContentDescription(label);input.setTextSize(16);input.setTextColor(Ui.TEXT);
        input.setHintTextColor(Ui.MUTED);input.setHint(multiline?"":cardTitle());input.setSingleLine(!multiline);
        if(multiline){input.setMinLines(2);input.setMaxLines(5);}
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(limit)});
        input.setBackground(OptionStyle.card(c));input.setPadding(dp(12),dp(10),dp(12),dp(10));input.setText(value);addRow(input);
        input.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){update.accept(s.toString());removeCallbacks(persist);postDelayed(persist,400);}
            public void afterTextChanged(android.text.Editable text){}
        });
    }
    private void backgroundControls(){
        section("Scene backgrounds");backgroundChoices();
        if(!document.base.isEmpty()){
            toggle("Use original live scene",document.liveBase,(button,on)->{document.liveBase=on;changed();});
            paragraph("Preview the original scene animation in Depth & preview.");
        }
        action(document.blend.isEmpty()?"Blend a second background":"Blend · "+SceneLibrary.get(document.blend).label,()->browse(SceneLibrary.Group.BACKGROUNDS,e->chooseBackground(e,true)));
        if(!document.blend.isEmpty()){
            slider("Background blend",0,100,Math.round(document.blendAmount*100),v->document.blendAmount=v/100f);
            action("Remove blend",()->{document.blend="";preview.refreshAssets();changed();renderControls();});
        }
        action(document.background==null?"Choose background from gallery":"Replace background",()->host.pick(false));
        if(document.background!=null||!document.base.isEmpty())action("Use gradient background",()->{document.base="";document.liveBase=false;document.background=null;preview.refreshAssets();changed();render();});
        action(document.fit==0?"Photo fit: Fill screen":"Photo fit: Fit image",()->{document.fit=1-document.fit;changed();renderControls();});
        section("Scene pack");buttons(new String[]{"Import scene pack","Export scene pack"},new Runnable[]{host::importPack,()->host.exportPack(document)});
    }
    private void objectControls(){
        section("Add a layer");
        if(document.objects.size()<LayeredScene.MAX_OBJECTS){
            categories();
            buttons(new String[]{"Crystal","Orb","Star"},new Runnable[]{()->add("crystal"),()->add("orb"),()->add("star")});
            action("Add image layer",()->host.pick(true));
        }else paragraph("Twelve layers added. Remove one to add another.");
        if(!document.objects.isEmpty())section("Your layers");
        for(LayeredScene.ObjectLayer o:document.objects){
            boolean active=o.id.equals(selected);
            Button row=OptionStyle.row(getContext(),(active?"✓  ":"")+o.name,()->{selected=o.id;preview.selected(selected);renderControls();});
            row.setSelected(active);addRow(row);
        }
        LayeredScene.ObjectLayer o=selected();
        if(o==null)return;
        section(o.name+" settings");
        action("Object motion: "+SceneObjectMotion.NAMES[o.movement],()->{
            o.movement=(o.movement+1)%(o.ingredient.isEmpty()?4:SceneObjectMotion.NAMES.length);changed();renderControls();
        });
        if(o.movement!=0){
            slider("Object motion amount",0,100,Math.round(o.motionAmount*100),v->o.motionAmount=v/100f);
            slider("Object motion speed",0,100,Math.round(o.motionSpeed*100),v->o.motionSpeed=v/100f);
            paragraph("Object motion plays in Depth & preview.");
        }
        slider("Object transparency",0,100,Math.round((1-o.opacity)*100),v->o.opacity=1-v/100f);
        slider("Object size",8,85,Math.round(o.size*100),v->o.size=v/100f);
        slider("Object rotation",-180,180,Math.round(o.rotation),v->o.rotation=v);
        action("Move to front",()->{document.objects.remove(o);document.objects.add(o);changed();renderControls();});
        action("Remove object",()->{
            document.objects.remove(o);selected=document.objects.isEmpty()?null:document.objects.get(document.objects.size()-1).id;
            preview.selected(selected);preview.refreshAssets();changed();renderControls();
        });
    }
    private void lightingControls(){
        section("Depth & motion");
        toggle("Scene parallax",document.motion,(v,on)->{document.motion=on;updateCaption();changed();});
        toggle("Animate scene objects",document.animate,(v,on)->{document.animate=on;changed();});
        slider("Background depth",0,100,Math.round(document.backgroundDepth*100),v->document.backgroundDepth=v/100f);
        slider("Motion strength",0,100,Math.round(document.strength*100),v->document.strength=v/100f);
        for(LayeredScene.ObjectLayer o:document.objects)slider(o.name+" depth",0,100,Math.round(o.depth*100),v->o.depth=v/100f);
        section("Scene lighting");
        slider("Scene light strength",0,100,Math.round(document.lightIntensity*100),v->document.lightIntensity=v/100f);
        int[] colors={0xB7E6FF,0xFFAD55,0x5BE6D0,0x79EF91,0xC2A1FF,0xFFFFFF};
        String[] names={"Ice blue","Amber","Turquoise","Green","Violet","White"};
        int color=0;for(int i=0;i<colors.length;i++)if(document.lightColor==colors[i])color=i;
        final int selectedColor=color;
        action("Scene light color: "+names[color],()->{document.lightColor=colors[(selectedColor+1)%colors.length];changed();renderControls();});
        slider("Scene light direction",0,360,Math.round(document.lightAngle),v->document.lightAngle=v);
        section("Atmosphere");
        slider("Caustic lighting",0,100,Math.round(document.caustics*100),v->{document.caustics=v/100f;preview.effectsChanged();});
        slider("Caustic speed",0,100,Math.round(document.lightSpeed*100),v->document.lightSpeed=v/100f);
        slider("Dancing light shafts",0,100,Math.round(document.shafts*100),v->{document.shafts=v/100f;preview.effectsChanged();});
        action("Light source: "+new String[]{"Top left","Top right","Both corners"}[document.shaftSide],()->{document.shaftSide=(document.shaftSide+1)%3;changed();renderControls();});
        slider("Light shaft speed",0,100,Math.round(document.shaftSpeed*100),v->document.shaftSpeed=v/100f);
        section("Scene pack");
        action("Export scene pack",()->host.exportPack(document));
    }
    void dispose(){removeCallbacks(persist);disposed=true;if(picker!=null)picker.dismiss();if(camera!=null)camera.dismiss();syncLivePreview();preview.dispose();}
}
