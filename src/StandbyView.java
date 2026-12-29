package com.qatra.app;

import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.os.BatteryManager;
import android.os.SystemClock;
import android.text.format.DateFormat;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import java.util.Calendar;

// وضع المكتب الزجاجي: ساعة وطقس وبطارية والموعد القادم أثناء الشحن
// النافذة عمودية، ونحن ندير الرسم بأنفسنا للوضع الأفقي (يعمل حتى فوق شاشة القفل)
final class StandbyView extends View implements SensorEventListener {
    private static final int NONE = 0, FLIP = 1, WEATHER = 2, BATTERY = 3, NEXT = 4;
    private static final long FADE = 400;

    private final DropService service;
    private final float d;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF clock = new RectF(), weather = new RectF(), battery = new RectF(),
            next = new RectF(), flip = new RectF();

    private long shownAt, closingAt, minuteSeen = -1, checkedAt, hintUntil, lastTap, downAt;
    private float downX, downY, rot, W, H, driftX, driftY;
    private int level, side = 1, pressed;
    private boolean sensedLandscape, longDone, registered;
    private String hint = "";
    // الموعد القادم: العنوان الخافت، الاسم، التفاصيل
    private String head = "", name = "", info = "";

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            step();
        }
    };

    private final Runnable longPress = new Runnable() {
        @Override
        public void run() {
            longDone = true;
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            close();
        }
    };

    private final BroadcastReceiver events = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            String a = i.getAction();
            if (Intent.ACTION_BATTERY_CHANGED.equals(a)) {
                level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100
                        / Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
                invalidate();
            } else {
                // زر الإطفاء أو الرئيسية أو التطبيقات الأخيرة
                service.removeStandby();
            }
        }
    };

    StandbyView(DropService s) {
        super(s);
        service = s;
        d = s.getResources().getDisplayMetrics().density;
        setFocusable(true);
        setFocusableInTouchMode(true);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        shownAt = SystemClock.uptimeMillis();
        setAlpha(0f);
        IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_CLOSE_SYSTEM_DIALOGS);
        if (android.os.Build.VERSION.SDK_INT >= 33) getContext().registerReceiver(events, f, Context.RECEIVER_EXPORTED);
        else getContext().registerReceiver(events, f);
        registered = true;
        SensorManager sm = (SensorManager) getContext().getSystemService(Context.SENSOR_SERVICE);
        Sensor acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (acc != null) sm.registerListener(this, acc, SensorManager.SENSOR_DELAY_NORMAL);
        Tilt.start(getContext());
        requestFocus();
        post(tick);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(tick);
        removeCallbacks(longPress);
        if (registered) {
            getContext().unregisterReceiver(events);
            registered = false;
        }
        ((SensorManager) getContext().getSystemService(Context.SENSOR_SERVICE)).unregisterListener(this);
        Tilt.stop();
        super.onDetachedFromWindow();
    }

    void close() {
        if (closingAt == 0) closingAt = SystemClock.uptimeMillis();
        removeCallbacks(tick);
        post(tick);
    }

    private void step() {
        long now = SystemClock.uptimeMillis();
        float a = Math.min(1f, (now - shownAt) / (float) FADE);
        if (closingAt != 0) {
            a = Math.min(a, 1f - (now - closingAt) / (float) FADE);
            if (a <= 0) {
                service.removeStandby();
                return;
            }
        }
        setAlpha(a);
        if (now - checkedAt > 1000) {
            checkedAt = now;
            // المكالمة والمنبه أهم من وضع المكتب: نختفي فوراً
            if (urgent()) {
                service.removeStandby();
                return;
            }
        }
        long minute = System.currentTimeMillis() / 60000L;
        if (minute != minuteSeen) {
            minuteSeen = minute;
            // إزاحة خفيفة كل دقيقة لحماية شاشة AMOLED
            driftX = (float) Math.sin(minute * 0.9) * 6 * d;
            driftY = (float) Math.cos(minute * 0.7) * 6 * d;
            readNext();
            WeatherData.fetch(getContext(), false, null);
            service.standbyBrightness();
        }
        Tilt.smooth();
        invalidate();
        postDelayed(tick, a < 1f ? 16 : 50);
    }

    private boolean urgent() {
        try {
            AudioManager am = getContext().getSystemService(AudioManager.class);
            if (am.getMode() != AudioManager.MODE_NORMAL) return true;
            for (AudioPlaybackConfiguration c : am.getActivePlaybackConfigurations()) {
                int u = c.getAudioAttributes().getUsage();
                if (u == AudioAttributes.USAGE_ALARM || u == AudioAttributes.USAGE_NOTIFICATION_RINGTONE) return true;
            }
        } catch (Throwable ignored) { }
        return false;
    }

    private void readNext() {
        Context c = getContext();
        Calendar now = Calendar.getInstance();
        int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        String[] lesson = Store.nextLesson(c);
        if (lesson != null) {
            head = "الحصة التالية";
            name = lesson[0];
            int left = Store.toMin(lesson[3]) - nowMin;
            info = "اليوم".equals(lesson[2]) && left >= 0 ? lesson[3] + " · " + left(left) : lesson[2] + " · " + lesson[3];
            return;
        }
        String[] rem = Store.nextReminder(c);
        if (rem != null) {
            head = "التذكير القادم";
            name = rem[0];
            info = rem[1] + " · " + left((Store.toMin(rem[1]) - nowMin + 1440) % 1440);
            return;
        }
        head = "";
        name = "لا مواعيد قادمة";
        info = "";
    }

    private static String left(int min) {
        if (min < 60) return "بعد " + min + " د";
        return "بعد " + min / 60 + " س" + (min % 60 == 0 ? "" : " " + min % 60 + " د");
    }

    // ===== الاتجاه =====
    @Override
    public void onSensorChanged(SensorEvent e) {
        float x = e.values[0], y = e.values[1];
        if (Math.abs(x) > 5f && Math.abs(x) > Math.abs(y) * 1.4f) {
            sensedLandscape = true;
            side = x > 0 ? 1 : -1;
        } else if (Math.abs(y) > 5f && Math.abs(y) > Math.abs(x) * 1.4f) {
            sensedLandscape = false;
        }
    }

    @Override
    public void onAccuracyChanged(Sensor s, int a) { }

    // 0 حسب الميلان ، 1 أفقي ، 2 عمودي
    private boolean landscape() {
        int mode = Store.sp(getContext()).getInt("sb_mode", 0);
        return mode == 1 || (mode == 0 && sensedLandscape);
    }

    private void layout() {
        float w = getWidth(), h = getHeight();
        boolean land = landscape();
        rot = land == (w > h) ? 0 : 90 * side;
        W = rot == 0 ? w : h;
        H = rot == 0 ? h : w;
        float m = 22 * d, g = 14 * d, fs = 46 * d;
        if (land) {
            float side0 = 40 * d;
            float half = W / 2f;
            float r = Math.min(half - side0 - g, H - 2 * m) / 2f;
            float cx = side0 + (half - side0) / 2f;
            clock.set(cx - r, H / 2f - r, cx + r, H / 2f + r);
            float left = half + g, right = W - side0 - fs;
            float colW = right - left;
            float sq = Math.min((colW - g) / 2f, (H - 2 * m - g) * 0.54f);
            float wh = Math.min(sq * 0.85f, H - 2 * m - g - sq);
            float top = (H - wh - g - sq) / 2f;
            float bw = sq * 2 + g;
            float x = left + (colW - bw) / 2f;
            weather.set(x, top, x + bw, top + wh);
            battery.set(x, top + wh + g, x + sq, top + wh + g + sq);
            next.set(x + sq + g, battery.top, x + bw, battery.bottom);
            flip.set(W - m - fs, m, W - m, m + fs);
        } else {
            flip.set(W - m - fs, 2 * m, W - m, 2 * m + fs);
            float sq = (W - 2 * m - g) / 2f;
            sq = Math.min(sq, H * 0.2f);
            float bw = sq * 2 + g, x = (W - bw) / 2f;
            float bottom = H - 2 * m;
            battery.set(x, bottom - sq, x + sq, bottom);
            next.set(x + sq + g, bottom - sq, x + bw, bottom);
            float wh = sq * 0.72f;
            weather.set(x, battery.top - g - wh, x + bw, battery.top - g);
            float top = flip.bottom + g;
            float r = Math.min(W - 2 * m, weather.top - g - top) / 2f;
            float cy = (top + weather.top - g) / 2f;
            clock.set(W / 2f - r, cy - r, W / 2f + r, cy + r);
        }
    }

    // ===== الرسم =====
    @Override
    protected void onDraw(Canvas c) {
        try {
            paint(c);
        } catch (Exception e) {
            DropService.lastError = "وضع المكتب: " + e;
        }
    }

    private void paint(Canvas c) {
        layout();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF000000);
        p.setShader(new LinearGradient(0, 0, 0, getHeight(), 0xFF03050A, 0xFF070E1E, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, getWidth(), getHeight(), p);
        p.setShader(null);
        c.save();
        if (rot != 0) {
            c.translate(getWidth() / 2f, getHeight() / 2f);
            c.rotate(rot);
            c.translate(-W / 2f, -H / 2f);
        }
        c.translate(driftX, driftY);
        glow(c, clock.centerX(), clock.centerY(), clock.width() * 0.8f, 0x552A5BA8);
        glow(c, battery.right, weather.bottom, W * 0.5f, 0x301E4A8C);
        drawClock(c);
        drawWeather(c);
        drawBattery(c);
        drawNext(c);
        drawFlip(c);
        if (SystemClock.uptimeMillis() < hintUntil) {
            text(c, hint, W / 2f, H - 12 * d, 12 * d, 0x77DCE6F8, Paint.Align.CENTER, false, W - 20 * d);
        }
        c.restore();
    }

    private void glow(Canvas c, float x, float y, float r, int color) {
        p.setColor(0xFFFFFFFF);
        p.setShader(new RadialGradient(x, y, Math.max(1, r), color, color & 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
        p.setShader(null);
    }

    // زجاج داكن: تعبئة شفافة، لمعة تتحرك مع الميلان، وحد رفيع 1dp
    private void glass(Canvas c, RectF r, float k) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                new int[]{0x66324260, 0x55131C30, 0x66223A60}, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, k, k, p);
        float lx = r.centerX() + Tilt.x * r.width() * 0.35f, ly = r.top + Tilt.y * r.height() * 0.2f;
        p.setShader(new RadialGradient(lx, ly, Math.max(r.width(), r.height()) * 0.7f,
                0x18CFE0FF, 0x00CFE0FF, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, k, k, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(d);
        p.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                new int[]{0x88EEF4FF, 0x18FFFFFF, 0x66466FB0}, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, k, k, p);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
    }

    private void text(Canvas c, String s, float x, float y, float size, int color, Paint.Align align,
                      boolean bold, float max) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        p.setTextSize(size);
        p.setTextAlign(align);
        p.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        float w = p.measureText(s);
        if (w > max) p.setTextSize(size * max / w);
        c.drawText(s, x, y, p);
    }

    private void line(Canvas c, float x1, float y1, float x2, float y2, float width, int color) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(width);
        p.setColor(color);
        c.drawLine(x1, y1, x2, y2, p);
        p.setStyle(Paint.Style.FILL);
    }

    private void drawClock(Canvas c) {
        float cx = clock.centerX(), cy = clock.centerY(), r = clock.width() / 2f;
        if (r <= 0) return;
        glass(c, clock, r);
        for (int i = 0; i < 60; i++) {
            double a = Math.PI * i / 30;
            float s = (float) Math.sin(a), k = (float) -Math.cos(a);
            boolean big = i % 5 == 0;
            float in = r * (big ? 0.82f : 0.875f), out = r * 0.93f;
            line(c, cx + s * in, cy + k * in, cx + s * out, cy + k * out, (big ? 2.2f : 1f) * d,
                    big ? 0xBBE6EEFF : 0x55B9C8E6);
        }
        Calendar now = Calendar.getInstance();
        float sec = now.get(Calendar.SECOND) + now.get(Calendar.MILLISECOND) / 1000f;
        float ar = r * 0.93f;
        RectF arc = new RectF(cx - ar, cy - ar, cx + ar, cy + ar);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(2.5f * d);
        p.setColor(0xFFE8F1FF);
        p.setShadowLayer(8 * d, 0, 0, 0xCC3D6FC4);
        c.drawArc(arc, -90, sec * 6, false, p);
        p.clearShadowLayer();
        p.setStyle(Paint.Style.FILL);
        String time = DateFormat.format(DateFormat.is24HourFormat(getContext()) ? "HH:mm" : "h:mm", now).toString();
        text(c, time, cx, cy + r * 0.11f, r * 0.46f, 0xFFF2F6FF, Paint.Align.CENTER, true, r * 1.4f);
        text(c, Store.DAYS[now.get(Calendar.DAY_OF_WEEK)] + " " + now.get(Calendar.DAY_OF_MONTH),
                cx, cy + r * 0.34f, r * 0.13f, 0x99DCE6F8, Paint.Align.CENTER, false, r * 1.2f);
    }

    private void drawWeather(Canvas c) {
        glass(c, weather, 24 * d);
        WeatherData w = WeatherData.read(getContext());
        float h = weather.height(), cy = weather.centerY();
        if (w.place.length() == 0) {
            text(c, "اضغط لتحديد موقعك", weather.centerX(), cy + 6 * d, 17 * d, 0xFFF2F6FF,
                    Paint.Align.CENTER, false, weather.width() - 24 * d);
            return;
        }
        icon(c, w, weather.left + weather.width() * 0.25f, cy, h * 0.28f);
        float x = weather.left + weather.width() * 0.48f, max = weather.width() * 0.46f;
        text(c, w.temp + "°", x, cy + h * 0.05f, h * 0.36f, 0xFFF2F6FF, Paint.Align.LEFT, false, max);
        text(c, w.place, x, cy + h * 0.29f, h * 0.16f, 0x99DCE6F8, Paint.Align.LEFT, false, max);
    }

    private void icon(Canvas c, WeatherData w, float x, float y, float s) {
        int code = w.code;
        boolean cloud = code >= 1;
        p.setStyle(Paint.Style.FILL);
        if (code <= 2) {
            float sx = cloud ? x + s * 0.4f : x, sy = cloud ? y - s * 0.4f : y, r = s * (cloud ? 0.62f : 0.8f);
            p.setColor(0xFFE4EDFF);
            if (w.day) {
                c.drawCircle(sx, sy, r * 0.7f, p);
                for (int i = 0; i < 8; i++) {
                    float a = (float) Math.sin(Math.PI * i / 4), b = (float) Math.cos(Math.PI * i / 4);
                    line(c, sx + a * r * 0.9f, sy + b * r * 0.9f, sx + a * r * 1.2f, sy + b * r * 1.2f, 2 * d, 0xFFE4EDFF);
                }
            } else {
                Path moon = new Path();
                moon.addCircle(sx, sy, r, Path.Direction.CW);
                Path bite = new Path();
                bite.addCircle(sx - r * 0.5f, sy - r * 0.3f, r * 0.88f, Path.Direction.CW);
                moon.op(bite, Path.Op.DIFFERENCE);
                c.drawPath(moon, p);
            }
        }
        if (!cloud) return;
        Path shape = new Path();
        shape.addRoundRect(new RectF(x - s, y, x + s * 0.8f, y + s * 0.75f), s * 0.375f, s * 0.375f, Path.Direction.CW);
        Path bump = new Path();
        bump.addCircle(x - s * 0.25f, y + s * 0.05f, s * 0.52f, Path.Direction.CW);
        shape.op(bump, Path.Op.UNION);
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, y - s * 0.5f, 0, y + s * 0.75f, 0xFFEAF1FF, 0xFF8FA6CC, Shader.TileMode.CLAMP));
        c.drawPath(shape, p);
        p.setShader(null);
        boolean rain = (code >= 51 && code <= 67) || (code >= 80 && code <= 82) || code >= 95;
        boolean snow = code >= 71 && code <= 86 && !rain;
        for (int i = 0; i < 3; i++) {
            float dx = x - s * 0.55f + i * s * 0.45f;
            if (rain) line(c, dx + s * 0.08f, y + s * 0.9f, dx, y + s * 1.15f, 2 * d, 0xFF9CBFF0);
            else if (snow) {
                p.setColor(0xFFF2F6FF);
                c.drawCircle(dx, y + s, 2.2f * d, p);
            }
        }
    }

    private void drawBattery(Canvas c) {
        glass(c, battery, 24 * d);
        float cx = battery.centerX(), cy = battery.centerY(), r = battery.width() * 0.36f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(6 * d);
        p.setColor(0x26A9C4F0);
        c.drawCircle(cx, cy, r, p);
        p.setColor(0xFFB8D6FF);
        p.setShadowLayer(8 * d, 0, 0, 0xAA4F86D9);
        c.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), -90, level * 3.6f, false, p);
        p.clearShadowLayer();
        p.setStyle(Paint.Style.FILL);
        text(c, level + "%", cx, cy + r * 0.1f, r * 0.52f, 0xFFF2F6FF, Paint.Align.CENTER, true, r * 1.5f);
        float s = r * 0.2f, y = cy + r * 0.48f;
        Path bolt = new Path();
        bolt.moveTo(cx + 0.2f * s, y - s);
        bolt.lineTo(cx - 0.6f * s, y + 0.15f * s);
        bolt.lineTo(cx, y + 0.15f * s);
        bolt.lineTo(cx - 0.2f * s, y + s);
        bolt.lineTo(cx + 0.6f * s, y - 0.15f * s);
        bolt.lineTo(cx, y - 0.15f * s);
        bolt.close();
        p.setColor(0xFFB8D6FF);
        c.drawPath(bolt, p);
    }

    private void drawNext(Canvas c) {
        glass(c, next, 24 * d);
        float w = next.width(), h = next.height(), right = next.right - w * 0.1f, max = w * 0.82f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFEAF2FF);
        p.setShadowLayer(10 * d, 0, 0, 0xCC8FB8FF);
        c.drawCircle(next.left + w * 0.14f, next.top + h * 0.15f, 4 * d, p);
        p.clearShadowLayer();
        text(c, head, right, next.top + h * 0.5f, h * 0.1f, 0x99DCE6F8, Paint.Align.RIGHT, false, max);
        text(c, name, right, next.top + h * 0.68f, h * 0.14f, 0xFFF2F6FF, Paint.Align.RIGHT, true, max);
        text(c, info, right, next.top + h * 0.85f, h * 0.1f, 0x99DCE6F8, Paint.Align.RIGHT, false, max);
    }

    private void drawFlip(Canvas c) {
        glass(c, flip, flip.width() / 2f);
        float cx = flip.centerX(), cy = flip.centerY(), r = flip.width() * 0.23f;
        RectF a = new RectF(cx - r, cy - r, cx + r, cy + r);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(1.8f * d);
        p.setColor(0xFFE6EEFF);
        c.drawArc(a, 200, 130, false, p);
        c.drawArc(a, 20, 130, false, p);
        for (int k = 0; k < 2; k++) {
            double end = Math.toRadians(k == 0 ? 330 : 150);
            float x = cx + (float) Math.cos(end) * r, y = cy + (float) Math.sin(end) * r;
            float dir = k == 0 ? 1 : -1;
            line(c, x, y, x + dir * 0.5f * d, y - dir * r * 0.55f, 1.8f * d, 0xFFE6EEFF);
            line(c, x, y, x - dir * r * 0.55f, y - dir * 0.5f * d, 1.8f * d, 0xFFE6EEFF);
        }
        p.setStyle(Paint.Style.FILL);
    }

    // ===== اللمس =====
    private int hit(float x, float y) {
        if (rot != 0) {
            float dx = x - getWidth() / 2f, dy = y - getHeight() / 2f;
            x = (rot > 0 ? dy : -dy) + W / 2f;
            y = (rot > 0 ? -dx : dx) + H / 2f;
        }
        x -= driftX;
        y -= driftY;
        if (flip.contains(x, y)) return FLIP;
        if (weather.contains(x, y)) return WEATHER;
        if (battery.contains(x, y)) return BATTERY;
        if (next.contains(x, y)) return NEXT;
        return NONE;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (closingAt != 0) return true;
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            downX = e.getX();
            downY = e.getY();
            downAt = SystemClock.uptimeMillis();
            pressed = hit(downX, downY);
            longDone = false;
            if (pressed == NONE) postDelayed(longPress, 600);
        } else if (a == MotionEvent.ACTION_MOVE) {
            if (Math.hypot(e.getX() - downX, e.getY() - downY) > 16 * d) {
                removeCallbacks(longPress);
                pressed = -1;
            }
        } else {
            removeCallbacks(longPress);
            if (a == MotionEvent.ACTION_UP && !longDone && pressed >= 0) tap(pressed);
        }
        return true;
    }

    private void tap(int what) {
        long now = SystemClock.uptimeMillis();
        if (what == NONE) {
            if (now - lastTap < 350) {
                close();
                return;
            }
            lastTap = now;
            say("اضغط مرتين أو مطولاً للخروج");
            return;
        }
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        Context c = getContext();
        if (what == FLIP) {
            Store.sp(c).edit().putInt("sb_mode", landscape() ? 2 : 1).apply();
            invalidate();
        } else if (what == WEATHER) {
            if (WeatherData.read(c).place.length() == 0) open(PlaceActivity.class);
            else {
                say("يحدّث الطقس…");
                WeatherData.fetch(c, true, null);
            }
        } else if (what == NEXT) {
            open(Profile.student(c) ? TimetableActivity.class : RemindersActivity.class);
        }
    }

    private void say(String s) {
        hint = s;
        hintUntil = SystemClock.uptimeMillis() + 2000;
        invalidate();
    }

    // لا نفتح أي صفحة والشاشة مقفلة
    private void open(Class<?> page) {
        KeyguardManager keys = getContext().getSystemService(KeyguardManager.class);
        if (keys != null && keys.isKeyguardLocked()) {
            say("افتح القفل أولاً");
            return;
        }
        service.removeStandby();
        service.startActivity(new Intent(service, page).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.KEYCODE_BACK) {
            if (e.getAction() == KeyEvent.ACTION_UP) close();
            return true;
        }
        return super.dispatchKeyEvent(e);
    }
}
