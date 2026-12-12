package com.nth.desktop3d;

import android.app.Instrumentation;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.*;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.EditText;
import java.io.*;
import java.util.concurrent.atomic.AtomicReference;

/** Native horizontal paging/search plus a silent binding recovered across a UID boundary. */
public final class DrawerDiscover093Smoke extends Trial093Support {
    public DrawerDiscover093Smoke(Instrumentation test,MainActivity activity,String output){super(test,activity,output);}
    public void run()throws Exception {
        snapshot();DiscoverClient client=(DiscoverClient)field(activity,"discover");
        CrystalPreferences prefs=new CrystalPreferences(activity);boolean feed=prefs.feedEnabled();int provider=prefs.feedProvider();
        try{
            main(()->{
                client.disable();
                try{LayeredScene.write(activity,new LayeredScene.Document(),false);}catch(Exception e){throw new AssertionError(e);}
                store.ambient=false;store.preferences.edit().putInt("wallpaper_source",3).apply();call(activity,"applySettings",true);
                store.preferences.edit().putInt("drawer_scroll",1).putBoolean("search_keyboard",false).apply();
                check(model.specs.get("drawer_scroll").options[1].equals("Horizontal"),"Drawer preference not registered");
                call(activity,"showStart");
            });
            await(()->grid()!=null&&grid().getChildCount()>0&&grid().pageCount()>1,"Horizontal drawer has no pages");
            await(()->activity.getWindow().getDecorView().hasWindowFocus()&&!(Boolean)field(activity,"loading"),"Drawer window or app catalog not ready for input");
            SystemClock.sleep(750);test.waitForIdleSync();
            SwipeDismissGrid grid=grid();
            check(!grid.isVerticalFadingEdgeEnabled(),"Horizontal pages dim the first row");
            int capacity=grid.getAdapter().getCount();
            Rect r=rect(grid);long start=SystemClock.uptimeMillis();float y=r.centerY();
            pointer(start,MotionEvent.ACTION_DOWN,r.right-r.width()*.2f,y);
            move(start,r.right-r.width()*.2f,y,r.left+r.width()*.2f,y);
            pointer(start,MotionEvent.ACTION_UP,r.left+r.width()*.2f,y);
            await(()->grid.page()==1,"Horizontal native swipe did not advance the drawer");
            main(()->{
                check(grid.sourcePosition(0)==capacity,"Drawer page lost its catalog offset");
                ((android.widget.BaseAdapter)field(grid,"source")).notifyDataSetChanged();
                check(grid.page()==1,"An unchanged catalog refresh reset the horizontal page");
            });
            capture("093-horizontal-app-drawer");
            main(()->{
                check(grid.performAccessibilityAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD,null),"Accessible drawer paging failed");
                check(grid.page()==0,"Backward paging did not return to page one");
                ((EditText)field(activity,"appSearch")).setText("zzzz-nth-no-results");
            });
            await(()->grid.getAdapter().getCount()==0&&grid.pageCount()==1&&grid.page()==0,"Search left a stale or unreachable drawer page");
            main(()->((EditText)field(activity,"appSearch")).setText(""));
            await(()->grid.getAdapter().getCount()>0,"Clearing search did not restore apps");
            main(()->check(grid.performAccessibilityAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD,null),"Second drawer page unavailable for drag"));
            await(()->grid.page()==1 && grid.hasWindowFocus() && !grid.isLayoutRequested()
                    && grid.getChildCount()>0 && grid.getChildAt(0).isLaidOut(),
                    "The second page was not ready for input");
            Object expected=grid.getAdapter().getItem(0);String expectedKey=expected instanceof AppCatalog.Entry?((AppCatalog.Entry)expected).key:((LauncherStore.Item)expected).key;
            View tile=grid.getChildAt(0);
            Rect icon=rect(tile);long held=SystemClock.uptimeMillis();float ix=icon.centerX(),iy=icon.centerY();
            pointer(held,MotionEvent.ACTION_DOWN,ix,iy);
            await(tile::isPressed,"Touch did not reach the second-page drawer icon");
            main(()->{
                call(activity,"refreshCatalogViews");
                check(tile.isAttachedToWindow() && (Boolean)field(activity,"catalogRefreshPending"),
                        "App refresh detached the held drawer icon");
            });
            SystemClock.sleep(ViewConfiguration.getLongPressTimeout()+100);
            pointer(held,MotionEvent.ACTION_MOVE,ix+Ui.dp(activity,20),iy);
            DrawerDragController drag=(DrawerDragController)field(activity,"drawerDrags");
            await(drag::active,"Holding an icon on a horizontal page did not start a drag");
            main(()->{check(expectedKey.equals(((LauncherStore.Item)field(drag,"source")).key),"Horizontal page dragged the wrong catalog item");drag.cancel();});
            pointer(held,MotionEvent.ACTION_UP,ix+Ui.dp(activity,20),iy);await(()->!drag.active(),"Horizontal drawer drag did not cancel");
            main(()->{
                try{check(model.exportSettings().getJSONObject("values").getInt("drawer_scroll")==1,"Drawer mode absent from settings backup");}catch(Exception e){throw new AssertionError(e);}
                call(activity,"closePanel");store.preferences.edit().putInt("drawer_scroll",0).apply();call(activity,"showStart");
            });
            await(()->grid()!=null&&grid().getChildCount()>0,"Vertical drawer missing");
            main(()->checkSearchFade(grid()));
            main(this::checkSearchTabs);
            capture("drawer-search-tabs");
            main(()->check(!grid().performAccessibilityAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD,null),"Vertical drawer retained horizontal paging"));
            main(()->{call(activity,"closePanel");client.disable();});
            mode("stale_binding");
            main(()->{
                set(client,"targetOverride","com.nth.desktop3d.widgetfixture");set(client,"componentOverride",null);
                prefs.setFeedProvider(0);prefs.setFeedEnabled(true);client.start();client.resume();client.open();
            });
            SystemClock.sleep(1500);main(()->check(!client.showing()&&client.isConnecting(),"Stale binding falsely became ready"));
            await(client::showing,"Fresh binding session did not recover the silent provider");
            main(()->check(client.report().contains("fresh binding session")&&client.report().contains("Outcome: VISIBLE"),"Recovery report omitted fresh-binding evidence"));
            capture("093-discover-fresh-session");
            main(()->{client.close();client.disable();});mode("not_ready");main(client::open);
            SystemClock.sleep(8500);
            main(()->check(client.report().contains("Ready bits: 0")&&!client.report().contains("fresh binding session"),"Explicit not-ready status triggered stale-binding recovery"));
            main(client::close);
        }finally{
            main(()->{client.disable();set(client,"targetOverride",null);set(client,"componentOverride",null);prefs.setFeedProvider(provider);prefs.setFeedEnabled(feed);});
            mode("normal");restore();
        }
    }
    private void checkSearchTabs(){
        EditText search=(EditText)field(activity,"appSearch");
        DrawerSuggestionTabs tabs=(DrawerSuggestionTabs)field(activity,"drawerTabs");
        View frequent=tabs.findViewWithTag(DrawerSuggestions.FREQUENT);
        View recent=tabs.findViewWithTag(DrawerSuggestions.RECENT);
        View newest=tabs.findViewWithTag(DrawerSuggestions.NEW);
        store.preferences.edit().putBoolean("drawer_frequent",true).putBoolean("drawer_recent",true)
                .putBoolean("drawer_new",true).apply();
        search.requestFocus();
        check(tabs.getVisibility()==View.VISIBLE && frequent.isSelected(),"Blank search should open Frequent");
        recent.performClick();
        check(recent.isSelected() && !frequent.isSelected(),"Recent did not replace Frequent");
        search.setText("clock");
        check(tabs.getVisibility()==View.GONE,"Tabs covered typed search results");
        search.setText("");
        check(tabs.getVisibility()==View.VISIBLE && recent.isSelected(),"Clearing text lost the selected tab");
        store.preferences.edit().putBoolean("drawer_recent",false).apply();
        call(activity,"renderDrawerSearch","");
        check(recent.getVisibility()==View.GONE && frequent.isSelected(),"Disabled tab still selected");
        newest.performClick();
        check(newest.isSelected() && !frequent.isSelected(),"New/Updated did not become active");
    }

    // Sample a column through a real tile and the fixed search bar above it.
    // A white tile foreground gives icons and text the same reference color.
    private static void checkSearchFade(SwipeDismissGrid grid){
        ViewGroup panel=(ViewGroup)grid.getParent();
        View tile=grid.getChildAt(0);
        Drawable foreground=tile.getForeground();
        int fadeLength=grid.getVerticalFadingEdgeLength();
        check(fadeLength>0,"Vertical drawer has no search-edge fade");
        int x=grid.getLeft()+tile.getLeft()+tile.getWidth()/2;
        int headerY=grid.getTop()-3;
        Bitmap strip=Bitmap.createBitmap(1,grid.getHeight()+3,Bitmap.Config.ARGB_8888);
        try{
            tile.setForeground(new ColorDrawable(Color.WHITE));
            Canvas canvas=new Canvas(strip);
            canvas.translate(-x,-headerY);
            strip.eraseColor(Color.BLACK);
            panel.draw(canvas);
            int header=strip.getPixel(0,0);
            check(Color.red(strip.getPixel(0,tile.getTop()+4))>245,"First app is dim at rest");
            grid.scrollListBy(tile.getTop()+fadeLength+3);
            check(grid.getChildAt(0)==tile && tile.getTop()<0,"First row did not cross the search boundary");
            strip.eraseColor(Color.BLACK);
            panel.draw(canvas);
            check(strip.getPixel(0,0)==header,"The app row painted over search");
            int edge=Color.red(strip.getPixel(0,4));
            int middle=Color.red(strip.getPixel(0,3+fadeLength/2));
            int below=Color.red(strip.getPixel(0,4+fadeLength));
            check(edge+15<middle && middle+15<below && below>245,"App opacity did not rise smoothly below search");
        }finally{
            grid.scrollListBy(-grid.getHeight());
            tile.setForeground(foreground);
            strip.recycle();
        }
    }
    private SwipeDismissGrid grid(){return (SwipeDismissGrid)find(v->v instanceof SwipeDismissGrid);}
    private void mode(String value)throws Exception {
        try(ParcelFileDescriptor fd=test.getUiAutomation().executeShellCommand("am broadcast -n com.nth.desktop3d.widgetfixture/.FixtureCommandReceiver --es discoverMode "+value);
            InputStream in=new FileInputStream(fd.getFileDescriptor())){byte[] b=new byte[1024];while(in.read(b)!=-1){}}
    }
}
