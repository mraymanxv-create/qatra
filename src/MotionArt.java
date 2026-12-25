package com.qatra.app;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;

// رسم حركتي الفتح والإغلاق بزجاج سائل، دون ضبابية كي لا يحدث تأخر
final class MotionArt {
    static final String[] NAMES = {"القطرة الزجاجية", "البوابة"};
    private static final float TAU = 6.2831853f;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF box = new RectF();
    private final Matrix m = new Matrix();
    private Shader glass, ring;
    private int tint;

    private void colors(int color) {
        if (glass != null && color == tint) return;
        tint = color;
        int c = color & 0x00FFFFFF;
        glass = new RadialGradient(0, 0, 1f,
                new int[]{0xF2FFFFFF, 0xE0000000 | mix(c, 0xFFFFFF, 0.45f), 0xEA000000 | c, 0xF4000000 | mix(c, 0x0A0820, 0.65f)},
                new float[]{0f, 0.22f, 0.6f, 1f}, Shader.TileMode.CLAMP);
        ring = new SweepGradient(0, 0,
                new int[]{0xFF000000 | c, 0xFFFFFFFF, 0xFF5CF2FF, 0xFFB28CFF, 0xFFFF6FC0, 0xFF000000 | c}, null);
    }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private static float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private static float out(float v) {
        float u = 1 - clamp(v);
        return 1 - u * u * u;
    }

    private static float inOut(float v) {
        v = clamp(v);
        return v < 0.5f ? 4 * v * v * v : 1 - (float) Math.pow(-2 * v + 2, 3) / 2;
    }

    // أبعد زاوية عن النقطة، كي تغطي الحركة الشاشة كلها
    private static float reach(float x, float y, float w, float h) {
        return (float) Math.hypot(Math.max(x, w - x), Math.max(y, h - y));
    }

    // (x,y) أيقونة التطبيق عند الفتح ، والكاميرا عند الإغلاق. u = وحدة القياس
    void draw(Canvas c, float w, float h, float x, float y, float t, boolean open, int style, int color, float u) {
        colors(color);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        if (style == 1) portal(c, w, h, x, y, t, open, u);
        else drop(c, w, h, x, y, t, open, u);
        p.setShader(null);
        p.setAlpha(255);
    }

    private void blob(float x, float y, float r, float wave, float phase) {
        path.reset();
        for (int i = 0; i <= 72; i++) {
            float a = i * TAU / 72;
            float k = r * (1 + wave * (float) Math.sin(a * 5 + phase) + wave * 0.6f * (float) Math.sin(a * 3 - phase * 1.4f));
            float px = x + k * (float) Math.cos(a), py = y + k * (float) Math.sin(a);
            if (i == 0) path.moveTo(px, py);
            else path.lineTo(px, py);
        }
        path.close();
    }

    private void fillGlass(Canvas c, float x, float y, float radius, float alpha) {
        m.setScale(Math.max(1, radius), Math.max(1, radius));
        m.postTranslate(x - radius * 0.28f, y - radius * 0.32f);
        glass.setLocalMatrix(m);
        p.setStyle(Paint.Style.FILL);
        p.setShader(glass);
        p.setAlpha((int) (255 * clamp(alpha)));
        c.drawPath(path, p);
        p.setShader(null);
    }

    private void rim(Canvas c, float alpha, float u) {
        p.setStyle(Paint.Style.STROKE);
        p.setColor(0xFFFFFFFF);
        p.setStrokeWidth(10 * u);
        p.setAlpha((int) (60 * clamp(alpha)));
        c.drawPath(path, p);
        p.setStrokeWidth(2.5f * u);
        p.setAlpha((int) (230 * clamp(alpha)));
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
    }

