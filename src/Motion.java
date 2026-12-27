package com.qatra.app;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// يلتقط فتح التطبيقات وإغلاقها ويشغّل الحركة فوق الشاشة
final class Motion {
    static final int[] SPEEDS = {800, 1150, 1600};

    private final AccessibilityService s;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final MotionIcons icons;
    private final MotionArt art = new MotionArt();
    private List<MotionArt.Item> page = new ArrayList<>(); // أيقونات الصفحة الظاهرة
    private String home = "", current = "";
    private long tappedAt;
    private View view;
    private View watcher; // نافذة نقطة واحدة تنتبه لأي لمسة جديدة

    Motion(AccessibilityService s) {
        this.s = s;
        icons = new MotionIcons(s);
        try {
            ResolveInfo r = s.getPackageManager().resolveActivity(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
            if (r != null) home = r.activityInfo.packageName;
        } catch (Throwable ignored) { }
    }

    private SharedPreferences prefs() {
        return s.getSharedPreferences("qatra", Context.MODE_PRIVATE);
    }

    private float density() {
        return s.getResources().getDisplayMetrics().density;
    }

    private final Runnable rescan = new Runnable() {
        @Override
        public void run() {
            List<MotionArt.Item> found = scan();
            if (found.size() > 2) page = found;
        }
    };

    private void rescanSoon(int delay) {
        main.removeCallbacks(rescan);
        main.postDelayed(rescan, delay);
    }

    private AccessibilityNodeInfo homeRoot() {
        AccessibilityNodeInfo root = s.getRootInActiveWindow();
        return root != null && home.contentEquals(String.valueOf(root.getPackageName())) ? root : null;
    }

    // نقرأ أماكن الأيقونات من الصفحة الرئيسية نفسها. فارغة في شاشة التطبيقات المفتوحة
    private List<MotionArt.Item> scan() {
        List<MotionArt.Item> list = new ArrayList<>();
        try {
            icons.refresh();
            AccessibilityNodeInfo root = homeRoot();
            if (root != null && !recents(root, 0)) {
                Rect screen = s.getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds();
                collect(root, screen, list, 0);
            }
        } catch (Throwable t) {
            DropService.lastError = "الحركات: " + t;
        }
        return list;
    }

    // شاشة التطبيقات المفتوحة في الخلفية
    private boolean recents(AccessibilityNodeInfo n, int depth) {
        if (n == null || depth > 14) return false;
        if (n.isVisibleToUser()) {
            String id = String.valueOf(n.getViewIdResourceName()).toLowerCase(Locale.ROOT);
            if (id.contains("recents") || id.contains("overview_panel") || id.contains("task_view")
                    || id.contains("taskview") || id.contains("clear_all") || id.contains("close_all")) return true;
            String text = String.valueOf(n.getText() != null ? n.getText() : n.getContentDescription()).trim();
            if (text.equalsIgnoreCase("Close all") || text.equalsIgnoreCase("Tout fermer")
                    || text.equals("إغلاق الكل") || text.equals("إغلاق الجميع")) return true;
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            if (recents(n.getChild(i), depth + 1)) return true;
        }
        return false;
    }

    // محتوى الويدج يأتي من تطبيقه لا من الصفحة الرئيسية
    private boolean widget(AccessibilityNodeInfo n) {
        for (int i = 0; n != null && i < 8; i++, n = n.getParent()) {
            if (String.valueOf(n.getClassName()).contains("WidgetHostView")) return true;
            String id = n.getViewIdResourceName();
            if (id != null && !id.startsWith(home + ":") && !id.startsWith("android:")
                    && !id.contains("launcher")) return true;
        }
        return false;
    }

    // الأيقونة صغيرة ، وما كان أكبر من ذلك فهو ويدج
    private boolean iconSized(Rect r) {
        float d = density();
        return !r.isEmpty() && r.width() <= 130 * d && r.height() <= 150 * d;
    }

    private void collect(AccessibilityNodeInfo n, Rect screen, List<MotionArt.Item> list, int depth) {
        if (n == null || depth > 14 || list.size() >= 40) return;
        if (String.valueOf(n.getClassName()).contains("WidgetHostView")) return;
        if (n.isVisibleToUser()) {
            String pkg = icons.match(n.getText());
            if (pkg == null) pkg = icons.match(n.getContentDescription());
            if (pkg != null) {
                Rect r = new Rect();
                n.getBoundsInScreen(r);
                if (iconSized(r) && screen.contains(r.centerX(), r.centerY()) && !widget(n)) {
                    list.add(item(pkg, r));
                    return;
                }
            }
        }
        for (int i = 0; i < n.getChildCount(); i++) collect(n.getChild(i), screen, list, depth + 1);
    }

    // مستطيل الأيقونة يشمل اسمها غالباً، فنرفع المركز قليلاً
    private MotionArt.Item item(String pkg, Rect r) {
        float d = density();
        float size = Math.min(56 * d, r.width() * 0.82f);
        float y = r.height() > 76 * d ? r.exactCenterY() - 9 * d : r.exactCenterY();
        return new MotionArt.Item(r.exactCenterX(), y, size, icons.icon(pkg), pkg);
    }

    void onEvent(AccessibilityEvent e) {
        try {
            if (!prefs().getBoolean("fx_motion", true) || e.getPackageName() == null) return;
            String pkg = e.getPackageName().toString();
            int type = e.getEventType();
            if (type == AccessibilityEvent.TYPE_VIEW_CLICKED) {
                if (pkg.equals(home)) tap(e);
            } else if (type == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
                if (pkg.equals(home)) rescanSoon(450);
            } else if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                window(pkg, String.valueOf(e.getClassName()));
            }
        } catch (Throwable t) {
            DropService.lastError = "الحركات: " + t;
        }
    }

