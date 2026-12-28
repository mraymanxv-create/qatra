package com.qatra.app;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.telecom.TelecomManager;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;

// يطفئ «نافذة الإشعار المنبثقة» لكل تطبيق: يقرأ العلامة أولاً ولا يضغطها إلا إن كانت مشغّلة
final class PopupCloser {
    // عنوان الخانة كما يظهر في صفحة إشعارات التطبيق، بعدة لغات
    private static final String[] LABELS = {
            "نافذة الإشعار المنبثقة", "نافذة الإشعارات المنبثقة",
            "notification pop-up", "pop-up notification", "pop-up", "pop-ups", "show as pop-up",
            "fenêtre contextuelle", "notification contextuelle"};
    // إطفاء المنبثقة يمنع شاشة الرد والهاتف مقفل، فلا نلمس تطبيقات الاتصال
    private static final String[] CALLERS = {
            "com.whatsapp", "com.whatsapp.w4b", "com.facebook.orca", "com.facebook.katana", "com.instagram.android",
            "org.telegram.messenger", "com.snapchat.android", "org.thoughtcrime.securesms", "com.viber.voip",
            "com.imo.android.imoim", "com.google.android.apps.tachyon", "com.discord", "com.skype.raider",
            "us.zoom.videomeetings", "com.microsoft.teams"};
    // لا نلمسها: الهاتف والمنبه
    private static final String[] KEEP = {
            "com.samsung.android.dialer", "com.samsung.android.incallui", "com.google.android.dialer",
            "com.android.phone", "com.android.server.telecom",
            "com.sec.android.app.clockpackage", "com.google.android.deskclock", "com.android.deskclock"};
    private static final String[] COMMON = {
            "com.whatsapp", "com.whatsapp.w4b", "com.facebook.orca", "com.facebook.katana", "com.instagram.android",
            "org.telegram.messenger", "com.snapchat.android", "com.zhiliaoapp.musically",
            "com.google.android.youtube", "com.google.android.gm", "com.samsung.android.messaging"};

    static PopupCloser running;

    private final DropService s;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ArrayList<String> queue = new ArrayList<String>();
    private TextView badge;
    private int at = -1, closed = 0, already = 0;
    private final StringBuilder missed = new StringBuilder();
    private final StringBuilder kept = new StringBuilder();
    private String seenOnPage = "";
    private boolean stopped, blocked;

    private PopupCloser(DropService service) {
        s = service;
    }

    static void start(DropService service) {
        if (running != null) return;
        running = new PopupCloser(service);
        running.begin();
    }

    private void begin() {
        PackageManager pm = s.getPackageManager();
        Set<String> all = new LinkedHashSet<String>(Store.sp(s).getStringSet("apps", new LinkedHashSet<String>()));
        for (String c : COMMON) all.add(c);
        String dialer = null;
        try {
            dialer = s.getSystemService(TelecomManager.class).getDefaultDialerPackage();
        } catch (Throwable ignored) { }
        for (String pkg : all) {
            if (pkg.equals(s.getPackageName()) || pkg.equals(dialer) || has(KEEP, pkg)) continue;
            if (pm.getLaunchIntentForPackage(pkg) != null && calls(pm, pkg)) {
                if (kept.length() > 0) kept.append("، ");
                kept.append(name(pkg));
                continue;
            }
            if (pm.getLaunchIntentForPackage(pkg) != null) queue.add(pkg);
        }
        showBadge();
        next();
    }

