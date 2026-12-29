package com.qatra.app;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class WidgetsActivity extends Activity {
    private ImageView prev, prev2;
    private ImageView[] glass;

    private void paintGlass() {
        for (int i = 0; i < glass.length; i++) glass[i].setImageBitmap(GlassArt.render(this, i, true));
    }

    // ضغطة على البلاطة تضيفها ؛ والطقس يسأل عن الموقع أولاً
    private void add(int type) {
        if (type == Glass.WEATHER && WeatherData.read(this).place.length() == 0) {
            startActivity(new android.content.Intent(this, PlaceActivity.class));
            return;
        }
        if (type == Glass.MUSIC && !MusicData.allowed(this)) {
            Toast.makeText(this, "بعد الإضافة اضغط على الويدجت لتفعيل قراءة الإشعارات", Toast.LENGTH_LONG).show();
        }
        try {
            AppWidgetManager.getInstance(this).requestPinAppWidget(new ComponentName(this, Glass.TYPES[type]), null, null);
        } catch (Throwable t) {
            Toast.makeText(this, "اضغط مطولاً على الشاشة الرئيسية ← الأدوات ← FLUX", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (glass != null) paintGlass();
        if (prev != null) prev.setImageBitmap(ClockArt.render(this, 720, 340));
        if (prev2 != null) prev2.setImageBitmap(SearchArt.render(this, 720, 130));
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout box = Design.page(this, "الودجات", "اضغط على بلاطة لإضافتها ، وعلى الساعة أو البحث لإعداداتهما");

        LinearLayout tiles = Design.card(this, box, 20);
        glass = new ImageView[Glass.TYPES.length];
        for (int i = 0; i < glass.length; i += 2) {
            LinearLayout pair = new LinearLayout(this);
            for (int j = i; j < i + 2; j++) {
                final int type = j;
                LinearLayout cell = new LinearLayout(this);
                cell.setOrientation(LinearLayout.VERTICAL);
                glass[j] = new ImageView(this);
                glass[j].setAdjustViewBounds(true);
                cell.addView(glass[j], new LinearLayout.LayoutParams(-1, -2));
                TextView name = Ui.text(this, Glass.NAMES[j], 13, 0xCCFFFFFF, false);
                name.setGravity(Gravity.CENTER);
                cell.addView(name);
                cell.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Design.tap(v);
                        add(type);
                    }
                });
                pair.addView(cell, new LinearLayout.LayoutParams(0, -2, 1f));
            }
            tiles.addView(pair, Ui.lp(this, 6));
        }
        tiles.addView(Design.pill(this, "موقع الطقس", new Runnable() {
            @Override
            public void run() {
                open(PlaceActivity.class);
            }
        }), Ui.lp(this, 12));
        paintGlass();

        LinearLayout clock = Design.card(this, box, 14);
        prev = preview(clock, ClockArt.render(this, 720, 340), WidgetConfigActivity.class);
        clock.addView(Design.pills(this, Design.pill(this, "أضف الساعة", new Runnable() {
            @Override
            public void run() {
                pin(ClockWidget.class);
            }
        }), Design.pill(this, "إعدادات الساعة", new Runnable() {
            @Override
            public void run() {
                open(WidgetConfigActivity.class);
            }
        })), Ui.lp(this, 10));

        LinearLayout search = Design.card(this, box, 14);
        prev2 = preview(search, SearchArt.render(this, 720, 130), SearchConfigActivity.class);
        search.addView(Design.pills(this, Design.pill(this, "أضف البحث", new Runnable() {
            @Override
            public void run() {
                pin(SearchWidget.class);
            }
        }), Design.pill(this, "إعدادات البحث", new Runnable() {
            @Override
            public void run() {
                open(SearchConfigActivity.class);
            }
        })), Ui.lp(this, 10));

        LinearLayout info = Design.card(this, box, 14);
        final TextView diag = Ui.text(this, "", 13, 0xBBFFFFFF, false);
        info.addView(diag);
        diag.post(new Runnable() {
            @Override
            public void run() {
                if (diag.getWindowVisibility() == View.VISIBLE) {
                    diag.setText("مستشعر الميلان: " + Tilt.kind + "  •  قراءات: " + Tilt.events
                            + "\nx=" + Math.round(Tilt.x * 100) + "  y=" + Math.round(Tilt.y * 100));
                }
                diag.postDelayed(this, 500);
            }
        });
        info.addView(Ui.text(this, "تتحدث الساعة كل دقيقة والشاشة مضاءة ما دامت خدمة FLUX (إمكانية الوصول) شغّالة.",
                12, 0x99FFFFFF, false), Ui.lp(this, 8));
        Design.show(this, box);
    }

    private ImageView preview(LinearLayout card, android.graphics.Bitmap picture, final Class<?> settings) {
        ImageView v = new ImageView(this);
        v.setImageBitmap(picture);
        v.setAdjustViewBounds(true);
        card.addView(v, new LinearLayout.LayoutParams(-1, -2));
        v.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                open(settings);
            }
        });
        return v;
    }

    private void open(Class<?> page) {
        startActivity(new Intent(this, page));
    }

    private void pin(Class<?> widget) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(this);
            if (m.isRequestPinAppWidgetSupported()) {
                m.requestPinAppWidget(new ComponentName(this, widget), null, null);
                return;
            }
        } catch (Throwable ignored) { }
        Toast.makeText(this, "اضغط مطولاً على الشاشة الرئيسية ← الأدوات ← FLUX", Toast.LENGTH_LONG).show();
    }
}
