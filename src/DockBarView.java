package com.qatra.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;

// شريط زجاجي ينزل من الكاميرا فيه 4 تطبيقات: لمسة = فتح ، ضغط مطوّل وسحب = نافذة عائمة
final class DockBarView extends View {
    static final int W = 292, H = 88;      // مقاس الشريط بالـ dp
    private static final int GW = 230, GH = 320; // مقاس النافذة العائمة بالـ dp
    private static final int[] COL = {0xFF5CF2FF, 0xFFB28CFF, 0xFFFF6FC0};

    private final DropService svc;
    private final float d;
    private final int ox, oy; // مكان الشريط على الشاشة
    private final String[] pkg = new String[4];
    private final String[] label = new String[4];
    private final Bitmap[] icon = new Bitmap[4];
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final int[] loc = new int[2];

    private float appear = 0f;
    private boolean closing, dragging;
    private int down = -1;
    private boolean moved;
    private float sx, sy, rx, ry;
    private long dragStart;

    private final Runnable longPress = new Runnable() {
        @Override
        public void run() {
            if (down < 0 || pkg[down] == null || moved) return;
            dragging = true;
            dragStart = SystemClock.uptimeMillis();
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            svc.dockExpand();
            postInvalidateOnAnimation();
        }
    };
    private final Runnable idle = new Runnable() {
        @Override
        public void run() {
            close();
        }
    };

