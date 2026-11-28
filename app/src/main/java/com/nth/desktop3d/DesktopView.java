package com.nth.desktop3d;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import java.util.ArrayList;
import java.util.List;

/** Accessible shortcut planes, with bounded physics and native inverse-transform input. */
@android.annotation.SuppressLint("ViewConstructor") // Requires the canonical layout and launcher action host.
final class DesktopView extends FrameLayout {
    interface Host { DockView folderDock();void open(LauncherStore.Item item);void menu(LauncherStore.Item item);void backgroundMenu();void pageChanged();void ripple(float x,float y);void startMenu();boolean feed();void configureWidget(int id);void gesture(int action);void assignedGesture(String id);boolean startItemDrag(View tile,LauncherStore.Item item);default CrystalCards.Host cardHost(){return null;}default void moveCard(LauncherStore.Item item){}default boolean startSizedDrag(View view,LauncherStore.Item item,float x,float y){return startItemDrag(view,item);} }
    private final LauncherStore store;
    private final AppCatalog catalog;
    private final LauncherWidgetHost widgetHost;
    private final android.appwidget.AppWidgetManager widgetManager;
    private final Host host;
    private final FrameLayout stage;
    private final List<Body> bodies=new ArrayList<>();
    private final java.util.Map<String,DesktopCardView> liveCards=new java.util.LinkedHashMap<>();private final java.util.Map<String,LauncherStore.Item> appTiles=new java.util.LinkedHashMap<>();private boolean foreground;private long lastInteraction;
    private String cardKey(String id){return "card:"+id;}
    private boolean hasCards(){for(LauncherStore.Item item:store.pages.get(store.page))if(item.sized())return true;return false;}
    void foreground(boolean value){foreground=value;for(DesktopCardView card:liveCards.values())card.active(value&&!modal);}
    void refreshCards(){for(DesktopCardView card:liveCards.values())card.refresh();}
    void disposeCards(){for(DesktopCardView card:liveCards.values())card.dispose();liveCards.clear();}
    boolean idleForShuffle(){return !touching&&!animating&&dragId==null&&(workspace==null||!workspace.resizing())&&android.os.SystemClock.uptimeMillis()-lastInteraction>5000;}
    private ScrollView scroller;
    private WorkspaceFrame workspace;
    private final java.util.Map<String,View> cellViews=new java.util.LinkedHashMap<>();
    private final java.util.Map<Integer,android.appwidget.AppWidgetProviderInfo> providers=new java.util.HashMap<>();
    private java.util.List<DesktopGrid.Cell> cells=new ArrayList<>(),originalPlan,previewPlan;
    private DesktopGrid.Cell dragStart;
    private String dragId,pendingRevealItem;
    private long lastBackgroundTap;
    private int columns,rows,visibleRows,cw,ch,originRow;
    private int renderedPage=-1,pendingRevealId=-1;
    private java.util.List<DesktopGrid.Cell> obstaclePlan;
    private float[][] widgetObstacles=new float[0][];

    private boolean gravity(){return store.mode==1&&!reduced&&!folderPattern()&&!AutoGrid.active(store,store.page);}
    private String widgetKey(int id){return "widget:"+id;}
    private int top(){return Ui.dp(getContext(),24);}

