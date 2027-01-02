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

    private int cat;
    private String built;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        d = getResources().getDisplayMetrics().density;
        prefs = getSharedPreferences("qatra", MODE_PRIVATE);
        cat = getIntent().getIntExtra("cat", 0);
        built = signature();
        if (cat == 1) gestures();
        else if (cat == 2) buttons();
        else hub();
        Design.show(this, box);
    }

    private String signature() {
        return Profile.who(this) + "|" + (DropService.instance != null) + "|" + Store.paused(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!built.equals(signature())) recreate();
    }

    private void open(int which) {
        startActivity(new android.content.Intent(this, EffectsActivity.class).putExtra("cat", which));
    }

    private void hub() {
        box = Design.page(this, "التأثيرات", "اختر القسم");
        final boolean live = DropService.instance != null;
        LinearLayout status = Design.card(this, box, 20);
        final boolean quiet = Store.paused(this);
        status.addView(Design.row(this, -1, 0, !live ? "FLUX غير مفعّل" : quiet ? "FLUX في هدوء مؤقت" : "FLUX مفعّل ويعمل",
                live ? null : "اضغط لعرض الخطوات",
                Ui.text(this, "●", 14, live && !quiet ? 0xFF4ADE80 : 0xFFFFB347, false)));
        PauseRow.add(this, status, new Runnable() {
            @Override
            public void run() {
                recreate();
            }
        });
        if (!live) status.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new android.content.Intent(EffectsActivity.this, GuideActivity.class));
            }
        });
        Design.link(this, box, 14, Design.HAND, 0xFFB28CFF, "الإيماءات", "فتح القفل، الكاميرا، شريط التطبيقات", new Runnable() {
            @Override
            public void run() {
                open(1);
            }
        });
        Design.link(this, box, 14, Design.GRID, 0xFFFF6FC0, "الأزرار واللوحات", "زر الاختصارات، الصوت، Now Bar", new Runnable() {
            @Override
            public void run() {
                open(2);
            }
        });
        Design.link(this, box, 14, Design.BELL, 0xFF6FD6FF, "المساعد الصوتي", "قل: انزل، افتح إنستقرام، اضغط على إعجاب", new Runnable() {
            @Override
            public void run() {
                startActivity(new android.content.Intent(EffectsActivity.this, VoiceSettings.class));
            }
        });
        Design.link(this, box, 14, Design.GRID, 0xFF8FB8FF, "وضع المكتب الزجاجي", "ساعة وطقس وموعدك أثناء الشحن", new Runnable() {
            @Override
            public void run() {
                startActivity(new android.content.Intent(EffectsActivity.this, StandbySettings.class));
            }
        });
        Design.link(this, box, 36, Design.USER, 0xFF5CF2FF, "أنت وهاتفك", "ما يناسبك ويعمل على هاتفك", new Runnable() {
            @Override
            public void run() {
                startActivity(new android.content.Intent(EffectsActivity.this, SetupActivity.class));
            }
        });
        backupCard();
    }

    // ===== بياناتي وإعداداتي =====
    private static final int SAVE = 41, OPEN = 42;

    private void backupCard() {
        LinearLayout k = Design.card(this, box, 14);
        k.addView(Design.row(this, -1, 0, "بياناتي وإعداداتي",
                "ملف واحد لجدولك وملاحظاتك وإعداداتك. مفتاح Gemini لا يُحفظ فيه حفاظاً على أمانه.", null));
        k.addView(Design.pills(this,
                Design.pill(this, "حفظ نسخة احتياطية", new Runnable() {
                    @Override
                    public void run() {
                        pick(android.content.Intent.ACTION_CREATE_DOCUMENT, "application/json", SAVE);
                    }
                }),
                Design.pill(this, "استعادة نسخة", new Runnable() {
                    @Override
                    public void run() {
                        pick(android.content.Intent.ACTION_OPEN_DOCUMENT, "*/*", OPEN);
                    }
                })), Ui.lp(this, 8));
    }

    private void pick(String action, String type, int code) {
        android.content.Intent i = new android.content.Intent(action);
        i.addCategory(android.content.Intent.CATEGORY_OPENABLE);
        i.setType(type);
        if (code == SAVE) i.putExtra(android.content.Intent.EXTRA_TITLE, "FLUX-backup.json");
        try {
            startActivityForResult(i, code);
        } catch (Throwable t) {
            Toast.makeText(this, "لا يوجد منتقي ملفات على الهاتف", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int code, int result, android.content.Intent data) {
        super.onActivityResult(code, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        if (code == SAVE) Backup.save(this, data.getData());
        else if (code == OPEN) Backup.restore(this, data.getData(), new Runnable() {
            @Override
            public void run() {
                recreate();
            }
        });
    }

    private void gestures() {
        box = Design.page(this, "الإيماءات", "المس الصورة لتجربتها");
        int pw = getResources().getDisplayMetrics().widthPixels - dp(64);
        card("fx_unlock", "دوامة الفتح", "تخرج من الكاميرا عند فتح القفل", Art.unlock(pw, dp(160), d), 160, new Runnable() {
            @Override
            public void run() {
                if (ready()) DropService.instance.showUnlock(true);
            }
        });
        card("fx_cam", "لمسة الكاميرا", "حلقات وشرارات عند الضغط", Art.camTap(pw, dp(160), d), 160, new Runnable() {
            @Override
            public void run() {
                if (ready()) DropService.instance.showCamTap();
            }
        });
        LinearLayout dock = card("fx_dock", "شريط التطبيقات", "أربعة تطبيقات من الكاميرا", Art.dockBar(pw, dp(190), d), 190, new Runnable() {
            @Override
            public void run() {
                if (ready()) DropService.instance.showDockBar();
            }
        });
        dock.addView(Design.pill(this, "اختيار التطبيقات الأربعة", new Runnable() {
            @Override
            public void run() {
                startActivity(new android.content.Intent(EffectsActivity.this, DockAppsActivity.class));
            }
        }), Ui.lp(this, 8));
    }

    private void buttons() {
        box = Design.page(this, "الأزرار واللوحات", "المس الصورة لتجربتها");
        int pw = getResources().getDisplayMetrics().widthPixels - dp(64);
        box.addView(Ui.text(this, "لوحة الصوت", 17, Color.WHITE, true), Ui.lp(this, 22));
        pickPanel();
        slider();
        card("fx_ripple", "تموجات الماء", "على حافة أزرار الصوت", Art.ripples(pw, dp(160), d), 160, new Runnable() {
            @Override
            public void run() {
                if (ready()) DropService.instance.testVolume();
            }
        });
        card("fx_dots", "نقاط FLUX", "ترافق مستوى الصوت", Art.dots(pw, dp(160), d), 160, new Runnable() {
            @Override
            public void run() {
                if (ready()) DropService.instance.testVolume();
            }
        });

        LinearLayout corner = switchCard("fx_corner", "زر الاختصارات", "في زاوية الشاشة");
        corner.addView(Design.pill(this, "إعدادات الزر", new Runnable() {
            @Override
            public void run() {
                startActivity(new android.content.Intent(EffectsActivity.this, CornerActivity.class));
            }
        }), Ui.lp(this, 8));

        switchCard("fx_ring", "هالة اللوحة السريعة", "ضوء يدور حول كل زر عند سحب اللوحة");
        LinearLayout now = switchCard("fx_now", "Now Bar", "مواعيدي القادمة على شاشة القفل");
        nowStyle(now);
        if (Profile.student(this)) {
            now.addView(Design.pills(this, nowPill("قبل الحصة", 0), nowPill("أثناءها", 1), nowPill("ملخص الصباح", 2)), Ui.lp(this, 8));
        } else {
            now.addView(nowPill("تجربة", 0), Ui.lp(this, 8));
        }
    }

    // كبسولة القفل الزجاجية أو بطاقة سامسونج ، ولكل منهما خياراتها
    private void nowStyle(LinearLayout card) {
        final boolean glass = "glass".equals(prefs.getString("now_style", "glass"));
        final LinearLayout mine = new LinearLayout(this), theirs = new LinearLayout(this);
        mine.setOrientation(LinearLayout.VERTICAL);
        theirs.setOrientation(LinearLayout.VERTICAL);
        mine.setVisibility(glass ? View.VISIBLE : View.GONE);
        theirs.setVisibility(glass ? View.GONE : View.VISIBLE);
        card.addView(Ui.chips(this, new String[]{"كبسولة القفل الزجاجية", "Now Bar الأصلي"}, glass ? 0 : 1, new Ui.Choose() {
            @Override
            public void on(int i) {
                prefs.edit().putString("now_style", i == 0 ? "glass" : "native").remove("now_key").apply();
                mine.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
                theirs.setVisibility(i == 0 ? View.GONE : View.VISIBLE);
                NowBar.update(EffectsActivity.this);
            }
        }), Ui.lp(this, 8));
        final TextView label = text("", 13);
        final int saved = prefs.getInt("glass_y", 24);
        label.setText("ارتفاع الكبسولة: " + saved);
        mine.addView(label, Ui.lp(this, 10));
        SeekBar bar = new SeekBar(this);
        bar.setMax(220);
        bar.setProgress(saved);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                prefs.edit().putInt("glass_y", progress).apply();
                label.setText("ارتفاع الكبسولة: " + progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) { }

            @Override
            public void onStopTrackingTouch(SeekBar s) { }
        });
        mine.addView(bar);
        card.addView(mine);
        if (Profile.samsung()) {
            nowOption(theirs, "fx_now_dark", true, "النمط المخصّص النظيف", "أطفئه للمقارنة بالنمط القياسي");
            nowOption(theirs, "fx_now_color", false, "تجربة تلوين الكبسولة", "قد تُخرج البطاقة من Now Bar");
        }
        card.addView(theirs);
    }

    private void nowOption(LinearLayout card, final String key, final boolean def, String title, String sub) {
        final Design.Toggle t = new Design.Toggle(this);
        t.set(prefs.getBoolean(key, def));
        LinearLayout row = Design.row(this, -1, 0, title, sub, t);
        card.addView(row);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Design.tap(v);
                boolean on = !prefs.getBoolean(key, def);
                prefs.edit().putBoolean(key, on).apply();
                t.set(on);
                NowBar.update(EffectsActivity.this);
            }
        });
    }

    private TextView nowPill(String label, final int kind) {
        return Design.pill(this, label, new Runnable() {
            @Override
            public void run() {
                nowKind = kind;
                tryNowBar();
            }
        });
    }

    private void changed(String key) {
        if ("fx_corner".equals(key) && DropService.instance != null) DropService.instance.resetDock();
        if ("fx_now".equals(key)) NowBar.update(this);
    }

    private LinearLayout switchCard(final String key, String title, String sub) {
        LinearLayout k = Design.card(this, box, 14);
        final Design.Toggle t = new Design.Toggle(this);
        t.set(prefs.getBoolean(key, true));
        LinearLayout r = Design.row(this, -1, 0, title, sub, t);
        k.addView(r);
        r.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Design.tap(v);
                boolean on = !prefs.getBoolean(key, true);
                prefs.edit().putBoolean(key, on).apply();
                t.set(on);
                changed(key);
            }
        });
        return k;
    }

    // بطاقة ميزة: صورة (لمسة = تجربة) ثم العنوان والمفتاح
    private LinearLayout card(String key, String title, String sub, Bitmap pic, int heightDp, final Runnable test) {
        final LinearLayout k = switchCard(key, title, sub);
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.FIT_XY);
        iv.setImageBitmap(pic);
        iv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Design.tap(v);
                test.run();
            }
        });
        k.addView(iv, 0, new LinearLayout.LayoutParams(-1, dp(heightDp)));
        return k;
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

    private final ImageView[] cards = new ImageView[5];
    // ترتيب العرض: لوحة سامسونج في الأخير. القيمة المحفوظة 2 تبقى كما كانت
    private static final int[] PANELS = {0, 1, VolumeSkin.CRYSTAL, VolumeSkin.EDGE, 2};

    // اختيار لوحة الصوت بالصور فقط
    private void pickPanel() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(20), 0, 0);
        for (int i = 0; i < PANELS.length; i++) {
            final int mode = PANELS[i];
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.FIT_XY);
            iv.setImageBitmap(preview(mode));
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
                    if (mode != 2 && !PauseRow.blocks(EffectsActivity.this)) {
                        if (DropService.instance != null) DropService.instance.demoPanel();
                        else Toast.makeText(EffectsActivity.this, "🔌", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }
        android.widget.HorizontalScrollView scroll = new android.widget.HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(row);
        box.addView(scroll);
        frames();
    }

    private void frames() {
        int cur = prefs.getInt("vp_mode", 0);
        for (int i = 0; i < PANELS.length; i++) {
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(24));
            g.setStroke(dp(PANELS[i] == cur ? 3 : 1), PANELS[i] == cur ? 0xFFFFFFFF : 0x44FFFFFF);
            cards[i].setBackground(g);
            cards[i].setAlpha(PANELS[i] == cur ? 1f : 0.62f);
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
        if (NowBar.glass(this) && PauseRow.blocks(this)) return;
        if (checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 8);
            return;
        }
        NowBar.test(this, nowKind);
        Toast.makeText(this, "أقفل الشاشة الآن ثم أضئها", Toast.LENGTH_LONG).show();
    }

    private boolean ready() {
        if (PauseRow.blocks(this)) return false;
        if (DropService.instance == null) {
            startActivity(new android.content.Intent(this, GuideActivity.class));
            return false;
        }
        return true;
    }

    private void slider() {
        final TextView label = text("", 15);
        label.setPadding(0, dp(18), 0, dp(4));
        box.addView(label);
        SeekBar bar = new SeekBar(this);
        bar.setMax(80);
        int saved = prefs.getInt("vol_y", VolumeView.defaultY(prefs.getInt("vp_mode", 0)));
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

    private int dp(int v) {
        return (int) (v * d);
    }
}
