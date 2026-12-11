package com.nth.desktop3d;

import android.content.Context;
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
    private boolean foreground=true;
    private boolean reducePreview,allowParallax=true,allowAmbient=true;
    private LauncherStore previewSettings;
    private long lastPreviewFrame;
    private android.app.AlertDialog picker;
    private final Host host;private final LinearLayout controls,navigation;private final TextView heading;
    private int step;private String selected;private boolean applying,disposed;
    private final Runnable persist;
    SceneComposer(Context c,LayeredScene.Document d,Host host){
        super(c);setOrientation(VERTICAL);this.document=d;this.host=host;persist=()->{if(!applying&&!disposed)this.host.saveDraft(document);};
        heading=Ui.text(c,"",16,Ui.ACCENT);heading.setPadding(0,0,0,Ui.dp(c,8));addView(heading);
        ScrollView scroll=new ScrollView(c);scroll.setFillViewport(false);addView(scroll,new LayoutParams(-1,0,1));LinearLayout body=Ui.column(c);scroll.addView(body);
        previewFrame=new FrameLayout(c);preview=new LayerSceneView(c);preview.document(d);preview.editing(true,this::changed,id->{selected=id;renderControls();});LayoutParams pp=new LayoutParams(Ui.dp(c,150),Ui.dp(c,290));pp.gravity=Gravity.CENTER_HORIZONTAL;pp.bottomMargin=Ui.dp(c,12);previewFrame.addView(preview,new FrameLayout.LayoutParams(-1,-1));body.addView(previewFrame,pp);
        controls=Ui.column(c);body.addView(controls);navigation=Ui.row(c);addView(navigation,new LayoutParams(-1,Ui.dp(c,54)));if(!d.objects.isEmpty())selected=d.objects.get(d.objects.size()-1).id;render();
    }
    int step(){return step;}
    void step(int value){step=Math.max(0,Math.min(2,value));render();}
    void tilt(float x,float y){
        if(step!=2)return;
        preview.tilt(x,y);
        if(livePreview!=null){
            float gain=allowParallax&&document.motion&&!reducePreview?document.strength*document.backgroundDepth*2:0;
            livePreview.tilt(x*gain,y*gain);if(!allowAmbient)livePreview.requestRender();
        }
    }
    void foreground(boolean active){if(active!=foreground){foreground=active;syncLivePreview();}}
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
    void focus(String setting){if(setting.equals("opacity")&&selected==null&&!document.objects.isEmpty())selected=document.objects.get(0).id;step(setting.equals("opacity")?1:2);String title=setting.equals("opacity")?"Object transparency":setting.equals("shafts")?"Dancing light shafts":"Caustic lighting";post(()->{for(int i=0;i<controls.getChildCount();i++){View v=controls.getChildAt(i);if(title.contentEquals(v.getContentDescription()==null?"":v.getContentDescription()))v.requestRectangleOnScreen(new android.graphics.Rect(0,0,v.getWidth(),v.getHeight()),false);}});}
    private void changed(){preview.invalidate();removeCallbacks(persist);postDelayed(persist,400);}
    void persistNow(){removeCallbacks(persist);if(!applying&&!disposed)host.saveDraft(document);}
    void applied(){applying=true;removeCallbacks(persist);}
    void failed(){applying=false;render();}
    void image(byte[] bytes,boolean object){if(disposed)return;
        long bytesToStore=bytes.length+(object&&document.background!=null?document.background.length:0);
        for(LayeredScene.ObjectLayer layer:document.objects)if(layer.image!=null)bytesToStore+=layer.image.length;
        if((bytesToStore+2)/3*4+32_768>LayeredScene.MAX_BYTES){Toast.makeText(getContext(),"Choose a smaller image or remove an image layer first.",Toast.LENGTH_LONG).show();return;}
        if(object){if(document.objects.size()>=LayeredScene.MAX_OBJECTS)return;LayeredScene.ObjectLayer o=new LayeredScene.ObjectLayer();o.kind="image";o.name="Image "+(document.objects.size()+1);o.image=bytes;document.objects.add(o);selected=o.id;step=1;}else{document.background=bytes;document.base="";document.liveBase=false;step=0;}preview.refreshAssets();changed();render();}
    void add(String kind){if(document.objects.size()>=LayeredScene.MAX_OBJECTS)return;LayeredScene.ObjectLayer o=new LayeredScene.ObjectLayer();o.kind=kind;o.name=kind.equals("orb")?"Glass orb":kind.equals("star")?"Prism star":"Crystal";o.x=.35f+document.objects.size()%3*.15f;o.y=.38f+document.objects.size()%3*.1f;document.objects.add(o);selected=o.id;preview.selected(selected);changed();render();}
    private void render(){syncLivePreview();heading.setText(new String[]{"1 · Background","2 · Objects","3 · Depth & preview"}[step]);preview.editing(step==1,this::changed,id->{selected=id;renderControls();});if(step!=2)preview.tilt(0,0);preview.selected(step==1?selected:null);renderControls();navigation.removeAllViews();Button back=Ui.quiet(getContext(),step==0?"Discard draft":"Back",()->{if(step==0)Ui.themeDialog(new android.app.AlertDialog.Builder(getContext()).setTitle("Discard this scene draft?").setMessage("Your applied wallpaper will stay as it is.").setNegativeButton("Keep editing",null).setPositiveButton("Discard",(dialog,which)->{applying=true;removeCallbacks(persist);host.discard();}).create());else step(step-1);});navigation.addView(back,new LayoutParams(0,-1,1));Button next=Ui.primary(getContext(),step==2?"Apply scene":"Next",()->{if(step<2)step(step+1);else{applied();host.apply(document);}});next.setEnabled(!applying);navigation.addView(next,new LayoutParams(0,-1,1));}
    private void paragraph(String value){TextView t=Ui.text(getContext(),value,13,Ui.MUTED);t.setPadding(0,Ui.dp(getContext(),5),0,Ui.dp(getContext(),9));controls.addView(t);}
    private void action(String label,Runnable run){Button b=Ui.button(getContext(),label,run);controls.addView(b,new LayoutParams(-1,Ui.dp(getContext(),48)));}
    private LayeredScene.ObjectLayer selected(){for(LayeredScene.ObjectLayer o:document.objects)if(o.id.equals(selected))return o;return null;}
    private void slider(String label,int min,int max,int value,IntConsumer set){TextView title=Ui.text(getContext(),label+" · "+value,13,Ui.TEXT);controls.addView(title);SeekBar bar=new SeekBar(getContext());bar.setContentDescription(label);bar.setMax(max-min);bar.setProgress(value-min);controls.addView(bar,new LayoutParams(-1,Ui.dp(getContext(),44)));bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){persistNow();}public void onProgressChanged(SeekBar b,int n,boolean user){if(user){int v=n+min;title.setText(label+" · "+v);set.accept(v);changed();}}});}
    private void renderControls(){
        controls.removeAllViews();if(step==0){action(document.base.isEmpty()?"Choose scene background":"Background · "+SceneLibrary.get(document.base).label,()->browse(SceneLibrary.Group.BACKGROUNDS,e->chooseBackground(e,false)));
            if(!document.base.isEmpty()){
                Switch live=new Switch(getContext());live.setText("Use original live scene");live.setTextColor(Ui.TEXT);live.setChecked(document.liveBase);controls.addView(live);
                live.setOnCheckedChangeListener((button,on)->{document.liveBase=on;changed();});
                paragraph("Preview the original scene animation in Depth & preview.");
            }
            action(document.blend.isEmpty()?"Blend a second background":"Blend · "+SceneLibrary.get(document.blend).label,()->browse(SceneLibrary.Group.BACKGROUNDS,e->chooseBackground(e,true)));
            if(!document.blend.isEmpty()){
                slider("Background blend",0,100,Math.round(document.blendAmount*100),v->document.blendAmount=v/100f);
                action("Remove blend",()->{document.blend="";preview.refreshAssets();changed();renderControls();});
            }
            action(document.background==null?"Choose background from gallery":"Replace background",()->host.pick(false));
            if(document.background!=null||!document.base.isEmpty())action("Use gradient background",()->{document.base="";document.liveBase=false;document.background=null;preview.refreshAssets();changed();render();});
            action("Import scene pack",host::importPack);action("Export scene pack",()->host.exportPack(document));action(document.fit==0?"Photo fit: Fill screen":"Photo fit: Fit image",()->{document.fit=1-document.fit;changed();renderControls();});return;}
        if(step==1){paragraph("Choose a layer, then drag it into place in the preview.");if(document.objects.size()<LayeredScene.MAX_OBJECTS){for(SceneLibrary.Group group:new SceneLibrary.Group[]{SceneLibrary.Group.ANIMALS,SceneLibrary.Group.INSECTS,SceneLibrary.Group.ELEMENTS,SceneLibrary.Group.OBJECTS})action(group.title,()->browse(group,this::addIngredient));
            LinearLayout choices=Ui.row(getContext());for(String kind:new String[]{"crystal","orb","star"})choices.addView(Ui.button(getContext(),kind.equals("crystal")?"Crystal":kind.equals("orb")?"Orb":"Star",()->add(kind)),new LayoutParams(0,Ui.dp(getContext(),48),1));controls.addView(choices);action("Add image layer",()->host.pick(true));}else paragraph("Twelve layers added. Remove one to add another.");
            for(LayeredScene.ObjectLayer o:document.objects)action((o.id.equals(selected)?"✓  ":"")+o.name,()->{selected=o.id;preview.selected(selected);renderControls();});
            LayeredScene.ObjectLayer o=selected();if(o!=null){action("Object motion: "+SceneObjectMotion.NAMES[o.movement],()->{o.movement=(o.movement+1)%(o.ingredient.isEmpty()?4:SceneObjectMotion.NAMES.length);changed();renderControls();});if(o.movement!=0){slider("Object motion amount",0,100,Math.round(o.motionAmount*100),v->o.motionAmount=v/100f);slider("Object motion speed",0,100,Math.round(o.motionSpeed*100),v->o.motionSpeed=v/100f);paragraph("Object motion plays in Depth & preview. Objects stay still while you arrange them here.");}slider("Object transparency",0,100,Math.round((1-o.opacity)*100),v->o.opacity=1-v/100f);slider("Object size",8,85,Math.round(o.size*100),v->o.size=v/100f);slider("Object rotation",-180,180,Math.round(o.rotation),v->o.rotation=v);action("Move to front",()->{document.objects.remove(o);document.objects.add(o);changed();renderControls();});action("Remove object",()->{document.objects.remove(o);selected=document.objects.isEmpty()?null:document.objects.get(document.objects.size()-1).id;preview.selected(selected);preview.refreshAssets();changed();renderControls();});}return;}
        paragraph("Tilt your phone to preview depth. Nearer objects travel farther. Reduced motion keeps the scene still.");Switch motion=new Switch(getContext());motion.setText("Scene parallax");motion.setTextColor(Ui.TEXT);motion.setChecked(document.motion);controls.addView(motion,new LayoutParams(-1,Ui.dp(getContext(),48)));motion.setOnCheckedChangeListener((v,checked)->{document.motion=checked;changed();});Switch animate=new Switch(getContext());animate.setText("Animate scene objects");animate.setTextColor(Ui.TEXT);animate.setChecked(document.animate);controls.addView(animate,new LayoutParams(-1,Ui.dp(getContext(),48)));animate.setOnCheckedChangeListener((v,on)->{document.animate=on;changed();});slider("Scene light strength",0,100,Math.round(document.lightIntensity*100),v->document.lightIntensity=v/100f);int[] colors={0xB7E6FF,0xFFAD55,0x5BE6D0,0x79EF91,0xC2A1FF,0xFFFFFF};String[] names={"Ice blue","Amber","Turquoise","Green","Violet","White"};int color=0;for(int i=0;i<colors.length;i++)if(document.lightColor==colors[i])color=i;final int selectedColor=color;action("Scene light color: "+names[color],()->{document.lightColor=colors[(selectedColor+1)%colors.length];changed();renderControls();});slider("Scene light direction",0,360,Math.round(document.lightAngle),v->document.lightAngle=v);slider("Motion strength",0,100,Math.round(document.strength*100),v->document.strength=v/100f);slider("Caustic lighting",0,100,Math.round(document.caustics*100),v->{document.caustics=v/100f;preview.effectsChanged();});slider("Caustic speed",0,100,Math.round(document.lightSpeed*100),v->document.lightSpeed=v/100f);slider("Dancing light shafts",0,100,Math.round(document.shafts*100),v->{document.shafts=v/100f;preview.effectsChanged();});action("Light source: "+new String[]{"Top left","Top right","Both corners"}[document.shaftSide],()->{document.shaftSide=(document.shaftSide+1)%3;changed();renderControls();});slider("Light shaft speed",0,100,Math.round(document.shaftSpeed*100),v->document.shaftSpeed=v/100f);slider("Background depth",0,100,Math.round(document.backgroundDepth*100),v->document.backgroundDepth=v/100f);
        for(LayeredScene.ObjectLayer o:document.objects)slider(o.name+" depth",0,100,Math.round(o.depth*100),v->o.depth=v/100f);
        action("Export scene pack",()->host.exportPack(document));paragraph("Apply saves this scene inside Nth Desktop. Scene packs include its images, motion and lighting; desktop backups include the applied scene too.");
    }
    void dispose(){removeCallbacks(persist);disposed=true;if(picker!=null)picker.dismiss();syncLivePreview();preview.dispose();}
}
