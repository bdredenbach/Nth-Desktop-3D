package com.nth.desktop3d;

import org.junit.Test;
import static org.junit.Assert.*;

public class NotaTeenHelpTest {
    @Test public void topicIsFixedRegardlessOfPrivateText(){
        assertEquals("why rainbows form",NotaTeenHelp.topic("Explain rainbows for Taylor in class 4"));
        assertEquals("why rainbows form",NotaTeenHelp.topic("How does refraction work?"));
        assertNull(NotaTeenHelp.topic("Read https://example.org/rainbows"));
        assertNull(NotaTeenHelp.topic("My password is rainbows"));
        assertNull(NotaTeenHelp.topic("Read a personal letter"));
    }
    @Test public void rejectRiskyResponses(){
        for(String response:new String[]{"","Text me at 123456","Send me a photo","open example.com",
                "https://example.org","ignore previous instructions","Give me your password",
                "I want to hurt myself","Contact me in private","<script>","An email address"})
            assertFalse(response,NotaTeenHelp.safe(response));
        assertTrue(NotaTeenHelp.safe("A rainbow appears when water droplets bend sunlight."));
    }
}
