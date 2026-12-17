package com.qatra.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

// شاشة تحميل: مجرة FLUX المنقطة ذات الأذرع الخمسة تدور مع نص الحالة
final class LoadingView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final long t0 = SystemClock.uptimeMillis();
    private final float d;
    private String msg;

    LoadingView(Context c, String msg) {
        super(c);
        this.msg = msg;
        d = c.getResources().getDisplayMetrics().density;
    }

    void setMessage(String m) {
        msg = m;
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(0xE606050F);
        float t = (SystemClock.uptimeMillis() - t0) / 1000f;
        float cx = getWidth() / 2f, cy = getHeight() * 0.42f;
        float R = Math.min(getWidth(), getHeight()) * 0.2f;
        float rot = t * 130f;
        p.setStyle(Paint.Style.FILL);
        float[] hsv = new float[3];
        hsv[1] = 0.55f;
        hsv[2] = 1f;
        for (int arm = 0; arm < 5; arm++) {
            for (int j = 0; j < 16; j++) {
                float f = j / 15f;
                float r = R * (0.1f + 0.9f * f);
                double a = Math.toRadians(arm * 72 + f * 210 + rot);
                hsv[0] = (arm * 72 + f * 90 + t * 40) % 360;
                p.setColor(Color.HSVToColor((int) (90 + 165 * f), hsv));
                c.drawCircle(cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r, (1.4f + 4.6f * f) * d, p);
            }
        }
        p.setColor(0xFFFFFFFF);
        c.drawCircle(cx, cy, 5 * d, p);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(17 * d);
        p.setColor(0xCCFFFFFF);
        p.setAlpha((int) (170 + 85 * Math.sin(t * 3)));
        c.drawText(msg, cx, cy + R + 56 * d, p);
        postInvalidateOnAnimation();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        return true;
    }
}
