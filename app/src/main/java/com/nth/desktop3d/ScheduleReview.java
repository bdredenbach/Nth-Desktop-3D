package com.nth.desktop3d;

import java.time.*;
import java.time.format.*;
import java.util.Locale;
import java.util.regex.*;

/** Reject unsupported schedule claims even when the gateway returned fluent prose. */
final class ScheduleReview {
    private static final Pattern DATE = Pattern.compile(
            "(?i)\\b(?:[0-9]{4}-[0-9]{2}-[0-9]{2}|[a-z]{3,9}\\s+[0-9]{1,2},?\\s+[0-9]{4}|[0-9]{1,2}\\s+[a-z]{3,9}\\s+[0-9]{4})\\b");
    private static final DateTimeFormatter[] FORMATS = {
        DateTimeFormatter.ISO_LOCAL_DATE, format("MMMM d uuuu"), format("MMM d uuuu"),
        format("d MMMM uuuu"), format("d MMM uuuu")
    };

    private static DateTimeFormatter format(String pattern){
        return new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(pattern)
                .toFormatter(Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT);
    }

    static String clarify(String question) {
        String q=" "+LiveQuestionPolicy.words(question)+" ";
        if(q.contains(" giants ") && !q.matches(".*\\b(nfl|mlb|san francisco|new york|sf|ny|baseball|football)\\b.*"))
            return "Which team do you mean? New York Giants (NFL) or San Francisco Giants (MLB)?";
        if(q.matches(".*\\b(jets|rangers|kings|panthers|cardinals)\\b.*")
                && !q.matches(".*\\b(nfl|mlb|nhl|nba|wnba|new york|winnipeg|texas|los angeles|sacramento|carolina|florida|st louis|arizona|baseball|football|hockey|basketball)\\b.*"))
            return "Which team do you mean? Please include the city and league.";
        return null;
    }

    static boolean supported(String question, LiveAnswer answer, Clock clock) {
        if(answer.searchFallback || !"Web sources".equals(answer.kind) || answer.sources.isEmpty())return false;
        String text=" "+LiveQuestionPolicy.words(answer.text)+" ";
        if(text.matches(".*\\b(cancelled|canceled|postponed|suspended|completed|final score)\\b.*"))return false;
        Matcher date=DATE.matcher(answer.text.replaceAll("(?i)\\b([a-z]{3})\\.(?=\\s+[0-9])","$1"));
        if(!date.find())return false;
        LocalDate day=null;
        String isoOrEnglish=date.group().replace(",","").replaceAll("\\s+"," ");
        for(DateTimeFormatter f:FORMATS){
            try{day=LocalDate.parse(isoOrEnglish,f);break;}catch(DateTimeParseException ignored){}
        }
        if(day==null || day.isBefore(LocalDate.now(clock)))return false;
        StringBuilder details=new StringBuilder();
        for(LiveAnswer.Source source:answer.sources)details.append(' ').append(source.title)
                .append(' ').append(source.url).append(' ').append(source.detail);
        // A shared city alone cannot identify the requested club. Keep the team
        // nickname (e.g. Bills in Buffalo Bills) when the question gives one.
        String team="";
        for(String token:LiveQuestionPolicy.words(question).split(" ")){
            if(token.length()<3 || token.matches("who|whom|what|when|where|how|the|are|and|does|their|will|next|game|games|play|plays|playing|match|opponent|upcoming|schedule|again|against|for|which|show|tell|time|please|nfl|nba|wnba|mlb|nhl"
                    +"|this|week|weekend|today|tonight|tomorrow|home|away|season|regular|preseason|postseason|playoffs|playoff|kickoff|date|start|starts|team|football|baseball|basketball|hockey|local|eastern|central|pacific|est|edt|with|channel"))continue;
            team=token;
        }
        String cited=" "+LiveQuestionPolicy.words(details.toString())+" ";
        return !team.isEmpty() && text.contains(" "+team+" ") && cited.contains(" "+team+" ");
    }
}
