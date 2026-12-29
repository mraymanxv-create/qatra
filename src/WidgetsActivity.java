package com.qatra.app;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(28), dp(20), dp(28));
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        TextView title = new TextView(this);
        title.setText("الودجات");
        title.setTextSize(28);
        title.setTextColor(Color.WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(title);

        TextView sub = new TextView(this);
        sub.setText("اضغط على بلاطة زجاجية لإضافتها ، وعلى الساعة أو البحث لإعداداتهما");
        sub.setTextSize(14);
        sub.setTextColor(0xAAFFFFFF);
        sub.setPadding(0, dp(4), 0, dp(16));
        box.addView(sub);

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
                        add(type);
                    }
                });
                pair.addView(cell, new LinearLayout.LayoutParams(0, -2, 1f));
            }
            box.addView(pair, Ui.lp(this, 8));
        }
        box.addView(Ui.button(this, "موقع الطقس", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new android.content.Intent(WidgetsActivity.this, PlaceActivity.class));
            }
        }), Ui.lp(this, 12));
        paintGlass();

        prev = new ImageView(this);
        prev.setImageBitmap(ClockArt.render(this, 720, 340));
        prev.setAdjustViewBounds(true);
        box.addView(prev, new LinearLayout.LayoutParams(-1, -2));
        prev.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new android.content.Intent(WidgetsActivity.this, WidgetConfigActivity.class));
            }
        });

        prev2 = new ImageView(this);
        prev2.setImageBitmap(SearchArt.render(this, 720, 130));
        prev2.setAdjustViewBounds(true);
        LinearLayout.LayoutParams pl2 = new LinearLayout.LayoutParams(-1, -2);
        pl2.topMargin = dp(18);
        box.addView(prev2, pl2);
        prev2.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new android.content.Intent(WidgetsActivity.this, SearchConfigActivity.class));
            }
        });
        TextView add2 = new TextView(this);
        add2.setText("+");
        add2.setTextSize(24);
        add2.setTextColor(Color.WHITE);
        add2.setGravity(Gravity.CENTER);
        add2.setPadding(dp(10), dp(8), dp(10), dp(8));
        GradientDrawable g3 = new GradientDrawable();
        g3.setColor(0x558A5BFF);
        g3.setStroke(dp(1), 0x99FFFFFF);
        g3.setCornerRadius(dp(24));
        add2.setBackground(g3);
        LinearLayout.LayoutParams lp3 = new LinearLayout.LayoutParams(-1, -2);
        lp3.topMargin = dp(10);
        box.addView(add2, lp3);
        add2.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    AppWidgetManager m = AppWidgetManager.getInstance(WidgetsActivity.this);
                    m.requestPinAppWidget(new ComponentName(WidgetsActivity.this, SearchWidget.class), null, null);
                } catch (Throwable t) {
                    Toast.makeText(WidgetsActivity.this, "اضغط مطولاً على الشاشة الرئيسية ← الأدوات ← FLUX", Toast.LENGTH_LONG).show();
                }
            }
        });

        TextView gear2 = new TextView(this);
        gear2.setText("⚙");
        gear2.setTextSize(22);
        gear2.setTextColor(Color.WHITE);
        gear2.setGravity(Gravity.CENTER);
        gear2.setPadding(dp(10), dp(8), dp(10), dp(8));
        GradientDrawable g4 = new GradientDrawable();
        g4.setColor(0x26FFFFFF);
        g4.setStroke(dp(1), 0x55FFFFFF);
        g4.setCornerRadius(dp(24));
        gear2.setBackground(g4);
        LinearLayout.LayoutParams lp4 = new LinearLayout.LayoutParams(-1, -2);
        lp4.topMargin = dp(10);
        box.addView(gear2, lp4);
        gear2.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new android.content.Intent(WidgetsActivity.this, SearchConfigActivity.class));
            }
        });

        TextView add = new TextView(this);
        add.setText("أضف الساعة إلى الشاشة الرئيسية");
        add.setTextSize(17);
        add.setTextColor(Color.WHITE);
        add.setGravity(Gravity.CENTER);
        add.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x558A5BFF);
        g.setStroke(dp(1), 0x99FFFFFF);
        g.setCornerRadius(dp(24));
        add.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(20);
        box.addView(add, lp);
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    AppWidgetManager m = AppWidgetManager.getInstance(WidgetsActivity.this);
                    if (m.isRequestPinAppWidgetSupported()) {
                        m.requestPinAppWidget(new ComponentName(WidgetsActivity.this, ClockWidget.class), null, null);
                    } else {
                        Toast.makeText(WidgetsActivity.this, "اضغط مطولاً على الشاشة الرئيسية ← الأدوات ← FLUX", Toast.LENGTH_LONG).show();
                    }
                } catch (Throwable t) {
                    Toast.makeText(WidgetsActivity.this, "اضغط مطولاً على الشاشة الرئيسية ← الأدوات ← FLUX", Toast.LENGTH_LONG).show();
                }
            }
        });

        TextView set = new TextView(this);
        set.setText("⚙  إعدادات الساعة");
        set.setTextSize(17);
        set.setTextColor(Color.WHITE);
        set.setGravity(Gravity.CENTER);
        set.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable g2 = new GradientDrawable();
        g2.setColor(0x26FFFFFF);
        g2.setStroke(dp(1), 0x55FFFFFF);
        g2.setCornerRadius(dp(24));
        set.setBackground(g2);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(-1, -2);
        lp2.topMargin = dp(12);
        box.addView(set, lp2);
        set.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new android.content.Intent(WidgetsActivity.this, WidgetConfigActivity.class));
            }
        });

        final TextView diag = new TextView(this);
        diag.setTextSize(13);
        diag.setTextColor(0xBBFFFFFF);
        diag.setPadding(0, dp(18), 0, 0);
        box.addView(diag);
        diag.post(new Runnable() {
            @Override
            public void run() {
                diag.setText("مستشعر الميلان: " + Tilt.kind + "  •  قراءات: " + Tilt.events
                        + "\nx=" + Math.round(Tilt.x * 100) + "  y=" + Math.round(Tilt.y * 100));
                diag.postDelayed(this, 300);
            }
        });

        TextView note = new TextView(this);
        note.setText("تتحدث الساعة كل دقيقة ما دامت خدمة FLUX (إمكانية الوصول) شغّالة.");
        note.setTextSize(13);
        note.setTextColor(0x88FFFFFF);
        note.setPadding(0, dp(18), 0, 0);
        box.addView(note);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setFitsSystemWindows(true);
        scroll.addView(box);
        FrameLayout root = new FrameLayout(this);
        root.addView(new LiquidBg(this, new int[]{0xFF2A1B6A, 0xFF120E33, 0xFF06050F}));
        root.addView(scroll);
        setContentView(root);
    }
}
