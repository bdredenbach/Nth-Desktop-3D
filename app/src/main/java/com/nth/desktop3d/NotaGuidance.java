package com.nth.desktop3d;

import java.util.regex.Pattern;

/** Local troubleshooting topics. Describing a symptom only opens a question. */
enum NotaGuidance {
    NAMES("Where is the writing missing? Pick a launcher screen to show app names there, or choose photos for help with captions.",
        new Choice[]{Choice.HOME_NAMES, Choice.LIST_NAMES, Choice.FOLDER_NAMES, Choice.CAPTIONS},
        "(?:(?:the|my) )?(?:words|writing|names|text|labels) (?:under(?:neath)?|below) (?:the |my |those )?(?:little )?(?:pictures|icons|squares|apps) (?:are gone|are missing|went away|disappeared|vanished)",
        "where did (?:the |my )?(?:writing|names|words|labels) (?:under(?:neath)?|below) (?:the |my )?(?:apps|icons|pictures|squares) go",
        "(?:i (?:just|only) see |all i see (?:are|is) )(?:the |little )?(?:pictures|icons|squares) (?:and no|without (?:any |their )?) ?(?:names|words|writing)",
        "(?:all )?(?:my |the )?(?:apps|icons) look the same(?: now)? (?:the |their )?(?:names|words) (?:underneath |below )?(?:are gone|are missing|disappeared)",
        "(?:my |the )?(?:apps|icons|little squares) (?:have no|lost their|dont have(?: any)?) (?:names|labels|words)(?: anymore)?"),
    READING("Is the print too small, or would you like a shorter version of something you’re reading?",
        new Choice[]{Choice.READABILITY,Choice.SHORT_TEXT},
        "(?:make|help me make) (?:this|it|things) easier to read"),
    SIZE("What would help? I can make home icons, their names, or the icons in the full app list one step bigger. I can also show you where Android changes text across apps.",
        new Choice[]{Choice.HOME_SIZE, Choice.TEXT_SIZE, Choice.LIST_SIZE, Choice.PHONE_TEXT},
        "(?:everything|the writing|the words|the icons|the little squares|things|the pictures)(?: on (?:here|my (?:phone|home screen)))? (?:is|are|looks?|seems?) (?:so |too |really )?(?:small|tiny|hard to (?:see|read|tap))",
        "make (?:it|that|this|everything) (?:a (?:bit|little) )?(?:bigger|larger)",
        "(?:i keep|im always) (?:hitting|pressing|tapping|touching) the wrong (?:little )?(?:square|picture|icon|app)(?: by (?:accident|mistake))?",
        "(?:make (?:this|it|things|the words) easier to (?:see|tap)|i (?:cant|can barely) (?:read|see) the (?:tiny |little )?(?:writing|names|words) (?:under|on) (?:my |the )?(?:apps|icons|home screen))"),
    BOTTOM("What used to be at the bottom? Pick a launcher row to show it again, or choose Android’s buttons for directions.",
        new Choice[]{Choice.FAVORITES, Choice.CLOCK, Choice.NAVIGATION},
        "(?:(?:my|the|that) )?(?:usual |little )?(?:thing|strip|row|bar|buttons)(?: of (?:apps|favorites|buttons))? (?:at|along|across) the bottom(?: of (?:my|the) (?:phone|screen))? (?:is gone|are gone|went away|disappeared|is missing|vanished)",
        "where did (?:my |the |that )?(?:usual |little )?(?:row|strip|bar|thing|buttons)(?: of (?:apps|favorites))? (?:at|along|across) the bottom go",
        "what happened to (?:the |my )?(?:line|row|strip) of apps (?:i (?:usually|always) have )?(?:down there|at the bottom)",
        "i used to have (?:the time|my (?:apps|favorites)|three buttons) (?:down there|at the bottom)(?: how do i get (?:it|them) back)?",
        "(?:i lost|bring back) (?:my |the )?(?:row|strip|bar|buttons) (?:at|along) the bottom"),
    MOVEMENT("What is moving? I can steady the background when you tip the phone, reduce menu animations, or lock icons in place when you touch them.",
        new Choice[]{Choice.TILT, Choice.ANIMATION, Choice.LOCK, Choice.INSIDE_APP},
        "(?:why (?:does|is) )?(?:everything|my screen|the screen|the background|my wallpaper) (?:keep |keeps )?(?:wiggle|wiggles|wiggling|wobble|wobbles|wobbling|moving|sliding around)",
        "(?:the |my )?(?:screen|background|wallpaper|pictures|icons) (?:moves?|shifts?|slides?|wobbles?|tilts?) (?:around )?(?:when|whenever|as) i (?:tip|tilt|move|turn) (?:my |the )?(?:phone|device)",
        "(?:my |the )?(?:little )?(?:squares|icons|apps|pictures) (?:wont stay put|keep moving around|keep ending up (?:somewhere else|in the wrong place))",
        "(?:those |my |the )?(?:little )?(?:pictures|icons|squares) (?:scoot|slide|shift|move) around when i (?:pick up|tilt|tip) (?:the |my )?phone",
        "(?:every time|when) i try to open (?:something|an app) i (?:accidentally|keep trying to) move it",
        "(?:every time|whenever|when) i (?:touch|tap|hold) (?:them|an icon|an app) (?:they|it) (?:end up|ends up|moves?) somewhere else"),
    RECOVERY("What are you trying to get back? Choose the last launcher change, a layout you saved earlier, or one missing app.",
        new Choice[]{Choice.UNDO, Choice.BACKUP, Choice.FIND_APP},
        "(?:put|change) (?:it all|everything|my home screen) back (?:the way|how) it was(?: before)?",
        "(?:ive |i |i think i )(?:messed up|ruined) (?:my |the )?(?:home screen|desktop|layout)",
        "i changed something (?:on my home screen )?and now it looks wrong",
        "i want (?:it|my home screen) like (?:yesterday|before)(?: before i (?:fiddled|messed) with it)?",
        "(?:i want|give me|bring back|i miss) (?:my |the )?(?:old|previous) (?:layout|home screen)(?: back)?"),
    MISSING("What disappeared? Choose what you remember seeing and I’ll help you find it.",
        new Choice[]{Choice.LOST_SHORTCUT,Choice.LOST_ROW,Choice.LOST_NAMES,Choice.RECOVER},
        "(?:it|that thing|something) (?:disappeared|is missing|is gone|went away)|its gone|(?:put|bring) (?:it|that) back|where did (?:it|that thing) go|(?:can i |help me )?get (?:my |that )?stuff back"),
    LOST_APP("Do you want to look through your installed apps, put a shortcut back on your first screen, or check whether the app is still installed?",
        new Choice[]{Choice.FIND_APP,Choice.REPLACE_SHORTCUT,Choice.CHECK_INSTALL},
        "i (?:had|used to have) (?:an? app|it) (?:here|on (?:my |the )?(?:first|home) screen)(?: yesterday)? (?:and |but )?(?:now )?(?:its|it is) (?:gone|missing)",
        "(?:one of my apps|an app|my app) (?:vanished|disappeared|is missing) (?:from|on) (?:my |the )?(?:first|home|main) screen",
        "i (?:cant find|lost) (?:the (?:thing|app) i use for (?:music|mail|messages|photos|maps)|one of my apps|an app i used to have)"),
    LIVE_INFO("What would you like to put on your home screen? A widget comes from an installed app. A crystal card uses the launcher’s own weather or calendar display.",
        new Choice[]{Choice.PICK_WIDGET,Choice.PLACE_CARD},
        "(?:(?:can|could) i (?:see|have)|i (?:want|would like)(?: to see)?|put|show me) (?:the |my )?(?:weather|calendar)(?: right there| on (?:my |the )?(?:first|home|main) screen)? without (?:having to )?(?:open|opening) (?:anything|an app|the app|it)",
        "(?:(?:can|could) i (?:see|have)|i want|put|show me) (?:the |my )?(?:weather|calendar) on (?:my |the )?(?:first|home|main) screen"),
    REMOVE("What would you like to remove? I’ll show the steps so you can choose the exact item on your screen.",
        new Choice[]{Choice.SHORTCUT, Choice.UNINSTALL, Choice.WIDGET},
        "(?:get rid of|take away|remove|delete) (?:that thing|this thing|that one|it)(?: (?:from|on) my (?:screen|phone))?"),
    START("What would you like to do on your home screen? You can tap an option or describe what you see.",
        new Choice[]{Choice.READABILITY, Choice.STEADY, Choice.RECOVER, Choice.FIND_APP},
        "(?:fix (?:it|that)|help me(?: with this)?|i need (?:some )?help|where do i start)",
        "(?:help me (?:find my way around|get started|with my home screen)|help with my home screen|i (?:dont know|have no idea) (?:what to ask|where to start)|(?:im lost )?what can you help me (?:do|with)|im lost(?: in (?:the |this )?launcher)?)");