    // تطبيق معروف بالمكالمات، أو يطلب عرض شاشة كاملة أو إدارة المكالمات
    private static boolean calls(PackageManager pm, String pkg) {
        if (has(CALLERS, pkg)) return true;
        try {
            String[] asked = pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS).requestedPermissions;
            if (asked == null) return false;
            for (String a : asked) {
                if ("android.permission.USE_FULL_SCREEN_INTENT".equals(a)
                        || "android.permission.MANAGE_OWN_CALLS".equals(a)) return true;
            }
        } catch (PackageManager.NameNotFoundException ignored) { }
        return false;
    }

    private static boolean has(String[] list, String v) {
        for (String x : list) if (x.equals(v)) return true;
        return false;
    }

    private void next() {
        if (stopped) return;
        PowerManager power = s.getSystemService(PowerManager.class);
        at++;
        if (at >= queue.size() || !power.isInteractive()) {
            finish(at >= queue.size() ? "انتهى" : "توقف لأن الشاشة انطفأت");
            return;
        }
        String pkg = queue.get(at);
        badge.setText("إيقاف المنبثقات  " + (at + 1) + "/" + queue.size() + "\nالمس هنا للإيقاف");
        try {
            s.startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        } catch (Throwable t) {
            miss(pkg);
            next();
            return;
        }
        later(800, pkg, 0);
    }

    private void later(int ms, final String pkg, final int tries) {
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!stopped) look(pkg, tries);
            }
        }, ms);
    }

    private String name(String pkg) {
        try {
            PackageManager pm = s.getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            return pkg;
        }
    }

    private static String clean(CharSequence t) {
        if (t == null) return "";
        return t.toString().replaceAll("[\\u200e\\u200f\\u202a-\\u202e\\u2066-\\u2069]", "")
                .replaceAll("\\s+", " ").trim().toLowerCase(java.util.Locale.ROOT);
    }

    private void walk(AccessibilityNodeInfo n, ArrayList<AccessibilityNodeInfo> out, int depth) {
        if (n == null || depth > 30 || out.size() > 600) return;
        out.add(n);
        for (int i = 0; i < n.getChildCount(); i++) walk(n.getChild(i), out, depth + 1);
    }

    // الخانة التي تخص العنوان: أقرب أب فيه خانة اختيار واحدة فقط
    private AccessibilityNodeInfo boxOf(AccessibilityNodeInfo label) {
        AccessibilityNodeInfo n = label;
        for (int up = 0; up < 4 && n != null; up++, n = n.getParent()) {
            ArrayList<AccessibilityNodeInfo> inside = new ArrayList<AccessibilityNodeInfo>();
            walk(n, inside, 0);
            AccessibilityNodeInfo found = null;
            int count = 0;
            for (AccessibilityNodeInfo x : inside) {
                if (x.isCheckable()) {
                    found = x;
                    count++;
                }
            }
            if (count == 1) return found;
            if (count > 1) return null; // عدة خانات: لا نخمّن
        }
        return null;
    }

    // يعيد خانة المنبثقة في صفحة هذا التطبيق أو null
    private AccessibilityNodeInfo find(String pkg) {
        blocked = false;
        AccessibilityNodeInfo root = s.getRootInActiveWindow();
        if (root == null || !String.valueOf(root.getPackageName()).contains("settings")) return null;
        ArrayList<AccessibilityNodeInfo> all = new ArrayList<AccessibilityNodeInfo>();
        walk(root, all, 0);
        String app = clean(name(pkg));
        boolean rightPage = false;
        AccessibilityNodeInfo label = null;
        StringBuilder seen = new StringBuilder();
        for (AccessibilityNodeInfo n : all) {
            String text = clean(n.getText()), desc = clean(n.getContentDescription());
            if (text.equals(app) || desc.equals(app)) rightPage = true;
            if (label == null && (has(LABELS, text) || has(LABELS, desc))) label = n;
            if (seen.length() < 900 && (!text.isEmpty() || !desc.isEmpty() || n.isCheckable())) {
                seen.append(n.getClassName()).append(n.isCheckable() ? (n.isChecked() ? " [✓] " : " [ ] ") : " ")
                        .append(text.isEmpty() ? desc : text).append('\n');
            }
        }
        seenOnPage = seen.toString();
        if (!rightPage) return null;
        int switches = 0, off = 0;
        for (AccessibilityNodeInfo n : all) {
            if (!n.isCheckable()) continue;
            switches++;
            if (!n.isChecked()) off++;
        }
        // صفحة فيها مفتاح «السماح بالإشعارات» وحده وهو مطفأ
        blocked = label == null && switches == 1 && off == 1;
        if (label != null) return boxOf(label);
        // بعض الإصدارات تضع العنوان في وصف الخانة نفسها
        for (AccessibilityNodeInfo n : all) {
            if (!n.isCheckable()) continue;
            String desc = clean(n.getContentDescription());
            for (String l : LABELS) if (desc.startsWith(l)) return n;
        }
        return null;
    }

    private void look(final String pkg, int tries) {
        final AccessibilityNodeInfo box = find(pkg);
        if (box == null) {
            // إشعارات التطبيق محظورة كلها: لا منبثقة أصلاً
            if (tries >= 3 && blocked) {
                already++;
                next();
                return;
            }
            if (tries < 8) later(300, pkg, tries + 1);
            else {
                miss(pkg);
                next();
            }
            return;
        }
        if (!box.isChecked() || !box.isEnabled()) {
            already++;
            next();
            return;
        }
        AccessibilityNodeInfo c = box;
        for (int up = 0; up < 3 && c != null && !c.isClickable(); up++) c = c.getParent();
        if (c == null || !c.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            miss(pkg);
            next();
            return;
        }
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (stopped) return;
                AccessibilityNodeInfo after = find(pkg);
                if (after != null && !after.isChecked()) closed++;
                else miss(pkg);
                next();
            }
        }, 600);
    }

    private void miss(String pkg) {
        if (missed.length() > 0) missed.append("، ");
        missed.append(name(pkg));
        // تفاصيل أول صفحة لم نفهمها، لإرسالها إلى المطور
        if (Store.sp(s).getString("popup_debug", "").isEmpty()) {
            Store.sp(s).edit().putString("popup_debug", name(pkg) + "\n" + seenOnPage).apply();
        }
    }

    private void showBadge() {
        Store.sp(s).edit().remove("popup_debug").remove("popup_result").apply();
        badge = new TextView(s);
        badge.setTextColor(Color.WHITE);
        badge.setTextSize(15);
        badge.setGravity(Gravity.CENTER);
        badge.setPadding(Ui.dp(s, 22), Ui.dp(s, 12), Ui.dp(s, 22), Ui.dp(s, 12));
        badge.setBackground(Ui.glass(s, 0xF0150F3A, 0xFFB9A2FF, 26));
        badge.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish("أوقفته أنت");
            }
        });
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(-2, -2,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        p.y = Ui.dp(s, 70);
        try {
            s.getSystemService(WindowManager.class).addView(badge, p);
        } catch (Throwable t) {
            DropService.lastError = "المنبثقات: " + t;
        }
    }

    void finish(String why) {
        if (stopped) return;
        stopped = true;
        running = null;
        main.removeCallbacksAndMessages(null);
        try {
            s.getSystemService(WindowManager.class).removeView(badge);
        } catch (Throwable ignored) { }
        String result = why + " · أُطفئت " + closed + " · كانت مطفأة " + already
                + (missed.length() == 0 ? "" : "\nلم أتعرف على: " + missed)
                + (kept.length() == 0 ? "" : "\nتُركت مشغّلة لأجل المكالمات أو المنبه: " + kept);
        Store.sp(s).edit().putString("popup_result", result).apply();
        try {
            s.startActivity(new Intent(s, NotifActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        } catch (Throwable ignored) { }
    }
}
