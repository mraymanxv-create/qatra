package com.qatra.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

import java.util.ArrayList;

// تأثير الصوت على الحافة اليمنى: تموجات ماء ونقاط FLUX
final class EdgeView extends View {
    static final float W = 210, H = 420; // dp
    private static final float LIFE = 1000;
    private static final int[] DOT = {0xFF5CF2FF, 0xFFB28CFF, 0xFFFF6FC0};

    private final float d;
    private final boolean ripples, dots;
    private final Runnable done;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ArrayList<float[]> pulses = new ArrayList<>(); // {بداية, اتجاه, مستوى}
    private boolean finished = false;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            invalidate();
            if (!pulses.isEmpty()) postDelayed(this, 16);
        }
    };

    EdgeView(Context c, boolean ripples, boolean dots, Runnable done) {
        super(c);
        this.ripples = ripples;
        this.dots = dots;
        this.done = done;
        d = c.getResources().getDisplayMetrics().density;
    }

    void pulse(boolean up, float level) {
        finished = false;
        removeCallbacks(done);
        pulses.add(new float[]{SystemClock.uptimeMillis(), up ? 1 : -1, level});
        if (pulses.size() > 6) pulses.remove(0);
        removeCallbacks(tick);
        post(tick);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(tick);
        removeCallbacks(done);
        super.onDetachedFromWindow();
    }

    private static float ease(float x) {
        return 1 - (1 - x) * (1 - x);
    }

    private static float clamp(float x) {
        return Math.max(0, Math.min(1, x));
    }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    // سماوي عند الهدوء، ثم بنفسجي، ثم وردي مع ارتفاع الصوت، ورمادي عند الصمت
    private static int tint(float level) {
        if (level <= 0.01f) return 0xFFB0B0C0;
        return level < 0.5f ? mix(DOT[0], DOT[1], level * 2) : mix(DOT[1], DOT[2], (level - 0.5f) * 2);
    }

    private int alpha(int color, float a) {
        return (color & 0x00FFFFFF) | ((int) (255 * clamp(a)) << 24);
    }

    @Override
    protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        for (int k = pulses.size() - 1; k >= 0; k--) {
            if (now - pulses.get(k)[0] > LIFE) pulses.remove(k);
        }
        if (pulses.isEmpty()) {
            if (!finished) {
                finished = true;
                post(done);
            }
            return;
        }
        float cx = getWidth(), cy = getHeight() / 2f;
        for (float[] q : pulses) draw(c, q[1] > 0, q[2], (now - q[0]) / LIFE, cx, cy);
    }

    private void draw(Canvas c, boolean up, float level, float t, float cx, float cy) {
        int color = tint(level);
        p.setStyle(Paint.Style.FILL);
        p.setColor(alpha(color, 0.45f * (1 - t)));
        c.drawCircle(cx, cy, 30 * d * (1 - t * 0.4f), p);

        if (ripples) {
            float max = (70 + 110 * level) * d;
            p.setStyle(Paint.Style.STROKE);
            for (int j = 0; j < 3; j++) {
                float tj = clamp((t - j * 0.14f) / 0.72f);
                if (tj <= 0 || tj >= 1) continue;
                float r = up ? max * ease(tj) : max * (1 - ease(tj));
                p.setStrokeWidth((4.5f - j) * d * (1 - tj * 0.5f));
                p.setColor(alpha(color, (float) Math.pow(1 - tj, 1.2)));
                c.drawCircle(cx, cy, Math.max(r, 2 * d), p);
            }
        }
        if (dots) {
            int count = 6 + (int) (8 * level);
            p.setStyle(Paint.Style.FILL);
            for (int n = 0; n < count; n++) {
                float a = (float) (Math.PI + (n / (float) count - 0.5f) * 2.0f + Math.sin(n * 1.7f) * 0.25f);
                float speed = 0.6f + 0.4f * ((n * 0.37f) % 1f);
                float dist = (50 + 120 * level) * speed * d;
                float tn = clamp((t - n * 0.012f) / 0.8f);
                float pos = up ? ease(tn) : 1 - ease(tn);
                float r = (3 + 5 * (1 - n / (float) count)) * d * (1 - tn * 0.4f);
                int dotColor = level <= 0.01f ? color : DOT[n % 3];
                p.setColor(alpha(dotColor, 1 - tn));
                c.drawCircle(cx + (float) Math.cos(a) * dist * pos, cy + (float) Math.sin(a) * dist * pos * 1.1f, r, p);
            }
        }
    }
}
