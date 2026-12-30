package com.qatra.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;

// مخزن بيانات الكائن: ملاحظات، جدول، تذكيرات، وإعدادات
final class Store {
    // رقم اليوم كما في Calendar: 1 = الأحد ... 7 = السبت
    static final String[] DAYS = {"", "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"};

    static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("qatra", Context.MODE_PRIVATE);
    }

    // «هدوء مؤقت»: 0 = يعمل ، Long.MAX_VALUE = متوقف حتى يُعاد يدوياً ، غير ذلك = وقت الانتهاء
    static final String PAUSE = "flux_paused_until";

    static boolean paused(Context c) {
        long until = sp(c).getLong(PAUSE, 0);
        if (until == 0) return false;
        if (System.currentTimeMillis() < until) return true;
        sp(c).edit().putLong(PAUSE, 0).apply();
        return false;
    }

    static JSONArray arr(Context c, String k) {
        try {
            return new JSONArray(sp(c).getString(k, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    static void save(Context c, String k, JSONArray a) {
        sp(c).edit().putString(k, a.toString()).apply();
        try {
            BallWidget.updateAll(c);
        } catch (Throwable t) { }
    }

    static int shape(Context c) {
        return sp(c).getInt("c_shape", 0);
    }

    static int lead(Context c) {
        return sp(c).getInt("c_lead", 30);
    }

    static int mode(Context c) {
        return sp(c).getInt("c_mode", 0);
    }

    static String key(Context c) {
        return sp(c).getString("c_key", "").trim();
    }

    static void addNote(Context c, String text) {
        JSONArray old = arr(c, "notes");
        JSONArray n = new JSONArray();
        n.put(text);
        for (int i = 0; i < old.length(); i++) n.put(old.opt(i));
        save(c, "notes", n);
    }

    static void removeAt(Context c, String k, int idx) {
        JSONArray old = arr(c, k);
        JSONArray n = new JSONArray();
        for (int i = 0; i < old.length(); i++) if (i != idx) n.put(old.opt(i));
        save(c, k, n);
    }

    static String firstNote(Context c) {
        JSONArray a = arr(c, "notes");
        if (a.length() == 0) return null;
        String s = a.optString(0, "").replace('\n', ' ').trim();
        return s.isEmpty() ? null : s;
    }

    static int toMin(String s) {
        try {
            String[] p = s.trim().split(":");
            int h = Integer.parseInt(p[0].trim());
            int m = Integer.parseInt(p[1].trim());
            if (h < 0 || h > 23 || m < 0 || m > 59) return -1;
            return h * 60 + m;
        } catch (Exception e) {
            return -1;
        }
    }

    static String hm(int total) {
        total = ((total % 1440) + 1440) % 1440;
        int h = total / 60, m = total % 60;
        return (h < 10 ? "0" : "") + h + ":" + (m < 10 ? "0" : "") + m;
    }

    // أقرب حصة قادمة: {المادة، "من – إلى"، اليوم، وقت البداية} أو null
    static String[] nextLesson(Context c) {
        if (!Profile.student(c)) return null;
        JSONArray a = arr(c, "tt");
        Calendar now = Calendar.getInstance();
        int today = now.get(Calendar.DAY_OF_WEEK);
        int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        JSONObject best = null;
        int bestDelta = Integer.MAX_VALUE;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            int d = o.optInt("d", 0);
            int s = toMin(o.optString("s", ""));
            if (d < 1 || d > 7 || s < 0) continue;
            int delta = ((d - today + 7) % 7) * 1440 + s - nowMin;
            if (delta < 0) delta += 7 * 1440;
            if (delta < bestDelta) {
                bestDelta = delta;
                best = o;
            }
        }
        if (best == null) return null;
        int d = best.optInt("d");
        String day = d == today && bestDelta < 1440 ? "اليوم"
                : (d == today % 7 + 1 && bestDelta < 2880 ? "غداً" : DAYS[d]);
        String s = best.optString("s");
        String e = best.optString("e", "");
        return new String[]{best.optString("t", ""), e.isEmpty() ? s : s + " – " + e, day, s};
    }

    // أقرب تذكير: {العنوان، الوقت} أو null
    static String[] nextReminder(Context c) {
        JSONArray a = arr(c, "rem");
        Calendar now = Calendar.getInstance();
        int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        JSONObject best = null;
        int bestDelta = Integer.MAX_VALUE;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            int t = o.optInt("h", 0) * 60 + o.optInt("m", 0);
            int delta = ((t - nowMin) % 1440 + 1440) % 1440;
            if (delta < bestDelta) {
                bestDelta = delta;
                best = o;
            }
        }
        if (best == null) return null;
        return new String[]{best.optString("t", ""), hm(best.optInt("h", 0) * 60 + best.optInt("m", 0))};
    }
}
