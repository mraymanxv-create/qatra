package com.qatra.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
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

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        p.setShader(new LinearGradient(0, 0, w, h, cols, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        Liquid.draw(c, 0, 0, w, h, 0.6f, 0.5f);
    }
}
