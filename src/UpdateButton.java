package com.qatra.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

// أيقونة التحديث الزجاجية: سهم نابض عند توفر نسخة جديدة، وحلقة تقدّم أثناء التحميل
final class UpdateButton extends View {
    private final float d;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path arrow = new Path();
    private long t0 = System.currentTimeMillis();

    UpdateButton(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        setVisibility(GONE);
    }

    @Override
    protected void onDraw(Canvas c) {
        int st = Updater.state;
        if (st == Updater.IDLE) return;
        float w = getWidth(), cx = w / 2f, cy = 34 * d, rad = 24 * d;
        float t = (System.currentTimeMillis() - t0) / 1000f;
        float pulse = (float) (0.5 + 0.5 * Math.sin(t * 3.2));

        // وهج نابض
        float gr = rad * (1.5f + 0.35f * pulse);
        p.setStyle(Paint.Style.FILL);
        p.setShader(new RadialGradient(cx, cy, gr, 0x995CF2FF, 0x005CF2FF, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, gr, p);

        // جسم زجاجي
        p.setShader(new RadialGradient(cx - rad * 0.35f, cy - rad * 0.4f, rad * 1.5f,
                new int[]{0xDDFFFFFF, 0x667A4DFF, 0xCC2A1B6A}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, rad, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.6f * d);
        p.setColor(0xCCFFFFFF);
        c.drawCircle(cx, cy, rad, p);

        String label;
        if (st == Updater.AVAILABLE) {
            drawArrow(c, cx, cy + 1.5f * d * (float) Math.sin(t * 3.2), 1f);
            label = "تحديث " + Updater.newVersion;
        } else if (st == Updater.DOWNLOADING) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(3.5f * d);
            r.set(cx - rad - 5 * d, cy - rad - 5 * d, cx + rad + 5 * d, cy + rad + 5 * d);
            p.setColor(0x33FFFFFF);
            c.drawArc(r, 0, 360, false, p);
            p.setColor(0xFF5CF2FF);
            c.drawArc(r, -90, 360f * Updater.progress / 100f, false, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color_WHITE);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextSize(14 * d);
            c.drawText(Updater.progress + "%", cx, cy + 5 * d, p);
            label = "جارٍ التحميل";
        } else {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(3.5f * d);
            r.set(cx - rad - 5 * d, cy - rad - 5 * d, cx + rad + 5 * d, cy + rad + 5 * d);
            p.setColor(0xFF5CF2FF);
            c.drawArc(r, (t * 360f) % 360f, 100, false, p);
            drawArrow(c, cx, cy, 0.7f);
            label = "جارٍ التثبيت";
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color_WHITE);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(12 * d);
        c.drawText(label, cx, cy + rad + 22 * d, p);
        postInvalidateOnAnimation();
    }

    private static final int Color_WHITE = 0xFFFFFFFF;

    private void drawArrow(Canvas c, float cx, float cy, float k) {
        float s = 9 * d * k;
        arrow.reset();
        arrow.moveTo(cx, cy - s);
        arrow.lineTo(cx, cy + s * 0.9f);
        arrow.moveTo(cx - s * 0.85f, cy + s * 0.05f);
        arrow.lineTo(cx, cy + s * 0.95f);
        arrow.lineTo(cx + s * 0.85f, cy + s * 0.05f);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(3.2f * d);
        p.setColor(Color_WHITE);
        c.drawPath(arrow, p);
    }

    // يُظهر الزر أو يخفيه بحسب حالة التحديث
    void sync() {
        boolean show = Updater.state != Updater.IDLE;
        if (show && getVisibility() != VISIBLE) {
            setAlpha(0f);
            setScaleX(0.4f);
            setScaleY(0.4f);
            setVisibility(VISIBLE);
            animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(450).start();
        } else if (!show && getVisibility() == VISIBLE) {
            setVisibility(GONE);
        }
        invalidate();
    }
}