    private void shine(Canvas c, float x, float y, float r, float start, float alpha, float u) {
        if (r < 4 * u) return;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xFFFFFFFF);
        p.setAlpha((int) (200 * clamp(alpha)));
        p.setStrokeWidth(Math.min(12 * u, r * 0.08f));
        box.set(x - r * 0.82f, y - r * 0.82f, x + r * 0.82f, y + r * 0.82f);
        c.drawArc(box, start, 55, false, p);
        p.setStrokeWidth(Math.min(5 * u, r * 0.04f));
        c.drawArc(box, start + 175, 30, false, p);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStyle(Paint.Style.FILL);
    }

    private void drops(Canvas c, float x, float y, float r, float spread, float alpha, float u) {
        for (int i = 0; i < 9; i++) {
            float a = i * TAU / 9 + 0.4f;
            float d = r + (18 + (i % 3) * 16) * u * spread;
            float px = x + d * (float) Math.cos(a), py = y + d * (float) Math.sin(a);
            float s = (5 + (i * 7) % 8) * u;
            p.setColor(0xFF000000 | mix(tint & 0x00FFFFFF, 0xFFFFFF, 0.35f));
            p.setAlpha((int) (220 * clamp(alpha)));
            c.drawCircle(px, py, s, p);
            p.setColor(0xFFFFFFFF);
            p.setAlpha((int) (240 * clamp(alpha)));
            c.drawCircle(px - s * 0.3f, py - s * 0.35f, s * 0.3f, p);
        }
    }

    private void drop(Canvas c, float w, float h, float x, float y, float t, boolean open, float u) {
        float max = reach(x, y, w, h) * 1.18f;
        if (open) {
            float grow = out(t / 0.55f);
            float r = 28 * u + (max - 28 * u) * grow;
            float hole = max * inOut((t - 0.4f) / 0.6f);
            float fade = 1 - clamp((t - 0.82f) / 0.18f);
            float wave = 0.09f * (1 - grow);
            blob(x, y, r, wave, t * 16);
            if (hole > 1) {
                path.addCircle(x, y, hole, Path.Direction.CW);
                path.setFillType(Path.FillType.EVEN_ODD);
            }
            fillGlass(c, x, y, r, fade);
            rim(c, fade, u);
            path.setFillType(Path.FillType.WINDING);
            shine(c, x, y, hole > 1 ? hole + 30 * u : r, 200 + t * 160, fade, u);
            drops(c, x, y, r, grow, 1 - grow, u);
        } else {
            // الزجاج يغطي التطبيق ثم ينسحب كله إلى الكاميرا
            float k = inOut((t - 0.12f) / 0.88f);
            float r = max * (1 - k) + 8 * u * k;
            float a = clamp(t / 0.12f) * (1 - clamp((t - 0.9f) / 0.1f));
            blob(x, y, r, 0.1f * (float) Math.sin(3.14159f * k), t * 18);
            fillGlass(c, x, y, r, a);
            rim(c, a, u);
            shine(c, x, y, r, 30 + t * 200, a, u);
            drops(c, x, y, r, 2.2f * (1 - k), (float) Math.sin(3.14159f * k), u);
        }
    }

    private void portal(Canvas c, float w, float h, float x, float y, float t, boolean open, float u) {
        float max = reach(x, y, w, h);
        float k = inOut(t);
        float r = open ? 20 * u + (max * 1.15f) * k : max * 1.05f * (1 - k) + 6 * u;
        float a = open ? 1 - clamp((t - 0.7f) / 0.3f) : clamp(t / 0.12f) * (1 - clamp((t - 0.9f) / 0.1f));

        // ستار زجاجي: حول البوابة عند الفتح ، وداخلها عند الإغلاق
        path.reset();
        path.addCircle(x, y, r, Path.Direction.CW);
        if (open) {
            path.addRect(0, 0, w, h, Path.Direction.CW);
            path.setFillType(Path.FillType.EVEN_ODD);
        }
        fillGlass(c, x, y, open ? max : r, a * clamp(t / 0.08f));
        path.setFillType(Path.FillType.WINDING);

        float turn = (open ? 1 : -1) * t * 540;
        c.save();
        c.translate(x, y);
        c.rotate(turn);
        p.setShader(ring);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 4; i++) {
            float rr = r + i * 17 * u;
            p.setStrokeWidth((16 - i * 3) * u);
            p.setAlpha((int) ((255 - i * 45) * a));
            box.set(-rr, -rr, rr, rr);
            c.drawArc(box, i * 80, 250 - i * 30, false, p);
        }
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        for (int i = 0; i < 26; i++) {
            float ang = i * 2.4f + t * 3;
            float d = r * (0.86f + (i % 7) * 0.07f);
            p.setAlpha((int) (230 * a * (0.4f + (i % 4) * 0.2f)));
            c.drawCircle(d * (float) Math.cos(ang), d * (float) Math.sin(ang), (2 + i % 4) * u, p);
        }
        c.restore();

        p.setStyle(Paint.Style.STROKE);
        p.setColor(0xFFFFFFFF);
        p.setStrokeWidth(3 * u);
        p.setAlpha((int) (235 * a));
        c.drawCircle(x, y, Math.max(1, r - 9 * u), p);
        shine(c, x, y, Math.max(1, r - 16 * u), 210 - turn * 0.3f, a, u);
        p.setStyle(Paint.Style.FILL);
    }
}
