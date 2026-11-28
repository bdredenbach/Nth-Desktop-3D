package com.nth.desktop3d;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.nth.desktop3d.NotaClarification.*;
import static com.nth.desktop3d.NotaClarification.DefaultTarget.*;

public class NotaClarificationTest {
    @Test public void recognizesIncompleteRequests() {
        for (String text : new String[]{"Make default", "Set it as my default.", "Could you please make this the default?", "Set as default please"})
            assertEquals(text, DEFAULT, request(words(text), false));
        assertEquals(OPEN, request(words("Launch it"), true));
        assertEquals(DISABLE, request(words("Switch that off."), false));
        assertEquals(ENABLE, request(words("Turn on"), true));
        assertEquals(SUMMARIZE, request(words("Summarise this."), false));
        assertEquals(SHORTEN, request(words("Make it shorter"), false));
        assertNull(request(words("Make it shorter"), true));
        assertNull(request(words("Rewrite the paragraph below"), false));
    }

    @Test public void resolvesNamedTargetsAndOrdinals() {
        for (String text : new String[]{"the launcher", "Home app", "the first one", "make Nth Desktop 3D my default launcher"})
            assertEquals(text, HOME_APP, defaultTarget(words(text)));
        assertEquals(HOME_PAGE, defaultTarget(words("the second one")));
        assertEquals(HOME_PAGE, defaultTarget(words("Set my default home page")));
        assertEquals(OTHER_APP, defaultTarget(words("Another default app")));
        assertEquals(OTHER_APP, defaultTarget(words("I meant the browser")));
        assertEquals(OTHER_APP, defaultTarget(words("My digital assistant app")));
        assertEquals(NOTA_ASSISTANT, defaultTarget(words("make Nth Nota AI my default assistant")));
        assertTrue(explicitDefault(words("Make this the default launcher")));
        assertFalse(explicitDefault(words("the launcher")));
        assertNull(defaultTarget(words("Yes")));
        assertTrue(stillUnclear(words("Sure")));
        assertTrue(cancel(words("Never mind.")));
    }

    @Test public void leavesCompleteCommandsAndDiscussionAlone() {
        for (String text : new String[]{"How do I make Chrome the default?", "Write a poem about a launcher",
                "Set a default value in Python", "Turn the dock off", "Open Audible", "What is the default home app?"}) {
            assertNull(text, request(words(text), false));
            assertNull(text, defaultTarget(words(text)));
        }
        assertNull(saved("unknown_future_prompt"));
        assertEquals("Rewrite the following text:\n\nMake default", REWRITE.writingRequest("Text: Make default"));
    }
}
