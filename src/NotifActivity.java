package com.qatra.app;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashSet;
import java.util.Set;

public class NotifActivity extends Activity {
    private LinearLayout apps;
    private String built = "";

    @Override
    protected void onResume() {
        super.onResume();
        // نعيد رسم الصفحة فقط إن تغيّر شيء في الأذونات
        if (!built.equals(signature())) build();
        listApps();
    }

    private String signature() {
        return "" + enabled("enabled_accessibility_services", DropService.class)
                + enabled("enabled_notification_listeners", Listener.class);
    }

    private boolean isOn() {
        return Store.sp(this).getBoolean("fx_notif", true);
    }

    private void build() {
        built = signature();
        final boolean access = enabled("enabled_accessibility_services", DropService.class);
        final boolean reading = enabled("enabled_notification_listeners", Listener.class);
        LinearLayout box = Design.page(this, "الإشعارات", "مفتاح واحد للإشعارات والمكالمات والبلوتوث");

        LinearLayout main = Design.card(this, box, 20);
        final ImageView pic = new ImageView(this);
        pic.setScaleType(ImageView.ScaleType.FIT_XY);
        float d = getResources().getDisplayMetrics().density;
        int w = getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 64);
        pic.setImageBitmap(Art.trio(w, Ui.dp(this, 232), d));
        pic.setAlpha(isOn() ? 1f : 0.35f);
        main.addView(pic, new LinearLayout.LayoutParams(-1, Ui.dp(this, 232)));
        final Design.Toggle toggle = new Design.Toggle(this);
        toggle.set(isOn());
        main.addView(Design.row(this, -1, 0, "قطرة FLUX", "إشعارات · مكالمات · بلوتوث", toggle));
        main.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Design.tap(v);
                boolean on = !isOn();
                Store.sp(NotifActivity.this).edit().putBoolean("fx_notif", on).apply();
                toggle.set(on);
                pic.setAlpha(on ? 1f : 0.35f);
                if (on) askAll();
                else if (DropService.instance != null) DropService.instance.hideCall();
            }
        });

        LinearLayout perms = Design.card(this, box, 14);
        perm(perms, "الرسم حول الكاميرا", access, new Runnable() {
            @Override
            public void run() {
                startActivity(new Intent(NotifActivity.this, GuideActivity.class));
            }
        });
        perm(perms, "قراءة الإشعارات", reading, new Runnable() {
            @Override
            public void run() {
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            }
        });

        box.addView(Ui.text(this, "جرّب", 14, 0x99FFFFFF, false), Ui.lp(this, 18));
        box.addView(Design.pills(this,
                Design.pill(this, "إشعار", new Runnable() {
                    @Override
                    public void run() {
                        if (ready()) DropService.instance.show(new Note(getPackageName(), "الرسائل", "إميلي",
                                "نعم، كان المخبز الصغير عند الناصية. هل تأتي معنا يوم السبت؟", null, null));
                    }
                }),
                Design.pill(this, "مكالمة", new Runnable() {
                    @Override
                    public void run() {
                        if (ready()) DropService.instance.testCall();
                    }
                }),
                Design.pill(this, "بلوتوث", new Runnable() {
                    @Override
                    public void run() {
                        if (ready()) DropService.instance.testBluetooth();
                    }
                }),
                Design.pill(this, "شحن", new Runnable() {
                    @Override
                    public void run() {
                        if (ready()) DropService.instance.showCharge();
                    }
                })), Ui.lp(this, 8));

        apps = new LinearLayout(this);
        apps.setOrientation(LinearLayout.VERTICAL);
        box.addView(apps);
        if (!DropService.lastError.isEmpty()) {
            box.addView(Ui.text(this, DropService.lastError, 12, 0x77FFFFFF, false), Ui.lp(this, 16));
        }
        Design.show(this, box);
    }

    private void perm(LinearLayout card, String title, boolean ok, final Runnable fix) {
        TextView end = Ui.text(this, ok ? "✓" : "أصلح", ok ? 18 : 13, ok ? 0xFF4ADE80 : Color.WHITE, true);
        if (!ok) {
            end.setBackground(Ui.glass(this, 0x668A5BFF, 0xFFB9A2FF, 14));
            end.setPadding(Ui.dp(this, 14), Ui.dp(this, 7), Ui.dp(this, 14), Ui.dp(this, 7));
        }
        LinearLayout r = Design.row(this, -1, 0, title, null, end);
        card.addView(r);
        if (!ok) r.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fix.run();
            }
        });
    }

    // عند التشغيل نطلب كل ما ينقص
    private void askAll() {
        if (android.os.Build.VERSION.SDK_INT >= 31
                && checkSelfPermission("android.permission.BLUETOOTH_CONNECT") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT"}, 7);
            return;
        }
        if (!enabled("enabled_accessibility_services", DropService.class)) {
            startActivity(new Intent(this, GuideActivity.class));
        } else if (!enabled("enabled_notification_listeners", Listener.class)) {
            Toast.makeText(this, "فعّل FLUX لقراءة الإشعارات", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (DropService.instance != null) DropService.instance.watchBluetooth();
    }

    private boolean ready() {
        if (DropService.instance != null) return true;
        startActivity(new Intent(this, GuideActivity.class));
        return false;
    }

    // لا يسمح أندرويد لتطبيق بإيقاف منبثقات غيره، فنختصر الطريق إلى إعدادها
    private void listApps() {
        if (apps == null) return;
        apps.removeAllViews();
        Set<String> seen = getSharedPreferences("qatra", MODE_PRIVATE).getStringSet("apps", new HashSet<String>());
        if (seen.isEmpty()) return;
        apps.addView(Ui.text(this, "أوقف المنبثقة القديمة: اضغط التطبيق", 14, 0x99FFFFFF, false), Ui.lp(this, 22));
        PackageManager pm = getPackageManager();
        for (final String pkg : seen) {
            try {
                String name = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
                Design.link(this, apps, 8, -1, 0, name, null, new Runnable() {
                    @Override
                    public void run() {
                        startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, pkg));
                    }
                });
            } catch (PackageManager.NameNotFoundException ignored) { }
        }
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
}
