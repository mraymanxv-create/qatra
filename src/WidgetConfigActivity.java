package com.qatra.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

// إعدادات ويدجت الساعة (تُفتح عند إضافته أو من صفحة الودجات)
public class WidgetConfigActivity extends Activity {
    private SharedPreferences sp;
    private ImageView prev;

    private void refresh(boolean push) {
        prev.setImageBitmap(ClockArt.render(this, 720, 340));
        if (push) ClockWidget.updateAll(this);
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        sp = getSharedPreferences("qatra", MODE_PRIVATE);
        int wid = getIntent().getIntExtra("appWidgetId", 0);
        if (wid != 0) setResult(RESULT_OK, new Intent().putExtra("appWidgetId", wid));

        LinearLayout box = Design.page(this, "إعدادات الساعة", "الشكل والألوان");
        LinearLayout show = Design.card(this, box, 20);
        prev = new ImageView(this);
        prev.setAdjustViewBounds(true);
        show.addView(prev, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout glass = Design.card(this, box, 14);
        final TextView opLabel = Ui.text(this, "كثافة الزجاج: " + sp.getInt("c_op", 55) + "%", 15, 0xFFFFFFFF, true);
        glass.addView(opLabel);
        SeekBar bar = new SeekBar(this);
        bar.setMax(80);
        bar.setProgress(sp.getInt("c_op", 55) - 10);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int v, boolean user) {
                sp.edit().putInt("c_op", v + 10).apply();
                opLabel.setText("كثافة الزجاج: " + (v + 10) + "%");
                refresh(false);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) { }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                refresh(true);
            }
        });
        glass.addView(bar, Ui.lp(this, 8));
        chips(glass, "لون الزجاج", "c_tint", ClockArt.TINTS);

        LinearLayout day = Design.card(this, box, 14);
        chips(day, "لون اسم اليوم", "c_day", ClockArt.DAYCOL);

        LinearLayout opts = Design.card(this, box, 14);
        toggle(opts, "c_24", "نظام 24 ساعة");
        toggle(opts, "c_fx", "الخطوط والنقاط اللامعة");

        box.addView(Design.pill(this, "تم", new Runnable() {
            @Override
            public void run() {
                ClockWidget.updateAll(WidgetConfigActivity.this);
                finish();
            }
        }), Ui.lp(this, 20));
        Design.show(this, box);
        refresh(false);
    }

    private void paint(View dot, int color, boolean on) {
        GradientDrawable o = new GradientDrawable();
        o.setShape(GradientDrawable.OVAL);
        o.setColor(color);
        o.setStroke(Ui.dp(this, on ? 3 : 1), on ? 0xFFFFFFFF : 0x66FFFFFF);
        dot.setBackground(o);
    }

    private void chips(LinearLayout card, String title, final String key, final int[] colors) {
        card.addView(Ui.text(this, title, 15, 0xFFFFFFFF, true), Ui.lp(this, 10));
        LinearLayout row = new LinearLayout(this);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        final View[] all = new View[colors.length];
        for (int i = 0; i < colors.length; i++) {
            final int idx = i;
            FrameLayout cell = new FrameLayout(this);
            all[i] = new View(this);
            cell.addView(all[i], new FrameLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40), Gravity.CENTER));
            row.addView(cell, new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1f));
            cell.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Design.tap(v);
                    sp.edit().putInt(key, idx).apply();
                    for (int j = 0; j < all.length; j++) paint(all[j], colors[j], j == idx);
                    refresh(true);
                }
            });
        }
        int cur = sp.getInt(key, 0);
        for (int j = 0; j < all.length; j++) paint(all[j], colors[j], j == cur);
        card.addView(row, Ui.lp(this, 6));
    }

    private void toggle(LinearLayout card, final String key, String title) {
        final Design.Toggle t = new Design.Toggle(this);
        t.set(sp.getBoolean(key, true));
        LinearLayout r = Design.row(this, -1, 0, title, null, t);
        card.addView(r);
        r.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Design.tap(v);
                boolean on = !sp.getBoolean(key, true);
                sp.edit().putBoolean(key, on).apply();
                t.set(on);
                refresh(true);
            }
        });
    }
}
