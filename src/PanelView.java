package com.qatra.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;

import java.util.Random;

// الشاشة الزجاجية المائية: تنمو من الكرة، وتلتف حولها بفجوة، وتتغير جهتها حسب مكان الكرة
final class PanelView extends View {
    interface Host {
        void pick(int slot);
        void launch(String pkg);
        void close();
    }

    private static final String[][] DEFAULTS = {
            {"com.samsung.android.dialer", "com.google.android.dialer"},
            {"com.sec.android.app.camera", "com.google.android.GoogleCamera"},
            {"com.android.chrome", "com.sec.android.app.sbrowser"},
            {"com.samsung.android.messaging", "com.google.android.apps.messaging"}};

    private final Host host;
    private final Rect src;
    private final float d;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shape = new Path();
    private final RectF panel = new RectF();
    private final RectF[] tiles = new RectF[4];
    private final String[] pkgs = new String[4], names = new String[4];
    private final Drawable[] icons = new Drawable[4];
    private final float[][] drops = new float[9][4];
    private final OvershootInterpolator over = new OvershootInterpolator(1.1f);
    private float cx, cy, holeR, t, tClose;
    private final long born = SystemClock.uptimeMillis();
    private long closeAt = 0;
    private int downTile = -1;
    private boolean longDone = false;

    PanelView(Context c, Rect src, Host host) {
        super(c);
        this.src = src;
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
        SharedPreferences prefs = getContext().getSharedPreferences("qatra", Context.MODE_PRIVATE);
        PackageManager pm = getContext().getPackageManager();
        for (int i = 0; i < 4; i++) {
            String pkg = prefs.getString("ball_" + i, null);
            if (pkg == null) {
                pkg = "";
                for (String cand : DEFAULTS[i]) {
                    if (pm.getLaunchIntentForPackage(cand) != null) {
                        pkg = cand;
                        break;
                    }
                }
            }
            pkgs[i] = pkg;
            icons[i] = null;
            names[i] = "";
            if (!pkg.isEmpty()) {
                try {
                    icons[i] = pm.getApplicationIcon(pkg);
                    names[i] = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
                } catch (PackageManager.NameNotFoundException e) {
                    pkgs[i] = "";
                }
            }
        }
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (src != null && !src.isEmpty()) {
            cx = src.exactCenterX();
            cy = src.exactCenterY();
            holeR = Math.min(src.width(), src.height()) * 0.45f + 6 * d;
        } else {
            // لم يعطنا الـ launcher مكان الكرة: نفترض أسفل اليمين
            cx = w * 0.78f;
            cy = h * 0.85f;
            holeR = 46 * d;
        }
        float m = 16 * d, pad = 18 * d, th = 74 * d, gap = 10 * d;
        float pw = Math.min(w - 2 * m, 320 * d);
        float contentH = 2 * th + gap;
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
        for (int i = 0; i < 4; i++) {
            float x = left + pad + (i % 2) * (tw + gap);
            float y = contentTop + (i / 2) * (th + gap);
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

    private void content(Canvas c) {
        p.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < 4; i++) {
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
            if (icons[i] != null) {
                int sz = (int) (38 * d), x = (int) r.centerX() - sz / 2, y = (int) (r.top + 9 * d);
                icons[i].setBounds(x, y, x + sz, y + sz);
                icons[i].draw(c);
                p.setColor(0xFFFFFFFF);
                p.setTextSize(11 * d);
                String n = names[i].length() > 11 ? names[i].substring(0, 10) + "…" : names[i];
                c.drawText(n, r.centerX(), r.bottom - 9 * d, p);
            } else {
                p.setColor(0xCCFFFFFF);
                p.setTextSize(34 * d);
                c.drawText("+", r.centerX(), r.centerY() + 12 * d, p);
            }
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
            longDone = false;
            if (downTile >= 0) {
                postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (downTile >= 0 && !longDone) {
                            longDone = true;
                            host.pick(downTile);
                        }
                    }
                }, 500);
            }
            return true;
        }
        if (a == MotionEvent.ACTION_UP) {
            int up = hit(e.getX(), e.getY());
            if (longDone) return true;
            longDone = true;
            if (downTile >= 0 && up == downTile) {
                if (pkgs[up].isEmpty()) host.pick(up);
                else host.launch(pkgs[up]);
            } else if (downTile < 0 && !panel.contains(e.getX(), e.getY())) {
                startClose();
            }
            downTile = -1;
        } else if (a == MotionEvent.ACTION_CANCEL) {
            longDone = true;
            downTile = -1;
        }
        return true;
    }
}
