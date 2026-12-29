package com.qatra.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

// الواجهة الرئيسية: أيقونات تدور على مدار حول النقطة البيضاء
final class OrbitView extends View {
    interface Pick {
        void on(int index);
    }

    private static final String[] NAMES = {"الإشعارات", "التأثيرات", "الودجات", "الكائن", "الحركات"};
    private static final int N = 5;
    private static final float STEP = (float) (2 * Math.PI / N);
    private static final int[] ARMS = {0xFF5CF2FF, 0xFFB28CFF, 0xFFFF6FC0};

    private final float d;
    private final Pick pick;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final Path path = new Path();
    private final float[] ang = new float[N];
    private final float[] px = new float[N];
    private final float[] py = new float[N];
    private float target = 0, vel = 0, spin = 0;
    private float cx, cy, ring, bubble;
    private boolean dragging = false, moved = false;
    private float lastAngle, downX, downY;
    private int leader = 0;
    private Shader back, glow;
    private boolean running;
    private final Shader pearl = new RadialGradient(-9, -12, 44, new int[]{0xFFFFFFFF, 0xFF9FE8FF, 0xFF3D7BFF},
            new float[]{0f, 0.28f, 1f}, Shader.TileMode.CLAMP);

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            step();
            invalidate();
            postDelayed(this, 16);
        }
    };

    OrbitView(Context c, Pick pick) {
        super(c);
        this.pick = pick;
        d = c.getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        run(getWindowVisibility() == VISIBLE);
    }

    @Override
    protected void onDetachedFromWindow() {
        run(false);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        run(visibility == View.VISIBLE && isAttachedToWindow());
    }

    private void run(boolean on) {
        if (on == running) return;
        running = on;
        if (on) {
            Tilt.start(getContext());
            post(tick);
        } else {
            removeCallbacks(tick);
            Tilt.stop();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        cx = w / 2f;
        cy = h * 0.52f;
        ring = Math.min(w * 0.34f, h * 0.26f);
        bubble = ring * 0.3f;
        back = new LinearGradient(0, 0, w, h, new int[]{0xFF3A1B7A, 0xFF150F3A, 0xFF06050F},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
        glow = new RadialGradient(cx, cy, ring * 0.95f, 0x807A4DFF, 0x007A4DFF, Shader.TileMode.CLAMP);
    }

    private void step() {
        spin += 0.012f;
        if (dragging) {
            vel *= 0.85f;
        } else {
            target += vel;
            vel *= 0.94f;
            if (Math.abs(vel) < 0.0005f) vel = 0;
            if (Math.abs(vel) < 0.01f) {
                // تستقر أقرب أيقونة في أعلى المدار
                float rest = Math.round(target / STEP) * STEP;
                target += (rest - target) * 0.12f;
            }
        }
        for (int i = 0; i < N; i++) {
            // القائدة (التي أمسكتها) تتحرك أولاً وتتبعها الباقيات بتأخر
            int dist = Math.abs(i - leader);
            dist = Math.min(dist, N - dist);
            float k = 0.36f - 0.07f * dist;
            ang[i] += (target - ang[i]) * k;
        }
    }

    private void text(Canvas c, String s, float x, float y, float size, int color, boolean bold) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(size * d);
        p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        p.setColor(color);
        c.drawText(s, x, y, p);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (back == null) return;
        int w = getWidth(), h = getHeight();
        p.setStyle(Paint.Style.FILL);
        p.setShader(back);
        c.drawRect(0, 0, w, h, p);
        Tilt.smooth();
        Liquid.draw(c, 0, 0, w, h, 0.55f, 0.5f);
        p.setShader(glow);
        c.drawCircle(cx, cy, ring * 0.95f, p);
        p.setShader(null);

        text(c, "FLUX", w / 2f, 88 * d, 34, 0xFFFFFFFF, true);
        text(c, "حوّل هاتفك كما تريد", w / 2f, 118 * d, 16, 0x99FFFFFF, false);

        // مركز المدار: دوامة صغيرة تدور حول النقطة البيضاء
        float k = ring * 0.5f / 98f;
        p.setStyle(Paint.Style.FILL);
        for (int arm = 0; arm < 5; arm++) {
            for (int i = 2; i < 18; i++) {
                float t = i / 17f;
                float a = arm * 1.2566371f + t * 2.8f + spin;
                float r = (14 + 84 * t) * k;
                int alpha = (int) (255 * (1 - t * 0.45f));
                p.setColor((ARMS[arm % 3] & 0x00FFFFFF) | (alpha << 24));
                c.drawCircle(cx + r * (float) Math.cos(a), cy + r * (float) Math.sin(a), (8 * (1 - t) + 2) * k, p);
            }
        }
        p.setColor(0x40FFFFFF);
        c.drawCircle(cx, cy, 26 * k, p);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(cx, cy, 13 * k, p);

        // الأيقونات على المدار
        for (int i = 0; i < N; i++) {
            float a = (float) (-Math.PI / 2) + i * STEP + ang[i];
            px[i] = cx + ring * (float) Math.cos(a);
            py[i] = cy + ring * (float) Math.sin(a);
        }
        for (int i = 0; i < N; i++) {
            float a = (float) (-Math.PI / 2) + i * STEP + ang[i];
            float near = ((float) Math.cos(a + Math.PI / 2) + 1) / 2f; // 1 عند الأعلى
            float r = bubble * (0.86f + 0.22f * near);
            drawItem(c, i, px[i], py[i], r, near);
        }
        text(c, "اسحب لتدوّر الأيقونات • اضغط لتفتح", w / 2f, h - 64 * d, 14, 0x80FFFFFF, false);
    }

    private void drawItem(Canvas c, int i, float x, float y, float r, float near) {
        float k = r / 46f;
        p.setPathEffect(null);
        if (false) {
        } else {
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x2EFFFFFF);
            c.drawCircle(x, y, r, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth((near > 0.92f ? 3.5f : 1.5f) * d);
            p.setColor(near > 0.92f ? 0xFF9B7BFF : (i == 0 ? 0xAAB28CFF : 0x55FFFFFF));
            c.drawCircle(x, y, r, p);
            p.setStyle(Paint.Style.FILL);
            if (i == 0) notif(c, x, y, k);
            else if (i == 1) effects(c, x, y, k);
            else if (i == 2) widgets(c, x, y, k);
            else if (i == 3) creature(c, x, y, k);
            else motion(c, x, y, k);
        }
        int alpha = (int) (255 * (0.55f + 0.45f * near));
        text(c, NAMES[i], x, y + r + 22 * d, 15, (alpha << 24) | 0x00FFFFFF, near > 0.92f);
    }

    private void round(Canvas c, float l, float t, float r, float b, float rad, int color) {
        box.set(l, t, r, b);
        p.setColor(color);
        c.drawRoundRect(box, rad, rad, p);
    }

    private void notif(Canvas c, float x, float y, float k) {
        round(c, x - 26 * k, y - 2 * k, x + 26 * k, y + 24 * k, 11 * k, 0xFFEDE8FF);
        round(c, x - 6 * k, y - 12 * k, x + 6 * k, y + 2 * k, 3 * k, 0xFFEDE8FF);
        p.setColor(0xFFEDE8FF);
        c.drawCircle(x, y - 17 * k, 12 * k, p);
        p.setColor(0xFF0A0814);
        c.drawCircle(x, y - 17 * k, 7.5f * k, p);
        p.setColor(0xFF8FA2FF);
        c.drawCircle(x + 2.5f * k, y - 19.5f * k, 2 * k, p);
        p.setColor(0xFF7B4DFF);
        c.drawCircle(x - 15 * k, y + 11 * k, 5.5f * k, p);
        round(c, x - 7 * k, y + 5 * k, x + 19 * k, y + 10 * k, 2.5f * k, 0xFF4A3C9E);
        round(c, x - 7 * k, y + 13 * k, x + 11 * k, y + 17.5f * k, 2.2f * k, 0xFF8478C8);
    }

    private void star(Canvas c, float x, float y, float r, int color) {
        float q = r * 0.28f;
        path.reset();
        path.moveTo(x, y - r);
        path.cubicTo(x + q, y - q, x + q, y - q, x + r, y);
        path.cubicTo(x + q, y + q, x + q, y + q, x, y + r);
        path.cubicTo(x - q, y + q, x - q, y + q, x - r, y);
        path.cubicTo(x - q, y - q, x - q, y - q, x, y - r);
        path.close();
        p.setColor(color);
        c.drawPath(path, p);
    }

    private void effects(Canvas c, float x, float y, float k) {
        star(c, x - 4 * k, y + 4 * k, 26 * k, 0xFFEDE8FF);
        star(c, x + 20 * k, y - 22 * k, 11 * k, 0xFFFFD6F1);
        star(c, x + 24 * k, y + 22 * k, 7 * k, 0xFF7CF7E0);
    }

    private void widgets(Canvas c, float x, float y, float k) {
        round(c, x - 28 * k, y - 28 * k, x - 4 * k, y - 4 * k, 8 * k, 0xFF7CF7E0);
        round(c, x + 4 * k, y - 28 * k, x + 28 * k, y - 4 * k, 8 * k, 0xDDFFFFFF);
        round(c, x - 28 * k, y + 4 * k, x - 4 * k, y + 28 * k, 8 * k, 0xDDFFFFFF);
        p.setColor(0xFFFF8AD8);
        c.drawCircle(x + 16 * k, y + 16 * k, 12 * k, p);
    }

    private void creature(Canvas c, float x, float y, float k) {
        p.setStyle(Paint.Style.FILL);
        c.save();
        c.translate(x, y);
        c.scale(k, k);
        p.setShader(pearl);
        c.drawCircle(0, 0, 28, p);
        p.setShader(null);
        c.restore();
        p.setColor(0xFF2A2350);
        c.drawCircle(x - 9 * k, y - 1 * k, 3.6f * k, p);
        c.drawCircle(x + 9 * k, y - 1 * k, 3.6f * k, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.6f * k);
        p.setStrokeCap(Paint.Cap.ROUND);
        box.set(x - 8 * k, y + 3 * k, x + 8 * k, y + 15 * k);
        c.drawArc(box, 20, 140, false, p);
        p.setStyle(Paint.Style.FILL);
    }

    private void motion(Canvas c, float x, float y, float k) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        int[] col = {0xFFE8CE96, 0xFFFFFFFF, 0xFFE8CE96};
        for (int i = 0; i < 3; i++) {
            float r = (27 - i * 9) * k;
            p.setStrokeWidth(5 * k);
            p.setColor(col[i]);
            box.set(x - r, y - r, x + r, y + r);
            c.drawArc(box, spin * 90 * (i + 1) + i * 110, 250, false, p);
        }
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(x, y, 4 * k, p);
    }

    private void gear(Canvas c, float x, float y, float k) {
        p.setStyle(Paint.Style.STROKE);
        p.setColor(0xFFFFD27A);
        p.setStrokeWidth(13 * k);
        p.setPathEffect(new DashPathEffect(new float[]{9.1f * k, 8.9f * k}, 0));
        c.drawCircle(x, y, 22 * k, p);
        p.setPathEffect(null);
        p.setStrokeWidth(9 * k);
        c.drawCircle(x, y, 17 * k, p);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(x, y, 6 * k, p);
    }

    private int hit(float x, float y) {
        for (int i = 0; i < N; i++) {
            if (Math.hypot(x - px[i], y - py[i]) < bubble * 1.15f) return i;
        }
        return -1;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        float a = (float) Math.atan2(y - cy, x - cx);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                dragging = true;
                moved = false;
                downX = x;
                downY = y;
                vel = 0;
                lastAngle = a;
                float best = Float.MAX_VALUE;
                for (int i = 0; i < N; i++) {
                    float dd = (float) Math.hypot(x - px[i], y - py[i]);
                    if (dd < best) {
                        best = dd;
                        leader = i;
                    }
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                float da = a - lastAngle;
                if (da > Math.PI) da -= 2 * Math.PI;
                if (da < -Math.PI) da += 2 * Math.PI;
                target += da;
                vel = vel * 0.5f + da * 0.5f;
                lastAngle = a;
                if (Math.hypot(x - downX, y - downY) > 12 * d) moved = true;
                return true;
            }
            case MotionEvent.ACTION_UP: {
                dragging = false;
                if (!moved) {
                    int index = hit(x, y);
                    if (index >= 0) {
                        vel = 0;
                        pick.on(index);
                    }
                }
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                return true;
        }
        return true;
    }
}
