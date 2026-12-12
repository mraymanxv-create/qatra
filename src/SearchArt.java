package com.qatra.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

// ويدجت البحث: كبسولة زجاجية برمزين مرسومين بالكود (من 6 رسومات) وإعدادات خاصة به
final class SearchArt {
    static final String GEMINI = "com.google.android.apps.bard";
    static final String GOOGLE = "com.google.android.googlequicksearchbox";
    static final int GLYPHS = 6;
    static final int[] GCOL = {0xFFFFFFFF, 0xFFB9A4FF, 0xFF7FE8FF, 0xFFFFD27A, 0xFFFF9CC9};

    static Bitmap appIcon(Context c, String pkg, int px) {
        try {
            Drawable d = c.getPackageManager().getApplicationIcon(pkg);
            Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(b);
            d.setBounds(0, 0, px, px);
            d.draw(cv);
            return b;
        } catch (Throwable t) {
            return null;
        }
    }

    // يرسم رمزاً (type من 0 إلى 5) نصف قطره r حول (cx, cy)
    static void glyph(Canvas c, int type, float cx, float cy, float r, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStyle(Paint.Style.FILL);
        Path s = new Path();
        switch (type) {
            case 0: { // دوامة FLUX
                float step = (float) (2 * Math.PI / 5);
                for (int arm = 0; arm < 5; arm++) {
                    for (int i = 1; i < 10; i++) {
                        float t = i / 9f;
                        float ang = arm * step + t * 2.6f;
                        float rr = (0.12f + 0.88f * t) * r;
                        p.setAlpha((int) (255 * (0.45f + 0.55f * (1 - t))));
                        c.drawCircle(cx + rr * (float) Math.cos(ang), cy + rr * (float) Math.sin(ang), (1 - t * 0.6f) * r * 0.16f, p);
                    }
                }
                break;
            }
            case 1: { // نجمة لامعة
                s.moveTo(cx, cy - r);
                s.quadTo(cx, cy, cx + r, cy);
                s.quadTo(cx, cy, cx, cy + r);
                s.quadTo(cx, cy, cx - r, cy);
                s.quadTo(cx, cy, cx, cy - r);
                c.drawPath(s, p);
                float k = r * 0.34f, ox = cx + r * 0.78f, oy = cy - r * 0.78f;
                s.reset();
                s.moveTo(ox, oy - k);
                s.quadTo(ox, oy, ox + k, oy);
                s.quadTo(ox, oy, ox, oy + k);
                s.quadTo(ox, oy, ox - k, oy);
                s.quadTo(ox, oy, ox, oy - k);
                c.drawPath(s, p);
                break;
            }
            case 2: { // شرارة
                s.moveTo(cx + r * 0.15f, cy - r);
                s.lineTo(cx - r * 0.55f, cy + r * 0.1f);
                s.lineTo(cx - r * 0.05f, cy + r * 0.1f);
                s.lineTo(cx - r * 0.2f, cy + r);
                s.lineTo(cx + r * 0.55f, cy - r * 0.2f);
                s.lineTo(cx + r * 0.05f, cy - r * 0.2f);
                s.close();
                c.drawPath(s, p);
                break;
            }
            case 3: { // عدسة بحث
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(r * 0.24f);
                c.drawCircle(cx - r * 0.12f, cy - r * 0.12f, r * 0.62f, p);
                c.drawLine(cx + r * 0.34f, cy + r * 0.34f, cx + r * 0.88f, cy + r * 0.88f, p);
                break;
            }
            case 4: { // ميكروفون
                c.drawRoundRect(new RectF(cx - r * 0.3f, cy - r * 0.95f, cx + r * 0.3f, cy + r * 0.2f), r * 0.3f, r * 0.3f, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(r * 0.17f);
                c.drawArc(new RectF(cx - r * 0.58f, cy - r * 0.5f, cx + r * 0.58f, cy + r * 0.6f), 20f, 140f, false, p);
                c.drawLine(cx, cy + r * 0.6f, cx, cy + r * 0.95f, p);
                break;
            }
            default: { // عدسة كاميرا
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(r * 0.2f);
                c.drawCircle(cx, cy, r * 0.85f, p);
                p.setStrokeWidth(r * 0.14f);
                c.drawCircle(cx, cy, r * 0.42f, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(cx + r * 0.52f, cy - r * 0.52f, r * 0.1f, p);
            }
        }
    }

    static Bitmap render(Context ctx, int W, int H) {
        SharedPreferences sp = ctx.getSharedPreferences("qatra", 0);
        int op = sp.getInt("s_op", 55);
        int tint = Math.max(0, Math.min(3, sp.getInt("s_tint", 0)));
        int shape = sp.getInt("s_shape", 0);
        int gl = Math.max(0, Math.min(GLYPHS - 1, sp.getInt("s_gl", 1)));
        int gr = Math.max(0, Math.min(GLYPHS - 1, sp.getInt("s_gr", 3)));
        int col = GCOL[Math.max(0, Math.min(GCOL.length - 1, sp.getInt("s_col", 0)))];
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float R = shape == 0 ? H / 2f : H * 0.28f;
        RectF all = new RectF(0, 0, W, H);
        Path round = new Path();
        round.addRoundRect(all, R, R, Path.Direction.CW);
        float a = op / 100f;
        int base = ClockArt.TINTS[tint] & 0xFFFFFF;
        int a1 = (int) (255 * Math.min(1f, a * (tint == 3 ? 0.45f : 1.0f)));
        int a2 = (int) (255 * Math.min(1f, a * (tint == 3 ? 0.20f : 0.55f)));
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, 0, W, H, new int[]{(a1 << 24) | base, (a2 << 24) | base}, null, Shader.TileMode.CLAMP));
        c.drawPath(round, p);
        int clip = c.save();
        c.clipPath(round);
        p.setShader(new LinearGradient(0, 0, 0, H * 0.6f, new int[]{0x3CFFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H * 0.6f, p);
        p.setShader(null);
        float cy = H / 2f, gr0 = H * 0.27f;
        glyph(c, gl, H * 0.5f, cy, gr0, col);
        glyph(c, gr, W - H * 0.5f, cy, gr0, col);
        c.restoreToCount(clip);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(2f, H * 0.02f));
        p.setShader(new LinearGradient(0, 0, W, H, new int[]{0xCCFFFFFF, 0x22FFFFFF, 0x66FFFFFF}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawRoundRect(new RectF(1, 1, W - 1, H - 1), R, R, p);
        p.setShader(null);
        return bmp;
    }
}
