package com.qatra.app;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.time.LocalDate;
import java.util.Arrays;

// استوديو الودجات: معاينة حية في النصف العلوي وأدوات التخصيص في الأسفل
public class MistSettings extends Activity {
    private int type;
    private ImageView prev;
    private TextView name;
    private LinearLayout tools;

    private void paint() {
        prev.setImageBitmap(MistArt.preview(this, type));
        name.setText(MistWidget.NAMES[type]);
    }

    private void changed() {
        paint();
        MistWidget.refresh(this, true);
    }

    private void choice(String title, String[] names, final String key, int def) {
        LinearLayout card = Design.card(this, tools, 12);
        card.addView(Ui.text(this, title, 15, 0xFFFFFFFF, true), Ui.lp(this, 2));
        int now = Store.sp(this).getInt(key, def);
        if (now < 0 || now >= names.length) now = def;
        card.addView(Ui.chips(this, names, now, new Ui.Choose() {
            @Override
            public void on(int index) {
                Store.sp(MistSettings.this).edit().putInt(key, index).apply();
                changed();
            }
        }), Ui.lp(this, 10));
    }

    // عنوان العدّاد وتاريخه
    private void countdown() {
        LinearLayout card = Design.card(this, tools, 12);
        final EditText title = Ui.edit(this, "عنوان العدّاد (امتحان، عطلة…)", false);
        title.setText(Store.sp(this).getString("m_cnt_title", ""));
        title.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) { }

            @Override
            public void afterTextChanged(Editable s) {
                Store.sp(MistSettings.this).edit().putString("m_cnt_title", s.toString()).apply();
                changed();
            }
        });
        card.addView(title, Ui.lp(this, 4));
        card.addView(Ui.button(this, "اختر التاريخ", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int saved = Store.sp(MistSettings.this).getInt("m_cnt_day", 0);
                LocalDate d = saved == 0 ? LocalDate.now().plusDays(1) : LocalDate.ofEpochDay(saved);
                new DatePickerDialog(MistSettings.this, new DatePickerDialog.OnDateSetListener() {
                    @Override
                    public void onDateSet(DatePicker picker, int y, int m, int day) {
                        Store.sp(MistSettings.this).edit()
                                .putInt("m_cnt_day", (int) LocalDate.of(y, m + 1, day).toEpochDay()).apply();
                        changed();
                    }
                }, d.getYear(), d.getMonthValue() - 1, d.getDayOfMonth()).show();
            }
        }), Ui.lp(this, 10));
    }

    // الأدوات الخاصة بالودجت المختارة ثم المشتركة
    private void build() {
        tools.removeAllViews();
        if (type == MistWidget.COUNT) countdown();
        if (type == MistWidget.ARC) choice("القوس يعرض", MistArt.ARC_NAMES, "m_arc", 0);
        if (type == MistWidget.HIJRI) {
            choice("تصحيح التاريخ الهجري (أيام)", new String[]{"‎-2", "‎-1", "0", "‎+1", "‎+2"}, "m_hshift", 2);
            choice("الفواصل في التاريخ", new String[]{"ظاهرة", "مخفية"}, "m_sep", 0);
        }
        choice("نمط الخلفية", MistArt.BG_NAMES, "m_bg", 0);
        choice("قوة التدرّج", MistArt.FADE_NAMES, "m_fade", 1);
        choice("لون الأرقام", MistArt.NUM_NAMES, "m_num", 0);
        choice("لون التمييز", MistArt.ACCENT_NAMES, "m_acc", 0);
        choice("خط الأرقام", MistArt.FONT_NAMES, "m_font", 0);
        choice("نظام الأرقام", MistArt.DIGIT_NAMES, "m_hindi", 0);
        // خيار الرقعة يظهر فقط إن كان خطها مرفقاً فعلاً داخل التطبيق
        String[] arabic = MistArt.ruqaa(this) != null ? MistArt.ARABIC_NAMES : Arrays.copyOf(MistArt.ARABIC_NAMES, 4);
        choice("خط الأيام والشهور", arabic, "m_ar", 0);
    }

    private void step(int by) {
        int n = MistWidget.TYPES.length;
        type = (type + by + n) % n;
        paint();
        build();
    }

    private TextView arrow(String s, final int by) {
        return Design.pill(this, s, new Runnable() {
            @Override
            public void run() {
                step(by);
            }
        });
    }

    private void pin() {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(this);
            if (m.isRequestPinAppWidgetSupported()) {
                m.requestPinAppWidget(new ComponentName(this, MistWidget.TYPES[type]), null, null);
                return;
            }
        } catch (Throwable ignored) { }
        Toast.makeText(this, "اضغط مطولاً على الشاشة الرئيسية ← الأدوات ← FLUX", Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        type = saved != null ? saved.getInt("type") : getIntent().getIntExtra("type", 0);
        if (type < 0 || type >= MistWidget.TYPES.length) type = 0;

        LinearLayout column = Ui.column(this);
        column.setPadding(Ui.dp(this, 18), Ui.dp(this, 10), Ui.dp(this, 18), 0);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        name = Ui.text(this, "", 18, 0xFFFFFFFF, true);
        name.setGravity(Gravity.CENTER);
        top.addView(name);
        prev = new ImageView(this);
        prev.setScaleType(ImageView.ScaleType.FIT_CENTER);
        top.addView(prev, new LinearLayout.LayoutParams(-1, 0, 1f));
        top.addView(Design.pills(this, arrow("السابقة", -1), Design.pill(this, "أضف إلى الشاشة", new Runnable() {
            @Override
            public void run() {
                pin();
            }
        }), arrow("التالية", 1)), Ui.lp(this, 6));
        column.addView(top, new LinearLayout.LayoutParams(-1, 0, 9f));

        ScrollView scroll = new ScrollView(this);
        tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.VERTICAL);
        tools.setPadding(0, 0, 0, Ui.dp(this, 24));
        scroll.addView(tools);
        column.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 11f));
        column.setFitsSystemWindows(true);

        FrameLayout root = new FrameLayout(this);
        root.addView(new LiquidBg(this, LiquidBg.PAGE));
        root.addView(column);
        setContentView(root);
        paint();
        build();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("type", type);
    }
}
