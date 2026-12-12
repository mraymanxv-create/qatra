package com.qatra.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

// كبسولة المؤقّت تحت الكاميرا
final class TimerView extends View {
    private final float d;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private long left, total = 1;

    TimerView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
    }

    static int widthPx(float d) {
        return (int) (128 * d);
    }

    static int heightPx(float d) {
        return (int) (40 * d);
    }

    void set(long leftMs, long totalMs) {
        left = Math.max(0, leftMs);
        total = Math.max(1, totalMs);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        RectF cap = new RectF(1.5f * d, 1.5f * d, w - 1.5f * d, h - 1.5f * d);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF05050A);
        c.drawRoundRect(cap, h / 2, h / 2, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.2f * d);
        p.setColor(0x88FFFFFF);
        c.drawRoundRect(cap, h / 2, h / 2, p);
        // الحلقة
        float r = 11 * d, cx = 8 * d + 3 * d + r, cy = h / 2;
        RectF ring = new RectF(cx - r, cy - r, cx + r, cy + r);
        p.setStrokeWidth(3 * d);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0x44FFFFFF);
        c.drawOval(ring, p);
        p.setColor(0xFFB28CFF);
        c.drawArc(ring, -90, 360f * left / total, false, p);
        // الوقت
        long s = (left + 999) / 1000;
        String t = String.format("%d:%02d", s / 60, s % 60);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        p.setTextSize(17 * d);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(t, cx + r + (w - cx - r) / 2f, cy + 6 * d, p);
    }

}
