package com.qatra.app;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Surface;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.HashMap;

// يلتقط فتح التطبيقات وإغلاقها ويشغّل الحركة فوق الشاشة
final class Motion {
    static final int[] SPEEDS = {300, 450, 750};

    private final AccessibilityService s;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final HashMap<String, String> labels = new HashMap<>();
    private final MotionArt art = new MotionArt();
    private long labelsAt;
    private String home = "", current = "", tapped = "";
    private long tappedAt, playedAt;
    private View view;

    Motion(AccessibilityService s) {
        this.s = s;
        try {
            ResolveInfo r = s.getPackageManager().resolveActivity(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
            if (r != null) home = r.activityInfo.packageName;
        } catch (Throwable ignored) { }
        loadLabels();
    }

    private SharedPreferences prefs() {
        return s.getSharedPreferences("qatra", Context.MODE_PRIVATE);
    }

    private void loadLabels() {
        labelsAt = SystemClock.uptimeMillis();
        try {
            PackageManager pm = s.getPackageManager();
            labels.clear();
            for (ResolveInfo r : pm.queryIntentActivities(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
                labels.put(String.valueOf(r.loadLabel(pm)).trim(), r.activityInfo.packageName);
            }
        } catch (Throwable ignored) { }
    }

    void onEvent(AccessibilityEvent e) {
        try {
            if (!prefs().getBoolean("fx_motion", true) || e.getPackageName() == null) return;
            String pkg = e.getPackageName().toString();
            if (e.getEventType() == AccessibilityEvent.TYPE_VIEW_CLICKED) {
                if (pkg.equals(home)) tap(e);
            } else if (e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                window(pkg, String.valueOf(e.getClassName()));
            }
        } catch (Throwable t) {
            DropService.lastError = "الحركات: " + t;
        }
    }

    // لمسة أيقونة في الصفحة الرئيسية أو قائمة التطبيقات: نبدأ فوراً دون انتظار
    private void tap(AccessibilityEvent e) {
        String name = null;
        if (e.getContentDescription() != null) name = match(e.getContentDescription().toString());
        for (int i = 0; name == null && i < e.getText().size(); i++) name = match(e.getText().get(i).toString());
        if (name == null) return;
        tapped = labels.get(name);
        tappedAt = SystemClock.uptimeMillis();
        Rect r = new Rect();
        AccessibilityNodeInfo node = e.getSource();
        if (node != null) node.getBoundsInScreen(r);
        play(true, tapped, r.isEmpty() ? null : r);
    }

    private String match(String text) {
        String t = text.trim();
        if (labels.containsKey(t)) return t;
        int cut = t.indexOf(',');
        if (cut > 0 && labels.containsKey(t.substring(0, cut).trim())) return t.substring(0, cut).trim();
        if (SystemClock.uptimeMillis() - labelsAt > 60000) loadLabels(); // تطبيق جديد
        return null;
    }

    private void window(String pkg, String cls) {
        if (pkg.equals(home)) {
            if (cls.contains("Recents")) return;
            if (!current.isEmpty() && !current.equals(home)) play(false, current, null);
            current = home;
            return;
        }
        if (!labels.containsValue(pkg)) return; // الكيبورد ولوحة الإشعارات وغيرها
        boolean activity = true;
        try {
            s.getPackageManager().getActivityInfo(new ComponentName(pkg, cls), 0);
        } catch (PackageManager.NameNotFoundException e) {
            activity = false;
        }
        // نوافذ FLUX العائمة ليست فتحاً لتطبيق
        if (!activity && (pkg.equals(s.getPackageName()) || !current.equals(home))) return;
        if (pkg.equals(current)) return;
        current = pkg;
        boolean done = pkg.equals(tapped) && SystemClock.uptimeMillis() - tappedAt < 2500;
        tapped = "";
        if (!done) play(true, pkg, null);
    }

    static int colorOf(Context c, String pkg) {
        try {
            Drawable d = c.getPackageManager().getApplicationIcon(pkg);
            Bitmap b = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888);
            d.setBounds(0, 0, 16, 16);
            d.draw(new Canvas(b));
            float r = 0, g = 0, bl = 0, n = 0;
            float[] hsv = new float[3];
            for (int x = 0; x < 16; x++) {
                for (int y = 0; y < 16; y++) {
                    int px = b.getPixel(x, y);
                    Color.colorToHSV(px, hsv);
                    if (Color.alpha(px) < 200 || hsv[1] < 0.3f || hsv[2] < 0.3f) continue;
                    r += Color.red(px);
                    g += Color.green(px);
                    bl += Color.blue(px);
                    n++;
                }
            }
            if (n > 6) return Color.rgb((int) (r / n), (int) (g / n), (int) (bl / n));
        } catch (Throwable ignored) { }
        return 0xFF7A4DFF;
    }

    void play(final boolean open, String pkg, Rect from) {
        KeyguardManager keys = s.getSystemService(KeyguardManager.class);
        if (keys != null && keys.isKeyguardLocked()) return;
        long now = SystemClock.uptimeMillis();
        if (open && from == null && now - playedAt < 250) return;
        playedAt = now;
        remove();

        final WindowManager wm = s.getSystemService(WindowManager.class);
        final Rect screen = wm.getMaximumWindowMetrics().getBounds();
        float cx = screen.width() / 2f, cy = screen.height() / 2f;
        if (from != null) {
            cx = from.exactCenterX();
            cy = from.exactCenterY();
        } else if (wm.getDefaultDisplay().getRotation() == Surface.ROTATION_0) {
            // من الكاميرا وإليها
            WindowInsets in = wm.getMaximumWindowMetrics().getWindowInsets();
            Rect n = in.getDisplayCutout() == null ? null : in.getDisplayCutout().getBoundingRectTop();
            cy = 20 * s.getResources().getDisplayMetrics().density;
            if (n != null && !n.isEmpty()) {
                cx = n.exactCenterX();
                cy = n.exactCenterY();
            }
        }
        final float ox = cx, oy = cy;
        final int style = prefs().getInt(open ? "mo_open" : "mo_close", open ? 0 : 1);
        final int color = colorOf(s, pkg);
        final int time = SPEEDS[Math.max(0, Math.min(2, prefs().getInt("mo_speed", 1)))];
        final float u = s.getResources().getDisplayMetrics().density;

        View v = new View(s) {
            private long start;

            @Override
            protected void onDraw(Canvas c) {
                if (start == 0) start = SystemClock.uptimeMillis();
                float t = (SystemClock.uptimeMillis() - start) / (float) time;
                if (t >= 1) {
                    final View me = this;
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            if (view == me) remove();
                        }
                    });
                    return;
                }
                art.draw(c, getWidth(), getHeight(), ox, oy, t, open, style, color, u);
                postInvalidateOnAnimation();
            }
        };
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                screen.width(), screen.height(),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        p.gravity = android.view.Gravity.TOP | android.view.Gravity.LEFT;
        p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        p.setFitInsetsTypes(0);
        p.windowAnimations = 0;
        try {
            wm.addView(v, p);
            view = v;
            final View mine = v;
            // احتياط: لا تبقى النافذة أبداً
            main.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (view == mine) remove();
                }
            }, time + 800);
        } catch (Throwable t) {
            DropService.lastError = "الحركات: " + t;
        }
    }

    void remove() {
        if (view == null) return;
        try {
            s.getSystemService(WindowManager.class).removeView(view);
        } catch (Exception ignored) { }
        view = null;
    }
}
