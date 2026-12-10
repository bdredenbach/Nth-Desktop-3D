package com.nth.desktop3d;

import android.content.Context;
import java.util.Date;
import java.util.regex.Pattern;

/** Device facts, short how-to guides, and the launcher's own settings catalog. */
final class NotaOfflineHelp {
    private NotaOfflineHelp() {}

    private static final class Guide {
        final Pattern subject;
        final String answer;
        Guide(String pattern, String answer) {
            this.subject = Pattern.compile(pattern);
            this.answer = answer;
        }
    }

    // Match a whole request after removing conversational framing. A mention inside a
    // poem, a review, or an unrelated troubleshooting question is not a how-to request.
    private static final String HOME = "(?:(?:in|within|on|to|using|with) (?:my |the |this )?(?:(?:nth )?(?:3d desktop|desktop 3d)(?: launcher)?|nth desktop|launcher|desktop|home ?screen|current page))";
    private static final Guide CREATE_FOLDER = new Guide("(?:(?:add|make|create|start|set up) (?:a |an |my )?(?:new |empty |app |desktop )*folders?(?: for (?:my )?apps)?|(?:group|organize|put) (?:my |some )?apps (?:together )?into (?:a |a new )?folder)(?: "+HOME+"){0,2}",
            "Touch and hold an empty spot on your desktop. In Manage desktops, tap Settings → Home screen → New folder. Enter a name and tap Create. To fill it, hold an app in the app drawer, choose Add to folder, and select the folder you named.");
    private static final Guide FILL_FOLDER = new Guide("(?:put|add|move) (?:an? |my |some )?(?:app|apps|shortcut|shortcuts) (?:to|in|into) (?:a |an |my |the |an existing )?folder(?: "+HOME+")?",
            "In the app drawer, touch and hold the app, tap Add to folder, and choose the folder. Repeat for another app. To select several, use the drawer’s three-dot menu → Select apps.");

