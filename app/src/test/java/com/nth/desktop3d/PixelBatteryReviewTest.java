package com.nth.desktop3d;

import org.junit.Test;
import static org.junit.Assert.*;

public class PixelBatteryReviewTest {
    private final String page = "{\"datePublished\":\"2025-08-20\"}<h1>Google Pixel 10 review</h1><p>The Pixel 10 lasted 13 hours and 13 minutes with Smooth Display off.</p>";
    @Test public void requiresExactModelAndUnambiguousMeasurement() {
        assertTrue(PixelBatteryReview.extract("pixel 10",page,0).text.contains("2025-08-20"));
        assertNull(PixelBatteryReview.extract("pixel 10 pro",page,0));
        assertNull(PixelBatteryReview.extract("pixel 10",page.replace("The Pixel 10 lasted","The Pixel 10 Pro lasted"),0));
        assertNull(PixelBatteryReview.extract("pixel 10",page.replace("Smooth Display off","the supplied charger"),0));
        assertNull(PixelBatteryReview.extract("pixel 10",page.replace("13 minutes with","13 minutes or 14 hours and 12 minutes with"),0));
    }
}
