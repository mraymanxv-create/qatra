package com.qatra.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;

import java.util.Random;

// الشاشة الزجاجية المائية: تنمو من الكرة، وتلتف حولها بفجوة، وتتغير جهتها حسب مكان الكرة
final class PanelView extends View {
    interface Host {
        void open(int which);

        void close();
    }

    private static final String[] TITLES = {"ملاحظاتي", "جدولي", "تذكيراتي", "اقرأ صورة"};
    private static final int[] ACCENT = {0xFFFFD27A, 0xFF7CF7E0, 0xFFFF8AD8, 0xFFB28CFF};

    private final int[] items;
    private final Host host;
    private final Rect src;
    private final float d;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shape = new Path();
    private final RectF panel = new RectF();
    private final RectF[] tiles = new RectF[4];
    private final String[] subs = new String[4];
    private final float[][] drops = new float[9][4];
    private final OvershootInterpolator over = new OvershootInterpolator(1.1f);
    private float cx, cy, holeR, t, tClose;
    private final long born = SystemClock.uptimeMillis();
    private long closeAt = 0;
    private int downTile = -1;

    PanelView(Context c, Rect src, Host host) {
        super(c);
        this.src = src;
        items = Profile.student(c) ? new int[]{0, 1, 2, 3} : new int[]{0, 2};
        this.host = host;
        d = c.getResources().getDisplayMetrics().density;
        Random r = new Random(11);
        for (float[] q : drops) {
            q[0] = 0.08f + 0.84f * r.nextFloat();
            q[1] = 0.08f + 0.84f * r.nextFloat();
            q[2] = (3 + 7 * r.nextFloat()) * d;
            q[3] = 0.4f + 1.2f * r.nextFloat();
        }
        for (int i = 0; i < 4; i++) tiles[i] = new RectF();
        reload();
    }

    void reload() {
        Context c = getContext();
        String n = Store.firstNote(c);
        subs[0] = n == null ? "اضغط للكتابة" : n;
        String[] l = Store.nextLesson(c);
        subs[1] = l == null ? "لا جدول بعد" : l[0] + " · " + l[3];
        String[] r = Store.nextReminder(c);
        subs[2] = r == null ? "أضف تذكيراً" : r[0] + " · " + r[1];
        subs[3] = "من صورة الجدول";
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (src != null && !src.isEmpty()) {
            // الصورة داخل الودجت مرسومة fitCenter؛ نحسب مكان الكرة فيها
            boolean wide = Store.shape(getContext()) == 1;
            float bw = wide ? BallArt.WIDE_W : 400, bh = wide ? BallArt.WIDE_H : 400;
            float bx = wide ? 600 : 200, by = 200;
            float sc = Math.min(src.width() / bw, src.height() / bh);
            cx = src.exactCenterX() + (bx - bw / 2f) * sc;
            cy = src.exactCenterY() + (by - bh / 2f) * sc;
            holeR = 180 * sc + 6 * d;
        } else {
            // لم يعطنا الـ launcher مكان الكرة: نفترض أسفل اليمين
            cx = w * 0.78f;
            cy = h * 0.85f;
            holeR = 46 * d;
        }
        float m = 16 * d, pad = 18 * d, th = 74 * d, gap = 10 * d;
        float pw = Math.min(w - 2 * m, 320 * d);
        int rows = items.length / 2;
        float contentH = rows * th + (rows - 1) * gap;
        float top, bottom, contentTop;
        if (cy < h * 0.5f) {
            top = cy - holeR * 0.45f;
            contentTop = cy + holeR + gap;
            bottom = contentTop + contentH + pad;
        } else {
            bottom = cy + holeR * 0.45f;
            contentTop = cy - holeR - gap - contentH;
            top = contentTop - pad;
        }
        float left = Math.max(m, Math.min(cx - pw / 2, w - m - pw));
        panel.set(left, top, left + pw, bottom);
        float tw = (pw - 2 * pad - gap) / 2;
        for (RectF r : tiles) r.setEmpty();
        for (int k = 0; k < items.length; k++) {
            int i = items[k];
            float x = left + pad + (k % 2) * (tw + gap);
            float y = contentTop + (k / 2) * (th + gap);
            tiles[i].set(x, y, x + tw, y + th);
        }
        shape.reset();
        shape.addRoundRect(panel, 30 * d, 30 * d, Path.Direction.CW);
        Path hole = new Path();
        hole.addCircle(cx, cy, holeR, Path.Direction.CW);
        shape.op(hole, Path.Op.DIFFERENCE);
    }

