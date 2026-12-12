package com.nth.desktop3d;

import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import org.json.*;
import java.io.IOException;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;
import java.util.regex.*;

/** Shared current conditions for Nota and the weather card. Temperatures are stored in Celsius. */
final class CurrentWeather {
    static final String SOURCE = "https://www.weatherapi.com/";
    static final String HOST = "nth-desktop-3d-weather.bdredenbach.workers.dev";
    static final String ENDPOINT = "https://" + HOST + "/v1/weather";
    static final String DISCLOSURE = "Nth Desktop sends your chosen city or approximate coordinates through its Cloudflare service to WeatherAPI.com for current conditions.";
    static final String EXPIRED = "Weather readings are temporary. Ask again for current conditions.";
    private static final String NOTICE = "WeatherAPI.com · For general information. Conditions are estimates and may differ at your location or time. For safety, aviation, boating or emergencies, always check official weather services and local authorities.";
    private static final long MINUTE = 60_000, FRESH = 30 * MINUTE, MAX_AGE = 60 * MINUTE;
    // Shared by the card and Nota. Never persist readings in preferences or desktop exports.
    private static final Map<SharedPreferences, Map<String, JSONObject>> CACHE = new WeakHashMap<>();
    private static final Pattern QUESTION = Pattern.compile(
            "(?iu)^(?:(?:what(?: is|'s)|how(?: is|'s)|tell me|show me|check|give me)(?: the| my| today's)? )?"
            + "(?:(?:current |local )?(?:weather|temperature|current conditions)(?: like)?"
            + "|how (?:hot|cold|warm) is it|is it (?:raining|snowing)|what(?: is|'s) it like outside)"
            + "(?: (.*))?$");
    private static final Pattern HERE = Pattern.compile("(?iu)^(?:(?:right now|now|currently|today|outside|out|here|near me|around me|in my area|"
            + "at my (?:current )?location|in my (?:current )?location|where (?:i am|i'm)(?: at)?)(?: |$))+$");
    static String cityInQuestion(String input) {
        String q = input.trim().replace('’', '\'').replaceAll("[?!.]+$", "").replaceAll("\\s+", " ").trim();
        Matcher m = QUESTION.matcher(q);
        if (!m.matches()) return null;
        String tail = m.group(1);
        if (tail == null || HERE.matcher(tail).matches()) return "";
        String city = tail.replaceFirst("(?iu)^(?:(?:right now|today|currently|outside) )?(?:in|for|at|near) ", "");
        if (city.equals(tail)) return null;
        city = city.replaceFirst("(?iu) (?:right now|now|today|currently)$", "").trim();
        if (city.matches("(?iu).*(?:\\b(?:tomorrow|tonight|yesterday|week|weekend|monday|tuesday|wednesday|thursday|friday|saturday|sunday|versus|compared|and)\\b).*")
                || !city.matches("[\\p{L}\\p{M}\\p{N} .,'’–-]{1,100}")) return null;
        return city;
    }
    static final class Place {
        final String city, key;
        final double lat, lon;
        private Place(String city, String key, double lat, double lon) {
            this.city = city; this.key = key; this.lat = lat; this.lon = lon;
        }
        static Place city(String value) {
            String name = value.trim();
            return new Place(name, "city:" + name.toLowerCase(Locale.ROOT), Double.NaN, Double.NaN);
        }
        static Place nearby(double lat, double lon) {
            if (!Double.isFinite(lat) || !Double.isFinite(lon) || Math.abs(lat)>90 || Math.abs(lon)>180) throw new IllegalArgumentException("Invalid location");
            double y = Math.rint(lat*100)/100, x = Math.rint(lon*100)/100;
            return new Place("", "area:" + y + "," + x, y, x);
        }
        boolean nearby() { return city.isEmpty() && Double.isFinite(lat); }
    }
    private static synchronized JSONObject report(SharedPreferences prefs, String key) {
        Map<String, JSONObject> reports = CACHE.get(prefs);
        return reports == null ? null : reports.get(key);
    }
    private static synchronized void remember(SharedPreferences prefs, String key, JSONObject current) {
        Map<String, JSONObject> reports = CACHE.computeIfAbsent(prefs, p -> new LinkedHashMap<>());
        JSONObject prior = reports.get(key);
        if (prior != null && prior.optLong("time") > current.optLong("time")) return;
        reports.remove(key);
        reports.put(key, current);
        if (reports.size() > 8) reports.remove(reports.keySet().iterator().next());
        long saved = current.optLong("saved");
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            synchronized (CurrentWeather.class) {
                JSONObject latest = reports.get(key);
                if (latest != null && latest.optLong("saved") == saved) reports.remove(key);
            }
        }, MAX_AGE);
    }

    private static boolean recent(JSONObject data, long now, long window) {
        if (data == null) return false;
        long age = now - data.optLong("saved");
        return age >= 0 && age < window && now - data.optLong("time") < MAX_AGE;
    }

    private static String qualify(String city) {
        String[] parts = city.split("\\s*,\\s*", -1);
        if (parts.length > 1) {
            String state = US_STATES.get(parts[1].toLowerCase(Locale.ROOT));
            if (state != null) parts[1] = state;
            int last = parts.length - 1;
            if (parts[last].length() == 2 && !parts[last].equalsIgnoreCase("UK")) {
                String country = new Locale("", parts[last].toUpperCase(Locale.ROOT)).getDisplayCountry(Locale.ENGLISH);
                if (!country.isEmpty()) parts[last] = country;
            }
        }
        return String.join(", ", parts);
    }

    static LiveAnswer lookup(SharedPreferences prefs, Place place, boolean refresh, Clock clock,
                             LiveQuestions.Transport http, BooleanSupplier allowed) {
        check(allowed);
        JSONObject cached = report(prefs, place.key);
        if (!refresh && recent(cached, clock.millis(), FRESH)) return format(prefs, cached, false);
        try {
            JSONObject payload = new JSONObject();
            if (place.nearby()) payload.put("lat", place.lat).put("lon", place.lon);
            else payload.put("city", qualify(place.city));
            JSONObject data = new JSONObject(http.post(ENDPOINT, payload.toString()));
            check(allowed);
            if ("unknown_city".equals(data.optString("error"))) {
                return LiveAnswer.plain("I couldn’t find “" + place.city + "”. Try adding the state, region or country.", "City not found");
            }
            long time = Math.multiplyExact(data.getLong("time"), 1000L);
            long fetched = clock.millis();
            if (time > fetched + 5 * MINUTE || time <= fetched - MAX_AGE
                    || !Double.isFinite(data.getDouble("temp")) || data.getString("condition").trim().isEmpty()
                    || data.getString("name").trim().isEmpty() || !"WeatherAPI.com".equals(data.getString("source")))
                throw new IOException("Invalid current conditions");
            ZoneId.of(data.getString("zone"));
            data.put("time", time).put("saved", fetched);
            check(allowed);
            remember(prefs, place.key, data);
            return format(prefs, data, false);
        } catch (CancellationException canceled) { throw canceled; }
        catch (Exception unavailable) {
            check(allowed);
            JSONObject latest = report(prefs, place.key);
            if (recent(latest, clock.millis(), MAX_AGE)) return format(prefs, latest, true);
            return LiveAnswer.plain("I couldn’t get current conditions from WeatherAPI.com. Try again later.", "Weather unavailable");
        }
    }

    static boolean reading(LiveAnswer answer) {
        return !answer.sources.isEmpty() && SOURCE.equals(answer.sources.get(0).url);
    }
    static long remainingMillis(LiveAnswer answer) {
        return Math.max(0, Math.min(MAX_AGE, answer.checkedAt + MAX_AGE - System.currentTimeMillis()));
    }

    private static LiveAnswer.Source source() {
        return new LiveAnswer.Source("WeatherAPI.com", SOURCE, "", "Current conditions");
    }
    private static void check(BooleanSupplier allowed) { if (!allowed.getAsBoolean()) throw new CancellationException(); }
    private static final Map<String,String> US_STATES=new HashMap<>();
    static {
        String[] states=("Alabama|Alaska|Arizona|Arkansas|California|Colorado|Connecticut|Delaware|District of Columbia|Florida|Georgia|Hawaii|Idaho|Illinois|Indiana|Iowa|Kansas|Kentucky|Louisiana|Maine|Maryland|Massachusetts|Michigan|Minnesota|Mississippi|Missouri|Montana|Nebraska|Nevada|New Hampshire|New Jersey|New Mexico|New York|North Carolina|North Dakota|Ohio|Oklahoma|Oregon|Pennsylvania|Rhode Island|South Carolina|South Dakota|Tennessee|Texas|Utah|Vermont|Virginia|Washington|West Virginia|Wisconsin|Wyoming|Puerto Rico").split("\\|");
        String[] codes="al ak az ar ca co ct de dc fl ga hi id il in ia ks ky la me md ma mi mn ms mo mt ne nv nh nj nm ny nc nd oh ok or pa ri sc sd tn tx ut vt va wa wv wi wy pr".split(" ");
        for(int i=0;i<states.length;i++) US_STATES.put(codes[i],states[i]);
    }
    private static LiveAnswer format(SharedPreferences prefs,JSONObject r,boolean offline) {
        String display=temperature(prefs,r.optDouble("temp"));
        ZoneId zone;
        try { zone=ZoneId.of(r.optString("zone")); } catch (DateTimeException invalid) { zone=ZoneId.systemDefault(); }
        DateTimeFormatter stamp=DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withZone(zone);
        long reading=r.optLong("time"), saved=r.optLong("saved");
        String text=r.optString("name")+"\n"+display+" · "+r.optString("condition")+"\nAs of "+stamp.format(Instant.ofEpochMilli(reading))+" ("+zone.getId()+")";
        if (offline) text="WeatherAPI.com is unavailable. Last saved report\n"+text+"\nFetched "+stamp.format(Instant.ofEpochMilli(saved))+".";
        return new LiveAnswer(text+"\n\n"+NOTICE,offline?"Saved weather":"Current weather",saved,
                Collections.singletonList(source()),false);
    }
    private static String temperature(SharedPreferences prefs,double temp) {
        boolean fahrenheit=prefs.getBoolean("card_weather_fahrenheit","US".equals(Locale.getDefault().getCountry()));
        return Math.round(fahrenheit?temp*9/5+32:temp)+(fahrenheit?" °F":" °C");
    }
}
