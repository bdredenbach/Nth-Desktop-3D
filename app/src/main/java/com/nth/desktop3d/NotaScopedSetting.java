package com.nth.desktop3d;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A single target and operation, parsed before looking up or writing its saved value. */
final class NotaScopedSetting {
    enum Operation { READ, EXPLAIN, SET, STEP, CONFLICT, FOLDER_NAMES, WRONG_UNIT }
    final String area, setting;
    final Operation operation;
    final int amount;

    private static final String AREA="home|drawer|folder";
    private static final String ICON="(?:icon size|icons?)";
    private static final String LABEL="(?:label size|labels?|names|words|text)";
    private static final Pattern NOUN=Pattern.compile(
        "\\b(?:("+AREA+") ("+ICON+"|"+LABEL+")|("+ICON+"|"+LABEL+") (?:in|on|inside) ("+AREA+")|("+ICON+"))\\b");
    private static final Pattern EXCEPTION=Pattern.compile(
        "(?:,? (?:but |and )?)(?:leave|keep) ("+AREA+") (?:alone|unchanged|as (?:it is|they are))$");
    private static final Pattern NUMBER=Pattern.compile("(?:set|make|change) @ (?:to |at )?(-?[0-9]{1,6})(%| percent| sp)?");
    private static final Pattern ADJUST=Pattern.compile(
        "(?:make @ (?:a (?:little|notch|bit) )?(bigger|larger|smaller)|(?:bump|move|turn|nudge) @ (up|down)(?: (?:a little|(?:a|one) (?:notch|step)))?|(enlarge|increase|shrink|decrease|reduce) @)(?: by (?:one|a) (?:step|notch))?");
    private NotaScopedSetting(String area,String setting,Operation op,int value){
        this.area=area;this.setting=setting;operation=op;amount=value;
    }
    private static String normalize(String text){
        return text.replace("first screen","home").replace("home screen","home").replace("desktop","home").replace("app drawer","drawer")
            .replace("full app list","drawer").replace("folders","folder").replaceAll("\\b(?:my|the) ","")
            .replaceAll("(names|words|text|labels) under (?:apps|icons) (?:in|on) ", "$1 in ")
            .replaceAll("(names|words|text|labels) under (home|drawer|folder) icons","$2 $1")
            .replaceAll("\\bapp (names|labels)\\b", "$1")
            .replaceAll("\\s+"," ").trim();
    }
    static String scope(String words){
        String area=normalize(words).replaceFirst("^i meant ","").replaceFirst("^(?:only |just )?(?:the )?(?:ones |icons )?","")
            .replaceFirst("^(?:in|inside|on) ","");
        if(area.matches("1|first(?: one)?"))return "home";
        if(area.matches("2|second(?: one)?"))return "drawer";
        if(area.matches("3|third(?: one)?"))return "folder";
        return area.matches(AREA)?area:null;
    }
    static NotaScopedSetting parse(String words){
        String request=normalize(words)
            .replaceFirst("^((?:leave|keep) (?:home|drawer|folder) (?:alone|unchanged))[, ]+(?:and |then )?(.+)$","$2 but $1")
            .replaceFirst(" but (?:do not|don['’]t) (?:touch|change) (home|drawer|folder)$"," but leave $1 alone")
            .replaceFirst("^(?:in|inside|on) (home|drawer|folder), (what size (?:are|is)) (icons?)(?: set to)?$","$2 $1 $3")
            .replaceFirst("^are (names|labels) (?:turned |switched )?on (?:in|inside|on) (home|folder|drawer)(?: right now)?$","are $2 $1 on");
        if(request.matches("show folder (?:labels|names) on home"))
            return new NotaScopedSetting("home","visibility",Operation.FOLDER_NAMES,1);
        Matcher except=EXCEPTION.matcher(request);
        String protectedArea=null;
        if(except.find()){protectedArea=except.group(1);request=request.substring(0,except.start());}
        if(request.matches("(?:which|what) (?:way|direction) does drawer scroll(?: right now)?|does drawer (?:go|scroll) (?:sideways|vertically|horizontally)(?: at (?:the )?moment| right now)?"))
            return new NotaScopedSetting("drawer","drawer_scroll",Operation.READ,0);
        if(request.matches("(?:make drawer scroll|switch drawer (?:back )?to|set drawer to) (?:sideways|horizontally|horizontal|vertically|vertical|up and down)"))
            return new NotaScopedSetting("drawer","drawer_scroll","drawer".equals(protectedArea)?Operation.CONFLICT:Operation.SET,
                request.matches(".*(?:vertical|vertically|up and down)$")?0:1);
        Matcher noun=NOUN.matcher(request);
        if(!noun.find())return null;
        String area=noun.group(1)!=null?noun.group(1):noun.group(4);
        String what=noun.group(2)!=null?noun.group(2):noun.group(3)!=null?noun.group(3):noun.group(5);
        String frame=request.substring(0,noun.start())+"@"+request.substring(noun.end());
        boolean icons=what.matches(ICON);
        String setting=icons?"icons":"labels";
        if((frame.startsWith("make ")||frame.startsWith("set ")||frame.startsWith("change ")) && noun.find()
            && frame.matches(".* (?:and|then|or) .*"))
            return new NotaScopedSetting(area,setting,Operation.CONFLICT,0);
        Operation op;
        int amount=0;
        Matcher number=NUMBER.matcher(frame),adjust=ADJUST.matcher(frame);
        if((what.equals("icon size") && frame.matches("what is @(?: right now| currently)?")) || frame.matches("(?:what size (?:are|is)|how (?:big|large) (?:are|is)) @(?: (?:right now|currently))?"))op=Operation.READ;
        else if(!icons && frame.matches("are @ on")){op=Operation.READ;setting="visibility";}
        else if(frame.matches("(?:can i|how (?:do|can) i) (?:make|change|resize|enlarge|shrink) @(?: (?:bigger|larger|smaller))?"))op=Operation.EXPLAIN;
        else if(!icons && frame.matches("what would happen if i (?:hid|hide|showed|show) @")){op=Operation.EXPLAIN;setting="visibility";}
        else if(number.matches()){String unit=number.group(2);
            boolean wrongUnit=unit!=null && (icons?unit.trim().equals("sp"):!unit.trim().equals("sp"));
            op=wrongUnit?Operation.WRONG_UNIT:Operation.SET;
            amount=Integer.parseInt(number.group(1));}
        else if(adjust.matches()){
            op=Operation.STEP;
            amount=frame.matches(".*\\b(?:smaller|down|shrink|decrease|reduce)\\b.*")?-1:1;
        }else if(!icons && frame.matches("hide @|show @|turn @ (?:back )?(?:on|off)")){
            op=Operation.SET;amount=frame.startsWith("hide")||frame.endsWith("off")?0:1;
            setting="visibility";
        }else return null;
        if(protectedArea!=null && (area==null||protectedArea.equals(area)))op=Operation.CONFLICT;
        return new NotaScopedSetting(area,setting,op,amount);
    }
    String id(String target){
        if(setting.equals("drawer_scroll"))return setting;
        if(setting.equals("icons"))return target.equals("home")?"icon_size":target+"_icon_size";
        if(setting.equals("visibility"))return (target.equals("home")?"desktop":target)+"_labels";
        return "label_size";
    }
}
