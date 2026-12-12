package com.nth.desktop3d;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Check the model and measured conditions on a sourced search response. */
final class PixelBatteryReview {
    private static final Pattern MODEL = Pattern.compile("\\bpixel (\\d{1,2}a?(?: pro(?: xl| fold)?| xl| fold)?)\\b");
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

    static boolean supported(String model, LiveAnswer answer) {
        return !answer.searchFallback && "Web sources".equals(answer.kind) && !answer.sources.isEmpty()
            && LiveQuestionPolicy.hasBatteryTestConditions(answer.text) && matchesSource(model,answer);
    }
}
