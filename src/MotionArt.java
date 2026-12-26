package com.qatra.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.List;

// الجاذبية الهادئة: الأيقونة المضغوطة تدور في مكانها وتنجذب إليها البقية ثم تنفتح الصفحة
final class MotionArt {
    static final class Item {
        final float x, y, size;
        final Bitmap icon;
        final String pkg;

        Item(float x, float y, float size, Bitmap icon, String pkg) {
            this.x = x;
            this.y = y;
            this.size = size;
            this.icon = icon;
            this.pkg = pkg;
        }
    }

    private static final int GOLD = 0x00E8CE96;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path path = new Path();
    private final RectF box = new RectF();
    private final RectF gap = new RectF();
    private RadialGradient halo;
    private float haloKey;

    private static float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    // منحنى ناعم جداً في البداية والنهاية
    private static float ease(float v) {
        v = clamp(v);
        return v * v * v * (v * (v * 6 - 15) + 10);
    }

    void draw(Canvas c, float w, float h, List<Item> others, Item sel, float t, boolean open) {
        float u = sel.size / 54f;
        if (open) {
            float reveal = ease((t - 0.7f) / 0.3f);
            c.save();
            if (reveal > 0) hole(c, w, h, sel, reveal, u);
            scene(c, w, h, others, sel, clamp(t / 0.74f), ease(t / 0.22f), u, 1 - ease(reveal * 2.5f));
            c.restore();
            if (reveal > 0) edge(c, 1 - reveal, u);
        } else {
            float fade = 1 - ease((t - 0.82f) / 0.18f);
            float p01 = 1 - clamp((t - 0.1f) / 0.74f);
            int layer = fade < 1 ? c.saveLayerAlpha(0, 0, w, h, (int) (255 * fade)) : -1;
            scene(c, w, h, others, sel, p01, ease(t / 0.1f), u, 1f);
            if (layer >= 0) c.restoreToCount(layer);
        }
        p.setShader(null);
        p.setAlpha(255);
    }

    // فتحة تكبر من الأيقونة حتى تملأ الشاشة فيظهر التطبيق من تحتها
    private void hole(Canvas c, float w, float h, Item sel, float k, float u) {
        float half = 37 * u;
        gap.set((sel.x - half) * (1 - k), (sel.y - half) * (1 - k),
                (sel.x + half) * (1 - k) + w * k, (sel.y + half) * (1 - k) + h * k);
        path.reset();
        path.addRoundRect(gap, 28 * u, 28 * u, Path.Direction.CW);
        c.clipOutPath(path);
    }

    private void edge(Canvas c, float alpha, float u) {
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f * u);
        p.setColor(0xFF000000 | GOLD);
        p.setAlpha((int) (210 * clamp(alpha)));
        c.drawRoundRect(gap, 28 * u, 28 * u, p);
        p.setStyle(Paint.Style.FILL);
    }

    private void scene(Canvas c, float w, float h, List<Item> others, Item sel, float q, float veil, float u, float selAlpha) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        p.setColor(0xFF05060A);
        p.setAlpha((int) (244 * veil));
        c.drawRect(0, 0, w, h, p);

        // هالة شمبانيا خافتة خلف الأيقونة
        float radius = 150 * u;
        if (halo == null || haloKey != sel.x * 31 + sel.y + radius) {
            haloKey = sel.x * 31 + sel.y + radius;
            halo = new RadialGradient(sel.x, sel.y, radius, 0x66000000 | GOLD, GOLD, Shader.TileMode.CLAMP);
        }
        p.setShader(halo);
        p.setAlpha((int) (255 * ease(q / 0.4f)));
        c.drawCircle(sel.x, sel.y, radius, p);
        p.setShader(null);

        float far = (float) Math.hypot(w, h);
        for (Item it : others) {
            float dx = it.x - sel.x, dy = it.y - sel.y;
            float d = (float) Math.hypot(dx, dy);
            // الأقرب يتحرك أولاً
            float k = ease((q - 0.08f - 0.22f * d / far) / 0.66f);
            float a = (float) Math.atan2(dy, dx) + k * k * 2.4f;
            float r = d * (1 - k);
            icon(c, it, sel.x + r * (float) Math.cos(a), sel.y + r * (float) Math.sin(a),
                    1 - 0.82f * k, 140 * k * k, 1 - ease((k - 0.75f) / 0.25f));
        }

        float grow = 1 + 0.35f * ease(q / 0.7f);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        float ring = 40 * u * grow, start = q * 290, sweep = 360 * ease(q / 0.6f);
        box.set(sel.x - ring, sel.y - ring, sel.x + ring, sel.y + ring);
        p.setColor(0xFF000000 | GOLD);
        p.setStrokeWidth(5 * u);
        p.setAlpha((int) (45 * selAlpha));
        c.drawArc(box, start, sweep, false, p);
        p.setStrokeWidth(1.2f * u);
        p.setAlpha((int) (230 * selAlpha * ease(q / 0.25f)));
        c.drawArc(box, start, sweep, false, p);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStyle(Paint.Style.FILL);

        icon(c, sel, sel.x, sel.y, grow, 360 * ease(q / 0.82f), selAlpha);
    }

    private void icon(Canvas c, Item it, float x, float y, float scale, float deg, float alpha) {
        if (it.icon == null || alpha <= 0.01f) return;
        float half = it.size * scale / 2f;
        c.save();
        c.rotate(deg, x, y);
        box.set(x - half, y - half, x + half, y + half);
        p.setAlpha((int) (255 * clamp(alpha)));
        c.drawBitmap(it.icon, null, box, p);
        c.restore();
    }
}
