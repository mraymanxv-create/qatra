package com.qatra.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.View;

// دوامة FLUX تنطلق من الكاميرا عند فتح القفل
final class UnlockView extends View {
    private static final float LIFE = 1700;
    private static final float STEP = (float) (2 * Math.PI / 5);
    private static final int[] ARMS = {0xFF5CF2FF, 0xFFB28CFF, 0xFFFF6FC0};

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

    UnlockView(Context c, Rect notch, int screenWidth, Runnable done) {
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
        return (int) (camY + 190 * d);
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
        float e = 1 - (1 - t) * (1 - t);
        p.setStyle(Paint.Style.FILL);
        p.setColor(((int) (150 * (1 - t)) << 24) | 0x00B28CFF);
        c.drawCircle(camX, camY, (16 + 34 * e) * d, p);
        for (int arm = 0; arm < 5; arm++) {
            for (int i = 2; i < 18; i++) {
                float u = i / 17f;
                float a = arm * STEP + u * 2.8f + t * 2.4f;
                float r = (12 + 150 * u) * e * d;
                float alpha = (1 - t) * (1 - u * 0.45f);
                p.setColor((ARMS[arm % 3] & 0x00FFFFFF) | ((int) (255 * alpha) << 24));
                c.drawCircle(camX + r * (float) Math.cos(a), camY + r * (float) Math.sin(a),
                        (7 * (1 - u) + 2) * d * (1 - 0.35f * t), p);
            }
        }
        p.setColor(((int) (255 * (1 - t)) << 24) | 0x00FFFFFF);
        c.drawCircle(camX, camY, (9 * (1 - t) + 2) * d, p);
    }
}
