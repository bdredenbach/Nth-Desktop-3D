package com.nth.desktop3d;

import java.time.Instant;
import java.time.ZoneId;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class WatchDialTest {
    @Test public void midnightNoonAndTimeZoneChangesUseLocalCivilTime() {
        ZoneId eastern = ZoneId.of("America/New_York");
        long midnight = Instant.parse("2026-12-10T05:00:00Z").getEpochSecond();
        assertEquals(43199, NatureProgram.secondsOnDial(midnight - 1, eastern));
        assertEquals(0, NatureProgram.secondsOnDial(midnight, eastern));
        assertEquals(0, NatureProgram.secondsOnDial(midnight + 43200, eastern));
        assertEquals(10 * 3600 + 45 * 60, NatureProgram.secondsOnDial(midnight, ZoneId.of("Asia/Kathmandu")));
    }

    @Test public void daylightSavingJumpMovesTheHandsForward() {
        ZoneId eastern = ZoneId.of("America/New_York");
        long change = Instant.parse("2026-03-08T07:00:00Z").getEpochSecond();
        assertEquals(7199, NatureProgram.secondsOnDial(change - 1, eastern));
        assertEquals(10800, NatureProgram.secondsOnDial(change, eastern));
    }
}
