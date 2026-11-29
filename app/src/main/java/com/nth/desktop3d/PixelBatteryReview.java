package com.nth.desktop3d;

import java.util.Collections;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Extract only an explicitly attributed measurement from the original Pixel review. */
final class PixelBatteryReview {
    private static final Pattern MODEL = Pattern.compile("\\bpixel (\\d{1,2}a?(?: pro(?: xl| fold)?| xl| fold)?)\\b");
    private static final Pattern HEADING = Pattern.compile("(?is)<h1\\b[^>]*>(.{1,600}?)</h1>");
    private static final Pattern PARAGRAPH = Pattern.compile("(?is)<p(?:\\s[^>]{0,400})?>(.{1,5000}?)</p>");
    private static final Pattern DATE = Pattern.compile("\"datePublished\"\\s*:\\s*\"(\\d{4}-\\d{2}-\\d{2})");
    private static final Pattern DURATION = Pattern.compile("(?i)\\b(\\d{1,2}) hours?(?: and|,)? (\\d{1,2}) minutes?\\b");
    private static final Pattern CONDITION = Pattern.compile("(?i)\\b(?:smooth display (?:turned |switched )?(?:off|on)|continuous web browsing|web browsing|video playback|video streaming|gaming)\\b");

    static String model(String question) {
        Matcher matches = MODEL.matcher(LiveQuestionPolicy.words(question));
        if (!matches.find()) return null;
        String model = matches.group();
        return matches.find() ? null : model;
    }

    static boolean matchesSource(String model, LiveAnswer answer) {
        if (model == null) return true;
        Matcher mention=MODEL.matcher(LiveQuestionPolicy.words(answer.text));
        boolean named=false;
        while(mention.find())if(model.equals(mention.group()))named=true;
        if(!named)return false;
        for (LiveAnswer.Source source : answer.sources)
            if (model.equals(model(source.title)) || model.equals(model(source.url)))return true;
        return false;
    }

    static String url(String model) {
        return "https://www.tomsguide.com/phones/google-pixel-phones/google-" + model.replace(' ', '-') + "-review";
    }

    static LiveAnswer extract(String model, String html, long now) {
        Matcher heading = HEADING.matcher(html);
        Matcher publication = DATE.matcher(html);
        if (!heading.find() || !publication.find()) return null;
        String title = heading.group(1).replaceAll("<[^>]+>", "");
        if (!model.equals(model(title))) return null;
        String published = publication.group(1);
        Matcher paragraphs = PARAGRAPH.matcher(html).region(heading.end(), html.length());
        while (paragraphs.find()) {
            String paragraph = paragraphs.group(1).replaceAll("<[^>]+>", "").replace("&nbsp;", " ");
            for (String sentence : paragraph.split("[.!?;]|[—–]")) {
                if (!model.equals(model(sentence))) continue;
                Matcher duration = DURATION.matcher(sentence);
                Matcher condition = CONDITION.matcher(sentence);
                if (!duration.find() || !condition.find()) continue;
                String hours = duration.group(1);
                int minutes = Integer.parseInt(duration.group(2));
                if (minutes > 59 || duration.find()) continue;
                String name = model.substring(0, 1).toUpperCase(Locale.ROOT) + model.substring(1);
                String setting = condition.group().toLowerCase(Locale.ROOT);
                String result = "Tom’s Guide’s " + published + " review measured " + hours + " hours and " + minutes
                    + " minutes for the " + name + " (" + setting + "). That is a published test result. Your phone’s runtime depends on how you use it.";
                return new LiveAnswer(result, "Published battery test", now, Collections.singletonList(
                    new LiveAnswer.Source("Tom’s Guide · " + name + " review", url(model), "", published)), false);
            }
        }
        return null;
    }
}
