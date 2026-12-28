package com.qatra.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

// صور توضيحية للميزات داخل التطبيق (ترسم بالكود)
final class Art {
    private static final int[] COL = {0xFF5CF2FF, 0xFFB28CFF, 0xFFFF6FC0};

    private static Bitmap base(int w, int h, float d, Canvas[] out) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, w, h, new int[]{0xFF241A52, 0xFF100C2A, 0xFF06050F}, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(new RectF(0, 0, w, h), 24 * d, 24 * d, p);
        out[0] = c;
        return b;
    }

    // دوامة تخرج من الكاميرا عند فتح القفل
    static Bitmap unlock(int w, int h, float d) {
        Canvas[] o = new Canvas[1];
        Bitmap b = base(w, h, d, o);
        Canvas c = o[0];
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float cx = w / 2f, cy = 26 * d;
        p.setShader(new RadialGradient(cx, cy, 120 * d, 0x887A4DFF, 0x007A4DFF, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, 120 * d, p);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        float step = (float) (2 * Math.PI / 5);
        for (int arm = 0; arm < 5; arm++) {
            for (int i = 1; i < 18; i++) {
                float t = i / 17f;
                float a = arm * step + t * 2.6f + 0.4f;
                float r = (8 + 118 * t) * d;
                float x = cx + r * (float) Math.cos(a), y = cy + r * (float) Math.sin(a);
                p.setColor((COL[arm % 3] & 0xFFFFFF) | ((int) (255 * (1 - t * 0.6f)) << 24));
                c.drawCircle(x, y, (7 * (1 - t) + 2f) * d, p);
            }
        }
        p.setColor(0xFF000000);
        c.drawCircle(cx, cy, 8 * d, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * d);
        p.setColor(0x99FFFFFF);
        c.drawCircle(cx, cy, 11 * d, p);
        return b;
    }

    // الضغط على الكاميرا: حلقات وشرارات تتفتح منها
    static Bitmap camTap(int w, int h, float d) {
        Canvas[] o = new Canvas[1];
        Bitmap b = base(w, h, d, o);
        Canvas c = o[0];
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float cx = w / 2f, cy = 26 * d;
        p.setShader(new RadialGradient(cx, cy, 110 * d, 0x887A4DFF, 0x007A4DFF, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, 110 * d, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        for (int k = 0; k < 3; k++) {
            p.setStrokeWidth((5 - k) * d);
            p.setColor((COL[k] & 0xFFFFFF) | ((int) (255 * (0.95f - k * 0.2f)) << 24));
            c.drawCircle(cx, cy, (30 + k * 30) * d, p);
        }
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 12; i++) {
            float a = i * (float) (2 * Math.PI / 12) + 0.2f;
            float r = (88 + (i % 3) * 10) * d;
            p.setColor((COL[i % 3] & 0xFFFFFF) | 0xE6000000);
            c.drawCircle(cx + r * (float) Math.cos(a), cy + r * (float) Math.sin(a), 4 * d, p);
        }
        p.setColor(0xFF000000);
        c.drawCircle(cx, cy, 8 * d, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * d);
        p.setColor(0x99FFFFFF);
        c.drawCircle(cx, cy, 11 * d, p);
        // إصبع صغير يلمس الكاميرا
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x55FFFFFF);
        c.drawCircle(cx, cy, 20 * d, p);
        return b;
    }

    // شريط التطبيقات النازل من الكاميرا + نافذة عائمة
    static Bitmap dockBar(int w, int h, float d) {
        Canvas[] o = new Canvas[1];
        Bitmap b = base(w, h, d, o);
        Canvas c = o[0];
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float cx = w * 0.5f, cy = 18 * d;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF000000);
        c.drawCircle(cx, cy, 7 * d, p);
        RectF bar = new RectF(cx - 130 * d, cy + 14 * d, cx + 130 * d, cy + 70 * d);
        p.setColor(0xDD1E1A44);
        c.drawRoundRect(bar, 28 * d, 28 * d, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f * d);
        p.setColor(0x77FFFFFF);
        c.drawRoundRect(bar, 28 * d, 28 * d, p);
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 4; i++) {
            float x = bar.left + bar.width() / 4f * (i + 0.5f), y = bar.centerY();
            p.setColor((COL[i % 3] & 0xFFFFFF) | 0xFF000000);
            c.drawRoundRect(new RectF(x - 16 * d, y - 16 * d, x + 16 * d, y + 16 * d), 10 * d, 10 * d, p);
        }
        // نافذة عائمة تُسحب من الشريط
        RectF win = new RectF(w * 0.58f, bar.bottom + 16 * d, w * 0.58f + 120 * d, h - 12 * d);
        p.setColor(0xF0171433);
        c.drawRoundRect(win, 14 * d, 14 * d, p);
        p.setColor(0xFF2B2660);
        c.drawRoundRect(new RectF(win.left, win.top, win.right, win.top + 22 * d), 14 * d, 14 * d, p);
        c.drawRect(win.left, win.top + 12 * d, win.right, win.top + 22 * d, p);
        for (int i = 0; i < 3; i++) {
            p.setColor(COL[i]);
            c.drawCircle(win.right - (12 + i * 12) * d, win.top + 11 * d, 3.5f * d, p);
        }
        p.setColor(0xFFB28CFF);
        c.drawRoundRect(new RectF(win.centerX() - 20 * d, win.centerY() - 6 * d, win.centerX() + 20 * d, win.centerY() + 34 * d), 12 * d, 12 * d, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * d);
        p.setColor(0x99FFFFFF);
        c.drawRoundRect(win, 14 * d, 14 * d, p);
        // سهم السحب
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xCCFFFFFF);
        float ax = w * 0.40f, ay = bar.bottom + 30 * d;
        c.drawLine(ax, ay, ax + 40 * d, ay + 26 * d, p);
        c.drawLine(ax + 40 * d, ay + 26 * d, ax + 28 * d, ay + 24 * d, p);
        c.drawLine(ax + 40 * d, ay + 26 * d, ax + 36 * d, ay + 14 * d, p);
        return b;
    }

    private static void sideButton(Canvas c, int w, int h, float d, Paint p) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFD8D8E4);
        c.drawRoundRect(new RectF(w - 5 * d, h / 2f - 34 * d, w + 4 * d, h / 2f + 34 * d), 4 * d, 4 * d, p);
    }

    // تموجات الماء من حافة أزرار الصوت
    static Bitmap ripples(int w, int h, float d) {
        Canvas[] o = new Canvas[1];
        Bitmap b = base(w, h, d, o);
        Canvas c = o[0];
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float cx = w + 6 * d, cy = h / 2f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        for (int k = 0; k < 5; k++) {
            float r = (34 + k * 34) * d;
            p.setStrokeWidth((5 - k * 0.7f) * d);
            p.setColor((COL[k % 2] & 0xFFFFFF) | ((int) (255 * (0.95f - k * 0.17f)) << 24));
            c.drawCircle(cx, cy, r, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setShader(new RadialGradient(cx, cy, 70 * d, 0x66B28CFF, 0x00B28CFF, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, 70 * d, p);
        p.setShader(null);
        sideButton(c, w, h, d, p);
        return b;
    }

    // نقاط FLUX تتطاير من الحافة
    static Bitmap dots(int w, int h, float d) {
        Canvas[] o = new Canvas[1];
        Bitmap b = base(w, h, d, o);
        Canvas c = o[0];
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float ox = w - 4 * d, oy = h / 2f;
        p.setStyle(Paint.Style.FILL);
        for (int ray = -3; ray <= 3; ray++) {
            float a = (float) (Math.PI + ray * 0.30f);
            for (int j = 1; j <= 6; j++) {
                float t = j / 6f;
                float r = (26 + j * 26 + (ray % 2 == 0 ? 0 : 12)) * d;
                float x = ox + r * (float) Math.cos(a), y = oy + r * (float) Math.sin(a);
                int col = COL[(j + ray + 6) % 3];
                p.setColor((col & 0xFFFFFF) | ((int) (255 * (1 - t * 0.55f)) << 24));
                c.drawCircle(x, y, (6.5f - t * 3.5f) * d, p);
            }
        }
        sideButton(c, w, h, d, p);
        return b;
    }

    // أيقونة السماعة داخل دائرة الإشعار
    static Bitmap headphones(int px) {
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, px, px, 0xFF343A4D, 0xFF0F1117, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, px, px, p);
        p.setShader(null);
        float u = px / 100f;
        p.setColor(0xFFFFFFFF);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(7 * u);
        p.setStrokeCap(Paint.Cap.ROUND);
        c.drawArc(new RectF(24 * u, 20 * u, 76 * u, 76 * u), 180f, 180f, false, p);
        p.setStyle(Paint.Style.FILL);
        c.drawRoundRect(new RectF(17 * u, 48 * u, 35 * u, 74 * u), 7 * u, 7 * u, p);
        c.drawRoundRect(new RectF(65 * u, 48 * u, 83 * u, 74 * u), 7 * u, 7 * u, p);
        return b;
    }

    // صورة توضيحية: قطرة من الكاميرا فيها سماعة
    static Bitmap bluetooth(int w, int h, float d) {
        Canvas[] o = new Canvas[1];
        Bitmap b = base(w, h, d, o);
        Canvas c = o[0];
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float cx = w / 2f;
        p.setStyle(Paint.Style.FILL);
        // بطاقة زجاجية تنزل من الكاميرا
        RectF card = new RectF(cx - 120 * d, 44 * d, cx + 120 * d, 104 * d);
        p.setColor(0x33FFFFFF);
        c.drawRoundRect(card, 30 * d, 30 * d, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f * d);
        p.setColor(0x99FFFFFF);
        c.drawRoundRect(card, 30 * d, 30 * d, p);
        p.setStyle(Paint.Style.FILL);
        // قطرة تصل الكاميرا بالبطاقة
        p.setColor(0xCC1A1A22);
        c.drawRoundRect(new RectF(cx - 9 * d, 20 * d, cx + 9 * d, 52 * d), 9 * d, 9 * d, p);
        p.setColor(0xFF000000);
        c.drawCircle(cx, 26 * d, 8 * d, p);
        // السماعة في دائرة
        Bitmap hp = headphones((int) (44 * d));
        float px = card.left + 30 * d, py = card.centerY();
        p.setShader(new android.graphics.BitmapShader(hp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        c.save();
        c.translate(px - 22 * d, py - 22 * d);
        c.drawCircle(22 * d, 22 * d, 22 * d, p);
        c.restore();
        p.setShader(null);
        // سطران يمثلان النص
        p.setColor(0xF2FFFFFF);
        c.drawRoundRect(new RectF(px + 34 * d, py - 12 * d, px + 34 * d + 96 * d, py - 5 * d), 4 * d, 4 * d, p);
        p.setColor(0x80FFFFFF);
        c.drawRoundRect(new RectF(px + 34 * d, py + 5 * d, px + 34 * d + 56 * d, py + 11 * d), 3 * d, 3 * d, p);
        // علامة اتصال
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        for (int k = 0; k < 3; k++) {
            p.setStrokeWidth(3 * d);
            p.setColor((COL[k] & 0xFFFFFF) | (255 << 24));
            c.drawCircle(cx, 150 * d, (10 + k * 10) * d, p);
        }
        return b;
    }

    // أيقونة الهاتف (سماعة بيضاء على أخضر)
    static Bitmap phone(int px) {
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, px, px, 0xFF47E08A, 0xFF0C7A45, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, px, px, p);
        p.setShader(null);
        float u = px / 100f;
        p.setColor(0xFFFFFFFF);
        c.save();
        c.rotate(-40, 50 * u, 50 * u);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(9 * u);
        p.setStrokeCap(Paint.Cap.ROUND);
        c.drawArc(new RectF(22 * u, 34 * u, 78 * u, 92 * u), 205f, 130f, false, p);
        p.setStyle(Paint.Style.FILL);
        c.drawRoundRect(new RectF(16 * u, 44 * u, 36 * u, 64 * u), 7 * u, 7 * u, p);
        c.drawRoundRect(new RectF(64 * u, 44 * u, 84 * u, 64 * u), 7 * u, 7 * u, p);
        c.restore();
        return b;
    }

    // صورة توضيحية: مكالمة واردة تنزل من الكاميرا
    static Bitmap call(int w, int h, float d) {
        Canvas[] o = new Canvas[1];
        Bitmap b = base(w, h, d, o);
        Canvas c = o[0];
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float cx = w / 2f;
        p.setStyle(Paint.Style.FILL);
        RectF card = new RectF(cx - 120 * d, 44 * d, cx + 120 * d, 104 * d);
        p.setColor(0x33FFFFFF);
        c.drawRoundRect(card, 30 * d, 30 * d, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f * d);
        p.setColor(0x99FFFFFF);
        c.drawRoundRect(card, 30 * d, 30 * d, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xCC1A1A22);
        c.drawRoundRect(new RectF(cx - 9 * d, 20 * d, cx + 9 * d, 52 * d), 9 * d, 9 * d, p);
        p.setColor(0xFF000000);
        c.drawCircle(cx, 26 * d, 8 * d, p);
        Bitmap ph = phone((int) (44 * d));
        float px = card.left + 30 * d, py = card.centerY();
        p.setShader(new android.graphics.BitmapShader(ph, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        c.save();
        c.translate(px - 22 * d, py - 22 * d);
        c.drawCircle(22 * d, 22 * d, 22 * d, p);
        c.restore();
        p.setShader(null);
        p.setColor(0xF2FFFFFF);
        c.drawRoundRect(new RectF(px + 34 * d, py - 12 * d, px + 34 * d + 96 * d, py - 5 * d), 4 * d, 4 * d, p);
        p.setColor(0x80FFFFFF);
        c.drawRoundRect(new RectF(px + 34 * d, py + 5 * d, px + 34 * d + 56 * d, py + 11 * d), 3 * d, 3 * d, p);
        // موجات رنين خضراء
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(3 * d);
        for (int k = 0; k < 3; k++) {
            p.setColor(((int) (255 - k * 70) << 24) | 0x47E08A);
            c.drawCircle(cx, 150 * d, (10 + k * 10) * d, p);
        }
        return b;
    }

    // المفتاح الواحد: إشعار ومكالمة وبلوتوث تخرج من الكاميرا
    static Bitmap trio(int w, int h, float d) {
        Canvas[] o = new Canvas[1];
        Bitmap b = base(w, h, d, o);
        Canvas c = o[0];
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float cx = w / 2f;
        p.setShader(new RadialGradient(cx, 20 * d, 170 * d, 0x777A4DFF, 0x007A4DFF, Shader.TileMode.CLAMP));
        c.drawCircle(cx, 20 * d, 170 * d, p);
        p.setShader(null);
        p.setColor(0xFF000000);
        c.drawCircle(cx, 20 * d, 8 * d, p);
        String[][] words = {{"رسالة جديدة", "نلتقي بعد قليل؟"}, {"مكالمة واردة", "اضغط للرد"}, {"FLUX Buds", "متصل"}};
        float half = Math.min(w / 2f - 16 * d, 130 * d);
        for (int i = 0; i < 3; i++) {
            float top = (40 + i * 62) * d;
            RectF r = new RectF(cx - half, top, cx + half, top + 52 * d);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xEE1E1A44);
            c.drawRoundRect(r, 26 * d, 26 * d, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.2f * d);
            p.setColor(0x77FFFFFF);
            c.drawRoundRect(r, 26 * d, 26 * d, p);
            p.setStyle(Paint.Style.FILL);
            float px = r.right - 27 * d, py = r.centerY();
            RectF at = new RectF(px - 18 * d, py - 18 * d, px + 18 * d, py + 18 * d);
            if (i == 0) {
                p.setColor(0xFF8A5BFF);
                c.drawCircle(px, py, 18 * d, p);
                p.setColor(0xFFFFFFFF);
                c.drawCircle(px, py - 5 * d, 6 * d, p);
                c.drawArc(new RectF(px - 11 * d, py + 3 * d, px + 11 * d, py + 23 * d), 205, 130, false, p);
            } else {
                c.drawBitmap(i == 1 ? phone(160) : headphones(160), null, at, p);
            }
            p.setTextAlign(Paint.Align.RIGHT);
            p.setColor(0xFFFFFFFF);
            p.setTextSize(13 * d);
            p.setFakeBoldText(true);
            c.drawText(words[i][0], px - 28 * d, py - 2 * d, p);
            p.setFakeBoldText(false);
            p.setColor(0x99FFFFFF);
            p.setTextSize(11 * d);
            c.drawText(words[i][1], px - 28 * d, py + 15 * d, p);
            if (i == 1) {
                p.setColor(0xFF4ADE80);
                c.drawCircle(r.left + 27 * d, py, 11 * d, p);
                p.setColor(0xFFFF6B81);
                c.drawCircle(r.left + 55 * d, py, 11 * d, p);
            }
        }
        return b;
    }
}
