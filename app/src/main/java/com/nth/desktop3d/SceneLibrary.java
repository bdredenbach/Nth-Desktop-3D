package com.nth.desktop3d;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Rect;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Persistent keys refer to the original scene artwork, independent of Android resource IDs. */
final class SceneLibrary {
    enum Group {
        BACKGROUNDS("Scene backgrounds"), ANIMALS("Animals"), INSECTS("Insects"), ELEMENTS("Scene elements"), OBJECTS("Objects");
        final String title;
        Group(String title){this.title=title;}
    }
    enum Action { STILL, WALK, SWIM, PULSE, FLUTTER, SWAY, DRIFT, FIREFLIES, RAIN, WEB, BIRD, RIPPLE, RAYS, FLASH, CLOCK, CRYSTAL, ORB, STAR }
    static final class Entry {
        final String key,label;
        final Group group;
        final int image,frames,mode;
        final Rect region;
        final Action action;
        Entry(String key,String label,Group group,int image,Rect region,Action action,int frames,int mode){
            this.key=key;this.label=label;this.group=group;this.image=image;this.region=region;
            this.action=action;this.frames=frames;this.mode=mode;
        }
        boolean background(){return group==Group.BACKGROUNDS;}
        boolean procedural(){return image==0;}
        Bitmap decode(Resources resources,int maxEdge){
            if(procedural())return null;
            BitmapFactory.Options opt=new BitmapFactory.Options();opt.inScaled=false;opt.inJustDecodeBounds=true;
            BitmapFactory.decodeResource(resources,image,opt);
            int w=opt.outWidth,h=opt.outHeight;
            Rect r=region==null?new Rect(0,0,w,h):region;
            opt.inJustDecodeBounds=false;opt.inSampleSize=1;
            while(Math.max(r.width()/frames,r.height())/(2*opt.inSampleSize)>=maxEdge)opt.inSampleSize*=2;
            Bitmap sheet=BitmapFactory.decodeResource(resources,image,opt);
            if(sheet==null)throw new IllegalStateException("Could not decode "+key);
            if(region==null)return sheet;
            int left=r.left*sheet.getWidth()/w,top=r.top*sheet.getHeight()/h;
            int right=(r.right*sheet.getWidth()+w-1)/w,bottom=(r.bottom*sheet.getHeight()+h-1)/h;
            Bitmap cut=Bitmap.createBitmap(sheet,left,top,right-left,bottom-top);
            if(cut!=sheet)sheet.recycle();
            return cut;
        }
    }
    private static final Map<String,Entry> entries=new LinkedHashMap<>();
    static Entry get(String key){return entries.get(key);}
    static List<Entry> list(Group group){
        List<Entry> result=new ArrayList<>();
        for(Entry entry:entries.values())if(entry.group==group)result.add(entry);
        return result;
    }
    private static Rect box(int x,int y,int w,int h){return new Rect(x,y,x+w,y+h);}
    private static void insert(Entry e){if(entries.put(e.key,e)!=null)throw new IllegalStateException(e.key);}
    private static void bg(int mode,String key,int image,Rect region){insert(new Entry(key,LauncherStore.MODES[mode],Group.BACKGROUNDS,image,region,Action.STILL,1,mode));}
    private static void item(Group group,String key,String label,int image,Rect region,Action action){insert(new Entry(key,label,group,image,region,action,1,-1));}
    static {
        bg(0,"lake",R.drawable.spatial_environment,null);
        bg(1,"chamber",R.drawable.gravity_chamber,null);
        bg(2,"orbital-sky",R.drawable.celestial_sky,box(0,0,2048,1024));
        bg(3,"pond",R.drawable.pond_bed,null);
        bg(4,"atrium",R.drawable.glass_sky,null);
        bg(5,"aurora",R.drawable.celestial_sky,box(0,1024,2048,1024));
        bg(6,"reef",R.drawable.reef_water,null);
        bg(7,"city",R.drawable.focus_city,box(0,0,1024,1536));
        bg(8,"ice",R.drawable.ice_material,null);
        bg(9,"lava",R.drawable.lava_material,null);
        bg(10,"star-field",R.drawable.celestial_sky,box(0,0,2048,1024));
        bg(11,"misty-forest",R.drawable.nature_forest,null);
        bg(12,"elm-garden",R.drawable.nature_garden,null);
        bg(13,"maple-woods",R.drawable.nature_canopy,null);
        bg(14,"watch-plate",R.drawable.nature_plate,null);
        bg(15,"storm",R.drawable.nature_storm,null);
        bg(16,"bayou",R.drawable.nature_meadow,null);
        bg(17,"dunes",R.drawable.nature_dunes,null);
        bg(18,"oil-water",R.drawable.nature_oil,box(0,0,768,768));
        bg(19,"flower-field",R.drawable.nature_wildflowers,null);
        Group fauna=Group.ANIMALS, bugs=Group.INSECTS, plants=Group.ELEMENTS, objects=Group.OBJECTS;
        String[] walkers={"Deer","Fox","Hare"};String[] walkerKeys={"deer","fox","hare"};
        for(int i=0;i<walkers.length;i++)insert(new Entry(walkerKeys[i],walkers[i],fauna,R.drawable.spatial_wildlife,box(0,i*256,512,256),Action.WALK,4,-1));
        item(fauna,"koi","Koi",R.drawable.koi_fish,null,Action.SWIM);
        item(fauna,"jelly","Jellyfish",R.drawable.jellyfish,null,Action.PULSE);
        item(fauna,"perched-frog","Treefrog on a branch",R.drawable.bayou_frog,null,Action.STILL);
        item(fauna,"soaring-bird","Soaring bird",0,null,Action.BIRD);
        item(bugs,"fireflies","Fireflies",0,null,Action.FIREFLIES);
        item(fauna,"garden-spider","Dew spider",R.drawable.dew_spider,null,Action.WALK);
        item(bugs,"darkling","Darkling beetle",R.drawable.dune_beetle,null,Action.WALK);
        for(int i=0;i<3;i++)item(bugs,new String[]{"bee","ladybird","tortoiseshell"}[i],new String[]{"Honeybee","Ladybird","Meadow butterfly"}[i],R.drawable.wildflower_insects,box(i*512,0,512,512),Action.FLUTTER);
        String[] wings={"Monarch orange","Iridescent blue","Yellow and black","Ivory","Copper and black","Midnight blue","Striped yellow","Amber mosaic","Banded orange","Brown eyespots","Cream and ochre","Black and crimson","Leaf green","Lemon yellow","Rust and cream","Emerald and black"};
        int[] top={8,174,336,500},bottom={163,330,491,674};
        for(int i=0;i<wings.length;i++)item(bugs,"canopy-wing-"+(i+1),wings[i],R.drawable.canopy_butterflies,box(i%4*256+4,top[i/4],248,bottom[i/4]-top[i/4]),Action.FLUTTER);
        String[] flowers={"Daisy","Poppy","Cornflower","Queen Anne’s lace","Buttercup","Cosmos","Meadow grass","Yarrow"};
        for(int i=0;i<flowers.length;i++)item(plants,"flower-"+(i+1),flowers[i],R.drawable.wildflower_sprigs,box(i%4*512,i/4*512,512,512),Action.SWAY);
        item(plants,"fern","Forest fern",R.drawable.canopy_fern,null,Action.SWAY);
        item(plants,"maple","Autumn maple",R.drawable.canopy_tree,null,Action.STILL);
        item(plants,"elm","Elm branches",R.drawable.dew_elm,null,Action.STILL);
        item(plants,"reed-bed","Bayou reeds",R.drawable.bayou_reeds,null,Action.SWAY);
        item(plants,"field-grass","Meadow grasses",R.drawable.wildflower_grasses,null,Action.SWAY);
        item(plants,"dune-grass","Dry dune grass",R.drawable.dune_grass,null,Action.SWAY);
        item(plants,"mountains","Alpine mountains",R.drawable.alpine_foreground,null,Action.STILL);
        item(plants,"shore","Lakeshore rocks",R.drawable.spatial_foreground,null,Action.STILL);
        item(plants,"trail","Lakeside trail",R.drawable.spatial_trail,null,Action.STILL);
        item(plants,"aurora-curtain","Aurora curtain",R.drawable.mix_aurora,null,Action.SWAY);
        item(plants,"lava-ribbon","Molten lava",R.drawable.mix_lava,null,Action.PULSE);
        item(objects,"ice-floe","Ice floe",R.drawable.mix_ice_floe,null,Action.DRIFT);
        item(plants,"mist","Low mist",R.drawable.storm_fog,null,Action.DRIFT);
        item(plants,"storm-cloud","Storm cloud",R.drawable.storm_overhang,null,Action.DRIFT);
        for(int i=0;i<6;i++)item(plants,"maple-leaf-"+(i+1),"Maple leaf "+(i+1),R.drawable.maple_leaves,box(i%3*320,i/3*320,320,320),Action.DRIFT);
        item(plants,"drizzle","Drizzle",0,null,Action.RAIN);
        item(plants,"sun-rays","Sun rays",0,null,Action.RAYS);
        item(plants,"lightning","Lightning",0,null,Action.FLASH);
        item(plants,"ripples","Water ripples",0,null,Action.RIPPLE);
        item(plants,"silk-web","Spiderweb",0,null,Action.WEB);
        item(objects,"crystal","Crystal",0,null,Action.CRYSTAL);
        item(objects,"orb","Glass orb",0,null,Action.ORB);
        item(objects,"star","Prism star",0,null,Action.STAR);
        item(objects,"timepiece","Watch dial",R.drawable.watch_dial,null,Action.CLOCK);
        item(objects,"planet","Sunlit planet",R.drawable.mix_planet,null,Action.DRIFT);
        for(int i=0;i<5;i++)item(objects,"rock-"+(i+1),"Asteroid "+(i+1),R.drawable.mix_asteroids,box(i%3*320,i/3*320,320,320),Action.DRIFT);
        item(objects,"glasses","Eyeglasses",R.drawable.optical_frame,box(0,0,1024,1024),Action.STILL);
        item(objects,"candle","Candlelit sill",R.drawable.rain_sill,null,Action.STILL);
        item(objects,"glass-shell","Glass shell",R.drawable.gravity_shell,box(192,0,192,192),Action.STILL);
        item(objects,"crack","Glass fracture",R.drawable.gravity_fracture,null,Action.STILL);
        for(int i=0;i<8;i++)item(objects,"shard-"+(i+1),"Glass shard "+(i+1),R.drawable.gravity_shards,box(192,i*192,192,192),Action.DRIFT);
    }
    private SceneLibrary(){}
}
