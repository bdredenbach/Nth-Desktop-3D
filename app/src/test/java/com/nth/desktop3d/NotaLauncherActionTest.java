package com.nth.desktop3d;

import static org.junit.Assert.*;
import org.junit.Test;

public class NotaLauncherActionTest {
    @Test public void paraphrasesReachTheirNamedControl() {
        matches(NotaLauncherAction.DISCOVER, "Could you please pull up my Google Discover feed?",
            "Select the “Open Google Discover” button in Feed settings", "Take me to Discover");
        matches(NotaLauncherAction.ASK_REPAIR, "Restore my Google discover", "Bring back my Discover feed",
            "When I swipe right on my home screen I used to get the Google Discover feed.");
        matches(NotaLauncherAction.RESTORE_SWIPE,"Restore the right swipe for my Google Discover feed",
            "I want Google Discover back when I swipe right");
        matches(NotaLauncherAction.FEED_SETTINGS,"Open Google Discover settings");
        matches(NotaLauncherAction.FEED_DETAILS,"Show Discover status");
        matches(NotaLauncherAction.ASK_FEED,"Open the feed");
        matches(NotaLauncherAction.NTH_FEED,"Take me to the built-in feed");
        matches(NotaLauncherAction.GOOGLE_APP,"Launch the Google app");
        matches(NotaLauncherAction.WIDGETS,"Help me choose a widget","Open my widget picker");
        matches(NotaLauncherAction.DOCK_SPACES,"Edit the dock spaces","Take me to my dock slots");
        matches(NotaLauncherAction.DESKTOPS,"Rearrange my home screens");
        matches(NotaLauncherAction.GRID,"Show my home screen grid editor");
        matches(NotaLauncherAction.APP_DRAWER,"Show me all my apps");
        matches(NotaLauncherAction.HORIZONTAL,"Set my app drawer scrolling to horizontal");
        matches(NotaLauncherAction.VERTICAL,"Make the app drawer scroll up and down");
    }

    @Test public void questionsAppNamesAndCompoundRequestsDoNotExecute() {
        matches(null, "How do I open Google Discover?", "Don't open Google Discover",
            "Open Discover Bank", "Open Feedly", "Restore my desktop backup",
            "Open the widget picker if the dock is empty","Open Google Discover or Nth Feed",
            "Open Google Discover and then open the app drawer","Why won't my widget open?",
            "Can I change the app drawer to scroll sideways?", "Write a message about my Google Discover feed");
        assertNull(SettingsCommands.parse("Open Discover Bank"));
        assertNull(SettingsCommands.parse("Open Feedly"));
    }

    @Test public void shortAnswersDependOnThePendingQuestion() {
        assertEquals(NotaLauncherAction.RESTORE_SWIPE,NotaLauncherAction.followUp("the second one",NotaClarification.DISCOVER_REPAIR));
        assertEquals(NotaLauncherAction.NTH_FEED,NotaLauncherAction.followUp("the second one",NotaClarification.FEED_TARGET));
        assertEquals(NotaLauncherAction.DISCOVER,NotaLauncherAction.followUp("open it",NotaClarification.DISCOVER_REPAIR));
        assertEquals(NotaLauncherAction.ASK_FEED,NotaLauncherAction.followUp("open it",NotaClarification.FEED_TARGET));
        assertNull(NotaLauncherAction.followUp("the second one",null));
    }

    private static void matches(NotaLauncherAction expected,String... requests) {
        for(String request:requests)assertEquals(request,expected,NotaLauncherAction.resolve(NotaClarification.words(request),null));
    }
}