    enum Choice {
        HOME_NAMES("Show names on my home screen", "(?:(?:on |the |my )*(?:home|first|main) (?:screen|page)|desktop|home)"),
        LIST_NAMES("Show names in the full app list", "(?:all(?: of)? my apps|the (?:whole|long|big|full) list|(?:in )?(?:the )?(?:app drawer|app list))"),
        FOLDER_NAMES("Show names inside folders", "(?:(?:inside|in) (?:those |the |my |a )?(?:little )?(?:groups?|folders?)|folders?)"),
        CAPTIONS("Captions on actual photos", "(?:my |the |actual )*(?:photos|camera pictures|photo captions)"),
        HOME_SIZE("Enlarge home screen icons", "(?:(?:the |those |little )*(?:pictures|squares|icons)(?: on (?:my |the )?home screen)?|home icons)"),
        TEXT_SIZE("Enlarge names under home icons", "(?:(?:the |little )*(?:writing|words|names|labels)(?: (?:under|underneath) (?:the |my )?(?:icons|pictures|squares))?)"),
        LIST_SIZE("Enlarge icons in the full app list", "(?:all my apps|the (?:whole|long|full) list|(?:only |just )?(?:in )?(?:the )?app drawer)"),
        PHONE_TEXT("Text everywhere on my phone", "(?:everywhere|(?:in |across )?(?:all (?:my )?apps|every app)|(?:my )?whole phone)"),
        FAVORITES("Show my row of favorite apps", "(?:my |the |usual )*(?:favorites|favourites|favorite apps|favourite apps|app shortcuts|apps i use (?:most|all the time))"),
        CLOCK("Show Start and the clock", "(?:the |my )?(?:clock|time|start button)(?: and (?:the )?(?:clock|time|start button))?"),
        NAVIGATION("Android back and home buttons", "(?:android buttons|the (?:three|3) buttons|(?:the )?back button|(?:the )?back and home(?: buttons)?|little white line|gesture bar)"),
        TILT("Steady the background when I tilt", "(?:(?:when|whenever) i (?:tip|tilt|move) (?:it|my phone|the phone)|the background|wallpaper|tilting)"),
        ANIMATION("Reduce motion when menus open", "(?:the menus|animations|when (?:the )?menus open|when i open (?:a )?menus?)"),
        INSIDE_APP("Something inside another app", "(?:inside (?:an|another) app|in the app|a different app)"),
        LOCK("Lock icons where I put them", "(?:when i (?:touch|drag|tap|hold) (?:them|an icon)|the (?:icons|little squares)|by (?:touch|accident))"),
        UNDO("Undo my last launcher change", "(?:(?:just |only )?(?:the |my )?(?:last|most recent) (?:one|change)|undo(?: that)?)"),
        BACKUP("Review my saved backup", "(?:(?:my |a |the )?(?:saved |old )?(?:file|backup|copy)|i saved a copy)"),
        FIND_APP("Find an app in the full list", "(?:(?:just |only )?(?:one|an) app|(?:the |my )?(?:full )?app list|find an app)"),
        LOST_SHORTCUT("An app I used to open", "(?:an? app|one of my apps|my app)"),
        LOST_ROW("The row at the bottom", "(?:the )?(?:bottom row|bottom|row|strip at the bottom)"),
        LOST_NAMES("The names under my apps", "(?:the )?(?:writing|words|names|app names)"),
        REPLACE_SHORTCUT("Put an app back on Home", "(?:(?:the |my )?(?:shortcut|picture|first screen)|put it back|back on home)"),
        CHECK_INSTALL("Check if it’s still installed", "(?:is it still installed|check if its installed|check|is it gone)"),
        PICK_WIDGET("Pick a widget from an app", "(?:the app one|from (?:my |an )?app|a widget|widget)"),
        PLACE_CARD("Pick a launcher crystal card", "(?:the (?:built in|launcher) one|the shiny one|a card|crystal card)"),
        SHORTCUT("Keep the app and remove its shortcut", "(?:keep (?:it|the app)|just the (?:picture|shortcut|icon)|(?:a |the )?shortcut)"),
        UNINSTALL("Uninstall an app from the phone", "(?:the (?:whole )?app|uninstall(?: it)?|off (?:the|my) phone)"),
        WIDGET("Remove a widget", "(?:(?:the |a )?(?:weather |clock )?(?:box|widget))"),
        READABILITY("Make things easier to see", "(?:reading|readability|make it bigger)"),
        SHORT_TEXT("Shorten a piece of writing", "(?:the wording|the words are confusing|simpler words|shorter|the second)"),
        STEADY("Stop things moving", "(?:movement|motion|moving)"),
        RECOVER("Get my previous layout back", "(?:recover|restore|something is missing|everything|my whole screen|my old layout|the whole layout)");

