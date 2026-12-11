package com.nth.desktop3d;

import android.app.AlertDialog;
import android.content.Context;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** Scrollable launcher menu with the same window, geometry and material as scene settings. */
final class SceneMenu {
    final AlertDialog dialog;
    final LinearLayout rows;
    private final LinearLayout surface;
    private final Context context;
    private final String title;

    SceneMenu(Context context, String title, Runnable askNota) {
        this.context=context;
        this.title=title;
        dialog=new AlertDialog.Builder(context).create();
        surface=Ui.column(context);
        surface.setPadding(Ui.dp(context,12),Ui.dp(context,12),Ui.dp(context,12),Ui.dp(context,16));
        dialog.setView(surface,0,0,0,0);
        LinearLayout heading=Ui.row(context);
        Ui.addPanelTitle(heading,title,askNota==null?null:()->{dialog.dismiss();askNota.run();});
        int size=Ui.dp(context,48);
        heading.addView(Ui.icon(context,"close","Close "+title,dialog::dismiss),new LinearLayout.LayoutParams(size,size));
        surface.addView(heading);
        rows=Ui.column(context);
        ScrollView scroll=new ScrollView(context);
        scroll.addView(rows);
        surface.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    }

    void action(String label,Runnable action) {
        Button button=OptionStyle.row(context,label,()->{dialog.dismiss();action.run();});
        button.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams space=new LinearLayout.LayoutParams(-1,-2);space.bottomMargin=Ui.dp(context,6);rows.addView(button,space);
    }

    AlertDialog show() {
        if(context instanceof MainActivity)((MainActivity)context).presentAreaMenu(dialog,surface,title);
        else Ui.themeDialog(dialog);
        return dialog;
    }
}
