package com.qatra.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.widget.RemoteViews;

// ويدجت الكائن: كرة زجاجية (1×1) أو كرة مع الحصة التالية (2×1)، تفتح الشاشة الزجاجية عند الضغط
public class BallWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) draw(c, m, id);
    }

    static void updateAll(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            int[] ids = m.getAppWidgetIds(new ComponentName(c, BallWidget.class));
            for (int id : ids) draw(c, m, id);
        } catch (Throwable t) { }
    }

    static void draw(Context c, AppWidgetManager m, int id) {
        try {
            int lay = c.getResources().getIdentifier("widget_ball", "layout", c.getPackageName());
            int img = c.getResources().getIdentifier("ball_img", "id", c.getPackageName());
            RemoteViews v = new RemoteViews(c.getPackageName(), lay);
            Bitmap bmp = Store.shape(c) == 1 ? BallArt.renderWide(c) : BallArt.render(400);
            v.setImageViewBitmap(img, bmp);
            Intent open = new Intent(c, PanelActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            // قابل للتعبئة حتى يضع الـ launcher مكان الكرة على الشاشة داخل الـ Intent
            v.setOnClickPendingIntent(img, PendingIntent.getActivity(c, 7, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE));
            m.updateAppWidget(id, v);
        } catch (Throwable t) {
            DropService.lastError = "كائن: " + t;
        }
    }
}
