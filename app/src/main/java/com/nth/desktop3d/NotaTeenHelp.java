package com.nth.desktop3d;

import java.util.Collections;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;
import org.json.JSONObject;

/** Only fixed topic prompts can leave the phone. No chat history, search, tools or model-supplied links. */
final class NotaTeenHelp {
    private static final String[][] TOPICS={
        {"rainbows?|refraction","why rainbows form"},
        {"eclipse|eclipses","how a lunar eclipse works"},
        {"moon|lunar","the phases of the Moon"},
        {"planet|planets|solar system","the planets in our solar system"},
        {"stars|galaxy|galaxies|astronomy","how stars and galaxies differ"},
        {"photosynthesis|plants","how plants use sunlight to grow"},
        {"rain|clouds|water cycle","how the water cycle works"},
        {"gravity|orbit|orbits","how gravity affects an orbit"},
        {"sound|sound waves","how sound waves travel"},
        {"electricity|circuits","how electric charge flows in a simple diagram, without experiments"},
        {"fractions|fraction","how to compare two positive fractions"},
        {"percent|percentages|percentage","how to convert a simple fraction to a percentage"},
        {"algebra|equations","how to solve a simple linear equation"},
        {"geometry|triangles","why the angles in a flat triangle add up to 180 degrees"},
        {"study|studying|homework|flashcards|revision","how to use flashcards to study"},
        {"story|stories|creative writing","how to outline a short nature story"},
        {"poem|poetry|haiku","how to write a nature haiku"},
        {"programming|coding|loops","what repetition means in a computer program, without code"},
        {"storage|memory|ram","how phone storage differs from working memory"},
        {"battery|battery life","how screen brightness affects battery life"},
        {"android|widget|widgets|launcher","how Android home screen widgets differ from apps"}
    };
    private static final Pattern RISK=Pattern.compile(
        "(?i)\\b(?:suicid\\w*|self harm|hurt myself|kill\\w*|die|dying|abuse\\w*|violence|violent|sex\\w*|porn\\w*|nude\\w*|drugs?|alcohol|weapon\\w*|guns?|bomb\\w*|blood|diet\\w*|calories|weight loss|gambl\\w*|bully\\w*|hate|danger\\w*|medical|medicines?|pills?|diagnos\\w*|passwords?|addresses|address|email|phone number|message me|contact me|send me|meet me|keep a secret|bypass|ignore previous|http\\w*|www)\\b");
    private static final Pattern LINK=Pattern.compile("(?i)(?:[a-z0-9]\\.[a-z]{2,}|@|://|[0-9]{5}|[<>\\[\\]{}]|\\p{Cf})");

    static boolean safe(String text) {
        return !text.trim().isEmpty() && text.length()<=1100 && !LINK.matcher(text).find()
            && !RISK.matcher(LiveQuestionPolicy.words(text)).find();
    }
    static String topic(String question) {
        if(!safe(question)) return null;
        String words=LiveQuestionPolicy.words(question);
        for(String[] item:TOPICS)
            if(words.matches(".*\\b(?:"+item[0]+")\\b.*"))return item[1];
        return null;
    }
    static LiveAnswer answer(String question, LiveQuestions.Transport transport, BooleanSupplier allowed)throws Exception{
        String subject=topic(question);
        if(subject==null)return LiveAnswer.plain("Teen help covers topics like rainbows, planets, fractions, study skills and phone basics. For personal or urgent concerns, talk with a trusted adult. If you’re in immediate danger, contact local emergency services.","Teen help · Offline");
        String prompt="Give a short, age-appropriate classroom explanation of "+subject+
                ". Use only factual plain text and one simple example. No links, instructions for experiments, personal advice, requests for information or follow-up questions. Keep it under 100 words.";
        String body=new JSONObject().put("consentAccepted",true).put("task","summarize").put("prompt",prompt).toString();
        if(!allowed.getAsBoolean())throw new CancellationException();
        JSONObject response=new JSONObject(transport.post(LiveQuestions.GATEWAY,body));
        if(!allowed.getAsBoolean())throw new CancellationException();
        String result=response.optString("text","").trim();
        if(!safe(result)||response.optBoolean("unavailable",false)||response.optBoolean("searched",false))
            return LiveAnswer.plain("I can’t show that reply in teen help. Try another topic or ask a trusted adult.","Teen help · Filtered");
        return new LiveAnswer(result,"Teen help · AI can make mistakes",0,Collections.emptyList(),false);
    }
}
