package com.nth.desktop3d;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.BooleanSupplier;

/** A scoped news request can be answered from dated feed entries without generated prose. */
enum NotaHeadlines {
    WORLD("World","world","world|global|international"),
    TECHNOLOGY("Technology","technology","tech|technology"),
    US("U.S. & Canada","world/us_and_canada","us|u s|usa|u s a|american|united states");

    final String topic, url, names;
    NotaHeadlines(String topic,String path,String names){
        this.topic=topic;this.names=names;url="https://feeds.bbci.co.uk/news/"+path+"/rss.xml";
    }

    static NotaHeadlines match(String request) {
        String q=LiveQuestionPolicy.words(request);
        for(NotaHeadlines feed:values()){
            String name="(?:"+feed.names+")";
            if(q.matches("(?:(?:give me|show me|what are) )?(?:the )?(?:today s |latest |top )*"+name+" (?:news|headlines)(?: today)?")
                    || q.matches("(?:(?:give me|show me|what are) )?(?:the )?(?:today s |latest |top )*(?:news|headlines) (?:for|in|about) "+name+"(?: news)?"))
                return feed;
        }
        return null;
    }

    LiveAnswer fetch(Clock clock,LiveQuestions.Transport transport,BooleanSupplier allowed)throws Exception{
        if(!allowed.getAsBoolean())throw new java.util.concurrent.CancellationException();
        String xml=transport.get(url);
        if(!allowed.getAsBoolean())throw new java.util.concurrent.CancellationException();
        List<FeedParser.Entry> entries=FeedParser.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),url,"BBC News",topic);
        LiveAnswer result=read(entries,clock,false);
        return result!=null?result:LiveAnswer.unavailable("I couldn’t find dated stories for today in the BBC "+topic+" feed.",clock.millis(),Collections.emptyList());
    }

    LiveAnswer read(List<FeedParser.Entry> entries,Clock clock,boolean cached){
        LocalDate today=LocalDate.now(clock);
        List<LiveAnswer.Source> links=new ArrayList<>();
        List<FeedParser.Entry> sorted=new ArrayList<>(entries);
        sorted.sort(Comparator.comparingLong((FeedParser.Entry e)->e.published).reversed());
        Set<String> titles=new HashSet<>();StringBuilder text=new StringBuilder();
        for(FeedParser.Entry e:sorted){
            if(!topic.equalsIgnoreCase(e.topic)||e.published<=0||e.published>clock.millis()||!LiveAnswer.safeLink(e.url))continue;
            ZonedDateTime date=Instant.ofEpochMilli(e.published).atZone(clock.getZone());
            if(!cached&&!date.toLocalDate().equals(today))continue;
            if(e.title.isEmpty()||!titles.add(LiveQuestionPolicy.words(e.title)))continue;
            String stamp=date.format(DateTimeFormatter.ofPattern("MMM d, uuuu",Locale.getDefault()));
            text.append("\n• ").append(e.title).append(" (").append(stamp).append(")");
            links.add(new LiveAnswer.Source(e.title,e.url,"",e.source+" · "+stamp));
            if(links.size()==3)break;
        }
        if(links.isEmpty())return null;
        String heading=cached?"Saved "+topic+" headlines from your device. These may be older:":"Today in BBC News · "+topic;
        return new LiveAnswer(heading+text,cached?"Saved feed":"Live headlines",cached?0:clock.millis(),links,false);
    }
}
