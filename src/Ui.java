package com.qatra.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

// أدوات واجهة صغيرة مشتركة بين صفحات الكائن
final class Ui {
    interface Choose {
        void on(int index);
    }

    static int dp(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable glass(Context c, int fill, int stroke, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setStroke(dp(c, 1), stroke);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    static TextView text(Context c, String s, int sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    static LinearLayout.LayoutParams lp(Context c, int topDp) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2);
        l.topMargin = dp(c, topDp);
        return l;
    }

    static TextView button(Context c, String s, boolean strong, View.OnClickListener l) {
        TextView t = text(c, s, 16, Color.WHITE, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 14), dp(c, 14), dp(c, 14), dp(c, 14));
        t.setBackground(new LiquidGlass.Backing(c, strong ? LiquidGlass.STRONG : LiquidGlass.NORMAL, 24));
        LiquidGlass.press(t);
        t.setOnClickListener(l);
        return t;
    }

    static EditText edit(Context c, String hint, boolean multi) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setHintTextColor(0x77FFFFFF);
        e.setTextColor(Color.WHITE);
        e.setTextSize(16);
        e.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        e.setBackground(glass(c, 0x22FFFFFF, 0x55FFFFFF, 18));
        e.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        if (multi) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setMinLines(2);
            e.setMaxLines(6);
        } else {
            e.setInputType(InputType.TYPE_CLASS_TEXT);
            e.setSingleLine(true);
        }
        return e;
    }

    // صف خيارات: ينتقي واحداً منها ويلوّنه
    static LinearLayout chips(Context c, String[] labels, int selected, Choose ch) {
        return new LiquidChips(c, labels, selected, ch);
    }

    // يلفّ المحتوى بخلفية الصفحات الزجاجية مع تمرير
    static View page(Activity a, LinearLayout box) {
        a.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        ScrollView scroll = new ScrollView(a);
        scroll.setFillViewport(true);
        scroll.setFitsSystemWindows(true);
        scroll.addView(box);
        FrameLayout root = new FrameLayout(a);
        root.addView(new LiquidBg(a, new int[]{0xFF0F2050, 0xFF08102A, 0xFF03050D}));
        root.addView(scroll);
        return root;
    }

    static LinearLayout column(Activity a) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(a, 20), dp(a, 28), dp(a, 20), dp(a, 28));
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return box;
    }
}
