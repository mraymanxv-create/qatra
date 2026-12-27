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
        t.setBackground(glass(c, strong ? 0x558A5BFF : 0x26FFFFFF, strong ? 0x99FFFFFF : 0x55FFFFFF, 24));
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
    static LinearLayout chips(final Context c, String[] labels, int selected, final Choose ch) {
        final LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        for (int i = 0; i < labels.length; i++) {
            final int k = i;
            TextView t = text(c, labels[i], 14, Color.WHITE, false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(c, 6), dp(c, 11), dp(c, 6), dp(c, 11));
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -2, 1f);
            l.setMargins(dp(c, 3), 0, dp(c, 3), 0);
            row.addView(t, l);
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    mark(c, row, k);
                    ch.on(k);
                }
            });
        }
        mark(c, row, selected);
        return row;
    }

    private static void mark(Context c, LinearLayout row, int sel) {
        for (int i = 0; i < row.getChildCount(); i++) {
            boolean on = i == sel;
            row.getChildAt(i).setBackground(glass(c, on ? 0x668A5BFF : 0x1FFFFFFF, on ? 0xFFB9A2FF : 0x44FFFFFF, 16));
        }
    }

    // يلفّ المحتوى بخلفية الصفحات الزجاجية مع تمرير
    static View page(Activity a, LinearLayout box) {
        a.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        ScrollView scroll = new ScrollView(a);
        scroll.setFillViewport(true);
        scroll.setFitsSystemWindows(true);
        scroll.addView(box);
        FrameLayout root = new FrameLayout(a);
        root.addView(new LiquidBg(a, new int[]{0xFF2A1B6A, 0xFF120E33, 0xFF06050F}));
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
