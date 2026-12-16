package com.qatra.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

// الكرة الزجاجية: جسم متدرج ولمعة وعينان وابتسامة
final class BallArt {
    static Bitmap render(int s) {
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float cx = s / 2f, cy = s / 2f, r = s * 0.45f;
        p.setShader(new RadialGradient(cx - r * 0.35f, cy - r * 0.45f, r * 1.5f,
                new int[]{0xFFFFFFFF, 0xFF9FE8FF, 0xFF3D7BFF}, new float[]{0f, 0.28f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(s * 0.012f);
        p.setColor(0x66FFFFFF);
        c.drawCircle(cx, cy, r, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x99FFFFFF);
        c.save();
        c.rotate(-30, cx - r * 0.42f, cy - r * 0.55f);
        c.drawOval(new RectF(cx - r * 0.62f, cy - r * 0.68f, cx - r * 0.22f, cy - r * 0.44f), p);
        c.restore();
        p.setColor(0xFF2A2350);
        float ex = r * 0.34f, ey = cy - r * 0.04f;
        c.drawOval(new RectF(cx - ex - s * 0.04f, ey - s * 0.06f, cx - ex + s * 0.04f, ey + s * 0.06f), p);
        c.drawOval(new RectF(cx + ex - s * 0.04f, ey - s * 0.06f, cx + ex + s * 0.04f, ey + s * 0.06f), p);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(cx - ex + s * 0.012f, ey - s * 0.025f, s * 0.014f, p);
        c.drawCircle(cx + ex + s * 0.012f, ey - s * 0.025f, s * 0.014f, p);
        p.setColor(0xFF2A2350);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(s * 0.02f);
        p.setStrokeCap(Paint.Cap.ROUND);
        c.drawArc(new RectF(cx - s * 0.07f, ey + s * 0.03f, cx + s * 0.07f, ey + s * 0.13f), 20, 140, false, p);
        return b;
    }
}
