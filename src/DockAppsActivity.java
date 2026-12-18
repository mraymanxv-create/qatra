package com.qatra.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

// اختيار التطبيقات الأربعة التي تظهر في الشريط النازل من الكاميرا
public class DockAppsActivity extends Activity {
    private SharedPreferences prefs;
    private LinearLayout box;

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("qatra", MODE_PRIVATE);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(22), dp(48), dp(22), dp(32));
        ScrollView sv = new ScrollView(this);
        sv.setFitsSystemWindows(true);
        sv.addView(box);
        FrameLayout root = new FrameLayout(this);
        root.addView(new LiquidBg(this, new int[]{0xFF3A1B7A, 0xFF150F3A, 0xFF06050F}));
        root.addView(sv);
        setContentView(root);
        build();
    }

    private void build() {
        box.removeAllViews();
        TextView title = new TextView(this);
        title.setText("شريط التطبيقات");
        title.setTextSize(32);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        box.addView(title);
        for (int i = 0; i < 4; i++) slot(i);
    }

    private void slot(final int i) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        r.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x22FFFFFF);
        g.setCornerRadius(dp(26));
        g.setStroke(dp(1), 0x44FFFFFF);
        r.setBackground(g);
        ImageView ic = new ImageView(this);
        TextView t = new TextView(this);
        t.setTextColor(Color.WHITE);
        t.setTextSize(17);
        t.setPadding(dp(16), 0, dp(16), 0);
        String pkg = prefs.getString("dk" + i, "");
        String name = "+  اختر تطبيقاً";
        if (pkg != null && !pkg.isEmpty()) {
            try {
                ic.setImageDrawable(getPackageManager().getApplicationIcon(pkg));
                name = String.valueOf(getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0)));
            } catch (Throwable e) {
                name = "+  اختر تطبيقاً";
            }
        }
        t.setText(name);
        r.addView(ic, new LinearLayout.LayoutParams(dp(48), dp(48)));
        r.addView(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(16);
        box.addView(r, lp);
        r.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivityForResult(new Intent(DockAppsActivity.this, AppPickerActivity.class), i);
            }
        });
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res == RESULT_OK && data != null && req >= 0 && req < 4) {
            prefs.edit().putString("dk" + req, data.getStringExtra("pkg")).apply();
            build();
        }
    }
}
