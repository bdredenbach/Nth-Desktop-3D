package com.nth.desktop3d;

import android.view.View;
import android.view.MotionEvent;
import android.view.DragEvent;
import android.widget.FrameLayout;

/** One continuous Android drag from drawer to workspace, with edge paging and cancel rollback. */
final class DrawerDragController {
    interface Host {void closeDrawer();void changed();void showFolder(LauncherStore.Item folder);void message(String text);}
    private final FrameLayout root;private final DesktopView desktop;private final LauncherStore store;private final Host host;
    private final DockView dock;
    private android.widget.GridLayout folderShelf;
    private LauncherStore.Item folderOwner;
    private View highlighted;
    private final android.graphics.Rect shelfBounds = new android.graphics.Rect();
    private final int[] rootOrigin = new int[2];
    private boolean desktopFolder, placedInDock;
    private final android.os.Handler main=new android.os.Handler(android.os.Looper.getMainLooper());
    private LauncherStore.Item source;private android.widget.TextView hint;private int originalPage,originalCount,edge,created=-1;private float x,y,anchorX,anchorY;private boolean dropped,tracking;
    private final Runnable turn=new Runnable(){public void run(){if(source==null||edge==0)return;int next=store.page+edge;if(next<0)return;if(next>=store.pageCount()){if(created>=0)return;created=store.appendPage();if(created<0)return;next=created;}desktop.dragPage(next);showHint();preview(dockSpace());main.postDelayed(this,900);}};
    DrawerDragController(FrameLayout root,DesktopView desktop,DockView dock,LauncherStore store,Host host){this.dock=dock;this.root=root;this.desktop=desktop;this.store=store;this.host=host;root.setOnDragListener((view,event)->drag(event));}
    boolean active(){return source!=null;}
    boolean tracking(){return tracking&&source!=null;}
    void cancel(){if(source!=null){root.cancelDragAndDrop();if(source!=null)finish();}}
    void install(View tile,LauncherStore.Item item,Runnable open,Runnable menu){
        install(tile,item,open,menu,null,null);
    }

