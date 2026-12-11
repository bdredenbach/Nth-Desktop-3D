package com.nth.desktop3d;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/** Materials for reading and editing inside the scene-lit launcher. */
final class OptionStyle {
    private OptionStyle() {}

    static GradientDrawable glass(Context c,int top,int bottom,int edge,int radius){
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{top,bottom});
        d.setCornerRadius(Ui.dp(c,radius));
        d.setStroke(Math.max(1,Math.round(c.getResources().getDisplayMetrics().density*.65f)),edge);
        return d;
    }
    static Drawable sheet(Context c,int opacity){
        return glass(c,Color.argb(opacity,25,43,59),Color.argb(Math.min(255,opacity+22),12,22,35),0x627F9CAF,24);
    }
    static Drawable card(Context c){
        return glass(c,0xF32D404F,0xF3202D3B,0x486F889A,14);
    }
    private static Drawable states(Context c,Drawable normal){
        int accent=Ui.accent(c);
        StateListDrawable states=new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused},glass(c,0xFF314955,0xFF223440,accent,14));
        states.addState(new int[]{android.R.attr.state_selected},glass(c,0xFF304958,0xFF243948,0xA089B9CC,14));
        states.addState(new int[]{},normal);
        return states;
    }
    static Drawable control(Context c){return Ui.touch(c,states(c,card(c)),14);}
    static Drawable primary(Context c){
        int tint=Ui.accent(c);
        int base=Color.rgb(Color.red(tint)*85/100,Color.green(tint)*85/100,Color.blue(tint)*85/100);
        StateListDrawable state=new StateListDrawable();
        state.addState(new int[]{-android.R.attr.state_enabled},glass(c,0xFF84929B,0xFF72808B,0x668793A4,14));
        state.addState(new int[]{android.R.attr.state_focused},glass(c,Color.WHITE,tint,Color.WHITE,14));
        state.addState(new int[]{},glass(c,tint,base,0xAACBF0FA,14));
        return Ui.touch(c,state,14);
    }
    static GlyphDrawable glyph(Context c,String name,int size,int color){
        GlyphDrawable icon=new GlyphDrawable(name,color);
        int px=Ui.dp(c,size);icon.setBounds(0,0,px,px);return icon;
    }
    private static void edgeIcon(TextView view,Drawable icon,boolean start){
        boolean rtl=view.getResources().getConfiguration().getLayoutDirection()==android.view.View.LAYOUT_DIRECTION_RTL;
        boolean left=start!=rtl;view.setCompoundDrawables(left?icon:null,null,left?null:icon,null);
    }
    static void search(EditText search){
        Context c=search.getContext();
        search.setSingleLine(true);search.setTextSize(15);search.setTextColor(Ui.TEXT);search.setHintTextColor(Ui.MUTED);
        search.setBackgroundTintList(null);
        search.setBackground(states(c,glass(c,0xEC172A39,0xEF152331,0x69829CAB,14)));
        search.setPaddingRelative(Ui.dp(c,14),Ui.dp(c,8),Ui.dp(c,14),Ui.dp(c,8));
        edgeIcon(search,glyph(c,"search",20,Ui.MUTED),true);
        search.setCompoundDrawablePadding(Ui.dp(c,10));
    }
    static Button row(Context c,String label,Runnable action){
        Button b=Ui.button(c,label,action);
        b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        b.setCompoundDrawablePadding(Ui.dp(c,8));
        boolean rtl=c.getResources().getConfiguration().getLayoutDirection()==android.view.View.LAYOUT_DIRECTION_RTL;
        edgeIcon(b,glyph(c,rtl?"left":"right",16,Ui.MUTED),false);
        return b;
    }
    static TextView label(Context c,String text,int sp,int color){
        TextView t=Ui.text(c,text,sp,color);
        t.setShadowLayer(0,0,0,0);
        t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;
    }
    static void slider(SeekBar bar){
        Context c=bar.getContext();ColorStateList tint=ColorStateList.valueOf(Ui.accent(c));
        bar.setProgressTintList(tint);bar.setThumbTintList(tint);
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF516577));
        bar.setPaddingRelative(Ui.dp(c,10),0,Ui.dp(c,10),0);
    }
    static void toggle(Switch toggle){
        Context c=toggle.getContext();
        int[][] states={{android.R.attr.state_checked},{}};
        toggle.setTrackTintList(new ColorStateList(states,new int[]{0xFF477788,0xFF536573}));
        toggle.setThumbTintList(new ColorStateList(states,new int[]{Ui.accent(c),0xFFE4ECF1}));
        toggle.setTextColor(Ui.TEXT);toggle.setTextSize(15);toggle.setSwitchPadding(Ui.dp(c,10));toggle.setMinHeight(Ui.dp(c,48));
    }
}
