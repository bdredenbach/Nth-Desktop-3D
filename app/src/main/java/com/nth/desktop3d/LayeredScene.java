package com.nth.desktop3d;

import android.content.Context;
import android.util.AtomicFile;
import android.util.Base64;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** One self-contained scene: bounded copied images, normalized placement, independent depth. */
final class LayeredScene {
    static final int MAX_OBJECTS=12, MAX_BYTES=8*1024*1024;
    static final class ObjectLayer {
        String id=UUID.randomUUID().toString(), kind="crystal", name="Crystal";
        float x=.5f,y=.5f,size=.24f,depth=.7f,rotation,opacity=1,motionAmount=.35f,motionSpeed=.35f;int movement;
        String ingredient="";
        byte[] image;
        JSONObject json()throws Exception {
            JSONObject j=new JSONObject().put("id",id).put("kind",kind).put("name",name).put("x",x).put("y",y).put("size",size).put("depth",depth).put("rotation",rotation).put("opacity",opacity).put("movement",movement).put("motionAmount",motionAmount).put("motionSpeed",motionSpeed);
            if(!ingredient.isEmpty())j.put("ingredient",ingredient);
            if(image!=null)j.put("image",asset(image));return j;
        }
    }
    static final class Document {
        String sceneId="",title="",description="";
        byte[] cover;
        String displayName(){return title.trim().isEmpty()?"My layered scene":title.trim();}
        String base="",blend="";boolean liveBase;float blendAmount=.35f;
        byte[] background;int fit,shaftSide;float backgroundDepth=.15f,strength=.6f,caustics,lightSpeed=.5f,shafts,shaftSpeed=.5f;boolean motion=true,animate=true;int lightColor=0xB7E6FF;float lightIntensity,lightAngle=315;
        final List<ObjectLayer> objects=new ArrayList<>();
        boolean usesLibrary(){
            if(!base.isEmpty()||!blend.isEmpty()||objects.size()>6)return true;
            for(ObjectLayer o:objects)if(!o.ingredient.isEmpty())return true;
            return false;
        }
        JSONObject json()throws Exception {
            JSONObject j=new JSONObject().put("format","nth-layered-scene").put("version",usesLibrary()?3:2).put("fit",fit).put("backgroundDepth",backgroundDepth).put("strength",strength).put("motion",motion).put("caustics",caustics).put("lightSpeed",lightSpeed).put("shafts",shafts).put("shaftSpeed",shaftSpeed).put("shaftSide",shaftSide).put("animate",animate).put("lightColor",lightColor).put("lightIntensity",lightIntensity).put("lightAngle",lightAngle);
            if(!sceneId.isEmpty())j.put("sceneId",sceneId);
            if(!title.isEmpty())j.put("title",title);
            if(!description.isEmpty())j.put("description",description);
            if(cover!=null)j.put("cover",Base64.encodeToString(cover,Base64.NO_WRAP));
            if(!base.isEmpty())j.put("base",base).put("liveBase",liveBase);
            if(!blend.isEmpty())j.put("blend",blend).put("blendAmount",blendAmount);
            if(background!=null)j.put("background",asset(background));JSONArray a=new JSONArray();for(ObjectLayer o:objects)a.put(o.json());return j.put("objects",a);
        }
    }
    static JSONObject asset(byte[] bytes)throws Exception{return new JSONObject().put("sha256",DesktopBackup.digest(bytes)).put("data",Base64.encodeToString(bytes,Base64.NO_WRAP));}
    static Document copy(Document source){Document d=new Document();d.sceneId=source.sceneId;d.title=source.title;d.description=source.description;d.cover=source.cover;d.base=source.base;d.blend=source.blend;d.liveBase=source.liveBase;d.blendAmount=source.blendAmount;d.background=source.background;d.fit=source.fit;d.backgroundDepth=source.backgroundDepth;d.strength=source.strength;d.motion=source.motion;d.caustics=source.caustics;d.lightSpeed=source.lightSpeed;d.shafts=source.shafts;d.shaftSpeed=source.shaftSpeed;d.shaftSide=source.shaftSide;d.animate=source.animate;d.lightColor=source.lightColor;d.lightIntensity=source.lightIntensity;d.lightAngle=source.lightAngle;for(ObjectLayer o:source.objects){ObjectLayer n=new ObjectLayer();n.ingredient=o.ingredient;n.id=o.id;n.kind=o.kind;n.name=o.name;n.x=o.x;n.y=o.y;n.size=o.size;n.depth=o.depth;n.rotation=o.rotation;n.opacity=o.opacity;n.movement=o.movement;n.motionAmount=o.motionAmount;n.motionSpeed=o.motionSpeed;n.image=o.image;d.objects.add(n);}return d;}
    private static byte[] image(JSONObject j,boolean foreground)throws Exception {
        String encoded=DesktopBackup.text(j,"data",3*1024*1024);byte[] bytes=Base64.decode(encoded,Base64.DEFAULT);
        if(!DesktopBackup.digest(bytes).equals(DesktopBackup.text(j,"sha256",64)))throw new IOException("Scene image checksum failed");WallpaperStore.validate(bytes);
        if(foreground&&bytes.length>1024*1024)throw new IOException("Object image is too large");return bytes;
    }
    static Document parse(JSONObject j)throws Exception {
        if(!"nth-layered-scene".equals(j.optString("format"))||(j.optInt("version")<1||j.optInt("version")>3))throw new JSONException("Unsupported scene");
        Document d=new Document();
        if(j.has("sceneId")){
            d.sceneId=DesktopBackup.text(j,"sceneId",36);
            if(!SceneShelf.validId(d.sceneId))throw new JSONException("Invalid saved scene ID");
        }
        if(j.has("title"))d.title=DesktopBackup.text(j,"title",80);
        if(j.has("description"))d.description=DesktopBackup.text(j,"description",320);
        if(j.has("cover")){
            d.cover=Base64.decode(DesktopBackup.text(j,"cover",256*1024),Base64.DEFAULT);
            android.graphics.BitmapFactory.Options bounds=new android.graphics.BitmapFactory.Options();bounds.inJustDecodeBounds=true;
            android.graphics.BitmapFactory.decodeByteArray(d.cover,0,d.cover.length,bounds);
            if(bounds.outWidth<1||bounds.outHeight<1||bounds.outWidth>512||bounds.outHeight>512)throw new IOException("Invalid scene cover");
            WallpaperStore.validate(d.cover);
        }
        if(j.has("animate")){if(!(j.get("animate") instanceof Boolean))throw new JSONException("Invalid object animation");d.animate=j.getBoolean("animate");}d.lightColor=j.has("lightColor")?DesktopBackup.integer(j,"lightColor",0,0xFFFFFF):0xB7E6FF;d.lightIntensity=j.has("lightIntensity")?number(j,"lightIntensity",0,1):0;d.lightAngle=j.has("lightAngle")?number(j,"lightAngle",0,360):315;d.fit=DesktopBackup.integer(j,"fit",0,1);d.backgroundDepth=number(j,"backgroundDepth",0,1);d.strength=number(j,"strength",0,1);
        if(!(j.get("motion") instanceof Boolean))throw new JSONException("Invalid scene motion");d.motion=j.getBoolean("motion");d.caustics=j.has("caustics")?number(j,"caustics",0,1):0;d.lightSpeed=j.has("lightSpeed")?number(j,"lightSpeed",0,1):.5f;d.shafts=j.has("shafts")?number(j,"shafts",0,1):0;d.shaftSpeed=j.has("shaftSpeed")?number(j,"shaftSpeed",0,1):.5f;d.shaftSide=j.has("shaftSide")?DesktopBackup.integer(j,"shaftSide",0,2):0;if(j.has("background"))d.background=image(j.getJSONObject("background"),false);
        if(j.has("base")){d.base=libraryKey(j,"base",true);if(d.background!=null)throw new JSONException("Two base backgrounds");}
        if(j.has("liveBase")){if(d.base.isEmpty()||!(j.get("liveBase") instanceof Boolean))throw new JSONException("Invalid live backdrop");d.liveBase=j.getBoolean("liveBase");}
        if(j.has("blend")){d.blend=libraryKey(j,"blend",true);d.blendAmount=number(j,"blendAmount",0,1);}
        JSONArray objects=j.getJSONArray("objects");if(objects.length()>MAX_OBJECTS)throw new JSONException("Too many scene objects");Set<String> ids=new HashSet<>();
        for(int i=0;i<objects.length();i++){
            JSONObject raw=objects.getJSONObject(i);ObjectLayer o=new ObjectLayer();o.id=DesktopBackup.text(raw,"id",100);if(o.id.isEmpty()||!ids.add(o.id))throw new JSONException("Duplicate scene object");
            o.kind=DesktopBackup.text(raw,"kind",20);if(!Arrays.asList("crystal","orb","star","image","ingredient").contains(o.kind))throw new JSONException("Invalid scene object");o.name=DesktopBackup.text(raw,"name",100);
            o.x=number(raw,"x",0,1);o.y=number(raw,"y",0,1);o.size=number(raw,"size",.08f,.85f);o.depth=number(raw,"depth",0,1);o.rotation=number(raw,"rotation",-180,180);o.opacity=raw.has("opacity")?number(raw,"opacity",0,1):1;
            o.movement=raw.has("movement")?DesktopBackup.integer(raw,"movement",0,"ingredient".equals(o.kind)?4:3):0;o.motionAmount=raw.has("motionAmount")?number(raw,"motionAmount",0,1):.35f;o.motionSpeed=raw.has("motionSpeed")?number(raw,"motionSpeed",0,1):.35f;
            if("ingredient".equals(o.kind))o.ingredient=libraryKey(raw,"ingredient",false);else if(raw.has("ingredient"))throw new JSONException("Unexpected library item");
            if("image".equals(o.kind))o.image=image(raw.getJSONObject("image"),true);else if(raw.has("image"))throw new JSONException("Unexpected object image");d.objects.add(o);
        }
        if(j.toString().getBytes(StandardCharsets.UTF_8).length>MAX_BYTES)throw new IOException("Scene is too large");return d;
    }
    private static String libraryKey(JSONObject j,String field,boolean background)throws JSONException {
        String key=j.getString(field);SceneLibrary.Entry entry=SceneLibrary.get(key);
        if(entry==null||entry.background()!=background)throw new JSONException("Unknown scene "+field);
        return key;
    }
    private static float number(JSONObject j,String key,float min,float max)throws JSONException {Object v=j.get(key);if(!(v instanceof Number))throw new JSONException("Invalid "+key);float f=((Number)v).floatValue();if(!Float.isFinite(f)||f<min||f>max)throw new JSONException("Invalid "+key);return f;}
    static File file(Context c,boolean draft){return new File(c.getFilesDir(),draft?"layered-scene-draft.json":"layered-scene.json");}
    static Document read(Context c,boolean draft)throws Exception {
        return readFile(file(c,draft));
    }
    static Document readFile(File f)throws Exception {
        if(!f.exists())return null;try(InputStream in=new AtomicFile(f).openRead()){return parse(new JSONObject(new String(WallpaperStore.read(in,MAX_BYTES),StandardCharsets.UTF_8)));}
    }
    static void write(Context c,Document d,boolean draft)throws Exception {
        writeFile(file(c,draft),d);
    }
    static void writeFile(File file,Document d)throws Exception {
        AtomicFile f=new AtomicFile(file);if(d==null){f.delete();return;}JSONObject j=d.json();parse(j);byte[] bytes=j.toString().getBytes(StandardCharsets.UTF_8);FileOutputStream out=null;
        try{out=f.startWrite();out.write(bytes);f.finishWrite(out);}catch(IOException error){if(out!=null)f.failWrite(out);throw error;}
    }
    private LayeredScene(){}
}
