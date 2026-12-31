package com.qatra.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.widget.RemoteViews;

import java.util.HashMap;

// الودجات الضبابية الستة: صورة واحدة لكل ودجت ، ولا تُعاد إلا إن تغيّر ما تعرضه
public class MistWidget extends AppWidgetProvider {
    static final int WEEK = 0, OVERLAP = 1, STACK = 2, CAPSULE = 3, DISC = 4, ARC = 5;
    static final Class<?>[] TYPES = {Week.class, Overlap.class, Stack.class, Capsule.class, Disc.class, Arc.class};
    static final String[] NAMES = {"شريط الأسبوع وتقدّم اليوم", "بطاقة اليوم المتداخلة", "الأرقام المكدّسة",
            "كبسولة الساعة", "قرص التاريخ", "قوس التقدّم"};
    // ما رُسم آخر مرة لكل ودجت
    private static final HashMap<Integer, String> DRAWN = new HashMap<Integer, String>();

    public static class Week extends MistWidget { }
    public static class Overlap extends MistWidget { }
    public static class Stack extends MistWidget { }
    public static class Capsule extends MistWidget { }
    public static class Disc extends MistWidget { }
    public static class Arc extends MistWidget { }

    private int type() {
        for (int i = 0; i < TYPES.length; i++) if (TYPES[i] == getClass()) return i;
        return -1;
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        ClockWidget.watch(c);
        int type = type();
        if (type >= 0) for (int id : ids) draw(c, m, id, type, true);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) {
        int type = type();
        if (type >= 0) draw(c, m, id, type, true);
    }

    @Override
    public void onDeleted(Context c, int[] ids) {
        synchronized (DRAWN) {
            for (int id : ids) DRAWN.remove(id);
        }
    }

    // force: عند تغيّر الإعدادات ؛ وإلا يُرسم فقط ما تغيّر (الدقيقة أو اليوم أو البطارية)
    static void refresh(Context c, boolean force) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            for (int type = 0; type < TYPES.length; type++) {
                for (int id : m.getAppWidgetIds(new ComponentName(c, TYPES[type]))) draw(c, m, id, type, force);
            }
        } catch (Throwable ignored) { }
    }

    private static void draw(Context c, AppWidgetManager m, int id, int type, boolean force) {
        try {
            Bundle o = m.getAppWidgetOptions(id);
            int wd = o.getInt("appWidgetMinWidth", 0);
            int hd = o.getInt("appWidgetMaxHeight", 0);
            int[] size = MistArt.size(c, type, wd, hd);
            String key = MistArt.state(c, type) + "|" + size[0] + "x" + size[1];
            synchronized (DRAWN) {
                if (!force && key.equals(DRAWN.get(id))) return;
            }
            RemoteViews v = new RemoteViews(c.getPackageName(), Glass.id(c, "widget_glass", "layout"));
            int img = Glass.id(c, "g_img", "id");
            v.setImageViewBitmap(img, MistArt.render(c, type, size[0], size[1]));
            Intent open = type == STACK || type == CAPSULE ? new Intent(AlarmClock.ACTION_SHOW_ALARMS)
                    : new Intent(c, WidgetsActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            v.setOnClickPendingIntent(img, PendingIntent.getActivity(c, 60 + type, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            m.updateAppWidget(id, v);
            synchronized (DRAWN) {
                DRAWN.put(id, key);
            }
        } catch (Throwable t) {
            DropService.lastError = "الضباب: " + t;
        }
    }
}
