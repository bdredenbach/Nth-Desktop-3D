package com.nth.desktop3d;

import android.content.Context;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Scene previews come from the same shader that draws the live desktop. */
@android.annotation.SuppressLint("ViewConstructor")
final class SceneCard extends LinearLayout {
    private final TextView nameView,detailsView;
    SceneCard(Context c,int mode,String description,boolean selected){
        this(c,LauncherStore.MODES[mode],description,c.getDrawable(SceneCatalog.PREVIEWS[mode]),selected);
        setTag("scene-card:"+mode);
    }
    SceneCard(Context c,String name,String description,Drawable artwork,boolean selected){
        super(c);setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);
        setPadding(Ui.dp(c,10),Ui.dp(c,10),Ui.dp(c,12),Ui.dp(c,10));
        setBackground(Ui.touch(c,Ui.crystal(c,20,selected),18));
        setSelected(selected);setClickable(true);setFocusable(true);
        setContentDescription(name+(selected?", selected":"")+(description.isEmpty()?"":". "+description));
        setElevation(new CrystalPreferences(c).shadows()?Ui.dp(c,selected?10:6):0);setCameraDistance(Ui.dp(c,2200));
        ImageView preview=new ImageView(c);preview.setImageDrawable(artwork);preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        preview.setOutlineProvider(new ViewOutlineProvider(){@Override public void getOutline(View v,Outline o){o.setRoundRect(0,0,v.getWidth(),v.getHeight(),Ui.dp(c,12));}});preview.setClipToOutline(true);
        preview.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);addView(preview,new LayoutParams(Ui.dp(c,72),-1));
        LinearLayout copy=Ui.column(c);LayoutParams cp=new LayoutParams(0,-2,1);cp.leftMargin=Ui.dp(c,14);addView(copy,cp);
        TextView title=nameView=Ui.text(c,name,15,Ui.TEXT);title.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));title.setMaxLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);copy.addView(title);
        TextView subtitle=detailsView=Ui.text(c,description,12,Ui.MUTED);subtitle.setPadding(0,Ui.dp(c,5),0,0);subtitle.setMaxLines(3);copy.addView(subtitle);
        copy.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        if(selected){ImageView check=new ImageView(c);check.setImageDrawable(new GlyphDrawable("check",Ui.ACCENT));check.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);LayoutParams p=new LayoutParams(Ui.dp(c,20),Ui.dp(c,20));p.leftMargin=Ui.dp(c,8);addView(check,p);}
    }
    void updateCopy(String title,String description){
        nameView.setText(title);detailsView.setText(description);setContentDescription(title+(description.isEmpty()?"":". "+description));
    }
    void addTo(LinearLayout parent){addTo(parent,-1);}
    void addTo(LinearLayout parent,int index){LayoutParams p=new LayoutParams(-1,Ui.dp(getContext(),108));p.bottomMargin=Ui.dp(getContext(),12);parent.addView(this,index,p);}
    @Override public CharSequence getAccessibilityClassName(){return android.widget.Button.class.getName();}
    @Override public boolean performClick(){return super.performClick();}
}
