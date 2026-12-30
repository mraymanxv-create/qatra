package com.qatra.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.os.SystemClock;
import android.widget.RemoteViews;
import android.service.notification.StatusBarNotification;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.HashSet;
import java.util.Set;

// بطاقة FLUX داخل شريط Now Bar: قبل الحصة ، أثناءها ، وملخص الصباح
final class NowBar {
    private static final int ID = 7301;
    private static final int WINDOW = 60; // تظهر قبل الموعد بساعة
    private static final int AFTER = 5;   // الموعد بلا نهاية يبقى 5 دقائق
    private static final int SNOOZE = 10;
    private static final long MINUTE = 60000L;

    // ما ستعرضه البطاقة الآن
    static final class Card {
        String key, title, text;
        long target, end; // target: نهاية العدّ ، end: متى تختفي
        int progress, max; // max = 0 يعني بلا شريط
        boolean alert, snooze, reminder;
        boolean live; // بطاقة اللحظة: تبدأ بها كبسولة القفل
        String head, line; // صيغة قصيرة للنمط المخصّص (null = العنوان والنص كما هما)
        String mini; // سطر كبسولة القفل المصغّرة

        String mini() {
            return mini != null ? mini : head();
        }

        String head() {
            return head != null ? head : brief(title);
        }

        String line() {
            return line != null ? line : text;
        }
    }

    // «اللغة الإنجليزية» ← «الإنجليزية» حتى لا يُقص في الكبسولة الصغيرة
    private static String brief(String name) {
        return name.startsWith("اللغة ") ? name.substring(6) : name;
    }

