package com.qatra.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

// صفحة الكائن: الشكل، الذكاء الاصطناعي، المنبه، وروابط الملاحظات والجدول والتذكيرات.
// تظهر أيضاً عند إضافة الودجت إلى الشاشة الرئيسية.
public class CreatureActivity extends Activity {
    private static final int[] LEADS = {10, 15, 30, 45, 60};
    private ImageView prev;
    private SharedPreferences sp;

    private void refresh() {
        prev.setImageBitmap(Store.shape(this) == 1 ? BallArt.renderWide(this) : BallArt.render(400));
        BallWidget.updateAll(this);
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        sp = Store.sp(this);
        int wid = getIntent().getIntExtra("appWidgetId", 0);
        if (wid != 0) {
            Intent r = new Intent();
            r.putExtra("appWidgetId", wid);
            setResult(RESULT_OK, r);
        }
        LinearLayout box = Ui.column(this);
        box.addView(Ui.text(this, "الكائن", 28, Color.WHITE, true));

        prev = new ImageView(this);
        prev.setAdjustViewBounds(true);
        prev.setMaxHeight(Ui.dp(this, 150));
        box.addView(prev, Ui.lp(this, 10));

        // الشكل
        box.addView(Ui.text(this, "الشكل على الشاشة الرئيسية", 15, 0xBBFFFFFF, false), Ui.lp(this, 12));
        box.addView(Ui.chips(this, new String[]{"1 × 1  كرة فقط", Profile.student(this) ? "2 × 1  كرة مع الحصة التالية" : "2 × 1  كرة عريضة"}, Store.shape(this), new Ui.Choose() {
            @Override
            public void on(int i) {
                sp.edit().putInt("c_shape", i).apply();
                refresh();
            }
        }), Ui.lp(this, 8));
        box.addView(Ui.text(this, "عند اختيار 2 × 1 مدّد الودجت على الشاشة الرئيسية ليملأ خانتين.", 12, 0x88FFFFFF, false), Ui.lp(this, 6));

        // الصفحات
        box.addView(Ui.button(this, "✎  ملاحظاتي", false, open(NotesActivity.class)), Ui.lp(this, 18));
        if (Profile.student(this)) box.addView(Ui.button(this, "📅  جدولي", false, open(TimetableActivity.class)), Ui.lp(this, 8));
        box.addView(Ui.button(this, "⏰  تذكيراتي", false, open(RemindersActivity.class)), Ui.lp(this, 8));

        final EditText key = Ui.edit(this, "الصق مفتاح Gemini هنا", false);
        key.setText(Store.key(this));
        if (Profile.student(this)) {
            // منبه الجدول
            box.addView(Ui.text(this, "منبه الجدول: قبل الحصة بـ", 15, 0xBBFFFFFF, false), Ui.lp(this, 20));
            int lead = Store.lead(this), sel = 2;
            String[] ll = new String[LEADS.length];
            for (int i = 0; i < LEADS.length; i++) {
                ll[i] = LEADS[i] + " د";
                if (LEADS[i] == lead) sel = i;
            }
            box.addView(Ui.chips(this, ll, sel, new Ui.Choose() {
                @Override
                public void on(int i) {
                    sp.edit().putInt("c_lead", LEADS[i]).apply();
                }
            }), Ui.lp(this, 8));
            box.addView(Ui.chips(this, new String[]{"بداية الصباح والمساء", "كل الحصص", "بدون منبه"}, Store.mode(this), new Ui.Choose() {
                @Override
                public void on(int i) {
                    sp.edit().putInt("c_mode", i).apply();
                }
            }), Ui.lp(this, 8));

            // مفتاح Gemini
            box.addView(Ui.text(this, "الذكاء الاصطناعي لقراءة الصور (Gemini)", 15, 0xBBFFFFFF, false), Ui.lp(this, 20));
            key.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            box.addView(key, Ui.lp(this, 8));
            box.addView(Ui.button(this, "حفظ المفتاح", false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sp.edit().putString("c_key", key.getText().toString().trim()).apply();
                    Toast.makeText(CreatureActivity.this, "تم حفظ المفتاح", Toast.LENGTH_SHORT).show();
                }
            }), Ui.lp(this, 8));
            box.addView(Ui.button(this, "احصل على مفتاح مجاني", false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")));
                    } catch (Throwable t) {
                        Toast.makeText(CreatureActivity.this, "افتح aistudio.google.com/apikey في المتصفح", Toast.LENGTH_LONG).show();
                    }
                }
            }), Ui.lp(this, 8));
            TextView hint = Ui.text(this, "الصورة تُرسل إلى Google لقراءتها فقط عند اختيارك صورة الجدول. المفتاح يبقى على هاتفك.", 12, 0x88FFFFFF, false);
            box.addView(hint, Ui.lp(this, 8));
        }

        TextView done = Ui.button(this, "✓", true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sp.edit().putString("c_key", key.getText().toString().trim()).apply();
                BallWidget.updateAll(CreatureActivity.this);
                finish();
            }
        });
        done.setTextSize(26);
        done.setGravity(Gravity.CENTER);
        box.addView(done, Ui.lp(this, 24));

        setContentView(Ui.page(this, box));
        refresh();
    }

    private View.OnClickListener open(final Class<?> k) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(CreatureActivity.this, k));
            }
        };
    }
}
