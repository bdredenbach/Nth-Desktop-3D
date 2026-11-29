package com.nth.desktop3d;

import android.content.Context;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

/** Native child taps/scrolling, a stationary hold menu, and one continuous system drag. */
@android.annotation.SuppressLint("ViewConstructor")
class HoldDragFrame extends FrameLayout {
    interface Start { boolean begin(View view,float anchorX,float anchorY); }
    private final Start start;
    private final Runnable menu;
    private final int slop;
    private float rawX,rawY,anchorX,anchorY;
    private boolean eligible,armed;
    private final Runnable hold=this::arm;

    HoldDragFrame(Context context,Start start,Runnable menu){
        super(context);
        this.start=start;this.menu=menu;
        setClipChildren(false);setClipToPadding(false);
        slop=ViewConfiguration.get(context).getScaledTouchSlop();
        setOnLongClickListener(v->{
            // A touch hold waits for movement or release. Accessibility can open the menu directly.
            if(!eligible && !armed)menu.run();
            return true;
        });
    }

    private void arm(){
        if(!eligible || armed || !isAttachedToWindow())return;
        armed=true;
        long now=SystemClock.uptimeMillis();
        MotionEvent cancel=MotionEvent.obtain(now,now,MotionEvent.ACTION_CANCEL,0,0,0);
        try{super.dispatchTouchEvent(cancel);}finally{cancel.recycle();}
        if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
        performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event){
        int action=event.getActionMasked();
        // Input can reach the UI queue before the long-press callback on a busy frame.
        if((action==MotionEvent.ACTION_MOVE || action==MotionEvent.ACTION_UP)
                && event.getEventTime()-event.getDownTime()>=ViewConfiguration.getLongPressTimeout())arm();
        switch(action){
            case MotionEvent.ACTION_DOWN:
                removeCallbacks(hold);
                rawX=event.getRawX();rawY=event.getRawY();anchorX=event.getX();anchorY=event.getY();
                armed=false;eligible=true;
                if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
                postDelayed(hold,ViewConfiguration.getLongPressTimeout());
                break;
            case MotionEvent.ACTION_MOVE:
                float distance=(float)Math.hypot(event.getRawX()-rawX,event.getRawY()-rawY);
                if(armed){
                    if(distance>slop){
                        eligible=armed=false;removeCallbacks(hold);
                        start.begin(this,anchorX,anchorY);
                    }
                    return true;
                }
                if(distance>slop){
                    eligible=false;removeCallbacks(hold);
                    if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);
                }
                break;
            case MotionEvent.ACTION_UP:
                removeCallbacks(hold);eligible=false;
                if(armed){
                    armed=false;
                    if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);
                    menu.run();return true;
                }
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                eligible=armed=false;removeCallbacks(hold);
                break;
        }
        return super.dispatchTouchEvent(event);
    }

    @Override protected void onDetachedFromWindow(){
        eligible=armed=false;removeCallbacks(hold);super.onDetachedFromWindow();
    }
}