    void install(View tile,LauncherStore.Item item,Runnable open,Runnable menu,
                 LauncherStore.Item folder,android.widget.GridLayout shelf){
        tile.setOnClickListener(v->open.run());
        tile.setOnLongClickListener(v->{menu.run();return true;});
        tile.setOnTouchListener(new View.OnTouchListener(){
            final int slop=android.view.ViewConfiguration.get(tile.getContext()).getScaledTouchSlop();
            final int timeout=android.view.ViewConfiguration.getLongPressTimeout();
            float downX,downY;
            boolean held,consumed;
            final Runnable openMenu=()->{
                if(!consumed && tile.isAttachedToWindow()){
                    consumed=true;
                    tile.setPressed(false);
                    tile.performLongClick();
                }
            };
            final Runnable hold=()->{
                held=true;
                tile.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                if(folder!=null)tile.postDelayed(openMenu,350);
            };
            void clear(){
                tile.removeCallbacks(hold);
                tile.removeCallbacks(openMenu);
                tile.setPressed(false);
                if(tile.getParent()!=null)tile.getParent().requestDisallowInterceptTouchEvent(false);
            }
            public boolean onTouch(View v,MotionEvent event){
                switch(event.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:
                        held=consumed=false;
                        downX=event.getRawX();downY=event.getRawY();
                        tile.setPressed(true);
                        tile.getParent().requestDisallowInterceptTouchEvent(true);
                        tile.postDelayed(hold,timeout);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if(!consumed && Math.hypot(event.getRawX()-downX,event.getRawY()-downY)>slop){
                            consumed=true;
                            clear();
                            // A slow frame can deliver the move before the delayed hold callback.
                            if(held || event.getEventTime()-event.getDownTime()>=timeout)
                                begin(tile,item,tile.getWidth()/2f,tile.getHeight()/2f,false,folder,shelf);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        clear();
                        if(!consumed){
                            if(held)tile.performLongClick();
                            else tile.performClick();
                        }
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        consumed=true;
                        clear();
                        return true;
                    default:return true;
                }
            }
        });
    }
    boolean beginDesktop(View tile,LauncherStore.Item item){return beginDesktop(tile,item,tile.getWidth()/2f,tile.getHeight()/2f);}
    boolean beginDesktop(View tile,LauncherStore.Item item,float ax,float ay){return begin(tile,item,ax,ay,true,null,null);}
    private boolean begin(View tile,LauncherStore.Item item,float ax,float ay,boolean fromDesktop,LauncherStore.Item folder,android.widget.GridLayout shelf){
        if(store.preferences.getBoolean("lock_layout",false)){host.message("Unlock desktop layout to add or move shortcuts.");return false;}
        int[] pixels=desktop.sizedPixels(item);if(item.sized()&&pixels==null){host.message("This screen is too short for a card. Rotate the phone or reduce the grid row size.");return false;}anchorX=item.sized()?Math.max(0,Math.min(1,ax/Math.max(1,tile.getWidth())))*pixels[0]:0;anchorY=item.sized()?Math.max(0,Math.min(1,ay/Math.max(1,tile.getHeight())))*pixels[1]:0;
        originalPage=store.page;originalCount=store.pageCount();created=-1;dropped=tracking=placedInDock=false;source=item;
        desktopFolder=fromDesktop && item.folder() && store.pages.get(originalPage).contains(item);
        // The drawer is removed as dragging begins. Keep the source view attached
        // for the complete system drag, including on newer Android releases.
        tile.setPressed(false);
        boolean accepted=root.startDragAndDrop(android.content.ClipData.newPlainText("Nth shortcut",item.label),item.sized()?new View.DragShadowBuilder(tile){@Override public void onProvideShadowMetrics(android.graphics.Point size,android.graphics.Point touch){size.set(pixels[0],pixels[1]);touch.set(Math.round(anchorX),Math.round(anchorY));}@Override public void onDrawShadow(android.graphics.Canvas canvas){canvas.save();canvas.scale(pixels[0]/(float)Math.max(1,tile.getWidth()),pixels[1]/(float)Math.max(1,tile.getHeight()));tile.draw(canvas);canvas.restore();}}:new View.DragShadowBuilder(tile),this,0);
        if(!accepted){source=null;return false;}
        folderOwner=folder;
        folderShelf=shelf;
        if(folderShelf==null){host.closeDrawer();showHint();}
        return true;
    }
    private boolean drag(DragEvent e){
        if(e.getLocalState()!=this||source==null)return false;
        switch(e.getAction()){
            case DragEvent.ACTION_DRAG_STARTED:tracking=true;return true;
            case DragEvent.ACTION_DRAG_LOCATION:location(e);return true;
            case DragEvent.ACTION_DRAG_EXITED:
                setEdge(0);
                desktop.clearExternal();
                dock.previewFolder(desktopFolder, -1);
                return true;
            case DragEvent.ACTION_DROP:
                x=e.getX();y=e.getY();
                if(folderShelf!=null && updateFolderTarget()){
                    int index=highlighted==null?-1:folderShelf.indexOfChild(highlighted);
                    dropped=FolderOrder.move(folderOwner,source,index,store.preferences);
                    if(dropped)store.save();
                    return dropped;
                }
                int space=dockSpace();
                if (space >= 0) {
                    placedInDock = store.moveFolderToDock(source, space);
                    dropped = placedInDock;
                    if (!dropped) host.message("Choose an empty dock space.");
                    return dropped;
                }
                float[] p=point();dropped=(!source.sized()||desktop.dragPoint(p[0],p[1]))&&desktop.dropExternal(source,p[0]-anchorX,p[1]-anchorY,folderOwner);if(!dropped)host.message(desktopFolder && dock.isShown() ? "Choose a desktop or an empty dock space." : "Choose a free desktop space.");return dropped;
            case DragEvent.ACTION_DRAG_ENDED:finish();return true;
            default:return true;
        }
    }
    private void location(DragEvent event) {
        x = event.getX();
        y = event.getY();
        if(folderShelf!=null && updateFolderTarget()) return;
        int space = dockSpace();
        int margin = Ui.dp(root.getContext(), 32);
        int direction = x < margin ? -1 : x > root.getWidth() - margin ? 1 : 0;
        setEdge(space >= 0 ? 0 : direction);
        preview(space);
    }

    // Inside the visible icon grid, the finger chooses a slot. Crossing its edge
    // reveals the desktop while the root continues to own the same Android drag.
    private boolean updateFolderTarget(){
        root.getLocationOnScreen(rootOrigin);
        int[] origin=new int[2];
        folderShelf.getLocationOnScreen(origin);
        int localX=Math.round(x)+rootOrigin[0]-origin[0];
        int localY=Math.round(y)+rootOrigin[1]-origin[1];
        if(!folderShelf.getLocalVisibleRect(shelfBounds) || !shelfBounds.contains(localX,localY)){
            highlight(null);
            folderShelf=null;
            host.closeDrawer();
            showHint();
            return false;
        }
        View nearest=null;
        double best=Double.MAX_VALUE;
        for(int i=0;i<folderShelf.getChildCount();i++){
            View tile=folderShelf.getChildAt(i);
            double distance=Math.hypot(localX-(tile.getLeft()+tile.getRight())*.5,
                    localY-(tile.getTop()+tile.getBottom())*.5);
            if(distance<best){nearest=tile;best=distance;}
        }
        highlight(nearest);
        return true;
    }

    private void highlight(View target){
        if(highlighted==target)return;
        if(highlighted!=null)highlighted.setAlpha(1);
        highlighted=target;
        if(target!=null)target.setAlpha(.55f);
    }

    private void setEdge(int direction) {
        if (direction == edge) return;
        main.removeCallbacks(turn);
        edge = direction;
        if (edge != 0) main.postDelayed(turn, 650);
    }

    private int dockSpace() {
        if (!desktopFolder) return -1;
        root.getLocationOnScreen(rootOrigin);
        return dock.spaceAt(x + rootOrigin[0], y + rootOrigin[1]);
    }
    private float[] point(){int[] a=new int[2],b=new int[2];root.getLocationOnScreen(a);desktop.getLocationOnScreen(b);return new float[]{x+a[0]-b[0],y+a[1]-b[1]};}
    private void preview(int space) {
        dock.previewFolder(desktopFolder, space);
        if (space >= 0) { desktop.clearExternal(); return; }
        float[] p=point();desktop.previewExternal(source,p[0]-anchorX,p[1]-anchorY);}
    private void showHint(){if(hint==null){hint=Ui.text(root.getContext(),"",13,Ui.TEXT);hint.setGravity(android.view.Gravity.CENTER);hint.setPadding(8,8,8,8);hint.setBackground(Ui.satin(root.getContext(),0xEF325266,0xEF112B43,14));FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,android.view.Gravity.TOP|android.view.Gravity.CENTER_HORIZONTAL);lp.topMargin=Ui.dp(root.getContext(),38);root.addView(hint,lp);}hint.setText(desktopFolder && dock.isShown() ? "Release on the desktop or in an empty dock space" : "Desktop "+(store.page+1)+" · release to place · hold at an edge to change screens");}
    private void finish() {
        main.removeCallbacks(turn);
        edge = 0;
        dock.previewFolder(false, -1);
        desktop.clearExternal();
        if (hint != null) {
            root.removeView(hint);
            hint = null;
        }
        if (!dropped || placedInDock) store.page = Math.min(originalPage, store.pageCount() - 1);
        boolean cleaned = false;
        for (int p = store.pageCount() - 1; p >= originalCount; p--) {
            if (p != store.page && store.emptyPage(p)) {
                store.removeEmptyPage(p);
                cleaned = true;
            }
        }
        if (!dropped || placedInDock || cleaned) desktop.rebuild();
        LauncherStore.Item reordered=folderShelf!=null && dropped ? folderOwner : null;
        highlight(null);
        folderShelf=null;
        folderOwner=null;
        source = null;
        tracking = false;
        store.save();
        host.changed();
        if(reordered!=null){desktop.rebuild();host.showFolder(reordered);}
    }
}
