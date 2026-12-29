package com.qatra.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

// اختيار التطبيقات الأربعة التي تظهر في الشريط النازل من الكاميرا
public class DockAppsActivity extends Activity {
    private SharedPreferences prefs;
    private final ImageView[] icons = new ImageView[4];
    private final TextView[] labels = new TextView[4];

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("qatra", MODE_PRIVATE);
        LinearLayout box = Design.page(this, "شريط التطبيقات", "أربعة تطبيقات من الكاميرا");
        for (int i = 0; i < 4; i++) {
            slot(box, i);
            fill(i);
        }
        Design.show(this, box);
    }

    private void slot(LinearLayout box, final int i) {
        LinearLayout k = Design.card(this, box, i == 0 ? 20 : 14);
        icons[i] = new ImageView(this);
        labels[i] = Ui.text(this, "", 17, 0xFFFFFFFF, true);
        LinearLayout r = new LinearLayout(this);
        r.setGravity(android.view.Gravity.CENTER_VERTICAL);
        r.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        r.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        r.addView(icons[i], new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48)));
        LinearLayout.LayoutParams words = new LinearLayout.LayoutParams(0, -2, 1f);
        words.setMarginStart(Ui.dp(this, 14));
        r.addView(labels[i], words);
        r.addView(Design.chevron(this), new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
        k.addView(r);
        k.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Design.tap(v);
                startActivityForResult(new Intent(DockAppsActivity.this, AppPickerActivity.class), i);
            }
        });
    }

    private void fill(int i) {
        String pkg = prefs.getString("dk" + i, "");
        String name = "+  اختر تطبيقاً";
        icons[i].setImageDrawable(null);
        if (pkg != null && !pkg.isEmpty()) {
            try {
                icons[i].setImageDrawable(getPackageManager().getApplicationIcon(pkg));
                name = String.valueOf(getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0)));
            } catch (Throwable ignored) { }
        }
        labels[i].setText(name);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res == RESULT_OK && data != null && req >= 0 && req < 4) {
            prefs.edit().putString("dk" + req, data.getStringExtra("pkg")).apply();
            fill(req);
        }
    }
}
