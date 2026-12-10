package com.nth.desktop3d;

import java.util.Locale;
import java.util.regex.Pattern;

/** System navigation help. Launcher swipe assignments are handled by the launcher guides. */
final class NotaNavigation {
    private NotaNavigation() {}

    private static final String BUTTONS = "(?:(?:3|three) ?button(?:s| navigation)?|navigation buttons|buttons)";
    private static final String GESTURES = "(?:swipe gestures|gestures|gestur(?:e|es)(?: based)? navigation)";
    private static final String MODE = "(?:" + BUTTONS + "|" + GESTURES + ")";
    private static final String NAV = "(?:(?:android|system|phone(?: s)?|gesture(?: based)?|(?:3|three) button) )?navigation(?: mode| method| type| style| bar| settings| buttons)?";
    private static final String DEVICE = " (?:on|for) (?:my |a |an |this |the )?(?:pixel|google pixel|galaxy|samsung|motorola|moto|oneplus|xiaomi|android|phone|device)\\b.*$";
    private static final Pattern REQUEST = Pattern.compile(
            "(?:(?:change|switch|set|choose|adjust|find|customize) (?:my |the )?" + NAV + "(?: (?:from|to|between) (?:the |using )?" + MODE + "(?: (?:back to|to|and) " + MODE + ")?)?"
            + "|(?:change|switch|go|swap) (?:from " + MODE + " )?(?:back )?to (?:the )?" + MODE
            + "|(?:enable|disable|use|turn on|turn off) (?:the )?(?:gesture(?: based)? navigation|swipe gestures|(?:3|three) button navigation)"
            + "|(?:change|switch) (?:the way|how) i navigate (?:android|my phone|my device)"
            + "|(?:get|bring) (?:my |the )?(?:3|three|navigation) buttons back"
            + "|(?:where (?:is|are)|show me) (?:the |my )?" + NAV + "|"+NAV+")");

    static boolean matches(String words) {
        String request=words.replaceFirst(DEVICE,"").replaceFirst(
                "^(?:please |help me |can you |could you |tell me how to |show me how to |how (?:can|do|would|should) (?:i|you|we) |where (?:do|can) i |how to |i want to |i d like to )+","");
        return REQUEST.matcher(request).matches();
    }

    static boolean followUp(String q) {
        return q.matches("(?:how (?:do|can) i )?(?:switch|change|go) back|(?:and |what about |how about )(?:on )?(?:my |a |an )?(?:samsung|galaxy|pixel|motorola|oneplus|xiaomi|moto)\\b.*");
    }

    static String directions(String words,String maker,String model) {
        String family=(maker+" "+model).toLowerCase(Locale.ROOT);
        boolean samsung=words.matches(".*\\b(?:samsung|galaxy)\\b.*");
        boolean pixel=words.matches(".*\\bpixel\\b.*");
        boolean other=words.matches(".*\\b(?:motorola|moto|oneplus|xiaomi)\\b.*");
        if (!samsung && !pixel && !other) {
            samsung=family.contains("samsung");
            pixel=family.contains("pixel");
        }
        if (samsung) return "On Samsung Galaxy, open Android Settings → Display → Navigation bar. Choose Swipe gestures or Buttons. If the menu has moved, search Settings for “Navigation bar”.";
        if (pixel) return "On Pixel, open Android Settings → System → Navigation mode. Choose Gesture navigation or 3-button navigation. If your version groups gestures separately, search Settings for “System navigation”.";
        return "Open Android Settings and search for “System navigation”, “Navigation mode”, or “Navigation bar”. Open the matching result and choose gesture navigation or the three-button layout. The menu name varies by phone.";
    }
}
