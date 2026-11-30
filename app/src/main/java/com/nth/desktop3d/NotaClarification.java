package com.nth.desktop3d;

import java.util.Locale;

/** Missing pieces of user requests that the launcher can ask for on-device. */
enum NotaClarification {
    MISSING_NAMES(NotaGuidance.NAMES), EASIER_READING(NotaGuidance.READING), SMALL_ITEMS(NotaGuidance.SIZE), MISSING_BAR(NotaGuidance.BOTTOM),
    UNWANTED_MOTION(NotaGuidance.MOVEMENT), PREVIOUS_LAYOUT(NotaGuidance.RECOVERY),
    MISSING_THING(NotaGuidance.MISSING), MISSING_APP(NotaGuidance.LOST_APP), DESKTOP_INFO(NotaGuidance.LIVE_INFO),
    REMOVE_TARGET(NotaGuidance.REMOVE), GET_STARTED(NotaGuidance.START),
    ANDROID_HELP("What would you like to check on your Android device?", "How much storage is free on this device?",
        "What’s my battery percentage?", "What Android version am I on?", "Is Battery Saver turned on right now?",
        "How do I change my default browser on Android?", "My notifications stopped"),
    NOTIFICATIONS("Did notifications stop for one app or for every app?", "Only for one app", "For every app"),
    NOTIFICATION_APP("Which app is missing notifications? Type its name as it appears in your app drawer."),
    NOTIFICATION_SETTINGS("Review the app’s notification settings.", "Open notification settings"),
    DEFAULT("Do you mean Nth Desktop 3D as your Home app, a home page within the launcher, or another default app?", "Home app", "Home page", "Another default app"),
    SHARED_LABEL_SIZE("Label text size changes app names on Home, in the drawer, and inside folders. Apply this size to all three?", "Apply to all three"),
    DESKTOP_FOLDER_NAMES("The Desktop labels switch controls names under both apps and folders on Home. Would you like to show names for both?", "Turn on desktop labels"),
    ICON_AREA("Which icons do you mean?", "Home screen", "App drawer", "Inside folders"),
    OPEN("Which app would you like to open? Type its name."),
    ENABLE("Which launcher setting would you like to turn on?", "Tilt", "Desktop labels", "Dock"),
    DISABLE("Which launcher setting would you like to turn off?", "Tilt", "Desktop labels", "Dock"),
    DISCOVER_REPAIR("Would you like to reconnect and open Google Discover now, restore the swipe on your first desktop, or review Feed settings?", "Open Google Discover", "Restore the Discover swipe", "Open Feed settings"),
    FEED_TARGET("Which feed would you like to open?", "Open Google Discover", "Open Nth Feed", "Open Feed settings"),
    NEWS("Which headlines would you like: world news, U.S. news, or news for a particular place or topic?", "World news", "U.S. news", "Technology news"),
    SUMMARIZE("What would you like me to summarize? Paste the text here."),
    REWRITE("What would you like me to rewrite? Paste the text here."),
    SHORTEN("What would you like me to shorten? Paste the text here.");

    final NotaGuidance guide;
    NotaClarification(NotaGuidance guide) {
        this.guide=guide;
        question=guide.question;
        choices=new String[guide.choices.length];
        for(int i=0;i<choices.length;i++) choices[i]=guide.choices[i].label;
    }

    static NotaClarification describe(String normalized) {
        for(NotaClarification prompt:values())
            if(prompt.guide!=null && prompt.guide.matches(normalized)) return prompt;
        return null;
    }

    final String question;
    final String[] choices;
    NotaClarification(String question, String... choices) {
        guide=null;
        this.question = question;
        this.choices = choices;
    }

    static String words(String input) {
        return input.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ")
            .replaceFirst("^(?:(?:can|could|would) you |i(?:'d like| want) (?:you )?to )", "")
            .replaceFirst("^please[, ]+", "").replaceFirst("[.!?]+$", "")
            .replaceFirst("[, ]+please$", "").trim();
    }

