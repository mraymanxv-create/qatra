package com.qatra.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.widget.RemoteViews;

// ويدجات الزجاج الستة
public class Glass extends AppWidgetProvider {
    static final int DIGITAL = 0, ANALOG = 1, WEATHER = 2, BATTERY = 3, MUSIC = 4, DATE = 5;
    static final Class<?>[] TYPES = {Digital.class, Analog.class, Weather.class, Battery.class, Music.class, Date.class};
    static final String[] NAMES = {"الساعة الرقمية", "ساعة العقارب", "الطقس", "البطارية", "الموسيقى", "التاريخ"};
    private static BroadcastReceiver power;
    private static int lastPower = -1;

    public static class Digital extends Glass { }
    public static class Analog extends Glass { }
    public static class Battery extends Glass { }
    public static class Date extends Glass { }

    public static class Weather extends Glass {
        @Override
        public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
            super.onUpdate(c, m, ids);
            // نبقي العملية حية حتى يصل الطقس
            final PendingResult wait = goAsync();
            WeatherData.fetch(c, false, new Runnable() {
                @Override
                public void run() {
                    if (wait != null) wait.finish();
                }
            });
        }
    }

    public static class Music extends Glass {
        @Override
        public void onReceive(Context c, Intent i) {
            String a = i.getAction();
            if (a != null && a.startsWith("flux.music.")) {
                MusicData.press(c, a.substring(11));
                return;
            }
            super.onReceive(c, i);
        }
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        ClockWidget.watch(c);
        watch(c);
        for (int type = 0; type < TYPES.length; type++) {
            if (TYPES[type] == getClass()) for (int id : ids) draw(c, m, id, type);
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) {
        for (int type = 0; type < TYPES.length; type++) {
            if (TYPES[type] == getClass()) draw(c, m, id, type);
        }
    }

    static int id(Context c, String name, String kind) {
        return c.getResources().getIdentifier(name, kind, c.getPackageName());
    }

    static int[] placed(Context c, int type) {
        try {
            return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, TYPES[type]));
        } catch (Throwable t) {
            return new int[0];
        }
    }

    static void update(Context c, int type) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int id : placed(c, type)) draw(c, m, id, type);
    }

    static void updateAll(Context c) {
        try {
            for (int type = 0; type < TYPES.length; type++) update(c, type);
            if (placed(c, WEATHER).length > 0) WeatherData.fetch(c, false, null);
        } catch (Throwable ignored) { }
    }

    // البطارية تتحدث فور تغير النسبة أو وصل الشاحن
    static synchronized void watch(Context c) {
        if (power != null) return;
        power = new BroadcastReceiver() {
            @Override
            public void onReceive(Context ctx, Intent i) {
                if (!ctx.getSystemService(android.os.PowerManager.class).isInteractive()) return;
                int now = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 10 + i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
                if (now != lastPower) {
                    lastPower = now;
                    update(ctx.getApplicationContext(), BATTERY);
                    MistWidget.refresh(ctx.getApplicationContext(), false);
                }
            }
        };
        c.getApplicationContext().registerReceiver(power, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    }

    private static PendingIntent open(Context c, int code, Intent i) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(c, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void draw(Context c, AppWidgetManager m, int wid, int type) {
        try {
            String layout = type == ANALOG ? "widget_analog" : type == MUSIC ? "widget_music" : "widget_glass";
            RemoteViews v = new RemoteViews(c.getPackageName(), id(c, layout, "layout"));
            int img = id(c, "g_img", "id");
            v.setImageViewBitmap(img, GlassArt.render(c, type, false));
            if (type == DIGITAL || type == ANALOG) {
                v.setOnClickPendingIntent(img, open(c, 40, new Intent(AlarmClock.ACTION_SHOW_ALARMS)));
            } else if (type == WEATHER) {
                v.setOnClickPendingIntent(img, open(c, 41, new Intent(c, PlaceActivity.class)));
            } else if (type == BATTERY) {
                v.setOnClickPendingIntent(img, open(c, 42, new Intent(Intent.ACTION_POWER_USAGE_SUMMARY)));
            } else if (type == DATE) {
                Intent cal = new Intent(Intent.ACTION_VIEW, Uri.parse("content://com.android.calendar/time/" + System.currentTimeMillis()));
                v.setOnClickPendingIntent(img, open(c, 43, cal));
            } else {
                if (!MusicData.allowed(c)) {
                    PendingIntent ask = open(c, 44, new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
                    v.setOnClickPendingIntent(img, ask);
                    for (String k : new String[]{"prev", "play", "next"}) v.setOnClickPendingIntent(id(c, "g_" + k, "id"), ask);
                    v.setOnClickPendingIntent(id(c, "g_top", "id"), ask);
                } else {
                    v.setOnClickPendingIntent(id(c, "g_top", "id"), button(c, "open", 45));
                    v.setOnClickPendingIntent(id(c, "g_prev", "id"), button(c, "prev", 46));
                    v.setOnClickPendingIntent(id(c, "g_play", "id"), button(c, "play", 47));
                    v.setOnClickPendingIntent(id(c, "g_next", "id"), button(c, "next", 48));
                }
            }
            m.updateAppWidget(wid, v);
        } catch (Throwable t) {
            DropService.lastError = "الويدجت: " + t;
        }
    }

    private static PendingIntent button(Context c, String what, int code) {
        Intent i = new Intent(c, Music.class).setAction("flux.music." + what);
        return PendingIntent.getBroadcast(c, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
