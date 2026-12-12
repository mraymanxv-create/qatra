package com.qatra.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

final class ChargeView extends View {
    private static final float TOTAL = 4800, OUT = 700;
    private final float d, camX, camY, camR, screen, cardTop;
    private final float cardW, cardH = 92;
    private final int level;
    private final Runnable done;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF card = new RectF();
    private long start = 0;
    private float time = 0;
    static int frames = 0, reached = 0;
    // مؤقت مستقل يطلب رسم كل إطار، دون الاعتماد على حلقة الرسم في النظام
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            invalidate();
            if (SystemClock.uptimeMillis() - start < TOTAL) postDelayed(this, 16);
        }
    };

    ChargeView(Context c, int level, Rect notch, int screenWidth, Runnable done) {
        super(c);
        this.level = Math.max(0, Math.min(100, level));
        this.done = done;
        d = c.getResources().getDisplayMetrics().density;
        screen = screenWidth;
        if (notch != null) {
            camX = notch.exactCenterX();
            camY = notch.top + notch.height() * 0.5f;
            camR = Math.min(Math.max(notch.width(), notch.height()) * 0.5f + 4 * d, 30 * d);
            cardTop = Math.max(notch.bottom, camY + camR) + 14 * d;
        } else {
            camX = screen / 2f;
            camY = 18 * d;
            camR = 15 * d;
            cardTop = camY + camR + 14 * d;
        }
        cardW = Math.min(250 * d, screen - 24 * d);
    }

    int windowHeight() {
        return (int) (cardTop + (cardH + 30) * d);
    }

    // ساعة خاصة بنا: تعمل حتى لو أوقف الهاتف الرسوم المتحركة
    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        frames = 0;
        reached = 0;
        start = SystemClock.uptimeMillis();
        postDelayed(done, (long) TOTAL);
        post(tick);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(done);
        removeCallbacks(tick);
        super.onDetachedFromWindow();
    }

    private static float part(float v, float from, float to) {
        float t = Math.max(0, Math.min(1, (v - from) / (to - from)));
        return t * t * (3 - 2 * t);
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private int tint() {
        if (level <= 20) return 0xFFFF6B5E;
        if (level <= 45) return 0xFFFFC247;
        return 0xFF3DEB8A;
    }

    @Override
    protected void onDraw(Canvas c) {
        time = Math.min(TOTAL, SystemClock.uptimeMillis() - start);
        frames++;
        reached = (int) time;
        try {
            paint(c);
        } catch (Exception e) {
            DropService.lastError = "رسم: " + e;
        }
    }

    private void paint(Canvas c) {
        float progress = Math.min(part(time, 0, 900), 1 - part(time, TOTAL - OUT, TOTAL));
        float bud = part(progress, 0f, 0.2f);
        float fall = part(progress, 0.12f, 0.55f);
        float open = part(progress, 0.4f, 0.95f);
        float show = part(progress, 0.75f, 1f);
        if (bud <= 0) return;
        int tint = tint();
        float spring = (float) Math.sin(open * Math.PI) * 0.06f;

        float dropR = camR * 0.9f;
        float w = mix(dropR * 2, cardW, open) * (1 + spring);
        float h = mix(dropR * 2, cardH * d, open);
        float top = mix(camY - dropR, cardTop, fall);
        float cx = mix(camX, screen / 2f, open);
        card.set(cx - w / 2, top, cx + w / 2, top + h);
        float corner = mix(dropR, 40 * d, open);

        Path shape = new Path();
        shape.addRoundRect(card, corner, corner, Path.Direction.CW);
        Path head = new Path();
        head.addCircle(camX, camY, camR * bud, Path.Direction.CW);
        shape.op(head, Path.Op.UNION);

        float y1 = camY + camR * 0.55f;
        float y2 = card.top + 2 * d;
        if (y2 > y1) {
            float a = camR * 0.8f * bud;
            float waist = camR * mix(0.75f, 0.42f, fall) * bud;
            float b = Math.min(camR * mix(0.9f, 1.55f, open), w / 2);
            float mid = (y1 + y2) / 2;
            Path neck = new Path();
            neck.moveTo(camX - a, y1);
            neck.cubicTo(camX - waist, mid, camX - waist, y2, camX - b, y2);
            neck.lineTo(camX - b, y2 + 4 * d);
            neck.lineTo(camX + b, y2 + 4 * d);
            neck.lineTo(camX + b, y2);
            neck.cubicTo(camX + waist, y2, camX + waist, mid, camX + a, y1);
            neck.close();
            shape.op(neck, Path.Op.UNION);
        }

        // جسم زجاجي داكن مع توهج بلون البطارية
        float pulse = 0.5f + 0.5f * (float) Math.sin(time / 260f);
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        p.setColor(0xF5121A1C);
        p.setShadowLayer((12 + 10 * pulse) * d, 0, 3 * d, (tint & 0x00FFFFFF) | 0x77000000);
        c.drawPath(shape, p);
        p.clearShadowLayer();

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.4f * d);
        p.setColor((tint & 0x00FFFFFF) | 0x99000000);
        c.drawPath(shape, p);

        // حلقة طاقة تدور حول الكاميرا
        float ringR = camR * 0.8f * bud;
        p.setStrokeWidth(2.4f * d);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(tint);
        float spin = time * 0.36f % 360;
        RectF ring = new RectF(camX - ringR, camY - ringR, camX + ringR, camY + ringR);
        c.drawArc(ring, spin, 100, false, p);
        c.drawArc(ring, spin + 180, 100, false, p);

        if (show <= 0) return;
        int alpha = (int) (255 * show);
        float filled = level * part(time, 700, 2500);

        // كرة السائل
        float r = 31 * d;
        float bx = card.left + 18 * d + r;
        float by = card.centerY();
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.argb((int) (40 * show), 255, 255, 255));
        c.drawCircle(bx, by, r, p);

        c.save();
        Path ball = new Path();
        ball.addCircle(bx, by, r, Path.Direction.CW);
        c.clipPath(ball);
        float surface = by + r - 2 * r * filled / 100f;
        for (int k = 0; k < 2; k++) {
            Path wave = new Path();
            wave.moveTo(bx - r, by + r);
            for (int i = 0; i <= 32; i++) {
                float x = bx - r + 2 * r * i / 32f;
                float y = surface + (float) Math.sin(i / 32f * 2 * Math.PI + time / (k == 0 ? 210f : 150f) + k * 2.2f) * 3.2f * d;
                wave.lineTo(x, y);
            }
            wave.lineTo(bx + r, by + r);
            wave.close();
            p.setColor(tint);
            p.setAlpha((int) ((k == 0 ? 110 : 220) * show));
            c.drawPath(wave, p);
        }
        // فقاعات صاعدة
        p.setColor(Color.WHITE);
        for (int i = 0; i < 6; i++) {
            float rise = (time / (900f + i * 130) + i * 0.37f) % 1f;
            float y = mix(by + r, surface + 4 * d, rise);
            float x = bx + (float) Math.sin(i * 2.4f + rise * 4) * r * 0.55f;
            if (surface < by + r - 6 * d) {
                p.setAlpha((int) (150 * show * (1 - rise)));
                c.drawCircle(x, y, (1.2f + i % 3 * 0.7f) * d, p);
            }
        }
        c.restore();

        // البرق
        float beat = 1 + 0.1f * pulse;
        float s = 15 * d * beat;
        Path bolt = new Path();
        bolt.moveTo(bx + 0.15f * s, by - s);
        bolt.lineTo(bx - 0.6f * s, by + 0.15f * s);
        bolt.lineTo(bx - 0.05f * s, by + 0.15f * s);
        bolt.lineTo(bx - 0.15f * s, by + s);
        bolt.lineTo(bx + 0.6f * s, by - 0.15f * s);
        bolt.lineTo(bx + 0.05f * s, by - 0.15f * s);
        bolt.close();
        p.setColor(Color.WHITE);
        p.setAlpha(alpha);
        p.setShadowLayer(5 * d, 0, 0, Color.argb(alpha / 2, 0, 0, 0));
        c.drawPath(bolt, p);
        p.clearShadowLayer();

        // النسبة والنص
        float tx = (bx + r + card.right) / 2;
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(32 * d);
        p.setColor(Color.WHITE);
        p.setAlpha(alpha);
        c.drawText(Math.round(filled) + "%", tx, by + 3 * d, p);
        p.setTypeface(Typeface.DEFAULT);
        p.setTextSize(13 * d);
        p.setColor(tint);
        p.setAlpha(alpha);
        c.drawText(level >= 100 ? "البطارية ممتلئة" : "جارٍ الشحن", tx, by + 24 * d, p);
    }
}
