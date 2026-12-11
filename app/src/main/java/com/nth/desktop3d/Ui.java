package com.nth.desktop3d;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

final class Ui {
    static final int TEXT=0xFFF1FAFF, MUTED=0xFFB0C5D9, ACCENT=0xFF8FEAFF, PANEL=0xFF101F35;
    static int accent(Context c){int m=new CrystalPreferences(c).material();return m==2?0xFFD0B9FF:m==1?0xFFD0E9F1:m==3?0xFF7ADDD1:ACCENT;}
    static android.app.AlertDialog themeDialog(android.app.AlertDialog dialog){
        dialog.show();
        Context c=dialog.getContext();
        android.view.Window window=dialog.getWindow();
        if(window!=null){
            Context owner=c;
            while(owner instanceof android.content.ContextWrapper && !(owner instanceof MainActivity)){
                Context base=((android.content.ContextWrapper)owner).getBaseContext();
                if(base==owner)break;
                owner=base;
            }
            if(owner instanceof MainActivity)((MainActivity)owner).styleModalWindow(window);
            else window.setBackgroundDrawable(modalMaterial(c));
        }
        tintDialog(dialog.getWindow()==null?null:dialog.getWindow().getDecorView(),c);
        for(int which:new int[]{-1,-2,-3}){Button b=dialog.getButton(which);if(b!=null)b.setTextColor(accent(c));}return dialog;
    }
    static Drawable modalMaterial(Context c){
        return new LayerDrawable(new Drawable[]{surface(0xBB091829,24,c),satin(c,0x88458CA0,0x65102136,24)});
    }
    private static void tintDialog(View view,Context c){if(view==null)return;if(view instanceof TextView)((TextView)view).setTextColor(TEXT);if(view instanceof android.widget.ListView){((android.widget.ListView)view).setDivider(new ColorDrawable(0x226AC5DD));}if(view instanceof android.view.ViewGroup){android.view.ViewGroup group=(android.view.ViewGroup)view;for(int i=0;i<group.getChildCount();i++)tintDialog(group.getChildAt(i),c);}}
    static int dp(Context c,float n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
    static GradientDrawable surface(int color,float radius,Context c) {
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(c,radius));d.setStroke(dp(c,1),0x1FFFFFFF);return d;
    }
    static Drawable satin(Context c,int top,int bottom,int radius){
        return new CrystalGlassDrawable(c,top,bottom,radius);
    }
    static int iconRadius(Context c,boolean folder){int shape=c.getSharedPreferences("desktop3d",Context.MODE_PRIVATE).getInt(folder?"folder_shape":"icon_shape",folder?VisualDefaults.FOLDER_SHAPE:VisualDefaults.APP_SHAPE);return shape==2?0:shape==(folder?0:1)?100:18;}
    static Drawable crystal(Context c,int radius,boolean selected){return new SolidCrystalDrawable(c,radius,selected);}
    static boolean iconShell(Context c,boolean folder){return folder||c.getSharedPreferences("desktop3d",Context.MODE_PRIVATE).getInt("icon_shape",VisualDefaults.APP_SHAPE)!=3;}
    static Drawable iconSurface(Context c,boolean folder){return iconShell(c,folder)?new IconShellDrawable(c,folder):new android.graphics.drawable.ColorDrawable(0);}
    static Drawable touch(Context c,Drawable base,int radius){return new RippleDrawable(ColorStateList.valueOf(0x25B6D5FF),base,surface(0xFFFFFFFF,radius,c));}
    static TextView text(Context c,String s,int sp,int color) {
        TextView t=new TextView(c);t.setText(s);t.setTextSize(sp);t.setTextColor(color);t.setGravity(Gravity.CENTER_VERTICAL);
        t.setShadowLayer(dp(c,1.5f),0,dp(c,1),0xB0000000);t.setFontFeatureSettings("kern");return t;
    }
    private static Button baseButton(Context c,String s,Runnable action) {
        Button b=new Button(c);b.setText(s);b.setTextSize(14);b.setTextColor(TEXT);b.setAllCaps(false);b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        b.setMinHeight(dp(c,48));b.setMinimumHeight(dp(c,48));b.setMinWidth(0);b.setMinimumWidth(0);b.setStateListAnimator(null);b.setSingleLine(false);b.setEllipsize(null);
        b.setBackgroundTintList(null);
        b.setPadding(dp(c,16),dp(c,8),dp(c,16),dp(c,8));if(action!=null)b.setOnClickListener(v->action.run());return b;
    }
    static Button button(Context c,String s,Runnable action){Button b=baseButton(c,s,action);b.setBackground(OptionStyle.control(c));return b;}
    static void addPanelTitle(LinearLayout heading,String title,Runnable askNota){
        Context c=heading.getContext();
        TextView label=text(c,title,askNota==null?20:18,TEXT);
        label.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        heading.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        if(askNota!=null){
            Button ask=quiet(c,c.getString(R.string.ask_nth_nota_ai),askNota);
            ask.setTextSize(13);ask.setPadding(dp(c,4),dp(c,4),dp(c,4),dp(c,4));
            heading.addView(ask,new LinearLayout.LayoutParams(0,-2,1));
        }
    }
    static Button quiet(Context c,String text,Runnable action){Button b=baseButton(c,text,action);b.setBackground(touch(c,null,14));return b;}
    static Button primary(Context c,String text,Runnable action){Button b=baseButton(c,text,action);b.setTextColor(0xFF101B30);b.setBackground(OptionStyle.primary(c));return b;}
    static Button icon(Context c,String glyph,String description,Runnable action){
        Button b=quiet(c,"",action);GlyphDrawable d=new GlyphDrawable(glyph,accent(c));int s=dp(c,23);d.setBounds(0,0,s,s);
        // Background drawing keeps the icon centered without reserving text space.
        StateListDrawable state=new StateListDrawable();state.addState(new int[]{android.R.attr.state_selected},surface(0x354D6EAA,14,c));state.addState(new int[]{},new ColorDrawable(0));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x28B6D5FF),new LayerDrawable(new Drawable[]{state,new GlyphDrawable.Centered(d,c)}),surface(0xFFFFFFFF,14,c)));
        b.setContentDescription(description);return b;
    }
    static LinearLayout column(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);return l;}
    static LinearLayout row(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    static void pad(View v,int p){int d=dp(v.getContext(),p);v.setPadding(d,d,d,d);}
    static void drawMenuLabel(android.graphics.Canvas canvas,String name,float center,float top,float width,float height,float size,int color){
        String text=IconLabel.menu(name);if(width<=0||height<=0||text.isEmpty())return;
        android.text.TextPaint paint=new android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG);paint.setTextSize(size);paint.setColor(color);paint.setShadowLayer(1,0,1,0xCC000000);
        android.text.StaticLayout layout=android.text.StaticLayout.Builder.obtain(text,0,text.length(),paint,Math.max(1,Math.round(width))).setAlignment(android.text.Layout.Alignment.ALIGN_CENTER).setIncludePad(false).build();
        int saved=canvas.save();canvas.clipRect(center-width/2,top,center+width/2,top+height);canvas.translate(center-width/2,top);layout.draw(canvas);canvas.restoreToCount(saved);
    }

}