    private float downX,downY,tiltX,tiltY;
    private final float gestureSlop;
    private android.view.VelocityTracker swipeVelocity;
    private boolean swiping,animating,touching,modal,reduced,powerSave,held,verticalGesture,startedOnItem;
    private boolean pinching,pinchWanted,doubleArmed;private float pinchDistance,pinchAngle,pinchX,pinchY;private String multiGesture;
    private ValueAnimator animator;
    private int width,height;
    private final Runnable backgroundHold;
    private static final class Body {
        final IconTile tile;final LauncherStore.Item item;
        float x,y,vx,vy,rotation;
        Body(IconTile tile,LauncherStore.Item item){this.tile=tile;this.item=item;}
    }
    DesktopView(Context c,LauncherStore store,AppCatalog catalog,Host host,LauncherWidgetHost widgetHost,android.appwidget.AppWidgetManager widgetManager) {
        super(c);gestureSlop=Ui.dp(c,55);this.store=store;this.catalog=catalog;this.host=host;this.widgetHost=widgetHost;this.widgetManager=widgetManager;setClipChildren(false);setClipToPadding(false);
        backgroundHold=()->{if(!swiping&&!verticalGesture&&touching&&!modal){held=true;this.host.backgroundMenu();}};
        stage=new FrameLayout(c);stage.setClipChildren(false);stage.setClipToPadding(false);stage.setCameraDistance(Ui.dp(c,2200));
        addView(stage,new LayoutParams(-1,-1));setFocusable(false);
    }
    java.util.List<android.graphics.RectF> backdropRects(View target){
        java.util.List<android.graphics.RectF> boxes=new ArrayList<>();android.graphics.Rect visible=new android.graphics.Rect();if(!getGlobalVisibleRect(visible))return boxes;int[] origin=new int[2];target.getLocationOnScreen(origin);float sx=Math.max(.1f,target.getScaleX()),sy=Math.max(.1f,target.getScaleY());
        for(View view:cellViews.values()){if(view.getVisibility()!=View.VISIBLE||view.getAlpha()<.1f)continue;android.graphics.Rect rect=new android.graphics.Rect();if(view.getGlobalVisibleRect(rect)&&rect.intersect(visible))boxes.add(new android.graphics.RectF((rect.left-origin[0])/sx,(rect.top-origin[1])/sy,(rect.right-origin[0])/sx,(rect.bottom-origin[1])/sy));}
        return boxes;
    }
    void configure(boolean reduced,boolean powerSave){this.reduced=reduced;this.powerSave=powerSave;for(DesktopCardView card:liveCards.values())card.tilt(tiltX,tiltY,reduced||powerSave);if(reduced||powerSave)for(Body b:bodies)b.tile.light(0,0);}
    void tilt(float x,float y){tiltX=x;tiltY=y;for(DesktopCardView card:liveCards.values())card.tilt(x,y,reduced||powerSave);for(Body b:bodies)b.tile.light(reduced||powerSave?0:x,reduced||powerSave?0:y);}
    void setModal(boolean v){modal=v;foreground(foreground);if(v){clearSelection();touching=false;removeCallbacks(backgroundHold);}}
    void rebuild(){
        if(renderedPage!=store.page)pendingRevealItem=null;
        int previousScroll=renderedPage==store.page&&scroller!=null?scroller.getScrollY():0;renderedPage=store.page;
        clearSelection();if(animator!=null)animator.cancel();animating=false;stage.animate().cancel();resetTransform();
        disposeCards();stage.removeAllViews();bodies.clear();appTiles.clear();cellViews.clear();providers.clear();cells=new ArrayList<>();
        widgetHost.releaseViews();
        workspace=new WorkspaceFrame(getContext());
        workspace.addOnLayoutChangeListener((v,l,t,r,b,oldL,oldT,oldR,oldB)->{if(pendingRevealId>=0||pendingRevealItem!=null)post(this::revealPendingWidget);});
        if(!gravity()){
            scroller=new ScrollView(getContext());scroller.setFillViewport(true);scroller.setClipToPadding(false);scroller.setVerticalScrollBarEnabled(false);
            scroller.addView(workspace,new ScrollView.LayoutParams(-1,-2));stage.addView(scroller,new LayoutParams(-1,-1));
        }else{scroller=null;stage.addView(workspace,new LayoutParams(-1,-1));}
        int visible=0;
        for(LauncherStore.Item item:store.pages.get(store.page)){
            if(item.sized())continue;
            if(gravity()&&visible++>=18)break;
            AppCatalog.Entry entry=catalog.find(item.key);
            IconTile tile=new IconTile(getContext(),item.label,catalog.icon(item),item.key);tile.setTag("shortcut:"+item.id);tile.appearance(store.preferences,"desktop");
            tile.setOnClickListener(v->host.open(item));tile.setOnLongClickListener(v->{host.menu(item);return true;});
            if(gravity())tile.physicsStyle();
            Body body=new Body(tile,item);bodies.add(body);cellViews.put(item.id,tile);
            workspace.addView(tile,new LayoutParams(Ui.dp(getContext(),84),Ui.dp(getContext(),112)));installDrag(body);
        }
        for(int id:widgetIds()){
            android.appwidget.AppWidgetProviderInfo info=widgetManager.getAppWidgetInfo(id);providers.put(id,info);
            View view;
            try{
                if(info==null)throw new IllegalStateException("Widget provider is unavailable");
                LauncherWidgetView widget=(LauncherWidgetView)widgetHost.createView(getContext(),id,info);
                widget.padding(store.preferences.getBoolean("widget_padding_"+id,false));
                widget.setGestures(new LauncherWidgetView.Gestures(){
                    public void start(){startDrag(widgetKey(id));}
                    public void move(float dx,float dy){previewDrag(dx,dy);}
                    public void end(boolean cancel){finishDrag(cancel);}
                    public void menu(){showWidgetMenu(widget,id,info);}
                });
                widget.setContentDescription(info.loadLabel(getContext().getPackageManager())+" widget");view=widget;
            }catch(RuntimeException error){
                android.util.Log.e("NthWidgets","Cannot display widget "+id,error);
                android.widget.TextView placeholder=Ui.text(getContext(),"Widget unavailable\nHold to retry or remove",14,0xFFEAF8FF);
                placeholder.setGravity(android.view.Gravity.CENTER);placeholder.setBackground(Ui.satin(getContext(),0xB82B3A50,0xB8111D31,14));
                placeholder.setOnLongClickListener(v->{showWidgetMenu(placeholder,id,null);return true;});view=placeholder;
            }
            view.setTag(widgetKey(id));cellViews.put(widgetKey(id),view);workspace.addView(view,new LayoutParams(1,1));
        }
        for(LauncherStore.Item item:store.pages.get(store.page))if(item.card()){
            String key=cardKey(item.id);DesktopCardView card=new DesktopCardView((android.app.Activity)getContext(),store,item,host.cardHost(),(v,x,y)->host.startSizedDrag(v,item,x,y),()->showCardMenu(item));liveCards.put(key,card);cellViews.put(key,card);workspace.addView(card,new LayoutParams(1,1));card.active(foreground&&!modal);
        }
        for(LauncherStore.Item item:store.pages.get(store.page))if(item.appTile()){
            HoldDragFrame surface=new HoldDragFrame(getContext(),(v,x,y)->host.startSizedDrag(v,item,x,y),()->host.menu(item));surface.setTag("app-tile:"+item.id);surface.setContentDescription(item.label+" resizable app tile. Hold to move or resize.");surface.setCameraDistance(Ui.dp(getContext(),2400));IconTile icon=new IconTile(getContext(),item.label,catalog.icon(item),item.key);icon.appearance(store.preferences,"desktop");icon.setOnClickListener(v->host.open(item));icon.setLongClickable(false);surface.addView(icon,new LayoutParams(-1,-1));appTiles.put(item.id,item);cellViews.put(item.id,surface);workspace.addView(surface,new LayoutParams(1,1));
        }
        updateLayout();post(()->{updateLayout();if(scroller!=null&&pendingRevealId<0&&pendingRevealItem==null)scroller.scrollTo(0,previousScroll);revealPendingWidget();});
    }
    private java.util.List<Integer> widgetIds(){
        java.util.List<Integer> result=new ArrayList<>();
        for(String raw:store.preferences.getString("widget_ids_page_"+store.page,"").split(",")){
            try{int id=Integer.parseInt(raw);if(id>=0&&!result.contains(id))result.add(id);}catch(NumberFormatException ignored){}
        }
        return result;
    }
    private boolean folderPattern(){return store.preferences.getBoolean("folder_pattern_page_"+store.page,false);}
    private int gridColumns(){if(folderPattern())return 5;return Math.max(3,Math.min(12,AutoGrid.value(store,"grid_columns",4)));}
    int visibleGridRows(){return Math.max(1,Math.min(12,visibleRows));}
    private boolean subgrid(){return store.preferences.getBoolean("grid_subgrid",true);}
    private int manualRows(){return store.preferences.getInt("grid_rows",0);}
    private boolean countedGrid(){return manualRows()>0&&!AutoGrid.active(store,store.page)&&!folderPattern();}
    private int cellHeight(){
        if(AutoGrid.active(store,store.page))return Ui.dp(getContext(),AutoGrid.value(store,"grid_row_dp",112));
        // Icon size changes its drawing, never the grid's row pitch or saved coordinates.
        if(folderPattern())return Math.max(Ui.dp(getContext(),100),(Math.max(height,getHeight())-top()-Ui.dp(getContext(),12))/10);
        if(manualRows()>0)return Math.max(1,(height-top()-Ui.dp(getContext(),12))/manualRows());
        return Ui.dp(getContext(),AutoGrid.value(store,"grid_row_dp",112));
    }
    private int gridTop(){return top()-originRow*ch;}
    private android.graphics.RectF rectangle(DesktopGrid.Cell cell){
        return new android.graphics.RectF(cell.left()*width/columns,gridTop()+cell.top()*ch,(cell.left()+cell.w)*width/columns,gridTop()+(cell.top()+cell.h)*ch);
    }
    private int span(int pixels,int cell){return Math.max(1,(int)Math.ceil(pixels/(double)Math.max(1,cell)));}
    int[] widgetSpan(android.appwidget.AppWidgetProviderInfo info){
        android.graphics.Rect padding=android.appwidget.AppWidgetHostView.getDefaultPaddingForWidget(getContext(),info.provider,null);
        int w=span(info.minWidth+padding.left+padding.right,Math.max(1,(width>0?width:getResources().getDisplayMetrics().widthPixels)/gridColumns()));
        int h=span(info.minHeight+padding.top+padding.bottom,cellHeight());
        if(android.os.Build.VERSION.SDK_INT>=31){if(info.targetCellWidth>0)w=info.targetCellWidth;if(info.targetCellHeight>0)h=info.targetCellHeight;}
        return new int[]{Math.max(1,Math.min(gridColumns(),w)),Math.max(1,Math.min(12,h))};
    }
    FittedGrid sortedLayout(int count){return AutoGrid.fit(getContext(),store.preferences,Math.max(1,getWidth()),Math.max(1,getHeight()),count);}
    private void freezeAutoGrid(){if(!AutoGrid.active(store,store.page))return;AutoGrid.manual(store,"grid_columns",Math.max(3,AutoGrid.value(store,"grid_columns",4)));}
    private void restoreCells(){
        if(AutoGrid.legacy(store)&&widgetIds().isEmpty()&&!hasCards())AutoGrid.enable(store,store.page,sortedLayout(bodies.size()),getContext());
        if(AutoGrid.active(store,store.page)&&(!widgetIds().isEmpty()||hasCards()))freezeAutoGrid();
        boolean automatic=AutoGrid.active(store,store.page);
        if(automatic){FittedGrid fit=sortedLayout(bodies.size());AutoGrid.metrics(store,fit.columns,Math.round(fit.pitch/getResources().getDisplayMetrics().density));}
        columns=gridColumns();cw=Math.max(1,width/columns);ch=cellHeight();visibleRows=countedGrid()?manualRows():Math.max(1,(height-top()-Ui.dp(getContext(),12))/ch);
        java.util.List<DesktopGrid.Cell> desired=new ArrayList<>();int area=0,maxSavedRow=visibleRows,index=0;
        java.util.Set<String> unplaced=new java.util.HashSet<>();
        for(int id:widgetIds()){
            android.appwidget.AppWidgetProviderInfo info=providers.get(id);
            android.graphics.Rect padding=info==null?new android.graphics.Rect():android.appwidget.AppWidgetHostView.getDefaultPaddingForWidget(getContext(),info.provider,null);
            int defaultW=info==null?2:span(info.minWidth+padding.left+padding.right,cw);
            int defaultH=info==null?1:span(info.minHeight+padding.top+padding.bottom,ch);
            if(android.os.Build.VERSION.SDK_INT>=31&&info!=null){if(info.targetCellWidth>0)defaultW=info.targetCellWidth;if(info.targetCellHeight>0)defaultH=info.targetCellHeight;}
            int w=store.preferences.getInt("widget_span_x_"+id,store.preferences.contains("widget_width_"+id)?span(store.preferences.getInt("widget_width_"+id,0),cw):defaultW);
            int h=store.preferences.getInt("widget_span_y_"+id,store.preferences.contains("widget_height_"+id)?span(store.preferences.getInt("widget_height_"+id,0),ch):defaultH);
            w=Math.max(1,Math.min(columns,w));h=Math.max(1,Math.min(12,h));
            int x=store.preferences.getInt("widget_cell_x_"+id,Math.round(store.preferences.getInt("widget_left_"+id,0)/(float)cw));
            int y=store.preferences.getInt("widget_cell_y_"+id,Math.round((store.preferences.getInt("widget_top_"+id,top())-top())/(float)ch));
            x=Math.max(0,Math.min(columns-w,x));y=Math.max(0,Math.min(120-h,y));
            desired.add(new DesktopGrid.Cell(widgetKey(id),true,x,y,w,h,subgrid()?store.preferences.getInt("widget_half_x_"+id,0):0,subgrid()?store.preferences.getInt("widget_half_y_"+id,0):0));area+=w*h;maxSavedRow=Math.max(maxSavedRow,y+h);
            if(!store.preferences.contains("widget_cell_x_"+id)&&!store.preferences.contains("widget_left_"+id))unplaced.add(widgetKey(id));
        }
        for(LauncherStore.Item item:store.pages.get(store.page))if(item.card()){
            int w=Math.max(2,Math.min(columns,item.cardWidth)),h=Math.max(2,Math.min(12,item.cardHeight)),x=Math.max(0,Math.min(columns-w,item.cellX)),y=Math.max(0,Math.min(120-h,item.cellY));String key=cardKey(item.id);desired.add(new DesktopGrid.Cell(key,true,x,y,w,h,subgrid()&&item.cellX>=0?item.halfX:0,subgrid()&&item.cellY>=0?item.halfY:0));area+=w*h;maxSavedRow=Math.max(maxSavedRow,y+h);if(item.cellX<0)unplaced.add(key);
        }
        for(LauncherStore.Item item:appTiles.values()){
            int w=Math.max(1,Math.min(columns,item.appWidth)),h=Math.max(1,Math.min(12,item.appHeight)),x=Math.max(0,Math.min(columns-w,item.cellX)),y=Math.max(0,Math.min(120-h,item.cellY));desired.add(new DesktopGrid.Cell(item.id,true,x,y,w,h,subgrid()&&item.cellX>=0?item.halfX:0,subgrid()&&item.cellY>=0?item.halfY:0));area+=w*h;maxSavedRow=Math.max(maxSavedRow,y+h);if(item.cellX<0)unplaced.add(item.id);
        }
        for(Body body:bodies){
            LauncherStore.Item item=body.item;
            int x=automatic?index%columns:item.cellX>=0?item.cellX:item.x<0?index%columns:Math.round(item.x*Math.max(0,width-Ui.dp(getContext(),84))/cw);
            int y=automatic?index/columns:item.cellY>=0?item.cellY:item.y<0?index/columns:Math.round((item.y*Math.max(0,height-Ui.dp(getContext(),112))-top())/ch);
            x=Math.max(0,Math.min(columns-1,x));y=Math.max(0,Math.min(119,y));
            desired.add(new DesktopGrid.Cell(item.id,false,x,y,1,1,subgrid()&&!automatic&&item.cellX>=0?item.halfX:0,subgrid()&&!automatic&&item.cellY>=0?item.halfY:0));area++;maxSavedRow=Math.max(maxSavedRow,y+1);index++;
        }
        for(DesktopGrid.Cell cell:desired)maxSavedRow=Math.max(maxSavedRow,(int)Math.ceil(cell.top())+cell.h);
        // Prefer a genuinely vacant visible rectangle before moving any existing shortcuts.
        for(int i=0;i<desired.size();i++)if(unplaced.contains(desired.get(i).id)){
            java.util.List<DesktopGrid.Cell> occupied=new ArrayList<>(desired);DesktopGrid.Cell fresh=occupied.remove(i);
            DesktopGrid.Cell vacant=DesktopGrid.nearest(fresh,occupied,columns,visibleRows,subgrid());
            if(vacant!=null)desired.set(i,vacant);
        }
        rows=Math.max(maxSavedRow,Math.max(visibleRows,(area+columns-1)/columns));
        cells=DesktopGrid.restore(desired,columns,rows,subgrid());
        // Legacy dense layouts may need additional scrollable rows; never stack or discard items.
        while(cells==null&&rows<120)cells=DesktopGrid.restore(desired,columns,++rows,subgrid());
        if(cells==null)throw new IllegalStateException("Desktop layout exceeds safe capacity");
        // The decorative empty rows of the initial pattern need not consume a short landscape screen.
        originRow=0;if(folderPattern()&&getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE&&!cells.isEmpty()){originRow=60;for(DesktopGrid.Cell cell:cells)originRow=Math.min(originRow,cell.y);}
        if(automatic)AutoGrid.metrics(store,columns,Math.round(ch/getResources().getDisplayMetrics().density));
        workspace.metrics(columns,ch,gridTop(),subgrid());
        updateWorkspaceHeight();
        positionCells(cells,!automatic);
    }
    private void updateWorkspaceHeight(){
        if(scroller!=null){
            // ScrollView measures its child with an unspecified height; translated cells
            // do not increase FrameLayout's desired size. Report the complete grid.
            int contentHeight=Math.max(height,gridTop()+rows*ch+Ui.dp(getContext(),12)+(AutoGrid.active(store,store.page)||countedGrid()?0:Math.max(0,(IconTile.desktopRowHeight(getContext(),store.preferences)-ch+1)/2)));workspace.setMinimumHeight(contentHeight);
            android.view.ViewGroup.LayoutParams lp=workspace.getLayoutParams();if(lp.height!=contentHeight){lp.height=contentHeight;workspace.setLayoutParams(lp);}
        }
    }
    private java.util.List<DesktopGrid.Cell> planMove(java.util.List<DesktopGrid.Cell> before,DesktopGrid.Cell target){
        return DesktopGrid.move(before,target,columns,rows,subgrid(),scroller==null?rows:120);
    }
    private void positionCells(java.util.List<DesktopGrid.Cell> plan,boolean save){
        android.content.SharedPreferences.Editor editor=save?store.preferences.edit():null;
        for(DesktopGrid.Cell cell:plan){
            View view=cellViews.get(cell.id);if(view==null)continue;
            android.graphics.RectF bounds=rectangle(cell);
            if(cell.widget){
                LayoutParams lp=(LayoutParams)view.getLayoutParams();int w=Math.round(bounds.width()),h=Math.round(bounds.height());
                if(lp.width!=w||lp.height!=h){lp.width=w;lp.height=h;view.setLayoutParams(lp);}
                view.setTranslationX(bounds.left);view.setTranslationY(bounds.top);
                if(save&&liveCards.containsKey(cell.id)){LauncherStore.Item item=liveCards.get(cell.id).item;item.place(cell);item.cardWidth=cell.w;item.cardHeight=cell.h;}
                else if(appTiles.containsKey(cell.id)){LauncherStore.Item item=appTiles.get(cell.id);((IconTile)((HoldDragFrame)view).getChildAt(0)).fitAppTile(w,h);if(save){item.place(cell);item.appWidth=cell.w;item.appHeight=cell.h;}}
                else if(save){int id=Integer.parseInt(cell.id.substring(7));editor.putInt("widget_cell_x_"+id,cell.x).putInt("widget_cell_y_"+id,cell.y).putInt("widget_half_x_"+id,cell.halfX).putInt("widget_half_y_"+id,cell.halfY).putInt("widget_span_x_"+id,cell.w).putInt("widget_span_y_"+id,cell.h).putInt("widget_left_"+id,Math.round(bounds.left)).putInt("widget_top_"+id,Math.round(bounds.top)).putInt("widget_width_"+id,w).putInt("widget_height_"+id,h);}
            }else{
                if(!gravity()){
                    LayoutParams lp=(LayoutParams)view.getLayoutParams();int w=Math.min(Ui.dp(getContext(),84),Math.round(bounds.width())),h=countedGrid()?ch:Math.max(ch,IconTile.desktopRowHeight(getContext(),store.preferences));
                    if(lp.width!=w||lp.height!=h){lp.width=w;lp.height=h;view.setLayoutParams(lp);}
                    ((IconTile)view).fitCell(w,h,countedGrid());
                    float x=bounds.left+(bounds.width()-w)/2,y=bounds.top+(ch-h)/2f;
                    view.setTranslationX(x);view.setTranslationY(y);
                    for(Body body:bodies)if(body.item.id.equals(cell.id)){body.x=x;body.y=y;break;}
                }
                if(save)for(Body body:bodies)if(body.item.id.equals(cell.id)){body.item.place(cell);break;}
            }
        }
        if(save){
            int previousRows=rows;
            for(DesktopGrid.Cell cell:plan)rows=Math.max(rows,(int)Math.ceil(cell.top()+cell.h));
            if(rows>previousRows)updateWorkspaceHeight();
            editor.apply();store.save();
        }
    }
    private void startDrag(String id){
        if(cells.isEmpty()||store.preferences.getBoolean("lock_layout",false))return;
        freezeAutoGrid();workspace.select(null,null);dragId=id;dragStart=DesktopGrid.find(cells,id);originalPlan=new ArrayList<>(cells);previewPlan=new ArrayList<>(cells);
        View view=cellViews.get(id);if(view!=null){view.setElevation(Ui.dp(getContext(),24));view.setAlpha(.86f);}
        workspace.preview(dragStart==null?null:rectangle(dragStart),true);workspace.requestDisallowInterceptTouchEvent(true);
    }
    private void previewDrag(float dx,float dy){
        if(dragStart==null)return;
        DesktopGrid.Cell target=dragStart.snap(dragStart.left()+dx*columns/width,dragStart.top()+dy/ch,subgrid());
        previewPlan=planMove(originalPlan,target);
        if(previewPlan==null&&!dragStart.widget){
            java.util.List<DesktopGrid.Cell> others=new ArrayList<>();for(DesktopGrid.Cell cell:originalPlan)if(!cell.id.equals(dragId))others.add(cell);
            DesktopGrid.Cell nearest=DesktopGrid.nearest(target,others,columns,rows,subgrid());
            if(nearest!=null){target=nearest;previewPlan=planMove(originalPlan,target);}
        }
        positionCells(previewPlan==null?originalPlan:previewPlan,false);workspace.preview(rectangle(target),previewPlan!=null);
        View view=cellViews.get(dragId);android.graphics.RectF original=rectangle(dragStart);
        if(view!=null){view.setTranslationX(original.left+dx+(dragStart.widget?0:(original.width()-view.getLayoutParams().width)/2));view.setTranslationY(original.top+dy+(dragStart.widget?0:(ch-view.getLayoutParams().height)/2f));}
    }
    private void finishDrag(boolean cancel){
        if(originalPlan==null)return;
        boolean valid=!cancel&&previewPlan!=null;
        cells=valid?previewPlan:originalPlan;positionCells(cells,valid);
        View view=cellViews.get(dragId);if(view!=null){view.setAlpha(1);view.setElevation(view instanceof DesktopCardView&&new CrystalPreferences(getContext()).shadows()?Ui.dp(getContext(),9):0);}
        workspace.preview(null,true);if(!cancel&&!valid)android.widget.Toast.makeText(getContext(),"That space is occupied",android.widget.Toast.LENGTH_SHORT).show();
        originalPlan=previewPlan=null;dragStart=null;dragId=null;workspace.requestDisallowInterceptTouchEvent(false);
    }
    void dragPage(int page){savePositions();store.page=Math.max(0,Math.min(store.pageCount()-1,page));rebuild();host.pageChanged();}
    int[] sizedPixels(LauncherStore.Item item){if(!item.sized())return null;int minimum=item.card()?2:1;if(columns<minimum||visibleRows<minimum)return null;return new int[]{Math.min(columns,item.spanX())*cw,Math.min(visibleRows,item.spanY())*ch};}
    boolean dragPoint(float x,float y){return x>=0&&x<width&&y>=0&&y<height;}
    private DesktopGrid.Cell externalTarget(LauncherStore.Item item,float x,float y){
        if(workspace==null||columns<=0||(!item.sized()&&!dragPoint(x,y)))return null;
        float scroll=scroller==null?0:scroller.getScrollY();int w=item.sized()?Math.min(columns,item.spanX()):1,h=item.sized()?Math.min(visibleRows,item.spanY()):1,minimum=item.card()?2:1;if(w<minimum||h<minimum)return null;
        float left=x*columns/width-(item.sized()?0:.5f);
        float top=(y+scroll-gridTop())/ch-(item.sized()?0:.5f);
        int limit=item.sized()?visibleRows:Math.max(rows,visibleRows);
        String id=item.card()?cardKey(item.id):item.id;
        DesktopGrid.Cell desired=new DesktopGrid.Cell(id,item.sized(),0,0,w,h).snap(
                Math.max(0,Math.min(columns-w,left)),Math.max(0,Math.min(limit-h,top)),subgrid());
        java.util.List<DesktopGrid.Cell> occupied=new ArrayList<>();
        for(DesktopGrid.Cell cell:cells)if(!cell.id.equals(id))occupied.add(cell);
        return DesktopGrid.nearest(desired,occupied,columns,limit,subgrid());
    }
    void previewExternal(LauncherStore.Item item,float x,float y){
        if(workspace==null)return;
        LauncherStore.Item folder=dropFolder(item,x,y);
        DesktopGrid.Cell target=folder==null?externalTarget(item,x,y):DesktopGrid.find(cells,folder.id);
        workspace.preview(target==null?null:rectangle(target),target!=null);
    }
    void clearExternal(){if(workspace!=null)workspace.preview(null,true);}
    boolean placeSized(LauncherStore.Item item,float x,float y){
        if(!item.sized()||store.preferences.getBoolean("lock_layout",false)||visibleRows<(item.card()?2:1))return false;
        boolean duplicate=false;if(item.card())for(LauncherStore.Item existing:store.pages.get(store.page))if(existing!=item&&existing.key.equals(item.key))duplicate=true;
        DesktopGrid.Cell target=duplicate||store.pages.get(store.page).size()>=60&&!store.pages.get(store.page).contains(item)?null:externalTarget(item,x,y);int previous=store.page,created=-1;
        if(target==null){created=store.appendPage();if(created<0)return false;store.page=created;rebuild();target=externalTarget(item,0,top());if(target==null){store.page=previous;store.removeEmptyPage(created);rebuild();return false;}}
        freezeAutoGrid();for(java.util.List<LauncherStore.Item> page:store.pages)page.remove(item);store.pages.get(store.page).add(item);item.place(target);item.spans(target.w,target.h);item.x=item.y=-1;store.save();rebuild();host.pageChanged();revealItem(item.card()?cardKey(item.id):item.id);if(created>=0)android.widget.Toast.makeText(getContext(),"Created Desktop "+(created+1)+" for "+item.label,android.widget.Toast.LENGTH_SHORT).show();return true;
    }
    boolean dropExternal(LauncherStore.Item item,float x,float y){
        if(item.sized())return placeSized(item,x,y);
        if(store.preferences.getBoolean("lock_layout",false))return false;
        freezeAutoGrid();
        if(!item.folder()){
            LauncherStore.Item folder=dropFolder(item,x,y);
            if(folder!=null){for(LauncherStore.Item child:folder.children)if(child.key.equals(item.key))return false;if(folder.children.size()>=1000)return false;folder.children.add(item.copy());for(java.util.List<LauncherStore.Item> page:store.pages)page.remove(item);store.save();rebuild();return true;}
            for(LauncherStore.Item existing:store.pages.get(store.page))if(!existing.folder()&&existing.key.equals(item.key)){item=existing;break;}
        }
        DesktopGrid.Cell target=externalTarget(item,x,y);if(target==null)return false;
        if(!store.pages.get(store.page).contains(item)&&store.pages.get(store.page).size()>=60)return false;
        for(java.util.List<LauncherStore.Item> page:store.pages)page.remove(item);store.pages.get(store.page).add(item);item.place(target);item.x=item.y=-1;store.save();rebuild();return true;
    }
    private LauncherStore.Item dropFolder(LauncherStore.Item item,float x,float y){
        if(item.sized()||item.folder()||!dragPoint(x,y))return null;
        float contentY=y+(scroller==null?0:scroller.getScrollY());
        for(LauncherStore.Item folder:store.pages.get(store.page))if(folder.folder()){
            DesktopGrid.Cell cell=DesktopGrid.find(cells,folder.id);
            if(cell==null)continue;
            android.graphics.RectF bounds=rectangle(cell);
            // Leave the half-step beside a folder available as a placement target.
            if(subgrid())bounds.inset(bounds.width()*.22f,bounds.height()*.22f);
            if(bounds.contains(x,contentY))return folder;
        }
        return null;
    }
    boolean revealWidget(int id){
        View view=cellViews.get(widgetKey(id));if(!(view instanceof LauncherWidgetView))return false;
        pendingRevealId=id;post(this::revealPendingWidget);return true;
    }
    void revealItem(String id){pendingRevealItem=id;post(this::revealPendingWidget);}
    private void revealPendingWidget(){
        if(pendingRevealItem!=null){View item=cellViews.get(pendingRevealItem);if(item!=null&&item.getWidth()>0&&item.getHeight()>0&&DesktopGrid.find(cells,pendingRevealItem)!=null){if(scroller!=null)scroller.scrollTo(0,Math.max(0,Math.round(item.getTranslationY())-top()));pendingRevealItem=null;}}
        if(pendingRevealId<0)return;View view=cellViews.get(widgetKey(pendingRevealId));
        if(view==null||view.getWidth()<=0||view.getHeight()<=0||DesktopGrid.find(cells,widgetKey(pendingRevealId))==null)return;
        int id=pendingRevealId;pendingRevealId=-1;
        if(scroller!=null)scroller.scrollTo(0,Math.max(0,Math.round(view.getTranslationY())-top()));beginResize(id);
    }
    private void showWidgetMenu(View widget,int id,android.appwidget.AppWidgetProviderInfo info){
        java.util.List<String> actions=new ArrayList<>();
        if(info!=null&&info.resizeMode!=android.appwidget.AppWidgetProviderInfo.RESIZE_NONE)actions.add("Resize");
        if(info!=null&&info.configure!=null)actions.add("Widget settings");
        if(info!=null)actions.add("App info");else actions.add("Retry");
        actions.add("Padding");
        actions.add("Remove");
        Ui.themeDialog(new android.app.AlertDialog.Builder(getContext()).setTitle("Widget actions").setItems(actions.toArray(new String[0]),(dialog,which)->{
            switch(actions.get(which)){
                case "Resize":beginResize(id);break;
                case "Padding":boolean padding=!store.preferences.getBoolean("widget_padding_"+id,false);store.preferences.edit().putBoolean("widget_padding_"+id,padding).apply();if(widget instanceof LauncherWidgetView)((LauncherWidgetView)widget).padding(padding);beginResize(id);break;
                case "Widget settings":host.configureWidget(id);break;
                case "App info":getContext().startActivity(new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+info.provider.getPackageName())));break;
                case "Retry":rebuild();break;
                case "Remove":
                    java.util.List<String> kept=new ArrayList<>();for(int other:widgetIds())if(other!=id)kept.add(String.valueOf(other));
                    android.content.SharedPreferences.Editor edit=store.preferences.edit().putString("widget_ids_page_"+store.page,android.text.TextUtils.join(",",kept));
                    for(String prefix:new String[]{"widget_cell_x_","widget_cell_y_","widget_half_x_","widget_half_y_","widget_span_x_","widget_span_y_","widget_left_","widget_top_","widget_width_","widget_height_","widget_padding_"})edit.remove(prefix+id);
                    edit.apply();widgetHost.deleteAppWidgetId(id);rebuild();break;
            }
        }).setNegativeButton("Close",null).create());
    }
    private void beginResize(int id){
        if(store.preferences.getBoolean("lock_layout",false))return;
        android.appwidget.AppWidgetProviderInfo info=providers.get(id);DesktopGrid.Cell selected=DesktopGrid.find(cells,widgetKey(id));
        if(info==null||selected==null||info.resizeMode==android.appwidget.AppWidgetProviderInfo.RESIZE_NONE)return;
        workspace.axes(info.resizeMode);workspace.select(rectangle(selected),new WorkspaceFrame.Resize(){
            int edge;DesktopGrid.Cell initial;java.util.List<DesktopGrid.Cell> before,plan;
            public void start(int edge){this.edge=edge;initial=DesktopGrid.find(cells,widgetKey(id));before=new ArrayList<>(cells);plan=before;}
            public void move(float dx,float dy){
                int deltaX=Math.round(dx/cw),deltaY=Math.round(dy/ch),x=initial.x,y=initial.y,w=initial.w,h=initial.h;
                android.graphics.Rect padding=store.preferences.getBoolean("widget_padding_"+id,false)?android.appwidget.AppWidgetHostView.getDefaultPaddingForWidget(getContext(),info.provider,null):new android.graphics.Rect();
                int minW=Math.min(columns,span(Math.max(1,info.minResizeWidth>0?Math.min(info.minWidth,info.minResizeWidth):info.minWidth)+padding.left+padding.right,cw));
                int minH=Math.min(12,span(Math.max(1,info.minResizeHeight>0?Math.min(info.minHeight,info.minResizeHeight):info.minHeight)+padding.top+padding.bottom,ch));
                int maxW=columns,maxH=Math.max(minH,Math.max(initial.h,visibleRows));
                if(android.os.Build.VERSION.SDK_INT>=31){if(info.maxResizeWidth>=info.minWidth&&info.maxResizeWidth>0)maxW=Math.max(minW,Math.min(columns,info.maxResizeWidth/cw));if(info.maxResizeHeight>=info.minHeight&&info.maxResizeHeight>0)maxH=Math.max(minH,Math.min(visibleRows,info.maxResizeHeight/ch));}
                if((edge&1)!=0){w=Math.max(minW,Math.min(maxW,initial.w-deltaX));x=initial.x+initial.w-w;}
                if((edge&2)!=0)w=Math.max(minW,Math.min(maxW,initial.w+deltaX));
                if((edge&4)!=0){h=Math.max(minH,Math.min(maxH,initial.h-deltaY));y=initial.y+initial.h-h;}
                if((edge&8)!=0)h=Math.max(minH,Math.min(maxH,initial.h+deltaY));
                if(x<0){w+=x;x=0;}if(y<0){h+=y;y=0;}w=Math.min(w,columns-x);h=Math.min(h,rows-y);
                DesktopGrid.Cell target=new DesktopGrid.Cell(widgetKey(id),true,x,y,w,h,initial.halfX,initial.halfY);java.util.List<DesktopGrid.Cell> candidate=planMove(before,target);
                if(candidate!=null&&w>=minW&&h>=minH){plan=candidate;positionCells(plan,false);workspace.select(rectangle(target),this);}workspace.preview(rectangle(target),candidate!=null);
            }
            public void end(boolean cancel){cells=!cancel&&plan!=null?plan:before;positionCells(cells,!cancel&&plan!=null);workspace.preview(null,true);workspace.select(rectangle(DesktopGrid.find(cells,widgetKey(id))),this);}
        });
    }
    private void clearSelection(){
        if(originalPlan!=null)finishDrag(true);
        if(workspace!=null){workspace.preview(null,true);workspace.select(null,null);}
    }
    private int physicsTileHeight(){return Ui.dp(getContext(),98+Math.max(0,getResources().getConfiguration().fontScale-1)*30);}
    private void installDrag(Body body){
        body.tile.setOnTouchListener(new View.OnTouchListener(){
            float sx,sy,bx,by,lastX,lastY;long last;boolean moved,held,cancelledTap;
            private void resetPosition(){body.x=bx;body.y=by;body.vx=body.vy=0;body.tile.setTranslationX(bx);body.tile.setTranslationY(by);}
            final Runnable hold=()->{held=true;body.tile.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);body.tile.getParent().requestDisallowInterceptTouchEvent(true);};
            @Override public boolean onTouch(View v,MotionEvent e){
                switch(e.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:
                        sx=lastX=e.getRawX();sy=lastY=e.getRawY();bx=body.x;by=body.y;last=e.getEventTime();moved=held=cancelledTap=false;v.setPressed(true);v.postDelayed(hold,ViewConfiguration.getLongPressTimeout());return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx=e.getRawX()-sx,dy=e.getRawY()-sy;
                        if(!held&&!gravity()&&Math.hypot(dx,dy)>ViewConfiguration.get(getContext()).getScaledTouchSlop()){cancelledTap=true;v.removeCallbacks(hold);return true;}
                        if(!store.preferences.getBoolean("lock_layout",false)&&(held||gravity())&&Math.hypot(dx,dy)>Ui.dp(getContext(),8)){
                            if(!moved){if(!gravity()){if(!body.item.folder())freezeAutoGrid();moved=host.startItemDrag(v,body.item);if(moved)return true;}else moved=true;}
                            if(!gravity())previewDrag(dx,dy);
                            else{if(body.item.folder()){
                                    DockView dock=host.folderDock();
                                    dock.previewFolder(true,dock.spaceAt(e.getRawX(),e.getRawY()));
                                }
                                body.x=SceneMath.clamp(bx+dx,0,Math.max(0,width-v.getWidth()));body.y=SceneMath.clamp(by+dy,0,Math.max(0,height-v.getHeight()));long dt=Math.max(1,e.getEventTime()-last);body.vx=(e.getRawX()-lastX)*1000/dt;body.vy=(e.getRawY()-lastY)*1000/dt;v.setTranslationX(body.x);v.setTranslationY(body.y);last=e.getEventTime();lastX=e.getRawX();lastY=e.getRawY();}
                        }return true;
                    case MotionEvent.ACTION_UP:
                        v.removeCallbacks(hold);v.setPressed(false);
                        if(moved){if(!gravity())finishDrag(false);else{
                            DockView dock=host.folderDock();
                            int space=body.item.folder()?dock.spaceAt(e.getRawX(),e.getRawY()):-1;
                            dock.previewFolder(false,-1);
                            if(space>=0){
                                if(store.moveFolderToDock(body.item,space))post(()->{rebuild();host.pageChanged();});
                                else {resetPosition();android.widget.Toast.makeText(getContext(),"Choose an empty dock space.",android.widget.Toast.LENGTH_SHORT).show();}
                            }else{savePositions();store.save();}
                        }}
                        else if(held)host.menu(body.item);else if(!cancelledTap)v.performClick();
                        v.getParent().requestDisallowInterceptTouchEvent(false);return true;
                    case MotionEvent.ACTION_CANCEL:
                        v.removeCallbacks(hold);v.setPressed(false);if(moved&&!gravity())finishDrag(true);else if(moved&&body.item.folder()){host.folderDock().previewFolder(false,-1);resetPosition();}v.getParent().requestDisallowInterceptTouchEvent(false);return true;
                    default:return true;
                }
            }
        });
    }
    private void updateLayout(){
        width=getWidth();height=getHeight();if(width==0||height==0||workspace==null)return;
        restoreCells();
        if(gravity()){
            int cols=Math.max(1,width/Ui.dp(getContext(),85)),i=0;int size=Ui.dp(getContext(),78),h=physicsTileHeight();
            for(Body body:bodies){
                LayoutParams lp=(LayoutParams)body.tile.getLayoutParams();lp.width=size;lp.height=h;body.tile.setLayoutParams(lp);
                body.x=SceneMath.clamp(body.item.x<0?(i%cols)*(width/(float)cols)+4:body.item.x*Math.max(0,width-size),0,Math.max(0,width-size));
                body.y=SceneMath.clamp(body.item.y<0?Math.max(0,height-h-(i/cols)*(h+Ui.dp(getContext(),7))):body.item.y*Math.max(0,height-h),0,Math.max(0,height-h));
                avoidWidgets(body);body.tile.setTranslationX(body.x);body.tile.setTranslationY(body.y);i++;
            }
        }
    }
    private void avoidWidgets(Body body){
        if(obstaclePlan!=cells){
            obstaclePlan=cells;java.util.List<float[]> boxes=new ArrayList<>();float padding=Ui.dp(getContext(),12);
            for(DesktopGrid.Cell cell:cells)if(cell.widget){android.graphics.RectF box=rectangle(cell);boxes.add(new float[]{box.left-padding,box.top-padding,box.right+padding,box.bottom+padding});}
            widgetObstacles=boxes.toArray(new float[0][]);
        }
        float w=body.tile.getLayoutParams().width,h=body.tile.getLayoutParams().height;
        body.x=SceneMath.clamp(body.x,0,Math.max(0,width-w));body.y=SceneMath.clamp(body.y,0,Math.max(0,height-h));
        if(!SceneMath.overlapsObstacle(body.x,body.y,w,h,widgetObstacles)){body.tile.setVisibility(View.VISIBLE);return;}
        float[] position=SceneMath.vacantPosition(body.x,body.y,w,h,width,height,widgetObstacles);
        if(position==null){body.tile.setVisibility(View.INVISIBLE);return;} // Still accessible in All shortcuts when widgets cover the entire physics viewport.
        body.tile.setVisibility(View.VISIBLE);body.x=position[0];body.y=position[1];body.vx*= -.35f;body.vy*= -.35f;
    }
    void frame(float dt){
        if(modal||touching||animating)return;
        if(!gravity()){stage.setRotationY(reduced?0:tiltX*store.strength*3);stage.setRotationX(reduced?0:-tiltY*store.strength*2);return;}
        if(powerSave)return;
        float scale=getResources().getDisplayMetrics().density;float time=Math.min(dt,.025f);
        for(Body b:bodies){
            if(b.item.fixed)continue;
            b.vx+=tiltX*store.strength*950*scale*time;b.vy+=(250+tiltY*store.strength*700)*scale*time;
            b.vx*=Math.pow(.88,time*60);b.vy*=Math.pow(.985,time*60);b.x+=b.vx*time;b.y+=b.vy*time;
            float[] hit=SceneMath.constrain(b.x,b.y,b.vx,b.vy,width,height,b.tile.getWidth());b.x=hit[0];b.vx=hit[2];
            float maxY=Math.max(0,height-b.tile.getHeight());if(b.y<0){b.y=0;b.vy=Math.abs(b.vy)*.45f;}if(b.y>maxY){b.y=maxY;b.vy=-Math.abs(b.vy)*.36f;}
        }
        for(int pass=0;pass<2;pass++)for(int i=0;i<bodies.size();i++)for(int j=i+1;j<bodies.size();j++){
            Body a=bodies.get(i),b=bodies.get(j);float dx=b.x-a.x,dy=b.y-a.y;float w=(a.tile.getWidth()+b.tile.getWidth())*.47f,h=(a.tile.getHeight()+b.tile.getHeight())*.46f;
            if(Math.abs(dx)<w&&Math.abs(dy)<h){
                float overlapX=w-Math.abs(dx),overlapY=h-Math.abs(dy),sign;
                if(overlapX<overlapY){sign=dx>=0?1:-1;float amount=overlapX*.51f;if(!a.item.fixed)a.x-=sign*amount;if(!b.item.fixed)b.x+=sign*amount;float v=a.vx;if(!a.item.fixed)a.vx=b.vx*.55f;if(!b.item.fixed)b.vx=v*.55f;}
                else{sign=dy>=0?1:-1;float amount=overlapY*.51f;if(!a.item.fixed)a.y-=sign*amount;if(!b.item.fixed)b.y+=sign*amount;float v=a.vy;if(!a.item.fixed)a.vy=b.vy*.3f;if(!b.item.fixed)b.vy=v*.3f;}
            }
        }
        for(Body b:bodies){avoidWidgets(b);b.x=SceneMath.clamp(b.x,0,Math.max(0,width-b.tile.getWidth()));b.y=SceneMath.clamp(b.y,0,Math.max(0,height-b.tile.getHeight()));b.rotation=SceneMath.smooth(b.rotation,SceneMath.clamp(b.vx/22,-12,12),time,3);b.tile.setTranslationX(b.x);b.tile.setTranslationY(b.y);b.tile.setRotation(b.item.fixed?0:b.rotation);b.tile.setRotationY(tiltX*store.strength*6);}
    }
    void savePositions(){
        if(!gravity())return;
        for(Body b:bodies){
            b.item.x=b.x/Math.max(1,width-b.tile.getWidth());
            b.item.y=b.y/Math.max(1,height-b.tile.getHeight());
        }
    }
    void arrange(){freezeAutoGrid();for(LauncherStore.Item i:store.pages.get(store.page)){i.x=i.y=-1;i.clearCell();}rebuild();store.save();}
    LauncherStore.Item addCard(String type){
        if(store.preferences.getBoolean("lock_layout",false))return null;String key=CardLayout.key(type);for(LauncherStore.Item item:store.pages.get(store.page))if(item.key.equals(key)){revealItem(cardKey(item.id));return item;}
        String label=type;for(String[] card:CrystalCards.TYPES)if(card[0].equals(type))label=card[1];LauncherStore.Item item=new LauncherStore.Item(key,label);item.cardHeight=CardLayout.height(type);return placeSized(item,0,top())?item:null;
    }
    void resizeApp(LauncherStore.Item item){if(item.folder()||item.card()||!store.pages.get(store.page).contains(item)||store.preferences.getBoolean("lock_layout",false))return;freezeAutoGrid();item.resizable=true;store.save();rebuild();post(()->beginSurfaceResize(item));}
    void showCardMenu(LauncherStore.Item item){
        boolean locked=store.preferences.getBoolean("lock_layout",false);String[] choices=locked?new String[]{"Open card","Refresh","Move to another desktop","Remove card"}:new String[]{"Open card","Refresh","Resize","Move to another desktop","Remove card"};android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(getContext()).setTitle(item.label).setItems(choices,(d,which)->{String action=choices[which];switch(action){case "Open card":host.open(item);break;case "Refresh":DesktopCardView card=liveCards.get(cardKey(item.id));if(card!=null)card.refresh();break;case "Resize":beginCardResize(item);break;case "Move to another desktop":host.moveCard(item);break;default:new android.app.AlertDialog.Builder(getContext()).setTitle("Remove desktop card?").setMessage("The card's notes, links and other shared content will be kept.").setNegativeButton("Cancel",null).setPositiveButton("Remove",(a,b)->{store.remove(item);rebuild();host.pageChanged();}).show();}}).create();Ui.themeDialog(dialog);
    }
    private void beginCardResize(LauncherStore.Item item){beginSurfaceResize(item);}
    private void beginSurfaceResize(LauncherStore.Item item){
        if(store.preferences.getBoolean("lock_layout",false))return;String key=item.card()?cardKey(item.id):item.id;int minimum=item.card()?2:1;workspace.axes(3);DesktopGrid.Cell selected=DesktopGrid.find(cells,key);if(selected==null)return;
        workspace.select(rectangle(selected),new WorkspaceFrame.Resize(){int edge;DesktopGrid.Cell initial;java.util.List<DesktopGrid.Cell> before,plan;
            public void start(int edge){this.edge=edge;initial=DesktopGrid.find(cells,key);before=new ArrayList<>(cells);plan=before;}
            public void move(float dx,float dy){int dw=Math.round(dx/cw),dh=Math.round(dy/ch),x=initial.x,y=initial.y,w=initial.w,h=initial.h,maxH=Math.min(12,Math.max(minimum,visibleRows));if((edge&1)!=0){w=Math.max(minimum,Math.min(columns,initial.w-dw));x=initial.x+initial.w-w;}if((edge&2)!=0)w=Math.max(minimum,Math.min(columns,initial.w+dw));if((edge&4)!=0){h=Math.max(minimum,Math.min(maxH,initial.h-dh));y=initial.y+initial.h-h;}if((edge&8)!=0)h=Math.max(minimum,Math.min(maxH,initial.h+dh));DesktopGrid.Cell target=new DesktopGrid.Cell(key,true,x,y,w,h,initial.halfX,initial.halfY);java.util.List<DesktopGrid.Cell> candidate=planMove(before,target);if(candidate!=null){plan=candidate;positionCells(plan,false);workspace.select(rectangle(target),this);}workspace.preview(rectangle(target),candidate!=null);}
            public void end(boolean cancel){cells=cancel?before:plan;positionCells(cells,!cancel);workspace.preview(null,true);workspace.select(rectangle(DesktopGrid.find(cells,key)),this);}
        });
    }
    void changePage(int direction){
        if(animating||modal)return;if(!store.preferences.getBoolean("infinite_scroll",false)&&(store.page+direction<0||store.page+direction>=store.pageCount()))return;savePositions();
        if(reduced||store.transition==15){store.page=SceneMath.wrap(store.page+direction,store.pageCount());rebuild();store.save();host.pageChanged();return;}
        animating=true;int next=SceneMath.wrap(store.page+direction,store.pageCount());final boolean[] switched={false};
        animator=ValueAnimator.ofFloat(0,1);animator.setDuration(470);animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a->{float progress=(float)a.getAnimatedValue();if(progress>=.5f&&!switched[0]){switched[0]=true;store.page=next;ValueAnimator keep=animator;animator=null;rebuild();animator=keep;animating=true;host.pageChanged();}
            float local=progress<.5f?progress*2:(progress-.5f)*2;boolean incoming=progress>=.5f;float amount=incoming?(1-local):local;float sign=(incoming?-direction:direction);
            PageTransitions.apply(stage,store.transition,amount,direction,incoming);
        });
        animator.addListener(new AnimatorListenerAdapter(){@Override public void onAnimationEnd(Animator a){animating=false;resetTransform();store.save();}});animator.start();
    }
    private void resetTransform(){stage.setRotationX(0);stage.setRotationY(0);stage.setTranslationX(0);stage.setTranslationY(0);stage.setRotation(0);stage.setClipBounds(null);stage.setScaleX(1);stage.setScaleY(1);stage.setAlpha(1);}
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){super.onSizeChanged(w,h,oldw,oldh);post(this::updateLayout);}
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){lastInteraction=android.os.SystemClock.uptimeMillis();if(swipeVelocity!=null)swipeVelocity.recycle();swipeVelocity=android.view.VelocityTracker.obtain();}
        if(swipeVelocity!=null)swipeVelocity.addMovement(e);
        try{return dispatchTrackedTouchEvent(e);}finally{if((e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL)&&swipeVelocity!=null){swipeVelocity.recycle();swipeVelocity=null;}}
    }
    private float swipeSpeed(){if(swipeVelocity==null)return 0;swipeVelocity.computeCurrentVelocity(1000,ViewConfiguration.get(getContext()).getScaledMaximumFlingVelocity());return swipeVelocity.getXVelocity();}
    private boolean dispatchTrackedTouchEvent(MotionEvent e){
        if(!modal&&e.getActionMasked()==MotionEvent.ACTION_POINTER_DOWN&&e.getPointerCount()==2&&dragId==null&&(workspace==null||!workspace.resizing())&&!itemAt(e.getX(0),e.getY(0))&&!itemAt(e.getX(1),e.getY(1))){
            pinchDistance=(float)Math.hypot(e.getX(1)-e.getX(0),e.getY(1)-e.getY(0));pinchAngle=(float)Math.toDegrees(Math.atan2(e.getY(1)-e.getY(0),e.getX(1)-e.getX(0)));pinchX=(e.getX(0)+e.getX(1))/2;pinchY=(e.getY(0)+e.getY(1))/2;multiGesture=null;pinching=true;touching=false;removeCallbacks(backgroundHold);MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();return true;
        }
        if(pinching){
            if(e.getActionMasked()==MotionEvent.ACTION_MOVE&&e.getPointerCount()>=2){float distance=(float)Math.hypot(e.getX(1)-e.getX(0),e.getY(1)-e.getY(0));float angle=(float)Math.toDegrees(Math.atan2(e.getY(1)-e.getY(0),e.getX(1)-e.getX(0)))-pinchAngle;angle=(angle+540)%360-180;String action=GestureAssignments.twoFinger(distance/Math.max(1,pinchDistance),angle,(e.getX(0)+e.getX(1))/2-pinchX,(e.getY(0)+e.getY(1))/2-pinchY,gestureSlop);if(action!=null)multiGesture=action;}
            if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL){String action=e.getActionMasked()==MotionEvent.ACTION_UP?multiGesture:null;pinching=false;touching=false;if(action!=null)post(()->host.assignedGesture(action));}return true;
        }
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
            touching=true;held=false;verticalGesture=false;doubleArmed=android.os.SystemClock.uptimeMillis()-lastBackgroundTap<320;downX=e.getX();downY=e.getY();
            if(!itemAt(downX,downY)&&(workspace==null||!workspace.resizing())){removeCallbacks(backgroundHold);postDelayed(backgroundHold,ViewConfiguration.getLongPressTimeout());host.ripple(downX,downY);}
        }
        if(e.getActionMasked()==MotionEvent.ACTION_MOVE&&Math.hypot(e.getX()-downX,e.getY()-downY)>ViewConfiguration.get(getContext()).getScaledTouchSlop())removeCallbacks(backgroundHold);
        boolean result=super.dispatchTouchEvent(e);
        if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL){touching=false;lastInteraction=android.os.SystemClock.uptimeMillis();removeCallbacks(backgroundHold);}
        return result;
    }
    private boolean itemAt(float x,float y){
        if(workspace==null)return false;
        float scroll=scroller==null?0:scroller.getScrollY();
        for(View child:cellViews.values()){
            if(child.getVisibility()!=View.VISIBLE)continue;
            float left=child.getLeft()+child.getTranslationX(),top=child.getTop()+child.getTranslationY()-scroll;
            if(x>=left&&x<left+child.getWidth()&&y>=top&&y<top+child.getHeight())return true;
        }return false;
    }
    private boolean widgetAt(float x,float y){float scroll=scroller==null?0:scroller.getScrollY();for(java.util.Map.Entry<String,View> entry:cellViews.entrySet())if(entry.getKey().startsWith("widget:")||entry.getKey().startsWith("card:")||appTiles.containsKey(entry.getKey())){View v=entry.getValue();if(x>=v.getTranslationX()&&x<v.getTranslationX()+v.getWidth()&&y>=v.getTranslationY()-scroll&&y<v.getTranslationY()-scroll+v.getHeight())return true;}return false;}
    @Override public boolean onInterceptTouchEvent(MotionEvent e){
        if(animating)return true;
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){downX=e.getX();downY=e.getY();swiping=false;verticalGesture=false;startedOnItem=itemAt(downX,downY);}
        if(startedOnItem&&dragId==null&&e.getActionMasked()==MotionEvent.ACTION_MOVE&&!gravity()&&!widgetAt(downX,downY)){float dx=e.getX()-downX,dy=e.getY()-downY;int slop=ViewConfiguration.get(getContext()).getScaledTouchSlop();if(Math.abs(dx)>slop*2&&Math.abs(dx)>Math.abs(dy)*1.4f){startedOnItem=false;swiping=true;removeCallbacks(backgroundHold);return true;}if(Math.abs(dy)>slop&&Math.abs(dy)>Math.abs(dx)*1.4f&&(scroller==null||!scroller.canScrollVertically(dy<0?1:-1))){startedOnItem=false;verticalGesture=true;removeCallbacks(backgroundHold);return true;}}
        if(startedOnItem||dragId!=null||(workspace!=null&&workspace.resizing()))return false;
        if(e.getActionMasked()==MotionEvent.ACTION_MOVE&&!gravity()&&!held){float dx=e.getX()-downX,dy=e.getY()-downY;
            int slop=ViewConfiguration.get(getContext()).getScaledTouchSlop();
            if(Math.abs(dy)>Math.abs(dx)&&scroller!=null&&scroller.canScrollVertically(dy<0?1:-1))return false;
            if(!swiping&&Math.abs(dy)>slop&&Math.abs(dy)>Math.abs(dx)*1.4f){verticalGesture=true;removeCallbacks(backgroundHold);return true;}
            if(!swiping&&Math.abs(dy)>slop&&Math.abs(dy)>Math.abs(dx))verticalGesture=true;
            if(!verticalGesture&&Math.abs(dx)>slop*2&&Math.abs(dx)>Math.abs(dy)*1.4f){swiping=true;return true;}}
        return false;
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:downX=e.getX();downY=e.getY();touching=true;swiping=false;verticalGesture=false;startedOnItem=itemAt(downX,downY);return true;
            case MotionEvent.ACTION_MOVE:float dx=e.getX()-downX,dy=e.getY()-downY;
                if(Math.hypot(dx,dy)>ViewConfiguration.get(getContext()).getScaledTouchSlop()){removeCallbacks(backgroundHold);if(Math.abs(dy)>Math.abs(dx))verticalGesture=true;if(!verticalGesture&&Math.abs(dx)>Math.abs(dy)*1.4f)swiping=true;}return true;
            case MotionEvent.ACTION_UP:removeCallbacks(backgroundHold);if(startedOnItem){startedOnItem=false;return true;}if(!held){
                float endDx=e.getX()-downX,endDy=e.getY()-downY;
                if(Math.abs(endDy)>gestureSlop&&Math.abs(endDy)>Math.abs(endDx)*1.4f&&endDy<0){host.assignedGesture(doubleArmed?"gesture_double_up":"gesture_up");lastBackgroundTap=0;}
                else if(Math.abs(endDy)>gestureSlop&&Math.abs(endDy)>Math.abs(endDx)*1.4f&&endDy>0){host.assignedGesture(doubleArmed?"gesture_double_down":"gesture_down");lastBackgroundTap=0;}
                else if(swiping&&GestureAssignments.horizontalSwipe(endDx,endDy,swipeSpeed(),ViewConfiguration.get(getContext()).getScaledTouchSlop(),gestureSlop,Ui.dp(getContext(),600))){
                    if(store.preferences.getInt(endDx<0?"gesture_left":"gesture_right",4)!=4){host.assignedGesture(endDx<0?"gesture_left":"gesture_right");}
                    else if(endDx>0&&store.page==0&&host.feed()){}
                    else if(endDx<0&&store.page==store.pageCount()-1&&!store.preferences.getBoolean("infinite_scroll",false)){
                        float tilt=endDx>0?12f:-12f;
                        stage.animate().rotationY(tilt).setDuration(110).withEndAction(()->stage.animate().rotationY(0).setDuration(240).start()).start();
                    }else changePage(endDx<0?1:-1);
                }else if(!swiping&&!verticalGesture){long now=android.os.SystemClock.uptimeMillis();if(now-lastBackgroundTap<320){lastBackgroundTap=0;host.assignedGesture("gesture_double");}else lastBackgroundTap=now;performClick();}
            }return true;
            case MotionEvent.ACTION_CANCEL:removeCallbacks(backgroundHold);return true;
            default:return true;
        }
    }
    @Override protected void onDetachedFromWindow(){if(swipeVelocity!=null){swipeVelocity.recycle();swipeVelocity=null;}super.onDetachedFromWindow();}
    @Override public boolean performClick(){super.performClick();return true;}
}
