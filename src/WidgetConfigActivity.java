package com.qatra.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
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
import android.widget.SeekBar;
import android.widget.TextView;

// إعدادات ويدجت الساعة (تُفتح عند إضافته أو من صفحة الودجات)
public class WidgetConfigActivity extends Activity {
    private float d;
    private SharedPreferences sp;
    private ImageView prev;
    private LinearLayout box;
    private int wid;

    private int dp(int v) {
        return (int) (v * d);
    }

    private void refresh(boolean push) {
        prev.setImageBitmap(ClockArt.render(this, 720, 340));
        if (push) ClockWidget.updateAll(this);
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        d = getResources().getDisplayMetrics().density;
        sp = getSharedPreferences("qatra", MODE_PRIVATE);
        wid = getIntent().getIntExtra("appWidgetId", 0);
        if (wid != 0) {
            Intent r = new Intent();
            r.putExtra("appWidgetId", wid);
            setResult(RESULT_OK, r);
        }

        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(20), dp(36), dp(20), dp(28));

        TextView title = label("إعدادات الساعة  •  نسخة 21", 28);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(title);

        prev = new ImageView(this);
        prev.setPadding(0, dp(14), 0, dp(6));
        prev.setAdjustViewBounds(true);
        box.addView(prev, new LinearLayout.LayoutParams(-1, -2));

        // شفافية الزجاج
        final TextView opLabel = label("", 15);
        opLabel.setPadding(0, dp(16), 0, dp(4));
        box.addView(opLabel);
        SeekBar bar = new SeekBar(this);
        bar.setMax(80);
        bar.setProgress(sp.getInt("c_op", 55) - 10);
        opLabel.setText("كثافة الزجاج: " + sp.getInt("c_op", 55) + "%");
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
        box.addView(bar);

        section("لون الزجاج");
        chips("c_tint", ClockArt.TINTS);
        section("لون اسم اليوم");
        chips("c_day", ClockArt.DAYCOL);

        toggle("c_24", "نظام 24 ساعة");
        toggle("c_fx", "الخطوط والنقاط اللامعة");

        TextView done = label("تم", 18);
        done.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x558A5BFF);
        g.setStroke(dp(1), 0x99FFFFFF);
        g.setCornerRadius(dp(24));
        done.setBackground(g);
        done.setPadding(dp(16), dp(16), dp(16), dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(26);
        box.addView(done, lp);
        done.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ClockWidget.updateAll(WidgetConfigActivity.this);
                finish();
            }
        });

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setFitsSystemWindows(true);
        scroll.addView(box);
        FrameLayout root = new FrameLayout(this);
        root.addView(new LiquidBg(this, new int[]{0xFF2A1B6A, 0xFF120E33, 0xFF06050F}));
        root.addView(scroll);
        setContentView(root);
        refresh(false);
    }

    private TextView label(String s, int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private void section(String s) {
        TextView t = label(s, 16);
        t.setGravity(Gravity.RIGHT);
        t.setPadding(0, dp(22), 0, dp(8));
        box.addView(t);
    }

    private void paint(TextView chip, int color, boolean on) {
        GradientDrawable o = new GradientDrawable();
        o.setShape(GradientDrawable.OVAL);
        o.setColor(color);
        o.setStroke(dp(on ? 3 : 1), on ? 0xFFFFFFFF : 0x66FFFFFF);
        chip.setBackground(o);
    }

    private void chips(final String key, final int[] colors) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        final TextView[] all = new TextView[colors.length];
        for (int i = 0; i < colors.length; i++) {
            final int idx = i;
            TextView chip = new TextView(this);
            all[i] = chip;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(46), dp(46));
            lp.rightMargin = dp(12);
            row.addView(chip, lp);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sp.edit().putInt(key, idx).apply();
                    for (int j = 0; j < all.length; j++) paint(all[j], colors[j], j == idx);
                    refresh(true);
                }
            });
        }
        int cur = sp.getInt(key, 0);
        for (int j = 0; j < all.length; j++) paint(all[j], colors[j], j == cur);
        box.addView(row);
    }

    private void toggle(final String key, final String text) {
        final TextView t = label("", 16);
        t.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x26FFFFFF);
        g.setStroke(dp(1), 0x55FFFFFF);
        g.setCornerRadius(dp(24));
        t.setBackground(g);
        t.setText((sp.getBoolean(key, true) ? "✅  " : "⬜  ") + text);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(14);
        box.addView(t, lp);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sp.edit().putBoolean(key, !sp.getBoolean(key, true)).apply();
                t.setText((sp.getBoolean(key, true) ? "✅  " : "⬜  ") + text);
                refresh(true);
            }
        });
    }
}
