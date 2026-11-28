package com.nth.desktop3d;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class BatchAppsView extends LinearLayout {
    interface Host {
        void layoutChanged();
        void uninstall(ArrayList<String> appKeys);
    }

    final LauncherStore.Item source;
    final String drawerQuery;
    private final MainActivity activity;
    private final LauncherStore store;
    private final AppCatalog catalog;
    private final Host host;
    private final EditText search;
    private final Button all,actions;
    private final ListView list;
    private final TextView empty;
    private final Rows adapter=new Rows();
    private final Map<String,LauncherStore.Item> choices=new LinkedHashMap<>();
    private final List<LauncherStore.Item> visible=new ArrayList<>();
    private final Set<String> selected=new LinkedHashSet<>();

    BatchAppsView(MainActivity activity,LauncherStore store,AppCatalog catalog,LauncherStore.Item source,
                  String drawerQuery,Bundle state,Host host){
        super(activity);
        this.activity=activity;
        this.store=store;
        this.catalog=catalog;
        this.source=source;
        this.drawerQuery=drawerQuery;
        this.host=host;
        setOrientation(VERTICAL);
        setFocusableInTouchMode(true);
        ArrayList<String> saved=state.getStringArrayList("selected");
        if(saved!=null)selected.addAll(saved);
        search=new EditText(activity);
        search.setSingleLine(true);
        search.setHint("Filter apps");
        search.setContentDescription("Filter apps");
        search.setTextColor(Ui.TEXT);
        search.setText(state.getString("query",drawerQuery));
        addView(search,new LayoutParams(-1,-2));
        LinearLayout toolbar=Ui.row(activity);
        all=Ui.quiet(activity,"Select all",this::toggleVisible);
        actions=Ui.primary(activity,"Actions",this::showActions);
        toolbar.addView(all,new LayoutParams(0,-2,1));
        toolbar.addView(actions,new LayoutParams(0,-2,1));
        addView(toolbar);
        empty=Ui.text(activity,"No matching apps",15,Ui.MUTED);
        empty.setGravity(Gravity.CENTER);
        addView(empty,new LayoutParams(-1,-2));
        list=new ListView(activity);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent,row,pos,id)->{
            String key=idOf(visible.get(pos));
            if(!selected.remove(key))selected.add(key);
            updateSelection();
        });
        addView(list,new LayoutParams(-1,0,1));
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){filter();}
            public void afterTextChanged(Editable e){}
        });
        refresh();
        requestFocus();
    }

    Bundle state(){
        Bundle out=new Bundle();
        out.putString("source",source==null?null:source.id);
        out.putString("drawerQuery",drawerQuery);
        out.putString("query",search.getText().toString());
        out.putStringArrayList("selected",new ArrayList<>(selected));
        return out;
    }

    void refresh(){
        choices.clear();
        if(source==null){
            for(AppCatalog.Entry entry:catalog.entries)choices.put(entry.key,new LauncherStore.Item(entry.key,entry.label));
        }else{
            for(LauncherStore.Item item:FolderOrder.items(source,store.preferences))
                if(!item.folder()&&!item.card())choices.put(item.id,item);
        }
        // The drawer catalog loads asynchronously after Activity recreation.
        if(source!=null || !catalog.entries.isEmpty())selected.retainAll(choices.keySet());
        filter();
    }

    private String idOf(LauncherStore.Item item){return source==null?item.key:item.id;}

    private void filter(){
        visible.clear();
        String query=search.getText().toString();
        for(LauncherStore.Item item:choices.values())if(LocalSearch.matches(query,item.label,""))visible.add(item);
        empty.setVisibility(visible.isEmpty()?VISIBLE:GONE);
        updateSelection();
    }

    private boolean allVisible(){
        if(visible.isEmpty())return false;
        for(LauncherStore.Item item:visible)if(!selected.contains(idOf(item)))return false;
        return true;
    }

    private void toggleVisible(){
        boolean clear=allVisible();
        for(LauncherStore.Item item:visible){
            if(clear)selected.remove(idOf(item));
            else selected.add(idOf(item));
        }
        updateSelection();
    }

    private void updateSelection(){
        all.setEnabled(!visible.isEmpty());
        all.setText(allVisible()?"Deselect visible":"Select visible");
        actions.setEnabled(!selected.isEmpty()&&!choices.isEmpty());
        actions.setText("Actions ("+selected.size()+")");
        adapter.notifyDataSetChanged();
    }

    private final class Rows extends BaseAdapter {
        public int getCount(){return visible.size();}
        public LauncherStore.Item getItem(int position){return visible.get(position);}
        public long getItemId(int position){return position;}
        public View getView(int position,View old,ViewGroup parent){
            LinearLayout row=(LinearLayout)old;
            if(row==null){
                row=Ui.row(activity);
                row.setMinimumHeight(Ui.dp(activity,52));
                row.addView(new ImageView(activity),new LayoutParams(Ui.dp(activity,40),Ui.dp(activity,40)));
                TextView label=Ui.text(activity,"",16,Ui.TEXT);
                label.setPadding(Ui.dp(activity,12),0,Ui.dp(activity,8),0);
                row.addView(label,new LayoutParams(0,-2,1));
                CheckBox check=new CheckBox(activity);
                check.setClickable(false);
                check.setFocusable(false);
                check.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
                row.addView(check);
            }
            LauncherStore.Item item=getItem(position);
            android.graphics.drawable.Drawable icon=catalog.icon(item);
            ((ImageView)row.getChildAt(0)).setImageDrawable(icon==null?new IconTile.BuiltinIcon(item.key):icon);
            ((TextView)row.getChildAt(1)).setText(item.label);
            boolean checked=selected.contains(idOf(item));
            ((CheckBox)row.getChildAt(2)).setChecked(checked);
            row.setContentDescription(item.label+(checked?", selected":", not selected"));
            return row;
        }
    }

    private void showActions(){
        List<LauncherStore.Item> items=new ArrayList<>();
        Map<String,String> uninstallable=new LinkedHashMap<>();
        for(String id:selected){
            LauncherStore.Item item=choices.get(id);
            if(item==null)continue;
            items.add(item);
            AppCatalog.Entry app=catalog.find(item.key);
            if(app!=null&&app.component!=null){
                int profile=item.key.lastIndexOf('@');
                if(profile>=0)uninstallable.putIfAbsent(app.component.getPackageName()+item.key.substring(profile),item.key);
            }
        }
        if(items.isEmpty())return;
        List<String> labels=new ArrayList<>();
        List<Runnable> commands=new ArrayList<>();
        String verb=source==null?"Add":"Move";
        if(store.folders().stream().anyMatch(folder->folder!=source)){
            labels.add(verb+" to folder");commands.add(()->chooseFolder(items));
        }
        labels.add(verb+" to desktop");commands.add(()->chooseDesktop(items));
        labels.add("Create folder from selection");commands.add(()->newFolder(items));
        if(!uninstallable.isEmpty()){
            labels.add("Uninstall ("+uninstallable.size()+")");
            commands.add(()->confirmUninstall(new ArrayList<>(uninstallable.values())));
        }
        Ui.themeDialog(new AlertDialog.Builder(activity).setTitle(items.size()+" selected")
                .setItems(labels.toArray(new String[0]),(d,n)->commands.get(n).run()).setNegativeButton("Cancel",null).create());
    }

    private void chooseFolder(List<LauncherStore.Item> items){
        List<LauncherStore.Item> folders=store.folders();folders.remove(source);
        String[] names=new String[folders.size()];
        for(int i=0;i<folders.size();i++){
            LauncherStore.Item folder=folders.get(i);
            String place="Dock";
            for(int p=0;p<store.pageCount();p++)if(store.pages.get(p).contains(folder)){place=store.pageName(p);break;}
            names[i]=folder.label+" · "+place;
        }
        Ui.themeDialog(new AlertDialog.Builder(activity).setTitle("Choose folder").setItems(names,
                (d,n)->transfer(items,folders.get(n),store.page,null)).setNegativeButton("Cancel",null).create());
    }

    private void chooseDesktop(List<LauncherStore.Item> items){
        String[] names=new String[store.pageCount()];
        for(int i=0;i<names.length;i++)names[i]=store.pageName(i);
        Ui.themeDialog(new AlertDialog.Builder(activity).setTitle("Choose desktop").setItems(names,
                (d,n)->transfer(items,null,n,null)).setNegativeButton("Cancel",null).create());
    }

    private void newFolder(List<LauncherStore.Item> items){
        EditText name=new EditText(activity);
        name.setSingleLine(true);
        name.setHint("Folder name");
        name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(60)});
        AlertDialog dialog=Ui.themeDialog(new AlertDialog.Builder(activity).setTitle("New folder on "+store.pageName(store.page))
                .setView(name).setPositiveButton("Create",null).setNegativeButton("Cancel",null).create());
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String label=name.getText().toString().trim();
            if(label.isEmpty()){name.setError("Enter a folder name");return;}
            dialog.dismiss();transfer(items,null,store.page,label);
        });
    }

    private void transfer(List<LauncherStore.Item> items,LauncherStore.Item destination,int page,String name){
        BatchShortcuts.Result result=BatchShortcuts.transfer(store,source,items,destination,page,name);
        if(result.problem!=null){activity.toast(result.problem);return;}
        for(LauncherStore.Item item:result.added)selected.remove(idOf(item));
        if(!result.added.isEmpty())host.layoutChanged();
        String target=name!=null?name:destination!=null?destination.label:store.pageName(page);
        String message=(source==null?"Added ":"Moved ")+result.added.size()+" to "+target;
        if(result.duplicates>0)message+=". Already there: "+result.duplicates;
        activity.toast(message);
        refresh();
    }

    private void confirmUninstall(ArrayList<String> keys){
        Ui.themeDialog(new AlertDialog.Builder(activity).setTitle("Uninstall "+keys.size()+" selected app"+(keys.size()==1?"":"s")+"?")
                .setMessage("Android will ask about each app. Cancel any prompt to stop the remaining uninstalls.")
                .setNegativeButton("Cancel",null).setPositiveButton("Continue",(d,w)->host.uninstall(keys)).create());
    }
}
