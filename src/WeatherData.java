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
                .putString("w_lon", String.valueOf(lon)).putLong("w_at", 0).apply();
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
        boolean fresh = now - sp.getLong("w_at", 0) < 30 * 60000L || now - tried < 60000L;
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
                    JSONObject o = new JSONObject(get("https://api.open-meteo.com/v1/forecast?current=temperature_2m,weather_code,is_day"
                            + "&latitude=" + sp.getString("w_lat", "0") + "&longitude=" + sp.getString("w_lon", "0")))
                            .getJSONObject("current");
                    sp.edit().putInt("w_temp", (int) Math.round(o.getDouble("temperature_2m")))
                            .putInt("w_code", o.getInt("weather_code"))
                            .putBoolean("w_day", o.optInt("is_day", 1) == 1)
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