    static NotaClarification request(String words, boolean hasPreviousCloudReply) {
        if (words.matches("(?:make|set|change)(?: (?:it|this|that|(?:this|that|the) app))?(?: (?:as|to))? (?:the |my )?default(?: app)?"))
            return DEFAULT;
        if (words.matches("(?:open|launch)(?: (?:it|this|that|the app|an app|that app))?")) return OPEN;
        if (words.matches("(?:(?:turn|switch)(?: (?:it|this|that))?(?: back)? on(?: again)?|enable(?: (?:it|this|that))?)")) return ENABLE;
        if (words.matches("(?:(?:turn|switch)(?: (?:it|this|that))?(?: back)? off(?: again)?|disable(?: (?:it|this|that))?)")) return DISABLE;
        if (LiveQuestionPolicy.words(words).matches("(?:what (?:are|s)|what s|show me|give me|tell me|read me)?\\s*(?:the )?(?:today s |current |latest |top |news )*(?:headlines|news)(?: today| right now)?")) return NEWS;
        if (hasPreviousCloudReply) return null;
        if (words.matches("summari[sz]e(?: (?:it|this|that))?")) return SUMMARIZE;
        if (words.matches("rewrite(?: (?:it|this|that))?")) return REWRITE;
        if (words.matches("(?:shorten(?: (?:it|this|that))?|make (?:it|this|that) shorter)")) return SHORTEN;
        return null;
    }

    enum DefaultTarget { HOME_APP, HOME_PAGE, OTHER_APP, NOTA_ASSISTANT }

    static DefaultTarget defaultTarget(String words) {
        String target = words.replaceFirst("^(?:i (?:meant?|want) |use )", "")
            .replaceFirst("^(?:to )?(?:make|set|change|choose|pick) ", "")
            .replaceFirst("^(?:it |this |that )?(?:as |to )?(?:the |my )?default ", "")
            .replaceFirst("^(?:the |my )", "");
        DefaultTarget match = namedDefault(target);
        if (match != null || !explicitDefault(words)) return match;
        return namedDefault(target.replaceFirst(" (?:as |to )?(?:the |my )?default(?: (?:home app|launcher|app|assistant))?$", ""));
    }

    private static DefaultTarget namedDefault(String target) {
        if (target.matches("(?:(?:nth )?nota(?: ai)?|this assistant)"))
            return DefaultTarget.NOTA_ASSISTANT;
        if (target.matches("(?:(?:first|1st)(?: one| option)?|(?:option )?1|(?:android |default )?(?:home app|launcher)|(?:this )?launcher|nth desktop(?: 3d)?)"))
            return DefaultTarget.HOME_APP;
        if (target.matches("(?:(?:second|2nd)(?: one| option)?|(?:option )?2|(?:this |current |default |desktop )?(?:desktop|home page|page)|desktop page)"))
            return DefaultTarget.HOME_PAGE;
        if (target.matches("(?:(?:third|3rd)(?: one| option)?|(?:option )?3|(?:another|other) (?:default )?app|something else|(?:default )?(?:apps|browser(?: app)?|(?:digital )?assistant(?: app)?|phone app|sms app|messaging app))"))
            return DefaultTarget.OTHER_APP;
        return null;
    }

    static boolean explicitDefault(String words) {
        return words.matches("(?:make|set|change|choose|pick) .+\\bdefault(?: .+)?")
            || words.matches("(?:make|set|change|choose|pick) default .+");
    }

    static boolean cancel(String words) {
        return words.matches("cancel(?: that)?|never ?mind|forget (?:it|that)|no thanks|stop|leave it alone");
    }

    static boolean stillUnclear(String words) {
        return words.matches("(?:yes|yep|yeah|ok(?:ay)?|sure|it|this|that|that one|this one|do it|the default|home|home screen|not sure|i don.t know)");
    }

    boolean writing() { return this == SUMMARIZE || this == REWRITE || this == SHORTEN; }

    String writingRequest(String text) {
        String verb = this == SUMMARIZE ? "Summarize" : this == REWRITE ? "Rewrite" : "Shorten";
        return verb + " the following text:\n\n" + text.replaceFirst("(?i)^text:\\s*", "");
    }

    static NotaClarification saved(String name) {
        for (NotaClarification prompt : values()) if (prompt.name().equals(name)) return prompt;
        return null;
    }
}
