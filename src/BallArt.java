package com.qatra.app;

import android.graphics.Bitmap;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.Shader;

// الكرة الزجاجية: جسم متدرج ولمعة وعينان وابتسامة
final class BallArt {
    static final int WIDE_W = 800, WIDE_H = 400;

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

    private static String fit(Paint p, String s, float w) {
        int n = p.breakText(s, true, w, null);
        return n >= s.length() ? s : s.substring(0, Math.max(0, n - 1)) + "…";
    }

    // الشكل 2×1: الكرة على اليمين، وبجانبها كبسولة زجاجية فيها الحصة التالية
    static Bitmap renderWide(Context ctx) {
        Bitmap b = Bitmap.createBitmap(WIDE_W, WIDE_H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        RectF pill = new RectF(16, 76, 640, 324);
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, 76, 0, 324, 0xAA3A4A8C, 0xAA151A3A, Shader.TileMode.CLAMP));
        c.drawRoundRect(pill, 124, 124, p);
        p.setShader(new LinearGradient(0, 76, 0, 200, 0x44FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRoundRect(new RectF(40, 82, 600, 200), 100, 100, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3);
        p.setColor(0x77FFFFFF);
        c.drawRoundRect(pill, 124, 124, p);
        c.drawBitmap(render(400), 400, 0, null);

        String[] l = Store.nextLesson(ctx);
        String a, t1, t2;
        if (l != null) {
            a = "الحصة التالية • " + l[2];
            t1 = l[0];
            t2 = l[1];
        } else {
            a = "FLUX";
            t1 = "الكائن";
            t2 = "اضغط لفتحه";
        }
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.RIGHT);
        float xr = 400, mw = 340;
        p.setTypeface(Typeface.DEFAULT);
        p.setTextSize(30);
        p.setColor(0xBBFFFFFF);
        c.drawText(fit(p, a, mw), xr, 142, p);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(52);
        p.setColor(0xFFFFFFFF);
        c.drawText(fit(p, t1, mw), xr, 212, p);
        p.setTypeface(Typeface.DEFAULT);
        p.setTextSize(36);
        p.setColor(0xFFFFD27A);
        c.drawText(fit(p, t2, mw), xr, 270, p);
        return b;
    }
}
