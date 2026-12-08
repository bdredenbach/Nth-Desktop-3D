package com.nth.desktop3d;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;

/** Tab strip for the empty drawer search. The same buttons retain keyboard focus across changes. */
final class DrawerSuggestionTabs extends LinearLayout {
    private final Paint underline = new Paint();
    private DrawerSuggestions selected;
    private boolean searching;

    DrawerSuggestionTabs(Context context,Runnable onSelect){
        super(context);
        setOrientation(HORIZONTAL);
        setVisibility(GONE);
        underline.setColor(Ui.accent(context));
        for(DrawerSuggestions section : DrawerSuggestions.values()){
            Button tab=Ui.quiet(context,section.tab,()->{
                if(selected==section)return;
                selected=section;
                onSelect.run();
            });
            tab.setTag(section);
            tab.setSingleLine(true);
            tab.setPadding(Ui.dp(context,2),0,Ui.dp(context,2),0);
            tab.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,TypedValue.COMPLEX_UNIT_SP);
            tab.setContentDescription(section.title);
            addView(tab,new LayoutParams(0,Ui.dp(context,48),1));
        }
    }

    void enterSearch(){searching=true;}

    DrawerSuggestions update(boolean emptyQuery,SharedPreferences prefs){
        if(!emptyQuery || !searching){setVisibility(GONE);return null;}
        if(selected==null || !prefs.getBoolean(selected.setting,false))selected=null;
        for(int i=0;i<getChildCount();i++){
            Button tab=(Button)getChildAt(i);
            DrawerSuggestions section=(DrawerSuggestions)tab.getTag();
            boolean enabled=prefs.getBoolean(section.setting,false);
            if(enabled && selected==null)selected=section;
            tab.setVisibility(enabled?VISIBLE:GONE);
            tab.setSelected(enabled && selected==section);
            tab.setTextColor(tab.isSelected()?Ui.TEXT:Ui.MUTED);
        }
        setVisibility(selected==null?GONE:VISIBLE);
        invalidate();
        return selected;
    }

    @Override protected void dispatchDraw(Canvas canvas){
        super.dispatchDraw(canvas);
        for(int i=0;i<getChildCount();i++){
            View tab=getChildAt(i);
            if(tab.isSelected() && tab.getVisibility()==VISIBLE){
                canvas.drawRect(tab.getLeft(),getHeight()-Ui.dp(getContext(),3),tab.getRight(),getHeight(),underline);
                break;
            }
        }
    }
}