    DockBarView(Context c, DropService svc, int ox, int oy) {
        super(c);
        this.svc = svc;
        this.ox = ox;
        this.oy = oy;
        d = c.getResources().getDisplayMetrics().density;
        SharedPreferences sp = c.getSharedPreferences("qatra", Context.MODE_PRIVATE);
        PackageManager pm = c.getPackageManager();
        int sz = (int) (48 * d);
        for (int i = 0; i < 4; i++) {
            String k = sp.getString("dk" + i, "");
            if (k == null || k.isEmpty()) continue;
            try {
                Drawable dr = pm.getApplicationIcon(k);
                Bitmap b = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
                Canvas cv = new Canvas(b);
                dr.setBounds(0, 0, sz, sz);
                dr.draw(cv);
                icon[i] = b;
                label[i] = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(k, 0)));
                pkg[i] = k;
            } catch (Throwable ignored) { }
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(320);
        a.setInterpolator(new OvershootInterpolator(1.3f));
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator v) {
                appear = (Float) v.getAnimatedValue();
                invalidate();
            }
        });
        a.start();
        postDelayed(idle, 6500);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(idle);
        removeCallbacks(longPress);
        super.onDetachedFromWindow();
    }

    void close() {
        if (closing) return;
        closing = true;
        removeCallbacks(idle);
        ValueAnimator a = ValueAnimator.ofFloat(appear, 0f);
        a.setDuration(180);
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator v) {
                appear = (Float) v.getAnimatedValue();
                invalidate();
                if (appear <= 0.01f) svc.removeDockBar();
            }
        });
        a.start();
    }

    // مستطيل الشريط بإحداثيات هذا الـ View
    private void pill(RectF out) {
        float l = dragging || svc.dockExpanded() ? ox : 0;
        float t = dragging || svc.dockExpanded() ? oy : 0;
        out.set(l, t, l + W * d, t + H * d);
    }

    private int hit(float x, float y) {
        pill(r);
        if (!r.contains(x, y)) return -1;
        int i = (int) ((x - r.left) / (r.width() / 4f));
        return Math.max(0, Math.min(3, i));
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_OUTSIDE:
                if (!dragging) close();
                return true;
            case MotionEvent.ACTION_DOWN:
                removeCallbacks(idle);
                down = hit(e.getX(), e.getY());
                sx = rx = e.getRawX();
                sy = ry = e.getRawY();
                moved = false;
                if (down >= 0 && pkg[down] != null) postDelayed(longPress, 380);
                return true;
            case MotionEvent.ACTION_MOVE:
                rx = e.getRawX();
                ry = e.getRawY();
                if (!dragging && Math.hypot(rx - sx, ry - sy) > 14 * d) {
                    moved = true;
                    removeCallbacks(longPress);
                    if (sy - ry > 40 * d) close(); // سحب للأعلى يغلق الشريط
                }
                if (dragging) postInvalidateOnAnimation();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(longPress);
                if (dragging) {
                    dragging = false;
                    boolean cancel = e.getActionMasked() == MotionEvent.ACTION_CANCEL;
                    getLocationOnScreen(loc);
                    float far = ry - (oy + H * d);
                    if (!cancel && far > 50 * d && down >= 0 && pkg[down] != null) {
                        int sw = getResources().getDisplayMetrics().widthPixels;
                        int sh = getResources().getDisplayMetrics().heightPixels;
                        int w = (int) (GW * d), h = (int) (GH * d);
                        int l = (int) Math.max(0, Math.min(sw - w, rx - w / 2f));
                        int t = (int) Math.max(0, Math.min(sh - h, ry - 17 * d));
                        svc.launchDockApp(pkg[down], new Rect(l, t, l + w, t + h));
                        close();
                    } else {
                        svc.dockCollapse();
                        postDelayed(idle, 4000);
                        invalidate();
                    }
                } else if (!moved && e.getActionMasked() == MotionEvent.ACTION_UP && down >= 0) {
                    if (pkg[down] == null) svc.openDockSettings();
                    else svc.launchDockApp(pkg[down], null);
                    close();
                } else if (!closing) {
                    postDelayed(idle, 4000);
                }
                down = -1;
                return true;
        }
        return true;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (appear <= 0.01f) return;
        pill(r);
        float a = Math.min(1f, appear * 1.4f);
        float sc = 0.45f + 0.55f * appear;
        int layer = c.saveLayerAlpha(0, 0, getWidth(), getHeight(), (int) (255 * a));
        c.save();
        c.scale(sc, Math.max(0.05f, appear), r.centerX(), r.top);

        float rad = 34 * d;
        // جسم زجاجي
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xDD14112C);
        c.drawRoundRect(r, rad, rad, p);
        p.setColor(0x22FFFFFF);
        c.drawRoundRect(new RectF(r.left + 3 * d, r.top + 3 * d, r.right - 3 * d, r.top + r.height() * 0.5f), rad, rad, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f * d);
        p.setColor(0x66FFFFFF);
        c.drawRoundRect(r, rad, rad, p);

        float slot = r.width() / 4f;
        for (int i = 0; i < 4; i++) {
            float cx = r.left + slot * (i + 0.5f), cy = r.centerY();
            boolean lifted = dragging && i == down;
            if (pkg[i] == null) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2 * d);
                p.setColor(COL[i % 3] & 0x00FFFFFF | 0x99000000);
                c.drawCircle(cx, cy, 22 * d, p);
                p.setStrokeCap(Paint.Cap.ROUND);
                c.drawLine(cx - 8 * d, cy, cx + 8 * d, cy, p);
                c.drawLine(cx, cy - 8 * d, cx, cy + 8 * d, p);
                p.setStrokeCap(Paint.Cap.BUTT);
            } else {
                p.setStyle(Paint.Style.FILL);
                p.setColor(0x33FFFFFF);
                c.drawCircle(cx, cy, 27 * d, p);
                p.setAlpha(lifted ? 90 : 255);
                c.drawBitmap(icon[i], cx - icon[i].getWidth() / 2f, cy - icon[i].getHeight() / 2f, p);
                p.setAlpha(255);
            }
        }
        c.restore();
        c.restoreToCount(layer);

        if (dragging && down >= 0 && icon[down] != null) drawGhost(c);
    }

    // النافذة العائمة التي تتبع الإصبع مثل ويندوز
    private void drawGhost(Canvas c) {
        getLocationOnScreen(loc);
        float t = Math.min(1f, (SystemClock.uptimeMillis() - dragStart) / 220f);
        float e = 1 - (1 - t) * (1 - t);
        float gx = rx - loc[0], gy = ry - loc[1];
        float w = (60 + (GW - 60) * e) * d, h = (80 + (GH - 80) * e) * d;
        float l = gx - w / 2f, top = gy - 17 * d;
        RectF win = new RectF(l, top, l + w, top + h);
        float rad = 16 * d;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x55000000);
        c.drawRoundRect(new RectF(win.left + 4 * d, win.top + 8 * d, win.right + 4 * d, win.bottom + 8 * d), rad, rad, p);
        p.setColor(0xF0171433);
        c.drawRoundRect(win, rad, rad, p);
        // شريط العنوان
        float bar = 34 * d * e;
        Path clip = new Path();
        clip.addRoundRect(win, rad, rad, Path.Direction.CW);
        c.save();
        c.clipPath(clip);
        p.setColor(0xFF26214F);
        c.drawRect(win.left, win.top, win.right, win.top + bar, p);
        c.restore();
        if (e > 0.6f) {
            float s = 18 * d;
            c.drawBitmap(Bitmap.createScaledBitmap(icon[down], (int) s, (int) s, true), win.left + 10 * d, win.top + (bar - s) / 2f, null);
            p.setColor(0xFFFFFFFF);
            p.setTextSize(12 * d);
            c.drawText(label[down], win.left + 34 * d, win.top + bar / 2f + 4 * d, p);
            for (int i = 0; i < 3; i++) {
                p.setColor(COL[i]);
                c.drawCircle(win.right - (14 + i * 16) * d, win.top + bar / 2f, 4.5f * d, p);
            }
        }
        float s = 64 * d * (0.5f + 0.5f * e);
        c.drawBitmap(Bitmap.createScaledBitmap(icon[down], (int) s, (int) s, true), win.centerX() - s / 2f, win.top + bar + (h - bar) / 2f - s / 2f, null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * d);
        p.setColor(0x99FFFFFF);
        c.drawRoundRect(win, rad, rad, p);
        postInvalidateOnAnimation();
    }
}