        final String label;
        final Pattern reply;
        Choice(String label,String aliases) {
            this.label=label;
            reply=Pattern.compile(aliases);
        }
    }

    final String question;
    final Choice[] choices;
    private final Pattern request;

    NotaGuidance(String question,Choice[] choices,String... phrases) {
        this.question=question;
        this.choices=choices;
        request=Pattern.compile(String.join("|",phrases));
    }

    static String normalize(String words) {
        String value=LiveQuestionPolicy.words(words.replace("’","").replace("'",""));
        return value.replaceFirst("^(?:hey |um |umm |uh )+", "")
            .replaceFirst("^(?:i (?:dont know|forget|cant remember) what (?:its|this is) called (?:but )?)", "")
            .replaceFirst("^(?:(?:could|can|would) you (?:please )?|please )", "");
    }

    private static final Pattern KEEP_INSTALLED = Pattern.compile(
        "(?:(?:can i|how (?:do|can) i) )?(?:take (?:it|this|that|an app) off|remove (?:it|this|that|an app) from)"
        + " (?:my |the )?(?:home )?screen (?:but |and )(?:still )?keep (?:it|the app)(?: installed)?");

    // A scoped symptom may use unfamiliar phrasing. This fallback can only ask a
    // question, and runs after the command parser and the on-device help catalog.
    private static final Pattern LAUNCHER_SCOPE=Pattern.compile("\\b(?:home screen|first screen|desktop icons|app drawer|this launcher|nth desktop(?: 3d)?)\\b");
    private static final Pattern TROUBLE=Pattern.compile("^(?:i (?:cant|cannot|lost|dont know|cant figure out|used to|struggle|keep|messed|changed)|something |(?:my|the|this) .{0,46} (?:is missing|is gone|disappeared|used to|looks wrong|keeps |wont |doesnt )).*");