    private static final Guide[] GUIDES = {
        new Guide("(?:take|get|capture) (?:a |an )?(?:long|scrolling|full page) screenshot",
            "Press Power and Volume Down together. On screens that support scrolling, tap Capture more in the preview and drag the crop handles to include the part you want."),
        new Guide("(?:(?:take|get|make|grab) (?:a )?screenshot|(?:screen ?shot|screen capture)|(?:capture|screenshot) (?:my |the )?screen)",
            "Press Power and Volume Down together, then release them. Tap the small preview to edit or share the screenshot."),
        new Guide("(?:(?:record|video) (?:my |the )?screen|(?:start |make a )?(?:a )?screen record(?:ing)?)",
            "On a Pixel, swipe down twice to open Quick Settings and tap Screen record. Choose what to record, then tap Start. To finish, tap the recorder notification."),
        new Guide("(?:(?:change|manage|check|allow|deny|revoke|turn off) .{0,60}(?:permission|permissions)(?: for .{1,45})?|(?:give|allow|deny|remove|revoke) .{1,45} (?:camera|microphone|location) access)",
            "Open Android Settings → Apps, select the app, then tap Permissions. Choose the permission and the access you want. You can review the current choice there first."),
        new Guide("(?:stop|disable|silence|turn off|manage|change) (?:the )?(?:notifications|alerts) (?:from|for|on) .{1,50}",
            "Touch and hold a notification from that app, then open its notification settings. You can mute just that category if it has one. To review all of them, open Android Settings → Notifications → App notifications."),
        new Guide("(?:clear|empty) (?:the |an |my )?(?:app s |apps |app |application s )?cache(?: (?:of|for) .{1,45})?",
            "Open Android Settings → Apps, choose the app, then Storage & cache → Clear cache. This removes temporary files. Clear storage is a separate control that resets the app’s local data."),
        new Guide("(?:free up (?:some )?(?:space|storage)|(?:check|find|see) (?:which apps are using storage|what s using (?:space|storage)|my (?:free |available )?storage)|(?:check|see) available space)",
            "Open Android Settings → Storage to see space by category. Open Apps there to see which apps use the most space. Review large downloads or offline media before removing anything."),
        new Guide("(?:turn on|enable|use|find) (?:android s |the )?battery saver",
            "On a Pixel, open Android Settings → Battery → Battery Saver and switch it on. You can also add Battery Saver to Quick Settings for next time."),
        new Guide("(?:(?:use|open|run|see) (?:two|2) apps (?:in split screen|at (?:once|the same time)|side by side)|(?:use|start|enable) split screen)",
            "Open the first app and bring up Recents. Tap its icon above the preview, choose Split screen, then pick the second app. Some apps don’t offer split screen."),
        new Guide("(?:change|set|choose|pick) (?:my |the |a )?default (?:browser|sms|phone|messaging)(?: app)?",
            "Open Android Settings → Apps → Default apps. Pick the category, such as Browser app, and choose an installed app that supports it."),
        new Guide("(?:(?:make|set|choose|use) (?:nth desktop(?: 3d)?|this launcher) (?:as )?(?:my |the )?(?:default (?:launcher|home app)|home app)|change (?:my |the )?default launcher)",
            "In 3D settings → Launcher, tap Set default Home and choose Nth Desktop 3D. You can also open Android Settings → Apps → Default apps → Home app."),
        new Guide("(?:(?:check|look) for (?:an? |new )?(?:android|system|software) updates?|update (?:android|my phone))",
            "On a Pixel, open Android Settings → System → Software updates (or System update) to see what’s available for this phone. Android shows installation and restart options there."),
        new Guide("(?:make (?:the |my )?(?:system )?(?:text|font) (?:bigger|larger|smaller)|(?:increase|change|adjust) (?:my |the )?(?:system )?(?:text|font) size)",
            "In Android Settings, search for “Font size” and adjust the slider under Display size and text. The preview shows how text will look. For launcher icon labels alone, use 3D settings → Home screen → Label text size."),
        new Guide("(?:change|set|edit) (?:my |the )?android version(?: number)? (?:in|using|with) (?:nth )?nota(?: ai)?",
            "Your Android version changes when the phone installs a system software update. On a Pixel, check Android Settings → System → Software updates."),
        new Guide("(?:uninstall|remove) apps (?:silently|without (?:asking|confirmation))",
            "Android asks you for confirmation when this launcher requests an uninstall. Use Select apps in the drawer or a folder to group your choices, then review each Android prompt."),
        new Guide("(?:what s|what is|explain) the difference between (?:the |my )?(?:app drawer and (?:the |my )?home screen|home screen and (?:the |my )?app drawer)",
            "The app drawer lists all your installed apps that have launcher icons. The home screen is the layout you arrange with selected shortcuts, folders and widgets. Removing a shortcut from the desktop keeps the app installed."),
        new Guide("(?:find|see|view) (?:all |my |all my )*(?:installed )?apps|where (?:are|do i find) (?:all |my |all my )*(?:installed )?apps",
            "Open the app drawer to see your installed apps and search by name. Swipe up on an empty part of the desktop if Swipe up is assigned to the app drawer."),
        new Guide("(?:show|fit|have) (?:more|fewer) icons on (?:my |the )?(?:desktop|home screen)",
            "Go to 3D settings → Home screen → Desktop grid. Increase the columns or rows to fit more items, or reduce them for a less crowded layout."),
        new Guide("(?:(?:back up|backup|export|save) (?:my |the |a )?(?:layout|nth desktop 3d|launcher|desktop|home screen)(?: layout| setup| backup| settings)?|(?:does|will|can) (?:my |a |the )?(?:desktop |launcher )?backup (?:include|save|contain) .{0,45}(?:folders|notes|widgets|chats).{0,22})",
            "Open 3D settings → Backup & restore → Export desktop backup and choose where to save the .nth3dbackup file. It includes desktops, folders, dock spaces, widget placements, notes, Nota chats, scenes and settings. Android can ask you to reconnect widgets after restoring."),
        new Guide("(?:restore|reload) (?:my |a |the )?(?:saved )?(?:desktop|launcher|nth desktop 3d)? ?(?:backup|layout|setup)(?: (?:on|to) .{1,30})?",
            "Go to 3D settings → Backup & restore → Restore backup, choose your .nth3dbackup file and review the preview before confirming. If Android requests access to a widget, use Restore widgets on the same page."),
        new Guide("(?:(?:import|restore|bring|transfer|move) .{0,55}(?:from|out of) (?:nova(?: launcher)?|launcher3|another launcher)(?: backup)?|import (?:a |my )?(?:nova|launcher3) backup)",
            "Open 3D settings → Backup & restore → Import from another launcher. Pick a Nova backup or Launcher3 database and review the preview. Nth Desktop matches installed apps and recreates supported folders. It skips entries it can’t use."),
        new Guide("(?:sort|alphabetize|organize|order|arrange) (?:the |my )?apps (?:alphabetically )?(?:in|inside) (?:a |my |the )?folders?(?: alphabetically| by name| from a to z)?",
            "For one folder, open it, tap the three dots and choose Sort apps. For the default across folders, open 3D settings → Folders → Sort apps. Choose Name (A–Z) to alphabetize the apps or Name (Z–A) to reverse the order."),
        new Guide("(?:(?:move|add|select|uninstall|remove) (?:several|multiple|many|a few) apps(?: .{0,55})?|(?:move|uninstall|select) apps (?:in bulk|in a batch|together|at once)(?: .{0,40})?)",
            "In the app drawer or an open folder, tap the three dots → Select apps. Tap each app, then choose the action. You can create a folder from the selection or choose an existing folder. For eligible apps, Uninstall opens Android’s confirmation for each app."),
        new Guide("(?:put|move|drag|add|place) (?:a |my |the )?(?:desktop |home screen )?folder (?:from (?:my |the )?(?:desktop|home screen) )?(?:in|into|on|onto|to) (?:my |the )?dock",
            "In 3D settings → Dock, enable Show dock spaces if needed. Touch and hold the folder on the desktop, drag it onto an empty dock space and release. If dragging is locked, check Lock desktop layout in Home screen settings."),
        new Guide("(?:place|put|move|snap|position) (?:apps|icons|widgets|folders)(?: .{0,28})? (?:halfway|between|half a cell|on half cells)(?: .{0,40})?",
            "Go to 3D settings → Home screen → Desktop grid and enable Subgrid positioning. Drag the item until its preview sits halfway between rows or columns, then release."),
        new Guide("(?:(?:change|set|adjust) (?:the |my )?(?:number of )?(?:rows|columns|grid size|desktop grid)(?: (?:on|of|in) (?:my |the )?(?:home screen|desktop))?|change (?:my |the )?(?:desktop|home screen) grid(?: size)?)",
            "Open 3D settings → Home screen → Desktop grid. Adjust the row and column counts, check the preview, then tap Apply. Subgrid positioning lets items sit between full cells."),
        new Guide("(?:change|make|set|switch) (?:my |the )?(?:app drawer|drawer)(?: scrolling)? (?:to |to scroll |scroll )?(?:sideways|horizontally|vertically|horizontal|vertical)",
            "Open 3D settings → App drawer → App drawer scrolling. Choose Horizontal for sideways pages or Vertical for an up-and-down list."),
        new Guide("(?:(?:my |the )?(?:google )?discover(?: feed)? (?:is blank|is empty|won t load|isn t loading|stopped working|won t connect)(?: .{0,50})?|(?:fix|reconnect) (?:my |the )?(?:google )?discover(?: feed)?)",
            "In 3D settings → Feed page, check Enable feed, Google Discover as the feed provider, and Feed edge swipe. Swipe right from the first desktop. If it stays blank after an update, open the Google app’s App info, tap Force stop, reopen Google and try the swipe again."),
        new Guide("(?:change|set|customize|assign) (?:what (?:a |my )?swipe (?:up|down) does|(?:the |my )?swipe (?:up|down)(?: gesture| action)?)",
            "Open 3D settings → Gestures, select Swipe up or Swipe down and choose its action. Try the gesture on empty desktop space."),
        new Guide("(?:add|put|place) (?:a |an? android )?widget(?: (?:to|on|onto) (?:my |the )?(?:desktop|home screen))?",
            "Touch and hold an empty part of the desktop, choose Widgets, then pick the widget and its size. Follow any Android configuration prompt and place it on the desktop."),
        new Guide("(?:change|set|switch) (?:my |the )?(?:desktop )?wallpaper to (?:a |my |one of my )?(?:photos?|pictures?|images?)",
            "Open 3D settings → Wallpaper → Choose a photo. Select the image using the Android picker."),
        new Guide("(?:(?:lock|unlock) (?:my |the )?(?:desktop|home screen)(?: layout)?|stop (?:my )?icons (?:from )?moving (?:when i drag them|on (?:my |the )?desktop))",
            "Open 3D settings → Home screen → Lock desktop layout. Turn it on to prevent dragging and resizing, or turn it off to rearrange items."),
        new Guide("(?:what happens if i |what would happen if i |should i )(?:turn off|disable) (?:the )?(?:tilt|parallax|tilt parallax)",
            "Turning off Tilt parallax stops the desktop perspective from shifting when you tilt the phone. To try it, say “turn off tilt”. You can turn it back on the same way."),
        new Guide("(?:(?:turn|switch) (?:on|off) |(?:enable|disable) |(?:turn|switch) )(?:wi fi|wifi|bluetooth|airplane mode|mobile data)(?: on| off)?",
            "Open Android Quick Settings by swiping down twice from the top edge. Use Internet for Wi-Fi or mobile data, or tap Bluetooth or Airplane mode. Check the tile to confirm the change."),
        new Guide("(?:send|text) (?:a |an? )?(?:text|sms|message)(?: .{0,150})?",
            "I can help draft a message here. To send it, open Messages, choose the recipient, review the text and tap Send."),
        new Guide("(?:set|create|start) (?:a |an )?alarm(?: .{0,70})?",
            "Open Clock → Alarm, tap Add, pick the time and check AM or PM. I can guide you through setting it. The alarm will appear in Clock after you save it."),
        new Guide("(?:delete|remove) (?:a |my |the )?(?:file|files)(?: .{0,60})?",
            "Open the Files app, find the file (for example, in Downloads), then use its menu to move it to Trash. Review the file there before confirming removal."),
        new Guide("(?:make|create|write|give me) (?:a |an )?(?:weekend |overnight |two day )?(?:packing|travel) (?:checklist|list)",
            "Weekend packing checklist\n• Clothes for each day, a spare layer and sleepwear\n• Toiletries and any regular medication\n• Phone, charger, keys, wallet and ID\n• Tickets or reservation details\n• One weather-specific item, such as a rain jacket"),
        new Guide("(?:how (?:does a rainbow form|do rainbows form)|what (?:causes|makes) (?:a rainbow|rainbows)|explain (?:how )?(?:rainbows|a rainbow)(?: form| forms)?)",
            "A rainbow appears when sunlight bends as it enters raindrops, reflects inside them and bends again as it leaves. Different colors bend by different amounts, so drops at different angles send different colors toward your eyes.")
    };

