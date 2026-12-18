package com.qatra.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

// تأثير الضغط على الكاميرا: حلقات زجاجية وشرارات FLUX تتفتح من مكان الكاميرا
final class CamTapView extends View {
    private static final float LIFE = 1150;
    private static final int[] COL = {0xFF5CF2FF, 0xFFB28CFF, 0xFFFF6FC0};
    private static final int SPARKS = 12;

    private final float d, camX, camY;
    private final Runnable done;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private long start;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            invalidate();
            if (SystemClock.uptimeMillis() - start < LIFE) postDelayed(this, 16);
        }
    };

    CamTapView(Context c, Rect notch, int screenWidth, Runnable done) {
        super(c);
        this.done = done;
        d = c.getResources().getDisplayMetrics().density;
        if (notch != null) {
            camX = notch.exactCenterX();
            camY = notch.top + notch.height() * 0.5f;
        } else {
            camX = screenWidth / 2f;
            camY = 18 * d;
        }
    }

    int windowHeight() {
        return (int) (camY + 150 * d);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        start = SystemClock.uptimeMillis();
        postDelayed(done, (long) LIFE);
        post(tick);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(tick);
        removeCallbacks(done);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas c) {
        float t = Math.max(0, Math.min(1, (SystemClock.uptimeMillis() - start) / LIFE));
        float e = 1 - (1 - t) * (1 - t) * (1 - t);

        // توهج ناعم حول الكاميرا
        float gr = (20 + 70 * e) * d;
        int ga = (int) (150 * (1 - t));
        p.setStyle(Paint.Style.FILL);
        p.setShader(new RadialGradient(camX, camY, gr, (ga << 24) | 0x007A4DFF, 0x007A4DFF, Shader.TileMode.CLAMP));
        c.drawCircle(camX, camY, gr, p);
        p.setShader(null);

        // ثلاث حلقات تتوالى
        p.setStyle(Paint.Style.STROKE);
        for (int k = 0; k < 3; k++) {
            float tk = Math.max(0, Math.min(1, (t - k * 0.13f) / 0.7f));
            if (tk <= 0 || tk >= 1) continue;
            float ek = 1 - (1 - tk) * (1 - tk);
            float r = (12 + 110 * ek) * d;
            p.setStrokeWidth((5 * (1 - tk) + 1) * d);
            p.setColor((COL[k] & 0x00FFFFFF) | ((int) (230 * (1 - tk)) << 24));
            c.drawCircle(camX, camY, r, p);
        }

        // شرارات تنطلق للخارج
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < SPARKS; i++) {
            float a = i * (float) (2 * Math.PI / SPARKS) + t * 1.2f;
            float u = Math.max(0, Math.min(1, t * 1.15f - (i % 3) * 0.05f));
            float r = (14 + 95 * (1 - (1 - u) * (1 - u))) * d;
            float alpha = (1 - u) * (1 - u);
            p.setColor((COL[i % 3] & 0x00FFFFFF) | ((int) (255 * alpha) << 24));
            c.drawCircle(camX + r * (float) Math.cos(a), camY + r * (float) Math.sin(a),
                    (4.5f * (1 - u) + 1.2f) * d, p);
        }

        // حلقة الكاميرا نفسها تنبض
        float pulse = 1 + 0.35f * (float) Math.sin(Math.min(1, t * 2.2f) * Math.PI);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * d);
        p.setColor(((int) (255 * (1 - t * t)) << 24) | 0x00FFFFFF);
        c.drawCircle(camX, camY, 11 * pulse * d, p);
    }
}
