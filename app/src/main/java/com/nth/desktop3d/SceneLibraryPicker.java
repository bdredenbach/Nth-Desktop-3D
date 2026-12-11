package com.nth.desktop3d;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.util.LruCache;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** A recycled thumbnail grid. Only visible choices request a small decode. */
final class SceneLibraryPicker {
    static AlertDialog open(Context context,SceneLibrary.Group group,Consumer<SceneLibrary.Entry> pick){
        List<SceneLibrary.Entry> entries=SceneLibrary.list(group);
        GridView grid=new GridView(context);
        grid.setPadding(Ui.dp(context,8),Ui.dp(context,8),Ui.dp(context,8),Ui.dp(context,8));
        grid.setDrawSelectorOnTop(true);grid.setSelector(Ui.touch(context,null,14));
        grid.setNumColumns(GridView.AUTO_FIT);grid.setColumnWidth(Ui.dp(context,112));
        grid.setVerticalSpacing(Ui.dp(context,6));grid.setHorizontalSpacing(Ui.dp(context,6));
        AlertDialog dialog=new AlertDialog.Builder(context).setTitle(group.title).setView(grid).setNegativeButton("Cancel",null).create();
        ExecutorService worker=Executors.newSingleThreadExecutor();
        LruCache<String,Bitmap> thumbnails=new LruCache<>(40);
        grid.setAdapter(new BaseAdapter(){
            public int getCount(){return entries.size();}
            public Object getItem(int p){return entries.get(p);}
            public long getItemId(int p){return p;}
            public View getView(int p,View recycled,ViewGroup parent){
                LinearLayout cell=(LinearLayout)recycled;
                if(cell==null){
                    cell=Ui.column(context);cell.setGravity(Gravity.CENTER);cell.setBackground(OptionStyle.card(context));cell.setClipToOutline(true);
                    cell.setLayoutParams(new AbsListView.LayoutParams(-1,Ui.dp(context,112)));
                    ImageView image=new ImageView(context);cell.addView(image,new LinearLayout.LayoutParams(-1,Ui.dp(context,73)));
                    TextView name=Ui.text(context,"",12,0xFFF0F3F2);name.setGravity(Gravity.CENTER);name.setMaxLines(2);cell.addView(name,new LinearLayout.LayoutParams(-1,Ui.dp(context,36)));
                }
                SceneLibrary.Entry entry=entries.get(p);cell.setContentDescription(entry.label);cell.setTag(entry.key);
                ImageView image=(ImageView)cell.getChildAt(0);image.setTag(entry.key);
                image.setScaleType(entry.background()?ImageView.ScaleType.CENTER_CROP:ImageView.ScaleType.FIT_CENTER);
                ((TextView)cell.getChildAt(1)).setText(entry.label);Bitmap cached=thumbnails.get(entry.key);image.setImageBitmap(cached);
                if(cached==null&&!worker.isShutdown())worker.execute(()->{
                    Bitmap thumb=thumbnails.get(entry.key);
                    if(thumb==null){
                        Bitmap b=entry.decode(context.getResources(),120);
                        if(entry.background())thumb=b;
                        else{
                            thumb=Bitmap.createBitmap(152,108,Bitmap.Config.ARGB_8888);new IngredientArt().draw(new Canvas(thumb),entry,b,new RectF(23,1,129,107),0);
                            if(b!=null)b.recycle();
                        }
                        thumbnails.put(entry.key,thumb);
                    }
                    final Bitmap result=thumb;image.post(()->{if(!worker.isShutdown()&&entry.key.equals(image.getTag()))image.setImageBitmap(result);});
                });
                return cell;
            }
        });
        grid.setOnItemClickListener((parent,view,index,id)->{dialog.dismiss();pick.accept(entries.get(index));});
        dialog.setOnDismissListener(ignored->worker.shutdownNow());
        Ui.themeDialog(dialog);return dialog;
    }
    private SceneLibraryPicker(){}
}
