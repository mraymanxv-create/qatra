package com.qatra.app;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;

// شريط FLUX الزجاجي على شاشة القفل (تصميم اللؤلؤة السوداء) في مكان Now Bar
final class NowBar {
    private static final int WINDOW = 60; // يظهر قبل الموعد بساعة
    private static final int AFTER = 5;   // ويبقى 5 دقائق بعد بدايته
    private static final long MINUTE = 60000L;
    // مقاسات مأخوذة من لقطة شاشة عرضها 1080 ، أكبر قليلاً لتغطي شريط سامسونج
    private static final int BAR_W = 646, BAR_H = 184, BOTTOM = 62;

    private static final Handler main = new Handler(Looper.getMainLooper());
    private static AccessibilityService service;
    private static View view;
    private static boolean away; // أزاحه المستخدم حتى تنطفئ الشاشة
    private static String title = "", demoTitle = "";
    private static long at, demoAt, demoUntil;

    private static final BroadcastReceiver TICK = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            String a = i.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(a)) {
                away = false;
                remove();
            } else if (Intent.ACTION_USER_PRESENT.equals(a)) {
                remove();
            } else {
                update(c);
            }
        }
    };

    // كل ثانية ما دام ظاهراً: يختفي فور فتح القفل ويحدّث العدّ
    private static final Runnable beat = new Runnable() {
        @Override
        public void run() {
            if (view == null) return;
            if (!locked() || (at + AFTER * MINUTE) < System.currentTimeMillis()) {
                remove();
                return;
            }
            view.invalidate();
            main.postDelayed(this, 1000);
        }
    };

    static void start(AccessibilityService s) {
        service = s;
        try {
            IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
            f.addAction(Intent.ACTION_SCREEN_ON);
            f.addAction(Intent.ACTION_SCREEN_OFF);
            f.addAction(Intent.ACTION_USER_PRESENT);
            f.addAction(Intent.ACTION_TIME_CHANGED);
            s.registerReceiver(TICK, f);
            // نمسح إشعار النسخة السابقة
            s.getSystemService(NotificationManager.class).cancel(7301);
        } catch (Throwable ignored) { }
        update(s);
    }

    static void stop(Context c) {
        try {
            c.unregisterReceiver(TICK);
        } catch (Throwable ignored) { }
        remove();
        service = null;
    }

    private static boolean locked() {
        return service != null
                && service.getSystemService(KeyguardManager.class).isKeyguardLocked()
                && service.getSystemService(PowerManager.class).isInteractive();
    }

    static void update(Context c) {
        try {
            if (!pick(c) || !locked() || away) {
                remove();
                return;
            }
            if (view == null) add();
            else view.invalidate();
        } catch (Throwable t) {
            DropService.lastError = "Now Bar: " + t;
        }
    }

    // يختار أقرب موعد خلال الساعة القادمة
    private static boolean pick(Context c) {
        long now = System.currentTimeMillis();
        if (now < demoUntil) {
            title = demoTitle;
            at = demoAt;
            return true;
        }
        if (!Store.sp(c).getBoolean("fx_now", true)) return false;
        String best = null;
        long when = Long.MAX_VALUE;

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
            if (t < when) {
                when = t;
                best = o.optString("t");
            }
        }
        JSONArray reminders = Store.arr(c, "rem");
        for (int i = 0; i < reminders.length(); i++) {
            JSONObject o = reminders.optJSONObject(i);
            if (o == null) continue;
            int s = o.optInt("h") * 60 + o.optInt("m");
            if (s - minute > WINDOW || minute - s >= AFTER || s < 0) continue;
            long t = minuteStart + (s - minute) * MINUTE;
            if (t < when) {
                when = t;
                best = o.optString("t");
            }
        }

        if (best == null) return false;
        title = best;
        at = when;
        return true;
    }

    // تجربة: حصتك القادمة الحقيقية ، تظهر على شاشة القفل لمدة دقيقتين
    static void test(Context c) {
        String[] next = Store.nextLesson(c);
        long now = System.currentTimeMillis();
        demoTitle = next == null ? "لا توجد حصص في جدولك" : next[0];
        demoAt = now + 25 * MINUTE;
        demoUntil = now + 2 * MINUTE;
        away = false;
    }

    private static void add() {
        final WindowManager wm = service.getSystemService(WindowManager.class);
        float k = wm.getMaximumWindowMetrics().getBounds().width() / 1080f;
        View v = new Glass(service);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                (int) (BAR_W * k), (int) (BAR_H * k),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        p.y = (int) (BOTTOM * k);
        p.setFitInsetsTypes(0);
        wm.addView(v, p);
        view = v;
        main.removeCallbacks(beat);
        main.postDelayed(beat, 1000);
    }

    private static void remove() {
        main.removeCallbacks(beat);
        if (view == null) return;
        try {
            service.getSystemService(WindowManager.class).removeView(view);
        } catch (Throwable ignored) { }
        view = null;
    }

    private static final class Glass extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private float downX;

        Glass(Context c) {
            super(c);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) downX = e.getX();
            // لمسة خارجه (فتح القفل ، الكاميرا ...) أو سحبة جانبية: نختفي
            if (a == MotionEvent.ACTION_OUTSIDE
                    || (a == MotionEvent.ACTION_UP && Math.abs(e.getX() - downX) > getWidth() / 6f)) {
                away = true;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        remove();
                    }
                });
            }
            return true;
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), k = w / BAR_W;
            long left = at - System.currentTimeMillis();
            int minutes = (int) Math.max(0, (left + MINUTE - 1) / MINUTE);
            RectF r = new RectF(2 * k, 2 * k, w - 2 * k, h - 2 * k);
            float round = r.height() / 2;

            // الجسم: أسود يتدرج إلى أبيض
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0, 0, w, 0,
                    new int[]{0xFFD9DDE6, 0xFF55585F, 0xFF0B0B0E, 0xFF050507},
                    new float[]{0f, 0.14f, 0.42f, 1f}, Shader.TileMode.CLAMP));
            c.drawRoundRect(r, round, round, p);
            // لمعة الزجاج في النصف العلوي
            p.setShader(new LinearGradient(0, 0, 0, h * 0.55f, 0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawRoundRect(new RectF(14 * k, 6 * k, w - 14 * k, h * 0.55f), round, round, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.5f * k);
            p.setColor(0x80FFFFFF);
            c.drawRoundRect(r, round, round, p);

            // اللؤلؤة ، وتصير بيضاء في آخر 5 دقائق
            float cx = w - h / 2, cy = h / 2, rad = h / 2 - 18 * k;
            p.setStyle(Paint.Style.FILL);
            int[] pearl = minutes <= 5 ? new int[]{0xFFFFFFFF, 0xFFF2F4F8, 0xFF8C919C}
                    : new int[]{0xFFFFFFFF, 0xFF6A6E78, 0xFF08080A};
            p.setShader(new RadialGradient(cx - rad * 0.35f, cy - rad * 0.45f, rad * 1.6f,
                    pearl, new float[]{0f, 0.35f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, rad, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2 * k);
            p.setColor(0x99FFFFFF);
            c.drawCircle(cx, cy, rad, p);

            float right = w - h - 4 * k, room = right - 70 * k;
            tp.setTextAlign(Paint.Align.RIGHT);
            tp.setTypeface(Typeface.DEFAULT_BOLD);
            tp.setTextSize(42 * k);
            tp.setColor(0xFFFFFFFF);
            c.drawText(TextUtils.ellipsize(title, tp, room, TextUtils.TruncateAt.END).toString(), right, h * 0.45f, tp);
            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(at);
            String clock = Store.hm(cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE));
            String line = System.currentTimeMillis() < demoUntil ? "تجربة · تبدأ بعد " + minutes + " د"
                    : minutes > 0 ? "تبدأ بعد " + minutes + " د · " + clock : "بدأت الآن · " + clock;
            tp.setTypeface(Typeface.DEFAULT);
            tp.setTextSize(32 * k);
            tp.setColor(0xFFB9BCC6);
            c.drawText(line, right, h * 0.74f, tp);
        }
    }
}
