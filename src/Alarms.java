package com.qatra.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.provider.AlarmClock;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

// إنشاء المنبهات داخل تطبيق الساعة (سامسونج) بدل منبه خاص بـ FLUX
final class Alarms {
    // منبه واحد؛ days = أرقام Calendar (1 = الأحد) أو null لمرة واحدة
    static boolean set(Activity a, int hour, int min, int day, String label) {
        try {
            Intent i = new Intent(AlarmClock.ACTION_SET_ALARM);
            i.putExtra(AlarmClock.EXTRA_HOUR, hour);
            i.putExtra(AlarmClock.EXTRA_MINUTES, min);
            i.putExtra(AlarmClock.EXTRA_MESSAGE, label);
            i.putExtra(AlarmClock.EXTRA_SKIP_UI, true);
            if (day >= 1 && day <= 7) {
                ArrayList<Integer> days = new ArrayList<Integer>();
                days.add(day);
                i.putExtra(AlarmClock.EXTRA_DAYS, days);
            }
            a.startActivity(i);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    // منبهات الجدول: قبل كل حصة (أو بداية الفترة الصباحية والمسائية) بالدقائق المختارة. يرجع عدد المنبهات التي ستُنشأ
    static int fromTimetable(final Activity act) {
        final int lead = Store.lead(act);
        int mode = Store.mode(act);
        if (mode == 2) return -1;
        JSONArray tt = Store.arr(act, "tt");
        final SharedPreferences sp = Store.sp(act);
        final Set<String> done = new HashSet<String>(sp.getStringSet("alarm_keys", new HashSet<String>()));
        final ArrayList<int[]> times = new ArrayList<int[]>();
        final ArrayList<String> labels = new ArrayList<String>();
        final ArrayList<String> keys = new ArrayList<String>();
        for (int d = 1; d <= 7; d++) {
            // بداية الحصص الصباحية (قبل 12:00) وبداية الحصص المسائية
            int firstAm = Integer.MAX_VALUE, firstPm = Integer.MAX_VALUE;
            for (int i = 0; i < tt.length(); i++) {
                JSONObject o = tt.optJSONObject(i);
                if (o == null || o.optInt("d") != d) continue;
                int st = Store.toMin(o.optString("s"));
                if (st < 0) continue;
                if (st < 720) firstAm = Math.min(firstAm, st);
                else firstPm = Math.min(firstPm, st);
            }
            for (int i = 0; i < tt.length(); i++) {
                JSONObject o = tt.optJSONObject(i);
                if (o == null || o.optInt("d") != d) continue;
                int s = Store.toMin(o.optString("s"));
                if (s < 0) continue;
                if (mode == 0 && s != firstAm && s != firstPm) continue;
                int total = s - lead;
                int day = d;
                if (total < 0) {
                    total += 1440;
                    day = d == 1 ? 7 : d - 1;
                }
                String subj = o.optString("t");
                String key = day + "|" + total + "|" + subj;
                if (done.contains(key)) continue;
                times.add(new int[]{total / 60, total % 60, day});
                labels.add("FLUX • " + subj + " بعد " + lead + " د");
                keys.add(key);
            }
        }
        if (times.isEmpty()) return 0;
        final Handler h = new Handler(Looper.getMainLooper());
        final int[] idx = {0};
        h.post(new Runnable() {
            @Override
            public void run() {
                if (idx[0] >= times.size()) {
                    sp.edit().putStringSet("alarm_keys", done).apply();
                    Toast.makeText(act, "تم إنشاء " + idx[0] + " منبه في تطبيق الساعة", Toast.LENGTH_LONG).show();
                    return;
                }
                int[] t = times.get(idx[0]);
                if (!set(act, t[0], t[1], t[2], labels.get(idx[0]))) {
                    sp.edit().putStringSet("alarm_keys", done).apply();
                    Toast.makeText(act, "توقّف الإنشاء بعد " + idx[0] + " منبه", Toast.LENGTH_LONG).show();
                    return;
                }
                done.add(keys.get(idx[0]));
                idx[0]++;
                h.postDelayed(this, 900);
            }
        });
        return times.size();
    }
}
