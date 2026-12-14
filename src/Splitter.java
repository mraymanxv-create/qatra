package com.qatra.app;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// تقسيم الشاشة كما تفعله بيدك: التطبيقات الأخيرة ثم أيقونة التطبيق ثم «الشاشة المنقسمة»
final class Splitter {
    private static final String[] SPLIT = {"split screen", "split-screen", "الشاشة المنقسمة", "الشاشة المقسمة",
            "تقسيم الشاشة", "شاشة منقسمة", "écran partagé", "écran fractionné"};

    private final AccessibilityService s;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final float d;
    private boolean busy = false;

    Splitter(AccessibilityService service) {
        s = service;
        d = service.getResources().getDisplayMetrics().density;
    }

    private interface Step {
        boolean tryNow();
    }

    private void say(String text) {
        Toast.makeText(s, text, Toast.LENGTH_LONG).show();
    }

    // نعيد المحاولة كل 300 مللي ثانية حتى تظهر الشاشة المطلوبة
    private void retry(final Step step, final int left, final Runnable failed) {
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                try {
                    if (step.tryNow()) return;
                    if (left > 0) retry(step, left - 1, failed);
                    else failed.run();
                } catch (Throwable t) {
                    DropService.lastError = "تقسيم: " + t;
                    busy = false;
                }
            }
        }, 300);
    }

    private String label(String pkg) {
        try {
            PackageManager pm = s.getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    // second = null يعني: قسّم التطبيق الحالي فقط
    void split(String pkg, final String second) {
        if (busy) return;
        final String name = label(pkg);
        if (name.isEmpty() || s.getPackageManager().getLaunchIntentForPackage(pkg) == null) {
            say("افتح تطبيقاً أولاً ثم اضغط تقسيم");
            return;
        }
        busy = true;
        twoFingers();
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!isSplit()) viaRecents(name, second);
                else if (second == null) busy = false;
                else openSecond(second);
            }
        }, 1500);
    }

    // حركة سامسونج: سحب بإصبعين من شريط الأسفل إلى الأعلى
    private void twoFingers() {
        Rect screen = s.getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds();
        GestureDescription.Builder gesture = new GestureDescription.Builder();
        for (float x : new float[]{0.4f, 0.6f}) {
            Path path = new Path();
            path.moveTo(screen.width() * x, screen.height() - 3);
            path.lineTo(screen.width() * x, screen.height() * 0.5f);
            gesture.addStroke(new GestureDescription.StrokeDescription(path, 0, 300));
        }
        s.dispatchGesture(gesture.build(), null, null);
    }

    // هل انقسمت الشاشة؟ يظهر فاصل، أو تصبح نافذة التطبيق أقصر من الشاشة
    private boolean isSplit() {
        int height = s.getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds().height();
        for (AccessibilityWindowInfo w : s.getWindows()) {
            if (w.getType() == AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER) return true;
            if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            Rect r = new Rect();
            w.getBoundsInScreen(r);
            if (r.height() > height * 0.25f && r.height() < height * 0.65f) return true;
        }
        return false;
    }

    // الطريقة الاحتياطية عبر التطبيقات الأخيرة
    private void viaRecents(final String name, final String second) {
        s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS);
        retry(new Step() {
            @Override
            public boolean tryNow() {
                AccessibilityNodeInfo icon = icon(name);
                if (icon == null) return false;
                press(icon);
                chooseSplit(second);
                return true;
            }
        }, 3, new Runnable() {
            @Override
            public void run() {
                tapIconPlace();
                chooseSplit(second);
            }
        });
    }

    // مكان أيقونة التطبيق فوق البطاقة في التطبيقات الأخيرة بسامسونج
    private void tapIconPlace() {
        Rect screen = s.getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds();
        tap(screen.width() * 0.5f, screen.height() * 0.172f);
    }

    private void tap(float x, float y) {
        Path path = new Path();
        path.moveTo(x, y);
        s.dispatchGesture(new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, 60)).build(), null, null);
    }

    private void chooseSplit(final String second) {
        retry(new Step() {
            @Override
            public boolean tryNow() {
                for (AccessibilityNodeInfo n : nodes()) {
                    String t = words(n);
                    for (String k : SPLIT) {
                        if (t.contains(k)) {
                            press(n);
                            if (second == null) busy = false;
                            else openSecond(second);
                            return true;
                        }
                    }
                }
                return false;
            }
        }, 8, new Runnable() {
            @Override
            public void run() {
                busy = false;
                say("توقفت عند المرحلة 2: اختر الشاشة المنقسمة وأرسل صورة للقائمة");
            }
        });
    }

    private void openSecond(final String pkg) {
        final String name = label(pkg);
        retry(new Step() {
            @Override
            public boolean tryNow() {
                AccessibilityNodeInfo icon = icon(name);
                if (icon == null) return false;
                press(icon);
                busy = false;
                return true;
            }
        }, 6, new Runnable() {
            @Override
            public void run() {
                busy = false;
                Intent i = s.getPackageManager().getLaunchIntentForPackage(pkg);
                if (i == null) return;
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT);
                s.startActivity(i);
            }
        });
    }

    private List<AccessibilityNodeInfo> nodes() {
        List<AccessibilityNodeInfo> out = new ArrayList<>();
        for (AccessibilityWindowInfo w : s.getWindows()) walk(w.getRoot(), out, 0);
        return out;
    }

    private void walk(AccessibilityNodeInfo n, List<AccessibilityNodeInfo> out, int depth) {
        if (n == null || depth > 40 || out.size() > 1500) return;
        if (n.isVisibleToUser() && !s.getPackageName().contentEquals(String.valueOf(n.getPackageName()))) out.add(n);
        for (int i = 0; i < n.getChildCount(); i++) walk(n.getChild(i), out, depth + 1);
    }

    private static String words(AccessibilityNodeInfo n) {
        return (n.getText() + " " + n.getContentDescription()).toLowerCase(Locale.ROOT);
    }

    // أيقونة صغيرة تحمل اسم التطبيق (وليست بطاقة المعاينة الكبيرة)
    private AccessibilityNodeInfo icon(String name) {
        String wanted = name.toLowerCase(Locale.ROOT);
        for (AccessibilityNodeInfo n : nodes()) {
            if (!words(n).contains(wanted)) continue;
            Rect r = new Rect();
            n.getBoundsInScreen(r);
            if (r.width() > 0 && r.width() <= 140 * d && r.height() <= 140 * d) return n;
        }
        return null;
    }

    private void press(AccessibilityNodeInfo n) {
        if (n.isClickable() && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return;
        Rect r = new Rect();
        n.getBoundsInScreen(r);
        tap(r.centerX(), r.centerY());
    }
}
