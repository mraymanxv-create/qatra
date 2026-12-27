package com.qatra.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

// خلفية الصفحات: تدرّج داكن + توهج سائل يتحرك مع الميلان
final class LiquidBg extends View {
    private final Paint p = new Paint();
    private final int[] cols;

    private final Runnable loop = new Runnable() {
        @Override
        public void run() {
            Tilt.smooth();
            invalidate();
            postDelayed(this, 20);
        }
    };

    LiquidBg(Context c, int[] cols) {
        super(c);
        this.cols = cols;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Tilt.start(getContext());
        removeCallbacks(loop);
        post(loop);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(loop);
        Tilt.stop();
        super.onDetachedFromWindow();
    }

    // خلفية موحدة: زجاج أسود متدرج مع الأبيض ، واللمعة تتحرك مع ميلان الهاتف
    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        p.setShader(new LinearGradient(0, 0, w, h, new int[]{0xFF3A3C44, 0xFF0E0F13, 0xFF030304, 0xFF17181D},
                new float[]{0f, 0.3f, 0.75f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w * (0.15f + Tilt.x * 0.4f), h * (0.04f + Tilt.y * 0.3f), Math.max(w, h) * 0.55f,
                0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }
}
