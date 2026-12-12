package com.qatra.app;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.drawable.RippleDrawable;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashSet;
import java.util.Set;

public class NotifActivity extends Activity {
    private TextView access, notes, state;
    private LinearLayout apps;
    private float d;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        d = getResources().getDisplayMetrics().density;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(22), dp(48), dp(22), dp(32));

        ImageView logo = new ImageView(this);
        try {
            logo.setImageDrawable(getPackageManager().getApplicationIcon(getPackageName()));
        } catch (PackageManager.NameNotFoundException ignored) { }
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(96), dp(96));
        size.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(logo, size);

        TextView title = text("FLUX", 40);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(title);
        TextView sub = text("إشعاراتك تخرج من الكاميرا", 16);
        sub.setAlpha(0.7f);
        box.addView(sub);

        access = button(box, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            }
        });
        notes = button(box, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            }
        });
        button(box, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (DropService.instance == null) {
                    Toast.makeText(NotifActivity.this, "فعّل إمكانية الوصول أولاً", Toast.LENGTH_LONG).show();
                    return;
                }
                DropService.instance.show(new Note(getPackageName(), "الرسائل", "إميلي",
                        "نعم، كان المخبز الصغير عند الناصية. هل تأتي معنا يوم السبت؟", null, null));
            }
        }).setText("✨  تجربة إشعار");
        button(box, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (DropService.instance == null) {
                    Toast.makeText(NotifActivity.this, "فعّل إمكانية الوصول أولاً", Toast.LENGTH_LONG).show();
                    return;
                }
                state.setText(DropService.instance.showCharge());
                state.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        state.setText(report());
                    }
                }, 1500);
            }
        }).setText("⚡  تجربة الشحن");
        button(box, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            }
        }).setText("الإذن رمادي؟ افتح معلومات التطبيق ← ⋮ ← السماح بالإعدادات المقيّدة");

        apps = new LinearLayout(this);
        apps.setOrientation(LinearLayout.VERTICAL);
        box.addView(apps);

        state = text("", 13);
        state.setPadding(0, dp(18), 0, 0);
        box.addView(state);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setFitsSystemWindows(true);
        scroll.addView(box);
        android.widget.FrameLayout root = new android.widget.FrameLayout(this);
        root.addView(new LiquidBg(this, new int[]{0xFF6A1B9A, 0xFF2E1A8F, 0xFF140F33}));
        root.addView(scroll);
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        access.setText((enabled("enabled_accessibility_services", DropService.class) ? "✅" : "①")
                + "  إمكانية الوصول (للرسم حول الكاميرا)");
        notes.setText((enabled("enabled_notification_listeners", Listener.class) ? "✅" : "②")
                + "  قراءة الإشعارات");
        state.setText(report());
        listApps();
    }

    // لا يسمح أندرويد لتطبيق بإيقاف منبثقات غيره، فنختصر الطريق إلى إعدادها
    private void listApps() {
        apps.removeAllViews();
        Set<String> seen = getSharedPreferences("qatra", MODE_PRIVATE).getStringSet("apps", new HashSet<String>());
        if (seen.isEmpty()) return;
        TextView head = text("أوقف المنبثقة القديمة: اضغط التطبيق", 16);
        head.setPadding(0, dp(26), 0, 0);
        apps.addView(head);
        PackageManager pm = getPackageManager();
        for (final String pkg : seen) {
            try {
                String name = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
                button(apps, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, pkg));
                    }
                }).setText(name);
            } catch (PackageManager.NameNotFoundException ignored) { }
        }
    }

    private String report() {
        return "النسخة 9 • الخدمة: " + (DropService.instance != null ? "متصلة ✅" : "غير متصلة ❌")
                + (ChargeView.frames == 0 ? "" : "\nآخر شحن: " + ChargeView.frames + " إطار، " + ChargeView.reached + " ms")
                + (DropService.lastError.isEmpty() ? "" : "\n" + DropService.lastError);
    }

    private boolean enabled(String key, Class<?> service) {
        String all = Settings.Secure.getString(getContentResolver(), key);
        if (all == null) return false;
        ComponentName me = new ComponentName(this, service);
        for (String one : all.split(":")) {
            if (me.equals(ComponentName.unflattenFromString(one))) return true;
        }
        return false;
    }

    private TextView text(String s, int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private TextView button(LinearLayout box, View.OnClickListener click) {
        TextView b = text("", 16);
        GradientDrawable glass = new GradientDrawable();
        glass.setColor(0x26FFFFFF);
        glass.setCornerRadius(dp(26));
        glass.setStroke(dp(1), 0x55FFFFFF);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x66FFFFFF), glass, null));
        b.setPadding(dp(18), dp(18), dp(18), dp(18));
        b.setOnClickListener(click);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(18);
        box.addView(b, p);
        return b;
    }

    private int dp(int v) {
        return (int) (v * d);
    }
}
