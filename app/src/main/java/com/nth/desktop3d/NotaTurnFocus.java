package com.nth.desktop3d;

import org.json.JSONException;
import org.json.JSONObject;

/** The setting or help topic referred to by a short reply in this conversation. */
final class NotaTurnFocus {
    final String id,undoToken;
    final int before,applied,step;
    NotaTurnFocus(String id){this(id,0,0,0,"");}
    NotaTurnFocus(String id,int before,int applied,int step,String undoToken){
        this.id=id;this.before=before;this.applied=applied;this.step=step;this.undoToken=undoToken;
    }
    boolean icons(){return iconId(id);}
    static boolean iconId(String id){return "icon_size".equals(id)||"drawer_icon_size".equals(id)||"folder_icon_size".equals(id);}
    static boolean supported(String id){
        return id!=null&&(iconId(id)||NotaDeviceHelp.fromFocus(id)!=null||id.matches("desktop_labels|drawer_labels|folder_labels|drawer_scroll|dock_content|show_dock|tilt|lock_layout|reduced_motion|label_size|shortcut_help|folder_help|discover_help|last_launcher_change"));
    }
    boolean labels(){return id.endsWith("_labels");}
    boolean canUndo(SettingsModel model){
        return !undoToken.isEmpty() && undoToken.equals(model.undoToken()) && (id.equals("last_launcher_change") || model.value(id)==applied);
    }
    JSONObject json()throws JSONException{
        return new JSONObject().put("id",id).put("before",before).put("applied",applied).put("step",step).put("undo",undoToken);
    }
    static NotaTurnFocus read(JSONObject json){
        if(json==null || !supported(json.optString("id")))return null;
        return new NotaTurnFocus(json.optString("id"),json.optInt("before"),json.optInt("applied"),Integer.signum(json.optInt("step")),json.optString("undo"));
    }
}
