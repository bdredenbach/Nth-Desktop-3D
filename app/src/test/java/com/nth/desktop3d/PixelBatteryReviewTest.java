package com.nth.desktop3d;

import java.util.Collections;
import org.junit.Test;
import static org.junit.Assert.*;

public class PixelBatteryReviewTest {
    private static LiveAnswer result(String title, String text) {
        return new LiveAnswer(text,"Web sources",1L,Collections.singletonList(
                new LiveAnswer.Source(title,"https://example.org/review","","")),false);
    }
    @Test public void requiresMatchingModelInBothSourceAndMeasurement() {
        String claim="The Pixel 10 lasted 13 hours and 13 minutes with Smooth Display off.";
        assertTrue(PixelBatteryReview.supported("pixel 10",result("Pixel 10 review",claim)));
        assertFalse(PixelBatteryReview.supported("pixel 10 pro",result("Pixel 10 review",claim)));
        assertFalse(PixelBatteryReview.supported("pixel 10",result("Pixel 10 Pro review",claim)));
        assertFalse(PixelBatteryReview.supported("pixel 10",result("Pixel 10 review",claim.replace("Pixel 10","Pixel 10 Pro"))));
        assertFalse(PixelBatteryReview.supported("pixel 10",result("Pixel 10 review",claim.replace("Smooth Display off","the supplied charger"))));
        assertFalse(PixelBatteryReview.supported("pixel 10",LiveAnswer.plain(claim,"AI answer")));
    }
}
