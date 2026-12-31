package com.qatra.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.widget.RemoteViews;

public class ClockWidget extends AppWidgetProvider {
    private static BroadcastReceiver ticker;

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        watch(c);
        for (int id : ids) draw(c, m, id);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, android.os.Bundle o) {
        draw(c, m, id);
    }

    @Override
    public void onEnabled(Context c) {
        watch(c);
    }

    static void draw(Context c, AppWidgetManager m, int id) {
        try {
            int lay = c.getResources().getIdentifier("widget_clock", "layout", c.getPackageName());
            int img = c.getResources().getIdentifier("clock_img", "id", c.getPackageName());
            RemoteViews v = new RemoteViews(c.getPackageName(), lay);
            android.os.Bundle o = m.getAppWidgetOptions(id);
            int wd = Math.max(120, o.getInt("appWidgetMinWidth", 250));
            int hd = Math.max(60, o.getInt("appWidgetMaxHeight", 118));
            int H = Math.max(220, Math.min(560, 720 * hd / wd));
            v.setImageViewBitmap(img, ClockArt.render(c, 720, H));
            Intent open = new Intent(c, MainActivity.class);
            v.setOnClickPendingIntent(img, PendingIntent.getActivity(c, 0, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            m.updateAppWidget(id, v);
        } catch (Throwable t) {
            // لا نترك الويدجت يسقط بسبب خطأ رسم
        }
    }

    static void updateAll(Context c) {
        Glass.updateAll(c);
        SearchWidget.updateAll(c);
        BallWidget.updateAll(c);
        MistWidget.refresh(c, false);
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            int[] ids = m.getAppWidgetIds(new ComponentName(c, ClockWidget.class));
            for (int id : ids) draw(c, m, id);
        } catch (Throwable t) { }
    }

    // تحديث كل دقيقة ما دامت عملية FLUX حية (تبقى حية بخدمة إمكانية الوصول)
    static synchronized void watch(Context c) {
        if (ticker != null) return;
        final Context app = c.getApplicationContext();
        ticker = new BroadcastReceiver() {
            @Override
            public void onReceive(Context ctx, Intent i) {
                // والشاشة مطفأة لا أحد يرى الويدجت: نحدّثه عند إضاءتها
                if (!app.getSystemService(android.os.PowerManager.class).isInteractive()) return;
                updateAll(app);
            }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        f.addAction(Intent.ACTION_DATE_CHANGED);
        f.addAction(Intent.ACTION_SCREEN_ON);
        app.registerReceiver(ticker, f);
        Glass.watch(app);
    }
}
