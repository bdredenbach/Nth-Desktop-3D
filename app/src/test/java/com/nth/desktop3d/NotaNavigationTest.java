package com.nth.desktop3d;

import org.junit.Test;
import static org.junit.Assert.*;

public class NotaNavigationTest {
    @Test public void recognizesSystemControlsAndLeavesOtherGesturesAlone() {
        for (String request : new String[]{"how do i change the android navigation",
                "switch from 3 buttons to gestures on my pixel 10",
                "how do i change gesture navigation on my pixel",
                "change my phone s navigation","how can i get the three buttons back"}) {
            assertTrue(request, NotaNavigation.matches(request));
        }
        assertFalse(NotaNavigation.matches("change what my swipe up gesture does"));
        assertFalse(NotaNavigation.matches("how do i change navigation in google maps"));
        assertFalse(NotaNavigation.matches("write about gesture navigation"));
    }

    @Test public void namedDeviceOverridesHostAndUnknownDevicesGetSearchInstructions() {
        assertTrue(NotaNavigation.directions("", "Google", "Pixel 10").contains("System → Navigation mode"));
        assertTrue(NotaNavigation.directions("on a galaxy", "Google", "Pixel 10").contains("Display → Navigation bar"));
        assertTrue(NotaNavigation.directions("on motorola", "Google", "Pixel 10").contains("search for"));
        assertTrue(NotaNavigation.directions("", "other", "phone").contains("search for"));
        assertTrue(NotaNavigation.followUp("what about on samsung"));
    }
}
