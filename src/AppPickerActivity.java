package com.qatra.app;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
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

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

// يختار تطبيقاً من المثبّتة ويعيد اسم الحزمة (فارغ = الافتراضي)
public class AppPickerActivity extends Activity {
    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        final PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = new ArrayList<ResolveInfo>(pm.queryIntentActivities(main, 0));
        final PackageManager fpm = pm;
        Collections.sort(apps, new Comparator<ResolveInfo>() {
            @Override
            public int compare(ResolveInfo a, ResolveInfo b) {
                return String.valueOf(a.loadLabel(fpm)).compareToIgnoreCase(String.valueOf(b.loadLabel(fpm)));
            }
        });
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(18), dp(36), dp(18), dp(24));
        row(box, null, "↺", "");
        for (ResolveInfo ri : apps) {
            row(box, ri, String.valueOf(ri.loadLabel(pm)), ri.activityInfo.packageName);
        }
        ScrollView sv = new ScrollView(this);
        sv.setFitsSystemWindows(true);
        sv.addView(box);
        FrameLayout root = new FrameLayout(this);
        root.addView(new LiquidBg(this, new int[]{0xFF2A1B6A, 0xFF120E33, 0xFF06050F}));
        root.addView(sv);
        setContentView(root);
    }

    private void row(LinearLayout box, ResolveInfo ri, String label, final String pkg) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        r.setPadding(dp(14), dp(10), dp(14), dp(10));
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x22FFFFFF);
        g.setCornerRadius(dp(20));
        r.setBackground(g);
        ImageView ic = new ImageView(this);
        if (ri != null) ic.setImageDrawable(ri.loadIcon(getPackageManager()));
        r.addView(ic, new LinearLayout.LayoutParams(dp(42), dp(42)));
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(ri == null ? 26 : 16);
        t.setTextColor(Color.WHITE);
        t.setPadding(dp(14), 0, dp(14), 0);
        r.addView(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        box.addView(r, lp);
        r.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent out = new Intent();
                out.putExtra("pkg", pkg);
                setResult(RESULT_OK, out);
                finish();
            }
        });
    }
}
