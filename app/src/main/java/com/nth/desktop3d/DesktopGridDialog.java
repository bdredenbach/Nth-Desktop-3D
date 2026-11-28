package com.nth.desktop3d;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Preview a grid without touching the live workspace until Apply. */
final class DesktopGridDialog {
    interface Apply { void grid(int columns,int rows,boolean subgrid); }

    static AlertDialog show(Context context,int columns,int rows,boolean subgrid,Apply apply){
        LinearLayout content=Ui.column(context);
        int pad=Ui.dp(context,16),control=Ui.dp(context,48);
        content.setPadding(pad,pad,pad,0);
        LinearLayout layout=Ui.row(context);
        GridPreview preview=new GridPreview(context,columns,rows,subgrid);
        int height=Ui.dp(context,context.getResources().getConfiguration().orientation==
                android.content.res.Configuration.ORIENTATION_LANDSCAPE?144:208);
        layout.addView(preview,new LinearLayout.LayoutParams(0,height,1));
        LinearLayout vertical=Ui.column(context);
        vertical.setGravity(Gravity.CENTER);
        layout.addView(vertical,new LinearLayout.LayoutParams(control,height));
        content.addView(layout);
        LinearLayout horizontal=Ui.row(context);
        horizontal.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams below=new LinearLayout.LayoutParams(-1,control);
        below.rightMargin=control;
        content.addView(horizontal,below);

        Button moreRows=step(context,"+","Add row");
        TextView rowCount=number(context);
        Button fewerRows=step(context,"−","Remove row");
        vertical.addView(moreRows,control,control);vertical.addView(rowCount,control,control);vertical.addView(fewerRows,control,control);
        Button fewerColumns=step(context,"−","Remove column");
        TextView columnCount=number(context);
        Button moreColumns=step(context,"+","Add column");
        horizontal.addView(fewerColumns,control,control);horizontal.addView(columnCount,new LinearLayout.LayoutParams(0,control,1));horizontal.addView(moreColumns,control,control);

        Runnable refresh=()->{
            rowCount.setText(String.valueOf(preview.rows));rowCount.setContentDescription(preview.rows+" rows");
            columnCount.setText(String.valueOf(preview.columns));columnCount.setContentDescription(preview.columns+" columns");
            enable(moreRows,preview.rows<12);enable(fewerRows,preview.rows>1);
            enable(moreColumns,preview.columns<12);enable(fewerColumns,preview.columns>3);
            preview.setContentDescription(preview.columns+" columns by "+preview.rows+" rows");
            preview.invalidate();
        };
        moreRows.setOnClickListener(v->{preview.rows++;refresh.run();});
        fewerRows.setOnClickListener(v->{preview.rows--;refresh.run();});
        moreColumns.setOnClickListener(v->{preview.columns++;refresh.run();});
        fewerColumns.setOnClickListener(v->{preview.columns--;refresh.run();});
        refresh.run();

        CheckBox half=new CheckBox(context);half.setText("Subgrid positioning");half.setTextColor(Ui.TEXT);half.setMinHeight(control);
        half.setChecked(subgrid);half.setOnCheckedChangeListener((button,on)->{preview.half=on;preview.invalidate();});
        content.addView(half);
        TextView detail=Ui.text(context,"Place apps, folders and widgets halfway between rows or columns. Crowded desktops use closer rows to keep every item on screen.",14,Ui.MUTED);
        content.addView(detail);
        ScrollView scroll=new ScrollView(context);scroll.addView(content);
        AlertDialog dialog=new AlertDialog.Builder(context).setTitle("Desktop grid").setView(scroll)
                .setNegativeButton("Cancel",null).setPositiveButton("Apply",(d,which)->apply.grid(preview.columns,preview.rows,half.isChecked())).create();
        return Ui.themeDialog(dialog);
    }
    private static void enable(Button button,boolean enabled){
        button.setEnabled(enabled);button.setAlpha(enabled?1:.35f);
    }
    private static TextView number(Context c){
        TextView n=Ui.text(c,"",16,Ui.TEXT);n.setGravity(Gravity.CENTER);n.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);return n;
    }
    private static Button step(Context c,String label,String description){
        Button b=new Button(c);b.setBackground(Ui.touch(c,Ui.crystal(c,12,false),12));b.setTextColor(Ui.TEXT);b.setText(label);b.setContentDescription(description);b.setPadding(0,0,0,0);b.setTextSize(22);return b;
    }
    private static final class GridPreview extends View {
        int columns,rows;boolean half;
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final int accent;final float density;
        GridPreview(Context c,int columns,int rows,boolean half){
            super(c);this.columns=columns;this.rows=rows;this.half=half;
            accent=Ui.accent(c);density=c.getResources().getDisplayMetrics().density;
            setBackground(Ui.crystal(c,16,false));
        }
        @Override protected void onDraw(Canvas canvas){
            float inset=8*density,w=(getWidth()-2*inset)/columns,h=(getHeight()-2*inset)/rows;
            if(w<=0||h<=0)return;
            float gap=Math.min(2*density,Math.min(w,h)/6),radius=Math.min(5*density,Math.min(w,h)/4);
            paint.setStrokeWidth(density);
            for(int y=0;y<rows;y++)for(int x=0;x<columns;x++){
                float l=inset+x*w+gap,t=inset+y*h+gap,r=inset+(x+1)*w-gap,b=inset+(y+1)*h-gap;
                paint.setStyle(Paint.Style.FILL);paint.setColor(0x59487590);canvas.drawRoundRect(l,t,r,b,radius,radius,paint);
                paint.setStyle(Paint.Style.STROKE);paint.setColor(0xB2C4E6F7);canvas.drawRoundRect(l,t,r,b,radius,radius,paint);
            }
            if(half){
                paint.setStyle(Paint.Style.FILL);paint.setColor(accent);
                for(int y=1;y<rows;y++)for(int x=1;x<columns;x++)canvas.drawCircle(inset+x*w,inset+y*h,1.6f*density,paint);
            }
        }
    }
}
