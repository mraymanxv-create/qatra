package com.qatra.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;

// خلفية الصفحات: تدرّج داكن + توهج سائل يتحرك مع الميلان
final class LiquidBg extends View {
    // خلفية FLUX الموحدة لكل الشاشات: أزرق عميق ينتهي بسواد OLED
    static final int[] PAGE = {0xFF0F2050, 0xFF08102A, 0xFF03050D};

    private final Paint back = new Paint();
    private final int[] cols;
    private boolean running;

    private final Runnable loop = new Runnable() {
        @Override
        public void run() {
            Tilt.smooth();
            invalidate();
            postDelayed(this, 33);
        }
    };

    LiquidBg(Context c, int[] cols) {
        super(c);
        this.cols = cols;
    }

    // الحركة والمستشعر يعملان فقط والصفحة ظاهرة
    private void run(boolean on) {
        if (on == running) return;
        running = on;
        if (on) {
            Tilt.start(getContext());
            post(loop);
        } else {
            removeCallbacks(loop);
            Tilt.stop();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        run(getWindowVisibility() == VISIBLE);
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        run(visibility == VISIBLE && isAttachedToWindow());
    }

    @Override
    protected void onDetachedFromWindow() {
        run(false);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        back.setShader(new LinearGradient(0, 0, w, h, cols, null, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        c.drawRect(0, 0, w, h, back);
        Liquid.calm(c, 0, 0, w, h, 0.6f, 0.5f);
    }
}
