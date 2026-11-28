package com.nth.desktop3d;

/** Each welcome card has an editable question and a reply available on the device. */
enum NotaStarter {
    SUNSET("Explore an idea", "Understand something new", "Why does the sky change color at sunset?",
            "When the Sun is low, its light travels through more air before it reaches your eyes. Air molecules scatter blue light more strongly than red light. Along that longer path, much of the blue light scatters out of the direct beam, so the light reaching you from the Sun looks orange or red. Clouds can catch that same light and glow pink underneath."),
    THANK_YOU("Make something", "Find the words you need", "Help me write a warm thank-you message.",
            "“I’ve been thinking about what you did for me. It meant a lot that you took the time, and I wanted you to know I really appreciated it. I’m glad you’re in my corner.”\n\nTo make it sound more like you, replace the first sentence with one specific detail, like “Thank you for calling on my first day. Hearing a familiar voice helped me settle in.”"),
    DAY_PLAN("Plan my day", "Turn a thought into a plan", "Help me plan a relaxed, productive day.",
            "Start with one thing you’d feel good finishing today. Write down the first small step and give it 25 minutes before you check messages. Then get up for a five-minute break.\n\nAfter lunch, group two small errands into one block and leave the next half hour open. Before you finish for the day, jot down where to pick up tomorrow so you can switch off tonight."),
    DESKTOP("Shape my desktop", "Make this space your own", "How can I make my desktop feel calmer?",
            "Try one change first. Open 3D settings → Scenes & motion and turn on Reduced motion. If it’s the way icons shift when you tilt your phone that bothers you, you can also type “turn off tilt” here.\n\nFor a quieter home screen, keep your daily apps in the dock and group occasional apps in one folder.");

    final String title, detail, question;
    private final String answer, normalizedQuestion;

    NotaStarter(String title, String detail, String question, String answer) {
        this.title = title;
        this.detail = detail;
        this.question = question;
        this.answer = answer;
        normalizedQuestion = LiveQuestionPolicy.words(question);
    }

    static NotaStarter find(String question) {
        String normalized = LiveQuestionPolicy.words(question);
        for (NotaStarter starter : values()) {
            if (starter.normalizedQuestion.equals(normalized)) return starter;
        }
        return null;
    }

    LiveAnswer complete(LiveAnswer generated, SettingsModel settings) {
        if (generated.searchFallback) return builtIn(settings);
        if (this==DAY_PLAN) {
            String q=LiveQuestionPolicy.words(generated.text);
            boolean asksForDetails=q.matches(".*\\b(?:please provide|please share|what tasks|what would you like to|what time do you|what time would|could you share|list your tasks)\\b.*");
            boolean offersPlan=q.matches(".*\\b(?:morning|afternoon|evening|take a break|minutes|start with|first step)\\b.*");
            if (asksForDetails && !offersPlan) return builtIn(settings);
        }
        return generated;
    }

    LiveAnswer builtIn(SettingsModel settings) {
        String text = answer;
        if (this == DESKTOP && settings.value("reduced_motion") == 1) {
            text = "Reduced motion is already on. To quiet the layout, keep just your daily apps in the dock and group occasional apps in one folder. Pick a still wallpaper if the moving background still draws your eye.";
        }
        return LiveAnswer.plain(text, "Built-in answer");
    }
}
