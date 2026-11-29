package com.nth.desktop3d;

import java.util.regex.Pattern;

/** Whole-request matches for actions that have a corresponding launcher control. */
enum NotaLauncherAction {
    DISCOVER_ONCE("Opening Google Discover for this visit."),
    BACKUP_PREVIEW("Choose Restore backup and pick your file to see its preview. You can cancel there."),
    FOLDER_TO_DOCK("Touch and hold the folder on your desktop. Drag it onto an empty space in the favorites dock and lift your finger."),
    SORT_ONE_FOLDER("Open that folder, tap its three-dot menu, and choose Sort apps. Pick the A–Z order. Other folders keep their own order."),
    DISCOVER_GESTURE(null), SUBGRID_HELP(null),
    DISCOVER("Reconnecting Google Discover and opening it from your desktop."),
    FEED_SETTINGS("Opening Feed settings."),
    FEED_DETAILS("Opening Discover connection details."),
    NTH_FEED("Opening Nth Feed."),
    GOOGLE_APP("Opening the Google app."),
    CARDS("Opening crystal cards."),
    APP_DRAWER("Opening your app drawer."),
    WIDGETS("Choose a widget to place on your desktop."),
    DOCK_SPACES("Choose the dock space you want to edit."),
    DESKTOPS("Opening Manage desktops."),
    GRID("Opening the desktop grid editor."),
    ROOT_SETTINGS("Opening 3D settings."),
    RESTORE_SWIPE(null), ASK_REPAIR(null), ASK_FEED(null), HORIZONTAL(null), VERTICAL(null);

    final String message;
    NotaLauncherAction(String message) { this.message = message; }

    private static final String DISCOVER_NAME = "(?:(?:my|the) )?(?:google )?discover(?: feed)?";
    private static final String SWIPE = "(?:(?:the|my) )?(?:right[- ](?:edge )?)?swipe(?: gesture)?";
    private static final Pattern DESTINATION = Pattern.compile(
        "(?:open(?: up)?|show(?: me)?|launch|pull up|bring up|take me to|go to|let me see) (?:(?:the|my) )?(.+)");
    private static final Pattern NAMED_CONTROL = Pattern.compile(
        "(?:tap|press|select|use) (?:the )?[“\"']?(open google discover|open nth feed|open google app|open crystal cards|discover connection details|manage dock spaces|desktop grid)[”\"']?"
        + "(?: (?:button|option|control))?(?: in (?:the )?(?:3d |feed |launcher )?settings)?");
    private static final Pattern REPAIR = Pattern.compile(
        "(?:(?:restore|fix|bring back|get back) " + DISCOVER_NAME + "|get " + DISCOVER_NAME + " back"
        + "|(?:when i swipe right(?: (?:on|from) (?:my|the) (?:home screen|desktop))?[, ]+)?i used to (?:get|see|have) "
        + DISCOVER_NAME + "(?: when i swipe right)?|" + DISCOVER_NAME + " (?:disappeared|is gone|used to open when i swiped right))");
    private static final Pattern RESTORE = Pattern.compile(
        "(?:restore|enable|bring back|turn on) " + SWIPE + " (?:for|to open) " + DISCOVER_NAME
        + "|(?:restore|enable|bring back|turn on) (?:(?:the|my) )?(?:google )?discover (?:right[- ])?swipe"
        + "|(?:i want |bring |put |give me )?" + DISCOVER_NAME + " back when i swipe right"
        + "|(?:make |set |enable |restore )" + DISCOVER_NAME + " (?:open |again )?when i swipe right");
    private static final Pattern DRAWER_DIRECTION = Pattern.compile(
        "(?:make|set|switch|change) (?:(?:my|the) )?app drawer (?:scroll(?:ing)? |swipe |to |to scroll |scrolling to )?"
        + "(sideways|horizontally|horizontal|vertically|vertical|up and down)");

    static NotaLauncherAction followUp(String words, NotaClarification pending) {
        if (pending != NotaClarification.DISCOVER_REPAIR && pending != NotaClarification.FEED_TARGET) return null;
        boolean repair = pending == NotaClarification.DISCOVER_REPAIR;
        String choice = words.replaceFirst("^(?:the |option )", "");
        if (choice.matches("1|first(?: one)?|google discover|discover")) return DISCOVER;
        if (choice.matches("open it(?: now)?")) return repair ? DISCOVER : ASK_FEED;
        if (choice.matches("2|second(?: one)?")) return repair ? RESTORE_SWIPE : NTH_FEED;
        if (repair && choice.matches("restore (?:it|the swipe)|swipe right|right swipe")) return RESTORE_SWIPE;
        if (!repair && choice.matches("nth feed|built[- ]in feed")) return NTH_FEED;
        if (choice.matches("3|third(?: one)?|feed settings|settings")) return FEED_SETTINGS;
        return null;
    }

