package com.qatra.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

// الشكل الموحد للصفحات: عنوان، بطاقات زجاجية، مفتاح، وأيقونات مرسومة بالكود
final class Design {
    static final int BELL = 0, HAND = 1, GRID = 2, USER = 3, CHEVRON = 4;

    static final class Icon extends View {
        private final int kind, color;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Icon(Context c, int kind, int color) {
            super(c);
            this.kind = kind;
            this.color = color;
        }

        @Override
        protected void onDraw(Canvas c) {
            // كل الرسوم على شبكة 24 × 24
            float k = Math.min(getWidth(), getHeight()) / 24f;
            c.translate((getWidth() - 24 * k) / 2f, (getHeight() - 24 * k) / 2f);
            c.scale(k, k);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.6f);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setColor(color);
            Path a = new Path();
            if (kind == BELL) {
                a.moveTo(4, 18);
                a.lineTo(6, 16);
                a.lineTo(6, 11);
                a.cubicTo(6, 3, 18, 3, 18, 11);
                a.lineTo(18, 16);
                a.lineTo(20, 18);
                a.close();
                c.drawPath(a, p);
                c.drawLine(10, 21, 14, 21, p);
            } else if (kind == HAND) {
                a.moveTo(9, 13);
                a.lineTo(9, 5);
                a.cubicTo(9, 2.6f, 12.6f, 2.6f, 12.6f, 5);
                a.lineTo(12.6f, 10);
                a.lineTo(17.5f, 11.3f);
                a.cubicTo(19, 11.8f, 19.4f, 13, 19.2f, 14.3f);
                a.lineTo(18, 21);
                a.lineTo(11, 21);
                a.lineTo(6, 15);
                a.cubicTo(5, 13.4f, 7, 12, 9, 13.5f);
                c.drawPath(a, p);
            } else if (kind == GRID) {
                c.drawRoundRect(new RectF(4, 4, 11, 11), 2, 2, p);
                c.drawRoundRect(new RectF(13, 4, 20, 11), 2, 2, p);
                c.drawRoundRect(new RectF(4, 13, 11, 20), 2, 2, p);
                c.drawCircle(16.5f, 16.5f, 3.6f, p);
            } else if (kind == USER) {
                c.drawCircle(12, 8, 4, p);
                c.drawArc(new RectF(4, 14, 20, 28), 190, 160, false, p);
            } else {
                a.moveTo(14.5f, 6);
                a.lineTo(8.5f, 12);
                a.lineTo(14.5f, 18);
                c.drawPath(a, p);
            }
        }
    }

    static final class Toggle extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean on;

        Toggle(Context c) {
            super(c);
        }

        void set(boolean value) {
            on = value;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), r = h / 2f;
            p.setColor(on ? 0xFF8A5BFF : 0x33FFFFFF);
            c.drawRoundRect(new RectF(0, 0, w, h), r, r, p);
            p.setColor(Color.WHITE);
            c.drawCircle(on ? r : w - r, r, r - h * 0.11f, p);
        }
    }

    static void tap(View v) {
        v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }

    static LinearLayout page(Activity a, String title, String sub) {
        LinearLayout box = Ui.column(a);
        box.setPadding(Ui.dp(a, 22), Ui.dp(a, 44), Ui.dp(a, 22), Ui.dp(a, 32));
        box.addView(Ui.text(a, title, 32, Color.WHITE, true));
        box.addView(Ui.text(a, sub, 14, 0x99FFFFFF, false), Ui.lp(a, 2));
        return box;
    }

    static void show(Activity a, LinearLayout box) {
        ScrollView scroll = new ScrollView(a);
        scroll.setId(android.R.id.list);
        scroll.setFillViewport(true);
        scroll.setFitsSystemWindows(true);
        scroll.addView(box);
        FrameLayout root = new FrameLayout(a);
        root.addView(new LiquidBg(a, new int[]{0xFF3A1B7A, 0xFF150F3A, 0xFF06050F}));
        root.addView(scroll);
        a.setContentView(root);
    }

    static LinearLayout card(Context c, LinearLayout box, int top) {
        LinearLayout k = new LinearLayout(c);
        k.setOrientation(LinearLayout.VERTICAL);
        k.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        k.setBackground(Ui.glass(c, 0x17FFFFFF, 0x3DFFFFFF, 26));
        k.setPadding(Ui.dp(c, 10), Ui.dp(c, 10), Ui.dp(c, 10), Ui.dp(c, 10));
        box.addView(k, Ui.lp(c, top));
        return k;
    }

    // صف: أيقونة ، عنوان وشرح ، ثم ما يوضع في الطرف
    static LinearLayout row(Context c, int icon, int color, String title, String sub, View end) {
        LinearLayout r = new LinearLayout(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        r.setPadding(Ui.dp(c, 8), Ui.dp(c, 10), Ui.dp(c, 8), Ui.dp(c, 6));
        if (icon >= 0) {
            FrameLayout frame = new FrameLayout(c);
            frame.setBackground(Ui.glass(c, 0x14FFFFFF, 0x33FFFFFF, 18));
            frame.addView(new Icon(c, icon, color), new FrameLayout.LayoutParams(Ui.dp(c, 30), Ui.dp(c, 30), Gravity.CENTER));
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(Ui.dp(c, 54), Ui.dp(c, 54));
            l.setMarginEnd(Ui.dp(c, 14));
            r.addView(frame, l);
        }
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(Ui.text(c, title, 17, Color.WHITE, true));
        if (sub != null) words.addView(Ui.text(c, sub, 12, 0x99FFFFFF, false), Ui.lp(c, 3));
        r.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));
        if (end != null) {
            boolean toggle = end instanceof Toggle;
            boolean chevron = end instanceof Icon;
            LinearLayout.LayoutParams l = toggle ? new LinearLayout.LayoutParams(Ui.dp(c, 50), Ui.dp(c, 29))
                    : chevron ? new LinearLayout.LayoutParams(Ui.dp(c, 22), Ui.dp(c, 22))
                    : new LinearLayout.LayoutParams(-2, -2);
            l.setMarginStart(Ui.dp(c, 8));
            r.addView(end, l);
        }
        return r;
    }

    static View chevron(Context c) {
        return new Icon(c, CHEVRON, 0x88FFFFFF);
    }

    // بطاقة تنقلك إلى صفحة
    static void link(Context c, LinearLayout box, int top, int icon, int color, String title, String sub,
                     final Runnable go) {
        LinearLayout k = card(c, box, top);
        k.addView(row(c, icon, color, title, sub, chevron(c)));
        k.setPadding(Ui.dp(c, 8), Ui.dp(c, 12), Ui.dp(c, 8), Ui.dp(c, 16));
        k.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tap(v);
                go.run();
            }
        });
    }

    static TextView pill(Context c, String s, final Runnable go) {
        TextView t = Ui.button(c, s, false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tap(v);
                go.run();
            }
        });
        t.setTextSize(13);
        t.setPadding(Ui.dp(c, 6), Ui.dp(c, 11), Ui.dp(c, 6), Ui.dp(c, 11));
        return t;
    }

    // صف أزرار صغيرة متساوية
    static LinearLayout pills(Context c, TextView... all) {
        LinearLayout r = new LinearLayout(c);
        r.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        for (TextView t : all) {
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -2, 1f);
            l.setMargins(Ui.dp(c, 3), 0, Ui.dp(c, 3), 0);
            r.addView(t, l);
        }
        return r;
    }
}
