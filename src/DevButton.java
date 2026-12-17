package com.qatra.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

// درع زجاجي صغير في أعلى الصفحة: بوابة المطور
final class DevButton extends View {
    private final float d;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shield = new Path();

    DevButton(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy) - 2 * d;
        p.setStyle(Paint.Style.FILL);
        p.setShader(new RadialGradient(cx - r * 0.3f, cy - r * 0.4f, r * 1.5f,
                new int[]{0x99FFFFFF, 0x447A4DFF, 0x992A1B6A}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.4f * d);
        p.setColor(0x99FFFFFF);
        c.drawCircle(cx, cy, r, p);

        float s = r * 0.5f;
        shield.reset();
        shield.moveTo(cx, cy - s);
        shield.lineTo(cx + s * 0.85f, cy - s * 0.55f);
        shield.lineTo(cx + s * 0.85f, cy + s * 0.1f);
        shield.quadTo(cx + s * 0.8f, cy + s * 0.75f, cx, cy + s);
        shield.quadTo(cx - s * 0.8f, cy + s * 0.75f, cx - s * 0.85f, cy + s * 0.1f);
        shield.lineTo(cx - s * 0.85f, cy - s * 0.55f);
        shield.close();
        p.setStrokeWidth(1.8f * d);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(0xFFFFFFFF);
        c.drawPath(shield, p);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(cx, cy - s * 0.1f, s * 0.2f, p);
        p.setStrokeWidth(1.8f * d);
        p.setStyle(Paint.Style.STROKE);
        c.drawLine(cx, cy - s * 0.05f, cx, cy + s * 0.45f, p);
    }
}