    private static final BroadcastReceiver TICK = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            update(c);
        }
    };

    static void start(Context c) {
        try {
            IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
            f.addAction(Intent.ACTION_SCREEN_ON);
            f.addAction(Intent.ACTION_SCREEN_OFF);
            f.addAction(Intent.ACTION_TIME_CHANGED);
            c.registerReceiver(TICK, f);
        } catch (Throwable ignored) { }
        update(c);
    }

    static void stop(Context c) {
        try {
            c.unregisterReceiver(TICK);
        } catch (Throwable ignored) { }
    }

    // كبسولة القفل تحتاج خدمة FLUX ؛ بدونها تبقى بطاقة Now Bar كما هي
    static boolean glass(Context c) {
        return DropService.instance != null && "glass".equals(Store.sp(c).getString("now_style", "glass"));
    }

    private static Card demo;

    // صفحتا كبسولة القفل: {الحصة، التذكير} ، وأيهما null لا يظهر. التنبيه المؤجل يبقى إشعاراً
    static Card[] faces(Context c) {
        long now = System.currentTimeMillis();
        if (demo != null && now < Store.sp(c).getLong("now_demo", 0)) return new Card[]{demo, null};
        Card k = pick(c, now);
        if (k != null) k.live = true;
        Card lesson = k != null && !k.reminder && !k.alert ? k : lessonCard(c);
        Card reminder = k != null && k.alert ? null : k != null && k.reminder ? k : reminderCard(c);
        return new Card[]{lesson, reminder};
    }

    private static Card lessonCard(Context c) {
        String[] lesson = Store.nextLesson(c);
        if (lesson == null || !("اليوم".equals(lesson[2]) || "غداً".equals(lesson[2]))) return null;
        Card k = new Card();
        k.title = lesson[0];
        k.text = lesson[2] + " · " + lesson[1];
        k.mini = brief(lesson[0]) + " · " + lesson[2] + " " + lesson[3];
        return k;
    }

    private static Card reminderCard(Context c) {
        String[] reminder = Store.nextReminder(c);
        if (reminder == null) return null;
        Card k = new Card();
        k.title = reminder[0];
        k.text = "تذكير · " + reminder[1];
        k.mini = reminder[0] + " · " + reminder[1];
        k.reminder = true;
        return k;
    }

    private static void refresh() {
        if (DropService.instance != null) DropService.instance.glassCheck();
    }

    static void update(Context c) {
        try {
            SharedPreferences sp = Store.sp(c);
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            long now = System.currentTimeMillis();
            if (now < sp.getLong("now_demo", 0)) { // تجربة جارية
                refresh();
                return;
            }
            Card card = sp.getBoolean("fx_now", true) ? pick(c, now) : null;
            refresh();
            if (card == null) {
                nm.cancel(ID);
                return;
            }
            // في نمط الزجاج تحل الكبسولة محل البطاقة ؛ ويبقى التنبيه المؤجل إشعاراً بصوته
            if (glass(c) && !card.alert) {
                nm.cancel(ID);
                sp.edit().remove("now_key").apply();
                return;
            }
            // إن أزاح المستخدم البطاقة بيده فلا نعيدها لنفس الموعد
            String mark = card.alert ? card.key + "|a" : card.key;
            if (mark.equals(sp.getString("now_key", "")) && !showing(nm)) return;
            post(c, nm, card);
            sp.edit().putString("now_key", mark).apply();
        } catch (Throwable t) {
            DropService.lastError = "Now Bar: " + t;
        }
    }

    private static boolean hidden(SharedPreferences sp, String key, long now) {
        if (sp.getStringSet("now_done", new HashSet<String>()).contains(key)) return true;
        return key.equals(sp.getString("now_snooze_key", "")) && now < sp.getLong("now_snooze_until", 0);
    }

    private static Card pick(Context c, long now) {
        SharedPreferences sp = Store.sp(c);

        // تذكير أجّلته: يعود بتنبيه
        long until = sp.getLong("now_snooze_until", 0);
        String snoozed = sp.getString("now_snooze_key", "");
        if (now >= until && now < until + AFTER * MINUTE && !hidden(sp, snoozed, now)) {
            Card k = new Card();
            k.key = snoozed;
            k.title = sp.getString("now_snooze_title", "");
            k.text = "تذكيرك المؤجل";
            k.line = "تذكير مؤجل";
            k.end = until + AFTER * MINUTE;
            k.alert = true;
            k.snooze = true;
            k.reminder = true;
            return k;
        }

        Calendar cal = Calendar.getInstance();
        int today = cal.get(Calendar.DAY_OF_WEEK);
        int date = cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR);
        int minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        long zero = now - cal.get(Calendar.SECOND) * 1000L - cal.get(Calendar.MILLISECOND) - minute * MINUTE;

        // مواعيد اليوم: {البداية، النهاية أو -1} مع اسمها
        java.util.ArrayList<int[]> times = new java.util.ArrayList<int[]>();
        java.util.ArrayList<String> names = new java.util.ArrayList<String>();
        int count = 0, first = -1;
        String firstName = "";
        JSONArray lessons = Profile.student(c) ? Store.arr(c, "tt") : new JSONArray();
        for (int i = 0; i < lessons.length(); i++) {
            JSONObject o = lessons.optJSONObject(i);
            if (o == null || o.optInt("d") != today) continue;
            int s = Store.toMin(o.optString("s"));
            if (s < 0) continue;
            times.add(new int[]{s, Store.toMin(o.optString("e"))});
            names.add(o.optString("t"));
            count++;
            if (first < 0 || s < first) {
                first = s;
                firstName = o.optString("t");
            }
        }
        JSONArray reminders = Store.arr(c, "rem");
        for (int i = 0; i < reminders.length(); i++) {
            JSONObject o = reminders.optJSONObject(i);
            if (o == null) continue;
            times.add(new int[]{o.optInt("h") * 60 + o.optInt("m"), -1});
            names.add(o.optString("t"));
        }

        int soon = -1, running = -1;
        for (int i = 0; i < times.size(); i++) {
            int s = times.get(i)[0], e = times.get(i)[1];
            if (hidden(sp, date + "|" + s + "|" + names.get(i), now)) continue;
            if (s > minute && s - minute <= WINDOW && (soon < 0 || s < times.get(soon)[0])) soon = i;
            int end = e > s ? e : s + AFTER;
            if (minute >= s && minute < end && (running < 0 || s > times.get(running)[0])) running = i;
        }

        // القادم خلال 10 دقائق أهم من الحصة الجارية
        if (soon >= 0 && (running < 0 || times.get(soon)[0] - minute <= 10)) {
            int s = times.get(soon)[0], e = times.get(soon)[1];
            Card k = new Card();
            k.key = date + "|" + s + "|" + names.get(soon);
            k.reminder = soon >= count;
            k.title = names.get(soon);
            k.text = "تبدأ بعد " + (s - minute) + " د · " + Store.hm(s);
            k.line = "بعد " + (s - minute) + " د · " + Store.hm(s);
            k.mini = k.head() + " · بعد " + (s - minute) + " د";
            k.target = zero + s * MINUTE;
            k.end = zero + (e > s ? e : s + AFTER) * MINUTE;
            k.max = WINDOW;
            k.progress = WINDOW - (s - minute);
            k.snooze = true;
            return k;
        }
        if (running >= 0) {
            int s = times.get(running)[0], e = times.get(running)[1];
            Card k = new Card();
            k.key = date + "|" + s + "|" + names.get(running);
            k.reminder = running >= count;
            k.title = names.get(running);
            k.end = zero + (e > s ? e : s + AFTER) * MINUTE;
            if (e > s) {
                int next = -1;
                for (int i = 0; i < times.size(); i++) {
                    int n = times.get(i)[0];
                    if (times.get(i)[1] >= 0 && n >= e && (next < 0 || n < times.get(next)[0])) next = i;
                }
                k.text = "تنتهي بعد " + (e - minute) + " د"
                        + (next < 0 ? "" : " · ثم " + names.get(next) + " " + Store.hm(times.get(next)[0]));
                k.line = "تنتهي بعد " + (e - minute) + " د";
                k.mini = k.head() + " · باقٍ " + (e - minute) + " د";
                k.target = k.end;
                k.max = e - s;
                k.progress = minute - s;
            } else {
                k.text = "حان الآن · " + Store.hm(s);
                k.snooze = true;
            }
            return k;
        }

        // ملخص الصباح: من 5:00 حتى ساعة قبل أول حصة
        if (count > 0 && minute >= 300 && minute < 720 && minute < first - WINDOW
                && !hidden(sp, date + "|summary", now)) {
            return summary(date + "|summary", count, first, firstName, zero + (first - WINDOW) * MINUTE);
        }
        return null;
    }

    private static Card summary(String key, int count, int first, String name, long end) {
        Card k = new Card();
        k.key = key;
        k.title = "لديك اليوم " + (count == 1 ? "حصة واحدة" : count == 2 ? "حصتان"
                : count <= 10 ? count + " حصص" : count + " حصة");
        k.text = "أولها " + Store.hm(first) + " · " + name;
        k.head = (count == 1 ? "حصة واحدة" : count == 2 ? "حصتان"
                : count <= 10 ? count + " حصص" : count + " حصة") + " اليوم";
        k.line = Store.hm(first) + " · " + brief(name);
        k.end = end;
        return k;
    }

    // kind: 0 قبل الحصة ، 1 أثناءها ، 2 ملخص الصباح. تختفي التجربة بعد دقيقتين
    static void test(Context c, int kind) {
        try {
            long now = System.currentTimeMillis();
            Store.sp(c).edit().putLong("now_demo", now + 2 * MINUTE).remove("now_key")
                    .remove("now_snooze_until").apply();
            String[] next = Store.nextLesson(c);
            String name = next != null ? next[0] : (Profile.student(c) ? "حصة تجريبية" : "موعد تجريبي");
            Card k;
            if (kind == 2) {
                k = summary("demo" + now, 3, 480, name, now + 2 * MINUTE);
            } else {
                k = new Card();
                k.key = "demo" + now;
                k.title = name;
                k.end = now + 2 * MINUTE;
                k.max = WINDOW;
                if (kind == 0) {
                    k.text = "تبدأ بعد 25 د (تجربة)";
                    k.line = "بعد 25 د (تجربة)";
                    k.target = now + 25 * MINUTE;
                    k.progress = 35;
                    k.snooze = true;
                } else {
                    k.text = "تنتهي بعد 40 د (تجربة)";
                    k.line = "بعد 40 د (تجربة)";
                    k.target = now + 40 * MINUTE;
                    k.progress = 20;
                }
            }
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            nm.cancel(ID);
            demo = k;
            if (glass(c)) refresh();
            else post(c, nm, k);
        } catch (Throwable t) {
            DropService.lastError = "Now Bar: " + t;
        }
    }

    // زر «تم»
    static void done(Context c, String key) {
        SharedPreferences sp = Store.sp(c);
        if (String.valueOf(key).startsWith("demo")) { // زر داخل التجربة لا يُحفظ
            sp.edit().remove("now_demo").apply();
            demo = null;
            c.getSystemService(NotificationManager.class).cancel(ID);
            update(c);
            return;
        }
        Set<String> all = new HashSet<String>();
        String today = String.valueOf(key).split("\\|")[0];
        for (String s : sp.getStringSet("now_done", new HashSet<String>())) {
            if (s.startsWith(today + "|")) all.add(s); // نمسح أيام الأمس
        }
        all.add(String.valueOf(key));
        sp.edit().putStringSet("now_done", all).remove("now_demo").remove("now_key").apply();
        c.getSystemService(NotificationManager.class).cancel(ID);
        update(c);
    }

    // زر «ذكّرني بعد 10 دقائق»
    static void snooze(Context c, String key, String title) {
        long until = System.currentTimeMillis() + SNOOZE * MINUTE;
        Store.sp(c).edit().putString("now_snooze_key", key).putString("now_snooze_title", title)
                .putLong("now_snooze_until", until).remove("now_demo").remove("now_key").apply();
        c.getSystemService(NotificationManager.class).cancel(ID);
        c.getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, until, action(c, "wake", "", ""));
        update(c);
    }

    private static PendingIntent action(Context c, String name, String key, String title) {
        Intent i = new Intent(c, NowAction.class).setAction(name).putExtra("key", key).putExtra("title", title);
        return PendingIntent.getBroadcast(c, ID, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static boolean showing(NotificationManager nm) {
        for (StatusBarNotification n : nm.getActiveNotifications()) {
            if (n.getId() == ID) return true;
        }
        return false;
    }

    private static void post(Context c, NotificationManager nm, Card k) {
        boolean dark = !glass(c) && Profile.samsung() && Store.sp(c).getBoolean("fx_now_dark", true);
        if (dark) {
            try {
                post(c, nm, k, true);
                return;
            } catch (Throwable t) {
                // رفض الهاتف المفاتيح الإضافية: نعود للإشعار القياسي
                DropService.lastError = "Now Bar المخصّص: " + t;
            }
        }
        post(c, nm, k, false);
    }

    // مفاتيح سامسونج غير الموثقة: قد يتجاهلها الهاتف أو يطبق بعضها
    private static Bundle samsung(Context c, Card k, long now) {
        android.content.res.Resources res = c.getResources();
        String pkg = c.getPackageName();
        RemoteViews v = new RemoteViews(pkg, res.getIdentifier("now_bar", "layout", pkg));
        v.setTextViewText(res.getIdentifier("now_title", "id", pkg), k.head());
        int clock = res.getIdentifier("now_clock", "id", pkg);
        if (k.target > now) {
            v.setChronometer(clock, SystemClock.elapsedRealtime() + (k.target - now), null, true);
            v.setChronometerCountDown(clock, true);
        } else {
            v.setViewVisibility(clock, android.view.View.GONE);
        }
        Bundle b = new Bundle();
        String head = "android.ongoingActivityNoti.";
        b.putInt(head + "style", 1);
        b.putParcelable(head + "chronometerRemoteView", v);
        b.putInt(head + "chronometerRemoteViewPosition", 1);
        b.putString(head + "chronometerRemoteViewTag", "flux_now_rv");
        b.putInt(head + "nowbarChronometerPosition", 1);
        // السطر الثاني عند سامسونج وحدها: الواجهة المخصّصة لا تعرضه فلا يتكرر
        b.putString(head + "nowbarPrimaryInfo", k.head());
        b.putString(head + "nowbarSecondaryInfo", k.line());
        b.putInt(head + "chipBgColor", 0xFF0B1224);
        return b;
    }

    private static void post(Context c, NotificationManager nm, Card k, boolean dark) {
        String channel = k.alert ? "flux_now_alert" : "flux_now";
        nm.createNotificationChannel(k.alert
                ? new NotificationChannel(channel, "التذكير المؤجل", NotificationManager.IMPORTANCE_DEFAULT)
                : new NotificationChannel(channel, "المواعيد (Now Bar)", NotificationManager.IMPORTANCE_LOW));
        long now = System.currentTimeMillis();
        boolean counting = k.target > now;
        boolean close = counting && k.target - now <= 5 * MINUTE;
        PendingIntent open = PendingIntent.getActivity(c, ID, new Intent(c, Profile.student(c) ? TimetableActivity.class : RemindersActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Bundle live = new Bundle();
        if (!glass(c)) live.putBoolean("android.requestPromotedOngoing", true);
        Notification.Builder b = new Notification.Builder(c, channel)
                .setSmallIcon(Icon.createWithBitmap(dark ? thinRing() : ring()))
                .setContentTitle(dark ? k.head() : k.title)
                .setContentText(dark ? k.line() : k.text)
                .setContentIntent(open)
                .setColor(0xFF0B1224)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setWhen(counting ? k.target : now)
                .setShowWhen(counting)
                .setUsesChronometer(counting)
                .setChronometerCountDown(true)
                .setTimeoutAfter(Math.max(MINUTE, k.end - now))
                .addExtras(live);
        if (!dark) b.setLargeIcon(pearl(close)); // النمط المخصّص بلا دائرة كبيرة تزاحم النص
        // تجربة: Android لا يرقّي الإشعار الملوّن إلى Live Update ، لذلك هي مطفأة افتراضياً
        if (Profile.samsung() && Store.sp(c).getBoolean("fx_now_color", false)) b.setColorized(true);
        if (k.max > 0) b.setProgress(k.max, Math.max(0, Math.min(k.max, k.progress)), false);
        b.addAction(new Notification.Action.Builder((Icon) null, "تم", action(c, "done", k.key, k.title)).build());
        if (k.snooze) {
            b.addAction(new Notification.Action.Builder((Icon) null, "ذكّرني بعد " + SNOOZE + " د",
                    action(c, "snooze", k.key, k.title)).build());
        }
        if (dark) b.addExtras(samsung(c, k, now));
        nm.notify(ID, b.build());
    }

    // أيقونة شريط الحالة: حلقة بسيطة
    private static Bitmap ring() {
        Bitmap bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(12);
        p.setColor(0xFFFFFFFF);
        new Canvas(bmp).drawCircle(48, 48, 34, p);
        return bmp;
    }

    private static Bitmap thinRing() {
        Bitmap bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(7);
        p.setColor(0xFFFFFFFF);
        new Canvas(bmp).drawCircle(48, 48, 24, p);
        return bmp;
    }

    // اللؤلؤة السوداء ، وتصير بيضاء في آخر 5 دقائق
    private static Bitmap pearl(boolean soon) {
        Bitmap bmp = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int[] colors = soon ? new int[]{0xFFFFFFFF, 0xFFF2F4F8, 0xFF8C919C} : new int[]{0xFFFFFFFF, 0xFF4A4D55, 0xFF050507};
        p.setShader(new RadialGradient(66, 54, 140, colors, new float[]{0f, 0.35f, 1f}, Shader.TileMode.CLAMP));
        cv.drawCircle(96, 96, 92, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3);
        p.setColor(0x99FFFFFF);
        cv.drawCircle(96, 96, 90, p);
        return bmp;
    }
}
