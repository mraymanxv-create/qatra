package com.qatra.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

// لوحة الصوت: لؤلؤي (0) ، أسود زجاجي (1) ، كريستال أزرق (3) ، شريط الحافة (4). الرقم 2 = لوحة سامسونج
final class VolumeView extends View {
    static final int W = 84, H = 270;   // dp
    private static final Paint P = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RectF R = new RectF();
    private static final Path PA = new Path();

    private final int theme;
    private final Runnable done;
    private final float d;
    private float target, cur, appear;
    private long idleSince, last;
    private boolean leaving;
    private final VolumeSkin skin; // للشكلين الأزرقين فقط
    private float speed;           // سرعة السائل (نابض)
    private float phase;           // 0 داخل الحافة ، 1 ظاهر

    static int widthDp(int theme) {
        return theme == VolumeSkin.EDGE ? VolumeSkin.EDGE_W : W;
    }

    static int heightDp(int theme) {
        return theme == VolumeSkin.EDGE ? VolumeSkin.EDGE_H : H;
    }

    // شريط الحافة يبدأ أعلى، بجانب أزرار الصوت
    static int defaultY(int theme) {
        return theme == VolumeSkin.EDGE ? 32 : 50;
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            long now = SystemClock.uptimeMillis();
            float dt = Math.min(50, now - last) / 16f;
            last = now;
            Tilt.smooth();
            float ms = dt * 16;
            if (skin != null) {
                // نابض بارتداد خفيف عند التوقف
                for (float left = ms / 1000f; left > 0; left -= 0.008f) {
                    float step = Math.min(left, 0.008f);
                    speed += ((target - cur) * 260f - speed * 21f) * step;
                    cur += speed * step;
                }
                if (Math.abs(target - cur) < 0.001f && Math.abs(speed) < 0.01f) {
                    cur = target;
                    speed = 0;
                }
                phase = leaving ? phase - ms / 240f : Math.min(1f, phase + ms / 260f);
                appear = Math.max(0f, phase);
            } else {
                cur += (target - cur) * Math.min(1f, 0.20f * dt);
                if (Math.abs(target - cur) < 0.001f) cur = target;
                if (leaving) appear -= 0.07f * dt; else appear = Math.min(1f, appear + 0.10f * dt);
            }
            if (!leaving && now - idleSince > 1900) leaving = true;
            if (leaving && appear <= 0f) {
                done.run();
                return;
            }
            invalidate();
            postDelayed(this, 16);
        }
    };

    VolumeView(Context c, int theme, Runnable done) {
        super(c);
        this.theme = theme;
        this.done = done;
        this.d = c.getResources().getDisplayMetrics().density;
        this.skin = theme >= VolumeSkin.CRYSTAL ? new VolumeSkin(theme, d) : null;
    }

    void show(float level) {
        target = Math.max(0f, Math.min(1f, level));
        if (!isAttachedToWindow2()) cur = target;
        idleSince = SystemClock.uptimeMillis();
        leaving = false;
    }

    private boolean isAttachedToWindow2() {
        return last != 0;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Tilt.start(getContext());
        last = SystemClock.uptimeMillis();
        idleSince = last;
        removeCallbacks(tick);
        post(tick);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(tick);
        Tilt.stop();
        super.onDetachedFromWindow();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) {
            float tubeTop = (44 + 5) * d;
            float base = (44 + 210 - 5 - 40) * d;
            float span = base - tubeTop - 4 * d;
            if (skin != null) {
                boolean edge = theme == VolumeSkin.EDGE;
                base = (edge ? VolumeSkin.EDGE_BOTTOM : VolumeSkin.TUBE_BOTTOM) * d;
                span = base - (edge ? VolumeSkin.EDGE_TOP : VolumeSkin.TUBE_TOP) * d;
            }
            float level = Math.max(0f, Math.min(1f, (base - e.getY()) / span));
            target = level;
            idleSince = SystemClock.uptimeMillis();
            leaving = false;
            if (DropService.instance != null) DropService.instance.setVolume(level);
        }
        return true;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (theme == VolumeSkin.EDGE) {
            edge(c);
            return;
        }
        int sv = c.saveLayerAlpha(0, 0, getWidth(), getHeight(), (int) (255 * Math.max(0f, Math.min(1f, appear))));
        c.translate((1 - appear) * 34 * d, 0);
        float slosh = (float) Math.sin(SystemClock.uptimeMillis() / 130.0) * Math.min(7f, Math.abs(target - cur) * 60f);
        if (skin != null) skin.draw(c, cur, Math.round(target * 100), Tilt.x * 3f + slosh * 0.4f);
        else paint(c, getWidth(), getHeight(), d, cur, theme, Tilt.x * 9f + slosh, SystemClock.uptimeMillis() / 1000f);
        c.restoreToCount(sv);
    }

    // يخرج من داخل الحافة ويتمدد كقطرة ؛ المحور على الحافة فلا ينفتح أي فراغ
    private void edge(Canvas c) {
        float p = Math.max(0f, Math.min(1f, phase)), u = p - 1;
        float a = leaving ? 1 + u * u * u : 1 + u * u * (2.6f * u + 1.6f);
        int sv = c.saveLayerAlpha(0, 0, getWidth(), getHeight(), (int) (255 * Math.min(1f, p * 3)));
        c.translate(Math.max(0f, 1 - a) * getWidth(), 0);
        float over = Math.max(0f, a - 1);
        c.scale(1 + over * 1.2f, 1 - over * 0.25f, getWidth(), getHeight() / 2f);
        float slosh = (float) Math.sin(SystemClock.uptimeMillis() / 110.0) * Math.min(2f, Math.abs(speed) * 1.5f);
        skin.draw(c, cur, Math.round(target * 100), Tilt.x * 2.5f + slosh);
        c.restoreToCount(sv);
    }

    private static void speaker(Canvas c, float x, float y, float k, boolean waves) {
        c.save();
        c.translate(x, y);
        c.scale(k, k);
        PA.reset();
        PA.moveTo(-12, -6);
        PA.lineTo(-5, -6);
        PA.lineTo(5, -14);
        PA.lineTo(5, 14);
        PA.lineTo(-5, 6);
        PA.lineTo(-12, 6);
        PA.close();
        P.setShader(null);
        P.setStyle(Paint.Style.FILL);
        P.setColor(0x73000000);
        c.save();
        c.translate(0, 2);
        c.drawPath(PA, P);
        c.restore();
        P.setColor(0xF2FFFFFF);
        c.drawPath(PA, P);
        if (waves) {
            P.setStyle(Paint.Style.STROKE);
            P.setStrokeWidth(3f);
            P.setStrokeCap(Paint.Cap.ROUND);
            PA.reset();
            PA.moveTo(10, -7);
            PA.quadTo(16, 0, 10, 7);
            c.drawPath(PA, P);
            PA.reset();
            PA.moveTo(14, -13);
            PA.quadTo(24, 0, 14, 13);
            c.drawPath(PA, P);
        }
        c.restore();
    }

    // يرسم الأنبوب كاملاً داخل مساحة (w × h) ؛ يُستعمل للوحة وللمعاينات
    static void paint(Canvas c, float w, float h, float d, float f, int theme, float tiltDeg, float time) {
        if (theme >= VolumeSkin.CRYSTAL) { // للمعاينة فقط ، اللوحة الحيّة تحتفظ بنسختها
            c.save();
            if (theme == VolumeSkin.EDGE) c.translate(w - VolumeSkin.EDGE_W * d, (h - VolumeSkin.EDGE_H * d) / 2f);
            else c.translate(w / 2f - W * d / 2f, 0);
            new VolumeSkin(theme, d).draw(c, f, Math.round(f * 100), 1.5f);
            c.restore();
            return;
        }
        boolean black = theme == 1;
        int A = black ? 0xFF3E3E48 : 0xFFFFFFFF;
        int B = black ? 0xFF030304 : 0xFFAEB8C8;
        int glow = black ? 0xFF000000 : 0xFFDDE6F5;
        float tw = 36 * d, th = 210 * d;
        float cx = w / 2f, x = cx - tw / 2f, y = 44 * d;

        // الظل والتوهج تحت الأنبوب
        for (int k = 0; k < 2; k++) {
            float rr = tw * (k == 0 ? 0.9f : 0.6f);
            int col = k == 0 ? 0x99000000 : ((k == 1 ? 0x70 : 0) << 24) | (glow & 0xFFFFFF);
            P.setStyle(Paint.Style.FILL);
            P.setShader(new RadialGradient(cx, y + th + 8 * d, rr, col, col & 0xFFFFFF, Shader.TileMode.CLAMP));
            c.save();
            c.scale(1f, 0.2f, cx, y + th + 8 * d);
            c.drawCircle(cx, y + th + 8 * d, rr, P);
            c.restore();
        }
        P.setShader(null);

        // الغلاف الزجاجي
        R.set(x, y, x + tw, y + th);
        P.setStyle(Paint.Style.FILL);
        P.setColor(black ? 0x4DFFFFFF : 0x730A1217);
        c.drawRoundRect(R, tw / 2f, tw / 2f, P);
        P.setShader(new LinearGradient(x, 0, x + tw, 0,
                new int[]{0x8CFFFFFF, 0x24FFFFFF, 0x0AFFFFFF, 0x29FFFFFF, 0x99FFFFFF},
                new float[]{0f, 0.10f, 0.5f, 0.9f, 1f}, Shader.TileMode.CLAMP));
        c.drawRoundRect(R, tw / 2f, tw / 2f, P);
        P.setShader(null);

        // التجويف
        float ix = x + 5 * d, iw = tw - 10 * d, iy = y + 5 * d, ih = th - 10 * d, cap = 40 * d;
        float base = iy + ih - cap;
        float span = base - iy - 4 * d;
        float top = base - f * span;
        RectF cav = new RectF(ix, iy, ix + iw, iy + ih);
        Path cavPath = new Path();
        cavPath.addRoundRect(cav, iw / 2f, iw / 2f, Path.Direction.CW);
        int sv = c.save();
        c.clipPath(cavPath);
        P.setColor(0x59000000);
        c.drawRect(ix, iy, ix + iw, iy + ih, P);
        if (f > 0.001f) {
            P.setShader(new LinearGradient(0, top, 0, iy + ih, A, B, Shader.TileMode.CLAMP));
            c.drawRect(ix, top, ix + iw, iy + ih, P);
            P.setShader(new LinearGradient(ix, 0, ix + iw, 0,
                    new int[]{0x8C000000, 0x0D000000, 0x4DFFFFFF, 0x00FFFFFF, 0x1F000000, 0x99000000},
                    new float[]{0f, 0.18f, 0.32f, 0.55f, 0.85f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(ix, top, ix + iw, iy + ih, P);
            P.setShader(null);
            // فقاعات صاعدة
            for (int i = 0; i < 3; i++) {
                float ph = (time * (0.10f + 0.04f * i) + i * 0.37f) % 1f;
                float by = base - ph * (base - top);
                float bx = ix + iw * (0.30f + 0.2f * i) + (float) Math.sin(time * 2 + i) * 1.5f * d;
                if (by > top + 6 * d) {
                    float br = (1.6f + i * 0.9f) * d;
                    P.setStyle(Paint.Style.FILL);
                    P.setColor(0x2EFFFFFF);
                    c.drawCircle(bx, by, br, P);
                    P.setStyle(Paint.Style.STROKE);
                    P.setStrokeWidth(d);
                    P.setColor(0x99FFFFFF);
                    c.drawCircle(bx, by, br, P);
                }
            }
            P.setStyle(Paint.Style.FILL);
            // سطح السائل البيضاوي (يميل مع الهاتف)
            c.save();
            c.rotate(tiltDeg, cx, top);
            R.set(ix - 2 * d, top - 5 * d, ix + iw + 2 * d, top + 5 * d);
            P.setColor(A);
            c.drawOval(R, P);
            P.setShader(new RadialGradient(cx, top, iw * 0.6f, 0xE6FFFFFF, (A & 0xFFFFFF) | 0xE6000000, Shader.TileMode.CLAMP));
            c.drawOval(R, P);
            P.setShader(null);
            R.set(cx - 9 * d, top - 2.4f * d, cx + 1 * d, top + 0.8f * d);
            P.setColor(0xCCFFFFFF);
            c.drawOval(R, P);
            c.restore();
            // وهج القاع
            P.setShader(new RadialGradient(cx, iy + ih - 5 * d, iw * 0.55f, (B & 0xFFFFFF) | 0xCC000000, B & 0xFFFFFF, Shader.TileMode.CLAMP));
            c.save();
            c.scale(1f, 0.5f, cx, iy + ih - 5 * d);
            c.drawCircle(cx, iy + ih - 5 * d, iw * 0.55f, P);
            c.restore();
            P.setShader(null);
        }
        c.restoreToCount(sv);

        // القاعدة الزجاجية السميكة وأيقونة الصوت
        R.set(ix, iy + ih - cap, ix + iw, iy + ih);
        Path capPath = new Path();
        capPath.addRoundRect(R, iw / 2f, iw / 2f, Path.Direction.CW);
        sv = c.save();
        c.clipPath(capPath);
        P.setStyle(Paint.Style.FILL);
        P.setShader(new LinearGradient(0, iy + ih - cap, 0, iy + ih,
                new int[]{0x61FFFFFF, 0x1AFFFFFF, 0x47FFFFFF}, null, Shader.TileMode.CLAMP));
        c.drawRect(ix, iy + ih - cap, ix + iw, iy + ih, P);
        P.setShader(null);
        P.setColor(0xB3FFFFFF);
        c.drawRect(ix, iy + ih - cap, ix + iw, iy + ih - cap + 2 * d, P);
        c.restoreToCount(sv);
        speaker(c, cx - 1 * d, iy + ih - cap / 2f + 1 * d, 0.62f * d, f > 0.001f);

        // الحواف والانعكاسات
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.7f * d);
        P.setShader(new LinearGradient(0, y, 0, y + th, new int[]{0xF2FFFFFF, 0x40FFFFFF, 0xB3FFFFFF}, null, Shader.TileMode.CLAMP));
        R.set(x + 1 * d, y + 1 * d, x + tw - 1 * d, y + th - 1 * d);
        c.drawRoundRect(R, tw / 2f, tw / 2f, P);
        P.setShader(null);
        P.setStrokeWidth(0.9f * d);
        P.setColor(0x47FFFFFF);
        c.drawRoundRect(cav, iw / 2f, iw / 2f, P);
        // خط لامع طويل على اليسار
        P.setStyle(Paint.Style.FILL);
        float sy0 = y + 16 * d, sy1 = y + th * 0.6f;
        P.setShader(new LinearGradient(0, sy0, 0, sy1, new int[]{0x00FFFFFF, 0x99FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        R.set(x + 7 * d, sy0, x + 10.2f * d, sy1);
        c.drawRoundRect(R, 1.6f * d, 1.6f * d, P);
        P.setShader(null);
        P.setColor(0xE6FFFFFF);
        c.drawCircle(x + 10 * d, y + 10 * d, 2.3f * d, P);
        P.setColor(0x59FFFFFF);
        R.set(x + tw - 9.5f * d, y + 30 * d, x + tw - 7.5f * d, y + 30 * d + th * 0.3f);
        c.drawRoundRect(R, d, d, P);
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeCap(Paint.Cap.ROUND);
        P.setStrokeWidth(1.6f * d);
        P.setColor(0x8CFFFFFF);
        PA.reset();
        PA.moveTo(x + 9 * d, y + 6 * d);
        PA.quadTo(cx, y - 1 * d, x + tw - 9 * d, y + 6 * d);
        c.drawPath(PA, P);

        // الرقم فوق الأنبوب
        P.setStyle(Paint.Style.FILL);
        P.setColor(0xFFFFFFFF);
        P.setTextSize(19 * d);
        P.setTextAlign(Paint.Align.CENTER);
        P.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        P.setShadowLayer(3 * d, 0, 1.5f * d, 0xB3000000);
        c.drawText(String.valueOf(Math.round(f * 100)), cx, 31 * d, P);
        P.clearShadowLayer();
        P.setTypeface(null);
    }
}
