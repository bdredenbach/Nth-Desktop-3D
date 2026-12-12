package com.nth.desktop3d;

import android.app.Instrumentation;
import android.content.SharedPreferences;
import android.location.Criteria;
import android.location.Location;
import android.location.LocationManager;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import org.json.*;
import java.io.IOException;
import java.io.InputStream;
import java.time.*;

/** Current weather uses its provider even when general web search is enabled. */
final class WeatherSmoke extends Trial093Support {
    private static final Clock CLOCK=Clock.fixed(Instant.parse("2026-11-18T02:30:00Z"),ZoneOffset.UTC);
    private static final String HERE="What is the weather where I'm at currently?";
    private final Provider provider=new Provider();
    private NotaChatView chat;
    WeatherSmoke(Instrumentation test, MainActivity activity, String output) { super(test,activity,output); }
    private static final class Provider implements LiveQuestions.Transport {
        volatile int cities,weather;
        volatile boolean offline;
        volatile JSONObject sent;
        Clock clock=CLOCK;
        public String get(String url){throw new AssertionError("Weather query leaked into the URL");}
        public String post(String url,String json) throws Exception {
            check(CurrentWeather.ENDPOINT.equals(url),"Weather reached a general chat/search provider");
            if(offline) throw new IOException("Offline fixture");
            JSONObject request=new JSONObject(json);
            sent=request;
            boolean city=request.has("city");
            if(city) cities++;
            weather++;
            return new JSONObject().put("zone","America/New_York")
                    .put("name",city?"Buffalo, New York, USA":"Your approximate location")
                    .put("temp",10).put("condition","Partly cloudy").put("source","WeatherAPI.com")
                    .put("time",clock.instant().minusSeconds(300).getEpochSecond()).toString();
        }
        public void cancel(){}
    }
    void run() throws Exception {
        check("".equals(CurrentWeather.cityInQuestion(HERE)),"Exact device question missed the weather route");
        check("Buffalo, NY".equals(CurrentWeather.cityInQuestion("What’s the weather in Buffalo, NY right now?")),"Explicit city lost");
        for(String input:new String[]{"Why does cold weather cause frost?","Forecast for tomorrow","What is the weather in Paris tomorrow?","Open the weather card","Write a poem about the weather"})
            check(CurrentWeather.cityInQuestion(input)==null,"Current conditions hijacked: "+input);
        SharedPreferences scratch=activity.getSharedPreferences("weather_test",0);scratch.edit().clear().commit();
        try { cache(scratch); } finally {scratch.edit().clear().commit();}
        provider.clock=Clock.systemUTC();
        main(()->{
            call(activity,"closePanel");
            store.preferences.edit().putBoolean("cloud_ai",false).putBoolean("card_weather_fahrenheit",true)
                    .putString("card_weather_city","Buffalo, NY").remove("weatherapi_nota_consent").apply();
            call(activity,"showSettings","nota");
            SettingsStudio studio=(SettingsStudio)field(activity,"settingsStudio");
            ((NotaSettingsClient)field(studio,"cloud")).close();
            set(studio,"cloud",new NotaSettingsClient(store.preferences,studio::pause,allowed->provider,Clock.systemUTC()));
            chat=(NotaChatView)field(studio,"chat"); chat.newChat();
        });
        send(HERE); check(!chat.busy() && provider.weather==0,"Cloud-off weather made a request");
        main(()->{model.set("cloud_ai",1);chat.syncCloud();});
        boolean permission=SetupAccess.location(activity);
        send(permission?"What's the weather in Buffalo, NY?":HERE);
        check(provider.weather==0 && button("Allow weather lookups")!=null,"New provider used before disclosure");
        click("Allow weather lookups");
        if(!permission) {
            check(button("Enter a city")!=null && button("Use approximate location")!=null && button("Use Buffalo, NY")!=null,"Missing weather choices");
            check(provider.weather==0,"Saved city was silently used as current location");
            click("Use Buffalo, NY");
        }
        await(()->!chat.busy(),"City weather timed out");
        check(last().text.contains("Buffalo, New York") && last().text.contains("50 °F") && last().text.contains("Partly cloudy")
                && last().sources.get(0).url.equals(CurrentWeather.SOURCE),"Wrong city, unit, condition or source");
        check(provider.sent.length()==1 && provider.sent.optString("city").equals("Buffalo, New York") && chat.context().length()==0,"Wrong city or weather leaked into model history");
        String saved=activity.getSharedPreferences("nota_conversations",0).getString("document","");
        check(!saved.contains("Partly cloudy") && saved.contains(CurrentWeather.EXPIRED),"Weather reading entered archived chat");
        capture("0100-nota-city-weather");
        int geocodes=provider.cities;
        LocationManager manager=activity.getSystemService(LocationManager.class);
        shell("appops set com.nth.desktop3d android:mock_location allow");
        try {
            manager.addTestProvider("network",false,false,false,false,true,true,true,Criteria.POWER_LOW,Criteria.ACCURACY_COARSE);
            manager.setTestProviderEnabled("network",true);
            Location fix=new Location("network"); fix.setLatitude(37.76);fix.setLongitude(-122.42);fix.setAccuracy(1500);
            fix.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());fix.setTime(System.currentTimeMillis());
            manager.setTestProviderLocation("network",fix);
            send(HERE);
            if(!SetupAccess.location(activity)) {click("Use approximate location"); systemClick("While using the app");}
            await(()->!chat.busy(),"Weather did not resume after location access");
            check(last().text.contains("Your approximate location") && last().sources.size()==1 && provider.cities==geocodes
                    && provider.sent.length()==2 && provider.sent.has("lat") && provider.sent.has("lon")
                    && chat.context().length()==0,"Current location reused a city or entered model context");
            capture("0100-nota-nearby-weather");
        } finally {
            try { manager.removeTestProvider("network"); } finally { shell("appops set com.nth.desktop3d android:mock_location default"); }
        }
    }
    private void cache(SharedPreferences prefs) {
        Provider api=new Provider(); CurrentWeather.Place city=CurrentWeather.Place.city("Buffalo, NY");
        prefs.edit().putBoolean("card_weather_fahrenheit",false).apply();
        LiveAnswer first=CurrentWeather.lookup(prefs,city,false,CLOCK,api,()->true);
        check(first.text.contains("10 °C")&&first.text.contains("As of")&&first.checkedAt==CLOCK.millis(),"Celsius or conditions time missing");
        LiveAnswer warm=CurrentWeather.lookup(prefs,city,false,CLOCK,api,()->true);
        check(warm.text.equals(first.text) && api.weather==1 && !prefs.contains("weather_reports_v2"),
                "Weather did not reuse a recent in-memory reading");
        api.offline=true;
        Clock later=Clock.offset(CLOCK,Duration.ofMinutes(50));
        LiveAnswer saved=CurrentWeather.lookup(prefs,city,false,later,api,()->true);
        check(saved.kind.equals("Saved weather") && saved.text.contains("Fetched") && saved.checkedAt==first.checkedAt,"Offline report presented as live");
        check(CurrentWeather.lookup(prefs,CurrentWeather.Place.city("Paris"),false,later,api,()->true).sources.isEmpty(),"Wrong place reused a cached report");
        check(CurrentWeather.lookup(prefs,city,false,Clock.offset(CLOCK,Duration.ofHours(1)),api,()->true).sources.isEmpty(),"Expired weather presented as current");
    }
    private LiveAnswer last(){
        NotaConversation.Chat current=((NotaConversation)field(chat,"conversations")).current();
        return current.turns.get(current.turns.size()-1).answer;
    }
    private void send(String text){main(()->{chat.question.setText(text);chat.send.performClick();});}
    private void shell(String cmd)throws Exception{
        try(ParcelFileDescriptor fd=test.getUiAutomation().executeShellCommand(cmd);InputStream in=new ParcelFileDescriptor.AutoCloseInputStream(fd)){
            byte[] data=new byte[512];while(in.read(data)!=-1){}
        }
    }
}
