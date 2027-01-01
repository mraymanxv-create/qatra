package com.qatra.app;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;

public class Listener extends NotificationListenerService {
    private final HashMap<String, String> shown = new HashMap<>();
    private String callKey;

    @Override
    public void onListenerConnected() {
        instance = this;
        ClockWidget.watch(this);
        MusicData.listen(this);
    }

    private static Listener instance;

    @Override
    public void onListenerDisconnected() {
        instance = null;
    }

    // هل لتطبيق آخر نشاط يظهر في Now Bar: وسائط أو مؤقت أو مكالمة أو ملاحة أو تقدّم؟
    static boolean busy() {
        Listener l = instance;
        if (l == null) return false;
        try {
            for (StatusBarNotification s : l.getActiveNotifications()) {
                Notification n = s.getNotification();
                if (l.getPackageName().equals(s.getPackageName())) continue;
                if (n.extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return true;
                if (!s.isOngoing()) continue;
                String kind = String.valueOf(n.category);
                if (kind.equals(Notification.CATEGORY_CALL) || kind.equals(Notification.CATEGORY_TRANSPORT)
                        || kind.equals(Notification.CATEGORY_NAVIGATION) || kind.equals(Notification.CATEGORY_PROGRESS)
                        || kind.equals(Notification.CATEGORY_STOPWATCH) || kind.equals(Notification.CATEGORY_ALARM)
                        // عدّاد الوقت وحده لا يكفي إن كان إشعار خدمة خلفية (VPN ومثيلاتها)
                        || (n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)
                                && !kind.equals(Notification.CATEGORY_SERVICE) && !kind.equals(Notification.CATEGORY_STATUS))
                        || n.extras.getBoolean("android.requestPromotedOngoing")
                        || n.extras.containsKey("android.ongoingActivityNoti.style")) return true;
            }
        } catch (Throwable ignored) { }
        return false;
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        if (sbn == null) return;
        shown.remove(sbn.getKey());
        if (sbn.getKey().equals(callKey)) {
            callKey = null;
            if (DropService.instance != null) DropService.instance.hideCall();
        }
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || getPackageName().equals(sbn.getPackageName())) return;
        Notification n = sbn.getNotification();
        if (n != null && Notification.CATEGORY_CALL.equals(n.category)) {
            call(sbn, n);
            return;
        }
        if (sbn.isOngoing()) return;
        if (n != null && noise(sbn, n)) return;
        if (n == null || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        CharSequence t = n.extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence x = n.extras.getCharSequence(Notification.EXTRA_TEXT);
        if (t == null && x == null) return;
        String title = t == null ? "" : t.toString();
        String text = x == null ? "" : x.toString();

        // لا نعرض إشعاراً قديماً أعاد التطبيق إرساله
        String sign = title + "|" + text + "|" + n.when;
        if (sign.equals(shown.get(sbn.getKey()))) return;
        shown.put(sbn.getKey(), sign);
        remember(sbn.getPackageName());

        DropService drop = DropService.instance;
        if (drop == null || !getSharedPreferences("qatra", MODE_PRIVATE).getBoolean("fx_notif", true)) return;
        drop.show(new Note(sbn.getPackageName(), appName(sbn.getPackageName()), title, text, picture(n, sbn.getPackageName()), n.contentIntent));
    }

    // مكالمة واردة: قطرة تبقى حتى يُردّ على المكالمة أو تنتهي
    private void call(StatusBarNotification sbn, Notification n) {
        DropService drop = DropService.instance;
        if (n.fullScreenIntent == null) {
            // المكالمة بدأت أو انتهت: نخفي القطرة
            if (sbn.getKey().equals(callKey)) {
                callKey = null;
                if (drop != null) drop.hideCall();
            }
            return;
        }
        if (drop == null || !getSharedPreferences("qatra", MODE_PRIVATE).getBoolean("fx_notif", true)) return;
        CharSequence t = n.extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence x = n.extras.getCharSequence(Notification.EXTRA_TEXT);
        String who = t != null && t.length() > 0 ? t.toString() : (x == null ? "" : x.toString());
        if (who.length() == 0) who = "مكالمة واردة";
        callKey = sbn.getKey();
        PendingIntent open = n.contentIntent != null ? n.contentIntent : n.fullScreenIntent;
        drop.show(new Note(sbn.getPackageName(), "الهاتف", who, "مكالمة واردة", Art.phone(160), open, 45000, true));
    }

    // ما لا يستحق القطرة: تقدم ، خدمات ، رسائل «جارٍ الإرسال» ، وإشعارات النظام الصامتة
    private boolean noise(StatusBarNotification sbn, Notification n) {
        String kind = String.valueOf(n.category);
        if (Notification.CATEGORY_PROGRESS.equals(kind) || Notification.CATEGORY_SERVICE.equals(kind)
                || Notification.CATEGORY_TRANSPORT.equals(kind) || Notification.CATEGORY_STATUS.equals(kind)) return true;
        if (n.extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0) > 0
                || n.extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)) return true;
        String pkg = sbn.getPackageName();
        if (pkg.equals("android") || pkg.equals("com.android.systemui")) return true;
        String words = String.valueOf(n.extras.getCharSequence(Notification.EXTRA_TITLE)) + " "
                + n.extras.getCharSequence(Notification.EXTRA_TEXT);
        for (String w : new String[]{"جارٍ إرسال", "جار إرسال", "جاري إرسال", "جاهز للإرسال", "التحقق من وجود رسائل",
                "Sending message", "Checking for new messages", "Envoi en cours", "Recherche de nouveaux messages"}) {
            if (words.contains(w)) return true;
        }
        try {
            Ranking r = new Ranking();
            if (getCurrentRanking().getRanking(sbn.getKey(), r)
                    && r.getImportance() < android.app.NotificationManager.IMPORTANCE_DEFAULT) return true;
        } catch (Throwable ignored) { }
        return false;
    }

    private void remember(String pkg) {
        SharedPreferences prefs = getSharedPreferences("qatra", MODE_PRIVATE);
        Set<String> apps = new HashSet<>(prefs.getStringSet("apps", new HashSet<String>()));
        if (apps.add(pkg)) prefs.edit().putStringSet("apps", apps).apply();
    }

    private String appName(String pkg) {
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            return "إشعار";
        }
    }

    private Bitmap picture(Notification n, String pkg) {
        try {
            Icon icon = n.getLargeIcon();
            Drawable d = icon != null ? icon.loadDrawable(this) : getPackageManager().getApplicationIcon(pkg);
            if (d == null) return null;
            Bitmap b = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888);
            d.setBounds(0, 0, 160, 160);
            d.draw(new Canvas(b));
            return b;
        } catch (Exception e) {
            return null;
        }
    }
}
