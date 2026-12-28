package com.qatra.app;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

public class EffectsActivity extends Activity {
    private float d;
    private SharedPreferences prefs;
    private LinearLayout box;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        d = getResources().getDisplayMetrics().density;
        prefs = getSharedPreferences("qatra", MODE_PRIVATE);
        shownWho = Profile.who(this);

        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(22), dp(48), dp(22), dp(32));

        TextView title = text("التأثيرات", 36);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(title);
        button("👤  أنت وهاتفك", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new android.content.Intent(EffectsActivity.this, SetupActivity.class));
            }
        });
        if (DropService.instance == null) {
            button("⚠️  فعّل FLUX: دليل الخطوات", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new android.content.Intent(EffectsActivity.this, GuideActivity.class));
                }
            });
        }
        pickPanel();
        slider();
        int pw = getResources().getDisplayMetrics().widthPixels - dp(44);
        card("fx_unlock", Art.unlock(pw, dp(160), d), new Runnable() {
            @Override
            public void run() {
                if (ready()) DropService.instance.showUnlock(true);
            }
        });
        card("fx_cam", Art.camTap(pw, dp(160), d), new Runnable() {
            @Override
            public void run() {
                if (ready()) DropService.instance.showCamTap();
            }
        });
        card("fx_dock", Art.dockBar(pw, dp(190), d), new Runnable() {
            @Override
            public void run() {
                if (ready()) DropService.instance.showDockBar();
            }
        }, 190);
        button("شريط التطبيقات: اختيار الـ4", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new android.content.Intent(EffectsActivity.this, DockAppsActivity.class));
            }
        });
        card("fx_ripple", Art.ripples(pw, dp(160), d), new Runnable() {
            @Override
            public void run() {
                if (ready()) DropService.instance.testVolume();
            }
        });
        card("fx_bt", Art.bluetooth(pw, dp(190), d), new Runnable() {
            @Override
            public void run() {
                askBluetooth();
                if (ready()) DropService.instance.testBluetooth();
            }
        }, 190);
        card("fx_dots", Art.dots(pw, dp(160), d), new Runnable() {
            @Override
            public void run() {
                if (ready()) DropService.instance.testVolume();
            }
        });

        card("fx_call", Art.call(pw, dp(190), d), new Runnable() {
            @Override
            public void run() {
                if (ready()) DropService.instance.testCall();
            }
        }, 190);

        toggle("fx_corner", "زر الاختصارات");
        TextView corner = button("زر الاختصارات: الإعدادات", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new android.content.Intent(EffectsActivity.this, CornerActivity.class));
            }
        });

        toggle("fx_now", "Now Bar: مواعيدي القادمة");
        button(Profile.student(this) ? "تجربة: قبل الحصة" : "تجربة: قبل الموعد", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                nowKind = 0;
                tryNowBar();
            }
        });
        if (Profile.student(this)) {
            button("تجربة: أثناء الحصة", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    nowKind = 1;
                    tryNowBar();
                }
            });
            button("تجربة: ملخص الصباح", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    nowKind = 2;
                    tryNowBar();
                }
            });
        }

        TextView note = text("إذا لم تظهر التأثيرات: أوقف إمكانية الوصول لـ FLUX ثم شغّلها من جديد.", 13);
        note.setAlpha(0.55f);
        note.setPadding(0, dp(24), 0, 0);
        box.addView(note);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setFitsSystemWindows(true);
        scroll.addView(box);
        android.widget.FrameLayout root = new android.widget.FrameLayout(this);
        root.addView(new LiquidBg(this, new int[]{0xFF3A1B7A, 0xFF150F3A, 0xFF06050F}));
        root.addView(scroll);
        setContentView(root);
    }

    private int shownWho;

    @Override
    protected void onResume() {
        super.onResume();
        if (shownWho != Profile.who(this)) recreate();
    }

    // بطاقة ميزة: صورة توضيحية ، لمسة = تشغيل/إيقاف ، ▶ = تجربة
    private void card(final String key, Bitmap pic, final Runnable test) {
        card(key, pic, test, 160);
    }

    private void card(final String key, Bitmap pic, final Runnable test, int heightDp) {
        final FrameLayout f = new FrameLayout(this);
        final ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.FIT_XY);
        iv.setImageBitmap(pic);
        f.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        TextView play = new TextView(this);
        play.setText("▶");
        play.setTextSize(16);
        play.setTextColor(Color.WHITE);
        play.setGravity(Gravity.CENTER);
        GradientDrawable pg = new GradientDrawable();
        pg.setShape(GradientDrawable.OVAL);
        pg.setColor(0x80000000);
        pg.setStroke(dp(1), 0x99FFFFFF);
        play.setBackground(pg);
        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(dp(44), dp(44));
        pl.gravity = Gravity.BOTTOM | Gravity.LEFT;
        pl.leftMargin = dp(12);
        pl.bottomMargin = dp(12);
        f.addView(play, pl);
        final TextView tick = new TextView(this);
        tick.setTextSize(16);
        tick.setTextColor(Color.WHITE);
        tick.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(dp(34), dp(34));
        tl.gravity = Gravity.TOP | Gravity.RIGHT;
        tl.rightMargin = dp(12);
        tl.topMargin = dp(12);
        f.addView(tick, tl);
        final Runnable look = new Runnable() {
            @Override
            public void run() {
                boolean on = prefs.getBoolean(key, true);
                iv.setAlpha(on ? 1f : 0.35f);
                tick.setText(on ? "✓" : "");
                GradientDrawable g = new GradientDrawable();
                g.setShape(GradientDrawable.OVAL);
                g.setColor(on ? 0xCC8A5BFF : 0x33000000);
                g.setStroke(dp(1), 0x99FFFFFF);
                tick.setBackground(g);
                GradientDrawable fr = new GradientDrawable();
                fr.setCornerRadius(dp(24));
                fr.setStroke(dp(on ? 3 : 1), on ? 0xFFFFFFFF : 0x44FFFFFF);
                f.setBackground(fr);
            }
        };
        look.run();
        f.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean on = !prefs.getBoolean(key, true);
                prefs.edit().putBoolean(key, on).apply();
                look.run();
                if (on) test.run();
            }
        });
        play.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                test.run();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(heightDp));
        lp.topMargin = dp(18);
        box.addView(f, lp);
    }

    private void askBluetooth() {
        if (android.os.Build.VERSION.SDK_INT >= 31
                && checkSelfPermission("android.permission.BLUETOOTH_CONNECT") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT"}, 7);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code == 8) {
            if (res.length > 0 && res[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) tryNowBar();
            else Toast.makeText(this, "اسمح بالإشعارات لـ FLUX من الإعدادات", Toast.LENGTH_LONG).show();
            return;
        }
        if (DropService.instance != null) DropService.instance.watchBluetooth();
    }

    private final ImageView[] cards = new ImageView[3];

    // اختيار لوحة الصوت بالصور فقط
    private void pickPanel() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        row.setPadding(0, dp(20), 0, 0);
        for (int i = 0; i < 3; i++) {
            final int mode = i;
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.FIT_XY);
            iv.setImageBitmap(preview(i));
            cards[i] = iv;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(104), dp(300));
            lp.leftMargin = dp(5);
            lp.rightMargin = dp(5);
            row.addView(iv, lp);
            iv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    prefs.edit().putInt("vp_mode", mode).apply();
                    frames();
                    if (mode != 2) {
                        if (DropService.instance != null) DropService.instance.demoPanel();
                        else Toast.makeText(EffectsActivity.this, "🔌", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }
        box.addView(row);
        frames();
    }

    private void frames() {
        int cur = prefs.getInt("vp_mode", 0);
        for (int i = 0; i < 3; i++) {
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(24));
            g.setStroke(dp(i == cur ? 3 : 1), i == cur ? 0xFFFFFFFF : 0x44FFFFFF);
            cards[i].setBackground(g);
            cards[i].setAlpha(i == cur ? 1f : 0.62f);
        }
    }

    private Bitmap preview(int mode) {
        int w = dp(104), h = dp(300);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int[] cols = mode == 1 ? new int[]{0xFFEEF2F7, 0xFF9AA4B2}
                : mode == 2 ? new int[]{0xFF3A3F4A, 0xFF1B1E26} : new int[]{0xFF1B1F27, 0xFF07080B};
        p.setShader(new LinearGradient(0, 0, w, h, cols[0], cols[1], Shader.TileMode.CLAMP));
        c.drawRoundRect(new RectF(0, 0, w, h), dp(24), dp(24), p);
        p.setShader(null);
        if (mode == 2) {
            // شكل لوحة سامسونج الأصلية
            float cx = w / 2f, top = dp(60), hh = dp(170), ww = dp(34);
            p.setColor(0xF2FFFFFF);
            c.drawRoundRect(new RectF(cx - ww / 2, top, cx + ww / 2, top + hh), ww / 2, ww / 2, p);
            p.setColor(0xFF6B7A99);
            c.drawRoundRect(new RectF(cx - ww / 2 + dp(4), top + hh * 0.38f, cx + ww / 2 - dp(4), top + hh - dp(4)), ww / 2 - dp(4), ww / 2 - dp(4), p);
            p.setColor(0xFFFFFFFF);
            c.drawCircle(cx, top + hh + dp(26), dp(14), p);
        } else {
            VolumeView.paint(c, w, h, d, 0.62f, mode, 0f, 1.7f);
        }
        return b;
    }

    private int nowKind;

    private void tryNowBar() {
        if (android.os.Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 8);
            return;
        }
        NowBar.test(this, nowKind);
        Toast.makeText(this, "أقفل الشاشة الآن ثم أضئها", Toast.LENGTH_LONG).show();
    }

    private boolean ready() {
        if (DropService.instance == null) {
            startActivity(new android.content.Intent(this, GuideActivity.class));
            return false;
        }
        return true;
    }

    private void section(String s) {
        TextView t = text(s, 18);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(30), 0, 0);
        box.addView(t);
    }

    private void toggle(final String key, final String label) {
        final TextView t = button(label, null);
        refresh(t, key, label);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.edit().putBoolean(key, !prefs.getBoolean(key, true)).apply();
                refresh(t, key, label);
            }
        });
    }

    private void refresh(TextView t, String key, String label) {
        t.setText((prefs.getBoolean(key, true) ? "✅  " : "⬜  ") + label);
    }

    private void slider() {
        final TextView label = text("", 15);
        label.setPadding(0, dp(18), 0, dp(4));
        box.addView(label);
        SeekBar bar = new SeekBar(this);
        bar.setMax(80);
        int saved = prefs.getInt("vol_y", 50);
        bar.setProgress(saved - 10);
        label.setText("مكان اللوحة والتأثير: " + saved + "%");
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                prefs.edit().putInt("vol_y", progress + 10).apply();
                label.setText("مكان اللوحة والتأثير: " + (progress + 10) + "%");
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) { }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                if (prefs.getInt("vp_mode", 0) != 2 && DropService.instance != null) DropService.instance.demoPanel();
            }
        });
        box.addView(bar);
    }

    private TextView text(String s, int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private TextView button(String label, View.OnClickListener click) {
        TextView b = text(label, 16);
        GradientDrawable glass = new GradientDrawable();
        glass.setColor(0x26FFFFFF);
        glass.setCornerRadius(dp(26));
        glass.setStroke(dp(1), 0x55FFFFFF);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x66FFFFFF), glass, null));
        b.setPadding(dp(18), dp(18), dp(18), dp(18));
        if (click != null) b.setOnClickListener(click);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(14);
        box.addView(b, p);
        return b;
    }

    private int dp(int v) {
        return (int) (v * d);
    }
}