    private static final Pattern APP_OBJECT=Pattern.compile("\\b(?:my apps|my icons|app icons|which app is which|app shortcuts|desktop icons)\\b");
    private static final Pattern ABSENT=Pattern.compile("\\b(?:gone|missing|disappeared|vanished|lost|no longer|cant find|dont see|not there|arent there|isnt there)\\b");
    private static final Pattern READ=Pattern.compile("\\b(?:writing|words|names|labels|lettering)\\b");
    private static final Pattern HARD_TO_SEE=Pattern.compile("\\b(?:magnifying glass|squint|too small|too tiny|hard to read|hard to see|barely (?:read|see))\\b");
    private static final Pattern BOTTOM_ROW=Pattern.compile("\\b(?:strip|row|buttons|bar|favorite apps)\\b");
    private static final Pattern MOTION=Pattern.compile("\\b(?:wiggle|wobble|shift|slide|sliding|scoot|drift|moves? around)\\b");
    private static final Pattern TIPPING=Pattern.compile("\\b(?:tilt|lean|tip|turn|pick up) (?:my |the )?(?:phone|device)\\b");
    private static final Pattern OTHER_SUBJECT=Pattern.compile("\\b(?:in (?:my|the|a) (?:presentation|document|photo|image|video|story|game|browser)|if|suppose|imagine)\\b");

