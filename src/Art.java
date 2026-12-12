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

    // أيقونة المؤقّت
    static Bitmap timerIcon(int px) {
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, px, px, 0xFFB28CFF, 0xFF4A2A9E, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, px, px, p);
        p.setShader(null);
        float u = px / 100f;
        p.setColor(0xFFFFFFFF);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(7 * u);
        p.setStrokeCap(Paint.Cap.ROUND);
        c.drawCircle(50 * u, 56 * u, 28 * u, p);
        c.drawLine(50 * u, 56 * u, 50 * u, 38 * u, p);
        c.drawLine(50 * u, 56 * u, 62 * u, 62 * u, p);
        c.drawLine(42 * u, 20 * u, 58 * u, 20 * u, p);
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

    // صورة توضيحية: كبسولة المؤقّت تحت الكاميرا
    static Bitmap timer(int w, int h, float d) {
        Canvas[] o = new Canvas[1];
        Bitmap b = base(w, h, d, o);
        Canvas c = o[0];
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float cx = w / 2f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF000000);
        c.drawCircle(cx, 26 * d, 8 * d, p);
        RectF cap = new RectF(cx - 62 * d, 44 * d, cx + 62 * d, 82 * d);
        p.setColor(0xFF05050A);
        c.drawRoundRect(cap, 19 * d, 19 * d, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.4f * d);
        p.setColor(0x99FFFFFF);
        c.drawRoundRect(cap, 19 * d, 19 * d, p);
        // حلقة التقدّم
        p.setStrokeWidth(3.5f * d);
        p.setStrokeCap(Paint.Cap.ROUND);
        RectF ring = new RectF(cap.left + 9 * d, cap.top + 7 * d, cap.left + 33 * d, cap.top + 31 * d);
        p.setColor(0x44FFFFFF);
        c.drawOval(ring, p);
        p.setColor(0xFFB28CFF);
        c.drawArc(ring, -90, 250, false, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xF2FFFFFF);
        c.drawRoundRect(new RectF(cap.left + 44 * d, cap.centerY() - 5 * d, cap.right - 14 * d, cap.centerY() + 5 * d), 5 * d, 5 * d, p);
        // ساعة كبيرة بالأسفل
        float r = 30 * d, ccx = cx, ccy = 134 * d;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(6 * d);
        p.setColor(0x33FFFFFF);
        c.drawCircle(ccx, ccy, r, p);
        p.setColor(0xFFB28CFF);
        c.drawArc(new RectF(ccx - r, ccy - r, ccx + r, ccy + r), -90, 250, false, p);
        p.setColor(0xFFFFFFFF);
        p.setStrokeWidth(4 * d);
        c.drawLine(ccx, ccy, ccx, ccy - 18 * d, p);
        c.drawLine(ccx, ccy, ccx + 12 * d, ccy + 7 * d, p);
        return b;
    }
}
