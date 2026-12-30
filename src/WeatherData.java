package com.qatra.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

// الطقس من open-meteo (مجاني وبلا مفتاح)
final class WeatherData {
    String place = "";
    int temp, code;
    boolean day = true;

    private static final Handler main = new Handler(Looper.getMainLooper());
    private static boolean busy;
    private static long tried;

    static WeatherData read(Context c) {
        SharedPreferences sp = Store.sp(c);
        WeatherData w = new WeatherData();
        w.place = sp.getString("w_place", "");
        w.temp = sp.getInt("w_temp", 0);
        w.code = sp.getInt("w_code", 0);
        w.day = sp.getBoolean("w_day", true);
        return w;
    }

    // تفاصيل الكبسولة: من آخر ملف محفوظ ، بلا إنترنت
    static final class Hour {
        long at;
        int temp, code, rain;
        boolean day;
    }

    int hum, wind, rain, max, min;
    long at;
    boolean more; // وصلت التفاصيل (الرياح والساعات ...)
    final java.util.ArrayList<Hour> next = new java.util.ArrayList<Hour>(); // أربع ساعات قادمة

    private static String parsed = "";
    private static JSONObject json;

    // null إن لم تُحدَّد المدينة أو لم يصل أي طقس بعد
    static WeatherData full(Context c) {
        SharedPreferences sp = Store.sp(c);
        WeatherData w = read(c);
        String raw = sp.getString("w_more", "");
        w.at = sp.getLong("w_at", 0);
        if (w.place.length() == 0) return null;
        // بعد التحديث مباشرة: نعرض الحرارة المحفوظة حتى تصل التفاصيل
        if (raw.length() == 0) return w.at > 0 ? w : null;
        try {
            if (!raw.equals(parsed)) {
                json = new JSONObject(raw);
                parsed = raw;
            }
            long now = System.currentTimeMillis() / 1000;
            JSONObject current = json.getJSONObject("current");
            w.hum = (int) Math.round(current.optDouble("relative_humidity_2m", 0));
            w.wind = (int) Math.round(current.optDouble("wind_speed_10m", 0));
            JSONObject daily = json.getJSONObject("daily");
            JSONArray days = daily.getJSONArray("time");
            for (int i = 0; i < days.length(); i++) {
                if (i > 0 && days.getLong(i) > now) break;
                w.max = (int) Math.round(daily.getJSONArray("temperature_2m_max").optDouble(i, 0));
                w.min = (int) Math.round(daily.getJSONArray("temperature_2m_min").optDouble(i, 0));
            }
            JSONObject hourly = json.getJSONObject("hourly");
            JSONArray times = hourly.getJSONArray("time");
            for (int i = 0; i < times.length() && w.next.size() < 4; i++) {
                long t = times.getLong(i);
                if (t <= now - 3600) continue;
                if (t <= now) { // الساعة الجارية: منها احتمال المطر
                    w.rain = hourly.getJSONArray("precipitation_probability").optInt(i, 0);
                    continue;
                }
                Hour h = new Hour();
                h.at = t * 1000;
                h.temp = (int) Math.round(hourly.getJSONArray("temperature_2m").optDouble(i, 0));
                h.code = hourly.getJSONArray("weather_code").optInt(i, 0);
                h.rain = hourly.getJSONArray("precipitation_probability").optInt(i, 0);
                h.day = hourly.getJSONArray("is_day").optInt(i, 1) == 1;
                w.next.add(h);
            }
            w.more = true;
            return w;
        } catch (Throwable t) {
            DropService.lastError = "الطقس: " + t;
            return null;
        }
    }

    String sky() {
        if (code == 0) return day ? "صحو" : "ليلة صافية";
        if (code <= 2) return "غيوم قليلة";
        if (code == 3) return "غائم";
        if (code <= 48) return "ضباب";
        if (code <= 67 || (code >= 80 && code <= 82)) return "ممطر";
        if (code <= 86) return "ثلوج";
        return "عاصف";
    }

    static void setPlace(Context c, String name, double lat, double lon) {
        Store.sp(c).edit().putString("w_place", name).putString("w_lat", String.valueOf(lat))
                .putString("w_lon", String.valueOf(lon)).putLong("w_at", 0).remove("w_more").apply();
    }

    static String get(String address) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(address).openConnection();
        h.setConnectTimeout(6000);
        h.setReadTimeout(6000);
        try {
            InputStream in = h.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally {
            h.disconnect();
        }
    }

    // {الاسم، خط العرض، خط الطول} أو null
    static Object[] find(String city) throws Exception {
        for (String lang : new String[]{"ar", "fr"}) {
            JSONObject o = new JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?count=1&language=" + lang
                    + "&name=" + URLEncoder.encode(city, "UTF-8")));
            JSONArray a = o.optJSONArray("results");
            if (a != null && a.length() > 0) {
                JSONObject r = a.getJSONObject(0);
                return new Object[]{r.optString("name", city), r.getDouble("latitude"), r.getDouble("longitude")};
            }
        }
        return null;
    }

    // يحدّث كل نصف ساعة، أو فوراً عند force
    static synchronized void fetch(Context context, boolean force, final Runnable done) {
        final Context c = context.getApplicationContext();
        final SharedPreferences sp = Store.sp(c);
        long now = System.currentTimeMillis();
        boolean fresh = now - sp.getLong("w_at", 0) < 30 * 60000L && sp.contains("w_more") || now - tried < 60000L;
        if (sp.getString("w_place", "").length() == 0 || (!force && (busy || fresh))) {
            if (done != null) done.run();
            return;
        }
        busy = true;
        tried = now;
        new Thread() {
            @Override
            public void run() {
                try {
                    String raw = get("https://api.open-meteo.com/v1/forecast?current=temperature_2m,weather_code,is_day,relative_humidity_2m,wind_speed_10m"
                            + "&hourly=temperature_2m,weather_code,precipitation_probability,is_day"
                            + "&daily=temperature_2m_max,temperature_2m_min&forecast_days=2&timezone=auto&timeformat=unixtime"
                            + "&latitude=" + sp.getString("w_lat", "0") + "&longitude=" + sp.getString("w_lon", "0"));
                    JSONObject o = new JSONObject(raw).getJSONObject("current");
                    sp.edit().putInt("w_temp", (int) Math.round(o.getDouble("temperature_2m")))
                            .putInt("w_code", o.getInt("weather_code"))
                            .putBoolean("w_day", o.optInt("is_day", 1) == 1)
                            .putString("w_more", raw)
                            .putLong("w_at", System.currentTimeMillis()).apply();
                } catch (Throwable t) {
                    DropService.lastError = "الطقس: " + t;
                }
                busy = false;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        Glass.update(c, Glass.WEATHER);
                        if (done != null) done.run();
                    }
                });
            }
        }.start();
    }
}