    static NotaLauncherAction resolve(String words, NotaClarification pending) {
        if (pending == NotaClarification.OPEN && words.matches("(?:(?:google )?discover(?: feed)?|nth feed|app drawer|widget picker)"))
            words = "open " + words;
        java.util.regex.Matcher control = NAMED_CONTROL.matcher(words);
        if (control.matches()) {
            String label = control.group(1);
            words = label.startsWith("open ") || label.startsWith("manage ") ? label : "open " + label;
        }
        if(words.matches("(?:open|show me) (?:google )?discover (?:just this once|once|for now)(?:,? (?:and |but )?(?:leave (?:my|the) swipe alone|without changing (?:my|the) swipe))?"))return DISCOVER_ONCE;
        if(words.matches("(?:which (?:way|direction) do i swipe|how do i swipe) (?:for|to open) (?:google )?discover"))return DISCOVER_GESTURE;
        if(words.matches("(?:let me see|show me) (?:what['’]s in|what is in|a preview of) (?:my|the) backup(?: before i (?:replace|restore) anything)?|preview (?:my|a) backup"))return BACKUP_PREVIEW;
        if(words.matches("(?:can|could|how (?:can|do)) i (?:put|move|drag) (?:this|a|my) folder (?:down )?(?:with my favorites|(?:in|into|to) (?:the|my) dock)"))return FOLDER_TO_DOCK;
        if(words.matches("(?:i want to |how (?:can|do) i )?(?:alphabetize|alphabetise|sort) (?:what['’]s inside|the apps in) (?:a|this|one) folder(?:,? just this one)?"))return SORT_ONE_FOLDER;
        if(words.matches("(?:show me where|take me where) i can add (?:another|a) (?:desktop|home screen|page)(?: without adding it yet)?"))return DESKTOPS;
        if(words.matches("(?:can|could) i (?:put|place|move) an? (?:widget|app|folder) (?:between grid lines|halfway between cells)"))return SUBGRID_HELP;
        if(words.matches("(?:let me see|show me|preview) (?:the|my) (?:home|home screen|desktop) grid before i (?:change|edit) it"))return GRID;
        if (RESTORE.matcher(words).matches()) return RESTORE_SWIPE;
        if (REPAIR.matcher(words).matches()) return ASK_REPAIR;
        java.util.regex.Matcher direction = DRAWER_DIRECTION.matcher(words);
        if (direction.matches()) return direction.group(1).matches("sideways|horizontal(?:ly)?") ? HORIZONTAL : VERTICAL;

        if (words.matches("(?:let me |help me )?(?:pick|choose|add) (?:a |an android )?widget(?: (?:on|to) (?:my |the )?(?:desktop|home screen))?")) return WIDGETS;
        if (words.matches("(?:manage|edit|organize) (?:my |the )?dock (?:slots|spaces)")) return DOCK_SPACES;
        if (words.matches("(?:manage|organize|rearrange) (?:my |the )?(?:desktops|home pages|home screens)")) return DESKTOPS;

        java.util.regex.Matcher open = DESTINATION.matcher(words);
        if (!open.matches()) return null;
        String name = open.group(1);
        if (name.matches("(?:google )?discover(?: feed)?(?: now)?")) return DISCOVER;
        if (name.matches("(?:google )?(?:discover(?: feed)?|feed)(?: page)? settings")) return FEED_SETTINGS;
        if (name.matches("(?:google )?discover (?:connection details|status)")) return FEED_DETAILS;
        if (name.matches("nth feed|built[- ]in feed")) return NTH_FEED;
        if (name.equals("feed")) return ASK_FEED;
        if (name.equals("google app")) return GOOGLE_APP;
        if (name.equals("crystal cards")) return CARDS;
        if (name.matches("app drawer|(?:all (?:my )?|installed |my )apps|apps")) return APP_DRAWER;
        if (name.matches("widget picker|widget list|widgets")) return WIDGETS;
        if (name.matches("dock (?:slots|spaces)")) return DOCK_SPACES;
        if (name.matches("desktop manager|manage desktops|desktops|home pages|home screens")) return DESKTOPS;
        if (name.matches("(?:desktop|home screen) grid(?: editor)?")) return GRID;
        if (name.matches("(?:launcher|3d|nth desktop 3d) settings")) return ROOT_SETTINGS;
        return null;
    }
}
