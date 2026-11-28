package com.nth.desktop3d;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Scrollable 3D desktop miniatures; previews never rebind or allocate widgets. */
@android.annotation.SuppressLint("ViewConstructor")
final class DesktopManagerView extends LinearLayout {
    interface Host {void open(int page);void changed();void widgets();void scenes();void settings();void message(String text);}
    private final LauncherStore store;private final AppCatalog catalog;private final Host host;
    private final HorizontalScrollView scroll;private final LinearLayout cards;private final java.util.List<View> previews=new ArrayList<>();
    private int dragged=-1,drop=-1,edge,cardWidth;private boolean disposed;private float tiltX,tiltY;
    private final android.os.Handler main=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable turn=new Runnable(){public void run(){if(dragged<0||edge==0)return;scroll.smoothScrollBy(Ui.dp(getContext(),edge*70),0);main.postDelayed(this,140);}};
    DesktopManagerView(Context c,LauncherStore store,AppCatalog catalog,Host host){
        super(c);this.store=store;this.catalog=catalog;this.host=host;setOrientation(VERTICAL);setClipChildren(false);
        scroll=new HorizontalScrollView(c);scroll.setHorizontalScrollBarEnabled(false);scroll.setFillViewport(false);scroll.setClipToPadding(false);cards=Ui.row(c);cards.setGravity(Gravity.CENTER_VERTICAL);cards.setClipChildren(false);scroll.addView(cards,new HorizontalScrollView.LayoutParams(-2,-1));addView(scroll,new LayoutParams(-1,0,1));
        scroll.setOnTouchListener((v,e)->{if(e.getActionMasked()==MotionEvent.ACTION_UP)scroll.postDelayed(this::snap,80);return false;});
        setOnDragListener((v,e)->drag(e));
        LinearLayout actions=Ui.row(c);for(String title:new String[]{"Widgets","Scenes","Settings"}){Button b=Ui.quiet(c,title,()->{if(title.equals("Widgets"))host.widgets();else if(title.equals("Scenes"))host.scenes();else host.settings();});actions.addView(b,new LayoutParams(0,Ui.dp(c,48),1));}addView(actions);
        post(this::refresh);
    }
    void refresh(){
        if(disposed)return;cards.removeAllViews();previews.clear();cardWidth=Math.max(Ui.dp(getContext(),170),Math.round(Math.max(Ui.dp(getContext(),240),getWidth())*.72f));
        for(int p=0;p<store.pageCount();p++)addCard(p);
        LinearLayout add=Ui.column(getContext());add.setGravity(Gravity.CENTER);add.setTag("desktop-add-card");add.setPadding(Ui.dp(getContext(),10),0,Ui.dp(getContext(),10),0);add.addView(new View(getContext()),new LayoutParams(-1,Ui.dp(getContext(),44)));Button plus=Ui.quiet(getContext(),"＋\nAdd desktop",()->{if(locked())return;int index=store.appendPage();if(index<0){host.message("All 24 desktops are in use.");return;}store.page=index;store.save();host.changed();refresh();});plus.setContentDescription("Add desktop screen");plus.setTextSize(22);plus.setBackground(Ui.crystal(getContext(),24,false));plus.setTag("desktop-add-preview");plus.setElevation(Ui.dp(getContext(),7));plus.setCameraDistance(Ui.dp(getContext(),1800));add.addView(plus,new LayoutParams(-1,0,1));add.addView(new View(getContext()),new LayoutParams(-1,Ui.dp(getContext(),44)));previews.add(plus);cards.addView(add,new LayoutParams(cardWidth,-1));
        scroll.post(()->{scroll.smoothScrollTo(Math.max(0,store.page*cardWidth-(scroll.getWidth()-cardWidth)/2),0);tilt(tiltX,tiltY);});
    }
    private boolean locked(){if(!store.preferences.getBoolean("lock_layout",false))return false;host.message("Unlock desktop layout to manage screens.");return true;}
    private void addCard(int page){
        Context c=getContext();LinearLayout card=Ui.column(c);card.setPadding(Ui.dp(c,10),0,Ui.dp(c,10),0);card.setTag("desktop-card:"+page);
        Button home=Ui.quiet(c,(store.homePage()==page?"⌂  Home · ":"⌂  Set Home · ")+store.pageName(page),()->{if(locked())return;store.setHomePage(page);refresh();host.message(store.pageName(page)+" is now Home.");});home.setSingleLine(false);home.setTextSize(13);home.setContentDescription("Set "+store.pageName(page)+" as Home");home.setSelected(store.homePage()==page);card.addView(home,new LayoutParams(-1,Ui.dp(c,44)));
        Miniature miniature=new Miniature(c,page);miniature.setContentDescription("Open "+store.pageName(page));miniature.setTag("desktop-preview:"+page);miniature.setElevation(Ui.dp(c,store.page==page?14:7));miniature.setCameraDistance(Ui.dp(c,1800));miniature.setOnClickListener(v->host.open(page));miniature.setOnLongClickListener(v->{if(locked())return true;dragged=page;drop=-1;boolean started=startDragAndDrop(android.content.ClipData.newPlainText("Nth desktop",store.pageName(page)),new View.DragShadowBuilder(miniature),this,0);if(!started)dragged=-1;return true;});card.addView(miniature,new LayoutParams(-1,0,1));previews.add(miniature);
        LinearLayout controls=Ui.row(c);Button left=Ui.icon(c,"left","Move "+store.pageName(page)+" left",()->move(page,page-1));left.setEnabled(page>0);controls.addView(left,new LayoutParams(Ui.dp(c,44),Ui.dp(c,44)));
        Button remove=Ui.quiet(c,"Remove",()->{if(locked())return;if(!store.removeEmptyPage(page)){host.message("Keep at least one screen. Move its shortcuts and widgets before removing it.");return;}host.changed();refresh();});remove.setContentDescription("Remove "+store.pageName(page));remove.setEnabled(store.pageCount()>1&&store.emptyPage(page));controls.addView(remove,new LayoutParams(0,Ui.dp(c,44),1));
        Button right=Ui.icon(c,"right","Move "+store.pageName(page)+" right",()->move(page,page+1));right.setEnabled(page<store.pageCount()-1);controls.addView(right,new LayoutParams(Ui.dp(c,44),Ui.dp(c,44)));card.addView(controls);
        card.setOnDragListener((v,e)->{if(e.getLocalState()!=this||dragged<0)return false;if(e.getAction()==DragEvent.ACTION_DROP){drop=page;return true;}if(e.getAction()==DragEvent.ACTION_DRAG_ENTERED)miniature.setAlpha(.65f);if(e.getAction()==DragEvent.ACTION_DRAG_EXITED||e.getAction()==DragEvent.ACTION_DRAG_ENDED)miniature.setAlpha(1);return true;});cards.addView(card,new LayoutParams(cardWidth,-1));
    }
    private void move(int from,int to){if(!locked()&&store.movePage(from,to)){host.changed();refresh();}}
    private boolean drag(DragEvent e){
        if(e.getLocalState()!=this||dragged<0)return false;
        if(e.getAction()==DragEvent.ACTION_DRAG_LOCATION){int next=e.getX()<Ui.dp(getContext(),35)?-1:e.getX()>getWidth()-Ui.dp(getContext(),35)?1:0;if(next!=edge){main.removeCallbacks(turn);edge=next;if(edge!=0)main.postDelayed(turn,300);}}
        if(e.getAction()==DragEvent.ACTION_DROP){drop=Math.min(store.pageCount()-1,Math.max(0,(int)((e.getX()+scroll.getScrollX())/Math.max(1,cardWidth))));return true;}
        if(e.getAction()==DragEvent.ACTION_DRAG_ENDED){int from=dragged,to=drop;dragged=drop=-1;edge=0;main.removeCallbacks(turn);if(e.getResult()&&to>=0)store.movePage(from,to);host.changed();post(this::refresh);}return true;
    }
    private void snap(){if(disposed||dragged>=0||cardWidth<=0)return;int page=Math.round((scroll.getScrollX()+(scroll.getWidth()-cardWidth)/2f)/cardWidth);scroll.smoothScrollTo(Math.max(0,Math.min(store.pageCount(),page)*cardWidth-(scroll.getWidth()-cardWidth)/2),0);}
    void tilt(float x,float y){tiltX=x;tiltY=y;for(View v:previews){v.setRotationY(store.reducedMotion?0:x*4);v.setRotationX(store.reducedMotion?0:-y*3);}}
    boolean cancelDrag(){if(dragged<0)return false;cancelDragAndDrop();return true;}
    void dispose(){disposed=true;cancelDragAndDrop();main.removeCallbacksAndMessages(null);}
    private final class Miniature extends View {
        private final int page;private final Paint paint=new Paint(3);private final Drawable background;private final Path clip=new Path();
        Miniature(Context c,int page){super(c);SceneLighting.from(c).watch(this);this.page=page;setClickable(true);setLongClickable(true);background=c.getDrawable(SceneCatalog.PREVIEWS[store.mode]);setBackground(Ui.crystal(c,24,store.page==page));}
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);float w=getWidth(),h=getHeight(),d=getResources().getDisplayMetrics().density;if(w<=0||h<=0||page>=store.pageCount())return;
            clip.reset();float glassInset=Ui.dp(getContext(),6);clip.addRoundRect(new RectF(glassInset,glassInset,w-glassInset,h-glassInset),Ui.dp(getContext(),18),Ui.dp(getContext(),18),Path.Direction.CW);int saved=canvas.save();canvas.clipPath(clip);SceneCatalog.drawPreview(background,canvas,glassInset,glassInset,w-glassInset*2,h-glassInset*2);paint.setColor(0x43081425);canvas.drawRect(0,0,w,h,paint);
            boolean automatic=AutoGrid.active(store,page),pattern=store.preferences.getBoolean("folder_pattern_page_"+page,false);int columns=automatic?store.preferences.getInt(AutoGrid.key("grid_columns",page),4):pattern?5:store.preferences.getInt("grid_columns",4),rows=automatic?Math.max(1,(store.pages.get(page).size()+columns-1)/columns):pattern?10:store.preferences.getInt("grid_rows",0);
            if(rows==0)rows=6;
            java.util.List<LauncherStore.Item> items=store.pages.get(page);if(!automatic)for(LauncherStore.Item i:items)rows=Math.max(rows,(i.cellY<0?0:i.cellY)+i.halfY+i.spanY());
            java.util.List<int[]> widgets=new ArrayList<>();for(String raw:store.preferences.getString("widget_ids_page_"+page,"").split(","))try{int id=Integer.parseInt(raw),x=store.preferences.getInt("widget_cell_x_"+id,0),y=store.preferences.getInt("widget_cell_y_"+id,0),sw=store.preferences.getInt("widget_span_x_"+id,2),sh=store.preferences.getInt("widget_span_y_"+id,2);widgets.add(new int[]{id,x,y,sw,sh,store.preferences.getInt("widget_half_x_"+id,0),store.preferences.getInt("widget_half_y_"+id,0)});rows=Math.max(rows,y+sh+store.preferences.getInt("widget_half_y_"+id,0));}catch(NumberFormatException ignored){}
            float cw=(w-12*d)/Math.max(1,columns),ch=(h-26*d)/Math.max(1,rows),top=14*d;
            for(int[] widget:widgets){float wx=widget[1]+.5f*widget[5],wy=widget[2]+.5f*widget[6];RectF box=new RectF(6*d+wx*cw,top+wy*ch,6*d+(wx+widget[3])*cw-3*d,top+(wy+widget[4])*ch-3*d);paint.setColor(0xDD20435A);canvas.drawRoundRect(box,6*d,6*d,paint);paint.setColor(Ui.MUTED);paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(Math.min(10*d,cw*.25f));canvas.drawText("Widget",box.centerX(),box.centerY()+paint.getTextSize()/3,paint);}
            for(int n=0;n<items.size();n++){LauncherStore.Item item=items.get(n);float x=automatic||item.cellX<0?n%columns:item.cellX+.5f*item.halfX,y=automatic||item.cellY<0?n/columns:item.cellY+.5f*item.halfY;if(item.card()){RectF card=new RectF(6*d+x*cw,top+y*ch,6*d+(x+Math.min(columns,item.cardWidth))*cw,Math.min(h-6*d,top+(y+item.cardHeight)*ch));Drawable glass=Ui.crystal(getContext(),8,false);glass.setBounds(Math.round(card.left),Math.round(card.top),Math.round(card.right),Math.round(card.bottom));glass.draw(canvas);paint.setColor(Ui.TEXT);paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(7*d);canvas.drawText(item.label,card.centerX(),card.top+10*d,paint);continue;}float slotW=cw*(item.appTile()?Math.min(columns,item.appWidth):1),slotH=ch*(item.appTile()?item.appHeight:1);float size=Math.max(3,Math.min(slotW*.68f,slotH*.64f)*store.preferences.getInt("icon_size",100)/100f);size=Math.min(size,Math.min(slotW-3*d,slotH*.70f));float left=6*d+x*cw+(slotW-size)/2,upper=top+y*ch;Drawable surface=Ui.iconSurface(getContext(),item.folder());surface.setBounds(Math.round(left),Math.round(upper),Math.round(left+size),Math.round(upper+size));surface.draw(canvas);Drawable icon=catalog.icon(item);if(icon==null)icon=new IconTile.BuiltinIcon(item.key);Rect old=icon.copyBounds();int inset=Ui.iconShell(getContext(),item.folder())?Math.round(size*.12f):0;icon.setBounds(Math.round(left)+inset,Math.round(upper)+inset,Math.round(left+size)-inset,Math.round(upper+size)-inset);icon.draw(canvas);icon.setBounds(old);if(surface instanceof IconShellDrawable)((IconShellDrawable)surface).drawCover(canvas);if(store.preferences.getBoolean("desktop_labels",true)){paint.setColor(Ui.TEXT);paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(Math.min(cw/8,8*d));Ui.drawMenuLabel(canvas,item.label,left+size/2,upper+size+1,slotW-2,slotH-size-2,paint.getTextSize(),Ui.TEXT);}}
            paint.setShader(new LinearGradient(0,0,w,h,new int[]{0x305DDDFF,0x00283959,0x143BB7E8},null,Shader.TileMode.CLAMP));canvas.drawRect(0,0,w,h,paint);paint.setShader(null);canvas.restoreToCount(saved);
        }
    }
}
