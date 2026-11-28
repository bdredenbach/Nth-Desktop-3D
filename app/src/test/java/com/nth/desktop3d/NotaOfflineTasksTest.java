package com.nth.desktop3d;

import org.junit.Test;
import static org.junit.Assert.*;

public class NotaOfflineTasksTest {
    @Test public void arithmeticRespectsPrecedenceAndRefusesUnparsedInput() {
        assertTrue(NotaOfflineTasks.calculate("What is (3 + 5) / 2?").endsWith("= 4"));
        assertTrue(NotaOfflineTasks.calculate("What is -1.5 times 4?").endsWith("= -6"));
        assertEquals("Division by zero is undefined.",NotaOfflineTasks.calculate("Divide 1 by 0."));
        assertNull(NotaOfflineTasks.calculate("What is 5 + 6 dollars in euros today?"));
        assertNull(NotaOfflineTasks.calculate("What is 5 6 + 1?"));
    }
    @Test public void onlineAndOfflineWordingDoesNotRunQuotedOrNegatedCommands() {
        assertNull(SettingsCommands.parse("Don't turn off tilt"));
        assertNull(SettingsCommands.parse("If I turn off the dock, what happens?"));
        assertNull(SettingsCommands.parse("Tell me a story about how to enable tilt"));
        assertNull(SettingsCommands.parse("Where is app drawer icon size?"));
        assertNull(SettingsCommands.parse("Show me how to turn off tilt"));
        assertNull(SettingsCommands.parse("Make a joke about turning off tilt"));
        assertEquals("tilt",SettingsCommands.parse("Would you turn off tilt?").id);
    }
    @Test public void batteryReviewRequiresARealDuration() {
        assertTrue(LiveQuestionPolicy.measuredBatteryReview("What is the battery life in a recent review?"));
        assertFalse(LiveQuestionPolicy.hasBatteryDuration("I keep reading its battery life is bad."));
        assertTrue(LiveQuestionPolicy.hasBatteryDuration("The web browsing test ran for 13 hours."));
    }
    @Test public void headlinesSeparateCachedStoriesFromCurrentOnes() {
        java.time.Clock clock=java.time.Clock.fixed(java.time.Instant.parse("2026-11-28T20:00:00Z"),java.time.ZoneOffset.UTC);
        FeedParser.Entry stale=new FeedParser.Entry("Earlier story","https://example.org/old","","BBC","Technology",clock.millis()-90_000_000);
        FeedParser.Entry current=new FeedParser.Entry("Current story","https://example.org/new","","BBC","Technology",clock.millis()-2000);
        assertEquals(NotaHeadlines.TECHNOLOGY,NotaHeadlines.match("What are today’s headlines for Technology news?"));
        assertNull(NotaHeadlines.match("Write a poem about technology news"));
        assertNull(NotaHeadlines.TECHNOLOGY.read(java.util.Collections.singletonList(stale),clock,false));
        LiveAnswer live=NotaHeadlines.TECHNOLOGY.read(java.util.Arrays.asList(stale,current,current),clock,false);
        assertEquals(1,live.sources.size());assertTrue(live.text.contains("Current story"));
        assertEquals("Saved feed",NotaHeadlines.TECHNOLOGY.read(java.util.Collections.singletonList(stale),clock,true).kind);
    }
    @Test public void dayPlanGivesSomethingToUseBeforeAskingForDetails() {
        LiveAnswer prompt=LiveAnswer.plain("Please provide the tasks and your preferred start time.","AI answer");
        assertEquals("Built-in answer",NotaStarter.DAY_PLAN.complete(prompt,null).kind);
        LiveAnswer plan=LiveAnswer.plain("Start with your most important task. What time would you like to begin?","AI answer");
        assertSame(plan,NotaStarter.DAY_PLAN.complete(plan,null));
    }
}
