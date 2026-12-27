package com.qatra.app;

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
import android.service.notification.StatusBarNotification;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;

// بطاقة الموعد القادم داخل شريط Now Bar (تحديث مباشر في أندرويد)
final class NowBar {
    private static final int ID = 7301;
    private static final String CHANNEL = "flux_now";
    private static final int WINDOW = 60; // تظهر قبل الموعد بساعة
    private static final int AFTER = 5;   // وتبقى 5 دقائق بعد بدايته
    private static final long MINUTE = 60000L;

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

    static void update(Context c) {
        try {
            SharedPreferences sp = Store.sp(c);
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            long now = System.currentTimeMillis();
            if (now < sp.getLong("now_demo", 0)) return; // تجربة جارية
            String title = null;
            long at = Long.MAX_VALUE;

            Calendar cal = Calendar.getInstance();
            int today = cal.get(Calendar.DAY_OF_WEEK);
            int minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
            long minuteStart = now - cal.get(Calendar.SECOND) * 1000L - cal.get(Calendar.MILLISECOND);

            JSONArray lessons = Store.arr(c, "tt");
            for (int i = 0; i < lessons.length(); i++) {
                JSONObject o = lessons.optJSONObject(i);
                if (o == null || o.optInt("d") != today) continue;
                int s = Store.toMin(o.optString("s"));
                if (s < 0 || s - minute > WINDOW || minute - s >= AFTER) continue;
                long t = minuteStart + (s - minute) * MINUTE;
                if (t < at) {
                    at = t;
                    title = o.optString("t");
                }
            }
            JSONArray reminders = Store.arr(c, "rem");
            for (int i = 0; i < reminders.length(); i++) {
                JSONObject o = reminders.optJSONObject(i);
                if (o == null) continue;
                int s = o.optInt("h") * 60 + o.optInt("m");
                if (s - minute > WINDOW || minute - s >= AFTER || s < 0) continue;
                long t = minuteStart + (s - minute) * MINUTE;
                if (t < at) {
                    at = t;
                    title = o.optString("t");
                }
            }

            if (title == null || !sp.getBoolean("fx_now", true)) {
                nm.cancel(ID);
                return;
            }
            String key = at / MINUTE + "|" + title;
            // إن أزاح المستخدم البطاقة بيده فلا نعيدها لنفس الموعد
            if (key.equals(sp.getString("now_key", "")) && !showing(nm)) return;
            post(c, nm, title, at);
            sp.edit().putString("now_key", key).apply();
        } catch (Throwable t) {
            DropService.lastError = "Now Bar: " + t;
        }
    }

    // تجربة بحصتك القادمة، تختفي بعد دقيقتين. black = مسار سامسونج الخاص باللون الأسود
    static void test(Context c, boolean black) {
        try {
            long now = System.currentTimeMillis();
            Store.sp(c).edit().putBoolean("now_black", black).putLong("now_demo", now + 2 * MINUTE).remove("now_key").apply();
            String[] next = Store.nextLesson(c);
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            nm.cancel(ID);
            post(c, nm, next == null ? "حصة تجريبية" : next[0], now + 25 * MINUTE);
        } catch (Throwable t) {
            DropService.lastError = "Now Bar: " + t;
        }
    }

    // مفاتيح سامسونج غير الرسمية (مستخرجة من تطبيقاتها) ، قد تتجاهلها بعض الإصدارات
    private static void samsung(Bundle b, String title, String text, int done, boolean soon) {
        String k = "android.ongoingActivityNoti.";
        Icon orb = Icon.createWithBitmap(pearl(soon));
        b.putInt(k + "style", 1);
        b.putString(k + "primaryInfo", title);
        b.putString(k + "secondaryInfo", text);
        b.putString(k + "nowbarPrimaryInfo", title);
        b.putString(k + "nowbarSecondaryInfo", text);
        b.putString(k + "chipExpandedText", title);
        b.putInt(k + "chipBgColor", 0xFF0B0B0E);
        b.putInt(k + "actionBgColor", 0xFF0B0B0E);
        b.putParcelable(k + "chipIcon", Icon.createWithBitmap(ring()));
        b.putParcelable(k + "nowbarIcon", orb);
        b.putInt(k + "progress", done);
        b.putInt(k + "progressMax", WINDOW);
    }

    private static boolean showing(NotificationManager nm) {
        for (StatusBarNotification n : nm.getActiveNotifications()) {
            if (n.getId() == ID) return true;
        }
        return false;
    }

    private static void post(Context c, NotificationManager nm, String title, long at) {
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "المواعيد (Now Bar)", NotificationManager.IMPORTANCE_LOW));
        long left = at - System.currentTimeMillis();
        int minutes = (int) Math.max(0, (left + MINUTE - 1) / MINUTE);
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(at);
        String clock = Store.hm(cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE));
        String text = minutes > 0 ? "تبدأ بعد " + minutes + " د · " + clock : "بدأت الآن · " + clock;

        PendingIntent open = PendingIntent.getActivity(c, ID, new Intent(c, TimetableActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Bundle live = new Bundle();
        live.putBoolean("android.requestPromotedOngoing", true);
        if (Store.sp(c).getBoolean("now_black", true)) {
            samsung(live, title, text, Math.max(0, Math.min(WINDOW, WINDOW - minutes)), minutes <= 5);
        }
        Notification.Builder b = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(Icon.createWithBitmap(ring()))
                .setLargeIcon(pearl(minutes <= 5))
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(open)
                .setColor(0xFF000000)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setWhen(at)
                .setShowWhen(left > 0)
                .setUsesChronometer(left > 0)
                .setChronometerCountDown(true)
                .setProgress(WINDOW, Math.max(0, Math.min(WINDOW, WINDOW - minutes)), false)
                .setTimeoutAfter(Math.max(MINUTE, left + AFTER * MINUTE))
                .addExtras(live);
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