    private final Runnable loop = new Runnable() {
        @Override
        public void run() {
            long now = SystemClock.uptimeMillis();
            Tilt.smooth();
            if (closeAt == 0) {
                t = over.getInterpolation(Math.min(1f, (now - born) / 420f));
            } else {
                float x = Math.min(1f, (now - closeAt) / 220f);
                t = (1 - x) * tClose;
                if (x >= 1f) {
                    host.close();
                    return;
                }
            }
            invalidate();
            postDelayed(this, 16);
        }
    };

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Tilt.start(getContext());
        post(loop);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(loop);
        Tilt.stop();
        super.onDetachedFromWindow();
    }

    void startClose() {
        if (closeAt != 0) return;
        tClose = Math.min(1f, t);
        closeAt = SystemClock.uptimeMillis();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (panel.isEmpty()) return;
        long now = SystemClock.uptimeMillis();
        float s = 0.12f + 0.88f * t;
        float wob = (closeAt == 0 && t > 0.98f) ? 0.008f : 0f;
        c.saveLayerAlpha(0, 0, getWidth(), getHeight(), (int) (255 * Math.max(0f, Math.min(1f, t * 2.5f))));
        c.scale(s, s, cx, cy);
        c.scale(1 + wob * (float) Math.sin(now / 420f), 1 + wob * (float) Math.cos(now / 530f), panel.centerX(), panel.centerY());
        glass(c);
        content(c);
        c.restore();
        float rt = (now - born) / 700f;
        if (rt < 1f) {
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2 * d);
            p.setColor(((int) (110 * (1 - rt)) << 24) | 0xFFFFFF);
            c.drawCircle(cx, cy, holeR + rt * 60 * d, p);
        }
    }

    private void glass(Canvas c) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(panel.left, panel.top, panel.right, panel.bottom, 0x9930385E, 0x99141830, Shader.TileMode.CLAMP));
        c.drawPath(shape, p);
        p.setShader(null);
        c.save();
        c.clipPath(shape);
        Liquid.draw(c, panel.left, panel.top, panel.right, panel.bottom, 0.38f, 0.7f);
        p.setShader(new LinearGradient(panel.left, panel.top, panel.left + panel.width() * 0.5f, panel.top + panel.height() * 0.55f,
                0x44FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRect(panel, p);
        p.setShader(null);
        for (float[] q : drops) drop(c, q);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(10 * d);
        p.setColor(0x1FFFFFFF);
        c.drawPath(shape, p);
        c.restore();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.6f * d);
        p.setShader(new LinearGradient(panel.left, panel.top, panel.right, panel.bottom,
                new int[]{0xDDFFFFFF, 0x22FFFFFF, 0x88FFFFFF}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawPath(shape, p);
        p.setShader(null);
    }

    // قطرة ماء على الزجاج: جسم شفاف، إطار، لمعة، وتتحرك قليلاً مع الميلان
    private void drop(Canvas c, float[] q) {
        float x = panel.left + q[0] * panel.width() + Tilt.x * 8 * d * q[3];
        float y = panel.top + q[1] * panel.height() + Tilt.y * 8 * d * q[3];
        float r = q[2];
        p.setStyle(Paint.Style.FILL);
        p.setShader(new RadialGradient(x - r * 0.3f, y - r * 0.3f, r * 1.3f, 0x66FFFFFF, 0x0DFFFFFF, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(d);
        p.setColor(0x44FFFFFF);
        c.drawCircle(x, y, r, p);
        p.setStrokeWidth(1.5f * d);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xCCFFFFFF);
        c.drawArc(new RectF(x - r * 0.72f, y - r * 0.72f, x + r * 0.72f, y + r * 0.72f), 200, 60, false, p);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(x + r * 0.35f, y + r * 0.4f, Math.max(d, r * 0.12f), p);
    }

    private String fit(String t, float maxW) {
        if (t == null) return "";
        int n = p.breakText(t, true, maxW, null);
        return n >= t.length() ? t : t.substring(0, Math.max(0, n - 1)) + "…";
    }

    private void icon(Canvas c, int i, float x, float y) {
        float k = d;
        p.setShader(null);
        p.setPathEffect(null);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(2f * k);
        p.setColor(ACCENT[i]);
        RectF r = new RectF();
        if (i == 0) {
            p.setStyle(Paint.Style.STROKE);
            r.set(x - 9 * k, y - 11 * k, x + 9 * k, y + 11 * k);
            c.drawRoundRect(r, 3 * k, 3 * k, p);
            c.drawLine(x - 4 * k, y - 4 * k, x + 4 * k, y - 4 * k, p);
            c.drawLine(x - 4 * k, y, x + 4 * k, y, p);
            c.drawLine(x - 4 * k, y + 4 * k, x + 1 * k, y + 4 * k, p);
        } else if (i == 1) {
            p.setStyle(Paint.Style.STROKE);
            r.set(x - 11 * k, y - 9 * k, x + 11 * k, y + 11 * k);
            c.drawRoundRect(r, 4 * k, 4 * k, p);
            c.drawLine(x - 11 * k, y - 3 * k, x + 11 * k, y - 3 * k, p);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(x - 5 * k, y + 3 * k, 1.8f * k, p);
            c.drawCircle(x + 1 * k, y + 3 * k, 1.8f * k, p);
            c.drawCircle(x + 7 * k, y + 3 * k, 1.8f * k, p);
            c.drawCircle(x - 5 * k, y + 8 * k, 1.8f * k, p);
            c.drawCircle(x + 1 * k, y + 8 * k, 1.8f * k, p);
        } else if (i == 2) {
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(x, y - 3 * k, 7.5f * k, p);
            r.set(x - 9 * k, y - 3 * k, x + 9 * k, y + 6 * k);
            c.drawRoundRect(r, 2.5f * k, 2.5f * k, p);
            c.drawCircle(x, y + 9 * k, 2.4f * k, p);
        } else {
            p.setStyle(Paint.Style.STROKE);
            r.set(x - 11 * k, y - 9 * k, x + 11 * k, y + 9 * k);
            c.drawRoundRect(r, 4 * k, 4 * k, p);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(x + 5 * k, y - 3 * k, 2.2f * k, p);
            Path m = new Path();
            m.moveTo(x - 9 * k, y + 7 * k);
            m.lineTo(x - 3 * k, y - 1 * k);
            m.lineTo(x + 2 * k, y + 5 * k);
            m.lineTo(x + 5 * k, y + 2 * k);
            m.lineTo(x + 9 * k, y + 7 * k);
            m.close();
            c.drawPath(m, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    private void content(Canvas c) {
        p.setTextAlign(Paint.Align.CENTER);
        for (int i : items) {
            RectF r = tiles[i];
            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            p.setColor(0x24FFFFFF);
            c.drawRoundRect(r, 22 * d, 22 * d, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(d);
            p.setColor(0x44FFFFFF);
            c.drawRoundRect(r, 22 * d, 22 * d, p);
            p.setStyle(Paint.Style.FILL);
            icon(c, i, r.centerX(), r.top + 19 * d);
            p.setTextAlign(Paint.Align.CENTER);
            p.setStyle(Paint.Style.FILL);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextSize(13 * d);
            p.setColor(0xFFFFFFFF);
            c.drawText(TITLES[i], r.centerX(), r.top + 47 * d, p);
            p.setTypeface(Typeface.DEFAULT);
            p.setTextSize(10.5f * d);
            p.setColor(0xB3FFFFFF);
            c.drawText(fit(subs[i], r.width() - 14 * d), r.centerX(), r.top + 63 * d, p);
        }
    }

    private int hit(float x, float y) {
        for (int i = 0; i < 4; i++) if (tiles[i].contains(x, y)) return i;
        return -1;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            downTile = hit(e.getX(), e.getY());
            return true;
        }
        if (a == MotionEvent.ACTION_UP) {
            int up = hit(e.getX(), e.getY());
            if (downTile >= 0 && up == downTile) {
                host.open(up);
            } else if (downTile < 0 && !panel.contains(e.getX(), e.getY())) {
                startClose();
            }
            downTile = -1;
        } else if (a == MotionEvent.ACTION_CANCEL) {
            downTile = -1;
        }
        return true;
    }
}
