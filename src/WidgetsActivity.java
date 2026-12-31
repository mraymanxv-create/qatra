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
    private ImageView[] mist;

    private void paintMist() {
        for (int i = 0; i < mist.length; i++) mist[i].setImageBitmap(MistArt.preview(this, i));
    }

    // بطاقة الودجات الضبابية: كل واحدة في صف ، والضغط يضيفها
    private void mistCard(LinearLayout box) {
        LinearLayout card = Design.card(this, box, 14);
        card.addView(Ui.text(this, "الودجات الضبابية", 17, 0xFFFFFFFF, true), Ui.lp(this, 4));
        mist = new ImageView[MistWidget.TYPES.length];
        for (int i = 0; i < mist.length; i++) {
            final int type = i;
            mist[i] = new ImageView(this);
            mist[i].setAdjustViewBounds(true);
            mist[i].setMaxHeight(Ui.dp(this, 200));
            mist[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Design.tap(v);
                    pin(MistWidget.TYPES[type]);
                }
            });
            card.addView(mist[i], Ui.lp(this, 10));
            TextView name = Ui.text(this, MistWidget.NAMES[i], 13, 0xCCFFFFFF, false);
            name.setGravity(Gravity.CENTER);
            card.addView(name);
        }
        card.addView(Design.pill(this, "تخصيص الودجات الضبابية", new Runnable() {
            @Override
            public void run() {
                open(MistSettings.class);
            }
        }), Ui.lp(this, 12));
        paintMist();
    }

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
        if (mist != null) paintMist();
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
        clock.addView(Design.pill(this, "أضف الساعة", new Runnable() {
            @Override
            public void run() {
                pin(ClockWidget.class);
            }
        }), Ui.lp(this, 10));

        LinearLayout search = Design.card(this, box, 14);
        prev2 = preview(search, SearchArt.render(this, 720, 130), SearchConfigActivity.class);
        search.addView(Design.pill(this, "أضف البحث", new Runnable() {
            @Override
            public void run() {
                pin(SearchWidget.class);
            }
        }), Ui.lp(this, 10));

        mistCard(box);

        LinearLayout info = Design.card(this, box, 14);
        info.addView(Ui.text(this, "تتحدث الساعة كل دقيقة والشاشة مضاءة ما دامت خدمة FLUX (إمكانية الوصول) شغّالة.",
                12, 0x99FFFFFF, false), Ui.lp(this, 2));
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
