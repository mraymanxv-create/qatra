package com.qatra.app;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

// مكتبة الودجات: تبويبا «الودجات» و«الثيمات» مع فلتر الفئات
public class WidgetsActivity extends Activity {
    private static final int CLOCK = 1, DATE = 2, PROGRESS = 3, SCHEDULE = 4, SYSTEM = 5, TOUCH = 6;
    // فئة كل ودجت ضبابي ومقاسه ، بترتيب MistWidget
    private static final int[] MIST_CAT = {PROGRESS, DATE, CLOCK, CLOCK, DATE, PROGRESS,
            DATE, PROGRESS, PROGRESS, SCHEDULE, SYSTEM, TOUCH};
    private static final String[] MIST_SIZE = {"4×2", "2×2", "2×4", "4×1", "2×2", "2×2",
            "4×2 · 2×2", "4×2", "2×2 · 4×2", "4×2", "2×2 · 4×1", "4×2 · 2×2"};
    private static final int[] GLASS_CAT = {CLOCK, CLOCK, SCHEDULE, SYSTEM, TOUCH, DATE};

    private int tab, cat;
    private LinearLayout box, body;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (saved != null) {
            tab = saved.getInt("tab");
            cat = saved.getInt("cat");
        }
        box = Design.page(this, "الودجات", "عاين ثم عدّل أو أضف");
        box.addView(Ui.chips(this, new String[]{"الودجات", "الثيمات"}, tab, new Ui.Choose() {
            @Override
            public void on(int index) {
                tab = index;
                fill();
            }
        }), Ui.lp(this, 18));
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        box.addView(body);
        Design.show(this, box);
    }

    @Override
    protected void onResume() {
        super.onResume();
        fill(); // الإعدادات قد تكون تغيّرت في الاستوديو
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
        out.putInt("cat", cat);
    }

    private void fill() {
        body.removeAllViews();
        if (tab == 1) themes();
        else library();
    }

    // صف من فلتر الفئات ؛ first رقم أول فئة فيه
    private void filter(final int first, String[] labels) {
        int on = cat >= first && cat < first + labels.length ? cat - first : -1;
        body.addView(Ui.chips(this, labels, on, new Ui.Choose() {
            @Override
            public void on(int index) {
                cat = first + index;
                body.post(new Runnable() {
                    @Override
                    public void run() {
                        fill();
                    }
                });
            }
        }), Ui.lp(this, 8));
    }

    private boolean shows(int category) {
        return cat == 0 || cat == category;
    }

    private void library() {
        filter(0, new String[]{"الكل", "الساعة", "التاريخ", "التقدّم"});
        filter(SCHEDULE, new String[]{"الجدول والطقس", "النظام", "تفاعلي"});

        for (int i = 0; i < MistWidget.TYPES.length; i++) {
            if (!shows(MIST_CAT[i])) continue;
            final int type = i;
            entry(MistWidget.NAMES[i], MIST_SIZE[i], MistArt.preview(this, i), new Runnable() {
                @Override
                public void run() {
                    startActivity(new Intent(WidgetsActivity.this, MistSettings.class).putExtra("type", type));
                }
            }, new Runnable() {
                @Override
                public void run() {
                    pin(MistWidget.TYPES[type]);
                }
            });
        }
        for (int i = 0; i < Glass.TYPES.length; i++) {
            if (!shows(GLASS_CAT[i])) continue;
            final int type = i;
            entry(Glass.NAMES[i] + " (زجاج)", "2×2", GlassArt.render(this, i, true),
                    type == Glass.WEATHER ? opener(PlaceActivity.class) : null, new Runnable() {
                        @Override
                        public void run() {
                            addGlass(type);
                        }
                    });
        }
        if (shows(CLOCK)) {
            entry("ساعة FLUX", "4×2", ClockArt.render(this, 720, 340), opener(WidgetConfigActivity.class), new Runnable() {
                @Override
                public void run() {
                    pin(ClockWidget.class);
                }
            });
        }
        if (shows(TOUCH)) {
            entry("بحث FLUX", "4×1", SearchArt.render(this, 720, 130), opener(SearchConfigActivity.class), new Runnable() {
                @Override
                public void run() {
                    pin(SearchWidget.class);
                }
            });
        }
        LinearLayout info = Design.card(this, body, 14);
        info.addView(Ui.text(this, "تتحدث الساعات كل دقيقة والشاشة مضاءة ما دامت خدمة FLUX (إمكانية الوصول) شغّالة. "
                + "ظهور الودجات الصغيرة على شاشة القفل يعتمد على قبول One UI لها.", 12, 0x99FFFFFF, false), Ui.lp(this, 2));
    }

    private void entry(String title, String size, Bitmap picture, final Runnable edit, final Runnable add) {
        LinearLayout card = Design.card(this, body, 12);
        ImageView v = new ImageView(this);
        v.setImageBitmap(picture);
        v.setAdjustViewBounds(true);
        v.setMaxHeight(Ui.dp(this, 170));
        card.addView(v, new LinearLayout.LayoutParams(-1, -2));
        card.addView(Ui.text(this, title + " · " + size, 14, 0xE6FFFFFF, true), Ui.lp(this, 8));
        TextView put = Design.pill(this, "إضافة إلى الشاشة", add);
        if (edit == null) card.addView(put, Ui.lp(this, 8));
        else card.addView(Design.pills(this, Design.pill(this, "تعديل في الاستوديو", edit), put), Ui.lp(this, 8));
    }

    private void themes() {
        int now = MistArt.theme(this);
        for (int i = 0; i < MistArt.THEMES.length; i++) {
            final int theme = i;
            LinearLayout card = Design.card(this, body, 12);
            card.addView(Ui.text(this, MistArt.THEME_NAMES[i] + (i == now ? "  ✓" : ""), 17,
                    i == now ? 0xFFE8CE96 : 0xFFFFFFFF, true));
            card.addView(Ui.text(this, MistArt.THEME_SUBS[i], 12, 0x99FFFFFF, false), Ui.lp(this, 2));
            LinearLayout row = new LinearLayout(this);
            for (int type : new int[]{MistWidget.OVERLAP, MistWidget.DISC, MistWidget.SYSTEM}) {
                ImageView v = new ImageView(this);
                v.setAdjustViewBounds(true);
                v.setImageBitmap(MistArt.themed(this, i, type));
                row.addView(v, new LinearLayout.LayoutParams(0, -2, 1f));
            }
            card.addView(row, Ui.lp(this, 10));
            View.OnClickListener apply = new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Design.tap(v);
                    MistArt.applyTheme(WidgetsActivity.this, theme);
                    fill();
                }
            };
            card.setOnClickListener(apply);
        }
        body.addView(Ui.text(this, "الثيم يغيّر كل الودجات الضبابية والذكية المثبّتة دفعة واحدة.", 12,
                0x99FFFFFF, false), Ui.lp(this, 12));
    }

    private Runnable opener(final Class<?> page) {
        return new Runnable() {
            @Override
            public void run() {
                startActivity(new Intent(WidgetsActivity.this, page));
            }
        };
    }

    // الطقس يسأل عن الموقع أولاً ؛ والموسيقى تحتاج قراءة الإشعارات
    private void addGlass(int type) {
        if (type == Glass.WEATHER && WeatherData.read(this).place.length() == 0) {
            startActivity(new Intent(this, PlaceActivity.class));
            return;
        }
        if (type == Glass.MUSIC && !MusicData.allowed(this)) {
            Toast.makeText(this, "بعد الإضافة اضغط على الويدجت لتفعيل قراءة الإشعارات", Toast.LENGTH_LONG).show();
        }
        pin(Glass.TYPES[type]);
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
