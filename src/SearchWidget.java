package com.qatra.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

public class SearchWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) draw(c, m, id);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, android.os.Bundle o) {
        draw(c, m, id);
    }

    private static PendingIntent go(Context c, int code, Intent i) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(c, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static Intent app(Context c, String pkg, Intent fallback) {
        Intent i = pkg == null || pkg.isEmpty() ? null : c.getPackageManager().getLaunchIntentForPackage(pkg);
        return i != null ? i : fallback;
    }

    // الجهة اليسرى: التطبيق المختار ، وإلا Gemini إن وُجد ، وإلا FLUX
    static Intent leftIntent(Context c) {
        String sel = c.getSharedPreferences("qatra", 0).getString("s_la", "");
        Intent i = app(c, sel, null);
        if (i == null) i = app(c, SearchArt.GEMINI, null);
        return i != null ? i : new Intent(c, MainActivity.class);
    }

    static Intent rightIntent(Context c) {
        String sel = c.getSharedPreferences("qatra", 0).getString("s_ra", "");
        Intent i = app(c, sel, null);
        if (i == null) i = app(c, SearchArt.GOOGLE, null);
        return i != null ? i : new Intent(Intent.ACTION_WEB_SEARCH);
    }

    static void draw(Context c, AppWidgetManager m, int id) {
        try {
            String pk = c.getPackageName();
            int lay = c.getResources().getIdentifier("widget_search", "layout", pk);
            RemoteViews v = new RemoteViews(pk, lay);
            android.os.Bundle o = m.getAppWidgetOptions(id);
            int wd = Math.max(120, o.getInt("appWidgetMinWidth", 250));
            int hd = Math.max(40, o.getInt("appWidgetMaxHeight", 56));
            int H = Math.max(90, Math.min(220, 720 * hd / wd));
            v.setImageViewBitmap(c.getResources().getIdentifier("search_img", "id", pk), SearchArt.render(c, 720, H));
            // يسار: Gemini ، وسط: بحث ، يمين: تطبيق Google
            v.setOnClickPendingIntent(c.getResources().getIdentifier("zone_left", "id", pk),
                    go(c, 11, leftIntent(c)));
            v.setOnClickPendingIntent(c.getResources().getIdentifier("zone_mid", "id", pk),
                    go(c, 12, new Intent(Intent.ACTION_WEB_SEARCH)));
            v.setOnClickPendingIntent(c.getResources().getIdentifier("zone_right", "id", pk),
                    go(c, 13, rightIntent(c)));
            m.updateAppWidget(id, v);
        } catch (Throwable t) { }
    }

    static void updateAll(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            for (int id : m.getAppWidgetIds(new ComponentName(c, SearchWidget.class))) draw(c, m, id);
        } catch (Throwable t) { }
    }
}
