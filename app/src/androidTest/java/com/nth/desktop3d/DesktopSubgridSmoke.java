package com.nth.desktop3d;

import android.app.Instrumentation;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONObject;

/** Drag a bound widget by half a cell and round-trip its position alongside an app and folder. */
public final class DesktopSubgridSmoke extends Trial093Support {
    private static final String FIXTURE="com.nth.desktop3d.widgetfixture";
    private int widgetId=-1;
    public DesktopSubgridSmoke(Instrumentation test,MainActivity activity,String output){super(test,activity,output);}

    public void run() throws Exception {
        snapshot();
        LauncherWidgetHost host=(LauncherWidgetHost)field(activity,"widgetHost");
        try {
            try(ParcelFileDescriptor.AutoCloseInputStream command=new ParcelFileDescriptor.AutoCloseInputStream(
                    test.getUiAutomation().executeShellCommand("appwidget grantbind --package com.nth.desktop3d --user 0"))){
                while(command.read()!=-1){}
            }
            main(()->{
                call(activity,"closePanel");
                store.page=0;store.mode=0;store.reducedMotion=true;store.pages.get(0).clear();
                widgetId=host.allocateAppWidgetId();
                ComponentName provider=new ComponentName(FIXTURE,FIXTURE+".FixtureWidgetProvider");
                check(AppWidgetManager.getInstance(activity).bindAppWidgetIdIfAllowed(widgetId,provider),"Bind test widget");
                store.preferences.edit().putBoolean("lock_layout",false).putString("widget_ids_page_0",String.valueOf(widgetId))
                        .putInt("widget_cell_x_"+widgetId,0).putInt("widget_cell_y_"+widgetId,0)
                        .putInt("widget_span_x_"+widgetId,2).putInt("widget_span_y_"+widgetId,1).apply();
                model.applyDesktopGrid(5,6,true);
            });
            // Widget binding and the initial grid rebuild can replace the host view.
            // Start on a settled view and wait for its actual long-press callback.
            AtomicReference<LauncherWidgetView> target=new AtomicReference<>();
            long[] downTime={0};
            await(()->{
                LauncherWidgetView current=hostedWidget();
                if(current==null || !current.isAttachedToWindow() || !current.isLaidOut()
                        || current.isLayoutRequested() || current.getWidth()==0 || current.getHeight()==0
                        || desktop.isLayoutRequested() || (int)field(desktop,"ch")<=0)return false;
                if(target.get()!=current){
                    target.set(current);
                    downTime[0]=SystemClock.uptimeMillis();
                    touch(current,downTime[0],MotionEvent.ACTION_DOWN,10,10);
                }
                return (boolean)field(current,"armed");
            },"Bound widget never registered a long press");
            main(()->{
                LauncherWidgetView widget=target.get();
                check(widget==hostedWidget() && widget.isAttachedToWindow(),"Widget detached during drag");
                long down=downTime[0];
                float x=10+desktop.getWidth()/10f,y=10+(int)field(desktop,"ch")/2f;
                touch(widget,down,MotionEvent.ACTION_MOVE,x,y);touch(widget,down,MotionEvent.ACTION_UP,x,y);
                check(store.preferences.getInt("widget_half_x_"+widgetId,0)==1 && store.preferences.getInt("widget_half_y_"+widgetId,0)==1,"Widget failed to snap halfway");
                check(store.preferences.getInt("widget_span_x_"+widgetId,0)==2,"Widget width changed during move");
                int ch=(int)field(desktop,"ch"),top=(int)call(desktop,"gridTop");float cw=desktop.getWidth()/5f;
                LauncherStore.Item folder=new LauncherStore.Item("folder","Tools"),app=new LauncherStore.Item("builtin:calculator","Calculator");
                check(desktop.dropExternal(folder,3*cw,top+3*ch),"Drop folder on intersection");
                check(desktop.dropExternal(app,2*cw,top+4.5f*ch),"Drop app across columns");
                check(folder.halfX==1&&folder.halfY==1&&app.halfX==1&&app.halfY==0,"Shortcut snap differs from the pointed grid line");
                try{
                    JSONObject saved=DesktopBackup.capture(activity,model);
                    model.applyDesktopGrid(4,4,false);
                    model.importDesktopBackup(activity,new DesktopBackup.Prepared(saved,model));
                }catch(Exception e){throw new AssertionError(e);}
                LauncherStore reload=new LauncherStore(activity);
                check(reload.pages.get(0).get(0).halfY==1 && reload.pages.get(0).get(1).halfX==1,"Restored shortcuts lost half steps");
                check(reload.preferences.getInt("widget_half_y_"+widgetId,0)==1&&reload.preferences.getInt("grid_rows",0)==6,"Widget or row count lost in backup");
            });
            main(()->{
                // Simulate a folder position saved by a version with scrollable rows.
                store.pages.get(0).get(0).cellY=90;
                model.applyDesktopGrid(5,6,true);
            });
            await(this::allOnScreen,"A saved lower row still extends below the dock");
            main(()->model.applyDesktopGrid(3,1,false));
            await(this::allOnScreen,"The smallest grid hides items or scrolls");
        } finally {
            try{restore();}finally{if(widgetId>=0)main(()->host.deleteAppWidgetId(widgetId));}
        }
    }
    private boolean allOnScreen(){
        WorkspaceFrame page=(WorkspaceFrame)field(desktop,"workspace");
        if(page.getHeight()==0||page.getHeight()!=desktop.getHeight()||page.getChildCount()!=3)return false;
        for(android.view.ViewParent p=page;p!=desktop;p=p.getParent()){
            if(p==null||p instanceof android.widget.ScrollView)return false;
        }
        for(int i=0;i<page.getChildCount();i++){
            View child=page.getChildAt(i);
            if(child.getHeight()==0||child.getY()<0||child.getY()+child.getHeight()>page.getHeight()+1)return false;
        }
        return hostedWidget()!=null;
    }
    private LauncherWidgetView hostedWidget(){
        // AppWidgetHostView is a root namespace, so a parent's tag search skips it.
        return (LauncherWidgetView)find(desktop,view->view instanceof LauncherWidgetView &&
                ((LauncherWidgetView)view).getAppWidgetId()==widgetId);
    }
    private static void touch(View widget,long down,int action,float x,float y){
        MotionEvent e=MotionEvent.obtain(down,SystemClock.uptimeMillis(),action,x,y,0);
        try{widget.dispatchTouchEvent(e);}finally{e.recycle();}
    }
}
