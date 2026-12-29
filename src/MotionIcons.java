package com.qatra.app;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

// أسماء التطبيقات وأيقوناتها
final class MotionIcons {
    private final Context c;
    private volatile HashMap<String, String> labels = new HashMap<>();
    private final HashMap<String, Bitmap> icons = new HashMap<>();
    private volatile long loadedAt;
    private volatile boolean loading, changed;

    MotionIcons(Context c) {
        this.c = c;
        load();
    }

    private void load() {
        loadedAt = SystemClock.uptimeMillis();
        try {
            PackageManager pm = c.getPackageManager();
            HashMap<String, String> fresh = new HashMap<>();
            for (ResolveInfo r : pm.queryIntentActivities(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
                fresh.put(MotionNames.clean(String.valueOf(r.loadLabel(pm))), r.activityInfo.packageName);
            }
            if (!fresh.equals(labels)) {
                labels = fresh;
                changed = true;
            }
        } catch (Throwable ignored) { }
    }

    boolean launchable(String pkg) {
        return labels.containsValue(pkg);
    }

    // اسم الأيقونة كما تعرضها الصفحة الرئيسية، وقد يليه عدد الإشعارات
    String match(CharSequence text) {
        return text == null ? null : MotionNames.match(text.toString(), labels);
    }

    boolean reloadIfOlder(long age) {
        if (SystemClock.uptimeMillis() - loadedAt <= age) return false;
        load();
        return true;
    }

    // التحديث الدوري في الخلفية حتى لا يوقف الرسم
    void refresh() {
        if (changed) {
            changed = false;
            icons.clear();
        }
        if (loading || SystemClock.uptimeMillis() - loadedAt <= 60000) return;
        loading = true;
        new Thread() {
            @Override
            public void run() {
                load();
                loading = false;
            }
        }.start();
    }

    Bitmap icon(String pkg) {
        Bitmap b = icons.get(pkg);
        if (b != null) return b;
        try {
            Drawable d = c.getPackageManager().getApplicationIcon(pkg);
            int size = (int) (72 * c.getResources().getDisplayMetrics().density);
            b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            d.setBounds(0, 0, size, size);
            d.draw(new Canvas(b));
            icons.put(pkg, b);
        } catch (Throwable ignored) { }
        return b;
    }

    // شبكة تجريبية من تطبيقات الهاتف للمعاينة
    List<MotionArt.Item> demo(float w, float h, float size) {
        List<MotionArt.Item> list = new ArrayList<>();
        ArrayList<String> names = new ArrayList<>(labels.values());
        for (int i = 0; i < names.size() && list.size() < 20; i++) {
            Bitmap b = icon(names.get(i));
            if (b == null) continue;
            int n = list.size();
            list.add(new MotionArt.Item(w * (0.14f + 0.24f * (n % 4)), h * (0.3f + 0.13f * (n / 4)), size, b, names.get(i)));
        }
        return list;
    }
}
