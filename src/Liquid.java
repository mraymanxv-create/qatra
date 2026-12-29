package com.qatra.app;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;

// توهّج سائل داخل الزجاج: بقع ألوان تتحرك مع ميلان الهاتف وتسبح ببطء
final class Liquid {
    private static final Paint P = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final int[] COL = {0xFF8A5BFF, 0xFF2EC8FF, 0xFFFF5FB8, 0xFF6C7BFF};
    // موضع البقعة الأصلي (نسبة من العرض/الارتفاع) وعمق حركتها مع الميلان
    private static final float[][] SPOT = {
            {0.22f, 0.25f, 1.0f}, {0.78f, 0.70f, 1.5f}, {0.55f, 0.15f, 0.6f}, {0.30f, 0.85f, 1.2f}};

    // التدرجات تُبنى مرة واحدة بنصف قطر 1 ثم تُحرَّك وتُكبَّر بمصفوفة
    private static final Shader[] GLOW = new Shader[4];
    private static final Matrix M = new Matrix();

    static {
        for (int i = 0; i < 4; i++) {
            GLOW[i] = new RadialGradient(0, 0, 1, COL[i], COL[i] & 0xFFFFFF, Shader.TileMode.CLAMP);
        }
    }

    // alpha: شدة التوهج 0..1 ، rad: نصف قطر البقعة نسبةً إلى أكبر ضلع
    static void draw(Canvas c, float l, float t, float r, float b, float alpha, float rad) {
        float w = r - l, h = b - t;
        float time = SystemClock.uptimeMillis() / 1000f;
        float big = Math.max(w, h);
        for (int i = 0; i < SPOT.length; i++) {
            float idleX = (float) Math.sin(time * (0.35 + 0.11 * i) + i * 2.1) * 0.05f;
            float idleY = (float) Math.cos(time * (0.29 + 0.09 * i) + i) * 0.05f;
            float px = l + w * (SPOT[i][0] + idleX + Tilt.x * 0.36f * SPOT[i][2]);
            float py = t + h * (SPOT[i][1] + idleY + Tilt.y * 0.36f * SPOT[i][2]);
            M.setScale(big * rad, big * rad);
            M.postTranslate(px, py);
            GLOW[i].setLocalMatrix(M);
            P.setShader(GLOW[i]);
            P.setAlpha((int) (255 * alpha));
            c.drawRect(l, t, r, b, P);
        }
        P.setShader(null);
    }
}
