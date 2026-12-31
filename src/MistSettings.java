package com.qatra.app;

import android.app.Activity;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.util.Arrays;

// تخصيص الودجات الضبابية: معاينة حية وتحديث فوري للمثبّتة
public class MistSettings extends Activity {
    private final ImageView[] prev = new ImageView[6];

    private void paint() {
        for (int i = 0; i < prev.length; i++) prev[i].setImageBitmap(MistArt.preview(this, i));
    }

    private ImageView picture(int type) {
        ImageView v = new ImageView(this);
        v.setAdjustViewBounds(true);
        prev[type] = v;
        return v;
    }

    private void line(LinearLayout card, int... types) {
        LinearLayout row = new LinearLayout(this);
        for (int type : types) {
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -2, 1f);
            row.addView(picture(type), l);
        }
        card.addView(row, Ui.lp(this, 8));
    }

    private void choice(LinearLayout box, String title, String[] names, final String key, int def) {
        LinearLayout card = Design.card(this, box, 14);
        card.addView(Ui.text(this, title, 15, 0xFFFFFFFF, true), Ui.lp(this, 2));
        int now = Store.sp(this).getInt(key, def);
        if (now < 0 || now >= names.length) now = def;
        card.addView(Ui.chips(this, names, now, new Ui.Choose() {
            @Override
            public void on(int index) {
                Store.sp(MistSettings.this).edit().putInt(key, index).apply();
                paint();
                MistWidget.refresh(MistSettings.this, true);
            }
        }), Ui.lp(this, 10));
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout box = Design.page(this, "الودجات الضبابية", "اللون والخط وقوة التدرّج");
        LinearLayout show = Design.card(this, box, 20);
        line(show, MistWidget.WEEK);
        line(show, MistWidget.OVERLAP, MistWidget.DISC, MistWidget.ARC);
        line(show, MistWidget.CAPSULE);
        LinearLayout tall = new LinearLayout(this);
        tall.setGravity(android.view.Gravity.CENTER);
        tall.addView(picture(MistWidget.STACK), new LinearLayout.LayoutParams(Ui.dp(this, 120), -2));
        show.addView(tall, Ui.lp(this, 8));

        choice(box, "لون الأرقام", MistArt.NUM_NAMES, "m_num", 0);
        choice(box, "لون التمييز", MistArt.ACCENT_NAMES, "m_acc", 0);
        choice(box, "خط الأرقام", MistArt.FONT_NAMES, "m_font", 0);
        choice(box, "نظام الأرقام", MistArt.DIGIT_NAMES, "m_hindi", 0);
        // خيار الرقعة يظهر فقط إن كان خطها مرفقاً فعلاً داخل التطبيق
        String[] arabic = MistArt.ruqaa(this) != null ? MistArt.ARABIC_NAMES : Arrays.copyOf(MistArt.ARABIC_NAMES, 4);
        choice(box, "خط الأيام والشهور", arabic, "m_ar", 0);
        choice(box, "قوة التدرّج", MistArt.FADE_NAMES, "m_fade", 1);
        choice(box, "القوس يعرض", MistArt.ARC_NAMES, "m_arc", 0);
        Design.show(this, box);
        paint();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (prev[0] != null) paint();
    }
}