    // لمسة أيقونة: نبدأ فوراً بالأماكن المحفوظة
    private void tap(AccessibilityEvent e) {
        String pkg = icons.match(e.getContentDescription());
        for (int i = 0; pkg == null && i < e.getText().size(); i++) pkg = icons.match(e.getText().get(i));
        AccessibilityNodeInfo node = e.getSource();
        if (pkg == null || node == null || widget(node)) return;
        Rect r = new Rect();
        node.getBoundsInScreen(r);
        if (!iconSized(r)) return;
        AccessibilityNodeInfo root = homeRoot();
        if (root != null && recents(root, 0)) return;
        main.removeCallbacks(rescan);
        main.removeCallbacks(closing);
        tappedAt = SystemClock.uptimeMillis();
        MotionArt.Item sel = item(pkg, r);
        // إن لم تطابق الأماكن المحفوظة هذه اللمسة فالصفحة تغيّرت
        if (!near(page, sel)) page = scan();
        play(true, pkg, sel, page);
    }

    private String closingPkg = "";
    private int tries;

    // ننتظر لحظة لنعرف أين وصلنا. لا حركة إن لم تكن أيقونة التطبيق ظاهرة أمامنا
    private final Runnable closing = new Runnable() {
        @Override
        public void run() {
            try {
                List<MotionArt.Item> now = scan();
                if (now.size() > 2) {
                    page = now;
                    for (MotionArt.Item i : now) {
                        if (i.pkg.equals(closingPkg)) {
                            play(false, closingPkg, i, now);
                            return;
                        }
                    }
                } else if (++tries < 3) {
                    main.postDelayed(this, 90);
                }
            } catch (Throwable t) {
                DropService.lastError = "الحركات: " + t;
            }
        }
    };

    private boolean near(List<MotionArt.Item> list, MotionArt.Item a) {
        for (MotionArt.Item b : list) {
            if (b.pkg.equals(a.pkg) && Math.hypot(a.x - b.x, a.y - b.y) < a.size) return true;
        }
        return false;
    }

    private void window(String pkg, String cls) {
        if (pkg.equals(home)) {
            if (SystemClock.uptimeMillis() - tappedAt < 900) return; // أحداث تسبق فتح التطبيق
            if (!current.isEmpty() && !current.equals(home) && !cls.contains("Recents")) {
                closingPkg = current;
                tries = 0;
                main.removeCallbacks(closing);
                watch();
                main.postDelayed(closing, 160);
            }
            current = home;
            rescanSoon(700);
            return;
        }
        if (!icons.launchable(pkg)) return; // الكيبورد ولوحة الإشعارات وغيرها
        boolean activity = true;
        try {
            s.getPackageManager().getActivityInfo(new ComponentName(pkg, cls), 0);
        } catch (PackageManager.NameNotFoundException e) {
            activity = false;
        }
        // نوافذ FLUX العائمة ليست فتحاً لتطبيق
        if (!activity && (pkg.equals(s.getPackageName()) || !current.equals(home))) return;
        // لا حركة هنا: الحركة عند ضغط الأيقونة فقط
        current = pkg;
        main.removeCallbacks(rescan);
        main.removeCallbacks(closing);
    }

    void preview(boolean open) {
        Rect screen = s.getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds();
        List<MotionArt.Item> demo = icons.demo(screen.width(), screen.height(), 56 * density());
        if (demo.size() > 9) play(open, demo.get(9).pkg, demo.get(9), demo);
    }

    private void play(final boolean open, String pkg, MotionArt.Item at, List<MotionArt.Item> all) {
        KeyguardManager keys = s.getSystemService(KeyguardManager.class);
        if (keys != null && keys.isKeyguardLocked()) return;
        remove();
        final WindowManager wm = s.getSystemService(WindowManager.class);
        Rect screen = wm.getMaximumWindowMetrics().getBounds();
        if (at == null) {
            for (MotionArt.Item i : all) if (i.pkg.equals(pkg)) at = i;
        }
        if (at == null) {
            at = new MotionArt.Item(screen.width() / 2f, screen.height() / 2f, 72 * density(), icons.icon(pkg), pkg);
        }
        final MotionArt.Item sel = at;
        final List<MotionArt.Item> others = new ArrayList<>();
        for (MotionArt.Item i : all) {
            if (Math.hypot(i.x - sel.x, i.y - sel.y) > sel.size / 2) others.add(i);
        }
        final int time = SPEEDS[Math.max(0, Math.min(2, prefs().getInt("mo_speed", 1)))];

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
                art.draw(c, getWidth(), getHeight(), others, sel, t, open);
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
            watch();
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

    // أي لمسة أو سحبة جديدة توقف الحركة فوراً
    private final Runnable stop = new Runnable() {
        @Override
        public void run() {
            main.removeCallbacks(closing);
            remove();
        }
    };

    private final Runnable unwatch = new Runnable() {
        @Override
        public void run() {
            if (watcher == null) return;
            try {
                s.getSystemService(WindowManager.class).removeView(watcher);
            } catch (Exception ignored) { }
            watcher = null;
        }
    };

    private void watch() {
        main.removeCallbacks(unwatch);
        unwatch.run();
        View w = new View(s) {
            @Override
            public boolean onTouchEvent(android.view.MotionEvent e) {
                if (e.getActionMasked() == android.view.MotionEvent.ACTION_OUTSIDE) main.post(stop);
                return false;
            }
        };
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                1, 1,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT);
        p.gravity = android.view.Gravity.TOP | android.view.Gravity.LEFT;
        try {
            s.getSystemService(WindowManager.class).addView(w, p);
            watcher = w;
            main.postDelayed(unwatch, 3000);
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