    static NotaClarification unresolved(String text) {
        if(text.length()>220 || OTHER_SUBJECT.matcher(text).find()) return null;
        if(!text.matches("^(?:i|my|the|those|this|something|everything|there|where|why|how|can i|could i|help)\\b.*")) return null;
        boolean scoped=LAUNCHER_SCOPE.matcher(text).find();
        boolean apps=APP_OBJECT.matcher(text).find();
        boolean missing=ABSENT.matcher(text).find();
        if((scoped||apps) && HARD_TO_SEE.matcher(text).find()) return NotaClarification.SMALL_ITEMS;
        if((scoped||apps) && missing && READ.matcher(text).find()) return NotaClarification.MISSING_NAMES;
        if(missing && text.contains("bottom") && BOTTOM_ROW.matcher(text).find()) return NotaClarification.MISSING_BAR;
        if((scoped||apps) && MOTION.matcher(text).find() && TIPPING.matcher(text).find()) return NotaClarification.UNWANTED_MOTION;
        if(text.matches("how (?:do|can) i (?:make|get) (?:it|that) (?:to )?stop following (?:my|the) (?:hand|finger)")) return NotaClarification.UNWANTED_MOTION;
        if(!scoped) return null;
        if(text.matches(".*\\b(?:weather|temperature|calendar)\\b.*") && text.contains("at a glance")
                && text.matches("^(?:i (?:want|wish|would like)|how (?:can|do) i|can i|could i).*")) return NotaClarification.DESKTOP_INFO;
        if(text.matches(".*\\b(?:take|remove) (?:the |that |this )?(?:picture|icon|app|shortcut) (?:off|from) .*")
                && text.matches(".*\\b(?:keep|dont want to (?:erase|delete|uninstall))\\b.*")) return NotaClarification.REMOVE_TARGET;
        if(!TROUBLE.matcher(text).matches()) return null;
        if(text.matches(".*\\b(?:names|labels|writing under|words under)\\b.*")) return NotaClarification.MISSING_NAMES;
        if(text.matches(".*\\b(?:wiggl\\w*|wobbl\\w*|shifting|sliding|moving around|tilting)\\b.*")) return NotaClarification.UNWANTED_MOTION;
        if(text.contains("bottom")) return NotaClarification.MISSING_BAR;
        if(text.matches(".*\\b(?:tiny|small|too little|hard to read|hard to tap)\\b.*")) return NotaClarification.SMALL_ITEMS;
        if(text.matches(".*\\b(?:backup|old layout|previous layout|as it was)\\b.*")) return NotaClarification.PREVIOUS_LAYOUT;
        return NotaClarification.GET_STARTED;
    }

    static boolean wantsShortcutHelp(String normalized) { return KEEP_INSTALLED.matcher(normalized).matches(); }

    boolean matches(String normalized) { return request.matcher(normalized).matches(); }

    String example() {
        switch(this) {
            case NAMES: return "Unlock the phone and look at an app. Are its words missing right there, only after opening the list of all apps, or only after opening a group?";
            case READING: return "If you have to squint, choose the size option. If a passage is too long, choose the writing option.";
            case SIZE: return "Think about what you are trying to tap or read. You can enlarge just the pictures on Home, just the writing underneath, or the icons in the list of all apps.";
            case BOTTOM: return "Was it a row of your own apps, the time and Start button, or the Back and Home buttons you see inside other apps too?";
            case MOVEMENT: return "Try setting the phone flat. Does the movement happen when you pick it up, open a menu, or hold an icon with your finger?";
            case RECOVERY: return "If a single change just happened, try Undo. If you previously saved a launcher backup file, you can preview it. If only a shortcut is missing, start with the app list.";
            case REMOVE: return "A shortcut is a picture that opens an app. A widget shows information on the desktop. Uninstall removes an app from the phone.";
            case MISSING: return "Think about what you last saw there. Was it one picture you tapped, a whole row along the bottom, the writing under apps, or your earlier home layout?";
            case LOST_APP: return "A missing home screen picture can belong to an app that is still installed. The full app list is a good place to look first.";
            case LIVE_INFO: return "For a display provided by your favorite weather or calendar app, pick a widget. For one styled like this desktop, pick a crystal card.";
            default: return question;
        }
    }

    static boolean refersToConversation(String words) {
        return words.matches("(?:make (?:it|that|this) (?:a (?:bit|little) )?(?:bigger|larger|easier to read)|fix (?:it|that)|help me with this|(?:put|bring) (?:it|that) back)");
    }

    Choice choice(String normalized) {
        String answer=normalized.replaceFirst("^(?:only |just )?(?:the ones |the icons )?(?:in|from) (?:that|the) (?:big |full |long )?(?:app )?list$","the full list")
            .replaceFirst("^(?:just|only) (?:the )?(?:app list|app drawer)$","the full list")
            .replaceFirst("^not the whole app just the (?:picture|icon)$","just the picture")
            .replaceFirst("^(?:i mean |i meant |its |maybe |i think (?:its )?)","")
            .replaceFirst("(?: please| i think)$","");
        String ordinal=answer.replaceFirst("^(?:the |option |number )","").replaceFirst(" (?:one|option)$","");
        String[] positions={"1|first|1st","2|second|2nd","3|third|3rd","4|fourth|4th"};
        for(int i=0;i<choices.length;i++){
            Choice choice=choices[i];
            if(ordinal.matches(positions[i]) || answer.equals(normalize(choice.label)) || choice.reply.matcher(answer).matches()) return choice;
        }
        return null;
    }
}