    private static String howToSubject(String q) {
        return q.replaceFirst("^(?:how (?:do|can|would|should) (?:i|you|we) |i want to |i d like to |how to |show me how to |tell me how to |what (?:happens|would happen) if i |what if i |where (?:do|can) i |can i |can you |could you |please |help me (?:to )?)+", "")
            .replaceFirst(" (?:on|with) (?:my |a |an |this )?(?:pixel(?: [0-9]+(?: pro)?)?(?: phone)?|android(?: phone)?)$", "");
    }

    static String folderHelp(String text, boolean discussingFolder) {
        String subject=howToSubject(LiveQuestionPolicy.words(text));
        if (CREATE_FOLDER.subject.matcher(subject).matches()) return CREATE_FOLDER.answer;
        if (FILL_FOLDER.subject.matcher(subject).matches()) return FILL_FOLDER.answer;
        if (discussingFolder && subject.matches("(?:add|put|move) (?:my |some |an? )?(?:apps?|shortcuts?)(?: (?:to|in|into) (?:it|that|there|this one|that folder))?"))
            return FILL_FOLDER.answer;
        return null;
    }

    static String answer(String text, SettingsModel model, Context context) {
        String calculation = NotaOfflineTasks.calculate(text);
        if (calculation != null) return calculation;
        String q = LiveQuestionPolicy.words(text);
        if (q.matches("(?:what(?: s| is)|tell me) (?:the |my )?(?:current |local )?time(?: is it)?(?: (?:on my phone|here|now))?|what time is it(?: (?:on my phone|here|now))?"))
            return "Your device time is " + android.text.format.DateFormat.getTimeFormat(context).format(new Date()) + ".";
        if (q.matches("(?:what(?: s| is) (?:today s|the current|the) date|what date is it)(?: today)?"))
            return java.text.DateFormat.getDateInstance(java.text.DateFormat.FULL).format(new Date());
        String subject = howToSubject(q);
        for (Guide guide : GUIDES) if (guide.subject.matcher(subject).matches()) return guide.answer;
        if (q.matches("(?:help|help me|settings|change settings|change something|what can you do(?: offline| on this device)?|i need help)"))
            return "I can explain Android and launcher settings, look up values on this device, calculate, shorten text, or help plan a day. Try “How do I back up my layout?”, “What is 15% of 80?” or “turn off tilt”.";
        String value = setting(q, model);
        if (value != null) return value;
        if (q.matches("(?:(?:can|could) you )?(?:how (?:do|can|would) i|how to|(?:show|tell) me how to|what (?:happens|would happen) if i|what if i|where can i) .+")) {
            // Parse the proposed command only to locate the control. Asking how must leave the value intact.
            SettingsCommands.Command command = SettingsCommands.parse(subject);
            if (command != null && command.id != null) {
                SettingsModel.Spec spec = model.specs.get(command.id);
                if (spec != null) return describe(spec);
            }
        }
        return null;
    }

