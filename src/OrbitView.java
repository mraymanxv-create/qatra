package com.qatra.app;

import android.content.Context;
import android.graphics.Canvas;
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
    private static final int[] ARMS = {0xFF9FC8FF, 0xFFE8EEFF, 0xFFE8CE96};
    private static final int INK = 0xFFEAF2FF; // لون الرموز الأحادي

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
    private int pressed = -1;
    private final float[][] squeeze = new float[N][2]; // انضغاط القطرة: {المقدار، السرعة}
    // ظلال القطرة مبنية مرة واحدة بنصف قطر 100 ثم تُكبَّر
    private final Shader halo = new RadialGradient(0, 12, 128, new int[]{0x66000000, 0x33000000, 0x00000000},
            new float[]{0.5f, 0.8f, 1f}, Shader.TileMode.CLAMP);
    private final Shader body = new RadialGradient(-18, -30, 150, new int[]{0x552F5FB0, 0x8812285A, 0xCC050C22},
            new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP);
    private final Shader caustic = new RadialGradient(0, 78, 78, 0x669CC4FF, 0x009CC4FF, Shader.TileMode.CLAMP);
    private final Shader shine = new LinearGradient(0, -86, 0, -30, 0x99FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP);
    private final Shader rim = new LinearGradient(-70, -100, 70, 100,
            new int[]{0xE6E8F2FF, 0x22BFD8FF, 0x10BFD8FF, 0x99BFD8FF}, new float[]{0f, 0.35f, 0.65f, 1f},
            Shader.TileMode.CLAMP);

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
        back = new LinearGradient(0, 0, w, h, LiquidBg.PAGE, null, Shader.TileMode.CLAMP);
        glow = new RadialGradient(cx, cy, ring * 0.95f, 0x50336AC4, 0x00336AC4, Shader.TileMode.CLAMP);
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
            LiquidGlass.spring(squeeze[i], i == pressed ? 1f : 0f, 0.016f);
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
        p.setColor(0xFFFFFFFF);
        p.setShader(back);
        c.drawRect(0, 0, w, h, p);
        Tilt.smooth();
        Liquid.calm(c, 0, 0, w, h, 0.6f, 0.5f);
        p.setColor(0xFFFFFFFF);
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

    // قطرة ماء: ظل ، جسم أزرق شبه شفاف ، ضوء منعكس في القاع ، لمعة علوية وحافة رقيقة
    private void drop(Canvas c, float x, float y, float r, boolean top, float press) {
        c.save();
        c.translate(x, y);
        c.scale(r / 100f * (1 + 0.04f * press), r / 100f * (1 - 0.07f * press));
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        p.setShader(halo);
        c.drawCircle(0, 12, 128, p);
        p.setShader(body);
        c.drawCircle(0, 0, 100, p);
        p.setShader(caustic);
        c.drawCircle(0, 0, 97, p);
        p.setShader(shine);
        box.set(-58, -88, 58, -34);
        c.drawOval(box, p);
        p.setShader(rim);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(top ? 4.5f : 3f);
        c.drawCircle(0, 0, 98.5f, p);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xCCFFFFFF);
        c.drawCircle(-52, -50, 6, p);
        c.restore();
    }

    private void drawItem(Canvas c, int i, float x, float y, float r, float near) {
        float press = squeeze[i][0];
        p.setPathEffect(null);
        drop(c, x, y, r, near > 0.92f, press);
        c.save();
        c.translate(x, y);
        float k = r / 46f * (1 - 0.06f * press);
        c.scale(k, k);
        p.setShader(null);
        p.setColor(INK);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        if (i == 0) notif(c);
        else if (i == 1) effects(c);
        else if (i == 2) widgets(c);
        else if (i == 3) creature(c);
        else motion(c);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStyle(Paint.Style.FILL);
        c.restore();
        int alpha = (int) (255 * (0.55f + 0.45f * near));
        text(c, NAMES[i], x, y + r + 22 * d, 15, (alpha << 24) | 0x00FFFFFF, near > 0.92f);
    }

    // الرموز مرسومة حول (0,0) داخل دائرة نصف قطرها 46
    private void notif(Canvas c) {
        path.reset();
        path.moveTo(-18, 10);
        path.lineTo(-13, 5);
        path.lineTo(-13, -4);
        path.cubicTo(-13, -23, 13, -23, 13, -4);
        path.lineTo(13, 5);
        path.lineTo(18, 10);
        path.close();
        c.drawPath(path, p);
        c.drawLine(-5, 17, 5, 17, p);
        c.drawLine(0, -18, 0, -21, p);
    }

    private void star(Canvas c, float x, float y, float r) {
        float q = r * 0.2f;
        path.reset();
        path.moveTo(x, y - r);
        path.quadTo(x + q, y - q, x + r, y);
        path.quadTo(x + q, y + q, x, y + r);
        path.quadTo(x - q, y + q, x - r, y);
        path.quadTo(x - q, y - q, x, y - r);
        path.close();
        c.drawPath(path, p);
    }

    private void effects(Canvas c) {
        star(c, -4, 3, 19);
        p.setStyle(Paint.Style.FILL);
        star(c, 13, -13, 8);
    }

    private void widgets(Canvas c) {
        box.set(-18, -18, -3, -3);
        c.drawRoundRect(box, 5, 5, p);
        box.set(3, -18, 18, -3);
        c.drawRoundRect(box, 5, 5, p);
        box.set(-18, 3, -3, 18);
        c.drawRoundRect(box, 5, 5, p);
        c.drawCircle(10.5f, 10.5f, 7.5f, p);
    }

    private void creature(Canvas c) {
        c.drawCircle(0, 0, 20, p);
        box.set(-8, -2, 8, 11);
        c.drawArc(box, 25, 130, false, p);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(-7, -5, 2.8f, p);
        c.drawCircle(7, -5, 2.8f, p);
    }

    private void motion(Canvas c) {
        for (int i = 0; i < 3; i++) {
            float r = 20 - i * 6.5f;
            box.set(-r, -r, r, r);
            c.drawArc(box, spin * 90 * (i + 1) + i * 110, 250, false, p);
        }
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(0, 0, 2.5f, p);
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
                pressed = hit(x, y);
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                float da = a - lastAngle;
                if (da > Math.PI) da -= 2 * Math.PI;
                if (da < -Math.PI) da += 2 * Math.PI;
                target += da;
                vel = vel * 0.5f + da * 0.5f;
                lastAngle = a;
                if (Math.hypot(x - downX, y - downY) > 12 * d) {
                    moved = true;
                    pressed = -1;
                }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                dragging = false;
                pressed = -1;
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
                pressed = -1;
                return true;
        }
        return true;
    }
}