    private static String setting(String q, SettingsModel model) {
        String name = q.replaceFirst("^what (?:does|do) (.+) do$", "$1").replaceFirst("^(?:(?:what (?:is|are)|what s|where (?:is|are)|how do i (?:change|find)|how can i (?:change|find)|tell me|explain|is|are) )", "")
            .replaceFirst("^(?:the |my |current )+", "")
            .replaceFirst(" (?:setting|set to|enabled|turned on|turned off|on|off)(?: right now)?$", "");
        if (name.equals("tilt") || name.equals("parallax")) name = "tilt parallax";
        for (SettingsModel.Spec spec : model.specs.values()) {
            if (!name.equals(spec.normalizedTitle)) continue;
            return describe(spec);
        }
        return null;
    }

    private static String describe(SettingsModel.Spec spec) {
        String page = spec.page;
        for (String[] p : SettingsStudio.PAGES) if (p[0].equals(page)) { page = p[1]; break; }
        String location = "3D settings → " + page;
        if (SettingsModel.gridSetting(spec.id)) location += " → Desktop grid";
        return spec.title + " is currently " + spec.value() + ". " + spec.help + "\n\nFind it in " + location + ".";
    }

    static String offlineLimit(String question) {
        String q = LiveQuestionPolicy.words(question);
        if (LiveQuestionPolicy.measuredBatteryReview(question))
            return "You can see your own phone’s usage in Android Settings → Battery → Battery usage. For a reviewer’s measured runtime, enable Cloud questions. Compare results from the same test, such as continuous web browsing.";
        if (LiveQuestionPolicy.nextGame(question))
            return "I need a current team schedule to check the next opponent. Open your sports app’s Schedule, or enable Cloud questions and ask again.";
        if (q.matches(".*\\b(?:weather|forecast)\\b.*"))
            return "Your weather app can show its saved forecast and the time it was updated. For a fresh forecast here, enable Cloud questions and include a city.";
        if (q.matches(".*\\b(?:latest|newest|current) android (?:release|version)\\b.*"))
            return "To check what your phone can install, open Android Settings → System → Software updates. To look up the latest Android release online, enable Cloud questions.";
        if (q.matches(".*\\b(?:news|headlines)\\b.*"))
            return "I don’t have a live news feed in this chat while offline. Open your news app or enable Cloud questions to look up current headlines.";
        return "I don’t have an offline answer for that question. Turn on Cloud questions and send it again for a broader answer.";
    }
}
